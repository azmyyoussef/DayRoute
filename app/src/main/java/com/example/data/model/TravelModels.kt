package com.example.data.model

import androidx.compose.runtime.Immutable

enum class TravelModePreference(val label: String) {
    AUTO("Auto"),
    DRIVE("Drive"),
    WALK("Walk");

    companion object {
        fun fromName(value: String?): TravelModePreference =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: AUTO
    }
}

enum class RouteMode(val label: String, val mapsQueryMode: String) {
    DRIVE("Drive", "d"),
    WALK("Walk", "w")
}

enum class PlaceCategory(val label: String) {
    WORK("Work"),
    MEETING("Meeting"),
    ERRAND("Errand"),
    CAFE("Coffee"),
    HOME("Home"),
    FITNESS("Fitness"),
    PERSONAL("Personal");

    companion object {
        fun fromName(value: String?): PlaceCategory =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: MEETING
    }
}

enum class RouteSource {
    GOOGLE_DIRECTIONS,
    ESTIMATED
}

enum class DepartureUrgency {
    UPCOMING,
    PREPARE_SOON,
    LEAVE_NOW,
    OVERDUE,
    COMPLETED
}

@Immutable
data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

@Immutable
data class ModeRouteEstimate(
    val mode: RouteMode,
    val durationMinutes: Int,
    val distanceMeters: Double,
    val summary: String,
    val polylinePoints: List<GeoPoint>,
    val source: RouteSource
)

@Immutable
data class RouteSuggestion(
    val origin: GeoPoint,
    val originLabel: String,
    val destination: GeoPoint,
    val drive: ModeRouteEstimate,
    val walk: ModeRouteEstimate,
    val recommendedMode: RouteMode,
    val recommendationReason: String,
    val selectedMode: RouteMode,
    val leaveByMillis: Long,
    val urgency: DepartureUrgency,
    val minutesUntilLeave: Long
) {
    val activeEstimate: ModeRouteEstimate
        get() = if (selectedMode == RouteMode.WALK) walk else drive
}

@Immutable
data class ScheduledStop(
    val id: Long = 0,
    val title: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val arriveByMillis: Long,
    val durationMinutes: Int = 60,
    val travelModePreference: TravelModePreference = TravelModePreference.AUTO,
    val bufferMinutes: Int = 10,
    val category: PlaceCategory = PlaceCategory.MEETING,
    val workspaceNotes: String = "",
    val meetingUrl: String = "",
    val documentUrl: String = "",
    val attendeeEmail: String = "",
    val calendarEventId: Long? = null,
    val isCompleted: Boolean = false,
    val reminderEnabled: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Immutable
data class PrepChecklistItem(
    val id: Long = 0,
    val stopId: Long,
    val text: String,
    val isChecked: Boolean = false
)

@Immutable
data class SavedPlace(
    val id: Long = 0,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: PlaceCategory = PlaceCategory.WORK
)

@Immutable
data class CalendarEventItem(
    val eventId: Long,
    val title: String,
    val location: String,
    val description: String,
    val startMillis: Long,
    val endMillis: Long,
    val calendarName: String,
    val calendarColor: Int,
    val meetingUrl: String,
    val isAllDay: Boolean
)

@Immutable
data class StopWithDetails(
    val stop: ScheduledStop,
    val checklist: List<PrepChecklistItem>,
    val routeSuggestion: RouteSuggestion,
    val hasConflictWithPrevious: Boolean = false,
    val conflictMinutes: Int = 0
)

@Immutable
data class UserPreferences(
    val defaultTravelMode: TravelModePreference = TravelModePreference.AUTO,
    val walkMaxDistanceMeters: Int = 1600,
    val walkMaxMinutes: Int = 22,
    val defaultBufferMinutes: Int = 10,
    val useMetricUnits: Boolean = false,
    val remindersEnabled: Boolean = true
)

@Immutable
data class PlaceSearchResult(
    val id: String,
    val primaryName: String,
    val secondaryAddress: String,
    val fullAddress: String,
    val latitude: Double,
    val longitude: Double,
    val typeLabel: String = "",
    val isSavedPlace: Boolean = false,
    val needsDetailsResolution: Boolean = false
)

