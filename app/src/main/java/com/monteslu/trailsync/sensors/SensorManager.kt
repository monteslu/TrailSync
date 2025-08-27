package com.monteslu.trailsync.sensors

import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class TrailSyncSensorManager(private val context: Context) : LocationListener {
    private val TAG = "TrailSyncSensorManager"
    
    private val locationManager: LocationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    
    private val _locationData = MutableStateFlow(LocationData())
    val locationData: StateFlow<LocationData> = _locationData
    
    companion object {
        private const val LOCATION_UPDATE_INTERVAL = 1000L // 1000ms = 1Hz
        private const val LOCATION_MIN_DISTANCE = 0f // meters
    }
    
    fun startSensorCollection() {
        Log.d(TAG, "Starting location collection")
        
        // Start location updates
        try {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                LOCATION_UPDATE_INTERVAL,
                LOCATION_MIN_DISTANCE,
                this
            )
            
            // Also try network provider as backup
            locationManager.requestLocationUpdates(
                LocationManager.NETWORK_PROVIDER,
                LOCATION_UPDATE_INTERVAL * 2, // Less frequent for network
                LOCATION_MIN_DISTANCE,
                this
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "Location permission not granted", e)
        }
    }
    
    fun stopSensorCollection() {
        Log.d(TAG, "Stopping location collection")
        locationManager.removeUpdates(this)
    }
    
    override fun onLocationChanged(location: Location) {
        Log.d(TAG, "Location updated: ${location.latitude}, ${location.longitude}")
        
        val currentTime = System.currentTimeMillis()
        _locationData.value = LocationData(
            latitude = location.latitude,
            longitude = location.longitude,
            altitude = if (location.hasAltitude()) location.altitude else null,
            accuracy = if (location.hasAccuracy()) location.accuracy.toDouble() else null,
            speed = if (location.hasSpeed()) location.speed.toDouble() else null,
            bearing = if (location.hasBearing()) location.bearing.toDouble() else null,
            timestamp = currentTime,
            provider = location.provider
        )
    }
    
    
    override fun onProviderEnabled(provider: String) {
        Log.d(TAG, "Location provider enabled: $provider")
    }
    
    override fun onProviderDisabled(provider: String) {
        Log.d(TAG, "Location provider disabled: $provider")
    }
}

data class LocationData(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val altitude: Double? = null,
    val accuracy: Double? = null,
    val speed: Double? = null,
    val bearing: Double? = null,
    val timestamp: Long = 0L,
    val provider: String? = null
)