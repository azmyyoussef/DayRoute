package com.example.data.routing

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.example.BuildConfig
import com.example.data.model.GeoPoint
import com.example.data.model.PlaceSearchResult
import com.example.data.remote.GooglePlacesApi
import com.example.data.remote.NominatimPlace
import com.example.data.remote.NominatimSearchApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class PlaceSearchEngine(
    private val nominatimApi: NominatimSearchApi,
    private val googlePlacesApi: GooglePlacesApi,
    private val routeEngine: RouteEngine
) {
    private val queryCache = ConcurrentHashMap<String, List<PlaceSearchResult>>()

    suspend fun searchPlaces(
        context: Context,
        query: String,
        near: GeoPoint
    ): List<PlaceSearchResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()

        val cacheKey = "${clean.lowercase(Locale.US)}@${"%.2f".format(Locale.US, near.latitude)},${"%.2f".format(Locale.US, near.longitude)}"
        queryCache[cacheKey]?.let { if (it.isNotEmpty()) return it }

        return withContext(Dispatchers.IO) {
            val results = when {
                routeEngine.isLiveMapsKeyConfigured() -> {
                    searchGooglePlaces(clean, near)
                        .ifEmpty { searchNominatim(clean, near) }
                        .ifEmpty { searchAndroidGeocoder(context, clean) }
                }
                else -> {
                    searchNominatim(clean, near)
                        .ifEmpty { searchAndroidGeocoder(context, clean) }
                }
            }
            if (results.isNotEmpty()) {
                queryCache[cacheKey] = results
            }
            results
        }
    }

    suspend fun resolvePlace(result: PlaceSearchResult): PlaceSearchResult {
        if (!result.needsDetailsResolution || !routeEngine.isLiveMapsKeyConfigured()) return result
        return withContext(Dispatchers.IO) {
            try {
                val response = googlePlacesApi.getDetails(
                    placeId = result.id,
                    apiKey = BuildConfig.MAPS_API_KEY
                )
                val loc = response.result?.geometry?.location
                if (response.status == "OK" && loc != null) {
                    result.copy(
                        primaryName = response.result.name.ifBlank { result.primaryName },
                        fullAddress = response.result.formattedAddress.ifBlank { result.fullAddress },
                        latitude = loc.lat,
                        longitude = loc.lng,
                        needsDetailsResolution = false
                    )
                } else {
                    result
                }
            } catch (_: Exception) {
                result
            }
        }
    }

    suspend fun reverseGeocode(context: Context, point: GeoPoint): PlaceSearchResult? {
        return withContext(Dispatchers.IO) {
            val fromNominatim = try {
                val place = nominatimApi.reverseGeocode(lat = point.latitude, lon = point.longitude)
                place.toSearchResult(fallbackPoint = point)
            } catch (_: Exception) {
                null
            }
            if (fromNominatim != null) return@withContext fromNominatim

            if (!Geocoder.isPresent()) return@withContext null
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(point.latitude, point.longitude, 1) { list ->
                            cont.resume(list.firstOrNull())
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
                }
                addr?.toSearchResult(index = 0)
            } catch (_: Exception) {
                null
            }
        }
    }

    private suspend fun searchGooglePlaces(query: String, near: GeoPoint): List<PlaceSearchResult> {
        return try {
            val response = googlePlacesApi.autocomplete(
                input = query,
                location = "${near.latitude},${near.longitude}",
                radius = 30000,
                apiKey = BuildConfig.MAPS_API_KEY
            )
            if (response.status != "OK") return emptyList()
            response.predictions.take(6).map { prediction ->
                val main = prediction.structuredFormatting?.mainText
                    ?.takeIf { it.isNotBlank() }
                    ?: prediction.description.substringBefore(",").trim()
                val secondary = prediction.structuredFormatting?.secondaryText
                    ?.takeIf { it.isNotBlank() }
                    ?: prediction.description.substringAfter(",", "").trim()
                val typeLabel = prediction.types.firstOrNull()
                    ?.replace('_', ' ')
                    ?.replaceFirstChar { it.uppercase() }
                    .orEmpty()
                PlaceSearchResult(
                    id = prediction.placeId,
                    primaryName = main,
                    secondaryAddress = secondary,
                    fullAddress = prediction.description.ifBlank { main },
                    latitude = near.latitude,
                    longitude = near.longitude,
                    typeLabel = typeLabel,
                    needsDetailsResolution = true
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun searchNominatim(query: String, near: GeoPoint): List<PlaceSearchResult> {
        return try {
            // Bias results within ~40 km of the active origin without hard-excluding global queries
            val delta = 0.4
            val left = near.longitude - delta
            val top = near.latitude + delta
            val right = near.longitude + delta
            val bottom = near.latitude - delta
            val viewbox = String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", left, top, right, bottom)

            val response = nominatimApi.searchPlaces(
                query = query,
                limit = 6,
                viewbox = viewbox,
                bounded = 0
            )
            response.mapNotNull { it.toSearchResult() }
                .distinctBy { "${it.primaryName}|${it.secondaryAddress}" }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun searchAndroidGeocoder(context: Context, query: String): List<PlaceSearchResult> {
        if (!Geocoder.isPresent()) return emptyList()
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(query, 5) { list ->
                        cont.resume(list)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(query, 5).orEmpty()
            }
            addresses.mapIndexedNotNull { idx, addr -> addr.toSearchResult(idx) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun NominatimPlace.toSearchResult(fallbackPoint: GeoPoint? = null): PlaceSearchResult? {
        val parsedLat = lat.toDoubleOrNull() ?: fallbackPoint?.latitude ?: return null
        val parsedLon = lon.toDoubleOrNull() ?: fallbackPoint?.longitude ?: return null

        val parts = displayName.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val streetLine = listOfNotNull(
            address?.houseNumber?.takeIf { it.isNotBlank() },
            address?.road?.takeIf { it.isNotBlank() }
        ).joinToString(" ")
        val locality = address?.city?.takeIf { it.isNotBlank() }
            ?: address?.town?.takeIf { it.isNotBlank() }
            ?: address?.village?.takeIf { it.isNotBlank() }
            ?: address?.suburb?.takeIf { it.isNotBlank() }
            ?: ""
        val state = address?.state?.takeIf { it.isNotBlank() } ?: ""

        val primary = name.takeIf { it.isNotBlank() }
            ?: streetLine.takeIf { it.isNotBlank() }
            ?: parts.firstOrNull()
            ?: return null

        val secondaryParts = buildList {
            if (streetLine.isNotBlank() && !streetLine.equals(primary, ignoreCase = true)) {
                add(streetLine)
            }
            if (locality.isNotBlank() && !locality.equals(primary, ignoreCase = true)) {
                add(locality)
            }
            if (state.isNotBlank() && !state.equals(primary, ignoreCase = true)) {
                add(state)
            }
        }
        val secondary = secondaryParts.joinToString(", ")
            .ifBlank { parts.drop(1).take(3).joinToString(", ") }

        val full = listOf(primary, secondary).filter { it.isNotBlank() }.joinToString(", ")
            .ifBlank { displayName }

        val rawType = type.ifBlank { addressType }
        val prettyType = rawType
            .takeIf { it.isNotBlank() && it != "yes" && it != "house" }
            ?.replace('_', ' ')
            ?.replaceFirstChar { it.uppercase() }
            .orEmpty()

        return PlaceSearchResult(
            id = "nom_${placeId}_${parsedLat}_${parsedLon}",
            primaryName = primary,
            secondaryAddress = secondary,
            fullAddress = full,
            latitude = parsedLat,
            longitude = parsedLon,
            typeLabel = prettyType
        )
    }

    private fun Address.toSearchResult(index: Int): PlaceSearchResult? {
        val fullLine = (0..maxAddressLineIndex).mapNotNull { getAddressLine(it) }.joinToString(", ")
            .ifBlank { listOfNotNull(featureName, locality, adminArea).joinToString(", ") }
        if (fullLine.isBlank()) return null

        val primary = featureName?.takeIf { it.isNotBlank() && it != thoroughfare }
            ?: thoroughfare?.let { listOfNotNull(subThoroughfare, it).joinToString(" ").trim() }
            ?: fullLine.substringBefore(",").trim()
        val secondary = listOfNotNull(
            locality?.takeIf { !it.equals(primary, ignoreCase = true) },
            adminArea?.takeIf { !it.equals(primary, ignoreCase = true) },
            postalCode
        ).joinToString(", ").ifBlank { fullLine.substringAfter(",", "").trim() }

        return PlaceSearchResult(
            id = "geo_${index}_${latitude}_${longitude}",
            primaryName = primary,
            secondaryAddress = secondary,
            fullAddress = fullLine,
            latitude = latitude,
            longitude = longitude
        )
    }
}
