package com.tuxy.airo.data.local

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.tuxy.airo.core.model.BarcodeFormat
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.data.airport.AirportDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * One-time importer for the previous app's Room database.
 *
 * The rewrite uses a new schema. Rather than shipping a fragile Room migration
 * against a database the rewrite does not own, Airo reads the old file with a
 * plain SQLite cursor, maps the v4 columns it understands and inserts rows
 * through the normal DAO. Missing columns (older backups) are tolerated.
 */
class LegacyImporter(
    private val context: Context,
    private val dao: FlightDao,
    private val directory: AirportDirectory,
) {
    fun legacyDatabaseFile(): File = context.getDatabasePath("flight_database")

    fun hasLegacyDatabase(): Boolean = legacyDatabaseFile().let { it.exists() && it.length() > 0 }

    suspend fun importFromAppDatabase(): Int = withContext(Dispatchers.IO) {
        if (!hasLegacyDatabase()) return@withContext 0
        val snapshot = copyLegacySnapshot() ?: return@withContext 0
        readDatabase(snapshot).also { snapshot.parentFile?.deleteRecursively() }
    }

    suspend fun importFromUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val target = File(context.cacheDir, "legacy-import-${System.currentTimeMillis()}.db")
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            } ?: return@withContext 0
        }.onFailure { return@withContext 0 }
        readDatabase(target).also { target.delete() }
    }

    private fun copyLegacySnapshot(): File? = runCatching {
        val source = legacyDatabaseFile()
        if (!source.exists()) return null
        val dir = File(context.cacheDir, "legacy-snapshot").apply {
            deleteRecursively()
            mkdirs()
        }
        val target = File(dir, "flight_database")
        source.copyTo(target, overwrite = true)
        // WAL and shared-memory files carry recent writes; copy them beside the
        // database so SQLite can recover the same view the old app had.
        listOf("-wal", "-shm").forEach { suffix ->
            val side = File(source.path + suffix)
            if (side.exists()) side.copyTo(File(target.path + suffix), overwrite = true)
        }
        target
    }.getOrNull()

    private suspend fun readDatabase(file: File): Int {
        if (!file.exists() || file.length() == 0L) return 0
        var db: SQLiteDatabase? = null
        return try {
            db = SQLiteDatabase.openDatabase(
                file.path,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            if (!hasFlightTable(db)) return 0

            directory.ensureLoaded()
            val rows = mutableListOf<FlightEntity>()
            db.rawQuery("SELECT * FROM flight_table", null).use { cursor ->
                while (cursor.moveToNext()) {
                    mapRow(cursor)?.let(rows::add)
                }
            }
            if (rows.isEmpty()) return 0
            dao.insertAll(rows).count { it != -1L }
        } catch (_: Exception) {
            0
        } finally {
            db?.close()
        }
    }

    private fun hasFlightTable(db: SQLiteDatabase): Boolean =
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name='flight_table'",
            null,
        ).use { it.moveToFirst() }

    private fun mapRow(cursor: Cursor): FlightEntity? {
        val callSign = cursor.text("callSign")?.takeIf { it.isNotBlank() } ?: return null
        val from = cursor.text("from")?.takeIf { it.length == 3 } ?: return null
        val to = cursor.text("to")?.takeIf { it.length == 3 } ?: return null

        val scheduledDeparture = cursor.zoned("scheduledDepartDate") ?: return null
        val scheduledArrival = cursor.zoned("scheduledArriveDate")
            ?: scheduledDeparture.plusHours(1)

        val fromKnown = directory.find(from)
        val toKnown = directory.find(to)
        val fromTz = cursor.text("fromTimeZoneId")
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: fromKnown?.timeZone
            ?: ZoneId.of("UTC")
        val toTz = cursor.text("toTimeZoneId")
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: toKnown?.timeZone
            ?: ZoneId.of("UTC")

        fun validCoordinate(lat: Double?, lon: Double?): Pair<Double?, Double?> =
            if (lat != null && lon != null && lat.isFinite() && lon.isFinite() &&
                lat in -90.0..90.0 && lon in -180.0..180.0 &&
                !(lat == 1.0 && lon == 1.0)
            ) {
                lat to lon
            } else {
                null to null
            }

        val (originLat, originLon) = validCoordinate(
            cursor.double("mapOriginLat"),
            cursor.double("mapOriginLon"),
        )
        val (destLat, destLon) = validCoordinate(
            cursor.double("mapDestinationLat"),
            cursor.double("mapDestinationLon"),
        )

        val status = cursor.text("status")
            ?.let { FlightStatus.fromApi(it) }
            ?: FlightStatus.Unknown

        return FlightEntity(
            callSign = callSign,
            airlineName = cursor.text("airline").orEmpty(),
            airlineIata = cursor.text("airlineIata").orEmpty(),
            airlineIcao = cursor.text("airlineIcao").orEmpty(),

            originIata = from,
            originIcao = fromKnown?.icao.orEmpty(),
            originName = cursor.text("fromName").orEmpty().ifBlank { fromKnown?.name.orEmpty() },
            originCity = fromKnown?.city.orEmpty(),
            originCountry = cursor.text("fromCountryCode").orEmpty(),
            originLat = originLat ?: fromKnown?.latitude,
            originLon = originLon ?: fromKnown?.longitude,
            originTimezone = fromTz.id,

            destinationIata = to,
            destinationIcao = toKnown?.icao.orEmpty(),
            destinationName = cursor.text("toName").orEmpty().ifBlank { toKnown?.name.orEmpty() },
            destinationCity = toKnown?.city.orEmpty(),
            destinationCountry = cursor.text("toCountryCode").orEmpty(),
            destinationLat = destLat ?: toKnown?.latitude,
            destinationLon = destLon ?: toKnown?.longitude,
            destinationTimezone = toTz.id,

            scheduledDepartureUtc = scheduledDeparture.toInstant().toEpochMilli(),
            scheduledArrivalUtc = scheduledArrival.toInstant().toEpochMilli(),
            revisedDepartureUtc = cursor.zoned("revisedDepartDate")?.toInstant()?.toEpochMilli(),
            revisedArrivalUtc = cursor.zoned("revisedArriveDate")?.toInstant()?.toEpochMilli(),
            predictedDepartureUtc = cursor.zoned("departurePredictedTime")?.toInstant()?.toEpochMilli(),
            predictedArrivalUtc = cursor.zoned("arrivalPredictedTime")?.toInstant()?.toEpochMilli(),
            runwayDepartureUtc = cursor.zoned("departureRunwayTime")?.toInstant()?.toEpochMilli(),
            runwayArrivalUtc = cursor.zoned("arrivalRunwayTime")?.toInstant()?.toEpochMilli(),

            status = status.name,
            statusUpdatedUtc = cursor.text("lastUpdatedUtc")?.let(::parseInstant)?.toEpochMilli(),

            departureTerminal = cursor.text("terminal").orEmpty(),
            departureGate = cursor.text("gate").orEmpty(),
            checkInDesk = cursor.text("checkInDesk").orEmpty(),
            arrivalTerminal = cursor.text("toTerminal").orEmpty(),
            arrivalGate = cursor.text("toGate").orEmpty(),
            baggageBelt = cursor.text("toBaggageClaim").orEmpty(),

            aircraftModel = cursor.text("aircraftName").orEmpty(),
            aircraftRegistration = cursor.text("aircraftReg").orEmpty(),
            aircraftPhotoUrl = cursor.text("aircraftUri").orEmpty(),
            aircraftPhotoAuthor = cursor.text("author").orEmpty(),
            aircraftPhotoAuthorUrl = cursor.text("authorUri").orEmpty(),
            aircraftPhotoLicense = cursor.text("attribution").orEmpty(),

            liveLat = cursor.double("liveLat"),
            liveLon = cursor.double("liveLon"),
            liveAltitudeM = cursor.double("liveAltitudeM"),
            liveGroundSpeedKmh = cursor.double("liveGroundSpeedKmh"),
            liveTrackDeg = cursor.double("liveTrackDeg"),
            liveReportedAtUtc = cursor.text("liveReportedAtUtc")?.let(::parseInstant)?.toEpochMilli(),

            distanceKm = cursor.double("greatCircleDistanceKm"),
            ticketRaw = cursor.text("ticketData").orEmpty(),
            ticketFormat = BarcodeFormat.Aztec.name,

            createdAtUtc = parseInstant(cursor.text("lastUpdate"))?.toEpochMilli()
                ?: System.currentTimeMillis(),
            lastRefreshedUtc = parseInstant(cursor.text("lastUpdate"))?.toEpochMilli(),
        )
    }

    private fun parseInstant(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        return runCatching { ZonedDateTime.parse(value).toInstant() }.getOrElse {
            runCatching { OffsetDateTime.parse(value).toInstant() }.getOrElse {
                runCatching { Instant.parse(value) }.getOrNull()
            }
        }
    }

    private fun Cursor.text(column: String): String? {
        val index = getColumnIndex(column)
        if (index < 0 || isNull(index)) return null
        return getString(index)?.trim()?.takeIf { it.isNotEmpty() && it != "---" && it != "N/A" }
    }

    private fun Cursor.double(column: String): Double? {
        val index = getColumnIndex(column)
        if (index < 0 || isNull(index)) return null
        return getDouble(index)
    }

    private fun Cursor.zoned(column: String): ZonedDateTime? {
        val raw = text(column) ?: return null
        return runCatching { ZonedDateTime.parse(raw) }.getOrElse {
            runCatching {
                OffsetDateTime.parse(raw).toZonedDateTime()
            }.getOrElse {
                runCatching {
                    ZonedDateTime.parse(raw, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mmXXXXX"))
                }.getOrNull()
            }
        }
    }

}
