package com.tuxy.airo.feature.shell

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.data.prefs.NavigationMode
import com.tuxy.airo.data.prefs.ThemeMode
import com.tuxy.airo.di.AppContainer
import com.tuxy.airo.feature.add.AddFlightDialog
import com.tuxy.airo.feature.board.FlightBoardDialog
import com.tuxy.airo.feature.add.AddFlightState
import com.tuxy.airo.feature.add.AddFlightViewModel
import com.tuxy.airo.feature.details.DetailsNotice
import com.tuxy.airo.feature.details.DetailsViewModel
import com.tuxy.airo.feature.details.FlightDetailsScreen
import com.tuxy.airo.feature.flights.FlightsNotice
import com.tuxy.airo.feature.flights.FlightsScreen
import com.tuxy.airo.feature.flights.FlightsViewModel
import com.tuxy.airo.feature.settings.SettingsScreen
import com.tuxy.airo.feature.settings.SettingsViewModel
import com.tuxy.airo.feature.wallet.WalletScreen
import com.tuxy.airo.feature.wallet.WalletViewModel
import com.tuxy.airo.feature.stats.StatsScreen
import com.tuxy.airo.feature.stats.StatsViewModel
import com.tuxy.airo.feature.ticket.TicketDialog
import com.tuxy.airo.ui.components.EmptyState
import com.tuxy.airo.ui.theme.AiroTheme
import kotlinx.coroutines.launch

private enum class RootTab(val labelRes: Int) {
    Flights(R.string.nav_flights),
    Journey(R.string.nav_stats),
    Wallet(R.string.nav_wallet),
    Settings(R.string.nav_settings),
}

@Composable
fun AiroRoot(container: AppContainer, initialFlightId: Long? = null) {
    val settings by container.settings.settings
        .collectAsStateWithLifecycle(initialValue = Settings())

    val dark = when (settings.themeMode) {
        ThemeMode.System -> androidx.compose.foundation.isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }

    AiroTheme(
        darkTheme = dark,
        dynamicColor = settings.dynamicColor,
        pureBlack = settings.pureBlack,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxWidth < 600.dp
            val expanded = maxWidth >= 840.dp
            var tab by rememberSaveable { mutableStateOf(0) }
            val navMode = settings.navigationMode
            val sectionsSwipe = navMode == NavigationMode.Sections
            val flightsSwipe = navMode == NavigationMode.Flights
            val rootPager = rememberPagerState(pageCount = { RootTab.entries.size })
            val rootScope = rememberCoroutineScope()

            fun selectTab(index: Int) {
                tab = index
                if (sectionsSwipe) {
                    rootScope.launch { rootPager.animateScrollToPage(index) }
                }
            }

            LaunchedEffect(rootPager.currentPage, sectionsSwipe) {
                if (sectionsSwipe && tab != rootPager.currentPage) {
                    tab = rootPager.currentPage
                }
            }
            LaunchedEffect(sectionsSwipe) {
                if (sectionsSwipe && rootPager.currentPage != tab) {
                    rootPager.scrollToPage(tab)
                }
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (compact) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                            RootTab.entries.forEachIndexed { index, item ->
                                NavigationBarItem(
                                    selected = tab == index,
                                    onClick = { selectTab(index) },
                                    icon = {
                                        Icon(
                                            when (item) {
                                                RootTab.Flights -> Icons.Filled.FlightTakeoff
                                                RootTab.Journey -> Icons.Filled.Public
                                                RootTab.Wallet -> Icons.Filled.AccountBalanceWallet
                                                RootTab.Settings -> Icons.Filled.Settings
                                            },
                                            contentDescription = null,
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    if (!compact) {
                        AiroNavigationRail(
                            selected = tab,
                            onSelect = { selectTab(it) },
                            expanded = expanded,
                        )
                    }
                    Box(Modifier.fillMaxSize()) {
                        if (sectionsSwipe) {
                            HorizontalPager(
                                state = rootPager,
                                modifier = Modifier.fillMaxSize(),
                                beyondViewportPageCount = 1,
                            ) { index ->
                                RootContent(
                                    tab = RootTab.entries[index],
                                    container = container,
                                    initialFlightId = initialFlightId,
                                    flightsSwipe = flightsSwipe,
                                    onOpenJourney = { selectTab(1) },
                                )
                            }
                        } else {
                            AnimatedContent(
                                targetState = tab,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "rootTab",
                            ) { current ->
                                RootContent(
                                    tab = RootTab.entries[current],
                                    container = container,
                                    initialFlightId = initialFlightId,
                                    flightsSwipe = flightsSwipe,
                                    onOpenJourney = { selectTab(1) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RootContent(
    tab: RootTab,
    container: AppContainer,
    initialFlightId: Long?,
    flightsSwipe: Boolean,
    onOpenJourney: () -> Unit,
) {
    when (tab) {
        RootTab.Flights -> FlightsTab(
            container = container,
            initialFlightId = initialFlightId,
            onOpenJourney = onOpenJourney,
            swipeFlights = flightsSwipe,
        )
        RootTab.Journey -> CenteredContent { StatsTab(container) }
        RootTab.Wallet -> CenteredContent { WalletTab(container) }
        RootTab.Settings -> CenteredContent { SettingsTab(container) }
    }
}

@Composable
private fun CenteredContent(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxWidth(),
        ) {
            content()
        }
    }
}

@Composable
private fun AiroNavigationRail(
    selected: Int,
    onSelect: (Int) -> Unit,
    expanded: Boolean,
) {
    NavigationRail(
        modifier = Modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        header = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(vertical = 12.dp),
            ) {
                Icon(
                    Icons.Filled.Flight,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp),
                )
            }
        },
    ) {
        Spacer(Modifier.size(8.dp))
        RootTab.entries.forEachIndexed { index, item ->
            NavigationRailItem(
                selected = selected == index,
                onClick = { onSelect(index) },
                icon = {
                    Icon(
                        when (item) {
                            RootTab.Flights -> Icons.Filled.FlightTakeoff
                            RootTab.Journey -> Icons.Filled.Public
                            RootTab.Wallet -> Icons.Filled.AccountBalanceWallet
                            RootTab.Settings -> Icons.Filled.Settings
                        },
                        contentDescription = null,
                    )
                },
                label = if (expanded) {
                    { Text(stringResource(item.labelRes)) }
                } else {
                    null
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun FlightsTab(
    container: AppContainer,
    initialFlightId: Long? = null,
    onOpenJourney: () -> Unit = {},
    swipeFlights: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val snackbar = remember { SnackbarHostState() }
    val itineraryShareTitle = stringResource(R.string.itinerary_share_title)
    val itineraryCopiedText = stringResource(R.string.itinerary_copied)

    val flightsViewModel: FlightsViewModel = viewModel(
        factory = remember(container) {
            FlightsViewModel.Factory(
                container.repository,
                container.settings,
                container.refreshScheduler,
            )
        },
    )
    val addViewModel: AddFlightViewModel = viewModel(
        factory = remember(container) {
            AddFlightViewModel.Factory(container.repository, container.settings)
        },
    )

    val flights by flightsViewModel.flights.collectAsStateWithLifecycle()
    val settings by flightsViewModel.settings.collectAsStateWithLifecycle()
    val isRefreshing by flightsViewModel.isRefreshing.collectAsStateWithLifecycle()
    val notice by flightsViewModel.notice.collectAsStateWithLifecycle()

    var addOpen by rememberSaveable { mutableStateOf(false) }
    var ticketFlightId by rememberSaveable { mutableStateOf<Long?>(null) }
    var boardAirportCode by rememberSaveable { mutableStateOf<String?>(null) }

    val navigator = rememberListDetailPaneScaffoldNavigator<Long>()
    val selectedId = navigator.currentDestination?.contentKey

    var deepLinkHandled by rememberSaveable(initialFlightId) { mutableStateOf(false) }
    LaunchedEffect(initialFlightId, flights, deepLinkHandled) {
        if (!deepLinkHandled && initialFlightId != null &&
            flights.any { it.id == initialFlightId }
        ) {
            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, initialFlightId)
            deepLinkHandled = true
        }
    }
    val canNavigateBack = navigator.canNavigateBack()
    BackHandler(canNavigateBack) {
        scope.launch { navigator.navigateBack() }
    }

    val notificationsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(notice) {
        when (notice) {
            FlightsNotice.Refreshed -> snackbar.showSnackbar("Flights refreshed")
            FlightsNotice.PartialFailure -> snackbar.showSnackbar("Some flights could not be updated")
            FlightsNotice.Failed -> snackbar.showSnackbar("Could not refresh flights")
            null -> Unit
        }
        if (notice != null) flightsViewModel.clearNotice()
    }

    // On wide layouts, select the next flight automatically so the right pane
    // is never a dead end. Compact layouts stay on the list until tapped.
    val expanded = navigator.scaffoldDirective.maxHorizontalPartitions > 1
    LaunchedEffect(expanded, flights) {
        if (expanded && navigator.currentDestination == null) {
            val next = flights.filter { it.isUpcoming() }.minByOrNull { it.effectiveDeparture }
                ?: flights.maxByOrNull { it.effectiveDeparture }
            next?.let {
                navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, it.id)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavigableListDetailPaneScaffold(
            navigator = navigator,
            listPane = {
                AnimatedPane {
                    FlightsScreen(
                        flights = flights,
                        settings = settings,
                        isRefreshing = isRefreshing,
                        onRefresh = flightsViewModel::refreshAll,
                        onSelect = { flight ->
                            scope.launch {
                                navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, flight.id)
                            }
                        },
                        onAdd = { addOpen = true },
                        onOpenJourney = onOpenJourney,
                        selectedFlightId = selectedId ?: if (
                            navigator.scaffoldDirective.maxHorizontalPartitions > 1
                        ) {
                            flights.filter { it.isUpcoming() }
                                .minByOrNull { it.effectiveDeparture }?.id
                                ?: flights.maxByOrNull { it.effectiveDeparture }?.id
                        } else {
                            null
                        },
                        showHero = navigator.scaffoldDirective.maxHorizontalPartitions == 1,
                        swipeEnabled = swipeFlights,
                    )
                }
            },
            detailPane = {
                AnimatedPane {
                    val fallbackId = if (navigator.scaffoldDirective.maxHorizontalPartitions > 1) {
                        flights.filter { it.isUpcoming() }
                            .minByOrNull { it.effectiveDeparture }?.id
                            ?: flights.maxByOrNull { it.effectiveDeparture }?.id
                    } else {
                        null
                    }
                    val currentId = navigator.currentDestination?.contentKey ?: fallbackId
                    if (currentId == null) {
                        DetailPlaceholder()
                    } else {
                        key(currentId) {
                            val detailsViewModel: DetailsViewModel = viewModel(
                                key = "details-$currentId",
                                factory = remember(currentId, container) {
                                    DetailsViewModel.Factory(
                                        currentId,
                                        container.repository,
                                        container.weather,
                                        container.settings,
                                    )
                                },
                            )
                            val flight by detailsViewModel.flight.collectAsStateWithLifecycle()
                            val detailSettings by detailsViewModel.settings
                                .collectAsStateWithLifecycle()
                            val weather by detailsViewModel.weatherState.collectAsStateWithLifecycle()
                            val detailRefreshing by detailsViewModel.isRefreshing
                                .collectAsStateWithLifecycle()
                            val detailNotice by detailsViewModel.notice.collectAsStateWithLifecycle()

                            LaunchedEffect(detailNotice) {
                                when (val n = detailNotice) {
                                    DetailsNotice.Refreshed -> snackbar.showSnackbar("Flight updated")
                                    DetailsNotice.NoData -> snackbar.showSnackbar("No new flight data")
                                    is DetailsNotice.Failed -> snackbar.showSnackbar("Could not refresh flight")
                                    null -> Unit
                                }
                                if (detailNotice != null) detailsViewModel.clearNotice()
                            }

                            FlightDetailsScreen(
                                flight = flight,
                                settings = detailSettings,
                                weather = weather,
                                isRefreshing = detailRefreshing,
                                onRefresh = detailsViewModel::refresh,
                                onDelete = {
                                    detailsViewModel.delete {
                                        scope.launch { navigator.navigateBack() }
                                    }
                                },
                                onShowTicket = { flight?.let { ticketFlightId = it.id } },
                                onOpenBoard = { boardAirportCode = it },
                                onShareItinerary = { f ->
                                    container.ics.shareText(
                                        container.ics.itineraryText(f, detailSettings),
                                        itineraryShareTitle,
                                    )
                                },
                                onShareCalendar = { f -> container.ics.share(listOf(f), f.callSign) },
                                onCopyItinerary = { f ->
                                    scope.launch {
                                        clipboard.setClipEntry(
                                            android.content.ClipData.newPlainText(
                                                "",
                                                container.ics.itineraryText(f, detailSettings),
                                            ).toClipEntry(),
                                        )
                                        snackbar.showSnackbar(itineraryCopiedText)
                                    }
                                },
                                onBack = if (canNavigateBack) {
                                    { scope.launch { navigator.navigateBack() } }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            },
        )

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }

    if (addOpen) {
        AddFlightDialog(
            viewModel = addViewModel,
            onDismiss = {
                addOpen = false
                addViewModel.reset()
            },
            onAdded = { flight ->
                addOpen = false
                addViewModel.reset()
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.POST_NOTIFICATIONS,
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
                    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                ) {
                    notificationsPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
                scope.launch {
                    navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, flight.id)
                }
            },
        )
    }

    boardAirportCode?.let { code ->
        FlightBoardDialog(
            container = container,
            initialCode = code,
            onDismiss = { boardAirportCode = null },
        )
    }

    val ticketFlight = flights.firstOrNull { it.id == ticketFlightId }
    if (ticketFlight != null) {
        val detailsVm: DetailsViewModel = viewModel(
            key = "details-${ticketFlight.id}",
            factory = remember(ticketFlight.id, container) {
                DetailsViewModel.Factory(
                    ticketFlight.id,
                    container.repository,
                    container.weather,
                    container.settings,
                )
            },
        )
        TicketDialog(
            flight = ticketFlight,
            settings = settings,
            onSave = { raw, format -> detailsVm.saveTicket(raw, format) },
            onRemove = { detailsVm.removeTicket() },
            onDismiss = { ticketFlightId = null },
        )
    }
}

@Composable
private fun DetailPlaceholder() {
    EmptyState(
        title = stringResource(R.string.no_flight_selected),
        body = stringResource(R.string.no_flight_selected_body),
        modifier = Modifier.fillMaxSize(),
        icon = {
            Icon(
                Icons.Filled.Flight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
            )
        },
    )
}

@Composable
private fun StatsTab(container: AppContainer) {
    val viewModel: StatsViewModel = viewModel(
        factory = remember(container) {
            StatsViewModel.Factory(container.repository, container.settings)
        },
    )
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val year by viewModel.selectedYearState.collectAsStateWithLifecycle()
    StatsScreen(
        stats = stats,
        settings = settings,
        selectedYear = year,
        onSelectYear = viewModel::selectYear,
    )
}

@Composable
private fun WalletTab(container: AppContainer) {
    val viewModel: WalletViewModel = viewModel(
        factory = remember(container) {
            WalletViewModel.Factory(container.wallet)
        },
    )
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    WalletScreen(
        cards = cards,
        onAddCard = viewModel::add,
        onDeleteCard = viewModel::delete,
    )
}

@Composable
private fun SettingsTab(container: AppContainer) {
    val viewModel: SettingsViewModel = viewModel(
        factory = remember(container) {
            SettingsViewModel.Factory(
                container.settings,
                container.repository,
                container.backup,
                container.ics,
                container.weather,
                container.legacyImporter,
                container.refreshScheduler,
                container.reminders,
            )
        },
    )
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lastRefresh by viewModel.lastRefresh.collectAsStateWithLifecycle()
    val nextRefresh by viewModel.nextRefresh.collectAsStateWithLifecycle()
    val workerStatus by viewModel.workerStatus.collectAsStateWithLifecycle()
    val cacheCount by viewModel.cacheCount.collectAsStateWithLifecycle()
    val isTesting by viewModel.isTesting.collectAsStateWithLifecycle()
    val hasLegacy by viewModel.hasLegacyDatabase.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()

    SettingsScreen(
        settings = settings,
        lastRefresh = lastRefresh,
        nextRefresh = nextRefresh,
        workerStatus = workerStatus,
        cacheCount = cacheCount,
        isTesting = isTesting,
        hasLegacyDatabase = hasLegacy,
        event = event,
        onDismissEvent = viewModel::dismissEvent,
        onSetProvider = viewModel::setProvider,
        onSelfHostedUrl = viewModel::setSelfHostedUrl,
        onDirectUrl = viewModel::setDirectUrl,
        onDirectKey = viewModel::setDirectKey,
        onSetRefreshMode = viewModel::setRefreshMode,
        onSetInterval = viewModel::setFixedIntervalHours,
        onSetAlerts = viewModel::setAlertsEnabled,
        onSetLead = viewModel::setLeadHours,
        onSetChangeAlerts = viewModel::setChangeAlerts,
        onSetQuietHours = { viewModel.setQuietHours(it) },
        onSetTheme = viewModel::setThemeMode,
        onSetDynamicColor = viewModel::setDynamicColor,
        onSetPureBlack = viewModel::setPureBlack,
        onSet24Hour = viewModel::setUse24Hour,
        onSetTemperature = viewModel::setTemperatureUnit,
        onSetDateOrder = viewModel::setDateOrder,
        onSetNavigationMode = viewModel::setNavigationMode,
        onSetIncludeTickets = viewModel::setIncludeTickets,
        onTestConnection = viewModel::testConnection,
        onRefreshNow = viewModel::refreshNow,
        onExportBackup = viewModel::exportBackup,
        onImportBackup = viewModel::importBackup,
        onExportCalendar = viewModel::exportCalendar,
        onClearAll = viewModel::clearAllData,
        onClearWeather = viewModel::clearWeatherCache,
        onImportLegacy = viewModel::importLegacyDatabase,
        onDismissLegacy = viewModel::dismissLegacyPrompt,
    )
}
