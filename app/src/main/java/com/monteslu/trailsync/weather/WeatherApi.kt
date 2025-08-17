package com.monteslu.trailsync.weather

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface WeatherApi {
    @GET("v1/forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,wind_speed_10m,wind_direction_10m,weather_code,is_day",
        @Query("timezone") timezone: String = "GMT",
        @Query("forecast_days") forecastDays: Int = 1
    ): Response<WeatherResponse>
}

data class WeatherResponse(
    val latitude: Double,
    val longitude: Double,
    val elevation: Double,
    val generationtime_ms: Double,
    val utc_offset_seconds: Int,
    val timezone: String,
    val timezone_abbreviation: String,
    val current: CurrentWeather
)

data class CurrentWeather(
    val time: String,
    val interval: Int,
    val temperature_2m: Double,
    val wind_speed_10m: Double,
    val wind_direction_10m: Int,
    val weather_code: Int,
    val is_day: Int
)

data class WeatherData(
    val temperature: Double = 0.0,
    val temperatureUnit: String = "C",
    val windSpeed: Double = 0.0,
    val windSpeedUnit: String = "kmh",
    val windDirection: Int = 0,
    val weatherCode: Int = 0,
    val isDay: Int = 1,
    val interval: Int = 900,
    val time: String = "",
    val timeUnix: Long = 0L,
    val fetchedAt: Long = 0L,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val elevation: Double = 0.0,
    val generationTimeMs: Double = 0.0,
    val utcOffsetSeconds: Int = 0,
    val timezone: String = "GMT",
    val timezoneAbbreviation: String = "GMT"
)