package com.tuxy.airo.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [FlightEntity::class, WeatherEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AiroDatabase : RoomDatabase() {
    abstract fun flightDao(): FlightDao
    abstract fun weatherDao(): WeatherDao

    companion object {
        private const val NAME = "airo.db"

        @Volatile
        private var instance: AiroDatabase? = null

        fun get(context: Context): AiroDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AiroDatabase::class.java,
                NAME,
            )
                // v1 is the first schema of the rewrite. Future versions add
                // explicit migrations here rather than destructive fallbacks.
                .build()
                .also { instance = it }
        }
    }
}
