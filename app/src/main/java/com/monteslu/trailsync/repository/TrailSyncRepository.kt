package com.monteslu.trailsync.repository

import android.content.Context
import androidx.room.Room
import com.monteslu.trailsync.data.*
import kotlinx.coroutines.flow.Flow
import java.util.*

class TrailSyncRepository(context: Context) {
    private val database = Room.databaseBuilder(
        context.applicationContext,
        TrailSyncDatabase::class.java,
        "trailsync_database"
    ).fallbackToDestructiveMigration().build()
    
    private val sessionDao = database.sessionDao()
    private val metadataDao = database.metadataDao()
    
    // Session operations
    fun getAllSessions(): Flow<List<Session>> = sessionDao.getAllSessions()
    
    suspend fun getAllSessionsSync(): List<Session> = sessionDao.getAllSessionsSync()
    
    suspend fun getSession(sessionId: String): Session? = sessionDao.getSession(sessionId)
    
    suspend fun insertSession(session: Session) = sessionDao.insertSession(session)
    
    suspend fun updateSession(session: Session) = sessionDao.updateSession(session)
    
    suspend fun deleteSession(session: Session) {
        metadataDao.deleteMetadataForSession(session.sessionId)
        sessionDao.deleteSession(session)
    }
    
    suspend fun getLoadedSession(sessionId: String?): Session? = 
        if (sessionId != null) sessionDao.getSessionById(sessionId) else null
    
    // Metadata operations
    suspend fun getMetadataForSession(sessionId: String): List<MetadataEntry> = 
        metadataDao.getMetadataForSession(sessionId)
    
    suspend fun insertMetadata(entry: MetadataEntry) {
        metadataDao.insertMetadata(entry)
    }
    
    suspend fun insertMetadataBatch(entries: List<MetadataEntry>) = 
        metadataDao.insertMetadataBatch(entries)
    
    suspend fun getMetadataCount(sessionId: String): Int = 
        metadataDao.getMetadataCount(sessionId)
    
    suspend fun loadSession(sessionId: String) {
        val session = getSession(sessionId)
        if (session != null) {
            val loadedSession = session.copy(
                lastLoaded = System.currentTimeMillis()  // Update lastLoaded when loading
            )
            updateSession(loadedSession)
        }
    }
    
    // Session management helpers
    suspend fun createNewSession(name: String, deviceMake: String, deviceModel: String): String {
        val sessionId = UUID.randomUUID().toString()
        val currentTime = System.currentTimeMillis()
        val session = Session(
            sessionId = sessionId,
            sessionName = name,
            startTime = currentTime,
            deviceMake = deviceMake,
            deviceModel = deviceModel,
            lastLoaded = currentTime  // Set lastLoaded when creating
        )
        insertSession(session)
        return sessionId
    }
    
    suspend fun stopSession(sessionId: String, goProFiles: List<String> = emptyList()) {
        val session = getSession(sessionId)
        if (session != null) {
            val stoppedSession = session.copy(
                endTime = System.currentTimeMillis(),
                goProFiles = goProFiles.joinToString(",")
            )
            updateSession(stoppedSession)
        }
    }
    
    suspend fun pauseSession(sessionId: String) {
        val session = getSession(sessionId)
        if (session != null) {
            val pausedSession = session.copy(
                isPaused = true,
                pausedAt = System.currentTimeMillis()
            )
            updateSession(pausedSession)
        }
    }
    
    suspend fun resumeSession(sessionId: String) {
        val session = getSession(sessionId)
        if (session != null) {
            val currentTime = System.currentTimeMillis()
            val pauseDuration = if (session.pausedAt != null) {
                currentTime - session.pausedAt
            } else 0
            
            val resumedSession = session.copy(
                isPaused = false,
                resumedAt = currentTime,
                pausedAt = null,
                totalDuration = session.totalDuration + pauseDuration
            )
            updateSession(resumedSession)
        }
    }
}