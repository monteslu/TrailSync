package com.monteslu.trailsync.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

@Entity(tableName = "metadata_entries")
data class MetadataEntry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    
    val sessionId: String,
    val timestamp: Long,
    
    @SerializedName("XMP-xmp:CreateDate")
    val createDate: String,
    
    @SerializedName("XMP-xmp:CreatorTool")
    val creatorTool: String = "TrailSync",
    
    @SerializedName("XMP-tiff:Make")
    val deviceMake: String,
    
    @SerializedName("XMP-tiff:Model")
    val deviceModel: String,
    
    @SerializedName("XMP-tiff:Software")
    val software: String = "TrailSync Android",
    
    // GPS Data
    @SerializedName("XMP-exif:GPSLatitude")
    val gpsLatitude: String?,
    
    @SerializedName("XMP-exif:GPSLongitude")
    val gpsLongitude: String?,
    
    @SerializedName("XMP-exif:GPSAltitude")
    val gpsAltitude: String?,
    
    @SerializedName("XMP-exif:GPSSpeed")
    val gpsSpeed: Double?,
    
    @SerializedName("XMP-exif:GPSImgDirection")
    val gpsDirection: Double?,
    
    @SerializedName("XMP-exif:GPSDateTime")
    val gpsDateTime: String?,
    
    @SerializedName("XMP-exif:GPSDOP")
    val gpsDOP: Double?,
    
    @SerializedName("XMP-tt:Latitude")
    val latitude: Double?,
    
    @SerializedName("XMP-tt:Longitude")
    val longitude: Double?,
    
    @SerializedName("XMP-tt:Altitude")
    val altitude: Double?,
    
    @SerializedName("XMP-tt:Speed")
    val speed: Double?,
    
    @SerializedName("XMP-tt:Accuracy")
    val accuracy: Double?,
    
    @SerializedName("XMP-tt:GPSTimestamp")
    val gpsTimestamp: Long?,
    
    
    // Weather Data
    @SerializedName("XMP-tt:WeatherTemperature")
    val weatherTemperature: Double?,
    
    @SerializedName("XMP-tt:WeatherTemperatureUnit")
    val weatherTemperatureUnit: String?,
    
    @SerializedName("XMP-tt:WeatherWindSpeed")
    val weatherWindSpeed: Double?,
    
    @SerializedName("XMP-tt:WeatherWindSpeedUnit")
    val weatherWindSpeedUnit: String?,
    
    @SerializedName("XMP-tt:WeatherWindDirection")
    val weatherWindDirection: Int?,
    
    @SerializedName("XMP-tt:WeatherCode")
    val weatherCode: Int?,
    
    @SerializedName("XMP-tt:WeatherFetchedAtUnix")
    val weatherFetchedAt: Long?,
    
    // Location Data
    @SerializedName("XMP-tt:LocationRoad")
    val locationRoad: String?,
    
    @SerializedName("XMP-tt:LocationNeighborhood")
    val locationNeighborhood: String?,
    
    @SerializedName("XMP-tt:LocationCity")
    val locationCity: String?,
    
    @SerializedName("XMP-tt:LocationCounty")
    val locationCounty: String?,
    
    @SerializedName("XMP-tt:LocationState")
    val locationState: String?,
    
    @SerializedName("XMP-tt:LocationPostcode")
    val locationPostcode: String?,
    
    @SerializedName("XMP-tt:LocationCountry")
    val locationCountry: String?,
    
    @SerializedName("XMP-tt:LocationFetchedAt")
    val locationFetchedAt: Long?,
    
    @SerializedName("XMP-tt:LocationUpdateReason")
    val locationUpdateReason: String?,
    
    // GoPro Data
    @SerializedName("XMP-tt:GoProFilename")
    val goProFilename: String?,
    
    @SerializedName("XMP-tt:GoProSyncOffset")
    val goProSyncOffset: Long?,
    
    @SerializedName("XMP-tt:GoProBattery")
    val goProBattery: Int?,
    
    @SerializedName("XMP-tt:GoProRecording")
    val goProRecording: Boolean?,
    
    @SerializedName("XMP-tt:GoProTimestamp")
    val goProTimestamp: Long?
)