package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.calendar.CalendarSyncManager
import com.example.data.model.PlaceSearchResult
import com.example.data.model.RouteMode
import com.example.data.model.TravelModePreference
import com.example.ui.components.DepartureAlertBanner
import com.example.ui.components.PlaceAutocompleteField
import com.example.ui.components.RouteComparisonCard
import com.example.ui.map.DayRouteMapView
import com.example.ui.map.MapLayerStyle
import com.example.ui.map.MapZoomCommand
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.RouteDriveBlue
import com.example.ui.theme.RouteWalkEmerald
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.MainUiState

@Composable
fun MapScreen(
    uiState: MainUiState,
    onRequestLocation: () -> Unit,
    onRequestCalendar: () -> Unit,
    onSelectStop: (Long) -> Unit,
    onOpenStopDetail: (Long) -> Unit,
    onAddStop: () -> Unit,
    onPlanPlace: (PlaceSearchResult) -> Unit,
    onSearchPlaces: suspend (String) -> List<PlaceSearchResult>,
    onResolvePlace: suspend (PlaceSearchResult) -> PlaceSearchResult,
    onOpenSettings: () -> Unit,
    onToggleTraffic: () -> Unit,
    onSetTravelMode: (Long, TravelModePreference) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var recenterTrigger by remember { mutableIntStateOf(0) }
    var zoomSeq by remember { mutableIntStateOf(0) }
    var zoomCommand by remember { mutableStateOf<MapZoomCommand?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showLayerBar by remember { mutableStateOf(false) }
    var selectedLayer by remember { mutableStateOf(MapLayerStyle.HYBRID) }

    val activeStops = remember(uiState.stopsWithDetails) {
        uiState.stopsWithDetails.filter { !it.stop.isCompleted }
    }
    val selectedStop = activeStops.firstOrNull { it.stop.id == uiState.selectedStopId }
        ?: activeStops.firstOrNull()

    Box(modifier = modifier.fillMaxSize()) {
        // Pure native Compose Esri Satellite Hybrid map (zero WebView / zero Chromium logs)
        DayRouteMapView(
            origin = uiState.activeOrigin,
            stops = activeStops,
            selectedStopId = selectedStop?.stop?.id,
            onSelectStop = onSelectStop,
            recenterTrigger = recenterTrigger,
            zoomCommand = zoomCommand,
            layerStyle = selectedLayer,
            showAttribution = false,
            modifier = Modifier.fillMaxSize()
        )

        // Floating glassmorphic brand header, search bar & colorful stop chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 10.dp, start = 14.dp, end = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(DayRouteGradients.primaryHeader)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DayRoute",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val subtitle = when {
                            activeStops.isEmpty() -> "Maps, Calendar & Routes unified"
                            selectedStop != null -> "${selectedStop.routeSuggestion.selectedMode.label} • Arrive ${
                                FormatUtils.formatTime(selectedStop.stop.arriveByMillis)
                            }"
                            else -> "${activeStops.size} upcoming stop${if (activeStops.size == 1) "" else "s"}"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { showLayerBar = !showLayerBar },
                        modifier = Modifier.testTag("toggle_layers_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = "Map layers",
                            tint = if (showLayerBar || selectedLayer != MapLayerStyle.HYBRID) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("map_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            PlaceAutocompleteField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                origin = uiState.activeOrigin,
                useMetric = uiState.preferences.useMetricUnits,
                savedPlaces = uiState.savedPlaces,
                onSearchPlaces = onSearchPlaces,
                onResolvePlace = onResolvePlace,
                onPlaceSelected = { place -> onPlanPlace(place) },
                label = null,
                placeholder = "Search a place to set arrival time…",
                testTagPrefix = "map_place_search",
                clearOnSelect = true
            )

            AnimatedVisibility(visible = showLayerBar) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        MapLayerStyle.entries.forEach { style ->
                            val isSelected = selectedLayer == style
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.background,
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { selectedLayer = style }
                                    .testTag("layer_chip_${style.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) Color.White
                                        else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeStops.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    activeStops.take(8).forEach { item ->
                        val isSelected = item.stop.id == selectedStop?.stop?.id
                        val isWalk = item.routeSuggestion.selectedMode == RouteMode.WALK
                        val accent = if (isWalk) RouteWalkEmerald else RouteDriveBlue
                        val brush = if (isWalk) DayRouteGradients.walkActive else DayRouteGradients.driveActive
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .shadow(4.dp, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .then(
                                    if (isSelected) Modifier.background(brush)
                                    else Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
                                )
                                .clickable { onSelectStop(item.stop.id) }
                                .padding(horizontal = 14.dp)
                                .testTag("map_stop_chip_${item.stop.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Icon(
                                    imageVector = if (isWalk) {
                                        Icons.AutoMirrored.Rounded.DirectionsWalk
                                    } else {
                                        Icons.Rounded.DirectionsCar
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${item.stop.title} • ${FormatUtils.formatTime(item.stop.arriveByMillis)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right-side iOS frosted circular map controls (+, -, Recenter, Plan)
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = if (selectedStop != null) 288.dp else 210.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                shadowElevation = 4.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = {
                            zoomSeq += 1
                            zoomCommand = MapZoomCommand(zoomSeq, 1.0f)
                        },
                        modifier = Modifier.testTag("map_zoom_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Zoom in",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .height(0.5.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    IconButton(
                        onClick = {
                            zoomSeq += 1
                            zoomCommand = MapZoomCommand(zoomSeq, -1.0f)
                        },
                        modifier = Modifier.testTag("map_zoom_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Zoom out",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(48.dp)
                    .clickable {
                        if (!uiState.hasLocationPermission) {
                            onRequestLocation()
                        } else {
                            recenterTrigger += 1
                        }
                    }
                    .testTag("recenter_map_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Center on my location",
                        tint = if (uiState.hasLocationPermission) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onAddStop)
                    .testTag("map_add_stop_fab")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Plan arrival",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Plan",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Bottom floating route card (Selected Stop OR Vibrant Welcome Card)
        AnimatedVisibility(
            visible = true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            if (selectedStop != null) {
                val s = selectedStop.routeSuggestion
                val isUrgent = uiState.urgentDepartureStop?.stop?.id == selectedStop.stop.id
                if (isUrgent) {
                    DepartureAlertBanner(
                        item = selectedStop,
                        useMetric = uiState.preferences.useMetricUnits,
                        onOpenRoute = { onOpenStopDetail(selectedStop.stop.id) },
                        onNavigateNow = {
                            CalendarSyncManager.openGoogleMapsNavigation(
                                context = context,
                                latitude = selectedStop.stop.latitude,
                                longitude = selectedStop.stop.longitude,
                                label = selectedStop.stop.title,
                                mode = s.selectedMode
                            )
                        }
                    )
                } else {
                    val isWalk = s.selectedMode == RouteMode.WALK
                    val activeColor = if (isWalk) RouteWalkEmerald else RouteDriveBlue
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("map_selected_route_card")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            // Classic iOS bottom-sheet grabber pill
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(bottom = 10.dp)
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenStopDetail(selectedStop.stop.id) }
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedStop.stop.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Arrive ${FormatUtils.formatTime(selectedStop.stop.arriveByMillis)} • Leave by ${
                                            FormatUtils.formatTime(s.leaveByMillis)
                                        }",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isWalk) DayRouteGradients.walkActive else DayRouteGradients.driveActive)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = FormatUtils.formatLeaveCountdown(s.minutesUntilLeave),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            RouteComparisonCard(
                                item = selectedStop,
                                useMetric = uiState.preferences.useMetricUnits,
                                onSelectDrive = {
                                    onSetTravelMode(selectedStop.stop.id, TravelModePreference.DRIVE)
                                },
                                onSelectWalk = {
                                    onSetTravelMode(selectedStop.stop.id, TravelModePreference.WALK)
                                }
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        CalendarSyncManager.openGoogleMapsNavigation(
                                            context = context,
                                            latitude = selectedStop.stop.latitude,
                                            longitude = selectedStop.stop.longitude,
                                            label = selectedStop.stop.title,
                                            mode = s.selectedMode
                                        )
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = activeColor),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("map_navigate_button")
                                ) {
                                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start ${s.selectedMode.label}", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onOpenStopDetail(selectedStop.stop.id) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("map_stop_details_button")
                                ) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Plan")
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_empty_card")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Where do you need to be?",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Set a place and arrival time. DayRoute calculates when to leave and suggests the best drive or walk route.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(DayRouteGradients.primaryHeader)
                                    .clickable(onClick = onAddStop)
                                    .testTag("empty_plan_arrival_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.align(Alignment.Center)
                                ) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Plan arrival",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (!uiState.hasCalendarPermission) {
                                OutlinedButton(
                                    onClick = onRequestCalendar,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("empty_sync_calendar_button")
                                ) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Calendar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
