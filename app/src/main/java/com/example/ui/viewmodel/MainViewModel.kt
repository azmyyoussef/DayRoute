package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.location.LocationTracker
import com.example.data.model.CalendarEventItem
import com.example.data.model.DepartureUrgency
import com.example.data.model.GeoPoint
import com.example.data.model.PlaceCategory
import com.example.data.model.PlaceSearchResult
import com.example.data.model.PrepChecklistItem
import com.example.data.model.SavedPlace
import com.example.data.model.ScheduledStop
import com.example.data.model.StopWithDetails
import com.example.data.model.TravelModePreference
import com.example.data.model.UserPreferences
import com.example.data.repository.DayRouteRepository
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val isLiveMapsKeyConfigured: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val hasCalendarPermission: Boolean = false,
    val currentLocation: GeoPoint? = null,
    val mapCenter: GeoPoint = LocationTracker.DEFAULT_MAP_CAMERA,
    val showTraffic: Boolean = true,
    val selectedDayOffset: Int = 0,
    val selectedStopId: Long? = null,
    val stopsWithDetails: List<StopWithDetails> = emptyList(),
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val savedPlaces: List<SavedPlace> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val nowMillis: Long = System.currentTimeMillis(),
    val message: String? = null,
    val isGeocoding: Boolean = false
) {
    val activeOrigin: GeoPoint
        get() = currentLocation ?: LocationTracker.DEFAULT_MAP_CAMERA

    val stopsForSelectedDay: List<StopWithDetails>
        get() {
            val dayMillis = FormatUtils.startOfDayMillis(selectedDayOffset)
            return stopsWithDetails.filter { FormatUtils.isSameDay(it.stop.arriveByMillis, dayMillis) }
        }

    val calendarEventsForSelectedDay: List<CalendarEventItem>
        get() {
            val dayMillis = FormatUtils.startOfDayMillis(selectedDayOffset)
            val importedIds = stopsWithDetails.mapNotNull { it.stop.calendarEventId }.toSet()
            return calendarEvents.filter {
                !it.isAllDay &&
                    it.eventId !in importedIds &&
                    FormatUtils.isSameDay(it.startMillis, dayMillis)
            }
        }

    val nextActionableStop: StopWithDetails?
        get() = stopsWithDetails.firstOrNull { !it.stop.isCompleted && it.stop.arriveByMillis >= nowMillis - 30 * 60_000L }
            ?: stopsWithDetails.firstOrNull { !it.stop.isCompleted }

    val urgentDepartureStop: StopWithDetails?
        get() = stopsWithDetails.firstOrNull {
            !it.stop.isCompleted && (
                it.routeSuggestion.urgency == DepartureUrgency.LEAVE_NOW ||
                    it.routeSuggestion.urgency == DepartureUrgency.PREPARE_SOON ||
                    it.routeSuggestion.urgency == DepartureUrgency.OVERDUE
                )
        }
}

private data class LocalSignals(
    val currentLocation: GeoPoint? = null,
    val hasLocationPermission: Boolean = false,
    val hasCalendarPermission: Boolean = false,
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val selectedDayOffset: Int = 0,
    val selectedStopId: Long? = null,
    val showTraffic: Boolean = true,
    val nowMillis: Long = System.currentTimeMillis(),
    val message: String? = null,
    val isGeocoding: Boolean = false
)

class MainViewModel(
    private val repository: DayRouteRepository
) : ViewModel() {

    private val localSignals = MutableStateFlow(
        LocalSignals(
            hasLocationPermission = repository.locationTracker.hasLocationPermission(),
            hasCalendarPermission = repository.calendarSyncManager.hasCalendarPermission()
        )
    )

    private data class RepoSnapshot(
        val stops: List<ScheduledStop>,
        val checklist: List<PrepChecklistItem>,
        val savedPlaces: List<SavedPlace>,
        val prefs: UserPreferences
    )

    private val repoSnapshotFlow = combine(
        repository.stopsFlow,
        repository.checklistItemsFlow,
        repository.savedPlacesFlow,
        repository.preferencesFlow
    ) { stops, checklist, savedPlaces, prefs ->
        RepoSnapshot(stops, checklist, savedPlaces, prefs)
    }

    val uiState: StateFlow<MainUiState> = combine(
        repoSnapshotFlow,
        localSignals
    ) { snap, local ->
        val origin = local.currentLocation ?: LocationTracker.DEFAULT_MAP_CAMERA
        val originLabel = if (local.currentLocation != null) "Current location" else "Default map center"
        val checklistByStop = snap.checklist.groupBy { it.stopId }

        val enriched = mutableListOf<StopWithDetails>()
        val sortedStops = snap.stops.sortedBy { it.arriveByMillis }

        for ((index, stop) in sortedStops.withIndex()) {
            val prevSameDay = sortedStops.getOrNull(index - 1)?.takeIf {
                !it.isCompleted && FormatUtils.isSameDay(it.arriveByMillis, stop.arriveByMillis)
            }
            val legOrigin = if (prevSameDay != null && prevSameDay.arriveByMillis < stop.arriveByMillis) {
                GeoPoint(prevSameDay.latitude, prevSameDay.longitude)
            } else {
                origin
            }
            val legOriginLabel = if (prevSameDay != null && prevSameDay.arriveByMillis < stop.arriveByMillis) {
                "From ${prevSameDay.title}"
            } else {
                originLabel
            }

            val suggestion = repository.routeEngine.computeSuggestion(
                origin = legOrigin,
                originLabel = legOriginLabel,
                stop = stop,
                prefs = snap.prefs,
                nowMillis = local.nowMillis
            )

            val prevEndMillis = prevSameDay?.let { it.arriveByMillis + it.durationMinutes * 60_000L }
            val conflictMin = prevEndMillis
                ?.takeIf { suggestion.leaveByMillis < it }
                ?.let { ((it - suggestion.leaveByMillis) / 60_000L).toInt().coerceAtLeast(1) }
                ?: 0
            val hasConflict = conflictMin > 0

            enriched.add(
                StopWithDetails(
                    stop = stop,
                    checklist = checklistByStop[stop.id].orEmpty(),
                    routeSuggestion = suggestion,
                    hasConflictWithPrevious = hasConflict,
                    conflictMinutes = conflictMin
                )
            )
        }

        val effectiveSelectedId = local.selectedStopId?.takeIf { id ->
            enriched.any { it.stop.id == id }
        } ?: enriched.firstOrNull { !it.stop.isCompleted }?.stop?.id

        MainUiState(
            isLiveMapsKeyConfigured = repository.routeEngine.isLiveMapsKeyConfigured(),
            hasLocationPermission = local.hasLocationPermission,
            hasCalendarPermission = local.hasCalendarPermission,
            currentLocation = local.currentLocation,
            mapCenter = local.currentLocation ?: LocationTracker.DEFAULT_MAP_CAMERA,
            showTraffic = local.showTraffic,
            selectedDayOffset = local.selectedDayOffset,
            selectedStopId = effectiveSelectedId,
            stopsWithDetails = enriched,
            calendarEvents = local.calendarEvents,
            savedPlaces = snap.savedPlaces,
            preferences = snap.prefs,
            nowMillis = local.nowMillis,
            message = local.message,
            isGeocoding = local.isGeocoding
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(
            isLiveMapsKeyConfigured = repository.routeEngine.isLiveMapsKeyConfigured()
        )
    )

    init {
        refreshPermissionsAndSources()
        startClockTicker()
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                localSignals.update { it.copy(nowMillis = System.currentTimeMillis()) }
            }
        }
    }

    fun refreshPermissionsAndSources() {
        val hasLoc = repository.locationTracker.hasLocationPermission()
        val hasCal = repository.calendarSyncManager.hasCalendarPermission()
        localSignals.update {
            it.copy(
                hasLocationPermission = hasLoc,
                hasCalendarPermission = hasCal
            )
        }
        if (hasLoc) refreshLocation()
        if (hasCal) refreshCalendarEvents()
    }

    fun refreshLocation() {
        viewModelScope.launch {
            val loc = repository.locationTracker.getCurrentLocation()
            localSignals.update {
                it.copy(
                    hasLocationPermission = repository.locationTracker.hasLocationPermission(),
                    currentLocation = loc ?: it.currentLocation
                )
            }
            if (loc != null) {
                repository.rescheduleAllReminders(loc)
            }
        }
    }

    fun refreshCalendarEvents() {
        viewModelScope.launch {
            val hasCal = repository.calendarSyncManager.hasCalendarPermission()
            val events = if (hasCal) repository.calendarSyncManager.loadUpcomingEvents(daysAhead = 60) else emptyList()
            localSignals.update {
                it.copy(
                    hasCalendarPermission = hasCal,
                    calendarEvents = events
                )
            }
        }
    }

    fun loadCalendarMonth(year: Int, monthZeroIndexed: Int) {
        viewModelScope.launch {
            val hasCal = repository.calendarSyncManager.hasCalendarPermission()
            if (!hasCal) return@launch
            val fetched = repository.calendarSyncManager.loadEventsForMonth(year, monthZeroIndexed)
            localSignals.update { state ->
                val merged = (state.calendarEvents + fetched)
                    .distinctBy { "${it.eventId}_${it.startMillis}" }
                    .sortedBy { it.startMillis }
                state.copy(
                    hasCalendarPermission = true,
                    calendarEvents = merged
                )
            }
        }
    }

    fun selectDay(offset: Int) {
        localSignals.update { it.copy(selectedDayOffset = offset.coerceIn(0, 6)) }
    }

    fun selectStop(stopId: Long?) {
        localSignals.update { it.copy(selectedStopId = stopId) }
    }

    fun toggleTraffic() {
        localSignals.update { it.copy(showTraffic = !it.showTraffic) }
    }

    fun clearMessage() {
        localSignals.update { it.copy(message = null) }
    }

    fun saveStop(
        stop: ScheduledStop,
        checklistTexts: List<String>,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val id = repository.saveStop(stop, checklistTexts, uiState.value.activeOrigin)
            localSignals.update {
                it.copy(
                    selectedStopId = id,
                    message = "Arrival plan saved"
                )
            }
            onSaved(id)
        }
    }

    fun deleteStop(stopId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStop(stopId)
            localSignals.update { it.copy(message = "Stop removed") }
            onDeleted()
        }
    }

    fun setStopCompleted(stopId: Long, completed: Boolean) {
        viewModelScope.launch {
            repository.setStopCompleted(stopId, completed)
        }
    }

    fun setStopTravelMode(stopId: Long, mode: TravelModePreference) {
        viewModelScope.launch {
            repository.setStopTravelMode(stopId, mode, uiState.value.activeOrigin)
        }
    }

    fun toggleChecklistItem(itemId: Long, checked: Boolean) {
        viewModelScope.launch {
            repository.toggleChecklistItem(itemId, checked)
        }
    }

    fun addChecklistItem(stopId: Long, text: String) {
        viewModelScope.launch {
            repository.addChecklistItem(stopId, text)
        }
    }

    fun deleteChecklistItem(itemId: Long) {
        viewModelScope.launch {
            repository.deleteChecklistItem(itemId)
        }
    }

    fun importCalendarEvent(event: CalendarEventItem) {
        viewModelScope.launch {
            val id = repository.importCalendarEvent(event, uiState.value.activeOrigin)
            if (id != null) {
                localSignals.update {
                    it.copy(
                        selectedStopId = id,
                        message = "Imported \"${event.title}\" with route timing"
                    )
                }
            }
        }
    }

    fun saveFavoritePlace(
        name: String,
        address: String,
        latitude: Double,
        longitude: Double,
        category: PlaceCategory
    ) {
        viewModelScope.launch {
            repository.savePlace(
                SavedPlace(
                    name = name.trim(),
                    address = address.trim(),
                    latitude = latitude,
                    longitude = longitude,
                    category = category
                )
            )
            localSignals.update { it.copy(message = "Saved \"$name\"") }
        }
    }

    fun deleteSavedPlace(id: Long) {
        viewModelScope.launch {
            repository.deletePlace(id)
        }
    }

    suspend fun geocodeAddress(context: Context, query: String): GeoPoint? {
        localSignals.update { it.copy(isGeocoding = true) }
        val result = repository.placeSearchEngine.searchPlaces(context, query, uiState.value.activeOrigin)
            .firstOrNull()
            ?.let { GeoPoint(it.latitude, it.longitude) }
            ?: repository.routeEngine.geocodeAddress(context, query)
        localSignals.update { it.copy(isGeocoding = false) }
        return result
    }

    suspend fun searchPlaces(context: Context, query: String): List<PlaceSearchResult> {
        return repository.placeSearchEngine.searchPlaces(context, query, uiState.value.activeOrigin)
    }

    suspend fun resolvePlace(result: PlaceSearchResult): PlaceSearchResult {
        return repository.placeSearchEngine.resolvePlace(result)
    }

    suspend fun reverseGeocode(context: Context, point: GeoPoint): PlaceSearchResult? {
        return repository.placeSearchEngine.reverseGeocode(context, point)
    }

    fun updateDefaultTravelMode(mode: TravelModePreference) {
        viewModelScope.launch { repository.preferencesRepository.setDefaultTravelMode(mode) }
    }

    fun updateWalkMaxDistance(meters: Int) {
        viewModelScope.launch { repository.preferencesRepository.setWalkMaxDistanceMeters(meters) }
    }

    fun updateWalkMaxMinutes(minutes: Int) {
        viewModelScope.launch { repository.preferencesRepository.setWalkMaxMinutes(minutes) }
    }

    fun updateDefaultBuffer(minutes: Int) {
        viewModelScope.launch { repository.preferencesRepository.setDefaultBufferMinutes(minutes) }
    }

    fun updateUseMetric(metric: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setUseMetricUnits(metric) }
    }

    fun updateRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setRemindersEnabled(enabled)
            repository.rescheduleAllReminders(uiState.value.activeOrigin)
        }
    }

    companion object {
        fun factory(repository: DayRouteRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(repository) as T
                }
            }
    }
}
