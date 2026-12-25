package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class DirectionsResponse(
    val status: String = "",
    val routes: List<DirectionsRoute> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DirectionsRoute(
    val summary: String = "",
    val legs: List<DirectionsLeg> = emptyList(),
    @Json(name = "overview_polyline") val overviewPolyline: OverviewPolyline? = null
)

@JsonClass(generateAdapter = true)
data class DirectionsLeg(
    val distance: ValueText? = null,
    val duration: ValueText? = null,
    @Json(name = "duration_in_traffic") val durationInTraffic: ValueText? = null
)

@JsonClass(generateAdapter = true)
data class ValueText(
    val text: String = "",
    val value: Long = 0L
)

@JsonClass(generateAdapter = true)
data class OverviewPolyline(
    val points: String = ""
)

interface GoogleDirectionsApi {
    @GET("maps/api/directions/json")
    suspend fun getDirections(
        @Query("origin") origin: String,
        @Query("destination") destination: String,
        @Query("mode") mode: String,
        @Query("departure_time") departureTime: String? = null,
        @Query("key") apiKey: String
    ): DirectionsResponse
}
