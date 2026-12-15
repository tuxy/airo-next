package com.tuxy.airo.feature.add

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.tuxy.airo.R
import com.tuxy.airo.core.model.BarcodeFormat
import com.tuxy.airo.core.model.BoardingPass
import com.tuxy.airo.core.model.BoardingPassParser
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.data.remote.FailureKind
import com.tuxy.airo.ui.components.AirlineMark
import com.tuxy.airo.ui.components.SegmentedTabs
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Two-step add flow: find the number, then pick the day. The date picker is a
 * separate sheet so the search step stays calm and the keyboard never fights
 * with the calendar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFlightDialog(
    viewModel: AddFlightViewModel,
    onDismiss: () -> Unit,
    onAdded: (com.tuxy.airo.core.model.Flight) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val boardingPass by viewModel.boardingPass.collectAsStateWithLifecycle()

    var step by rememberSaveable { mutableStateOf(0) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var selectedDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var friendOrFamily by rememberSaveable { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val fabScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = tween(220),
        label = "addFlightExpand",
    )
    val fabAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(160),
        label = "addFlightFade",
    )
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val invalidBoardingPass = stringResource(R.string.invalid_boarding_pass)
    val scanPrompt = stringResource(R.string.scan_prompt)

    // Reuses the same JourneyApps scanner and IATA BCBP parser as the ticket screen.
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            val parsed = BoardingPassParser.parse(
                rawInput = contents,
                format = BarcodeFormat.fromName(result.formatName),
            )
            if (parsed == null || !parsed.isUsable) {
                message = invalidBoardingPass
            } else {
                viewModel.setBoardingPass(parsed)
                viewModel.setQuery(parsed.carrier + parsed.flightNumber)
                parsed.travelDate?.let { selectedDate = it.toString() }
                message = null
                step = 1
            }
        }
    }

    fun launchScanner() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
            setPrompt(scanPrompt)
            setBeepEnabled(false)
            setOrientationLocked(false)
        }
        focusManager.clearFocus()
        keyboard?.hide()
        scanLauncher.launch(options)
    }

    val today = LocalDate.now()
    val date = runCatching { LocalDate.parse(selectedDate) }.getOrDefault(today)

    LaunchedEffect(step) {
        if (step == 0) {
            runCatching { focusRequester.requestFocus() }
        } else {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    LaunchedEffect(state) {
        when (val current = state) {
            is AddFlightState.Success -> onAdded(current.flight)
            AddFlightState.Duplicate -> message = "That flight is already in your list."
            AddFlightState.NoFlight -> message = "No flight found for that number and date."
            is AddFlightState.Error -> message = errorMessage(current)
            else -> Unit
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        dragHandle = null,
    ) {
        BackHandler(enabled = step == 1) { step = 0 }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .heightIn(max = 920.dp)
                    .fillMaxHeight(0.94f)
                    .graphicsLayer {
                        scaleX = fabScale
                        scaleY = fabScale
                        alpha = fabAlpha
                        transformOrigin = TransformOrigin(1f, 1f)
                    },
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                shadowElevation = 8.dp,
            ) {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                ),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (step == 1) {
                            IconButton(onClick = { step = 0 }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back),
                                )
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (step == 0) {
                                    stringResource(R.string.add_flight_title)
                                } else {
                                    stringResource(R.string.choose_date)
                                },
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = if (step == 0) {
                                    stringResource(R.string.search_flight_hint)
                                } else {
                                    stringResource(R.string.choose_date_hint)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_close),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                    ) {
                        Spacer(Modifier.height(8.dp))
                        AnimatedContent(
                            targetState = step,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "addStep",
                        ) { currentStep ->
                            if (currentStep == 0) {
                                SearchStep(
                                    query = query,
                                    recent = recent,
                                    history = history,
                                    settings = settings,
                                    suggestions = suggestions,
                                    focusRequester = focusRequester,
                                    onQueryChange = {
                                        viewModel.setQuery(it)
                                        message = null
                                    },
                                    onRecent = {
                                        viewModel.setQuery(it)
                                        step = 1
                                    },
                                    onHistory = { flight -> onAdded(flight) },
                                    onSuggestion = {
                                        viewModel.setQuery(it)
                                    },
                                    onNext = {
                                        if (query.trim().length < 3) {
                                            message = "Enter a flight number."
                                        } else {
                                            step = 1
                                        }
                                    },
                                    onScan = { launchScanner() },
                                )
                            } else {
                                DateStep(
                                    query = query,
                                    date = date,
                                    boardingPass = boardingPass,
                                    friendOrFamily = friendOrFamily,
                                    onFriendOrFamilyChange = { friendOrFamily = it },
                                    onChangeDate = { showDatePicker = true },
                                    quickDate = { chosen -> selectedDate = chosen.toString() },
                                )
                            }
                        }

                        if (message != null) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ) {
                                Text(
                                    text = message.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state is AddFlightState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.padding(6.dp))
                            Text(
                                text = stringResource(R.string.adding_flight),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.cancel))
                            }
                            Spacer(Modifier.padding(4.dp))
                            androidx.compose.material3.Button(
                                onClick = {
                                    if (step == 0) {
                                        if (query.trim().length < 3) {
                                            message = "Enter a flight number."
                                        } else {
                                            step = 1
                                        }
                                    } else {
                                        viewModel.add(query, date, isFriendOrFamily = friendOrFamily)
                                    }
                                },
                                enabled = query.trim().length >= 3,
                            ) {
                                Icon(
                                    if (step == 0) {
                                        Icons.AutoMirrored.Filled.ArrowForward
                                    } else {
                                        Icons.Filled.Add
                                    },
                                    contentDescription = null,
                                )
                                Spacer(Modifier.padding(3.dp))
                                Text(
                                    if (step == 0) {
                                        stringResource(R.string.done)
                                    } else {
                                        stringResource(R.string.add_to_my_flights)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = remember { FlightSelectableDates(today) },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            selectedDate = Instant.ofEpochMilli(it)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toString()
                        }
                        showDatePicker = false
                    },
                ) { Text(stringResource(R.string.done)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun SearchStep(
    query: String,
    recent: List<String>,
    history: List<com.tuxy.airo.core.model.Flight>,
    settings: Settings,
    suggestions: List<com.tuxy.airo.core.model.Airline>,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onRecent: (String) -> Unit,
    onHistory: (com.tuxy.airo.core.model.Flight) -> Unit,
    onSuggestion: (String) -> Unit,
    onNext: () -> Unit,
    onScan: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        placeholder = { Text(stringResource(R.string.search_flight_hint)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            imeAction = ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onNext = { onNext() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )

    Spacer(Modifier.height(14.dp))
    OutlinedButton(
        onClick = onScan,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
    ) {
        Icon(Icons.Filled.QrCode, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.scan_boarding_pass))
    }

    if (history.isNotEmpty() && query.isBlank()) {
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.history).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            history.forEach { flight ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable { onHistory(flight) }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    com.tuxy.airo.ui.components.AirlineMark(flight.airline, size = 34)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(flight.callSign, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${flight.origin.iata} to ${flight.destination.iata}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (flight.isFriendOrFamily) {
                            com.tuxy.airo.ui.components.InfoChip(
                                text = stringResource(R.string.friend_or_family),
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            AiroTime.formatDateShort(flight.departureDate),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            AiroTime.formatTime(flight.localDeparture, settings.use24Hour),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (suggestions.isNotEmpty()) {
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.airline_suggestions).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        suggestions.forEach { airline ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { onSuggestion(airline.iata) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AirlineMark(airline, size = 32)
                Spacer(Modifier.padding(5.dp))
                Column(Modifier.weight(1f)) {
                    Text(airline.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        airline.iata,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }

    if (query.isNotBlank() && suggestions.isEmpty()) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.no_suggestions),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    }
}

@Composable
private fun DateStep(
    query: String,
    date: LocalDate,
    boardingPass: BoardingPass?,
    friendOrFamily: Boolean,
    onFriendOrFamilyChange: (Boolean) -> Unit,
    onChangeDate: () -> Unit,
    quickDate: (LocalDate) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onChangeDate),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = query.trim().uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = AiroTime.formatDateLong(date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.choose_date),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }

    if (boardingPass != null) {
        Spacer(Modifier.height(12.dp))
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.QrCode, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.boarding_pass),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = boardingPass.carrier + boardingPass.flightNumber +
                            " · " + boardingPass.routeLabel,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    Text(
        text = stringResource(R.string.history).uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val today = LocalDate.now()
        listOf(
            today to stringResource(R.string.today),
            today.plusDays(1) to stringResource(R.string.tomorrow),
            today.plusDays(7) to "+7d",
            today.plusDays(14) to "+14d",
        ).forEach { (value, label) ->
            InputChip(
                selected = value == date,
                onClick = { quickDate(value) },
                label = { Text(label) },
            )
        }
    }

    Spacer(Modifier.height(20.dp))
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable { onFriendOrFamilyChange(!friendOrFamily) },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.friend_or_family),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(R.string.friend_or_family_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = friendOrFamily,
                onCheckedChange = onFriendOrFamilyChange,
            )
        }
    }

    }
}

private class FlightSelectableDates(private val today: LocalDate) :
    androidx.compose.material3.SelectableDates {
    private val min = today.minusMonths(8).toEpochDay()
    private val max = today.plusMonths(8).toEpochDay()

    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val day = Instant.ofEpochMilli(utcTimeMillis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .toEpochDay()
        return day in min..max
    }

    override fun isSelectableYear(year: Int): Boolean =
        year in today.minusMonths(8).year..today.plusMonths(8).year
}

private fun errorMessage(state: AddFlightState.Error): String = when (state.kind) {
    FailureKind.Unauthorized -> "The API key was rejected. Check Settings → Flight data."
    FailureKind.Forbidden -> "This key is not allowed to use that endpoint."
    FailureKind.NotFound -> "The flight service endpoint was not found."
    FailureKind.RateLimited -> "The flight service rate limit was reached. Try again later."
    FailureKind.Server -> "The flight service is temporarily unavailable."
    FailureKind.Network, FailureKind.Timeout -> "Network error. Check your connection."
    FailureKind.NotConfigured -> "Add an API endpoint in Settings → Flight data."
    FailureKind.InvalidUrl -> state.detail ?: "Check the flight number."
    FailureKind.Parse -> "The service returned an unexpected response."
    FailureKind.Unknown -> "Something went wrong."
}

