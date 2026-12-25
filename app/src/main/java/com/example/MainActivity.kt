package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.reminders.DepartureReminderScheduler
import com.example.ui.navigation.CalendarRoute
import com.example.ui.navigation.MapRoute
import com.example.ui.navigation.ScheduleRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.StopDetailRoute
import com.example.ui.navigation.StopEditorRoute
import com.example.ui.navigation.WorkspaceRoute
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StopDetailScreen
import com.example.ui.screens.StopEditorScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.DayRouteTheme
import com.example.ui.viewmodel.MainViewModel

private data class TopLevelTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialStopId = intent?.getLongExtra(DepartureReminderScheduler.EXTRA_STOP_ID, -1L)
            ?.takeIf { it > 0L }

        val app = application as DayRouteApp
        setContent {
            DayRouteTheme {
                val vm: MainViewModel = viewModel(
                    factory = MainViewModel.factory(app.container.repository)
                )
                DayRouteAppContent(
                    viewModel = vm,
                    deepLinkStopId = initialStopId
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun DayRouteAppContent(
    viewModel: MainViewModel,
    deepLinkStopId: Long?
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndSources()
    }

    val calendarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionsAndSources()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    val requestLocation: () -> Unit = {
        locationLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        )
    }
    val requestCalendar: () -> Unit = {
        calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
    }
    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(uiState.message) {
        uiState.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    LaunchedEffect(deepLinkStopId) {
        if (deepLinkStopId != null) {
            navController.navigate(StopDetailRoute(deepLinkStopId))
        }
    }

    val tabs = remember {
        listOf(
            TopLevelTab(
                route = MapRoute,
                label = "Map",
                selectedIcon = Icons.Rounded.Map,
                unselectedIcon = Icons.Outlined.Map,
                testTag = "nav_tab_map"
            ),
            TopLevelTab(
                route = ScheduleRoute,
                label = "Today",
                selectedIcon = Icons.Rounded.Today,
                unselectedIcon = Icons.Outlined.Today,
                testTag = "nav_tab_schedule"
            ),
            TopLevelTab(
                route = CalendarRoute,
                label = "Calendar",
                selectedIcon = Icons.Rounded.CalendarMonth,
                unselectedIcon = Icons.Outlined.CalendarMonth,
                testTag = "nav_tab_calendar"
            ),
            TopLevelTab(
                route = WorkspaceRoute,
                label = "Workspace",
                selectedIcon = Icons.Rounded.Workspaces,
                unselectedIcon = Icons.Outlined.Workspaces,
                testTag = "nav_tab_workspace"
            )
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination
    val showTopLevelChrome = currentDest?.hasRoute(MapRoute::class) == true ||
        currentDest?.hasRoute(ScheduleRoute::class) == true ||
        currentDest?.hasRoute(CalendarRoute::class) == true ||
        currentDest?.hasRoute(WorkspaceRoute::class) == true ||
        currentDest == null

    val navigateToTab: (Any) -> Unit = { target ->
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showTopLevelChrome && !useRail) {
                    ModernFloatingNavDock(
                        tabs = tabs,
                        isSelected = { tab ->
                            currentDest?.hasRoute(tab.route::class) == true ||
                                (currentDest == null && tab.route == MapRoute)
                        },
                        onSelect = { tab -> navigateToTab(tab.route) }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (showTopLevelChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true ||
                                (currentDest == null && tab.route == MapRoute)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = MapRoute
                    ) {
                        composable<MapRoute> {
                            MapScreen(
                                uiState = uiState,
                                onRequestLocation = requestLocation,
                                onRequestCalendar = requestCalendar,
                                onSelectStop = viewModel::selectStop,
                                onOpenStopDetail = { id -> navController.navigate(StopDetailRoute(id)) },
                                onAddStop = { navController.navigate(StopEditorRoute(stopId = null)) },
                                onPlanPlace = { place ->
                                    navController.navigate(
                                        StopEditorRoute(
                                            stopId = null,
                                            prefillTitle = place.primaryName,
                                            prefillAddress = place.fullAddress,
                                            prefillLat = place.latitude,
                                            prefillLng = place.longitude
                                        )
                                    )
                                },
                                onSearchPlaces = { query -> viewModel.searchPlaces(context, query) },
                                onResolvePlace = { place -> viewModel.resolvePlace(place) },
                                onOpenSettings = { navController.navigate(SettingsRoute) },
                                onToggleTraffic = viewModel::toggleTraffic,
                                onSetTravelMode = viewModel::setStopTravelMode
                            )
                        }

                        composable<ScheduleRoute> {
                            ScheduleScreen(
                                uiState = uiState,
                                onSelectDay = viewModel::selectDay,
                                onRequestCalendar = requestCalendar,
                                onRefreshCalendar = viewModel::refreshCalendarEvents,
                                onImportCalendarEvent = viewModel::importCalendarEvent,
                                onAddStop = { navController.navigate(StopEditorRoute(stopId = null)) },
                                onOpenStopDetail = { id -> navController.navigate(StopDetailRoute(id)) },
                                onToggleComplete = viewModel::setStopCompleted,
                                onOpenSettings = { navController.navigate(SettingsRoute) }
                            )
                        }

                        composable<CalendarRoute> {
                            CalendarScreen(
                                uiState = uiState,
                                onRequestCalendar = requestCalendar,
                                onRefreshCalendar = viewModel::refreshCalendarEvents,
                                onLoadMonth = viewModel::loadCalendarMonth,
                                onImportCalendarEvent = viewModel::importCalendarEvent,
                                onAddStopForDate = { dateMillis ->
                                    navController.navigate(
                                        StopEditorRoute(
                                            stopId = null,
                                            prefillDateMillis = dateMillis
                                        )
                                    )
                                },
                                onOpenStopDetail = { id -> navController.navigate(StopDetailRoute(id)) },
                                onToggleComplete = viewModel::setStopCompleted,
                                onOpenSettings = { navController.navigate(SettingsRoute) }
                            )
                        }

                        composable<WorkspaceRoute> {
                            WorkspaceScreen(
                                uiState = uiState,
                                onToggleChecklistItem = viewModel::toggleChecklistItem,
                                onOpenStopDetail = { id -> navController.navigate(StopDetailRoute(id)) },
                                onAddSavedPlace = viewModel::saveFavoritePlace,
                                onDeleteSavedPlace = viewModel::deleteSavedPlace,
                                onGeocodeAddress = { query -> viewModel.geocodeAddress(context, query) },
                                onSearchPlaces = { query -> viewModel.searchPlaces(context, query) },
                                onResolvePlace = { place -> viewModel.resolvePlace(place) },
                                onOpenSettings = { navController.navigate(SettingsRoute) }
                            )
                        }

                        composable<StopEditorRoute> { backStack ->
                            val args = backStack.toRoute<StopEditorRoute>()
                            val existing = args.stopId?.let { id ->
                                uiState.stopsWithDetails.firstOrNull { it.stop.id == id }
                            }
                            StopEditorScreen(
                                existing = existing,
                                uiState = uiState,
                                onSearchPlaces = { query -> viewModel.searchPlaces(context, query) },
                                onResolvePlace = { place -> viewModel.resolvePlace(place) },
                                onReverseGeocode = { point -> viewModel.reverseGeocode(context, point) },
                                onSave = { stop, checklist, onSaved ->
                                    if (!hasNotificationPermission && stop.reminderEnabled &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        requestNotifications()
                                    }
                                    viewModel.saveStop(stop, checklist, onSaved)
                                },
                                onBack = { navController.popBackStack() },
                                prefillTitle = args.prefillTitle,
                                prefillAddress = args.prefillAddress,
                                prefillLat = args.prefillLat,
                                prefillLng = args.prefillLng,
                                prefillDateMillis = args.prefillDateMillis
                            )
                        }

                        composable<StopDetailRoute> { backStack ->
                            val args = backStack.toRoute<StopDetailRoute>()
                            StopDetailScreen(
                                stopId = args.stopId,
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onEdit = { id -> navController.navigate(StopEditorRoute(stopId = id)) },
                                onDelete = { id ->
                                    viewModel.deleteStop(id) {
                                        navController.popBackStack()
                                    }
                                },
                                onSetTravelMode = viewModel::setStopTravelMode,
                                onToggleChecklist = viewModel::toggleChecklistItem,
                                onAddChecklistItem = viewModel::addChecklistItem
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                uiState = uiState,
                                hasNotificationPermission = hasNotificationPermission,
                                onRequestLocation = requestLocation,
                                onRequestCalendar = requestCalendar,
                                onRequestNotifications = requestNotifications,
                                onUpdateDefaultMode = viewModel::updateDefaultTravelMode,
                                onUpdateWalkMaxDistance = viewModel::updateWalkMaxDistance,
                                onUpdateWalkMaxMinutes = viewModel::updateWalkMaxMinutes,
                                onUpdateDefaultBuffer = viewModel::updateDefaultBuffer,
                                onUpdateUseMetric = viewModel::updateUseMetric,
                                onUpdateRemindersEnabled = viewModel::updateRemindersEnabled,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernFloatingNavDock(
    tabs: List<TopLevelTab>,
    isSelected: (TopLevelTab) -> Boolean,
    onSelect: (TopLevelTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                tabs.forEach { tab ->
                    val selected = isSelected(tab)
                    val tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .then(
                                if (selected) {
                                    Modifier.background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelect(tab) }
                            .testTag(tab.testTag)
                    ) {
                        androidx.compose.foundation.layout.Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = tint,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
