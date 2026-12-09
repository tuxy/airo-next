package com.tuxy.airo.feature.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.tuxy.airo.R
import com.tuxy.airo.core.model.WalletCard
import com.tuxy.airo.core.model.WalletCardType
import com.tuxy.airo.core.model.WalletCodeFormat
import com.tuxy.airo.ui.components.AiroTopBar
import com.tuxy.airo.ui.components.EmptyState
import com.tuxy.airo.ui.components.SegmentedTabs
import com.tuxy.airo.ui.components.WalletBarcode
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    cards: List<WalletCard>,
    onAddCard: (
        type: WalletCardType,
        title: String,
        subtitle: String,
        code: String,
        format: WalletCodeFormat,
    ) -> Unit,
    onDeleteCard: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var addOpen by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<WalletCard?>(null) }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            AiroTopBar(
                title = stringResource(R.string.wallet),
                subtitle = if (cards.isEmpty()) {
                    stringResource(R.string.wallet_empty_short)
                } else {
                    pluralStringResource(R.plurals.plural_cards, cards.size, cards.size)
                },
                actions = {
                    IconButton(onClick = { addOpen = true }) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.wallet_add),
                        )
                    }
                },
            )

            if (cards.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.wallet_empty_title),
                    body = stringResource(R.string.wallet_empty_body),
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    icon = {
                        Icon(
                            Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(52.dp),
                        )
                    },
                    action = {
                        Button(onClick = { addOpen = true }) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.wallet_scan_or_add))
                        }
                    },
                )
            } else {
                WalletCarousel(
                    cards = cards,
                    onOpen = { selected = it },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (cards.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { addOpen = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.wallet_add)) },
            )
        }
    }

    if (addOpen) {
        WalletAddDialog(
            onDismiss = { addOpen = false },
            onSave = { type, title, subtitle, code, format ->
                onAddCard(type, title, subtitle, code, format)
                addOpen = false
            },
        )
    }

    selected?.let { card ->
        WalletCardDialog(
            card = card,
            onDismiss = { selected = null },
            onDelete = {
                onDeleteCard(card.id)
                selected = null
            },
        )
    }
}

@Composable
private fun WalletCarousel(
    cards: List<WalletCard>,
    onOpen: (WalletCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { cards.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(cards.size) {
        if (cards.isNotEmpty() && pagerState.currentPage > cards.lastIndex) {
            pagerState.scrollToPage(cards.lastIndex)
        }
    }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
            ) {
                val previous = cards.getOrNull(pagerState.currentPage - 1)
                val next = cards.getOrNull(pagerState.currentPage + 1)
                if (previous != null) {
                    WalletStackPeek(
                        card = previous,
                        top = true,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 34.dp)
                            .fillMaxWidth()
                            .height(258.dp)
                            .offset(y = 18.dp),
                    )
                }
                if (next != null) {
                    WalletStackPeek(
                        card = next,
                        top = false,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 34.dp)
                            .fillMaxWidth()
                            .height(258.dp)
                            .offset(y = (-18).dp),
                    )
                }
                VerticalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(0.dp),
                    pageSpacing = 0.dp,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    val offset = (pagerState.currentPage - page) +
                        pagerState.currentPageOffsetFraction
                    val scale = 1f - (offset.absoluteValue.coerceIn(0f, 1f) * 0.04f)
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        WalletCardFace(
                            card = cards[page],
                            onClick = { onOpen(cards[page]) },
                            modifier = Modifier
                                .padding(horizontal = 22.dp)
                                .fillMaxWidth()
                                .widthIn(max = 380.dp)
                                .aspectRatio(1.52f)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = 0.72f + 0.28f * scale
                                    translationY = offset.coerceIn(-1f, 1f) * 8f
                                },
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.padding(top = 10.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(cards.size) { index ->
                val active = index == pagerState.currentPage
                Box(
                    Modifier
                        .size(if (active) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        )
                        .clickable {
                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                )
            }
        }
    }
}

@Composable
private fun WalletCardFace(
    card: WalletCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = walletGradient(card.type)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(30.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(colors))
                .padding(20.dp),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when (card.type) {
                            WalletCardType.Loyalty -> Icons.Outlined.Star
                            WalletCardType.Membership -> Icons.Outlined.Badge
                            WalletCardType.Other -> Icons.Outlined.QrCode
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = card.type.label().uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = card.format.label(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (card.subtitle.isNotBlank()) {
                    Text(
                        text = card.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = maskedCode(card.code),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.wallet_tap_to_show),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    WalletBarcode(
                        code = card.code,
                        format = card.format,
                        modifier = Modifier
                            .width(112.dp)
                            .height(64.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletStackPeek(
    card: WalletCard,
    top: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    walletGradient(card.type).map { it.copy(alpha = 0.65f) },
                ),
            )
            .graphicsLayer {
                scaleX = 0.95f
                scaleY = 0.95f
                alpha = if (top) 0.55f else 0.7f
            },
    )
}

@Composable
private fun WalletCardDialog(
    card: WalletCard,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.wallet_code_copied)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        if (card.subtitle.isNotBlank()) {
                            Text(
                                text = card.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                WalletBarcode(
                    code = card.code,
                    format = card.format,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (card.format == WalletCodeFormat.Code128) 150.dp else 230.dp)
                        .clip(RoundedCornerShape(18.dp)),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = card.code,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                clipboard.setClipEntry(
                                    android.content.ClipData.newPlainText("", card.code)
                                        .toClipEntry(),
                                )
                                Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.copy))
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.delete))
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.wallet_delete_title)) },
            text = { Text(stringResource(R.string.wallet_delete_body)) },
            confirmButton = {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun WalletAddDialog(
    onDismiss: () -> Unit,
    onSave: (WalletCardType, String, String, String, WalletCodeFormat) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var subtitle by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(WalletCardType.Loyalty) }
    var format by rememberSaveable { mutableStateOf(WalletCodeFormat.QrCode) }
    var formatManual by rememberSaveable { mutableStateOf(false) }
    val scanPrompt = stringResource(R.string.wallet_scan_prompt)
    val detectedLabel = stringResource(R.string.wallet_detected_format, format.label())
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            code = contents
            val scanned = WalletCodeFormat.fromName(result.formatName)
            format = if (scanned == WalletCodeFormat.Unknown) inferFormat(contents) else scanned
            formatManual = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 760.dp)
                .imePadding(),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.wallet_add_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.wallet_type),
                    style = MaterialTheme.typography.labelLarge,
                )
                SegmentedTabs(
                    options = WalletCardType.entries.map { it.label() },
                    selectedIndex = WalletCardType.entries.indexOf(type),
                    onSelect = { type = WalletCardType.entries[it] },
                    modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        scanLauncher.launch(
                            ScanOptions().apply {
                                setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
                                setPrompt(scanPrompt)
                                setBeepEnabled(false)
                                setOrientationLocked(false)
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.wallet_scan))
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(titleLabel(type)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text(subtitleLabel(type)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        if (!formatManual) format = inferFormat(it)
                    },
                    label = { Text(stringResource(R.string.wallet_code_label)) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.wallet_format),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.width(8.dp))
                    if (!formatManual && code.isNotBlank()) {
                        Text(
                            text = detectedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 6.dp),
                ) {
                    items(WalletCodeFormat.entries.filter { it != WalletCodeFormat.Unknown }) { item ->
                        FilterChip(
                            selected = format == item,
                            onClick = {
                                format = item
                                formatManual = true
                            },
                            label = { Text(item.label()) },
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { onSave(type, title, subtitle, code, format) },
                    enabled = title.isNotBlank() && code.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.wallet_save))
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun walletGradient(type: WalletCardType): List<androidx.compose.ui.graphics.Color> = when (type) {
    WalletCardType.Loyalty -> listOf(
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer,
    )
    WalletCardType.Membership -> listOf(
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.primaryContainer,
    )
    WalletCardType.Other -> listOf(
        MaterialTheme.colorScheme.surfaceContainerHigh,
        MaterialTheme.colorScheme.surfaceContainerLow,
    )
}

private fun inferFormat(content: String): WalletCodeFormat {
    val text = content.trim()
    if (text.isBlank()) return WalletCodeFormat.QrCode
    if (text.startsWith("http", ignoreCase = true) || text.contains('\n') || text.length > 80) {
        return WalletCodeFormat.QrCode
    }
    if (text.length <= 48 && text.all { it.isDigit() || it in "- " }) {
        return WalletCodeFormat.Code128
    }
    return if (text.length > 24) WalletCodeFormat.QrCode else WalletCodeFormat.Code128
}

@Composable
private fun titleLabel(type: WalletCardType): String = stringResource(
    when (type) {
        WalletCardType.Loyalty -> R.string.wallet_loyalty_name
        WalletCardType.Membership -> R.string.wallet_membership_name
        WalletCardType.Other -> R.string.wallet_other_name
    },
)

@Composable
private fun subtitleLabel(type: WalletCardType): String = stringResource(
    when (type) {
        WalletCardType.Loyalty -> R.string.wallet_loyalty_airline
        WalletCardType.Membership -> R.string.wallet_membership_org
        WalletCardType.Other -> R.string.wallet_other_desc
    },
)

private fun WalletCardType.label(): String = when (this) {
    WalletCardType.Loyalty -> "Loyalty"
    WalletCardType.Membership -> "Membership"
    WalletCardType.Other -> "Other"
}

private fun WalletCodeFormat.label(): String = when (this) {
    WalletCodeFormat.QrCode -> "QR"
    WalletCodeFormat.Code128 -> "Code 128"
    WalletCodeFormat.Aztec -> "Aztec"
    WalletCodeFormat.Pdf417 -> "PDF417"
    WalletCodeFormat.DataMatrix -> "Data Matrix"
    WalletCodeFormat.Unknown -> "Code"
}

private fun maskedCode(code: String): String {
    val compact = code.replace("\n", "").trim()
    return if (compact.length > 8) "•••• ${compact.takeLast(4)}" else compact
}
