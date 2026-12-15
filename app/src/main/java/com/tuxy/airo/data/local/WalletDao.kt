package com.tuxy.airo.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet_cards ORDER BY sortOrder ASC, createdAtUtc DESC")
    fun observeAll(): Flow<List<WalletEntity>>

    @Insert
    suspend fun insert(entity: WalletEntity): Long

    @Query("DELETE FROM wallet_cards WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM wallet_cards")
    suspend fun count(): Int

    @Query("SELECT MAX(sortOrder) FROM wallet_cards")
    suspend fun maxSortOrder(): Int?

    @Query("UPDATE wallet_cards SET sortOrder = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Int)

    @Query("SELECT * FROM wallet_cards ORDER BY sortOrder ASC, createdAtUtc DESC")
    suspend fun getAll(): List<WalletEntity>

    @Transaction
    suspend fun moveCard(id: Long, delta: Int) {
        val rows = getAll().toMutableList()
        val index = rows.indexOfFirst { it.id == id }
        val target = index + delta
        if (index < 0 || target !in rows.indices) return
        val moved = rows.removeAt(index)
        rows.add(target, moved)
        rows.forEachIndexed { order, row -> updateSortOrder(row.id, order) }
    }
}
