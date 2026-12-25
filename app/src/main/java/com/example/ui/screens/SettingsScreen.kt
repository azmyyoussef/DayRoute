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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TravelModePreference
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.RouteAlertAmber
import com.example.ui.theme.RouteCalendarIndigo
import com.example.ui.theme.RouteDriveBlue
import com.example.ui.theme.RouteWalkEmerald
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    hasNotificationPermission: Boolean,
    onRequestLocation: () -> Unit,
    onRequestCalendar: () -> Unit,
    onRequestNotifications: () -> Unit,
    onUpdateDefaultMode: (TravelModePreference) -> Unit,
    onUpdateWalkMaxDistance: (Int) -> Unit,
    onUpdateWalkMaxMinutes: (Int) -> Unit,
    onUpdateDefaultBuffer: (Int) -> Unit,
    onUpdateUseMetric: (Boolean) -> Unit,
    onUpdateRemindersEnabled: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // iOS Settings-style top bar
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
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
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
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Route suggestions", style = MaterialTheme.typography.titleMedium)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TravelModePreference.entries.forEach { mode ->
                                val selected = prefs.defaultTravelMode == mode
                                val brush = when (mode) {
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
                                            if (selected) Modifier.background(brush)
                                            else Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                        )
                                        .clickable { onUpdateDefaultMode(mode) }
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White
                                        else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                            }
                        }

                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Prefer walking up to", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = FormatUtils.formatDistance(
                                        prefs.walkMaxDistanceMeters.toDouble(),
                                        prefs.useMetricUnits
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RouteWalkEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = prefs.walkMaxDistanceMeters.toFloat(),
                                onValueChange = { onUpdateWalkMaxDistance((it / 200f).roundToInt() * 200) },
                                valueRange = 400f..4000f
                            )
                        }

                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Max walk time", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${prefs.walkMaxMinutes} min",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RouteWalkEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = prefs.walkMaxMinutes.toFloat(),
                                onValueChange = { onUpdateWalkMaxMinutes(it.roundToInt()) },
                                valueRange = 10f..45f
                            )
                        }

                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Default leave-early buffer", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${prefs.defaultBufferMinutes} min",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RouteAlertAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = prefs.defaultBufferMinutes.toFloat(),
                                onValueChange = { onUpdateDefaultBuffer(it.roundToInt()) },
                                valueRange = 0f..30f,
                                steps = 5
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Use kilometers (km)", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = prefs.useMetricUnits, onCheckedChange = onUpdateUseMetric)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Automatic departure alerts", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = prefs.remindersEnabled, onCheckedChange = onUpdateRemindersEnabled)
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
                        Text("Connected permissions", style = MaterialTheme.typography.titleMedium)
                        PermissionRow(
                            icon = Icons.Rounded.LocationOn,
                            tint = RouteDriveBlue,
                            label = "Foreground location",
                            granted = uiState.hasLocationPermission,
                            onGrant = onRequestLocation
                        )
                        PermissionRow(
                            icon = Icons.Rounded.CalendarMonth,
                            tint = RouteCalendarIndigo,
                            label = "Google Calendar sync",
                            granted = uiState.hasCalendarPermission,
                            onGrant = onRequestCalendar
                        )
                        PermissionRow(
                            icon = Icons.Rounded.Notifications,
                            tint = RouteAlertAmber,
                            label = "Departure notifications",
                            granted = hasNotificationPermission,
                            onGrant = onRequestNotifications
                        )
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Maps & Storage status", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = if (uiState.isLiveMapsKeyConfigured) {
                                "Google Maps SDK & live Directions API active."
                            } else {
                                stringResource(R.string.maps_key_banner)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.local_storage_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        if (granted) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = "Enabled",
                tint = RouteWalkEmerald,
                modifier = Modifier.size(22.dp)
            )
        } else {
            TextButton(onClick = onGrant) { Text("Enable", fontWeight = FontWeight.Bold) }
        }
    }
}
