package com.monteslu.trailsync.weather

import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.text.SimpleDateFormat
import java.util.*

class WeatherManager {
    private val TAG = "WeatherManager"
    
    private val weatherApi: WeatherApi
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    private val _weatherData = MutableStateFlow(WeatherData())
    val weatherData: StateFlow<WeatherData> = _weatherData
    
    private var lastFetchTime = 0L
    private var lastLatitude = 0.0
    private var lastLongitude = 0.0
    
    companion object {
        private const val WEATHER_UPDATE_INTERVAL = 300000L // 5 minutes
        private const val WEATHER_API_BASE_URL = "https://api.open-meteo.com/"
        private const val MIN_LOCATION_CHANGE = 0.01 // ~1km in degrees
    }
    
    init {
        val retrofit = Retrofit.Builder()
            .baseUrl(WEATHER_API_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        
        weatherApi = retrofit.create(WeatherApi::class.java)
    }
    
    fun updateWeatherIfNeeded(latitude: Double, longitude: Double) {
        val currentTime = System.currentTimeMillis()
        val timeSinceLastFetch = currentTime - lastFetchTime
        val locationChanged = hasLocationChangedSignificantly(latitude, longitude)
        
        if (timeSinceLastFetch > WEATHER_UPDATE_INTERVAL || locationChanged) {
            scope.launch {
                fetchWeatherData(latitude, longitude)
            }
        }
    }
    
    private fun hasLocationChangedSignificantly(latitude: Double, longitude: Double): Boolean {
        val latDiff = Math.abs(latitude - lastLatitude)
        val lonDiff = Math.abs(longitude - lastLongitude)
        return latDiff > MIN_LOCATION_CHANGE || lonDiff > MIN_LOCATION_CHANGE
    }
    
    private suspend fun fetchWeatherData(latitude: Double, longitude: Double) {
        try {
            Log.d(TAG, "Fetching weather data for $latitude, $longitude")
            
            val response = weatherApi.getCurrentWeather(latitude, longitude)
            if (response.isSuccessful) {
                val weatherResponse = response.body()
                if (weatherResponse != null) {
                    val current = weatherResponse.current
                    val fetchTime = System.currentTimeMillis()
                    
                    // Parse time string to Unix timestamp
                    val timeFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
                    timeFormat.timeZone = TimeZone.getTimeZone("GMT")
                    val timeUnix = try {
                        timeFormat.parse(current.time)?.time ?: 0L
                    } catch (e: Exception) {
                        0L
                    }
                    
                    val weatherData = WeatherData(
                        temperature = current.temperature_2m,
                        temperatureUnit = "C",
                        windSpeed = current.wind_speed_10m,
                        windSpeedUnit = "kmh",
                        windDirection = current.wind_direction_10m,
                        weatherCode = current.weather_code,
                        isDay = current.is_day,
                        interval = current.interval,
                        time = current.time,
                        timeUnix = timeUnix,
                        fetchedAt = fetchTime,
                        latitude = weatherResponse.latitude,
                        longitude = weatherResponse.longitude,
                        elevation = weatherResponse.elevation,
                        generationTimeMs = weatherResponse.generationtime_ms,
                        utcOffsetSeconds = weatherResponse.utc_offset_seconds,
                        timezone = weatherResponse.timezone,
                        timezoneAbbreviation = weatherResponse.timezone_abbreviation
                    )
                    
                    _weatherData.value = weatherData
                    lastFetchTime = fetchTime
                    lastLatitude = latitude
                    lastLongitude = longitude
                    
                    Log.d(TAG, "Weather data updated: ${current.temperature_2m}°C, ${current.wind_speed_10m} km/h")
                }
            } else {
                Log.e(TAG, "Weather API request failed: ${response.code()}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching weather data", e)
        }
    }
    
    fun getCurrentWeatherData(): WeatherData {
        return _weatherData.value
    }
}