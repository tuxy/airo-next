package com.tuxy.airo.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tuxy.airo.core.model.WalletCard
import com.tuxy.airo.core.model.WalletCardType
import com.tuxy.airo.core.model.WalletCodeFormat

@Entity(tableName = "wallet_cards")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val subtitle: String,
    val code: String,
    val format: String,
    val createdAtUtc: Long,
    val sortOrder: Int,
) {
    fun toDomain(): WalletCard = WalletCard(
        id = id,
        type = WalletCardType.fromName(type),
        title = title,
        subtitle = subtitle,
        code = code,
        format = WalletCodeFormat.fromName(format),
        createdAtUtc = createdAtUtc,
        sortOrder = sortOrder,
    )

    companion object {
        fun fromDomain(card: WalletCard): WalletEntity = WalletEntity(
            id = card.id,
            type = card.type.name,
            title = card.title,
            subtitle = card.subtitle,
            code = card.code,
            format = card.format.name,
            createdAtUtc = card.createdAtUtc,
            sortOrder = card.sortOrder,
        )
    }
}
