package com.tuxy.airo.feature.ticket

import android.app.Activity
import android.content.ClipData
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.outlined.AirplaneTicket
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat as ZxingFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.tuxy.airo.R
import com.tuxy.airo.core.model.BarcodeFormat
import com.tuxy.airo.core.model.BoardingPass
import com.tuxy.airo.core.model.BoardingPassParser
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.ui.components.AiroTopBar
import com.tuxy.airo.ui.components.AirlineMark
import kotlinx.coroutines.launch

@Composable
fun TicketScreen(
    flight: Flight,
    settings: Settings,
    onSave: (String, BarcodeFormat) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var message by remember { mutableStateOf<String?>(null) }
    val pass = flight.boardingPass
    val invalidPassMessage = stringResource(R.string.invalid_boarding_pass)
    val scanPromptText = stringResource(R.string.scan_prompt)

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (contents.isNullOrBlank()) return@rememberLauncherForActivityResult
        val format = BarcodeFormat.fromName(result.formatName)
        val parsed = BoardingPassParser.parse(contents, format)
        if (parsed == null) {
            message = invalidPassMessage
        } else {
            onSave(parsed.raw, parsed.format)
            message = null
        }
    }

    fun launchScanner() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
            setPrompt(scanPromptText)
            setBeepEnabled(false)
            setOrientationLocked(false)
        }
        scanLauncher.launch(options)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxSize()) {
            AiroTopBar(
                title = stringResource(R.string.boarding_pass),
                subtitle = flight.callSign,
                leading = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (pass != null) {
                        IconButton(
                            onClick = {
                                onRemove()
                                message = null
                            },
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.remove_boarding_pass),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                    if (pass == null) {
                        NoTicket(onScan = ::launchScanner)
                    } else {
                        TicketContent(flight, pass, settings)
                        Spacer(Modifier.height(14.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            OutlinedButton(onClick = ::launchScanner) {
                                Icon(Icons.Filled.QrCode, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.replace_boarding_pass))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.ticket_secure),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (message != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = message.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
            }
        }
    }
}

@Composable
private fun NoTicket(onScan: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.AirplaneTicket,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.no_boarding_pass),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.no_ticket),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onScan) {
            Icon(Icons.Filled.QrCode, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.scan_boarding_pass))
        }
    }
}

@Composable
private fun TicketContent(flight: Flight, pass: BoardingPass, settings: Settings) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val paper = if (dark) Color(0xFF101619) else Color.White
    val ink = if (dark) Color(0xFFE0E3E5) else Color(0xFF101619)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = paper,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AirlineMark(airline = flight.airline, size = 36)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = flight.airline.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = ink,
                    )
                    Text(
                        text = "${pass.carrier} ${pass.flightNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ink.copy(alpha = 0.65f),
                    )
                }
                Text(
                    text = pass.cabin.name.replace("PremiumEconomy", "Premium"),
                    style = MaterialTheme.typography.labelMedium,
                    color = ink.copy(alpha = 0.65f),
                )
            }

            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        pass.from.ifBlank { flight.origin.iata },
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = ink,
                    )
                    Text(
                        AiroTime.formatTime(
                            flight.effectiveDeparture,
                            flight.origin.timeZone,
                            settings.use24Hour,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = ink.copy(alpha = 0.75f),
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = ink.copy(alpha = 0.45f),
                )
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        pass.to.ifBlank { flight.destination.iata },
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = ink,
                    )
                    Text(
                        AiroTime.formatTime(
                            flight.effectiveArrival,
                            flight.destination.timeZone,
                            settings.use24Hour,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = ink.copy(alpha = 0.75f),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TicketField(
                    label = stringResource(R.string.passenger),
                    value = pass.displayName.ifBlank { "—" },
                    modifier = Modifier.weight(1.6f),
                    ink = ink,
                )
                TicketField(
                    label = stringResource(R.string.seat),
                    value = pass.seat.ifBlank { "—" },
                    modifier = Modifier.weight(0.7f),
                    ink = ink,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TicketField(
                    label = stringResource(R.string.booking_reference),
                    value = pass.bookingReference.ifBlank { "—" },
                    modifier = Modifier.weight(1.25f).padding(end = 8.dp),
                    ink = ink,
                    trailing = {
                        if (pass.bookingReference.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        clipboard.setClipEntry(
                                            ClipData.newPlainText("", pass.bookingReference)
                                                .toClipEntry(),
                                        )
                                    }
                                },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.copy_reference),
                                    tint = ink.copy(alpha = 0.65f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                )
                TicketField(
                    label = stringResource(R.string.date),
                    value = pass.travelDate?.let { AiroTime.formatDateShort(it) } ?: "—",
                    modifier = Modifier.weight(1f),
                    ink = ink,
                )
                TicketField(
                    label = stringResource(R.string.class_label),
                    value = pass.cabin.name.replace("PremiumEconomy", "Premium"),
                    modifier = Modifier.weight(1f),
                    ink = ink,
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .height(1.dp)
                        .weight(1f)
                        .background(ink.copy(alpha = 0.2f)),
                )
                Box(
                    Modifier
                        .padding(horizontal = 8.dp)
                        .size(8.dp)
                        .background(ink.copy(alpha = 0.25f), CircleShape),
                )
                Box(
                    Modifier
                        .height(1.dp)
                        .weight(1f)
                        .background(ink.copy(alpha = 0.2f)),
                )
            }

            Spacer(Modifier.height(18.dp))
            val squareCode = pass.format == BarcodeFormat.QrCode ||
                pass.format == BarcodeFormat.Aztec ||
                pass.format == BarcodeFormat.DataMatrix ||
                pass.format == BarcodeFormat.Unknown
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                BarcodeImage(
                    pass = pass,
                    modifier = Modifier
                        .fillMaxWidth(if (squareCode) 0.62f else 0.94f)
                        .aspectRatio(if (squareCode) 1f else 2.4f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(12.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = pass.raw,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = ink.copy(alpha = 0.55f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!pass.electronicTicket) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.not_e_ticket),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

        }
    }
}

@Composable
private fun TicketField(
    label: String,
    value: String,
    ink: Color,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = ink.copy(alpha = 0.55f),
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (trailing != null) Modifier.weight(1f, fill = false) else Modifier,
            )
            if (trailing != null) {
                Spacer(Modifier.width(4.dp))
                trailing()
            }
        }
    }
}

@Composable
private fun BarcodeImage(pass: BoardingPass, modifier: Modifier = Modifier) {
    val bitmap = remember(pass.raw, pass.format) {
        runCatching {
            val format = when (pass.format) {
                BarcodeFormat.Aztec -> ZxingFormat.AZTEC
                BarcodeFormat.Pdf417 -> ZxingFormat.PDF_417
                BarcodeFormat.QrCode -> ZxingFormat.QR_CODE
                BarcodeFormat.DataMatrix -> ZxingFormat.DATA_MATRIX
                BarcodeFormat.Unknown -> ZxingFormat.AZTEC
            }
            val square = pass.format == BarcodeFormat.QrCode ||
                pass.format == BarcodeFormat.Aztec ||
                pass.format == BarcodeFormat.DataMatrix ||
                pass.format == BarcodeFormat.Unknown
            if (square) {
                BarcodeEncoder().encodeBitmap(pass.raw, format, 640, 640)
            } else {
                BarcodeEncoder().encodeBitmap(pass.raw, format, 900, 360)
            }
        }.getOrNull()
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.barcode_description),
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(
                text = stringResource(R.string.invalid_boarding_pass),
                style = MaterialTheme.typography.bodySmall,
                color = Color.Black,
            )
        }
    }
}
