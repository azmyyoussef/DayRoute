package com.example.data.routing

import android.content.Context
import android.location.Geocoder
import android.os.Build
import com.example.BuildConfig
import com.example.data.model.DepartureUrgency
import com.example.data.model.GeoPoint
import com.example.data.model.ModeRouteEstimate
import com.example.data.model.RouteMode
import com.example.data.model.RouteSource
import com.example.data.model.RouteSuggestion
import com.example.data.model.ScheduledStop
import com.example.data.model.TravelModePreference
import com.example.data.model.UserPreferences
import com.example.data.remote.GoogleDirectionsApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class RouteEngine(
    private val directionsApi: GoogleDirectionsApi
) {
    private val routeCache = ConcurrentHashMap<String, ModeRouteEstimate>()

    fun isLiveMapsKeyConfigured(): Boolean {
        val key = BuildConfig.MAPS_API_KEY.trim()
        return key.startsWith("AIza") && key.length >= 30
    }

    suspend fun computeSuggestion(
        origin: GeoPoint,
        originLabel: String,
        stop: ScheduledStop,
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): RouteSuggestion {
        val destination = GeoPoint(stop.latitude, stop.longitude)

        val drive = fetchOrEstimate(origin, destination, RouteMode.DRIVE)
        val walk = fetchOrEstimate(origin, destination, RouteMode.WALK)

        val straightLineMeters = haversineMeters(origin, destination)

        val (recommendedMode, reason) = when {
            straightLineMeters < 80 -> RouteMode.WALK to "You're already right nearby"
            walk.distanceMeters <= prefs.walkMaxDistanceMeters &&
                walk.durationMinutes <= prefs.walkMaxMinutes -> {
                RouteMode.WALK to "Short ${walk.durationMinutes} min walk saves parking time"
            }
            walk.durationMinutes <= drive.durationMinutes + 5 -> {
                RouteMode.WALK to "Walking is nearly as fast as driving"
            }
            else -> {
                val saved = (walk.durationMinutes - drive.durationMinutes).coerceAtLeast(1)
                RouteMode.DRIVE to "Driving saves about $saved min"
            }
        }

        val selectedMode = when (stop.travelModePreference) {
            TravelModePreference.DRIVE -> RouteMode.DRIVE
            TravelModePreference.WALK -> RouteMode.WALK
            TravelModePreference.AUTO -> recommendedMode
        }

        val selectedEstimate = if (selectedMode == RouteMode.WALK) walk else drive
        val leaveByMillis = stop.arriveByMillis -
            (selectedEstimate.durationMinutes + stop.bufferMinutes) * 60_000L
        val minutesUntilLeave = ((leaveByMillis - nowMillis) / 60_000.0).roundToInt().toLong()

        val urgency = when {
            stop.isCompleted -> DepartureUrgency.COMPLETED
            nowMillis >= stop.arriveByMillis -> DepartureUrgency.OVERDUE
            minutesUntilLeave <= 0L -> DepartureUrgency.LEAVE_NOW
            minutesUntilLeave <= 20L -> DepartureUrgency.PREPARE_SOON
            else -> DepartureUrgency.UPCOMING
        }

        return RouteSuggestion(
            origin = origin,
            originLabel = originLabel,
            destination = destination,
            drive = drive,
            walk = walk,
            recommendedMode = recommendedMode,
            recommendationReason = reason,
            selectedMode = selectedMode,
            leaveByMillis = leaveByMillis,
            urgency = urgency,
            minutesUntilLeave = minutesUntilLeave
        )
    }

    private suspend fun fetchOrEstimate(
        origin: GeoPoint,
        destination: GeoPoint,
        mode: RouteMode
    ): ModeRouteEstimate {
        val cacheKey = "${mode.name}:${formatKey(origin)}->${formatKey(destination)}"
        routeCache[cacheKey]?.let { return it }

        if (isLiveMapsKeyConfigured()) {
            val remote = withContext(Dispatchers.IO) {
                try {
                    val response = directionsApi.getDirections(
                        origin = "${origin.latitude},${origin.longitude}",
                        destination = "${destination.latitude},${destination.longitude}",
                        mode = if (mode == RouteMode.WALK) "walking" else "driving",
                        departureTime = if (mode == RouteMode.DRIVE) "now" else null,
                        apiKey = BuildConfig.MAPS_API_KEY
                    )
                    val route = response.routes.firstOrNull()
                    val leg = route?.legs?.firstOrNull()
                    val dist = leg?.distance?.value?.toDouble()
                    val durSec = leg?.durationInTraffic?.value ?: leg?.duration?.value
                    if (response.status == "OK" && route != null && dist != null && durSec != null) {
                        val decoded = route.overviewPolyline?.points
                            ?.let(::decodePolyline)
                            .orEmpty()
                            .ifEmpty { buildCurvedPath(origin, destination, mode) }
                        ModeRouteEstimate(
                            mode = mode,
                            durationMinutes = (durSec / 60.0).roundToInt().coerceAtLeast(1),
                            distanceMeters = dist,
                            summary = route.summary.ifBlank {
                                if (mode == RouteMode.WALK) "Walking route" else "Fastest drive"
                            },
                            polylinePoints = decoded,
                            source = RouteSource.GOOGLE_DIRECTIONS
                        )
                    } else {
                        null
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (remote != null) {
                routeCache[cacheKey] = remote
                return remote
            }
        }

        val estimated = estimateLocally(origin, destination, mode)
        routeCache[cacheKey] = estimated
        return estimated
    }

    private fun estimateLocally(
        origin: GeoPoint,
        destination: GeoPoint,
        mode: RouteMode
    ): ModeRouteEstimate {
        val straightMeters = haversineMeters(origin, destination)
        val roadFactor = if (mode == RouteMode.WALK) 1.18 else 1.32
        val distanceMeters = (straightMeters * roadFactor).coerceAtLeast(10.0)

        val durationMinutes = if (mode == RouteMode.WALK) {
            // 4.8 km/h average brisk urban walking pace (80 m/min)
            (distanceMeters / 80.0).roundToInt().coerceAtLeast(1)
        } else {
            // Urban driving speed scaled by distance + 3 min parking/departure overhead
            val speedMetersPerMin = when {
                distanceMeters < 2000 -> 360.0 // ~22 km/h city traffic
                distanceMeters < 8000 -> 560.0 // ~34 km/h arterial roads
                else -> 900.0 // ~54 km/h mixed highway
            }
            ((distanceMeters / speedMetersPerMin) + 3.0).roundToInt().coerceAtLeast(2)
        }

        val summary = if (mode == RouteMode.WALK) {
            "Direct pedestrian path"
        } else {
            if (distanceMeters > 8000) "Via main corridor" else "Surface streets"
        }

        return ModeRouteEstimate(
            mode = mode,
            durationMinutes = durationMinutes,
            distanceMeters = distanceMeters,
            summary = summary,
            polylinePoints = buildCurvedPath(origin, destination, mode),
            source = RouteSource.ESTIMATED
        )
    }

    private fun buildCurvedPath(
        start: GeoPoint,
        end: GeoPoint,
        mode: RouteMode
    ): List<GeoPoint> {
        val steps = 10
        val bendFactor = if (mode == RouteMode.WALK) -0.10 else 0.14
        val dLat = end.latitude - start.latitude
        val dLng = end.longitude - start.longitude
        val perpLat = -dLng * bendFactor
        val perpLng = dLat * bendFactor

        return (0..steps).map { idx ->
            val t = idx.toDouble() / steps.toDouble()
            val curve = sin(t * Math.PI)
            GeoPoint(
                latitude = start.latitude + dLat * t + perpLat * curve,
                longitude = start.longitude + dLng * t + perpLng * curve
            )
        }
    }

    private fun formatKey(point: GeoPoint): String =
        String.format(Locale.US, "%.4f,%.4f", point.latitude, point.longitude)

    suspend fun geocodeAddress(context: Context, query: String): GeoPoint? {
        if (query.isBlank() || !Geocoder.isPresent()) return null
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocationName(query, 1) { list ->
                            val first = list.firstOrNull()
                            cont.resume(first?.let { GeoPoint(it.latitude, it.longitude) })
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val first = geocoder.getFromLocationName(query, 1)?.firstOrNull()
                    first?.let { GeoPoint(it.latitude, it.longitude) }
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    companion object {
        fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(b.latitude - a.latitude)
            val dLng = Math.toRadians(b.longitude - a.longitude)
            val sinLat = sin(dLat / 2.0)
            val sinLng = sin(dLng / 2.0)
            val h = sinLat * sinLat +
                cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) *
                sinLng * sinLng
            return 2.0 * r * atan2(sqrt(h), sqrt(1.0 - h))
        }

        fun decodePolyline(encoded: String): List<GeoPoint> {
            val poly = ArrayList<GeoPoint>()
            var index = 0
            val len = encoded.length
            var lat = 0
            var lng = 0
            while (index < len) {
                var b: Int
                var shift = 0
                var result = 0
                do {
                    b = encoded[index++].code - 63
                    result = result or ((b and 0x1f) shl shift)
                    shift += 5
                } while (b >= 0x20 && index < len)
                val dlat = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
                lat += dlat

                shift = 0
                result = 0
                do {
                    if (index >= len) break
                    b = encoded[index++].code - 63
                    result = result or ((b and 0x1f) shl shift)
                    shift += 5
                } while (b >= 0x20 && index < len)
                val dlng = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
                lng += dlng

                poly.add(GeoPoint(lat / 1E5, lng / 1E5))
            }
            return poly
        }
    }
}
