package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.PlaceCategory

private val DarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = OnCobaltPrimaryDark,
    primaryContainer = SoftCobaltContainerDark,
    onPrimaryContainer = OnSoftCobaltContainerDark,
    secondary = EmeraldWalkSecondaryDark,
    onSecondary = OnEmeraldSecondaryDark,
    secondaryContainer = MintWalkContainerDark,
    onSecondaryContainer = OnMintWalkContainerDark,
    tertiary = CoralUrgentTertiaryDark,
    onTertiary = OnCoralTertiaryDark,
    tertiaryContainer = PeachSunContainerDark,
    onTertiaryContainer = OnPeachSunContainerDark,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = OnCobaltPrimary,
    primaryContainer = SoftCobaltContainer,
    onPrimaryContainer = OnSoftCobaltContainer,
    secondary = EmeraldWalkSecondary,
    onSecondary = OnEmeraldSecondary,
    secondaryContainer = MintWalkContainer,
    onSecondaryContainer = OnMintWalkContainer,
    tertiary = CoralUrgentTertiary,
    onTertiary = OnCoralTertiary,
    tertiaryContainer = PeachSunContainer,
    onTertiaryContainer = OnPeachSunContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

// Soft iOS continuous squircle shapes
val DayRouteShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object DayRouteGradients {
    // Clean iOS-calibrated vibrant brushes
    val primaryHeader = Brush.linearGradient(
        listOf(Color(0xFF007AFF), Color(0xFF0A84FF))
    )
    val driveActive = Brush.linearGradient(
        listOf(Color(0xFF007AFF), Color(0xFF32ADE6))
    )
    val walkActive = Brush.linearGradient(
        listOf(Color(0xFF34C759), Color(0xFF30B0C7))
    )
    val autoActive = Brush.linearGradient(
        listOf(Color(0xFF5856D6), Color(0xFF007AFF))
    )
    val urgentAlert = Brush.linearGradient(
        listOf(Color(0xFFFF9500), Color(0xFFFF6B00))
    )
    val overdueAlert = Brush.linearGradient(
        listOf(Color(0xFFFF3B30), Color(0xFFE02424))
    )
    val calendarSync = Brush.linearGradient(
        listOf(Color(0xFF5856D6), Color(0xFF007AFF))
    )
    val heroOverlay = Brush.verticalGradient(
        listOf(Color(0x14000000), Color(0xBB000000))
    )

    fun categoryColor(category: PlaceCategory): Color = when (category) {
        PlaceCategory.WORK -> RouteDriveIndigo
        PlaceCategory.MEETING -> RouteDriveBlue
        PlaceCategory.ERRAND -> AccentSky
        PlaceCategory.CAFE -> CoralUrgentTertiary
        PlaceCategory.HOME -> EmeraldWalkSecondary
        PlaceCategory.FITNESS -> AccentRose
        PlaceCategory.PERSONAL -> AccentViolet
    }
}

@Composable
fun DayRouteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DayRouteTypography,
        shapes = DayRouteShapes,
        content = content
    )
}
