package com.monteslu.trailsync.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.monteslu.trailsync.data.Session
import com.monteslu.trailsync.data.MetadataEntry
import com.monteslu.trailsync.gopro.GoProConnectionState
import com.monteslu.trailsync.gopro.GoProManager
import com.monteslu.trailsync.repository.TrailSyncRepository
import com.monteslu.trailsync.sensors.LocationData
import com.monteslu.trailsync.sensors.TrailSyncSensorManager
import com.monteslu.trailsync.weather.WeatherManager
import com.monteslu.trailsync.location.TrailSyncLocationManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import java.io.ByteArrayOutputStream

class MainViewModel(application: Application) : AndroidViewModel(application) {
    
    private val repository = TrailSyncRepository(application)
    private val goProManager = GoProManager(application)
    private val sensorManager = TrailSyncSensorManager(application)
    private val weatherManager = WeatherManager()
    private val locationManager = TrailSyncLocationManager()
    
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()
    
    private val _sessions = MutableStateFlow<List<Session>>(emptyList())
    val sessions: StateFlow<List<Session>> = _sessions.asStateFlow()
    
    private val _sessionFrameCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val sessionFrameCounts: StateFlow<Map<String, Int>> = _sessionFrameCounts.asStateFlow()
    
    private var frameCountUpdateJob: Job? = null
    
    init {
        // Check if service is already recording when app starts
        checkServiceStatus()
        
        // Collect GoPro connection state
        viewModelScope.launch {
            goProManager.connectionState.collect { connectionState ->
                val wasConnected = _uiState.value.goProConnectionState.isConnected
                _uiState.value = _uiState.value.copy(
                    goProConnectionState = connectionState
                )
                
                // Sync status immediately when connection is first established
                if (!wasConnected && connectionState.isConnected) {
                    android.util.Log.d("MainViewModel", "GoPro connected - syncing status")
                    delay(1000) // Give BLE setup time to complete
                    goProManager.forceSyncStatus()
                }
            }
        }
        
        // Collect location data
        viewModelScope.launch {
            sensorManager.locationData.collect { locationData ->
                _uiState.value = _uiState.value.copy(
                    locationData = locationData
                )
                // Update weather and location if we have coordinates
                if (locationData.latitude != 0.0 && locationData.longitude != 0.0) {
                    weatherManager.updateWeatherIfNeeded(locationData.latitude, locationData.longitude)
                    locationManager.updateLocationIfNeeded(locationData.latitude, locationData.longitude)
                }
            }
        }
        
        // Collect weather data
        viewModelScope.launch {
            weatherManager.weatherData.collect { weatherData ->
                _uiState.value = _uiState.value.copy(
                    weatherData = weatherData
                )
            }
        }
        
        // Collect address data
        viewModelScope.launch {
            locationManager.locationData.collect { addressData ->
                _uiState.value = _uiState.value.copy(
                    addressData = addressData
                )
            }
        }
        
        // Collect sessions
        viewModelScope.launch {
            repository.getAllSessions().collect { sessionList ->
                android.util.Log.d("MainViewModel", "Sessions updated: ${sessionList.size} sessions")
                sessionList.forEach { session ->
                    android.util.Log.d("MainViewModel", "Session: ${session.sessionName} - ${session.startTime}")
                }
                _sessions.value = sessionList
                
                // Load frame counts for all sessions
                loadSessionFrameCounts(sessionList)
            }
        }
    }
    
    fun onPermissionsGranted() {
        _uiState.value = _uiState.value.copy(
            hasPermissions = true
        )
        
        // Start GoPro scanning
        goProManager.startScanning()
        
        // Start sensor collection for preview
        sensorManager.startSensorCollection()
    }
    
    fun onPermissionsDenied() {
        _uiState.value = _uiState.value.copy(
            hasPermissions = false,
            errorMessage = "Permissions required for TrailSync to function properly"
        )
    }
    
    fun onCreateSession(sessionName: String) {
        android.util.Log.d("MainViewModel", "onCreateSession called with sessionName: $sessionName")
        // Create session but don't start recording yet
        _uiState.value = _uiState.value.copy(
            isRecording = false,
            isPaused = false,
            currentSessionName = sessionName,
            currentSessionId = null,
            isLoadedSession = false,
            hasActiveSession = true,
            frameCount = 0
        )
        
        // Create session via service but don't start recording
        // This will be handled by the service when it receives the CREATE_SESSION action
    }
    
    fun onStartRecording(sessionName: String) {
        android.util.Log.d("MainViewModel", "onStartRecording called with sessionName: $sessionName")
        _uiState.value = _uiState.value.copy(
            isRecording = true,
            isPaused = false,
            currentSessionName = sessionName,
            currentSessionId = null,
            isLoadedSession = false,
            hasActiveSession = true,
            frameCount = 0
        )
        startFrameCountUpdates()
        startServiceStatusPolling()
        
        // Send start recording command to GoPro
        viewModelScope.launch {
            try {
                val success = goProManager.startRecording()
                android.util.Log.d("MainViewModel", "GoPro start recording: $success")
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Failed to start GoPro recording", e)
            }
        }
        
        // Refresh sessions list to show new session (delayed to allow service to create it)
        viewModelScope.launch {
            android.util.Log.d("MainViewModel", "Waiting 1 second before refreshing sessions...")
            delay(1000) // Wait 1 second for service to create session
            android.util.Log.d("MainViewModel", "Refreshing sessions after delay...")
            refreshSessionsAndFrameCounts()
        }
    }
    
    fun onStopRecording() {
        // Just pause recording, don't close session
        _uiState.value = _uiState.value.copy(
            isRecording = false,
            isPaused = true
        )
        stopFrameCountUpdates()
        
        // Send stop recording command to GoPro
        viewModelScope.launch {
            try {
                val success = goProManager.stopRecording()
                android.util.Log.d("MainViewModel", "GoPro stop recording: $success")
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Failed to stop GoPro recording", e)
            }
        }
        
        // Refresh sessions to show updated pause status and frame count
        refreshSessionsAndFrameCounts()
    }
    
    fun onCloseSession() {
        android.util.Log.d("MainViewModel", "onCloseSession called")
        _uiState.value = _uiState.value.copy(
            isRecording = false,
            isPaused = false,
            currentSessionName = null,
            currentSessionId = null,
            isLoadedSession = false,
            hasActiveSession = false,
            frameCount = 0
        )
        stopFrameCountUpdates()
        
        // Refresh sessions to show completed session
        refreshSessionsAndFrameCounts()
    }
    
    fun onPauseRecording() {
        _uiState.value = _uiState.value.copy(
            isPaused = true
        )
        stopFrameCountUpdates()
        
        // Send stop recording command to GoPro (GoPro doesn't have pause, only stop)
        viewModelScope.launch {
            try {
                val success = goProManager.stopRecording()
                android.util.Log.d("MainViewModel", "GoPro pause (stop) recording: $success")
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Failed to pause (stop) GoPro recording", e)
            }
        }
        
        // Refresh sessions to show pause status and current frame count
        refreshSessionsAndFrameCounts()
    }
    
    fun onResumeRecording() {
        _uiState.value = _uiState.value.copy(
            isRecording = true,
            isPaused = false
        )
        startFrameCountUpdates()
        
        // Send start recording command to GoPro (resume creates new video file)
        viewModelScope.launch {
            try {
                val success = goProManager.startRecording()
                android.util.Log.d("MainViewModel", "GoPro resume (start) recording: $success")
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Failed to resume (start) GoPro recording", e)
            }
        }
        
        // Refresh sessions to show resume status
        refreshSessionsAndFrameCounts()
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null
        )
    }
    
    fun toggleSessionsVisibility() {
        _uiState.value = _uiState.value.copy(
            showSessions = !_uiState.value.showSessions
        )
    }
    
    private fun loadSessionFrameCounts(sessions: List<Session>) {
        viewModelScope.launch {
            val frameCounts = mutableMapOf<String, Int>()
            sessions.forEach { session ->
                try {
                    val count = repository.getMetadataCount(session.sessionId)
                    frameCounts[session.sessionId] = count
                } catch (e: Exception) {
                    android.util.Log.e("MainViewModel", "Error getting frame count for session ${session.sessionId}", e)
                    frameCounts[session.sessionId] = 0
                }
            }
            _sessionFrameCounts.value = frameCounts
        }
    }
    
    private fun refreshSessionsAndFrameCounts() {
        viewModelScope.launch {
            try {
                // Force a manual refresh by directly querying the database
                val sessionList = repository.getAllSessionsSync()
                android.util.Log.d("MainViewModel", "Manual refresh: found ${sessionList.size} sessions")
                sessionList.forEach { session ->
                    android.util.Log.d("MainViewModel", "  Session: ${session.sessionName} (${session.sessionId})")
                }
                _sessions.value = sessionList
                loadSessionFrameCounts(sessionList)
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Error refreshing sessions", e)
            }
        }
    }
    
    fun connectToGoPro() {
        goProManager.startScanning()
    }
    
    fun disconnectFromGoPro() {
        goProManager.disconnect()
    }
    
    
    fun loadSession(session: Session) {
        // Load session and prepare for recording, but don't start recording yet
        android.util.Log.d("MainViewModel", "Loading session: ${session.sessionName} (${session.sessionId})")
        _uiState.value = _uiState.value.copy(
            isRecording = false, // Wait for user to press Start Recording
            isPaused = false,
            currentSessionName = session.sessionName,
            currentSessionId = session.sessionId,
            isLoadedSession = true,
            hasActiveSession = true
        )
        android.util.Log.d("MainViewModel", "Session loaded in UI state: isLoadedSession=${_uiState.value.isLoadedSession}")
        
        // Get current frame count for loaded session
        viewModelScope.launch {
            try {
                val count = repository.getMetadataCount(session.sessionId)
                _uiState.value = _uiState.value.copy(frameCount = count)
                
                // Refresh sessions to show updated loaded session status
                refreshSessionsAndFrameCounts()
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Error getting loaded session frame count", e)
            }
        }
    }
    
    fun onStartLoadedSession() {
        _uiState.value = _uiState.value.copy(
            isRecording = true,
            isPaused = false
        )
        startFrameCountUpdates()
        startServiceStatusPolling()
    }
    
    fun onStartRecordingWithCurrentSession() {
        android.util.Log.d("MainViewModel", "onStartRecordingWithCurrentSession called")
        _uiState.value = _uiState.value.copy(
            isRecording = true,
            isPaused = false
        )
        startFrameCountUpdates()
        startServiceStatusPolling()
        
        // Send start recording command to GoPro
        viewModelScope.launch {
            try {
                val success = goProManager.startRecording()
                android.util.Log.d("MainViewModel", "GoPro start recording: $success")
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Failed to start GoPro recording", e)
            }
        }
    }
    
    fun updateSessionIdForRecording(sessionId: String) {
        // Called when service starts recording to provide session ID
        android.util.Log.d("MainViewModel", "updateSessionIdForRecording: $sessionId")
        _uiState.value = _uiState.value.copy(currentSessionId = sessionId)
        
        // Immediately update frame count now that we have session ID
        updateFrameCount()
        
        // Start regular frame count updates
        startFrameCountUpdates()
        
        // Refresh sessions to show the newly created session
        refreshSessionsAndFrameCounts()
    }
    
    private fun updateFrameCount() {
        if (_uiState.value.isRecording && !_uiState.value.isPaused) {
            val sessionId = _uiState.value.currentSessionId
            if (sessionId != null) {
                // Get frame count from service's SharedPreferences (much faster than database query)
                val prefs = getApplication<android.app.Application>().getSharedPreferences("trailsync_service", android.content.Context.MODE_PRIVATE)
                val frameCount = prefs.getInt("current_frame_count", 0)
                android.util.Log.d("MainViewModel", "Frame count update from SharedPreferences: sessionId=$sessionId, frameCount=$frameCount")
                _uiState.value = _uiState.value.copy(frameCount = frameCount)
                
                // Also update the frame count map for the current session
                val updatedCounts = _sessionFrameCounts.value.toMutableMap()
                updatedCounts[sessionId] = frameCount
                _sessionFrameCounts.value = updatedCounts
            } else {
                android.util.Log.d("MainViewModel", "Cannot update frame count: sessionId is null")
            }
        }
    }
    
    private fun startFrameCountUpdates() {
        stopFrameCountUpdates()
        frameCountUpdateJob = viewModelScope.launch {
            while (true) {
                updateFrameCount()
                delay(500) // Update every 500ms (SharedPreferences is fast)
            }
        }
    }
    
    private fun stopFrameCountUpdates() {
        frameCountUpdateJob?.cancel()
        frameCountUpdateJob = null
    }
    
    fun exportSession(session: Session) {
        viewModelScope.launch {
            try {
                // Start export process
                _uiState.value = _uiState.value.copy(
                    isExporting = true,
                    exportProgress = 0f,
                    exportMessage = "Preparing export...",
                    errorMessage = null
                )
                
                android.util.Log.d("MainViewModel", "Exporting session: ${session.sessionName}")
                val metadata = repository.getMetadataForSession(session.sessionId)
                
                if (metadata.isEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        isExporting = false,
                        exportProgress = null,
                        exportMessage = null,
                        errorMessage = "No data to export for session: ${session.sessionName}"
                    )
                    return@launch
                }
                
                // Update progress
                _uiState.value = _uiState.value.copy(
                    exportProgress = 0.2f,
                    exportMessage = "Generating JSON data..."
                )
                
                // Generate JSON data
                val jsonData = exportToJson(session, metadata)
                
                // Update progress
                _uiState.value = _uiState.value.copy(
                    exportProgress = 0.6f,
                    exportMessage = "Compressing data..."
                )
                
                // Create ZIP file
                val zipData = createZipFile(session.sessionName, jsonData)
                
                // Update progress
                _uiState.value = _uiState.value.copy(
                    exportProgress = 0.8f,
                    exportMessage = "Saving file..."
                )
                
                // Save ZIP file
                val filename = saveExportFile(session.sessionName, "zip", zipData)
                
                // Complete export
                _uiState.value = _uiState.value.copy(
                    isExporting = false,
                    exportProgress = null,
                    exportMessage = "Export completed: $filename"
                )
                
                android.util.Log.d("MainViewModel", "Exported ${metadata.size} metadata entries for session: ${session.sessionName}")
                
                // Clear success message after 3 seconds
                viewModelScope.launch {
                    delay(3000)
                    _uiState.value = _uiState.value.copy(exportMessage = null)
                }
                
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Error exporting session", e)
                _uiState.value = _uiState.value.copy(
                    isExporting = false,
                    exportProgress = null,
                    exportMessage = null,
                    errorMessage = "Failed to export session: ${e.message}"
                )
            }
        }
    }
    
    private fun exportToJson(session: Session, metadata: List<MetadataEntry>): String {
        val json = StringBuilder()
        json.append("{\n")
        json.append("  \"session\": {\n")
        json.append("    \"id\": \"${session.sessionId}\",\n")
        json.append("    \"name\": \"${session.sessionName}\",\n")
        json.append("    \"startTime\": ${session.startTime},\n")
        json.append("    \"endTime\": ${session.endTime ?: "null"},\n")
        json.append("    \"device\": \"${session.deviceMake} ${session.deviceModel}\",\n")
        json.append("    \"frameCount\": ${metadata.size}\n")
        json.append("  },\n")
        json.append("  \"metadata\": [\n")
        
        metadata.forEachIndexed { index, entry ->
            json.append("    {\n")
            json.append("      \"timestamp\": ${entry.timestamp},\n")
            json.append("      \"gps\": {\n")
            json.append("        \"latitude\": ${entry.latitude},\n")
            json.append("        \"longitude\": ${entry.longitude},\n")
            json.append("        \"altitude\": ${entry.altitude ?: "null"},\n")
            json.append("        \"speed\": ${entry.speed ?: "null"},\n")
            json.append("        \"accuracy\": ${entry.accuracy ?: "null"},\n")
            json.append("        \"direction\": ${entry.gpsDirection ?: "null"},\n")
            json.append("        \"timestamp\": ${entry.gpsTimestamp ?: "null"}\n")
            json.append("      },\n")
            json.append("      \"weather\": {\n")
            json.append("        \"temperature\": ${entry.weatherTemperature ?: "null"},\n")
            json.append("        \"temperatureUnit\": \"${entry.weatherTemperatureUnit ?: ""}\",\n")
            json.append("        \"windSpeed\": ${entry.weatherWindSpeed ?: "null"},\n")
            json.append("        \"windSpeedUnit\": \"${entry.weatherWindSpeedUnit ?: ""}\",\n")
            json.append("        \"windDirection\": ${entry.weatherWindDirection ?: "null"},\n")
            json.append("        \"weatherCode\": ${entry.weatherCode ?: "null"},\n")
            json.append("        \"fetchedAt\": ${entry.weatherFetchedAt ?: "null"}\n")
            json.append("      },\n")
            json.append("      \"location\": {\n")
            json.append("        \"road\": \"${entry.locationRoad ?: ""}\",\n")
            json.append("        \"neighborhood\": \"${entry.locationNeighborhood ?: ""}\",\n")
            json.append("        \"city\": \"${entry.locationCity ?: ""}\",\n")
            json.append("        \"county\": \"${entry.locationCounty ?: ""}\",\n")
            json.append("        \"state\": \"${entry.locationState ?: ""}\",\n")
            json.append("        \"postcode\": \"${entry.locationPostcode ?: ""}\",\n")
            json.append("        \"country\": \"${entry.locationCountry ?: ""}\",\n")
            json.append("        \"fetchedAt\": ${entry.locationFetchedAt ?: "null"},\n")
            json.append("        \"updateReason\": \"${entry.locationUpdateReason ?: ""}\"\n")
            json.append("      },\n")
            json.append("      \"goPro\": {\n")
            json.append("        \"filename\": \"${entry.goProFilename ?: ""}\",\n")
            json.append("        \"syncOffset\": ${entry.goProSyncOffset ?: "null"},\n")
            json.append("        \"battery\": ${entry.goProBattery ?: "null"},\n")
            json.append("        \"isRecording\": ${entry.goProRecording ?: "null"},\n")
            json.append("        \"timestamp\": ${entry.goProTimestamp ?: "null"}\n")
            json.append("      }\n")
            json.append("    }")
            if (index < metadata.size - 1) json.append(",")
            json.append("\n")
        }
        
        json.append("  ]\n")
        json.append("}")
        return json.toString()
    }
    
    private fun createZipFile(sessionName: String, jsonData: String): ByteArray {
        val byteArrayOutputStream = ByteArrayOutputStream()
        ZipOutputStream(byteArrayOutputStream).use { zipOut ->
            val jsonEntry = ZipEntry("${sessionName.replace(" ", "_")}_data.json")
            zipOut.putNextEntry(jsonEntry)
            zipOut.write(jsonData.toByteArray())
            zipOut.closeEntry()
        }
        return byteArrayOutputStream.toByteArray()
    }
    
    private suspend fun saveExportFile(sessionName: String, format: String, data: ByteArray): String {
        try {
            val context = getApplication<android.app.Application>()
            val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.getDefault()).format(java.util.Date())
            val filename = "TrailSync_${sessionName.replace(" ", "_")}_$timestamp.$format"
            
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                // Use MediaStore for Android 10+
                val contentValues = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, if (format == "zip") "application/zip" else "application/json")
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                }
                
                val uri = context.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                uri?.let { fileUri ->
                    context.contentResolver.openOutputStream(fileUri)?.use { outputStream ->
                        outputStream.write(data)
                    }
                    android.util.Log.d("MainViewModel", "Exported file saved via MediaStore: $filename")
                }
            } else {
                // Legacy approach for older Android versions
                val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                val file = java.io.File(downloadsDir, filename)
                file.writeBytes(data)
                android.util.Log.d("MainViewModel", "Exported file saved: ${file.absolutePath}")
            }
            
            return filename
            
        } catch (e: Exception) {
            android.util.Log.e("MainViewModel", "Error saving export file", e)
            throw e
        }
    }
    
    fun deleteSession(session: Session) {
        viewModelScope.launch {
            try {
                repository.deleteSession(session)
                android.util.Log.d("MainViewModel", "Deleted session: ${session.sessionName}")
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Error deleting session", e)
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Failed to delete session: ${e.message}"
                )
            }
        }
    }
    
    private fun checkServiceStatus() {
        // Service status will be synced when sessions are loaded
        // No need to check for "active" sessions since we removed that concept
    }
    
    private fun startServiceStatusPolling() {
        viewModelScope.launch {
            while (_uiState.value.isRecording) {
                delay(1000) // Check every second
                
                // Get current session ID from service's SharedPreferences
                val prefs = getApplication<android.app.Application>().getSharedPreferences("trailsync_service", android.content.Context.MODE_PRIVATE)
                val serviceSessionId = prefs.getString("current_session_id", null)
                
                if (serviceSessionId != null) {
                    val loadedSession = repository.getLoadedSession(serviceSessionId)
                    android.util.Log.d("MainViewModel", "Polling: serviceSessionId=$serviceSessionId, loadedSession=${loadedSession?.sessionName}, isPaused=${loadedSession?.isPaused}, UI isPaused=${_uiState.value.isPaused}")
                    
                    if (loadedSession != null) {
                        val currentState = _uiState.value
                        
                        // Sync session ID if different
                        if (currentState.currentSessionId != serviceSessionId) {
                            android.util.Log.d("MainViewModel", "Session ID mismatch! Syncing: service=$serviceSessionId, UI=${currentState.currentSessionId}")
                            _uiState.value = currentState.copy(
                                currentSessionId = serviceSessionId,
                                currentSessionName = loadedSession.sessionName
                            )
                            // Immediately update frame count when session ID is synced
                            updateFrameCount()
                        }
                        
                        // Sync pause state
                        if (currentState.isPaused != loadedSession.isPaused) {
                            android.util.Log.d("MainViewModel", "Pause state mismatch! Syncing UI: service isPaused=${loadedSession.isPaused}, UI was isPaused=${currentState.isPaused}")
                            _uiState.value = _uiState.value.copy(isPaused = loadedSession.isPaused)
                            if (loadedSession.isPaused) {
                                stopFrameCountUpdates()
                            } else {
                                startFrameCountUpdates()
                            }
                        }
                    }
                } else {
                    // No session loaded in service
                    android.util.Log.d("MainViewModel", "No session loaded in service, stopping UI")
                    _uiState.value = _uiState.value.copy(
                        isRecording = false,
                        isPaused = false,
                        currentSessionName = null,
                        currentSessionId = null,
                        isLoadedSession = false,
                        frameCount = 0
                    )
                    stopFrameCountUpdates()
                    break
                }
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        stopFrameCountUpdates()
        // Don't disconnect or stop sensors if service is still recording
        if (!_uiState.value.isRecording) {
            goProManager.disconnect()
            sensorManager.stopSensorCollection()
        }
    }
}

data class MainUiState(
    val hasPermissions: Boolean = false,
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val currentSessionName: String? = null,
    val currentSessionId: String? = null,
    val isLoadedSession: Boolean = false,
    val hasActiveSession: Boolean = false, // Session created but not necessarily recording
    val frameCount: Int = 0,
    val goProConnectionState: GoProConnectionState = GoProConnectionState(),
    val locationData: LocationData = LocationData(),
    val weatherData: com.monteslu.trailsync.weather.WeatherData = com.monteslu.trailsync.weather.WeatherData(),
    val addressData: com.monteslu.trailsync.location.LocationData = com.monteslu.trailsync.location.LocationData(),
    val errorMessage: String? = null,
    val isExporting: Boolean = false,
    val exportProgress: Float? = null,
    val exportMessage: String? = null,
    val showSessions: Boolean = false
)