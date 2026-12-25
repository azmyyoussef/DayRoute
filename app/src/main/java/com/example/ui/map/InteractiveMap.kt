package com.example.ui.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.GeoPoint
import com.example.data.model.RouteMode
import com.example.data.model.StopWithDetails
import com.example.ui.theme.DayRouteGradients
import com.example.ui.theme.RouteDriveBlue
import com.example.ui.theme.RouteDriveIndigo
import com.example.ui.theme.RouteLateRed
import com.example.ui.theme.RouteWalkEmerald
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private const val TILE_SIZE = 256.0
private const val MIN_ZOOM = 2.5f
private const val MAX_ZOOM = 18.0f

private fun worldSize(zoom: Double): Double = TILE_SIZE * 2.0.pow(zoom)

private fun lonToWorldX(lon: Double, zoom: Double): Double =
    ((lon + 180.0) / 360.0) * worldSize(zoom)

private fun latToWorldY(lat: Double, zoom: Double): Double {
    val clamped = lat.coerceIn(-85.0511, 85.0511)
    val rad = clamped * PI / 180.0
    return ((1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0) * worldSize(zoom)
}

private fun worldXToLon(wx: Double, zoom: Double): Double =
    (wx / worldSize(zoom)) * 360.0 - 180.0

private fun worldYToLat(wy: Double, zoom: Double): Double {
    val n = PI - (2.0 * PI * wy) / worldSize(zoom)
    return (180.0 / PI) * atan(sinh(n))
}

private fun wrapTileX(x: Int, z: Int): Int {
    val count = 1 shl z
    return ((x % count) + count) % count
}

data class MapZoomCommand(val id: Int, val delta: Float)

/**
 * Pure Jetpack Compose slippy map powered by OkHttp multi-provider live tiles
 * (CARTO Voyager, Esri World Street / Imagery, OpenStreetMap, CARTO Dark).
 *
 * Key reliability improvements over legacy Google Maps / osmdroid / v1 Canvas:
 * - Zero API keys, zero Play Services, zero WebView/AndroidView surface bugs.
 * - Independent coroutine scope so panning/pinching never cancels downloads.
 * - Automatic 3-provider fallback per tile + 40 MB OkHttp disk cache + 160-tile LRU.
 * - Parent-tile over-zoom drawing so zooming stays continuous with no blank flashes.
 * - Focal-point pinch zoom, smooth pan, double-tap zoom, pin labels, and tap-to-pin.
 */
@Composable
fun DayRouteMapView(
    origin: GeoPoint,
    stops: List<StopWithDetails>,
    selectedStopId: Long?,
    onSelectStop: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showOriginDot: Boolean = true,
    pinLocation: GeoPoint? = null,
    onMapClick: ((GeoPoint) -> Unit)? = null,
    recenterTrigger: Int = 0,
    zoomCommand: MapZoomCommand? = null,
    layerStyle: MapLayerStyle? = null,
    showAttribution: Boolean = true,
    showStatusPill: Boolean = true,
    interactivePanZoom: Boolean = true
) {
    val effectiveStyle = layerStyle ?: MapLayerStyle.HYBRID
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var centerLat by remember { mutableDoubleStateOf(pinLocation?.latitude ?: origin.latitude) }
    var centerLon by remember { mutableDoubleStateOf(pinLocation?.longitude ?: origin.longitude) }
    var zoom by remember {
        mutableFloatStateOf(
            when {
                pinLocation != null -> 15.0f
                stops.isEmpty() -> 14.2f
                else -> 13.4f
            }
        )
    }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    // Monotonic tick bumped whenever a tile finishes loading so Canvas redraws cleanly
    var tileRevision by remember { mutableIntStateOf(0) }
    var activeRequests by remember { mutableIntStateOf(0) }
    var failedInView by remember { mutableIntStateOf(0) }
    var retryTick by remember { mutableIntStateOf(0) }

    val selectedStop = stops.firstOrNull { it.stop.id == selectedStopId } ?: stops.firstOrNull()

    // Fit camera cleanly when origin/pin/selection changes or recenter is tapped
    LaunchedEffect(recenterTrigger, selectedStopId, stops.size, pinLocation?.latitude, pinLocation?.longitude) {
        if (pinLocation != null) {
            centerLat = pinLocation.latitude
            centerLon = pinLocation.longitude
            if (zoom < 13f || recenterTrigger > 0) zoom = 15.2f
            return@LaunchedEffect
        }
        val pts = buildList {
            if (showOriginDot) add(origin)
            if (selectedStop != null) {
                add(GeoPoint(selectedStop.stop.latitude, selectedStop.stop.longitude))
            } else {
                stops.forEach { add(GeoPoint(it.stop.latitude, it.stop.longitude)) }
            }
        }
        when {
            pts.size >= 2 -> {
                val minLat = pts.minOf { it.latitude }
                val maxLat = pts.maxOf { it.latitude }
                val minLon = pts.minOf { it.longitude }
                val maxLon = pts.maxOf { it.longitude }
                centerLat = (minLat + maxLat) / 2.0
                centerLon = (minLon + maxLon) / 2.0
                val span = maxOf(maxLat - minLat, maxLon - minLon)
                zoom = when {
                    span < 0.004 -> 15.8f
                    span < 0.012 -> 14.6f
                    span < 0.035 -> 13.4f
                    span < 0.09 -> 12.1f
                    span < 0.25 -> 10.9f
                    span < 0.8 -> 9.4f
                    span < 2.5 -> 8.0f
                    else -> 6.0f
                }
            }
            pts.size == 1 -> {
                centerLat = pts.first().latitude
                centerLon = pts.first().longitude
                if (recenterTrigger > 0) zoom = 14.8f
            }
        }
    }

    LaunchedEffect(zoomCommand?.id) {
        val cmd = zoomCommand ?: return@LaunchedEffect
        if (cmd.id > 0 && cmd.delta != 0f) {
            zoom = (zoom + cmd.delta).coerceIn(MIN_ZOOM, MAX_ZOOM)
        }
    }

    val tileZ = zoom.roundToInt().coerceIn(2, 18)
    val visibleTiles = remember(centerLat, centerLon, tileZ, viewSize) {
        if (viewSize.width <= 0 || viewSize.height <= 0) {
            emptyList()
        } else {
            val zDouble = tileZ.toDouble()
            val cwx = lonToWorldX(centerLon, zDouble)
            val cwy = latToWorldY(centerLat, zDouble)
            val halfW = viewSize.width / 2.0
            val halfH = viewSize.height / 2.0
            val maxY = (1 shl tileZ) - 1
            val minX = floor((cwx - halfW) / TILE_SIZE).toInt()
            val maxX = floor((cwx + halfW) / TILE_SIZE).toInt()
            val minY = floor((cwy - halfH) / TILE_SIZE).toInt().coerceIn(0, maxY)
            val maxYIdx = floor((cwy + halfH) / TILE_SIZE).toInt().coerceIn(0, maxY)
            val result = ArrayList<Pair<Int, Int>>()
            for (ty in minY..maxYIdx) {
                for (tx in minX..maxX) {
                    result.add(tx to ty)
                }
            }
            result
        }
    }

    // Launch non-cancelling downloads in `scope` so panning never kills in-flight requests
    LaunchedEffect(effectiveStyle, tileZ, visibleTiles, retryTick) {
        if (visibleTiles.isEmpty()) return@LaunchedEffect
        for ((tx, ty) in visibleTiles) {
            val wrappedX = wrapTileX(tx, tileZ)
            val baseKey = TileKey(effectiveStyle, tileZ, wrappedX, ty)
            if (MapTileEngine.getMemoryTile(baseKey) == null && !MapTileEngine.shouldSkipFetch(baseKey)) {
                activeRequests += 1
                scope.launch {
                    val bmp = MapTileEngine.fetchTile(baseKey)
                    activeRequests = (activeRequests - 1).coerceAtLeast(0)
                    if (bmp != null) {
                        failedInView = 0
                        tileRevision += 1
                    } else {
                        failedInView += 1
                    }
                }
            }
            if (effectiveStyle.hasLabelOverlay) {
                val overlayKey = TileKey(effectiveStyle, tileZ, wrappedX, ty, isOverlay = true)
                if (MapTileEngine.getMemoryTile(overlayKey) == null && !MapTileEngine.shouldSkipFetch(overlayKey)) {
                    scope.launch {
                        val overlayBmp = MapTileEngine.fetchTile(overlayKey)
                        if (overlayBmp != null) {
                            tileRevision += 1
                        }
                    }
                }
            }
        }
    }

    val loadedVisibleCount = remember(visibleTiles, effectiveStyle, tileZ, tileRevision) {
        visibleTiles.count { (tx, ty) ->
            MapTileEngine.getMemoryTile(TileKey(effectiveStyle, tileZ, wrapTileX(tx, tileZ), ty)) != null
        }
    }

    val currentStops by rememberUpdatedState(stops)
    val currentOnSelectStop by rememberUpdatedState(onSelectStop)
    val currentOnMapClick by rememberUpdatedState(onMapClick)

    val bgColor = when (effectiveStyle) {
        MapLayerStyle.DARK -> Color(0xFF1A1D24)
        MapLayerStyle.HYBRID, MapLayerStyle.SATELLITE -> Color(0xFF13222E)
        MapLayerStyle.STANDARD -> Color(0xFFECEFF3)
        MapLayerStyle.STREET -> Color(0xFFEEECE6)
    }
    val subtleGridColor = when (effectiveStyle) {
        MapLayerStyle.DARK, MapLayerStyle.HYBRID, MapLayerStyle.SATELLITE -> Color.White.copy(alpha = 0.06f)
        else -> Color.Black.copy(alpha = 0.045f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .onSizeChanged { viewSize = it }
            .then(
                if (interactivePanZoom) {
                    Modifier.pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, gestureZoom, _ ->
                            val oldZoom = zoom.toDouble()
                            val newZoom = (oldZoom + ln(gestureZoom.toDouble()) / ln(2.0))
                                .coerceIn(MIN_ZOOM.toDouble(), MAX_ZOOM.toDouble())

                            val halfW = size.width / 2.0
                            val halfH = size.height / 2.0
                            val oldCwx = lonToWorldX(centerLon, oldZoom)
                            val oldCwy = latToWorldY(centerLat, oldZoom)

                            // World position currently under the user's fingers
                            val anchorWx = oldCwx + (centroid.x - halfW)
                            val anchorWy = oldCwy + (centroid.y - halfH)
                            val scaleRatio = 2.0.pow(newZoom - oldZoom)

                            // Keep the focal point pinned while applying drag pan
                            val newCwx = anchorWx * scaleRatio - (centroid.x + pan.x - halfW)
                            val newCwy = anchorWy * scaleRatio - (centroid.y + pan.y - halfH)

                            zoom = newZoom.toFloat()
                            centerLon = worldXToLon(newCwx, newZoom).coerceIn(-179.95, 179.95)
                            centerLat = worldYToLat(newCwy, newZoom).coerceIn(-84.5, 84.5)
                        }
                    }
                } else {
                    Modifier
                }
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        if (!interactivePanZoom) return@detectTapGestures
                        val oldZoom = zoom.toDouble()
                        val newZoom = (oldZoom + 1.0).coerceIn(MIN_ZOOM.toDouble(), MAX_ZOOM.toDouble())
                        val halfW = size.width / 2.0
                        val halfH = size.height / 2.0
                        val oldCwx = lonToWorldX(centerLon, oldZoom)
                        val oldCwy = latToWorldY(centerLat, oldZoom)
                        val anchorWx = oldCwx + (tap.x - halfW)
                        val anchorWy = oldCwy + (tap.y - halfH)
                        val ratio = 2.0.pow(newZoom - oldZoom)
                        zoom = newZoom.toFloat()
                        centerLon = worldXToLon(anchorWx * ratio, newZoom).coerceIn(-179.95, 179.95)
                        centerLat = worldYToLat(anchorWy * ratio, newZoom).coerceIn(-84.5, 84.5)
                    },
                    onTap = { tap ->
                        val z = zoom.toDouble()
                        val halfW = size.width / 2.0
                        val halfH = size.height / 2.0
                        val cwx = lonToWorldX(centerLon, z)
                        val cwy = latToWorldY(centerLat, z)
                        val hitRadius = 42.dp.toPx()

                        val hitStop = currentStops.firstOrNull { item ->
                            val sx = (lonToWorldX(item.stop.longitude, z) - cwx + halfW).toFloat()
                            val sy = (latToWorldY(item.stop.latitude, z) - cwy + halfH).toFloat()
                            hypot(tap.x - sx, tap.y - sy) <= hitRadius
                        }
                        if (hitStop != null) {
                            currentOnSelectStop(hitStop.stop.id)
                        } else {
                            currentOnMapClick?.invoke(
                                GeoPoint(
                                    latitude = worldYToLat(cwy + (tap.y - halfH), z).coerceIn(-84.5, 84.5),
                                    longitude = worldXToLon(cwx + (tap.x - halfW), z).coerceIn(-179.95, 179.95)
                                )
                            )
                        }
                    }
                )
            }
            .testTag("dayroute_map_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read tileRevision so Canvas redraws as soon as new tiles arrive
            @Suppress("UNUSED_EXPRESSION")
            tileRevision

            val halfW = size.width / 2f
            val halfH = size.height / 2f
            val zDouble = zoom.toDouble()
            val cwx = lonToWorldX(centerLon, zDouble)
            val cwy = latToWorldY(centerLat, zDouble)

            fun toScreen(pt: GeoPoint): Offset = Offset(
                x = (lonToWorldX(pt.longitude, zDouble) - cwx + halfW).toFloat(),
                y = (latToWorldY(pt.latitude, zDouble) - cwy + halfH).toFloat()
            )

            // 1. Subtle architectural grid while live tiles load (no distracting fake blocks)
            val gridSpacing = 48.dp.toPx()
            val offsetX = ((-cwx % gridSpacing) + gridSpacing) % gridSpacing
            val offsetY = ((-cwy % gridSpacing) + gridSpacing) % gridSpacing
            var gx = offsetX.toFloat()
            while (gx < size.width) {
                drawLine(subtleGridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += gridSpacing
            }
            var gy = offsetY.toFloat()
            while (gy < size.height) {
                drawLine(subtleGridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += gridSpacing
            }

            // 2. Live Web Mercator tiles with parent-tile over-zoom fallback
            val tileZoomD = tileZ.toDouble()
            val tileScale = 2.0.pow(zDouble - tileZoomD).toFloat()
            val drawnTilePx = (TILE_SIZE * tileScale).toFloat()
            val tileCwx = lonToWorldX(centerLon, tileZoomD)
            val tileCwy = latToWorldY(centerLat, tileZoomD)

            for ((tx, ty) in visibleTiles) {
                val wrappedX = wrapTileX(tx, tileZ)
                val key = TileKey(effectiveStyle, tileZ, wrappedX, ty)
                val sx = ((tx * TILE_SIZE - tileCwx) * tileScale + halfW).toFloat()
                val sy = ((ty * TILE_SIZE - tileCwy) * tileScale + halfH).toFloat()
                val dstOffset = IntOffset(floor(sx).toInt(), floor(sy).toInt())
                val dstSize = IntSize(
                    (drawnTilePx + 1.5f).roundToInt(),
                    (drawnTilePx + 1.5f).roundToInt()
                )

                val exactBmp = MapTileEngine.getMemoryTile(key)
                if (exactBmp != null) {
                    drawImage(
                        image = exactBmp,
                        dstOffset = dstOffset,
                        dstSize = dstSize,
                        filterQuality = FilterQuality.Medium
                    )
                } else {
                    val parent = MapTileEngine.findParentTile(key)
                    if (parent != null) {
                        val (pKey, pBmp) = parent
                        val zoomDiff = key.z - pKey.z
                        val subDiv = 1 shl zoomDiff
                        val subX = wrappedX and (subDiv - 1)
                        val subY = ty and (subDiv - 1)
                        val srcW = pBmp.width / subDiv
                        val srcH = pBmp.height / subDiv
                        drawImage(
                            image = pBmp,
                            srcOffset = IntOffset(subX * srcW, subY * srcH),
                            srcSize = IntSize(srcW.coerceAtLeast(1), srcH.coerceAtLeast(1)),
                            dstOffset = dstOffset,
                            dstSize = dstSize,
                            filterQuality = FilterQuality.Medium
                        )
                    }
                }
                if (effectiveStyle.hasLabelOverlay) {
                    val overlayBmp = MapTileEngine.getMemoryTile(
                        TileKey(effectiveStyle, tileZ, wrappedX, ty, isOverlay = true)
                    )
                    if (overlayBmp != null) {
                        drawImage(
                            image = overlayBmp,
                            dstOffset = dstOffset,
                            dstSize = dstSize,
                            filterQuality = FilterQuality.Medium
                        )
                    }
                }
            }

            // 3. Route polylines (faint alternate + crisp haloed active Drive/Walk route)
            if (pinLocation == null) {
                selectedStop?.let { item ->
                    val active = item.routeSuggestion.activeEstimate
                    val alt = if (item.routeSuggestion.selectedMode == RouteMode.WALK) {
                        item.routeSuggestion.drive
                    } else {
                        item.routeSuggestion.walk
                    }
                    if (alt.polylinePoints.size >= 2) {
                        val altPath = Path().apply {
                            val p0 = toScreen(alt.polylinePoints.first())
                            moveTo(p0.x, p0.y)
                            alt.polylinePoints.drop(1).forEach { pt ->
                                val s = toScreen(pt)
                                lineTo(s.x, s.y)
                            }
                        }
                        drawPath(
                            path = altPath,
                            color = (if (alt.mode == RouteMode.WALK) RouteWalkEmerald else RouteDriveIndigo)
                                .copy(alpha = 0.42f),
                            style = Stroke(
                                width = 4.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f))
                            )
                        )
                    }
                    if (active.polylinePoints.size >= 2) {
                        val activePath = Path().apply {
                            val p0 = toScreen(active.polylinePoints.first())
                            moveTo(p0.x, p0.y)
                            active.polylinePoints.drop(1).forEach { pt ->
                                val s = toScreen(pt)
                                lineTo(s.x, s.y)
                            }
                        }
                        drawPath(
                            path = activePath,
                            color = Color.White,
                            style = Stroke(
                                width = 10.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        val routeColor = if (active.mode == RouteMode.WALK) RouteWalkEmerald else RouteDriveBlue
                        drawPath(
                            path = activePath,
                            color = routeColor,
                            style = Stroke(
                                width = 6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = if (active.mode == RouteMode.WALK) {
                                    PathEffect.dashPathEffect(floatArrayOf(16f, 12f))
                                } else null
                            )
                        )
                    }
                }
            }

            // 4. Apple Maps glowing blue user-location dot
            if (showOriginDot && pinLocation == null) {
                val originPos = toScreen(origin)
                drawCircle(
                    color = RouteDriveBlue.copy(alpha = 0.22f),
                    radius = 22.dp.toPx(),
                    center = originPos
                )
                drawCircle(color = Color.White, radius = 10.dp.toPx(), center = originPos)
                drawCircle(color = RouteDriveBlue, radius = 6.5.dp.toPx(), center = originPos)
            }

            // 5. Destination pins
            stops.forEach { item ->
                val isSelected = item.stop.id == selectedStop?.stop?.id
                val pos = toScreen(GeoPoint(item.stop.latitude, item.stop.longitude))
                val pinColor = when {
                    isSelected && item.routeSuggestion.selectedMode == RouteMode.WALK -> RouteWalkEmerald
                    isSelected -> RouteDriveBlue
                    else -> DayRouteGradients.categoryColor(item.stop.category)
                }
                val outerR = if (isSelected) 15.dp.toPx() else 11.dp.toPx()
                drawCircle(
                    color = Color.Black.copy(alpha = 0.24f),
                    radius = outerR + 1.5.dp.toPx(),
                    center = pos + Offset(0f, 2.dp.toPx())
                )
                if (isSelected) {
                    drawCircle(
                        color = pinColor.copy(alpha = 0.22f),
                        radius = outerR + 8.dp.toPx(),
                        center = pos
                    )
                }
                drawCircle(color = Color.White, radius = outerR, center = pos)
                drawCircle(color = pinColor, radius = outerR - 3.dp.toPx(), center = pos)
                drawCircle(color = Color.White, radius = (outerR - 3.dp.toPx()) * 0.36f, center = pos)
            }

            // 6. Dedicated destination picker pin (StopEditorScreen)
            if (pinLocation != null) {
                val pos = toScreen(pinLocation)
                drawCircle(
                    color = Color.Black.copy(alpha = 0.22f),
                    radius = 7.dp.toPx(),
                    center = pos + Offset(0f, 2.dp.toPx())
                )
                val headCenter = pos + Offset(0f, -18.dp.toPx())
                drawLine(
                    color = RouteLateRed,
                    start = pos,
                    end = headCenter,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(color = Color.White, radius = 12.dp.toPx(), center = headCenter)
                drawCircle(color = RouteLateRed, radius = 9.dp.toPx(), center = headCenter)
                drawCircle(color = Color.White, radius = 3.2.dp.toPx(), center = headCenter)
            }
        }

        // Apple Maps–style floating label pill on selected stop
        if (pinLocation == null && selectedStop != null && viewSize.width > 0 && viewSize.height > 0) {
            val zDouble = zoom.toDouble()
            val cwx = lonToWorldX(centerLon, zDouble)
            val cwy = latToWorldY(centerLat, zDouble)
            val sx = (lonToWorldX(selectedStop.stop.longitude, zDouble) - cwx + viewSize.width / 2.0).toFloat()
            val sy = (latToWorldY(selectedStop.stop.latitude, zDouble) - cwy + viewSize.height / 2.0).toFloat()
            if (sx in 20f..(viewSize.width - 20f) && sy in 20f..(viewSize.height - 20f)) {
                val offsetY = with(density) { 40.dp.roundToPx() }
                val offsetX = with(density) { 70.dp.roundToPx() }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (sx.roundToInt() - offsetX).coerceIn(8, (viewSize.width - 148).coerceAtLeast(8)),
                                y = (sy.roundToInt() - offsetY).coerceIn(8, (viewSize.height - 40).coerceAtLeast(8))
                            )
                        }
                        .shadow(4.dp, CircleShape)
                        .widthIn(max = 156.dp)
                ) {
                    Text(
                        text = selectedStop.stop.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Honest loading / offline status pill with one-tap Retry
        if (showStatusPill && visibleTiles.isNotEmpty() && loadedVisibleCount == 0) {
            val isLoading = activeRequests > 0
            val showOffline = !isLoading && failedInView > 0
            AnimatedVisibility(
                visible = isLoading || showOffline,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .then(
                            if (showOffline) {
                                Modifier.clickable {
                                    MapTileEngine.clearFailures()
                                    failedInView = 0
                                    retryTick += 1
                                }
                            } else {
                                Modifier
                            }
                        )
                        .testTag("map_tile_status_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Loading map…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Map tiles unavailable",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.width(2.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry loading map",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact legal attribution badge
        if (showAttribution) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 6.dp)
            ) {
                Text(
                    text = effectiveStyle.attribution,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
