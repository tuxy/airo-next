package com.tuxy.airo.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FlightDao {
    @Query("SELECT * FROM flights ORDER BY scheduledDepartureUtc ASC")
    fun observeAll(): Flow<List<FlightEntity>>

    @Query("SELECT * FROM flights WHERE id = :id")
    fun observeById(id: Long): Flow<FlightEntity?>

    @Query("SELECT * FROM flights ORDER BY scheduledDepartureUtc ASC")
    suspend fun getAll(): List<FlightEntity>

    @Query("SELECT * FROM flights WHERE id = :id")
    suspend fun getById(id: Long): FlightEntity?

    @Query(
        "SELECT * FROM flights WHERE callSign = :callSign " +
            "AND scheduledDepartureUtc = :departureUtc LIMIT 1",
    )
    suspend fun findByKey(callSign: String, departureUtc: Long): FlightEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(flight: FlightEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(flights: List<FlightEntity>): List<Long>

    @Update
    suspend fun update(flight: FlightEntity)

    @Update
    suspend fun updateAll(flights: List<FlightEntity>)

    @Delete
    suspend fun delete(flight: FlightEntity)

    @Query("UPDATE flights SET ticketRaw = :raw, ticketFormat = :format WHERE id = :id")
    suspend fun updateTicket(id: Long, raw: String, format: String)

    @Query("DELETE FROM flights")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM flights")
    suspend fun count(): Int
}
