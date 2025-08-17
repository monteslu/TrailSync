package com.monteslu.trailsync.location

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface LocationApi {
    @GET("reverse")
    suspend fun reverseGeocode(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("format") format: String = "json",
        @Query("addressdetails") addressDetails: Int = 1
    ): Response<LocationResponse>
}

data class LocationResponse(
    val place_id: Long,
    val licence: String,
    val osm_type: String,
    val osm_id: Long,
    val lat: String,
    val lon: String,
    val display_name: String,
    val address: LocationAddress?
)

data class LocationAddress(
    val road: String?,
    val neighbourhood: String?,
    val suburb: String?,
    val city: String?,
    val town: String?,
    val village: String?,
    val county: String?,
    val state: String?,
    val postcode: String?,
    val country: String?,
    val country_code: String?
)

data class LocationData(
    val road: String = "",
    val neighborhood: String = "",
    val city: String = "",
    val county: String = "",
    val state: String = "",
    val postcode: String = "",
    val country: String = "",
    val countryCode: String = "",
    val displayName: String = "",
    val fetchedAt: Long = 0L,
    val updateReason: String = ""
)