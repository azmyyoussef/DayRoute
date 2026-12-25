package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object MapRoute

@Serializable
data object ScheduleRoute

@Serializable
data object CalendarRoute

@Serializable
data object WorkspaceRoute

@Serializable
data object SettingsRoute

@Serializable
data class StopEditorRoute(
    val stopId: Long? = null,
    val prefillTitle: String? = null,
    val prefillAddress: String? = null,
    val prefillLat: Double? = null,
    val prefillLng: Double? = null,
    val prefillDateMillis: Long? = null
)

@Serializable
data class StopDetailRoute(val stopId: Long)
