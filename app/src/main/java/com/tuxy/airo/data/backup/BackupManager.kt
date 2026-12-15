package com.tuxy.airo.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.tuxy.airo.background.ReminderScheduler
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.data.local.AiroDatabase
import com.tuxy.airo.data.local.FlightDao
import com.tuxy.airo.data.local.FlightEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant

data class BackupFile(
    val schema: Int = 2,
    val app: String = "Airo",
    val exportedAt: String = "",
    val flights: List<FlightEntity> = emptyList(),
)

/**
 * Versioned JSON backup. Plain, inspectable JSON is deliberately chosen over a
 * binary database copy: it survives schema changes, can be diffed, and can be
 * imported by future versions without Room.
 */
class BackupManager(
    private val context: Context,
    private val database: AiroDatabase,
    private val dao: FlightDao,
    private val reminders: ReminderScheduler,
) {
    private val moshi: Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(BackupFile::class.java).indent("  ")

    suspend fun export(uri: Uri, includeTickets: Boolean): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val flights = dao.getAll().map { flight ->
                    if (includeTickets) flight else flight.copy(
                        ticketRaw = "",
                        ticketFormat = com.tuxy.airo.core.model.BarcodeFormat.Unknown.name,
                    )
                }
                val payload = BackupFile(
                    exportedAt = Instant.now().toString(),
                    flights = flights,
                )
                context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                    output.write(adapter.toJson(payload).toByteArray(Charsets.UTF_8))
                } ?: error("Could not open the selected file")
                flights.size
            }
        }

    suspend fun import(uri: Uri, replace: Boolean): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { input ->
                if (input.available() > MAX_BYTES) error("Backup is too large")
                input.readBytes().toString(Charsets.UTF_8)
            } ?: error("Could not open the selected file")
            if (text.length > MAX_BYTES) error("Backup is too large")
            val parsed = adapter.fromJson(text) ?: error("Not an Airo backup")
            if (parsed.schema > SCHEMA) error("This backup was written by a newer Airo")
            if (parsed.flights.isEmpty()) return@runCatching 0

            if (replace) {
                val existing = dao.getAll().map(FlightEntity::toDomain)
                reminders.cancelAll(existing)
                database.withTransaction { dao.deleteAll() }
            }

            val rows = parsed.flights.map { it.copy(id = 0) }
            val inserted = dao.insertAll(rows).count { it != -1L }
            dao.getAll()
                .filter { it.isFriendOrFamily }
                .forEach { reminders.schedule(it.toDomain()) }
            inserted
        }
    }

    suspend fun allFlights(): List<Flight> = dao.getAll().map(FlightEntity::toDomain)

    companion object {
        private const val SCHEMA = 2
        private const val MAX_BYTES = 24 * 1024 * 1024
    }
}
