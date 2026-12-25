package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.calendar.CalendarSyncManager
import com.example.data.model.RouteMode
import com.example.data.model.TravelModePreference
import com.example.ui.components.RouteComparisonCard
import com.example.ui.map.DayRouteMapView
import com.example.ui.map.MapLayerStyle
import com.example.ui.components.WorkspaceQuickTile
import com.example.ui.theme.AccentRose
import com.example.ui.theme.AccentSky
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.RouteCalendarIndigo
import com.example.ui.theme.RouteDriveBlue
import com.example.ui.theme.RouteWalkEmerald
import com.example.ui.theme.RouteWalkTeal
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.MainUiState

@Composable
fun StopDetailScreen(
    stopId: Long,
    uiState: MainUiState,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onSetTravelMode: (Long, TravelModePreference) -> Unit,
    onToggleChecklist: (Long, Boolean) -> Unit,
    onAddChecklistItem: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val item = uiState.stopsWithDetails.firstOrNull { it.stop.id == stopId }

    if (item == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.fillMaxSize()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Stop not found", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Button(onClick = onBack) { Text("Back") }
            }
        }
        return
    }

    val s = item.routeSuggestion
    val isWalk = s.selectedMode == RouteMode.WALK
    val accent = if (isWalk) RouteWalkEmerald else RouteDriveBlue
    val headerBrush = if (isWalk) DayRouteGradients.walkActive else DayRouteGradients.driveActive
    var newTask by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // iOS detail navigation header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("detail_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.stop.category.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.stop.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = { onEdit(item.stop.id) },
                modifier = Modifier.testTag("detail_edit_button")
            ) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = "Edit stop",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = { onDelete(item.stop.id) },
                modifier = Modifier.testTag("detail_delete_button")
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete stop",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    DayRouteMapView(
                        origin = s.origin,
                        stops = listOf(item),
                        selectedStopId = item.stop.id,
                        onSelectStop = {},
                        layerStyle = MapLayerStyle.HYBRID,
                        showAttribution = false,
                        interactivePanZoom = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = "Arrive by ${FormatUtils.formatTime(item.stop.arriveByMillis)}",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = FormatUtils.formatShortDate(item.stop.arriveByMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(DayRouteGradients.urgentAlert)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Leave by",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                    Text(
                                        text = FormatUtils.formatTime(s.leaveByMillis),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = item.stop.address,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        RouteComparisonCard(
                            item = item,
                            useMetric = uiState.preferences.useMetricUnits,
                            onSelectDrive = { onSetTravelMode(item.stop.id, TravelModePreference.DRIVE) },
                            onSelectWalk = { onSetTravelMode(item.stop.id, TravelModePreference.WALK) }
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    CalendarSyncManager.openGoogleMapsNavigation(
                                        context,
                                        item.stop.latitude,
                                        item.stop.longitude,
                                        item.stop.title,
                                        s.selectedMode
                                    )
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("detail_start_navigation_button")
                            ) {
                                Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start ${s.selectedMode.label}", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { CalendarSyncManager.openAddToCalendar(context, item.stop) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("detail_add_calendar_button")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (item.stop.meetingUrl.isNotBlank()) {
                        WorkspaceQuickTile(
                            icon = Icons.Rounded.Videocam,
                            label = "Meet",
                            tint = RouteWalkEmerald,
                            secondaryTint = RouteWalkTeal,
                            onClick = { CalendarSyncManager.openUrl(context, item.stop.meetingUrl) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (item.stop.documentUrl.isNotBlank()) {
                        WorkspaceQuickTile(
                            icon = Icons.Rounded.Description,
                            label = "Doc",
                            tint = AccentSky,
                            secondaryTint = RouteDriveBlue,
                            onClick = { CalendarSyncManager.openUrl(context, item.stop.documentUrl) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (item.stop.attendeeEmail.isNotBlank()) {
                        WorkspaceQuickTile(
                            icon = Icons.Rounded.Email,
                            label = "Email",
                            tint = AccentRose,
                            onClick = {
                                CalendarSyncManager.openEmail(context, item.stop.attendeeEmail, item.stop.title)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    WorkspaceQuickTile(
                        icon = Icons.Rounded.Share,
                        label = "Share",
                        tint = RouteCalendarIndigo,
                        onClick = {
                            val summary = "${item.stop.title}\n" +
                                "Arrive by ${FormatUtils.formatTime(item.stop.arriveByMillis)} (${FormatUtils.formatShortDate(item.stop.arriveByMillis)})\n" +
                                "Leave by ${FormatUtils.formatTime(s.leaveByMillis)} via ${s.selectedMode.label} (~${s.activeEstimate.durationMinutes} min)\n" +
                                item.stop.address
                            CalendarSyncManager.shareText(context, item.stop.title, summary)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (item.stop.workspaceNotes.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Notes & agenda", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.stop.workspaceNotes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Prep checklist", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        item.checklist.forEach { task ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleChecklist(task.id, !task.isChecked) }
                                    .padding(vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (task.isChecked) Icons.Rounded.CheckBox
                                    else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (task.isChecked) RouteWalkEmerald else accent
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = task.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (task.isChecked) TextDecoration.LineThrough else null
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newTask,
                                onValueChange = { newTask = it },
                                label = { Text("Add prep item") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (newTask.isNotBlank()) {
                                        onAddChecklistItem(item.stop.id, newTask)
                                        newTask = ""
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add prep item")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
