package com.tuxy.airo.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat as ZxingFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.tuxy.airo.R
import com.tuxy.airo.core.model.WalletCodeFormat

private data class BarcodeState(
    val bitmap: android.graphics.Bitmap? = null,
    val done: Boolean = false,
)

@Composable
fun WalletBarcode(
    code: String,
    format: WalletCodeFormat,
    modifier: Modifier = Modifier,
) {
    val state by produceState(
        initialValue = BarcodeState(),
        key1 = code,
        key2 = format,
    ) {
        value = BarcodeState()
        value = withContext(Dispatchers.Default) {
            runCatching {
                val zxing = when (format) {
                    WalletCodeFormat.QrCode -> ZxingFormat.QR_CODE
                    WalletCodeFormat.Aztec -> ZxingFormat.AZTEC
                    WalletCodeFormat.Pdf417 -> ZxingFormat.PDF_417
                    WalletCodeFormat.DataMatrix -> ZxingFormat.DATA_MATRIX
                    WalletCodeFormat.Code128 -> ZxingFormat.CODE_128
                    WalletCodeFormat.Unknown -> ZxingFormat.QR_CODE
                }
                val square = zxing == ZxingFormat.QR_CODE ||
                    zxing == ZxingFormat.AZTEC ||
                    zxing == ZxingFormat.DATA_MATRIX
                if (square) {
                    BarcodeEncoder().encodeBitmap(code, zxing, 640, 640)
                } else {
                    BarcodeEncoder().encodeBitmap(code, zxing, 900, 360)
                }
            }.getOrNull()
        }.let { BarcodeState(it, done = true) }
    }

    Box(
        modifier = modifier.background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        val currentBitmap = state.bitmap
        when {
            currentBitmap != null -> Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.wallet_code_description),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(8.dp),
            )
            !state.done -> CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = Color.Black,
                strokeWidth = 2.dp,
            )
            else -> Text(
                text = stringResource(R.string.wallet_invalid_code),
                style = MaterialTheme.typography.labelSmall,
                color = Color.Black,
            )
        }
    }
}
