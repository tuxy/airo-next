package com.tuxy.airo.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface WeatherDao {
    @Query("SELECT * FROM weather_cache WHERE icao = :icao")
    suspend fun get(icao: String): WeatherEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(weather: WeatherEntity)

    @Query("DELETE FROM weather_cache WHERE fetchedAtUtc < :threshold")
    suspend fun deleteOlderThan(threshold: Long)

    @Query("DELETE FROM weather_cache")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM weather_cache")
    suspend fun count(): Int
}
