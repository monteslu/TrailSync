package com.monteslu.trailsync.location

import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import kotlin.math.*

class TrailSyncLocationManager {
    private val TAG = "TrailSyncLocationManager"
    
    private val locationApi: LocationApi
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    private val _locationData = MutableStateFlow(LocationData())
    val locationData: StateFlow<LocationData> = _locationData
    
    private var lastFetchTime = 0L
    private var lastLatitude = 0.0
    private var lastLongitude = 0.0
    
    companion object {
        private const val LOCATION_UPDATE_INTERVAL = 15000L // 15 seconds
        private const val MIN_DISTANCE_METERS = 250.0 // 250 meters
        private const val NOMINATIM_API_BASE_URL = "https://nominatim.openstreetmap.org/"
        private const val EARTH_RADIUS = 6371000.0 // Earth radius in meters
    }
    
    init {
        val retrofit = Retrofit.Builder()
            .baseUrl(NOMINATIM_API_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        
        locationApi = retrofit.create(LocationApi::class.java)
    }
    
    fun updateLocationIfNeeded(latitude: Double, longitude: Double, reason: String = "periodic") {
        val currentTime = System.currentTimeMillis()
        val timeSinceLastFetch = currentTime - lastFetchTime
        val distanceMoved = calculateDistance(latitude, longitude, lastLatitude, lastLongitude)
        
        val shouldUpdate = when {
            reason == "session_start" -> true
            reason == "session_resume" -> true
            timeSinceLastFetch > LOCATION_UPDATE_INTERVAL -> true
            distanceMoved > MIN_DISTANCE_METERS -> true
            else -> false
        }
        
        if (shouldUpdate) {
            scope.launch {
                fetchLocationData(latitude, longitude, reason)
            }
        }
    }
    
    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        if (lat2 == 0.0 && lon2 == 0.0) return Double.MAX_VALUE // Force update on first run
        
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS * c
    }
    
    private suspend fun fetchLocationData(latitude: Double, longitude: Double, reason: String) {
        try {
            Log.d(TAG, "Fetching location data for $latitude, $longitude (reason: $reason)")
            
            val response = locationApi.reverseGeocode(latitude, longitude)
            if (response.isSuccessful) {
                val locationResponse = response.body()
                if (locationResponse != null) {
                    val address = locationResponse.address
                    val fetchTime = System.currentTimeMillis()
                    
                    val locationData = LocationData(
                        road = address?.road ?: "",
                        neighborhood = address?.neighbourhood ?: address?.suburb ?: "",
                        city = address?.city ?: address?.town ?: address?.village ?: "",
                        county = address?.county ?: "",
                        state = address?.state ?: "",
                        postcode = address?.postcode ?: "",
                        country = address?.country ?: "",
                        countryCode = address?.country_code ?: "",
                        displayName = locationResponse.display_name,
                        fetchedAt = fetchTime,
                        updateReason = reason
                    )
                    
                    _locationData.value = locationData
                    lastFetchTime = fetchTime
                    lastLatitude = latitude
                    lastLongitude = longitude
                    
                    Log.d(TAG, "Location data updated: ${locationData.city}, ${locationData.state}")
                }
            } else {
                Log.e(TAG, "Location API request failed: ${response.code()}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching location data", e)
        }
    }
    
    fun getCurrentLocationData(): LocationData {
        return _locationData.value
    }
}