package com.tuxy.airo.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FlightEntity::class, WeatherEntity::class, WalletEntity::class],
    version = 4,
    exportSchema = true,
)
abstract class AiroDatabase : RoomDatabase() {
    abstract fun flightDao(): FlightDao
    abstract fun weatherDao(): WeatherDao
    abstract fun walletDao(): WalletDao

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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
                .also { instance = it }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE flights ADD COLUMN isFriendOrFamily INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE wallet_cards ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    """
                    UPDATE wallet_cards SET sortOrder = (
                        SELECT COUNT(*) - 1 FROM wallet_cards b
                        WHERE b.createdAtUtc < wallet_cards.createdAtUtc
                           OR (b.createdAtUtc = wallet_cards.createdAtUtc
                               AND b.id < wallet_cards.id)
                    )
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wallet_cards (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        type TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL,
                        code TEXT NOT NULL,
                        format TEXT NOT NULL,
                        createdAtUtc INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }
    }
}
