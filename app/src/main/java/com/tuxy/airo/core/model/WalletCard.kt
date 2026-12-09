package com.tuxy.airo.core.model

/** A non-boarding-pass card kept in the wallet: loyalty, membership or a note. */
enum class WalletCardType {
    Loyalty,
    Membership,
    Other;

    companion object {
        fun fromName(name: String?): WalletCardType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: Other
    }
}

/** Barcode symbologies offered by the wallet. */
enum class WalletCodeFormat {
    QrCode,
    Code128,
    Aztec,
    Pdf417,
    DataMatrix,
    Unknown;

    companion object {
        fun fromName(name: String?): WalletCodeFormat = when (name?.uppercase()) {
            "QR_CODE", "QRCODE", "QR" -> QrCode
            "CODE_128", "CODE128" -> Code128
            "AZTEC" -> Aztec
            "PDF_417", "PDF417" -> Pdf417
            "DATA_MATRIX" -> DataMatrix
            else -> Unknown
        }
    }
}

data class WalletCard(
    val id: Long = 0,
    val type: WalletCardType = WalletCardType.Loyalty,
    val title: String,
    val subtitle: String = "",
    val code: String,
    val format: WalletCodeFormat = WalletCodeFormat.QrCode,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
)
