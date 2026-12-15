package com.tuxy.airo.feature.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.HingePolicy
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Intent
import com.tuxy.airo.MainActivity
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.time.CalendarSync
import com.tuxy.airo.data.prefs.Settings
import com.tuxy.airo.data.prefs.ThemeMode
import com.tuxy.airo.di.AppContainer
import com.tuxy.airo.feature.add.AddFlightDialog
import com.tuxy.airo.feature.board.FlightBoardScreen
import com.tuxy.airo.feature.add.AddFlightState
import com.tuxy.airo.feature.add.AddFlightViewModel
import com.tuxy.airo.feature.details.DetailsNotice
import com.tuxy.airo.feature.details.DetailsViewModel
import com.tuxy.airo.feature.details.AircraftPanel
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
import com.tuxy.airo.feature.ticket.TicketScreen
import com.tuxy.airo.ui.components.EmptyState
import com.tuxy.airo.ui.theme.AiroTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

private enum class RootTab(val labelRes: Int) {
    Flights(R.string.nav_flights),
    Journey(R.string.nav_stats),
    Wallet(R.string.nav_wallet),
    Settings(R.string.nav_settings),
}

@Composable
fun AiroRoot(
    container: AppContainer,
    initialFlightId: Long? = null,
    initialTab: Int = 0,
    deepLinkIntents: Flow<Intent> = emptyFlow(),
) {
    val detailScopes: DetailScopeRegistry = viewModel()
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
            var tab by rememberSaveable { mutableStateOf(initialTab.coerceIn(0, RootTab.entries.lastIndex)) }
            val rootPager = rememberPagerState(
                initialPage = tab,
                pageCount = { RootTab.entries.size },
            )
            val noRootNestedScroll = remember { object : NestedScrollConnection {} }
            var flightsDetailOpen by remember { mutableStateOf(false) }
            var pendingDeepLinkId by rememberSaveable { mutableStateOf(initialFlightId) }
            var deepLinkNonce by rememberSaveable {
                mutableStateOf(if (initialFlightId != null) 1 else 0)
            }
            val tabStateHolder = rememberSaveableStateHolder()
            var addSignal by remember { mutableStateOf(0) }
            fun detailOwnerFor(id: Long): ViewModelStoreOwner = detailScopes.ownerFor(id)
            fun detailScrollFor(id: Long): androidx.compose.foundation.ScrollState =
                detailScopes.scrollFor(id)

            fun selectTab(index: Int) {
                tab = index
            }

            LaunchedEffect(tab) {
                if (rootPager.currentPage != tab) rootPager.animateScrollToPage(tab)
            }

            LaunchedEffect(rootPager) {
                snapshotFlow { rootPager.settledPage }.collect { page ->
                    if (!rootPager.isScrollInProgress && tab != page) tab = page
                }
            }

            LaunchedEffect(deepLinkIntents) {
                deepLinkIntents.collect { intent ->
                    intent.getLongExtra(MainActivity.EXTRA_FLIGHT_ID, 0L)
                        .takeIf { it > 0 }
                        ?.let {
                            pendingDeepLinkId = it
                            deepLinkNonce++
                        }
                    val requestedTab = intent.getIntExtra(MainActivity.EXTRA_ROOT_TAB, -1)
                    when {
                        requestedTab in RootTab.entries.indices -> selectTab(requestedTab)
                        intent.hasExtra(MainActivity.EXTRA_FLIGHT_ID) ->
                            selectTab(RootTab.Flights.ordinal)
                    }
                }
            }

            BackHandler(enabled = tab != 0) {
                selectTab(0)
            }

            Box(Modifier.fillMaxSize()) {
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
                            onAdd = if (tab == RootTab.Flights.ordinal || tab == RootTab.Wallet.ordinal) {
                                { addSignal++ }
                            } else {
                                null
                            },
                        )
                    }
                    Box(Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = rootPager,
                            modifier = Modifier.fillMaxSize(),
                            beyondViewportPageCount = 0,
                            pageNestedScrollConnection = noRootNestedScroll,
                            userScrollEnabled = compact,
                            flingBehavior = PagerDefaults.flingBehavior(
                                state = rootPager,
                                pagerSnapDistance = PagerSnapDistance.atMost(1),
                                snapPositionalThreshold = 0.5f,
                            ),
                        ) { index ->
                            tabStateHolder.SaveableStateProvider(index) {
                                RootContent(
                                    tab = RootTab.entries[index],
                                    container = container,
                                    initialFlightId = pendingDeepLinkId,
                                    deepLinkNonce = deepLinkNonce,
                                    onDeepLinkConsumed = { pendingDeepLinkId = null },
                                    onOpenJourney = { selectTab(1) },
                                    addSignal = addSignal,
                                    isSelected = tab == index,
                                    onAddConsumed = { addSignal = 0 },
                                    detailOwnerFor = ::detailOwnerFor,
                                    detailScrollFor = ::detailScrollFor,
                                    onDetailOpenChange = { flightsDetailOpen = it },
                                )
                            }
                        }
                    }
                }
            }

                RootAddFab(
                    visible = compact && (
                        (tab == RootTab.Flights.ordinal && !flightsDetailOpen) ||
                            tab == RootTab.Wallet.ordinal
                        ),
                    label = stringResource(
                        if (tab == RootTab.Flights.ordinal) {
                            R.string.add_flight
                        } else {
                            R.string.wallet_add
                        },
                    ),
                    onClick = { addSignal++ },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 96.dp),
                )
            }
        }
    }
}

@Composable
private fun RootAddFab(
    visible: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(label) },
        )
    }
}

@Composable
private fun RootContent(
    tab: RootTab,
    container: AppContainer,
    initialFlightId: Long?,
    deepLinkNonce: Int,
    onDeepLinkConsumed: () -> Unit,
    onOpenJourney: () -> Unit,
    addSignal: Int,
    isSelected: Boolean,
    onAddConsumed: () -> Unit,
    detailOwnerFor: (Long) -> ViewModelStoreOwner,
    detailScrollFor: (Long) -> androidx.compose.foundation.ScrollState,
    onDetailOpenChange: (Boolean) -> Unit,
) {
    when (tab) {
        RootTab.Flights -> FlightsTab(
            container = container,
            initialFlightId = initialFlightId,
            deepLinkNonce = deepLinkNonce,
            onDeepLinkConsumed = onDeepLinkConsumed,
            onOpenJourney = onOpenJourney,
            addSignal = addSignal,
            isSelected = isSelected,
            onAddConsumed = onAddConsumed,
            detailOwnerFor = detailOwnerFor,
            detailScrollFor = detailScrollFor,
            onDetailOpenChange = onDetailOpenChange,
        )
        RootTab.Journey -> CenteredContent { StatsTab(container) }
        RootTab.Wallet -> CenteredContent {
            WalletTab(
                container,
                addSignal = addSignal,
                isSelected = isSelected,
                onAddConsumed = onAddConsumed,
            )
        }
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
    onAdd: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(80.dp),
    ) {
        NavigationRail(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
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
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            com.tuxy.airo.ui.components.AiroLogo(
                modifier = Modifier.padding(vertical = 8.dp),
                size = 48.dp,
            )
            Box(
                modifier = Modifier
                    .height(66.dp)
                    .padding(bottom = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedVisibility(
                        visible = onAdd != null,
                        enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.82f),
                        exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.82f),
                    ) {
                        FloatingActionButton(
                            onClick = { onAdd?.invoke() },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun FlightsTab(
    container: AppContainer,
    initialFlightId: Long? = null,
    deepLinkNonce: Int = 0,
    onDeepLinkConsumed: () -> Unit = {},
    onOpenJourney: () -> Unit = {},
    addSignal: Int = 0,
    isSelected: Boolean = true,
    onAddConsumed: () -> Unit = {},
    detailOwnerFor: (Long) -> ViewModelStoreOwner,
    detailScrollFor: (Long) -> androidx.compose.foundation.ScrollState,
    onDetailOpenChange: (Boolean) -> Unit,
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
    var boardRoute by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    var aircraftFlightId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(addSignal) {
        if (addSignal > 0 && isSelected) {
            addOpen = true
            onAddConsumed()
        }
    }
    var ticketFlightId by rememberSaveable { mutableStateOf<Long?>(null) }

    // Use the high-level window posture API so panes split around a foldable
    // hinge/crease (including flat, non-separating creases), not just around
    // the center of the app's content area.
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val hingeDirective = remember(adaptiveInfo) {
        calculatePaneScaffoldDirective(adaptiveInfo, HingePolicy.AlwaysAvoid)
    }
    val navigator = rememberListDetailPaneScaffoldNavigator<Long>(
        scaffoldDirective = hingeDirective,
    )
    LaunchedEffect(initialFlightId, deepLinkNonce) {
        val target = initialFlightId ?: return@LaunchedEffect
        if (target > 0 && navigator.currentDestination?.contentKey != target) {
            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, target)
        }
        onDeepLinkConsumed()
    }

    LaunchedEffect(navigator.currentDestination, navigator.scaffoldDirective) {
        onDetailOpenChange(navigator.currentDestination?.contentKey != null)
    }
    DisposableEffect(Unit) {
        onDispose { onDetailOpenChange(false) }
    }

    val selectedId = navigator.currentDestination?.contentKey
    val canNavigateBack = navigator.canNavigateBack()
    var lastDetailId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(navigator.currentDestination) {
        if (navigator.currentDestination?.contentKey != null) {
            lastDetailId = navigator.currentDestination?.contentKey
        } else if (navigator.scaffoldDirective.maxHorizontalPartitions == 1) {
            delay(320)
            lastDetailId = null
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow { notice }.filterNotNull().collect { currentNotice ->
            flightsViewModel.clearNotice()
            when (currentNotice) {
                FlightsNotice.Refreshed -> snackbar.showSnackbar("Flights refreshed")
                FlightsNotice.PartialFailure -> snackbar.showSnackbar("Some flights could not be updated")
                FlightsNotice.Failed -> snackbar.showSnackbar("Could not refresh flights")
            }
        }
    }

    // On wide layouts, select the next flight automatically so the right pane
    // is never a dead end. Compact layouts stay on the list until tapped.
    val expanded = navigator.scaffoldDirective.maxHorizontalPartitions > 1
    LaunchedEffect(expanded, flights, initialFlightId) {
        if (initialFlightId == null && expanded && navigator.currentDestination == null) {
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
                        onDeleteFlights = { targets ->
                            targets.forEach { target ->
                                flightsViewModel.delete(target) {
                                    if (navigator.currentDestination?.contentKey == target.id) {
                                        scope.launch { navigator.navigateBack() }
                                    }
                                }
                            }
                        },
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
                    val currentId = navigator.currentDestination?.contentKey
                        ?: fallbackId
                        ?: lastDetailId
                    if (currentId == null) {
                        DetailPlaceholder()
                    } else {
                            val detailScroll = remember(currentId) { detailScrollFor(currentId) }
                            val detailsOwner = remember(currentId) { detailOwnerFor(currentId) }
                            val detailsViewModel: DetailsViewModel = viewModel(
                                viewModelStoreOwner = detailsOwner,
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

                            LaunchedEffect(detailsViewModel) {
                                snapshotFlow { detailNotice }
                                    .filterNotNull()
                                    .collect { currentNotice ->
                                        detailsViewModel.clearNotice()
                                        when (currentNotice) {
                                            DetailsNotice.Refreshed -> snackbar.showSnackbar("Flight updated")
                                            DetailsNotice.NoData -> snackbar.showSnackbar("No new flight data")
                                            is DetailsNotice.Failed -> snackbar.showSnackbar("Could not refresh flight")
                                        }
                                    }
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
                                onShowTicket = {
                                    flight?.let { selected ->
                                        ticketFlightId = selected.id
                                        boardRoute = null
                                        aircraftFlightId = null
                                        scope.launch {
                                            navigator.navigateTo(
                                                ListDetailPaneScaffoldRole.Extra,
                                                navigator.currentDestination?.contentKey ?: 0L,
                                            )
                                        }
                                    }
                                },
                                onOpenBoard = { origin, destination ->
                                    boardRoute = origin to destination
                                    aircraftFlightId = null
                                    ticketFlightId = null
                                    scope.launch {
                                        navigator.navigateTo(
                                            ListDetailPaneScaffoldRole.Extra,
                                            navigator.currentDestination?.contentKey ?: 0L,
                                        )
                                    }
                                },
                                onOpenAircraft = {
                                    aircraftFlightId = it.id
                                    boardRoute = null
                                    ticketFlightId = null
                                    scope.launch {
                                        navigator.navigateTo(
                                            ListDetailPaneScaffoldRole.Extra,
                                            navigator.currentDestination?.contentKey ?: 0L,
                                        )
                                    }
                                },
                                onShareItinerary = { f ->
                                    container.ics.shareText(
                                        container.ics.itineraryText(f, detailSettings),
                                        itineraryShareTitle,
                                    )
                                },
                                onShareCalendar = { f -> CalendarSync.add(context, f) },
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
                                scrollState = detailScroll,
                            )
                    }
                }
            },
            extraPane = {
                AnimatedPane {
                    val route = boardRoute
                    val aircraft = flights.firstOrNull { it.id == aircraftFlightId }?.aircraft
                    val ticketFlight = flights.firstOrNull { it.id == ticketFlightId }
                    when {
                        ticketFlight != null -> TicketScreen(
                            flight = ticketFlight,
                            settings = settings,
                            onSave = { raw, format ->
                                scope.launch {
                                    container.repository.updateTicket(ticketFlight.id, raw, format)
                                }
                            },
                            onRemove = {
                                scope.launch {
                                    container.repository.updateTicket(
                                        ticketFlight.id,
                                        "",
                                        com.tuxy.airo.core.model.BarcodeFormat.Unknown,
                                    )
                                }
                            },
                            onDismiss = {
                                scope.launch {
                                    navigator.navigateBack()
                                    ticketFlightId = null
                                }
                            },
                        )
                        route != null -> FlightBoardScreen(
                            container = container,
                            initialCode = route.first,
                            destinationCode = route.second,
                            onDismiss = {
                                scope.launch {
                                    navigator.navigateBack()
                                    boardRoute = null
                                }
                            },
                        )
                        aircraft != null -> AircraftPanel(
                            aircraft = aircraft,
                            source = aircraft.photoAuthorUrl.ifBlank { aircraft.photoUrl },
                            onDismiss = {
                                scope.launch {
                                    navigator.navigateBack()
                                    aircraftFlightId = null
                                }
                            },
                        )
                        else -> DetailPlaceholder()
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
                scope.launch {
                    navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, flight.id)
                }
            },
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
            com.tuxy.airo.ui.components.AiroLogo(size = 56.dp)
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
    val flights by viewModel.flights.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val year by viewModel.selectedYearState.collectAsStateWithLifecycle()
    StatsScreen(
        stats = stats,
        flights = flights,
        settings = settings,
        selectedYear = year,
        onSelectYear = viewModel::selectYear,
    )
}

@Composable
private fun WalletTab(
    container: AppContainer,
    addSignal: Int = 0,
    isSelected: Boolean = true,
    onAddConsumed: () -> Unit = {},
) {
    val viewModel: WalletViewModel = viewModel(
        factory = remember(container) {
            WalletViewModel.Factory(container.wallet)
        },
    )
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val appSettings by container.settings.settings
        .collectAsStateWithLifecycle(initialValue = Settings())
    WalletScreen(
        cards = cards,
        requireAuth = appSettings.walletBiometricLock,
        addSignal = addSignal,
        isSelected = isSelected,
        onAddConsumed = onAddConsumed,
        onAddCard = viewModel::add,
        onDeleteCards = { ids -> ids.forEach(viewModel::delete) },
        onMoveCard = viewModel::move,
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
        onSetIncludeTickets = viewModel::setIncludeTickets,
        onSetWalletLock = viewModel::setWalletBiometricLock,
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
