package com.tuxy.airo.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet_cards ORDER BY createdAtUtc DESC")
    fun observeAll(): Flow<List<WalletEntity>>

    @Insert
    suspend fun insert(entity: WalletEntity): Long

    @Query("DELETE FROM wallet_cards WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM wallet_cards")
    suspend fun count(): Int
}
