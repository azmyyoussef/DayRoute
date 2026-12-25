package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class NominatimPlace(
    @Json(name = "place_id") val placeId: Long = 0L,
    val lat: String = "",
    val lon: String = "",
    val name: String = "",
    @Json(name = "display_name") val displayName: String = "",
    val type: String = "",
    @Json(name = "addresstype") val addressType: String = "",
    val address: NominatimAddress? = null
)

@JsonClass(generateAdapter = true)
data class NominatimAddress(
    val amenity: String = "",
    val shop: String = "",
    val office: String = "",
    val building: String = "",
    @Json(name = "house_number") val houseNumber: String = "",
    val road: String = "",
    val neighbourhood: String = "",
    val suburb: String = "",
    val city: String = "",
    val town: String = "",
    val village: String = "",
    val state: String = "",
    val postcode: String = "",
    val country: String = ""
)

interface NominatimSearchApi {
    @GET("search")
    suspend fun searchPlaces(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("limit") limit: Int = 6,
        @Query("viewbox") viewbox: String? = null,
        @Query("bounded") bounded: Int = 0
    ): List<NominatimPlace>

    @GET("reverse")
    suspend fun reverseGeocode(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1
    ): NominatimPlace
}

@JsonClass(generateAdapter = true)
data class PlacesAutocompleteResponse(
    val status: String = "",
    val predictions: List<PlacePrediction> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PlacePrediction(
    @Json(name = "place_id") val placeId: String = "",
    val description: String = "",
    @Json(name = "structured_formatting") val structuredFormatting: PlaceStructuredFormatting? = null,
    val types: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PlaceStructuredFormatting(
    @Json(name = "main_text") val mainText: String = "",
    @Json(name = "secondary_text") val secondaryText: String = ""
)

@JsonClass(generateAdapter = true)
data class PlaceDetailsResponse(
    val status: String = "",
    val result: PlaceDetailsResult? = null
)

@JsonClass(generateAdapter = true)
data class PlaceDetailsResult(
    val name: String = "",
    @Json(name = "formatted_address") val formattedAddress: String = "",
    val geometry: PlaceGeometry? = null
)

@JsonClass(generateAdapter = true)
data class PlaceGeometry(
    val location: PlaceLatLng? = null
)

@JsonClass(generateAdapter = true)
data class PlaceLatLng(
    val lat: Double = 0.0,
    val lng: Double = 0.0
)

interface GooglePlacesApi {
    @GET("maps/api/place/autocomplete/json")
    suspend fun autocomplete(
        @Query("input") input: String,
        @Query("location") location: String? = null,
        @Query("radius") radius: Int = 25000,
        @Query("key") apiKey: String
    ): PlacesAutocompleteResponse

    @GET("maps/api/place/details/json")
    suspend fun getDetails(
        @Query("place_id") placeId: String,
        @Query("fields") fields: String = "name,formatted_address,geometry",
        @Query("key") apiKey: String
    ): PlaceDetailsResponse
}
