package com.tuxy.airo.data.wallet

import com.tuxy.airo.core.model.WalletCard
import com.tuxy.airo.data.local.WalletDao
import com.tuxy.airo.data.local.WalletEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WalletRepository(private val dao: WalletDao) {
    val cards: Flow<List<WalletCard>> = dao.observeAll().map { rows ->
        rows.map(WalletEntity::toDomain)
    }

    suspend fun add(card: WalletCard): Long {
        val next = (dao.maxSortOrder() ?: -1) + 1
        return dao.insert(
            WalletEntity.fromDomain(card.copy(id = 0, sortOrder = next)),
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun count(): Int = dao.count()

    suspend fun move(cards: List<WalletCard>, id: Long, delta: Int) {
        dao.moveCard(id, delta)
    }
}
