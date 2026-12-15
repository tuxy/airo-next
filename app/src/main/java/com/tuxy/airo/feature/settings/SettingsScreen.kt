package com.tuxy.airo.feature.settings

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.LocalActivity
import androidx.core.app.ActivityCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AirplaneTicket
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tuxy.airo.BuildConfig
import com.tuxy.airo.R
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.remote.ApiProvider
import com.tuxy.airo.data.prefs.DateOrder
import com.tuxy.airo.data.prefs.RefreshMode
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.data.prefs.TemperatureUnit
import com.tuxy.airo.data.prefs.ThemeMode
import com.tuxy.airo.ui.components.AiroCard
import com.tuxy.airo.ui.components.AiroTopBar
import com.tuxy.airo.ui.components.SegmentedTabs
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

@SuppressLint("BatteryLife")
@Composable
fun SettingsScreen(
    settings: Settings,
    lastRefresh: Instant?,
    nextRefresh: Instant?,
    workerStatus: String,
    cacheCount: Int,
    isTesting: Boolean,
    hasLegacyDatabase: Boolean,
    event: SettingsEvent?,
    onDismissEvent: () -> Unit,
    onSetProvider: (ApiProvider) -> Unit,
    onSelfHostedUrl: (String) -> Unit,
    onDirectUrl: (String) -> Unit,
    onDirectKey: (String) -> Unit,
    onSetRefreshMode: (RefreshMode) -> Unit,
    onSetInterval: (Int) -> Unit,
    onSetAlerts: (Boolean) -> Unit,
    onSetLead: (Int) -> Unit,
    onSetChangeAlerts: (Boolean) -> Unit,
    onSetQuietHours: (Boolean) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetPureBlack: (Boolean) -> Unit,
    onSet24Hour: (Boolean) -> Unit,
    onSetTemperature: (TemperatureUnit) -> Unit,
    onSetDateOrder: (DateOrder) -> Unit,
    onSetIncludeTickets: (Boolean) -> Unit,
    onSetWalletLock: (Boolean) -> Unit,
    onTestConnection: () -> Unit,
    onRefreshNow: () -> Unit,
    onExportBackup: (Uri, Boolean) -> Unit,
    onImportBackup: (Uri, Boolean) -> Unit,
    onExportCalendar: (Uri) -> Unit,
    onClearAll: () -> Unit,
    onClearWeather: () -> Unit,
    onImportLegacy: () -> Unit,
    onDismissLegacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val activity = LocalActivity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbar = remember { SnackbarHostState() }
    val notificationPermissionMessage = stringResource(R.string.notification_permission_needed)
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    var confirmClear by remember { mutableStateOf(false) }
    var exportIncludeTickets by remember { mutableStateOf(settings.includeTicketsInBackup) }
    var pendingWalletLock by remember { mutableStateOf<Boolean?>(null) }
    val walletLockTitle = stringResource(R.string.wallet_lock_title)
    val walletLockBody = stringResource(R.string.wallet_lock_body)
    val walletLockNeedsDevice = stringResource(R.string.wallet_lock_needs_device)
    val walletLockAuth = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val requested = pendingWalletLock
        pendingWalletLock = null
        if (result.resultCode == Activity.RESULT_OK && requested != null) {
            onSetWalletLock(requested)
        }
    }
    fun requestWalletLock(enabled: Boolean) {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard?.isDeviceSecure != true) {
            scope.launch { snackbar.showSnackbar(walletLockNeedsDevice) }
            return
        }
        val intent = keyguard.createConfirmDeviceCredentialIntent(walletLockTitle, walletLockBody)
        if (intent == null) {
            onSetWalletLock(enabled)
        } else {
            pendingWalletLock = enabled
            walletLockAuth.launch(intent)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let { onExportBackup(it, exportIncludeTickets) } }
    var showImportChoice by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let {
            pendingImportUri = it
            showImportChoice = true
        }
    }
    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar"),
    ) { uri -> uri?.let(onExportCalendar) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            scope.launch {
                snackbar.showSnackbar(notificationPermissionMessage)
            }
        }
    }

    var batteryUnrestricted by remember {
        mutableStateOf(
            (context.getSystemService(android.content.Context.POWER_SERVICE) as? PowerManager)
                ?.isIgnoringBatteryOptimizations(context.packageName) == true,
        )
    }
    var exactAlarmsAllowed by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                (context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager)
                    ?.canScheduleExactAlarms() == true,
        )
    }
    var permissionAskedOnce by rememberSaveable { mutableStateOf(false) }
    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryUnrestricted =
                    (context.getSystemService(android.content.Context.POWER_SERVICE) as? PowerManager)
                        ?.isIgnoringBatteryOptimizations(context.packageName) == true
                notificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                exactAlarmsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    (context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager)
                        ?.canScheduleExactAlarms() == true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val latestEvent by rememberUpdatedState(event)
    LaunchedEffect(Unit) {
        snapshotFlow { latestEvent }.filterNotNull().collect { currentEvent ->
            onDismissEvent()
            val message = when (currentEvent) {
                is SettingsEvent.BackupExported -> "Saved · ${currentEvent.count} flights"
                is SettingsEvent.BackupImported -> "Imported · ${currentEvent.count} flights"
                SettingsEvent.BackupEmpty -> "Nothing to export"
                SettingsEvent.BackupFailed -> "Could not read or write that file"
                is SettingsEvent.LegacyImported -> "Imported ${currentEvent.count} flights from Airo 1"
                SettingsEvent.LegacyEmpty -> "No flights found in the old database"
                SettingsEvent.DataCleared -> "All data deleted"
                SettingsEvent.CacheCleared -> "Weather cache cleared"
                is SettingsEvent.ConnectionTested ->
                    if (currentEvent.ok) "Connection works" else "Could not reach the flight service"
            }
            snackbar.showSnackbar(message)
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.clear_data_title)) },
            text = { Text(stringResource(R.string.clear_data_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    },
                ) { Text(stringResource(R.string.clear_data_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showImportChoice) {
        AlertDialog(
            onDismissRequest = { showImportChoice = false },
            title = { Text(stringResource(R.string.restore_title)) },
            text = { Text(stringResource(R.string.restore_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showImportChoice = false
                        pendingImportUri?.let { onImportBackup(it, false) }
                    },
                ) { Text(stringResource(R.string.merge)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showImportChoice = false
                        pendingImportUri?.let { onImportBackup(it, true) }
                    },
                ) { Text(stringResource(R.string.replace)) }
            },
        )
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            AiroTopBar(
                title = stringResource(R.string.settings),
                subtitle = stringResource(R.string.settings_subtitle),
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 110.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (hasLegacyDatabase) {
                    item("legacy") {
                        LegacyCard(onImport = onImportLegacy, onDismiss = onDismissLegacy)
                    }
                }

                item("source") {
                    SettingsGroup(
                        title = stringResource(R.string.data_source),
                        icon = Icons.Filled.CloudDownload,
                    ) {
                        ProviderChooser(settings.provider, onSetProvider)
                        when (settings.provider) {
                            ApiProvider.Public -> Unit
                            ApiProvider.SelfHosted -> {
                                SettingsTextField(
                                    label = stringResource(R.string.endpoint_url),
                                    value = settings.selfHostedUrl,
                                    placeholder = stringResource(R.string.endpoint_url_hint),
                                    onValueChange = onSelfHostedUrl,
                                )
                            }
                            ApiProvider.Direct -> {
                                Text(
                                    stringResource(R.string.api_provider_direct_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                SettingsTextField(
                                    label = stringResource(R.string.endpoint_url),
                                    value = settings.directUrl,
                                    placeholder = "https://aerodatabox.p.rapidapi.com/",
                                    onValueChange = onDirectUrl,
                                )
                                SettingsTextField(
                                    label = stringResource(R.string.api_key),
                                    value = settings.directKey,
                                    placeholder = stringResource(R.string.api_key_hint),
                                    password = true,
                                    onValueChange = onDirectKey,
                                )
                                Text(
                                    stringResource(R.string.api_key_help),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    scope.launch {
                                        delay(120)
                                        onTestConnection()
                                    }
                                },
                                enabled = !isTesting,
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.Filled.Link, contentDescription = null)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isTesting) {
                                        stringResource(R.string.testing_connection)
                                    } else {
                                        stringResource(R.string.test_connection)
                                    },
                                )
                            }
                        }
                    }
                }

                item("refresh") {
                    SettingsGroup(
                        title = stringResource(R.string.refresh_section),
                        icon = Icons.Filled.Schedule,
                    ) {
                        SegmentedTabs(
                            options = listOf(
                                stringResource(R.string.refresh_mode_adaptive),
                                stringResource(R.string.refresh_mode_fixed),
                            ),
                            selectedIndex = if (settings.refreshMode == RefreshMode.Adaptive) 0 else 1,
                            onSelect = {
                                onSetRefreshMode(if (it == 0) RefreshMode.Adaptive else RefreshMode.Fixed)
                            },
                        )
                        Text(
                            text = if (settings.refreshMode == RefreshMode.Adaptive) {
                                stringResource(R.string.refresh_adaptive_desc)
                            } else {
                                stringResource(R.string.refresh_fixed_desc, settings.fixedIntervalHours)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (settings.refreshMode == RefreshMode.Fixed) {
                            IntervalSlider(settings.fixedIntervalHours, onSetInterval)
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.settings_last_checked),
                            value = lastRefresh?.let {
                                AiroTime.formatDateTime(it, ZoneId.systemDefault(), settings.use24Hour)
                            } ?: stringResource(R.string.never),
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.settings_next_check),
                            value = nextRefresh?.let { AiroTime.formatRelative(it) }
                                ?: stringResource(R.string.not_scheduled),
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.settings_scheduler),
                            value = workerStatusLabel(workerStatus),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onRefreshNow) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.refresh_now))
                            }
                        }
                        Text(
                            text = stringResource(R.string.refresh_paused_no_flights),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }

                item("notifications") {
                    SettingsGroup(
                        title = stringResource(R.string.notifications),
                        icon = Icons.Filled.Notifications,
                    ) {
                        SettingSwitch(
                            title = stringResource(R.string.alerts_enabled),
                            subtitle = stringResource(R.string.alerts_enabled_desc),
                            checked = settings.alertsEnabled,
                            onCheckedChange = onSetAlerts,
                        )
                        if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.notification_permission_needed),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        val permanentlyDenied = permissionAskedOnce &&
                                            activity != null &&
                                            !ActivityCompat.shouldShowRequestPermissionRationale(
                                                activity,
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            )
                                        if (permanentlyDenied) {
                                            runCatching {
                                                activity?.startActivity(
                                                    Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                        .putExtra(
                                                            AndroidSettings.EXTRA_APP_PACKAGE,
                                                            context.packageName,
                                                        ),
                                                )
                                            }
                                        } else {
                                            permissionAskedOnce = true
                                            notificationPermissionLauncher.launch(
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            )
                                        }
                                    },
                                ) {
                                    Text(
                                        stringResource(
                                            if (permissionAskedOnce &&
                                                activity != null &&
                                                !ActivityCompat.shouldShowRequestPermissionRationale(
                                                    activity,
                                                    Manifest.permission.POST_NOTIFICATIONS,
                                                )
                                            ) {
                                                R.string.open_app_settings
                                            } else {
                                                R.string.allow
                                            },
                                        ),
                                    )
                                }
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmsAllowed) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.exact_alarms_needed),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            activity?.startActivity(
                                                Intent(
                                                    AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                    Uri.parse("package:" + context.packageName),
                                                ),
                                            )
                                        }
                                    },
                                ) { Text(stringResource(R.string.allow)) }
                            }
                        }
                        LeadTimeChooser(settings.leadHours, onSetLead)
                        SettingSwitch(
                            title = stringResource(R.string.change_alerts),
                            subtitle = stringResource(R.string.change_alerts_desc),
                            checked = settings.changeAlerts,
                            onCheckedChange = onSetChangeAlerts,
                        )
                        SettingSwitch(
                            title = stringResource(R.string.quiet_hours),
                            subtitle = stringResource(
                                R.string.quiet_hours_range,
                                "22:00",
                                "07:00",
                            ),
                            checked = settings.quietHoursEnabled,
                            onCheckedChange = onSetQuietHours,
                        )
                    }
                }

                item("battery") {
                    SettingsGroup(
                        title = stringResource(R.string.battery_section),
                        icon = Icons.Filled.BatterySaver,
                    ) {
                        if (batteryUnrestricted) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.battery_unrestricted),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        } else {
                            Text(
                                stringResource(R.string.battery_optimization_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(
                                            AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                            "package:${context.packageName}".toUri(),
                                        )
                                        runCatching { activity?.startActivity(intent) }
                                    },
                                ) { Text(stringResource(R.string.battery_grant)) }
                            }
                        }
                        Text(
                            text = stringResource(R.string.battery_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }

                item("appearance") {
                    SettingsGroup(
                        title = stringResource(R.string.appearance),
                        icon = Icons.Filled.Palette,
                    ) {
                        Text(
                            stringResource(R.string.theme),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SegmentedTabs(
                            options = listOf(
                                stringResource(R.string.theme_system),
                                stringResource(R.string.theme_light),
                                stringResource(R.string.theme_dark),
                            ),
                            selectedIndex = when (settings.themeMode) {
                                ThemeMode.System -> 0
                                ThemeMode.Light -> 1
                                ThemeMode.Dark -> 2
                            },
                            onSelect = {
                                onSetTheme(
                                    when (it) {
                                        1 -> ThemeMode.Light
                                        2 -> ThemeMode.Dark
                                        else -> ThemeMode.System
                                    },
                                )
                            },
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            SettingSwitch(
                                title = stringResource(R.string.dynamic_color),
                                subtitle = stringResource(R.string.dynamic_color_desc),
                                checked = settings.dynamicColor,
                                onCheckedChange = onSetDynamicColor,
                            )
                        }
                        SettingSwitch(
                            title = stringResource(R.string.amoled),
                            subtitle = stringResource(R.string.amoled_desc),
                            checked = settings.pureBlack,
                            onCheckedChange = onSetPureBlack,
                        )
                        SettingSwitch(
                            title = stringResource(R.string.time_format),
                            subtitle = "24-hour clock",
                            checked = settings.use24Hour,
                            onCheckedChange = onSet24Hour,
                        )
                        Text(
                            stringResource(R.string.temperature_unit),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SegmentedTabs(
                            options = listOf(
                                stringResource(R.string.celsius),
                                stringResource(R.string.fahrenheit),
                            ),
                            selectedIndex = if (settings.temperatureUnit == TemperatureUnit.Celsius) 0 else 1,
                            onSelect = {
                                onSetTemperature(
                                    if (it == 0) TemperatureUnit.Celsius else TemperatureUnit.Fahrenheit,
                                )
                            },
                        )
                    }
                }

                item("data") {
                    SettingsGroup(
                        title = stringResource(R.string.data_privacy),
                        icon = Icons.Filled.Security,
                    ) {
                        Text(
                            stringResource(R.string.privacy_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SettingSwitch(
                            title = stringResource(R.string.backup_include_tickets),
                            subtitle = stringResource(R.string.backup_include_tickets_desc),
                            checked = settings.includeTicketsInBackup,
                            onCheckedChange = onSetIncludeTickets,
                        )
                        SettingSwitch(
                            title = stringResource(R.string.wallet_lock),
                            subtitle = stringResource(R.string.wallet_lock_desc),
                            checked = settings.walletBiometricLock,
                            onCheckedChange = ::requestWalletLock,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    exportIncludeTickets = settings.includeTicketsInBackup
                                    exportLauncher.launch("airo-backup.json")
                                },
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.export_data))
                            }
                            OutlinedButton(
                                onClick = {
                                    importLauncher.launch(
                                        arrayOf("application/json", "application/octet-stream", "*/*"),
                                    )
                                },
                            ) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.import_data))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { calendarLauncher.launch("airo-flights.ics") }) {
                                Icon(Icons.Filled.Download, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.export_ics))
                            }
                            OutlinedButton(onClick = { confirmClear = true }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stringResource(R.string.clear_data),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.cache_size_value, cacheCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = onClearWeather,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            ) {
                                Text(stringResource(R.string.clear_cache))
                            }
                        }
                    }
                }

                item("about") {
                    SettingsGroup(
                        title = stringResource(R.string.about),
                        icon = Icons.Filled.Info,
                    ) {
                        DiagnosticRow(
                            label = stringResource(R.string.version_label),
                            value = BuildConfig.VERSION_NAME,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.sources),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.source_flight_data),
                            value = "AeroDataBox / AiroAPI",
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.source_airports),
                            value = "OurAirports",
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.source_weather),
                            value = "aviationweather.gov",
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.source_maps),
                            value = "OpenFreeMap · OSM",
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                "https://github.com/tuxy/airo-next".toUri(),
                                            ),
                                        )
                                    }
                                },
                            ) { Text(stringResource(R.string.source_code)) }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                "https://github.com/tuxy/airo-next/blob/main/LICENSE".toUri(),
                                            ),
                                        )
                                    }
                                },
                            ) { Text(stringResource(R.string.licenses)) }
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }
}

@Composable
private fun ProviderChooser(selected: ApiProvider, onSelect: (ApiProvider) -> Unit) {
    Column {
        ProviderRow(
            label = stringResource(R.string.api_provider_public),
            description = stringResource(R.string.api_provider_public_desc),
            selected = selected == ApiProvider.Public,
            onClick = { onSelect(ApiProvider.Public) },
        )
        ProviderRow(
            label = stringResource(R.string.api_provider_self),
            description = stringResource(R.string.api_provider_self_desc),
            selected = selected == ApiProvider.SelfHosted,
            onClick = { onSelect(ApiProvider.SelfHosted) },
        )
        ProviderRow(
            label = stringResource(R.string.api_provider_direct),
            description = stringResource(R.string.api_provider_direct_desc),
            selected = selected == ApiProvider.Direct,
            onClick = { onSelect(ApiProvider.Direct) },
        )
    }
}

@Composable
private fun ProviderRow(
    label: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    AiroCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.padding(start = 8.dp, end = 2.dp),
        )
    }
}

@Composable
private fun SettingsTextField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    password: Boolean = false,
) {
    var local by remember { mutableStateOf(value) }
    var focused by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    val latestLocal by rememberUpdatedState(local)
    val latestValue by rememberUpdatedState(value)
    LaunchedEffect(value) {
        if (!focused && !dirty) local = value
    }
    LaunchedEffect(value, local) {
        if (value == local) dirty = false
    }
    LaunchedEffect(local) {
        if (!dirty || local == latestValue) return@LaunchedEffect
        delay(400)
        if (dirty && local != latestValue) onValueChange(local)
    }
    DisposableEffect(Unit) {
        onDispose {
            if (dirty && latestLocal != latestValue) onValueChange(latestLocal)
        }
    }
    OutlinedTextField(
        value = local,
        onValueChange = {
            local = it
            dirty = true
        },
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { state ->
                focused = state.isFocused
                if (!state.isFocused && dirty && local != latestValue) {
                    onValueChange(local)
                    dirty = false
                }
            },
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
    )
}

@Composable
private fun IntervalSlider(hours: Int, onSet: (Int) -> Unit) {
    var local by remember(hours) { mutableFloatStateOf(hours.toFloat()) }
    Column {
        Text(
            stringResource(R.string.refresh_interval_hours, local.roundToInt()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onSet(local.roundToInt().coerceIn(1, 168)) },
            valueRange = 1f..48f,
        )
    }
}

@Composable
private fun LeadTimeChooser(selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Text(
            stringResource(R.string.lead_time),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 4, 6, 12, 24, 48).forEach { hours ->
                FilterChip(
                    selected = selected == hours,
                    onClick = { onSelect(hours) },
                    label = { Text("${hours}h") },
                )
            }
        }
    }
}

@Composable
private fun workerStatusLabel(value: String): String = when (value) {
    "NoUpcomingFlights", "paused" -> stringResource(R.string.paused)
    "ActiveFlight" -> stringResource(R.string.in_flight)
    "DepartureWithinHour" -> stringResource(R.string.departs_soon)
    "DepartureToday" -> stringResource(R.string.departure_today)
    "DepartureThisWeek" -> stringResource(R.string.departure_this_week)
    "DepartureLater" -> stringResource(R.string.departure_later)
    "FixedInterval" -> stringResource(R.string.refresh_mode_fixed)
    "idle", "" -> stringResource(R.string.idle)
    else -> value
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LegacyCard(onImport: () -> Unit, onDismiss: () -> Unit) {
    AiroCard(color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.AirplaneTicket,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.legacy_import_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.legacy_import_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onImport) { Text(stringResource(R.string.legacy_import_yes)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.legacy_import_no)) }
            }
        }
    }
}
