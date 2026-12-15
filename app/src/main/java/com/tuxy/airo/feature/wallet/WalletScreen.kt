package com.tuxy.airo.feature.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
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
    onDeleteCards: (List<Long>) -> Unit,
    onMoveCard: (Long, Int) -> Unit,
    requireAuth: Boolean = false,
    addSignal: Int = 0,
    isSelected: Boolean = true,
    onAddConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var addOpen by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<WalletCard?>(null) }
    var pendingAuthCard by remember { mutableStateOf<WalletCard?>(null) }
    val authTitle = stringResource(R.string.wallet_lock_title)
    val authBody = stringResource(R.string.wallet_lock_body)
    val authLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingAuthCard?.let { selected = it }
        }
        pendingAuthCard = null
    }
    val openCard: (WalletCard) -> Unit = { card ->
        when {
            !requireAuth -> selected = card
            else -> {
                val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                if (keyguard == null || !keyguard.isDeviceSecure) {
                    selected = card
                } else {
                    val intent = keyguard.createConfirmDeviceCredentialIntent(authTitle, authBody)
                    if (intent == null) {
                        selected = card
                    } else {
                        pendingAuthCard = card
                        authLauncher.launch(intent)
                    }
                }
            }
        }
    }
    LaunchedEffect(addSignal) {
        if (addSignal > 0 && isSelected) {
            addOpen = true
            onAddConsumed()
        }
    }
    val showFab = LocalConfiguration.current.screenWidthDp < 600
    var selectedCardIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    LaunchedEffect(cards) {
        selectedCardIds = selectedCardIds.filterTo(mutableSetOf()) { id ->
            cards.any { it.id == id }
        }
    }
    val selectionActive = selectedCardIds.isNotEmpty()
    val singleSelectedIndex = if (selectedCardIds.size == 1) {
        cards.indexOfFirst { it.id in selectedCardIds }
    } else {
        -1
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (selectionActive) {
                AiroTopBar(
                    title = pluralStringResource(
                        R.plurals.plural_cards_selected,
                        selectedCardIds.size,
                        selectedCardIds.size,
                    ),
                    subtitle = stringResource(R.string.selected_cards),
                    actions = {
                        IconButton(
                            onClick = {
                                val id = selectedCardIds.firstOrNull() ?: return@IconButton
                                onMoveCard(id, -1)
                            },
                            enabled = selectedCardIds.size == 1 && singleSelectedIndex > 0,
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = stringResource(R.string.move_up))
                        }
                        IconButton(
                            onClick = {
                                val id = selectedCardIds.firstOrNull() ?: return@IconButton
                                onMoveCard(id, 1)
                            },
                            enabled = selectedCardIds.size == 1 &&
                                singleSelectedIndex in 0 until cards.lastIndex,
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = stringResource(R.string.move_down))
                        }
                        IconButton(
                            onClick = {
                                val targets = selectedCardIds.toList()
                                selectedCardIds = emptySet()
                                onDeleteCards(targets)
                            },
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        IconButton(onClick = { selectedCardIds = emptySet() }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_close),
                            )
                        }
                    },
                )
            } else {
                AiroTopBar(
                    title = stringResource(R.string.wallet),
                    subtitle = if (cards.isEmpty()) {
                        stringResource(R.string.wallet_empty_short)
                    } else {
                        pluralStringResource(R.plurals.plural_cards, cards.size, cards.size)
                    },
                )
            }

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
                )
            } else {
                WalletCarousel(
                    cards = cards,
                    selectedIds = selectedCardIds,
                    showCodePreview = !requireAuth,
                    onOpen = openCard,
                    onToggleSelection = { card ->
                        selectedCardIds = if (card.id in selectedCardIds) {
                            selectedCardIds - card.id
                        } else {
                            selectedCardIds + card.id
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (showFab) ExtendedFloatingActionButton(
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
                onDeleteCards(listOf(card.id))
                selected = null
            },
        )
    }

}

@Composable
private fun WalletCarousel(
    cards: List<WalletCard>,
    selectedIds: Set<Long>,
    showCodePreview: Boolean,
    onOpen: (WalletCard) -> Unit,
    onToggleSelection: (WalletCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { cards.size })
    val scope = rememberCoroutineScope()
    var focusedCardId by rememberSaveable {
        mutableStateOf(cards.getOrNull(pagerState.currentPage)?.id ?: cards.firstOrNull()?.id)
    }
    var previousCardIds by remember { mutableStateOf(cards.map { it.id }) }
    val latestCards by rememberUpdatedState(cards)

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            focusedCardId = latestCards.getOrNull(page)?.id
        }
    }

    LaunchedEffect(cards.map { it.id }) {
        val ids = cards.map { it.id }
        if (ids == previousCardIds) return@LaunchedEffect
        previousCardIds = ids
        if (cards.isEmpty()) return@LaunchedEffect
        val preserved = focusedCardId?.let { id ->
            cards.indexOfFirst { it.id == id }.takeIf { it >= 0 }
        }
        val target = preserved ?: pagerState.currentPage.coerceIn(0, cards.lastIndex)
        if (target != pagerState.currentPage) pagerState.scrollToPage(target)
        focusedCardId = cards.getOrNull(target)?.id
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val horizontal = 22.dp
        val cardWidth = minOf(maxWidth - horizontal * 2, 420.dp)
        val cardHeight = cardWidth / 1.55f
        val pageHeight = cardHeight + 16.dp
        val verticalPadding = ((maxHeight - pageHeight) / 2).coerceAtLeast(12.dp)

        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = verticalPadding),
            pageSpacing = 0.dp,
            pageSize = PageSize.Fixed(pageHeight),
            beyondViewportPageCount = 1,
        ) { page ->
            val offset = ((pagerState.currentPage - page) +
                pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = horizontal),
                contentAlignment = Alignment.Center,
            ) {
                WalletCardFace(
                    card = cards[page],
                    selected = cards[page].id in selectedIds,
                    showCodePreview = showCodePreview,
                    onClick = {
                        if (selectedIds.isNotEmpty()) {
                            onToggleSelection(cards[page])
                        } else {
                            onOpen(cards[page])
                        }
                    },
                    onLongClick = { onToggleSelection(cards[page]) },
                    modifier = Modifier
                        .width(cardWidth)
                        .aspectRatio(1.55f)
                        .graphicsLayer {
                            scaleX = 1f - offset * 0.055f
                            scaleY = 1f - offset * 0.055f
                            alpha = 1f - offset * 0.45f
                        },
                )
            }
        }

        // Fade the stack into the top bar and the navigation bar rather than
        // ending it against a hard edge.
        val background = MaterialTheme.colorScheme.background
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(80.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(background, background.copy(alpha = 0f)),
                    ),
                ),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(130.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(background.copy(alpha = 0f), background),
                    ),
                ),
        )
    }
}

@Composable
private fun WalletCardFace(
    card: WalletCard,
    selected: Boolean,
    showCodePreview: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = walletGradient(card.type)
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(30.dp))
            .combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        ),
        shape = RoundedCornerShape(30.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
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
                    if (selected) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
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
                val cardSubtitle = sanitizedSubtitle(card)
                if (cardSubtitle.isNotBlank()) {
                    Text(
                        text = cardSubtitle,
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
                    if (showCodePreview) {
                        WalletBarcode(
                            code = card.code,
                            format = card.format,
                            modifier = Modifier
                                .width(112.dp)
                                .height(64.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .width(112.dp)
                                .height(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = stringResource(R.string.wallet_lock),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletStackPeek(
    card: WalletCard,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    walletGradient(card.type).map { it.copy(alpha = 0.72f) },
                ),
            )
            .clickable(onClick = onClick),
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
                        val cardSubtitle = sanitizedSubtitle(card)
                        if (cardSubtitle.isNotBlank()) {
                            Text(
                                text = cardSubtitle,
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
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(WalletCardType.Loyalty) }
    var format by rememberSaveable { mutableStateOf(WalletCodeFormat.QrCode) }
    var advancedOpen by rememberSaveable { mutableStateOf(false) }
    var formatManual by rememberSaveable { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val fabScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = tween(220),
        label = "walletAddExpand",
    )
    val fabAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(160),
        label = "walletAddFade",
    )
    val scanPrompt = stringResource(R.string.wallet_scan_prompt)
    val detectedLabel = stringResource(R.string.wallet_detected_format, format.label())
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            code = contents
            val scanned = WalletCodeFormat.fromName(result.formatName)
            format = if (scanned == WalletCodeFormat.Unknown) inferFormat(contents) else scanned
            formatManual = true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 560.dp)
                    .heightIn(max = 760.dp)
                    .graphicsLayer {
                        scaleX = fabScale
                        scaleY = fabScale
                        alpha = fabAlpha
                        transformOrigin = TransformOrigin(1f, 1f)
                    },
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
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(programNameLabel(type)) },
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
                    if (code.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = detectedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextButton(onClick = { advancedOpen = !advancedOpen }) {
                        Text(stringResource(R.string.wallet_advanced))
                        Icon(
                            if (advancedOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                        )
                    }
                    if (advancedOpen) {
                        Text(
                            text = stringResource(R.string.wallet_code_type),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WalletCodeFormat.entries
                                .filter { it != WalletCodeFormat.Unknown }
                                .forEach { option ->
                                    FilterChip(
                                        selected = format == option,
                                        onClick = {
                                            format = option
                                            formatManual = true
                                        },
                                        label = { Text(option.label()) },
                                    )
                                }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onSave(type, name, "", code, format) },
                        enabled = name.isNotBlank() && code.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.wallet_save))
                    }
                    Spacer(Modifier.height(8.dp))
                }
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
private fun programNameLabel(type: WalletCardType): String = stringResource(
    when (type) {
        WalletCardType.Loyalty, WalletCardType.Membership -> R.string.wallet_program_name
        WalletCardType.Other -> R.string.wallet_name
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
    return if (compact.length > 4) "•••• ${compact.takeLast(4)}" else "••••"
}

private fun sanitizedSubtitle(card: WalletCard): String {
    return card.subtitle.split("·")
        .map { it.trim() }
        .filterNot { part ->
            val digits = part.filter(Char::isDigit)
            digits.isNotEmpty() && part.all { it.isDigit() || it.isWhitespace() }
        }
        .joinToString(" · ")
}
