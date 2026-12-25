package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.TravelModePreference
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dayroute_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val DEFAULT_TRAVEL_MODE = stringPreferencesKey("default_travel_mode")
        val WALK_MAX_DISTANCE = intPreferencesKey("walk_max_distance_meters")
        val WALK_MAX_MINUTES = intPreferencesKey("walk_max_minutes")
        val DEFAULT_BUFFER_MINUTES = intPreferencesKey("default_buffer_minutes")
        val USE_METRIC_UNITS = booleanPreferencesKey("use_metric_units")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            defaultTravelMode = TravelModePreference.fromName(prefs[Keys.DEFAULT_TRAVEL_MODE]),
            walkMaxDistanceMeters = prefs[Keys.WALK_MAX_DISTANCE] ?: 1600,
            walkMaxMinutes = prefs[Keys.WALK_MAX_MINUTES] ?: 22,
            defaultBufferMinutes = prefs[Keys.DEFAULT_BUFFER_MINUTES] ?: 10,
            useMetricUnits = prefs[Keys.USE_METRIC_UNITS] ?: false,
            remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: true
        )
    }

    suspend fun setDefaultTravelMode(mode: TravelModePreference) {
        context.dataStore.edit { it[Keys.DEFAULT_TRAVEL_MODE] = mode.name }
    }

    suspend fun setWalkMaxDistanceMeters(meters: Int) {
        context.dataStore.edit { it[Keys.WALK_MAX_DISTANCE] = meters.coerceIn(400, 5000) }
    }

    suspend fun setWalkMaxMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.WALK_MAX_MINUTES] = minutes.coerceIn(5, 45) }
    }

    suspend fun setDefaultBufferMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_BUFFER_MINUTES] = minutes.coerceIn(0, 45) }
    }

    suspend fun setUseMetricUnits(metric: Boolean) {
        context.dataStore.edit { it[Keys.USE_METRIC_UNITS] = metric }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }
}
