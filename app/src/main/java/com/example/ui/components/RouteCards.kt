package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DepartureUrgency
import com.example.data.model.RouteMode
import com.example.data.model.StopWithDetails
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.RouteDriveBlue
import com.example.ui.theme.RouteWalkEmerald
import com.example.ui.util.FormatUtils

@Composable
fun DepartureAlertBanner(
    item: StopWithDetails,
    useMetric: Boolean,
    onOpenRoute: () -> Unit,
    onNavigateNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val suggestion = item.routeSuggestion
    val isUrgent = suggestion.urgency == DepartureUrgency.LEAVE_NOW ||
        suggestion.urgency == DepartureUrgency.OVERDUE
    val bgBrush = when {
        suggestion.urgency == DepartureUrgency.OVERDUE -> DayRouteGradients.overdueAlert
        suggestion.urgency == DepartureUrgency.LEAVE_NOW -> DayRouteGradients.urgentAlert
        suggestion.selectedMode == RouteMode.WALK -> DayRouteGradients.walkActive
        else -> DayRouteGradients.driveActive
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(bgBrush)
            .clickable(onClick = onOpenRoute)
            .padding(16.dp)
            .testTag("departure_alert_banner")
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f))
                    ) {
                        Icon(
                            imageVector = when {
                                isUrgent -> Icons.Rounded.Warning
                                suggestion.selectedMode == RouteMode.WALK ->
                                    Icons.AutoMirrored.Rounded.DirectionsWalk
                                else -> Icons.Rounded.DirectionsCar
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = FormatUtils.formatLeaveCountdown(suggestion.minutesUntilLeave),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${item.stop.title} • Arrive ${FormatUtils.formatTime(item.stop.arriveByMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${suggestion.selectedMode.label} • ${suggestion.activeEstimate.durationMinutes} min • ${
                        FormatUtils.formatDistance(suggestion.activeEstimate.distanceMeters, useMetric)
                    }",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.92f)
                )
                Button(
                    onClick = onNavigateNow,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = if (isUrgent) Color(0xFFD9480F) else RouteDriveBlue
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("alert_start_nav_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Go", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun RouteModeBadge(
    mode: RouteMode,
    durationMinutes: Int,
    modifier: Modifier = Modifier,
    recommended: Boolean = false
) {
    val color = if (mode == RouteMode.WALK) RouteWalkEmerald else RouteDriveBlue
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = if (mode == RouteMode.WALK) {
                    Icons.AutoMirrored.Rounded.DirectionsWalk
                } else {
                    Icons.Rounded.DirectionsCar
                },
                contentDescription = mode.label,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${mode.label} ${durationMinutes}m",
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold
            )
            if (recommended) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Recommended",
                    tint = color,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

@Composable
fun RouteComparisonCard(
    item: StopWithDetails,
    useMetric: Boolean,
    onSelectDrive: () -> Unit,
    onSelectWalk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = item.routeSuggestion
    val driveSelected = s.selectedMode == RouteMode.DRIVE
    val walkSelected = s.selectedMode == RouteMode.WALK

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        ModeChoiceCard(
            label = "Drive",
            duration = "${s.drive.durationMinutes} min",
            distance = FormatUtils.formatDistance(s.drive.distanceMeters, useMetric),
            selected = driveSelected,
            recommended = s.recommendedMode == RouteMode.DRIVE,
            activeColor = RouteDriveBlue,
            icon = Icons.Rounded.DirectionsCar,
            onClick = onSelectDrive,
            testTag = "route_option_drive",
            modifier = Modifier.weight(1f)
        )
        ModeChoiceCard(
            label = "Walk",
            duration = "${s.walk.durationMinutes} min",
            distance = FormatUtils.formatDistance(s.walk.distanceMeters, useMetric),
            selected = walkSelected,
            recommended = s.recommendedMode == RouteMode.WALK,
            activeColor = RouteWalkEmerald,
            icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
            onClick = onSelectWalk,
            testTag = "route_option_walk",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ModeChoiceCard(
    label: String,
    duration: String,
    distance: String,
    selected: Boolean,
    recommended: Boolean,
    activeColor: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) activeColor else MaterialTheme.colorScheme.background,
        border = if (selected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .height(68.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) Color.White.copy(alpha = 0.22f)
                            else activeColor.copy(alpha = 0.14f)
                        )
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (selected) Color.White else activeColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        if (recommended) {
                            Spacer(Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Recommended",
                                tint = if (selected) Color.White else activeColor,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                    Text(
                        text = "$duration • $distance",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) Color.White.copy(alpha = 0.88f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
