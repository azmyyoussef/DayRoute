package com.example.data.repository

import android.content.Context
import com.example.data.calendar.CalendarSyncManager
import com.example.data.local.DayRouteDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.PrepChecklistItemEntity
import com.example.data.local.SavedPlaceEntity
import com.example.data.local.ScheduledStopEntity
import com.example.data.location.LocationTracker
import com.example.data.model.CalendarEventItem
import com.example.data.model.GeoPoint
import com.example.data.model.PrepChecklistItem
import com.example.data.model.SavedPlace
import com.example.data.model.ScheduledStop
import com.example.data.model.TravelModePreference
import com.example.data.model.UserPreferences
import com.example.data.routing.PlaceSearchEngine
import com.example.data.routing.RouteEngine
import com.example.reminders.DepartureReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class DayRouteRepository(
    private val context: Context,
    private val database: DayRouteDatabase,
    val preferencesRepository: PreferencesRepository,
    val routeEngine: RouteEngine,
    val placeSearchEngine: PlaceSearchEngine,
    val calendarSyncManager: CalendarSyncManager,
    val locationTracker: LocationTracker,
    private val reminderScheduler: DepartureReminderScheduler
) {
    private val stopDao = database.scheduledStopDao()
    private val checklistDao = database.prepChecklistDao()
    private val savedPlaceDao = database.savedPlaceDao()

    val stopsFlow: Flow<List<ScheduledStop>> = stopDao.observeAllStops()
        .map { list -> list.map { it.toDomain() } }

    val checklistItemsFlow: Flow<List<PrepChecklistItem>> = checklistDao.observeAllItems()
        .map { list -> list.map { it.toDomain() } }

    val savedPlacesFlow: Flow<List<SavedPlace>> = savedPlaceDao.observeSavedPlaces()
        .map { list -> list.map { it.toDomain() } }

    val preferencesFlow: Flow<UserPreferences> = preferencesRepository.preferencesFlow

    suspend fun getStopById(id: Long): ScheduledStop? = stopDao.getStopById(id)?.toDomain()

    suspend fun getChecklistForStop(stopId: Long): List<PrepChecklistItem> =
        checklistDao.getItemsForStop(stopId).map { it.toDomain() }

    suspend fun saveStop(
        stop: ScheduledStop,
        checklistTexts: List<String>,
        currentOrigin: GeoPoint
    ): Long {
        val savedId = stopDao.upsertStop(ScheduledStopEntity.fromDomain(stop))
        checklistDao.deleteItemsForStop(savedId)
        val cleanItems = checklistTexts
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { PrepChecklistItemEntity(stopId = savedId, text = it, isChecked = false) }
        if (cleanItems.isNotEmpty()) {
            checklistDao.insertItems(cleanItems)
        }

        val prefs = preferencesFlow.first()
        val persistedStop = stop.copy(id = savedId)
        if (prefs.remindersEnabled && persistedStop.reminderEnabled && !persistedStop.isCompleted) {
            val suggestion = routeEngine.computeSuggestion(
                origin = currentOrigin,
                originLabel = "Current location",
                stop = persistedStop,
                prefs = prefs
            )
            reminderScheduler.scheduleReminder(
                stop = persistedStop,
                leaveByMillis = suggestion.leaveByMillis,
                recommendedMode = suggestion.selectedMode,
                durationMinutes = suggestion.activeEstimate.durationMinutes
            )
        } else {
            reminderScheduler.cancelReminder(savedId)
        }
        return savedId
    }

    suspend fun deleteStop(stopId: Long) {
        reminderScheduler.cancelReminder(stopId)
        stopDao.deleteStopById(stopId)
    }

    suspend fun setStopCompleted(stopId: Long, completed: Boolean) {
        stopDao.setCompleted(stopId, completed)
        if (completed) {
            reminderScheduler.cancelReminder(stopId)
        }
    }

    suspend fun setStopTravelMode(stopId: Long, mode: TravelModePreference, currentOrigin: GeoPoint) {
        stopDao.updateTravelMode(stopId, mode.name)
        val stop = stopDao.getStopById(stopId)?.toDomain() ?: return
        val prefs = preferencesFlow.first()
        if (prefs.remindersEnabled && stop.reminderEnabled && !stop.isCompleted) {
            val suggestion = routeEngine.computeSuggestion(currentOrigin, "Current location", stop, prefs)
            reminderScheduler.scheduleReminder(
                stop = stop,
                leaveByMillis = suggestion.leaveByMillis,
                recommendedMode = suggestion.selectedMode,
                durationMinutes = suggestion.activeEstimate.durationMinutes
            )
        }
    }

    suspend fun toggleChecklistItem(itemId: Long, checked: Boolean) {
        checklistDao.setChecked(itemId, checked)
    }

    suspend fun addChecklistItem(stopId: Long, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        checklistDao.insertItem(
            PrepChecklistItemEntity(stopId = stopId, text = clean, isChecked = false)
        )
    }

    suspend fun deleteChecklistItem(itemId: Long) {
        checklistDao.deleteItemById(itemId)
    }

    suspend fun savePlace(place: SavedPlace): Long =
        savedPlaceDao.upsertPlace(SavedPlaceEntity.fromDomain(place))

    suspend fun deletePlace(id: Long) = savedPlaceDao.deletePlaceById(id)

    suspend fun importCalendarEvent(
        event: CalendarEventItem,
        fallbackOrigin: GeoPoint
    ): Long? {
        if (stopDao.getStopByCalendarEventId(event.eventId) != null) return null
        val prefs = preferencesFlow.first()
        val geocoded = if (event.location.isNotBlank()) {
            placeSearchEngine.searchPlaces(context, event.location, fallbackOrigin)
                .firstOrNull()
                ?.let { GeoPoint(it.latitude, it.longitude) }
                ?: routeEngine.geocodeAddress(context, event.location)
        } else {
            null
        }
        val dest = geocoded ?: fallbackOrigin
        val duration = ((event.endMillis - event.startMillis) / 60_000L)
            .toInt()
            .coerceIn(15, 480)
        val stop = ScheduledStop(
            title = event.title,
            address = event.location.ifBlank { "Location not set — tap to edit" },
            latitude = dest.latitude,
            longitude = dest.longitude,
            arriveByMillis = event.startMillis,
            durationMinutes = duration,
            travelModePreference = prefs.defaultTravelMode,
            bufferMinutes = prefs.defaultBufferMinutes,
            workspaceNotes = event.description.take(400),
            meetingUrl = event.meetingUrl,
            calendarEventId = event.eventId,
            reminderEnabled = prefs.remindersEnabled
        )
        return saveStop(stop, emptyList(), fallbackOrigin)
    }

    suspend fun rescheduleAllReminders(origin: GeoPoint) {
        val prefs = preferencesFlow.first()
        val stops = stopsFlow.first()
        for (stop in stops) {
            if (!prefs.remindersEnabled || !stop.reminderEnabled || stop.isCompleted) {
                reminderScheduler.cancelReminder(stop.id)
            } else {
                val suggestion = routeEngine.computeSuggestion(origin, "Current location", stop, prefs)
                reminderScheduler.scheduleReminder(
                    stop = stop,
                    leaveByMillis = suggestion.leaveByMillis,
                    recommendedMode = suggestion.selectedMode,
                    durationMinutes = suggestion.activeEstimate.durationMinutes
                )
            }
        }
    }
}
