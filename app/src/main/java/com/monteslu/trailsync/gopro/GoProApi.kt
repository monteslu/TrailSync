package com.monteslu.trailsync.gopro

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST

interface GoProApi {
    @GET("gopro/camera/state")
    suspend fun getCameraState(): Response<GoProStateResponse>
    
    @POST("gopro/camera/shutter/start")
    suspend fun startRecording(): Response<Unit>
    
    @POST("gopro/camera/shutter/stop")
    suspend fun stopRecording(): Response<Unit>
    
    @GET("gopro/media/list")
    suspend fun getMediaList(): Response<GoProMediaResponse>
}

data class GoProStateResponse(
    val status: GoProStatus,
    val settings: Map<String, Any>? = null
)

data class GoProStatus(
    val `1`: Int? = null, // Internal battery present
    val `2`: Int? = null, // Internal battery level
    val `8`: Int? = null, // Recording state (0=not recording, 1=recording)
    val `13`: Int? = null, // Current video progress counter
    val `17`: Int? = null, // Number of video files
    val `38`: Int? = null, // Photos remaining
    val `39`: Int? = null, // Videos remaining
    val `70`: Int? = null, // Current time ms since boot
)

data class GoProMediaResponse(
    val id: String,
    val media: List<GoProMediaFile>
)

data class GoProMediaFile(
    val d: String, // Directory
    val fs: List<GoProFile>
)

data class GoProFile(
    val n: String, // Filename
    val cre: String, // Creation timestamp
    val mod: String, // Modified timestamp
    val s: Long // Size in bytes
)

data class GoProConnectionState(
    val isConnected: Boolean = false,
    val isScanning: Boolean = false,
    val isConnecting: Boolean = false,
    val isRecording: Boolean = false,
    val batteryLevel: Int? = null,
    val currentFilename: String? = null,
    val syncOffset: Long? = null,
    val lastSyncTime: Long? = null,
    val deviceName: String? = null,
    val errorMessage: String? = null,
    // Additional BLE status fields
    val videoDurationSeconds: Int? = null,    // Current recording duration
    val remainingTimeSeconds: Int? = null,    // Time left on SD card
    val sdSpaceKB: Int? = null,              // SD card space remaining
    val tooCold: Boolean? = null,            // Temperature warning
    val systemReady: Boolean? = null,        // System ready status
    val estimatedFileSizeMB: Int? = null     // Estimated current file size (calculated)
)