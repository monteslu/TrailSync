package com.monteslu.trailsync.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.monteslu.trailsync.MainActivity
import com.monteslu.trailsync.R
import com.monteslu.trailsync.data.MetadataEntry
import com.monteslu.trailsync.gopro.GoProManager
import com.monteslu.trailsync.location.TrailSyncLocationManager
import com.monteslu.trailsync.repository.TrailSyncRepository
import com.monteslu.trailsync.sensors.LocationData
import com.monteslu.trailsync.sensors.TrailSyncSensorManager
import com.monteslu.trailsync.weather.WeatherManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.*

class TrailSyncService : Service() {
    private val TAG = "TrailSyncService"
    
    private lateinit var repository: TrailSyncRepository
    private lateinit var goProManager: GoProManager
    private lateinit var sensorManager: TrailSyncSensorManager
    private lateinit var weatherManager: WeatherManager
    private lateinit var locationManager: TrailSyncLocationManager
    
    private var currentSessionId: String? = null
    private var isRecording = false
    private var isPaused = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var frameCount = 0
    private var sessionName = ""
    
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var metadataCollectionJob: Job? = null
    private var notificationUpdateJob: Job? = null
    
    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "trailsync_channel"
        private const val METADATA_COLLECTION_INTERVAL = 100L // 100ms = 10Hz
        
        const val ACTION_CREATE_SESSION = "CREATE_SESSION"
        const val ACTION_START_RECORDING = "START_RECORDING"
        const val ACTION_START_CURRENT_SESSION = "START_CURRENT_SESSION"
        const val ACTION_LOAD_SESSION = "LOAD_SESSION"
        const val ACTION_START_LOADED_SESSION = "START_LOADED_SESSION"
        const val ACTION_STOP_RECORDING = "STOP_RECORDING"
        const val ACTION_PAUSE_RECORDING = "PAUSE_RECORDING"
        const val ACTION_RESUME_RECORDING = "RESUME_RECORDING"
        const val ACTION_CLOSE_SESSION = "CLOSE_SESSION"
        const val ACTION_NOTIFICATION_PAUSE = "NOTIFICATION_PAUSE"
        const val ACTION_NOTIFICATION_RESUME = "NOTIFICATION_RESUME"
        const val ACTION_NOTIFICATION_STOP = "NOTIFICATION_STOP"
        
        const val EXTRA_SESSION_NAME = "SESSION_NAME"
        const val EXTRA_SESSION_ID = "SESSION_ID"
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "TrailSync service created")
        
        repository = TrailSyncRepository(this)
        goProManager = GoProManager(this)
        sensorManager = TrailSyncSensorManager(this)
        weatherManager = WeatherManager()
        locationManager = TrailSyncLocationManager()
        
        createNotificationChannel()
        acquireWakeLock()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        Log.d(TAG, "onStartCommand received action: $action")
        
        when (action) {
            ACTION_CREATE_SESSION -> {
                val sessionName = intent.getStringExtra(EXTRA_SESSION_NAME) ?: "New Session"
                createSession(sessionName)
            }
            ACTION_START_RECORDING -> {
                val sessionName = intent.getStringExtra(EXTRA_SESSION_NAME) ?: "Recording Session"
                startRecording(sessionName)
            }
            ACTION_START_CURRENT_SESSION -> {
                startCurrentSessionRecording()
            }
            ACTION_LOAD_SESSION -> {
                val sessionId = intent.getStringExtra(EXTRA_SESSION_ID)
                val sessionName = intent.getStringExtra(EXTRA_SESSION_NAME) ?: "Loaded Session"
                if (sessionId != null) {
                    loadSession(sessionId, sessionName)
                }
            }
            ACTION_START_LOADED_SESSION -> {
                startLoadedSessionRecording()
            }
            ACTION_STOP_RECORDING -> {
                Log.d(TAG, "Pause recording from app")
                pauseRecording() // Changed from stopRecording to pauseRecording
            }
            ACTION_PAUSE_RECORDING -> {
                Log.d(TAG, "Pause recording from app")
                pauseRecording()
            }
            ACTION_RESUME_RECORDING -> {
                Log.d(TAG, "Resume recording from app")
                resumeRecording()
            }
            ACTION_CLOSE_SESSION -> {
                Log.d(TAG, "Close session from app")
                closeSession()
            }
            ACTION_NOTIFICATION_PAUSE -> {
                Log.d(TAG, "Pause recording from notification")
                pauseRecording()
                // Broadcast state change to UI
                val pauseIntent = Intent("com.monteslu.trailsync.ACTION_PAUSED")
                sendBroadcast(pauseIntent)
                Log.d(TAG, "Sent ACTION_PAUSED broadcast")
            }
            ACTION_NOTIFICATION_RESUME -> {
                Log.d(TAG, "Resume recording from notification")
                resumeRecording()
                // Broadcast state change to UI
                val resumeIntent = Intent("com.monteslu.trailsync.ACTION_RESUMED")
                sendBroadcast(resumeIntent)
                Log.d(TAG, "Sent ACTION_RESUMED broadcast")
            }
            ACTION_NOTIFICATION_STOP -> {
                Log.d(TAG, "Close session from notification")
                closeSession()
                // Broadcast state change to UI
                val stopIntent = Intent("com.monteslu.trailsync.ACTION_STOPPED")
                sendBroadcast(stopIntent)
                Log.d(TAG, "Sent ACTION_STOPPED broadcast")
            }
            else -> {
                Log.d(TAG, "Unknown or null action: $action")
            }
        }
        
        return START_STICKY
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TrailSync Recording",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows recording status and controls"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                // Remove bypass DND - let user control this
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    private fun acquireWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "TrailSync::RecordingWakeLock"
        )
        wakeLock?.acquire() // Keep wake lock until explicitly released
    }
    
    private fun startRecording(name: String) {
        if (isRecording) return
        
        sessionName = name
        frameCount = 0
        
        serviceScope.launch {
            try {
                // Create new session
                val deviceInfo = getDeviceInfo()
                currentSessionId = repository.createNewSession(
                    sessionName,
                    deviceInfo.first,
                    deviceInfo.second
                )
                
                Log.d(TAG, "Created new session: $currentSessionId with name: $sessionName")
                
                // Save current session ID so UI can sync
                saveCurrentSessionId(currentSessionId)
                
                isRecording = true
                isPaused = false
                
                // Acquire wake lock to keep recording in background
                if (wakeLock?.isHeld != true) {
                    acquireWakeLock()
                }
                
                // Start foreground service immediately
                updateDetailedNotification()
                
                // Start all data collection on main thread
                withContext(Dispatchers.Main) {
                    sensorManager.startSensorCollection()
                }
                goProManager.startScanning()
                
                // Start GoPro recording when connected (launch separately to avoid blocking)
                launch {
                    goProManager.connectionState.collect { connectionState ->
                        if (connectionState.isConnected && !connectionState.isRecording) {
                            goProManager.startRecording()
                        }
                    }
                }
                
                // Start metadata collection
                startMetadataCollection()
                
                // Start notification updates
                startNotificationUpdates()
                
                Log.d(TAG, "Started recording session: $sessionName")
                
            } catch (e: Exception) {
                Log.e(TAG, "Error starting recording", e)
            }
        }
    }
    
    private fun loadSession(sessionId: String, name: String) {
        sessionName = name
        // Start foreground immediately when loading session
        val notification = createNotification("Session loaded: $sessionName (ready to record)")
        startForeground(NOTIFICATION_ID, notification)
        
        serviceScope.launch {
            try {
                // Load existing session - mark it as not completed so we can add more data
                val existingSession = repository.getSession(sessionId)
                if (existingSession != null) {
                    // Update lastLoaded timestamp
                    repository.loadSession(sessionId)
                    
                    // Reopen the session for more data collection
                    val reopenedSession = existingSession.copy(
                        isPaused = false
                    )
                    repository.updateSession(reopenedSession)
                    
                    currentSessionId = sessionId
                    // Don't set isRecording=true yet, wait for START_LOADED_SESSION action
                    
                    // Save current session ID so UI can sync
                    saveCurrentSessionId(sessionId)
                    
                    // Get existing frame count
                    frameCount = repository.getMetadataCount(sessionId)
                    saveCurrentFrameCount(frameCount)
                    
                    Log.d(TAG, "Loaded existing session: $sessionId with name: $sessionName, frames: $frameCount")
                    
                    // Start sensor collection and GoPro scanning but don't start recording yet
                    withContext(Dispatchers.Main) {
                        sensorManager.startSensorCollection()
                    }
                    goProManager.startScanning()
                    
                } else {
                    Log.e(TAG, "Session not found: $sessionId")
                    updateNotification("Session not found")
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error loading session", e)
                updateNotification("Error loading session")
            }
        }
    }
    
    private fun createSession(name: String) {
        sessionName = name
        // Start foreground immediately when creating session
        val notification = createNotification("Session created: $sessionName (ready to record)")
        startForeground(NOTIFICATION_ID, notification)
        
        serviceScope.launch {
            try {
                // Create new session but don't start recording
                val deviceInfo = getDeviceInfo()
                currentSessionId = repository.createNewSession(
                    sessionName,
                    deviceInfo.first,
                    deviceInfo.second
                )
                
                Log.d(TAG, "Created new session: $currentSessionId with name: $sessionName")
                
                // Save current session ID so UI can sync
                saveCurrentSessionId(currentSessionId)
                frameCount = 0
                saveCurrentFrameCount(frameCount)
                
                // Start sensor collection and GoPro scanning but don't start recording yet
                withContext(Dispatchers.Main) {
                    sensorManager.startSensorCollection()
                }
                goProManager.startScanning()
                
                // Update notification
                updateNotification("Session ready: $sessionName")
                
            } catch (e: Exception) {
                Log.e(TAG, "Error creating session", e)
                updateNotification("Error creating session")
            }
        }
    }
    
    private fun startCurrentSessionRecording() {
        if (isRecording || currentSessionId == null) return
        
        serviceScope.launch {
            try {
                isRecording = true
                isPaused = false
                
                // Acquire wake lock to keep recording in background
                if (wakeLock?.isHeld != true) {
                    acquireWakeLock()
                }
                
                Log.d(TAG, "Started recording with current session: $currentSessionId")
                
                // Update notification first to ensure foreground
                updateDetailedNotification()
                
                // Start metadata collection
                startMetadataCollection()
                
                // Start notification updates
                startNotificationUpdates()
                
                // Start GoPro recording when connected (launch separately to avoid blocking)
                launch {
                    goProManager.connectionState.collect { connectionState ->
                        if (connectionState.isConnected && !connectionState.isRecording) {
                            goProManager.startRecording()
                        }
                    }
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error starting current session recording", e)
            }
        }
    }
    
    private fun startLoadedSessionRecording() {
        if (isRecording || currentSessionId == null) return
        
        serviceScope.launch {
            try {
                isRecording = true
                isPaused = false
                
                // Acquire wake lock to keep recording in background
                if (wakeLock?.isHeld != true) {
                    acquireWakeLock()
                }
                
                Log.d(TAG, "Started recording with loaded session: $currentSessionId")
                
                // Update notification first to ensure foreground
                updateDetailedNotification()
                
                // Start metadata collection
                startMetadataCollection()
                
                // Start notification updates
                startNotificationUpdates()
                
                // Start GoPro recording when connected (launch separately to avoid blocking)
                launch {
                    goProManager.connectionState.collect { connectionState ->
                        if (connectionState.isConnected && !connectionState.isRecording) {
                            goProManager.startRecording()
                        }
                    }
                }
                
                // Update notification
                sessionName = repository.getSession(currentSessionId!!)?.sessionName ?: "Loaded Session"
                updateDetailedNotification()
                
            } catch (e: Exception) {
                Log.e(TAG, "Error starting loaded session recording", e)
            }
        }
    }
    
    private fun closeSession() {
        serviceScope.launch {
            try {
                isRecording = false
                isPaused = false
                notificationUpdateJob?.cancel()
                
                // Stop session FIRST (record end time while we still have session ID)
                currentSessionId?.let { sessionId ->
                    repository.stopSession(sessionId)
                }
                
                // Stop GoPro recording
                if (goProManager.connectionState.value.isConnected) {
                    goProManager.stopRecording()
                }
                
                // Stop data collection and wait for any pending inserts
                sensorManager.stopSensorCollection()
                metadataCollectionJob?.cancel()
                metadataCollectionJob?.join() // Wait for collection to finish
                
                // Now clear current session (unload it)
                currentSessionId = null
                sessionName = ""
                frameCount = 0
                
                // Clear saved session ID and frame count
                saveCurrentSessionId(null)
                saveCurrentFrameCount(0)
                
                // Update notification
                updateNotification("Session completed")
                
                // Release wake lock
                wakeLock?.let {
                    if (it.isHeld) {
                        it.release()
                    }
                }
                
                // Stop foreground service after a delay
                serviceScope.launch {
                    delay(5000) // Show completion message for 5 seconds
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                
                Log.d(TAG, "Closed session")
                
            } catch (e: Exception) {
                Log.e(TAG, "Error closing session", e)
            }
        }
    }
    
    private fun stopRecording() {
        if (!isRecording) return
        
        serviceScope.launch {
            try {
                isRecording = false
                isPaused = false
                notificationUpdateJob?.cancel()
                
                // Stop session FIRST (record end time while we still have session ID)
                currentSessionId?.let { sessionId ->
                    repository.stopSession(sessionId)
                }
                
                // Stop GoPro recording
                if (goProManager.connectionState.value.isConnected) {
                    goProManager.stopRecording()
                }
                
                // Stop data collection and wait for any pending inserts
                sensorManager.stopSensorCollection()
                metadataCollectionJob?.cancel()
                metadataCollectionJob?.join() // Wait for collection to finish
                
                // Now clear current session (unload it)
                currentSessionId = null
                sessionName = ""
                frameCount = 0
                
                // Clear saved session ID and frame count
                saveCurrentSessionId(null)
                saveCurrentFrameCount(0)
                
                // Update notification
                updateNotification("Recording completed")
                
                // Release wake lock
                wakeLock?.let {
                    if (it.isHeld) {
                        it.release()
                    }
                }
                
                // Stop foreground service after a delay
                serviceScope.launch {
                    delay(5000) // Show completion message for 5 seconds
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                
                Log.d(TAG, "Stopped recording")
                
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping recording", e)
            }
        }
    }
    
    private fun pauseRecording() {
        if (!isRecording || isPaused) return
        
        serviceScope.launch {
            currentSessionId?.let { sessionId ->
                isPaused = true
                repository.pauseSession(sessionId)
                metadataCollectionJob?.cancel()
                updateDetailedNotification()
                Log.d(TAG, "Paused recording")
            }
        }
    }
    
    private fun resumeRecording() {
        if (!isRecording || !isPaused) return
        
        serviceScope.launch {
            currentSessionId?.let { sessionId ->
                isPaused = false
                repository.resumeSession(sessionId)
                startMetadataCollection()
                updateDetailedNotification()
                Log.d(TAG, "Resumed recording")
            }
        }
    }
    
    private fun startMetadataCollection() {
        metadataCollectionJob = serviceScope.launch {
            // Timer-based collection at exactly 10Hz
            while (isRecording && !isPaused) {
                try {
                    // Get current data from all sources
                    val locationData = sensorManager.locationData.value
                    val goProData = goProManager.connectionState.value
                    val weatherData = weatherManager.weatherData.value
                    val addressData = locationManager.locationData.value
                    
                    val data = MetadataCollectionData(locationData, goProData, weatherData, addressData)
                    collectMetadataEntry(data)
                    
                    // Update weather and location data periodically
                    if (locationData.latitude != 0.0 && locationData.longitude != 0.0) {
                        weatherManager.updateWeatherIfNeeded(locationData.latitude, locationData.longitude)
                        locationManager.updateLocationIfNeeded(locationData.latitude, locationData.longitude)
                    }
                    
                } catch (e: Exception) {
                    Log.e(TAG, "Error in metadata collection loop", e)
                }
                
                delay(METADATA_COLLECTION_INTERVAL) // 100ms = 10Hz
            }
            Log.d(TAG, "Metadata collection stopped. isRecording=$isRecording, isPaused=$isPaused")
        }
    }
    
    private suspend fun collectMetadataEntry(data: MetadataCollectionData) {
        currentSessionId?.let { sessionId ->
            try {
                val currentTime = System.currentTimeMillis()
                val deviceInfo = getDeviceInfo()
                
                // Apply GoPro time synchronization
                val syncOffset = goProManager.getCurrentSyncOffset() ?: 0L
                val synchronizedTime = currentTime + syncOffset
                
                val dateFormat = SimpleDateFormat("yyyy:MM:dd HH:mm:ss.SSS'Z'", Locale.US)
                dateFormat.timeZone = TimeZone.getTimeZone("UTC")
                
                val entry = MetadataEntry(
                    sessionId = sessionId,
                    timestamp = synchronizedTime,
                    createDate = dateFormat.format(Date(synchronizedTime)),
                    deviceMake = deviceInfo.first,
                    deviceModel = deviceInfo.second,
                    
                    // GPS data
                    gpsLatitude = formatLatitude(data.location.latitude),
                    gpsLongitude = formatLongitude(data.location.longitude),
                    gpsAltitude = data.location.altitude?.let { "$it m" },
                    gpsSpeed = data.location.speed,
                    gpsDirection = data.location.bearing,
                    gpsDateTime = dateFormat.format(Date(data.location.timestamp)),
                    gpsDOP = data.location.accuracy,
                    
                    latitude = data.location.latitude,
                    longitude = data.location.longitude,
                    altitude = data.location.altitude,
                    speed = data.location.speed,
                    accuracy = data.location.accuracy,
                    gpsTimestamp = data.location.timestamp,
                    
                    // Weather data
                    weatherTemperature = data.weather.temperature,
                    weatherTemperatureUnit = data.weather.temperatureUnit,
                    weatherWindSpeed = data.weather.windSpeed,
                    weatherWindSpeedUnit = data.weather.windSpeedUnit,
                    weatherWindDirection = data.weather.windDirection,
                    weatherCode = data.weather.weatherCode,
                    weatherFetchedAt = data.weather.fetchedAt,
                    
                    // Location data
                    locationRoad = data.address.road,
                    locationNeighborhood = data.address.neighborhood,
                    locationCity = data.address.city,
                    locationCounty = data.address.county,
                    locationState = data.address.state,
                    locationPostcode = data.address.postcode,
                    locationCountry = data.address.country,
                    locationFetchedAt = data.address.fetchedAt,
                    locationUpdateReason = data.address.updateReason,
                    
                    // GoPro data
                    goProFilename = null,  // Can't read filename from Hero 13
                    goProSyncOffset = syncOffset,
                    goProBattery = data.goPro.batteryLevel,
                    goProRecording = null,  // Can't reliably read recording state from Hero 13
                    goProTimestamp = currentTime
                )
                
                repository.insertMetadata(entry)
                frameCount++
                
                // Save frame count to SharedPreferences for UI (every 10 frames to reduce I/O)
                if (frameCount % 10 == 0) {
                    saveCurrentFrameCount(frameCount)
                    Log.d(TAG, "Collected frame $frameCount at ${System.currentTimeMillis()}")
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error collecting metadata entry", e)
            }
        }
    }
    
    private fun formatLatitude(lat: Double): String {
        if (lat == 0.0) return ""
        val degrees = Math.abs(lat).toInt()
        val minutes = ((Math.abs(lat) - degrees) * 60).toInt()
        val seconds = ((Math.abs(lat) - degrees) * 60 - minutes) * 60
        val direction = if (lat >= 0) "N" else "S"
        return "$degrees deg $minutes' ${"%.2f".format(seconds)}\" $direction"
    }
    
    private fun formatLongitude(lon: Double): String {
        if (lon == 0.0) return ""
        val degrees = Math.abs(lon).toInt()
        val minutes = ((Math.abs(lon) - degrees) * 60).toInt()
        val seconds = ((Math.abs(lon) - degrees) * 60 - minutes) * 60
        val direction = if (lon >= 0) "E" else "W"
        return "$degrees deg $minutes' ${"%.2f".format(seconds)}\" $direction"
    }
    
    private fun getDeviceInfo(): Pair<String, String> {
        return Pair(android.os.Build.MANUFACTURER, android.os.Build.MODEL)
    }
    
    private fun updateNotification(content: String) {
        val notification = createNotification(content)
        startForeground(NOTIFICATION_ID, notification)
    }
    
    private fun createNotification(content: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("TrailSync")
            .setContentText(content)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setSilent(true)
            .build()
    }
    
    private fun updateDetailedNotification() {
        if (!isRecording) {
            val notification = createNotification("Not recording")
            startForeground(NOTIFICATION_ID, notification)
            return
        }
        
        val duration = formatDuration(frameCount)
        val status = if (isPaused) "PAUSED" else "RECORDING"
        val contentText = "$status • $frameCount frames • $duration"
        
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(sessionName)
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setShowWhen(false)
            .setSilent(true)
        
        // Add action buttons
        if (isPaused) {
            // Add Resume button
            val resumeIntent = Intent(this, TrailSyncService::class.java).apply {
                action = ACTION_NOTIFICATION_RESUME
            }
            val resumePendingIntent = PendingIntent.getService(
                this, 1, resumeIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            notificationBuilder.addAction(
                android.R.drawable.ic_media_play,
                "Resume",
                resumePendingIntent
            )
        } else {
            // Add Pause button
            val pauseIntent = Intent(this, TrailSyncService::class.java).apply {
                action = ACTION_NOTIFICATION_PAUSE
            }
            val pausePendingIntent = PendingIntent.getService(
                this, 2, pauseIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            notificationBuilder.addAction(
                android.R.drawable.ic_media_pause,
                "Pause",
                pausePendingIntent
            )
        }
        
        // Add Stop button
        val stopIntent = Intent(this, TrailSyncService::class.java).apply {
            action = ACTION_NOTIFICATION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 3, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        notificationBuilder.addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Stop",
            stopPendingIntent
        )
        
        val notification = notificationBuilder.build()
        startForeground(NOTIFICATION_ID, notification)
    }
    
    private fun startNotificationUpdates() {
        notificationUpdateJob?.cancel()
        notificationUpdateJob = serviceScope.launch {
            while (isRecording) {
                updateDetailedNotification()
                delay(500) // Update every 500ms for smoother notification updates
            }
        }
    }
    
    private fun formatDuration(frames: Int): String {
        val totalSeconds = frames / 10
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%d:%02d", minutes, seconds)
        }
    }
    
    private fun saveCurrentSessionId(sessionId: String?) {
        val prefs = getSharedPreferences("trailsync_service", Context.MODE_PRIVATE)
        prefs.edit().putString("current_session_id", sessionId).apply()
        Log.d(TAG, "Saved current session ID: $sessionId")
    }
    
    private fun saveCurrentFrameCount(count: Int) {
        val prefs = getSharedPreferences("trailsync_service", Context.MODE_PRIVATE)
        prefs.edit().putInt("current_frame_count", count).apply()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "TrailSync service destroyed")
        
        serviceScope.cancel()
        sensorManager.stopSensorCollection()
        goProManager.disconnect()
        
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
    }
    
    private data class MetadataCollectionData(
        val location: LocationData,
        val goPro: com.monteslu.trailsync.gopro.GoProConnectionState,
        val weather: com.monteslu.trailsync.weather.WeatherData,
        val address: com.monteslu.trailsync.location.LocationData
    )
}