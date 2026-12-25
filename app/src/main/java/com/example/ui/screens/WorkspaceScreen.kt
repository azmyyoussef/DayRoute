package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.calendar.CalendarSyncManager
import com.example.data.model.GeoPoint
import com.example.data.model.PlaceCategory
import com.example.data.model.PlaceSearchResult
import com.example.ui.components.PlaceAutocompleteField
import com.example.ui.components.WorkspaceQuickTile
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentRose
import com.example.ui.theme.AccentSky
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.RouteAlertAmber
import com.example.ui.theme.RouteCalendarIndigo
import com.example.ui.theme.RouteDriveBlue
import com.example.ui.theme.RouteWalkEmerald
import com.example.ui.theme.RouteWalkTeal
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.launch

@Composable
fun WorkspaceScreen(
    uiState: MainUiState,
    onToggleChecklistItem: (Long, Boolean) -> Unit,
    onOpenStopDetail: (Long) -> Unit,
    onAddSavedPlace: (String, String, Double, Double, PlaceCategory) -> Unit,
    onDeleteSavedPlace: (Long) -> Unit,
    onGeocodeAddress: suspend (String) -> GeoPoint?,
    onSearchPlaces: suspend (String) -> List<PlaceSearchResult>,
    onResolvePlace: suspend (PlaceSearchResult) -> PlaceSearchResult,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddPlaceDialog by remember { mutableStateOf(false) }

    val openChecklistPairs = remember(uiState.stopsWithDetails) {
        uiState.stopsWithDetails
            .filter { !it.stop.isCompleted }
            .flatMap { stopWith ->
                stopWith.checklist.map { item -> stopWith.stop to item }
            }
            .sortedBy { it.second.isChecked }
    }

    val upcomingWithLinks = remember(uiState.stopsWithDetails) {
        uiState.stopsWithDetails.filter {
            !it.stop.isCompleted && (
                it.stop.meetingUrl.isNotBlank() ||
                    it.stop.documentUrl.isNotBlank() ||
                    it.stop.attendeeEmail.isNotBlank()
                )
        }
    }

    val activeCount = uiState.stopsWithDetails.count { !it.stop.isCompleted }
    val totalTasks = openChecklistPairs.size
    val doneTasks = openChecklistPairs.count { it.second.isChecked }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // iOS 18 Large Title header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "APPS & HUB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Workspace",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("workspace_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Hero Banner with dark editorial overlay + colorful stat pills
            item(key = "hero") {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_workspace_hero)
                } else null

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_workspace_hero,
                        contentDescription = "Workspace map and calendar banner",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(DayRouteGradients.heroOverlay)
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Today's hub",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = RouteDriveBlue.copy(alpha = 0.90f)
                            ) {
                                Text(
                                    text = "$activeCount planned stop${if (activeCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = RouteWalkEmerald.copy(alpha = 0.90f)
                            ) {
                                Text(
                                    text = "${totalTasks - doneTasks} prep left",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Colorful gradient quick-launch tiles
            item(key = "quick_launch") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Quick launch",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WorkspaceQuickTile(
                            icon = Icons.Rounded.Map,
                            label = "Maps",
                            tint = RouteDriveBlue,
                            secondaryTint = AccentSky,
                            onClick = {
                                val p = uiState.activeOrigin
                                CalendarSyncManager.openInGoogleMaps(context, p.latitude, p.longitude, "My location")
                            },
                            modifier = Modifier.weight(1f).testTag("launch_maps_tile")
                        )
                        WorkspaceQuickTile(
                            icon = Icons.Rounded.CalendarMonth,
                            label = "Calendar",
                            tint = RouteCalendarIndigo,
                            secondaryTint = AccentViolet,
                            onClick = { CalendarSyncManager.openUrl(context, "https://calendar.google.com") },
                            modifier = Modifier.weight(1f).testTag("launch_calendar_tile")
                        )
                        WorkspaceQuickTile(
                            icon = Icons.Rounded.Videocam,
                            label = "Meet",
                            tint = RouteWalkEmerald,
                            secondaryTint = RouteWalkTeal,
                            onClick = { CalendarSyncManager.openUrl(context, "https://meet.google.com") },
                            modifier = Modifier.weight(1f).testTag("launch_meet_tile")
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WorkspaceQuickTile(
                            icon = Icons.Rounded.Description,
                            label = "Docs",
                            tint = AccentSky,
                            secondaryTint = RouteDriveBlue,
                            onClick = { CalendarSyncManager.openUrl(context, "https://docs.google.com") },
                            modifier = Modifier.weight(1f).testTag("launch_docs_tile")
                        )
                        WorkspaceQuickTile(
                            icon = Icons.Rounded.Folder,
                            label = "Drive",
                            tint = AccentAmber,
                            secondaryTint = RouteAlertAmber,
                            onClick = { CalendarSyncManager.openUrl(context, "https://drive.google.com") },
                            modifier = Modifier.weight(1f).testTag("launch_drive_tile")
                        )
                        WorkspaceQuickTile(
                            icon = Icons.Rounded.Email,
                            label = "Gmail",
                            tint = AccentRose,
                            secondaryTint = RouteAlertAmber,
                            onClick = { CalendarSyncManager.openUrl(context, "https://mail.google.com") },
                            modifier = Modifier.weight(1f).testTag("launch_gmail_tile")
                        )
                    }
                }
            }

            if (upcomingWithLinks.isNotEmpty()) {
                item(key = "links_header") {
                    Text("Meeting & doc links", style = MaterialTheme.typography.titleMedium)
                }
                items(upcomingWithLinks, key = { "link_${it.stop.id}" }) { item ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenStopDetail(item.stop.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "${item.stop.title} • ${FormatUtils.formatTime(item.stop.arriveByMillis)}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (item.stop.meetingUrl.isNotBlank()) {
                                    SmallActionPill(
                                        icon = Icons.Rounded.Videocam,
                                        label = "Meet",
                                        tint = RouteWalkEmerald,
                                        onClick = { CalendarSyncManager.openUrl(context, item.stop.meetingUrl) }
                                    )
                                }
                                if (item.stop.documentUrl.isNotBlank()) {
                                    SmallActionPill(
                                        icon = Icons.Rounded.Description,
                                        label = "Doc",
                                        tint = RouteDriveBlue,
                                        onClick = { CalendarSyncManager.openUrl(context, item.stop.documentUrl) }
                                    )
                                }
                                if (item.stop.attendeeEmail.isNotBlank()) {
                                    SmallActionPill(
                                        icon = Icons.Rounded.Email,
                                        label = "Email",
                                        tint = AccentRose,
                                        onClick = {
                                            CalendarSyncManager.openEmail(context, item.stop.attendeeEmail, item.stop.title)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (openChecklistPairs.isNotEmpty()) {
                item(key = "checklist_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Prep checklists", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "$doneTasks/$totalTasks done",
                                style = MaterialTheme.typography.labelMedium,
                                color = RouteWalkEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { if (totalTasks == 0) 0f else doneTasks.toFloat() / totalTasks.toFloat() },
                            color = RouteWalkEmerald,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
                items(openChecklistPairs, key = { "chk_${it.second.id}" }) { (stop, task) ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleChecklistItem(task.id, !task.isChecked) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (task.isChecked) Icons.Rounded.CheckBox
                                else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (task.isChecked) RouteWalkEmerald
                                else MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textDecoration = if (task.isChecked) TextDecoration.LineThrough else null,
                                    color = if (task.isChecked) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stop.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item(key = "places_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Saved places", style = MaterialTheme.typography.titleMedium)
                    TextButton(
                        onClick = { showAddPlaceDialog = true },
                        modifier = Modifier.testTag("add_saved_place_button")
                    ) {
                        Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
            if (uiState.savedPlaces.isEmpty()) {
                item(key = "no_saved_places") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Save Home, Office, or regular client locations here for one-tap arrival scheduling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.savedPlaces, key = { "place_${it.id}" }) { place ->
                    val catColor = DayRouteGradients.categoryColor(place.category)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(catColor.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    Icons.Rounded.Place,
                                    contentDescription = null,
                                    tint = catColor
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = place.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = place.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDeleteSavedPlace(place.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete saved place",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }

    if (showAddPlaceDialog) {
        var name by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var selectedPoint by remember { mutableStateOf<GeoPoint?>(null) }
        var saving by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddPlaceDialog = false },
            title = { Text("Save a place") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Label (e.g., Office)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("saved_place_label_input")
                    )
                    PlaceAutocompleteField(
                        query = address,
                        onQueryChange = {
                            address = it
                            selectedPoint = null
                        },
                        origin = uiState.activeOrigin,
                        useMetric = uiState.preferences.useMetricUnits,
                        savedPlaces = emptyList(),
                        onSearchPlaces = onSearchPlaces,
                        onResolvePlace = onResolvePlace,
                        onPlaceSelected = { picked ->
                            address = picked.fullAddress
                            if (name.isBlank()) name = picked.primaryName
                            selectedPoint = GeoPoint(picked.latitude, picked.longitude)
                        },
                        label = "Search place or address",
                        placeholder = "Type a place or street address",
                        testTagPrefix = "saved_place_search"
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && address.isNotBlank() && !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            val pt = selectedPoint ?: onGeocodeAddress(address) ?: uiState.activeOrigin
                            onAddSavedPlace(name, address, pt.latitude, pt.longitude, PlaceCategory.WORK)
                            saving = false
                            showAddPlaceDialog = false
                        }
                    }
                ) {
                    Text(if (saving) "Locating..." else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPlaceDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SmallActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.14f),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = tint,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
