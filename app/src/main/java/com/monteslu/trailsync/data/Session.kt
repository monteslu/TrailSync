package com.monteslu.trailsync.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey
    val sessionId: String,
    
    val sessionName: String,
    val startTime: Long,
    val endTime: Long? = null,
    val totalDuration: Long = 0,
    val isPaused: Boolean = false,
    val pausedAt: Long? = null,
    val resumedAt: Long? = null,
    
    // GoPro sync data
    val goProSyncOffset: Long? = null,
    val goProFiles: String = "", // JSON array of filenames
    
    // Session metadata
    val logFrequency: Int = 20, // Hz
    val deviceMake: String,
    val deviceModel: String,
    
    // Status - removed isCompleted, sessions are just loaded/unloaded
    val lastMetadataEntry: Long? = null,
    val lastLoaded: Long = System.currentTimeMillis()
)

data class SessionExport(
    val sessionId: String,
    val sessionName: String,
    val startTime: Long,
    val endTime: Long?,
    val goProSyncOffset: Long?,
    val goProFiles: List<String>,
    val logFrequency: Int,
    val metadata: List<MetadataEntry>
)