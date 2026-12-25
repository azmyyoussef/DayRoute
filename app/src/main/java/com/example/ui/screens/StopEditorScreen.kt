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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.calendar.CalendarSyncManager
import com.example.data.model.GeoPoint
import com.example.data.model.PlaceCategory
import com.example.data.model.PlaceSearchResult
import com.example.data.model.ScheduledStop
import com.example.data.model.StopWithDetails
import com.example.data.model.TravelModePreference
import com.example.ui.components.PlaceAutocompleteField
import com.example.ui.map.DayRouteMapView
import com.example.ui.map.MapLayerStyle
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.RouteDriveBlue
import com.example.ui.theme.RouteWalkEmerald
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopEditorScreen(
    existing: StopWithDetails?,
    uiState: MainUiState,
    onSearchPlaces: suspend (String) -> List<PlaceSearchResult>,
    onResolvePlace: suspend (PlaceSearchResult) -> PlaceSearchResult,
    onReverseGeocode: suspend (GeoPoint) -> PlaceSearchResult?,
    onSave: (ScheduledStop, List<String>, (Long) -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    prefillTitle: String? = null,
    prefillAddress: String? = null,
    prefillLat: Double? = null,
    prefillLng: Double? = null,
    prefillDateMillis: Long? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val initialArrive = remember(existing, prefillDateMillis) {
        when {
            existing != null -> existing.stop.arriveByMillis
            prefillDateMillis != null -> {
                val nowCal = Calendar.getInstance()
                Calendar.getInstance().apply {
                    timeInMillis = prefillDateMillis
                    set(Calendar.HOUR_OF_DAY, (nowCal.get(Calendar.HOUR_OF_DAY) + 1).coerceAtMost(22))
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
            else -> System.currentTimeMillis() + 60 * 60_000L
        }
    }

    var title by remember(existing, prefillTitle) {
        mutableStateOf(existing?.stop?.title ?: prefillTitle.orEmpty())
    }
    var address by remember(existing, prefillAddress) {
        mutableStateOf(existing?.stop?.address ?: prefillAddress.orEmpty())
    }
    var latitude by remember(existing, prefillLat) {
        mutableDoubleStateOf(
            existing?.stop?.latitude ?: prefillLat ?: (uiState.activeOrigin.latitude + 0.008)
        )
    }
    var longitude by remember(existing, prefillLng) {
        mutableDoubleStateOf(
            existing?.stop?.longitude ?: prefillLng ?: (uiState.activeOrigin.longitude + 0.006)
        )
    }
    var isPinned by remember(existing, prefillLat, prefillLng) {
        mutableStateOf(existing != null || (prefillLat != null && prefillLng != null))
    }
    var pinMoveTrigger by remember { mutableIntStateOf(0) }
    var arriveByMillis by remember(existing) { mutableLongStateOf(initialArrive) }
    var durationMinutes by remember(existing) { mutableIntStateOf(existing?.stop?.durationMinutes ?: 60) }
    var modePref by remember(existing) {
        mutableStateOf(existing?.stop?.travelModePreference ?: uiState.preferences.defaultTravelMode)
    }
    var bufferMinutes by remember(existing) {
        mutableIntStateOf(existing?.stop?.bufferMinutes ?: uiState.preferences.defaultBufferMinutes)
    }
    var category by remember(existing) { mutableStateOf(existing?.stop?.category ?: PlaceCategory.MEETING) }
    var notes by remember(existing) { mutableStateOf(existing?.stop?.workspaceNotes.orEmpty()) }
    var meetingUrl by remember(existing) { mutableStateOf(existing?.stop?.meetingUrl.orEmpty()) }
    var docUrl by remember(existing) { mutableStateOf(existing?.stop?.documentUrl.orEmpty()) }
    var attendeeEmail by remember(existing) { mutableStateOf(existing?.stop?.attendeeEmail.orEmpty()) }
    var reminderEnabled by remember(existing) {
        mutableStateOf(existing?.stop?.reminderEnabled ?: uiState.preferences.remindersEnabled)
    }
    var alsoAddToCalendar by remember { mutableStateOf(false) }

    val checklistItems = remember(existing) {
        mutableStateListOf<String>().apply {
            existing?.checklist?.forEach { add(it.text) }
        }
    }
    var newTaskText by remember { mutableStateOf("") }
    var locateStatus by remember(existing, prefillAddress) {
        mutableStateOf(
            if (existing != null || (prefillLat != null && prefillLng != null)) {
                "Pinned on map"
            } else null
        )
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val arriveCal = remember(arriveByMillis) {
        Calendar.getInstance().apply { timeInMillis = arriveByMillis }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // iOS sheet-style navigation bar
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
                modifier = Modifier.testTag("editor_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = if (existing == null) "Plan arrival" else "Edit stop",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    val stop = ScheduledStop(
                        id = existing?.stop?.id ?: 0L,
                        title = title.trim(),
                        address = address.trim().ifBlank { "Custom pinned location" },
                        latitude = latitude,
                        longitude = longitude,
                        arriveByMillis = arriveByMillis,
                        durationMinutes = durationMinutes,
                        travelModePreference = modePref,
                        bufferMinutes = bufferMinutes,
                        category = category,
                        workspaceNotes = notes.trim(),
                        meetingUrl = meetingUrl.trim(),
                        documentUrl = docUrl.trim(),
                        attendeeEmail = attendeeEmail.trim(),
                        calendarEventId = existing?.stop?.calendarEventId,
                        isCompleted = existing?.stop?.isCompleted ?: false,
                        reminderEnabled = reminderEnabled
                    )
                    onSave(stop, checklistItems.toList()) { _ ->
                        if (alsoAddToCalendar) {
                            CalendarSyncManager.openAddToCalendar(context, stop)
                        }
                        onBack()
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .padding(end = 8.dp)
                    .height(48.dp)
                    .testTag("editor_save_button")
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Destination", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Place or event name") },
                            placeholder = { Text("e.g., Design review at HQ") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_title_input")
                        )

                        PlaceAutocompleteField(
                            query = address,
                            onQueryChange = {
                                address = it
                                isPinned = false
                            },
                            origin = uiState.activeOrigin,
                            useMetric = uiState.preferences.useMetricUnits,
                            savedPlaces = uiState.savedPlaces,
                            onSearchPlaces = onSearchPlaces,
                            onResolvePlace = onResolvePlace,
                            onPlaceSelected = { selected ->
                                if (title.isBlank()) title = selected.primaryName
                                address = selected.fullAddress
                                latitude = selected.latitude
                                longitude = selected.longitude
                                isPinned = true
                                pinMoveTrigger += 1
                                locateStatus = "Pinned on map"
                            },
                            label = "Search place or address",
                            placeholder = "Type a name, cafe, street, or city",
                            testTagPrefix = "editor_place_search"
                        )

                        if (isPinned && locateStatus != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RouteWalkEmerald.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = RouteWalkEmerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = locateStatus.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RouteWalkEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Native Esri Satellite Hybrid preview — tap anywhere to fine-tune the pin
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(175.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            DayRouteMapView(
                                origin = uiState.activeOrigin,
                                stops = emptyList(),
                                selectedStopId = null,
                                onSelectStop = {},
                                showOriginDot = false,
                                pinLocation = GeoPoint(latitude, longitude),
                                onMapClick = { tapped ->
                                    latitude = tapped.latitude
                                    longitude = tapped.longitude
                                    isPinned = true
                                    pinMoveTrigger += 1
                                    locateStatus = "Pin updated"
                                    scope.launch {
                                        val resolved = onReverseGeocode(tapped)
                                        if (resolved != null) {
                                            address = resolved.fullAddress
                                            if (title.isBlank()) title = resolved.primaryName
                                            locateStatus = "Pinned on map"
                                        }
                                    }
                                },
                                recenterTrigger = pinMoveTrigger,
                                layerStyle = MapLayerStyle.HYBRID,
                                showAttribution = false,
                                showStatusPill = true,
                                interactivePanZoom = false,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "Tap satellite map to move pin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Color-coded category selector
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            PlaceCategory.entries.forEach { cat ->
                                val catColor = DayRouteGradients.categoryColor(cat)
                                val selected = category == cat
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) catColor else catColor.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable { category = cat }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            text = cat.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) Color.White else catColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.savedPlaces.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                uiState.savedPlaces.forEach { place ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clickable {
                                                if (title.isBlank()) title = place.name
                                                address = place.address
                                                latitude = place.latitude
                                                longitude = place.longitude
                                                category = place.category
                                                isPinned = true
                                                pinMoveTrigger += 1
                                                locateStatus = "Saved place pinned"
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(place.name, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Arrive by", style = MaterialTheme.typography.titleMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("editor_date_button")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(FormatUtils.formatShortDate(arriveByMillis))
                            }
                            OutlinedButton(
                                onClick = { showTimePicker = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("editor_time_button")
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(FormatUtils.formatTime(arriveByMillis))
                            }
                        }

                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Leave-early buffer", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "$bufferMinutes min",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = bufferMinutes.toFloat(),
                                onValueChange = { bufferMinutes = it.roundToInt() },
                                valueRange = 0f..30f,
                                steps = 5
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Route suggestion", style = MaterialTheme.typography.titleMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TravelModePreference.entries.forEach { option ->
                                val selected = modePref == option
                                val activeBrush = when (option) {
                                    TravelModePreference.AUTO -> DayRouteGradients.autoActive
                                    TravelModePreference.DRIVE -> DayRouteGradients.driveActive
                                    TravelModePreference.WALK -> DayRouteGradients.walkActive
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .then(
                                            if (selected) Modifier.background(activeBrush)
                                            else Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                        )
                                        .clickable { modePref = option }
                                        .testTag("editor_mode_${option.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.align(Alignment.Center)
                                    ) {
                                        Icon(
                                            imageVector = when (option) {
                                                TravelModePreference.AUTO -> Icons.Rounded.AutoAwesome
                                                TravelModePreference.DRIVE -> Icons.Rounded.DirectionsCar
                                                TravelModePreference.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
                                            },
                                            contentDescription = null,
                                            tint = if (selected) Color.White
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) Color.White
                                            else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Departure reminder alert", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                        }
                        if (existing == null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Also add to Google Calendar", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = alsoAddToCalendar, onCheckedChange = { alsoAddToCalendar = it })
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Workspace context", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Agenda or notes") },
                            minLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = meetingUrl,
                            onValueChange = { meetingUrl = it },
                            label = { Text("Google Meet / video link") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = docUrl,
                            onValueChange = { docUrl = it },
                            label = { Text("Google Docs / Drive link") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = attendeeEmail,
                            onValueChange = { attendeeEmail = it },
                            label = { Text("Attendee email") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Prep checklist", style = MaterialTheme.typography.titleMedium)
                        checklistItems.forEachIndexed { index, task ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "• $task",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { checklistItems.removeAt(index) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove item", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newTaskText,
                                onValueChange = { newTaskText = it },
                                label = { Text("Add item (e.g., Bring laptop)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (newTaskText.isNotBlank()) {
                                        checklistItems.add(newTaskText.trim())
                                        newTaskText = ""
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add checklist item")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = arriveByMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { picked ->
                        val pickedUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = picked
                        }
                        val merged = Calendar.getInstance().apply {
                            timeInMillis = arriveByMillis
                            set(Calendar.YEAR, pickedUtc.get(Calendar.YEAR))
                            set(Calendar.MONTH, pickedUtc.get(Calendar.MONTH))
                            set(Calendar.DAY_OF_MONTH, pickedUtc.get(Calendar.DAY_OF_MONTH))
                        }
                        arriveByMillis = merged.timeInMillis
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = arriveCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = arriveCal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select arrival time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val merged = Calendar.getInstance().apply {
                        timeInMillis = arriveByMillis
                        set(Calendar.HOUR_OF_DAY, timeState.hour)
                        set(Calendar.MINUTE, timeState.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    arriveByMillis = merged.timeInMillis
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}
