package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.calendar.CalendarSyncManager
import com.example.data.model.CalendarEventItem
import com.example.data.model.StopWithDetails
import com.example.ui.components.PermissionActionBanner
import com.example.ui.components.RouteModeBadge
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.RouteAlertAmber
import com.example.ui.theme.RouteCalendarIndigo
import com.example.ui.theme.RouteDriveBlue
import com.example.ui.theme.RouteWalkEmerald
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class CalendarDayCell(
    val dayMillis: Long,
    val dayOfMonth: Int,
    val inCurrentMonth: Boolean
)

@Composable
fun CalendarScreen(
    uiState: MainUiState,
    onRequestCalendar: () -> Unit,
    onRefreshCalendar: () -> Unit,
    onLoadMonth: (year: Int, monthZeroIndexed: Int) -> Unit,
    onImportCalendarEvent: (CalendarEventItem) -> Unit,
    onAddStopForDate: (Long) -> Unit,
    onOpenStopDetail: (Long) -> Unit,
    onToggleComplete: (Long, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todayCal = remember { Calendar.getInstance() }
    val todayStartMillis = remember { FormatUtils.startOfDayMillis(0) }

    var displayedYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDateMillis by remember { mutableLongStateOf(todayStartMillis) }

    val monthFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
    val fullDateFormat = remember { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()) }
    val weekdayLabels = remember { listOf("S", "M", "T", "W", "T", "F", "S") }

    val displayedMonthLabel = remember(displayedYear, displayedMonth) {
        Calendar.getInstance().apply {
            set(displayedYear, displayedMonth, 1, 12, 0, 0)
        }.time.let { monthFormat.format(it) }
    }

    LaunchedEffect(displayedYear, displayedMonth, uiState.hasCalendarPermission) {
        if (uiState.hasCalendarPermission) {
            onLoadMonth(displayedYear, displayedMonth)
        }
    }

    val monthCells = remember(displayedYear, displayedMonth) {
        buildMonthCells(displayedYear, displayedMonth)
    }

    val stopDayKeys = remember(uiState.stopsWithDetails) {
        uiState.stopsWithDetails.map { dayKey(it.stop.arriveByMillis) }.toSet()
    }
    val importedCalIds = remember(uiState.stopsWithDetails) {
        uiState.stopsWithDetails.mapNotNull { it.stop.calendarEventId }.toSet()
    }
    val eventDayKeys = remember(uiState.calendarEvents, importedCalIds) {
        uiState.calendarEvents
            .filter { it.eventId !in importedCalIds }
            .map { dayKey(it.startMillis) }
            .toSet()
    }

    val stopsForSelectedDate = remember(uiState.stopsWithDetails, selectedDateMillis) {
        uiState.stopsWithDetails.filter { FormatUtils.isSameDay(it.stop.arriveByMillis, selectedDateMillis) }
    }
    val eventsForSelectedDate = remember(uiState.calendarEvents, importedCalIds, selectedDateMillis) {
        uiState.calendarEvents.filter {
            it.eventId !in importedCalIds && FormatUtils.isSameDay(it.startMillis, selectedDateMillis)
        }
    }

    val goPrevMonth: () -> Unit = {
        val cal = Calendar.getInstance().apply {
            set(displayedYear, displayedMonth, 1)
            add(Calendar.MONTH, -1)
        }
        displayedYear = cal.get(Calendar.YEAR)
        displayedMonth = cal.get(Calendar.MONTH)
    }
    val goNextMonth: () -> Unit = {
        val cal = Calendar.getInstance().apply {
            set(displayedYear, displayedMonth, 1)
            add(Calendar.MONTH, 1)
        }
        displayedYear = cal.get(Calendar.YEAR)
        displayedMonth = cal.get(Calendar.MONTH)
    }
    val jumpToToday: () -> Unit = {
        val now = Calendar.getInstance()
        displayedYear = now.get(Calendar.YEAR)
        displayedMonth = now.get(Calendar.MONTH)
        selectedDateMillis = FormatUtils.startOfDayMillis(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // iPhone Calendar Large Title header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayedMonthLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Calendar",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = jumpToToday)
                    .testTag("calendar_today_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (uiState.hasCalendarPermission) {
                IconButton(
                    onClick = onRefreshCalendar,
                    modifier = Modifier.testTag("calendar_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Sync calendar",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("calendar_settings_button")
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
                    .clickable { onAddStopForDate(selectedDateMillis) }
                    .testTag("calendar_add_stop_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Plan arrival for selected date",
                        tint = Color.White
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Interactive Month Grid Card
            item(key = "month_grid") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(
                                onClick = goPrevMonth,
                                modifier = Modifier.testTag("calendar_prev_month")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous month"
                                )
                            }
                            Text(
                                text = displayedMonthLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = goNextMonth,
                                modifier = Modifier.testTag("calendar_next_month")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next month"
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // Weekday labels row
                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekdayLabels.forEach { label ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        // Calendar weeks
                        monthCells.chunked(7).forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                week.forEach { cell ->
                                    val key = dayKey(cell.dayMillis)
                                    val isToday = FormatUtils.isSameDay(cell.dayMillis, todayStartMillis)
                                    val isSelected = FormatUtils.isSameDay(cell.dayMillis, selectedDateMillis)
                                    val hasStops = key in stopDayKeys
                                    val hasEvents = key in eventDayKeys

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .then(
                                                when {
                                                    isSelected -> Modifier.background(DayRouteGradients.primaryHeader)
                                                    isToday -> Modifier.border(
                                                        width = 1.5.dp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        shape = RoundedCornerShape(14.dp)
                                                    )
                                                    else -> Modifier
                                                }
                                            )
                                            .clickable {
                                                selectedDateMillis = cell.dayMillis
                                                val clickedCal = Calendar.getInstance().apply {
                                                    timeInMillis = cell.dayMillis
                                                }
                                                displayedYear = clickedCal.get(Calendar.YEAR)
                                                displayedMonth = clickedCal.get(Calendar.MONTH)
                                            }
                                            .testTag("calendar_day_${key}")
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = cell.dayOfMonth.toString(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                color = when {
                                                    isSelected -> Color.White
                                                    !cell.inCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                    isToday -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (hasStops || hasEvents) {
                                                Spacer(Modifier.height(2.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    if (hasStops) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (isSelected) Color.White
                                                                    else RouteWalkEmerald
                                                                )
                                                        )
                                                    }
                                                    if (hasEvents) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (isSelected) RouteAlertAmber
                                                                    else RouteCalendarIndigo
                                                                )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                        ) {
                            LegendDot(color = RouteWalkEmerald, label = "Planned route")
                            LegendDot(color = RouteCalendarIndigo, label = "Google Calendar")
                        }
                    }
                }
            }

            if (!uiState.hasCalendarPermission) {
                item(key = "calendar_perm_banner") {
                    PermissionActionBanner(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Connect Google Calendar",
                        subtitle = "See all your monthly events here and convert any event into a timed drive or walk.",
                        actionLabel = "Sync",
                        accent = RouteCalendarIndigo,
                        gradientBrush = DayRouteGradients.calendarSync,
                        onAction = onRequestCalendar,
                        modifier = Modifier.testTag("calendar_page_sync_button")
                    )
                }
            }

            // Selected day agenda header
            item(key = "agenda_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = fullDateFormat.format(Date(selectedDateMillis)),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val summary = buildString {
                            val total = stopsForSelectedDate.size + eventsForSelectedDate.size
                            if (total == 0) {
                                append("Nothing scheduled")
                            } else {
                                if (stopsForSelectedDate.isNotEmpty()) {
                                    append("${stopsForSelectedDate.size} route${if (stopsForSelectedDate.size == 1) "" else "s"}")
                                }
                                if (stopsForSelectedDate.isNotEmpty() && eventsForSelectedDate.isNotEmpty()) {
                                    append(" • ")
                                }
                                if (eventsForSelectedDate.isNotEmpty()) {
                                    append("${eventsForSelectedDate.size} event${if (eventsForSelectedDate.size == 1) "" else "s"}")
                                }
                            }
                        }
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { CalendarSyncManager.openUrl(context, "https://calendar.google.com") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_google_calendar_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Open")
                    }
                }
            }

            if (stopsForSelectedDate.isEmpty() && eventsForSelectedDate.isEmpty()) {
                item(key = "agenda_empty") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Free day",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Schedule a destination and arrival time for this day to get automatic leave-by route alerts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(DayRouteGradients.primaryHeader)
                                    .clickable { onAddStopForDate(selectedDateMillis) }
                                    .padding(horizontal = 20.dp)
                                    .testTag("calendar_empty_plan_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.align(Alignment.Center)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Plan for this day",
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
                items(stopsForSelectedDate, key = { "cal_stop_${it.stop.id}" }) { item ->
                    CalendarStopRow(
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

                items(eventsForSelectedDate, key = { "cal_evt_${it.eventId}_${it.startMillis}" }) { event ->
                    CalendarDeviceEventRow(
                        event = event,
                        onImport = { onImportCalendarEvent(event) }
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CalendarStopRow(
    item: StopWithDetails,
    useMetric: Boolean,
    onOpen: () -> Unit,
    onToggleComplete: () -> Unit,
    onNavigate: () -> Unit
) {
    val s = item.routeSuggestion
    val catColor = DayRouteGradients.categoryColor(item.stop.category)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, catColor.copy(alpha = 0.18f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(catColor)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Arrive ${FormatUtils.formatTime(item.stop.arriveByMillis)} • Leave ${FormatUtils.formatTime(s.leaveByMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = RouteDriveBlue,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.stop.title,
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (item.stop.isCompleted) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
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
                Spacer(Modifier.height(6.dp))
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
                }
            }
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
                        tint = catColor
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDeviceEventRow(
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
                val timeLabel = if (event.isAllDay) "All day" else FormatUtils.formatTime(event.startMillis)
                Text(
                    text = "$timeLabel • ${event.calendarName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = RouteCalendarIndigo,
                    fontWeight = FontWeight.Bold
                )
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
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DayRouteGradients.calendarSync)
                    .clickable(onClick = onImport)
                    .padding(horizontal = 14.dp)
                    .testTag("calendar_import_event_${event.eventId}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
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

private fun dayKey(millis: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
}

private fun buildMonthCells(year: Int, monthZeroIndexed: Int): List<CalendarDayCell> {
    val firstOfMonth = Calendar.getInstance().apply {
        set(year, monthZeroIndexed, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val leadingDays = firstOfMonth.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
    val totalCells = if (leadingDays + daysInMonth <= 35) 35 else 42

    val cursor = (firstOfMonth.clone() as Calendar).apply {
        add(Calendar.DAY_OF_MONTH, -leadingDays)
    }

    return (0 until totalCells).map {
        val millis = cursor.timeInMillis
        val cell = CalendarDayCell(
            dayMillis = millis,
            dayOfMonth = cursor.get(Calendar.DAY_OF_MONTH),
            inCurrentMonth = cursor.get(Calendar.MONTH) == monthZeroIndexed &&
                cursor.get(Calendar.YEAR) == year
        )
        cursor.add(Calendar.DAY_OF_MONTH, 1)
        cell
    }
}
