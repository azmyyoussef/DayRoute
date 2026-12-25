package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.calendar.CalendarSyncManager
import com.example.data.model.CalendarEventItem
import com.example.data.model.RouteMode
import com.example.data.model.StopWithDetails
import com.example.ui.components.DepartureAlertBanner
import com.example.ui.components.PermissionActionBanner
import com.example.ui.components.RouteModeBadge
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.RouteAlertAmber
import com.example.ui.theme.RouteCalendarIndigo
import com.example.ui.theme.RouteDriveBlue
import com.example.ui.theme.RouteLateRed
import com.example.ui.theme.RouteWalkEmerald
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.MainUiState

@Composable
fun ScheduleScreen(
    uiState: MainUiState,
    onSelectDay: (Int) -> Unit,
    onRequestCalendar: () -> Unit,
    onRefreshCalendar: () -> Unit,
    onImportCalendarEvent: (CalendarEventItem) -> Unit,
    onAddStop: () -> Unit,
    onOpenStopDetail: (Long) -> Unit,
    onToggleComplete: (Long, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dayStops = uiState.stopsForSelectedDay
    val dayCalendarEvents = uiState.calendarEventsForSelectedDay
    val walkCount = dayStops.count { it.routeSuggestion.selectedMode == RouteMode.WALK }
    val driveCount = dayStops.count { it.routeSuggestion.selectedMode == RouteMode.DRIVE }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // iOS 18 Large Title header over grouped background
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(bottom = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = FormatUtils.formatShortDate(
                            FormatUtils.startOfDayMillis(uiState.selectedDayOffset)
                        ).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (uiState.hasCalendarPermission) {
                    IconButton(
                        onClick = onRefreshCalendar,
                        modifier = Modifier.testTag("refresh_calendar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Calendar events",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("schedule_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onAddStop)
                        .testTag("schedule_add_stop_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Plan arrival",
                            tint = Color.White
                        )
                    }
                }
            }

            // Crisp iOS day pill strip
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp)
            ) {
                (0..6).forEach { offset ->
                    val dayMillis = FormatUtils.startOfDayMillis(offset)
                    val selected = offset == uiState.selectedDayOffset
                    val count = uiState.stopsWithDetails.count {
                        FormatUtils.isSameDay(it.stop.arriveByMillis, dayMillis)
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface,
                        border = if (selected) null
                        else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .width(60.dp)
                            .height(68.dp)
                            .clickable { onSelectDay(offset) }
                            .testTag("day_chip_$offset")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = FormatUtils.formatDayLabel(offset, dayMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White.copy(alpha = 0.88f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = FormatUtils.formatDayNumber(dayMillis),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            count == 0 -> Color.Transparent
                                            selected -> Color.White
                                            else -> RouteWalkEmerald
                                        }
                                    )
                            )
                        }
                    }
                }
            }

            if (dayStops.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)
                ) {
                    HeaderStatPill("${dayStops.size} planned")
                    if (driveCount > 0) HeaderStatPill("$driveCount drive")
                    if (walkCount > 0) HeaderStatPill("$walkCount walk")
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Urgent departure reminder banner
            uiState.urgentDepartureStop?.let { urgent ->
                if (uiState.selectedDayOffset == 0) {
                    item(key = "urgent_${urgent.stop.id}") {
                        DepartureAlertBanner(
                            item = urgent,
                            useMetric = uiState.preferences.useMetricUnits,
                            onOpenRoute = { onOpenStopDetail(urgent.stop.id) },
                            onNavigateNow = {
                                CalendarSyncManager.openGoogleMapsNavigation(
                                    context = context,
                                    latitude = urgent.stop.latitude,
                                    longitude = urgent.stop.longitude,
                                    label = urgent.stop.title,
                                    mode = urgent.routeSuggestion.selectedMode
                                )
                            }
                        )
                    }
                }
            }

            // Vibrant Google Calendar sync banner
            if (!uiState.hasCalendarPermission) {
                item(key = "calendar_permission") {
                    PermissionActionBanner(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Sync Google Calendar",
                        subtitle = "Pull events & meeting locations automatically for leave-by routes.",
                        actionLabel = "Sync",
                        accent = RouteCalendarIndigo,
                        gradientBrush = DayRouteGradients.calendarSync,
                        onAction = onRequestCalendar,
                        modifier = Modifier.testTag("sync_calendar_banner_button")
                    )
                }
            }

            if (dayStops.isEmpty()) {
                item(key = "empty_state") {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_empty_schedule)
                    } else null

                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            AsyncImage(
                                model = R.drawable.img_empty_schedule,
                                contentDescription = "Empty schedule illustration",
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.empty_schedule_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.empty_schedule_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(DayRouteGradients.primaryHeader)
                                    .clickable(onClick = onAddStop)
                                    .testTag("schedule_empty_add_button")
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
                                        modifier = Modifier.size(19.dp)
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
                        }
                    }
                }
            } else {
                items(dayStops, key = { "stop_${it.stop.id}" }) { item ->
                    TimelineStopCard(
                        item = item,
                        useMetric = uiState.preferences.useMetricUnits,
                        onOpen = { onOpenStopDetail(item.stop.id) },
                        onToggleComplete = { onToggleComplete(item.stop.id, !item.stop.isCompleted) },
                        onNavigate = {
                            CalendarSyncManager.openGoogleMapsNavigation(
                                context = context,
                                latitude = item.stop.latitude,
                                longitude = item.stop.longitude,
                                label = item.stop.title,
                                mode = item.routeSuggestion.selectedMode
                            )
                        }
                    )
                }
            }

            if (dayCalendarEvents.isNotEmpty()) {
                item(key = "calendar_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = RouteCalendarIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "From your Calendar (${dayCalendarEvents.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = RouteCalendarIndigo
                        )
                    }
                }
                items(dayCalendarEvents, key = { "cal_${it.eventId}_${it.startMillis}" }) { event ->
                    CalendarImportCard(
                        event = event,
                        onImport = { onImportCalendarEvent(event) }
                    )
                }
            }
            item { Spacer(Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun HeaderStatPill(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TimelineStopCard(
    item: StopWithDetails,
    useMetric: Boolean,
    onOpen: () -> Unit,
    onToggleComplete: () -> Unit,
    onNavigate: () -> Unit
) {
    val s = item.routeSuggestion
    val categoryColor = DayRouteGradients.categoryColor(item.stop.category)
    val doneChecklist = item.checklist.count { it.isChecked }
    val totalChecklist = item.checklist.size

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.16f)),
        shadowElevation = if (item.stop.isCompleted) 0.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("schedule_stop_card_${item.stop.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (item.hasConflictWithPrevious) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RouteLateRed.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = RouteLateRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Overlaps previous stop by ${item.conflictMinutes} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = RouteLateRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.Top) {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.width(68.dp)
                ) {
                    Text(
                        text = FormatUtils.formatTime(item.stop.arriveByMillis),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (item.stop.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RouteAlertAmber.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = FormatUtils.formatTime(s.leaveByMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = RouteAlertAmber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(58.dp)
                        .clip(CircleShape)
                        .background(categoryColor.copy(alpha = if (item.stop.isCompleted) 0.25f else 0.92f))
                )
                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.stop.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = categoryColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = item.stop.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (item.stop.isCompleted) TextDecoration.LineThrough else null,
                        color = if (item.stop.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = item.stop.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RouteModeBadge(
                            mode = s.selectedMode,
                            durationMinutes = s.activeEstimate.durationMinutes,
                            recommended = s.selectedMode == s.recommendedMode
                        )
                        Text(
                            text = FormatUtils.formatDistance(s.activeEstimate.distanceMeters, useMetric),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (totalChecklist > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Checklist,
                                    contentDescription = null,
                                    tint = categoryColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "$doneChecklist/$totalChecklist",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = categoryColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onToggleComplete) {
                        Icon(
                            imageVector = if (item.stop.isCompleted) Icons.Rounded.CheckCircle
                            else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (item.stop.isCompleted) "Mark pending" else "Mark done",
                            tint = if (item.stop.isCompleted) RouteWalkEmerald
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!item.stop.isCompleted) {
                        IconButton(onClick = onNavigate) {
                            Icon(
                                imageVector = Icons.Rounded.Navigation,
                                contentDescription = "Start navigation",
                                tint = categoryColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarImportCard(
    event: CalendarEventItem,
    onImport: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RouteCalendarIndigo.copy(alpha = 0.2f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(RouteCalendarIndigo)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${FormatUtils.formatTime(event.startMillis)} • ${event.calendarName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = RouteCalendarIndigo,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (event.location.isNotBlank()) {
                    Text(
                        text = event.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DayRouteGradients.calendarSync)
                    .clickable(onClick = onImport)
                    .padding(horizontal = 14.dp)
                    .testTag("import_cal_event_${event.eventId}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Route",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
