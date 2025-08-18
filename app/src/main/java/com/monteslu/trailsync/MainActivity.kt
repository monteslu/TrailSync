package com.monteslu.trailsync

import android.Manifest
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.monteslu.trailsync.service.TrailSyncService
import com.monteslu.trailsync.ui.MainScreen
import com.monteslu.trailsync.ui.MainViewModel
import com.monteslu.trailsync.ui.theme.TrailSyncTheme

class MainActivity : ComponentActivity() {
    
    private val viewModel: MainViewModel by viewModels()
    
    private val serviceStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            android.util.Log.d("MainActivity", "Received broadcast: ${intent?.action}")
            when (intent?.action) {
                "com.monteslu.trailsync.ACTION_PAUSED" -> {
                    android.util.Log.d("MainActivity", "Calling viewModel.onPauseRecording()")
                    viewModel.onPauseRecording()
                }
                "com.monteslu.trailsync.ACTION_RESUMED" -> {
                    android.util.Log.d("MainActivity", "Calling viewModel.onResumeRecording()")
                    viewModel.onResumeRecording()
                }
                "com.monteslu.trailsync.ACTION_STOPPED" -> {
                    android.util.Log.d("MainActivity", "Calling viewModel.onCloseSession()")
                    viewModel.onCloseSession()
                }
            }
        }
    }
    
    private val requiredPermissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.BLUETOOTH,
        Manifest.permission.BLUETOOTH_ADMIN,
        Manifest.permission.BLUETOOTH_CONNECT,
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.ACCESS_WIFI_STATE,
        Manifest.permission.CHANGE_WIFI_STATE,
        Manifest.permission.INTERNET,
        Manifest.permission.ACCESS_NETWORK_STATE,
        Manifest.permission.WAKE_LOCK,
        Manifest.permission.FOREGROUND_SERVICE,
        Manifest.permission.POST_NOTIFICATIONS
    )
    
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.all { it.value }
        if (allGranted) {
            viewModel.onPermissionsGranted()
        } else {
            viewModel.onPermissionsDenied()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Allow the app to be shown on lock screen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        
        checkAndRequestPermissions()
        
        // Register broadcast receiver for service state changes
        val filter = IntentFilter().apply {
            addAction("com.monteslu.trailsync.ACTION_PAUSED")
            addAction("com.monteslu.trailsync.ACTION_RESUMED")
            addAction("com.monteslu.trailsync.ACTION_STOPPED")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(serviceStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(serviceStateReceiver, filter)
        }
        
        setContent {
            TrailSyncTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        viewModel = viewModel,
                        onCreateSession = { sessionName ->
                            createSessionService(sessionName)
                        },
                        onStartRecording = { sessionName ->
                            startRecordingService(sessionName)
                        },
                        onLoadSession = { session ->
                            loadSessionService(session.sessionId, session.sessionName)
                        },
                        onStartLoadedSession = {
                            startLoadedSessionService()
                        },
                        onStartRecordingWithCurrentSession = {
                            startRecordingWithCurrentSessionService()
                        },
                        onStopRecording = {
                            stopRecordingService()
                        },
                        onPauseRecording = {
                            pauseRecordingService()
                        },
                        onResumeRecording = {
                            resumeRecordingService()
                        },
                        onCloseSession = {
                            closeSessionService()
                        }
                    )
                }
            }
        }
    }
    
    private fun checkAndRequestPermissions() {
        val missingPermissions = requiredPermissions.filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }
        
        if (missingPermissions.isNotEmpty()) {
            permissionLauncher.launch(missingPermissions.toTypedArray())
        } else {
            viewModel.onPermissionsGranted()
        }
    }
    
    private fun startRecordingService(sessionName: String) {
        val intent = Intent(this, TrailSyncService::class.java).apply {
            action = TrailSyncService.ACTION_START_RECORDING
            putExtra(TrailSyncService.EXTRA_SESSION_NAME, sessionName)
        }
        startForegroundService(intent)
    }
    
    private fun stopRecordingService() {
        val intent = Intent(this, TrailSyncService::class.java).apply {
            action = TrailSyncService.ACTION_STOP_RECORDING
        }
        startService(intent)
    }
    
    private fun pauseRecordingService() {
        val intent = Intent(this, TrailSyncService::class.java).apply {
            action = TrailSyncService.ACTION_PAUSE_RECORDING
        }
        startService(intent)
    }
    
    private fun resumeRecordingService() {
        val intent = Intent(this, TrailSyncService::class.java).apply {
            action = TrailSyncService.ACTION_RESUME_RECORDING
        }
        startService(intent)
    }
    
    private fun loadSessionService(sessionId: String, sessionName: String) {
        val intent = Intent(this, TrailSyncService::class.java).apply {
            action = TrailSyncService.ACTION_LOAD_SESSION
            putExtra(TrailSyncService.EXTRA_SESSION_ID, sessionId)
            putExtra(TrailSyncService.EXTRA_SESSION_NAME, sessionName)
        }
        startForegroundService(intent)
    }
    
    private fun startLoadedSessionService() {
        val intent = Intent(this, TrailSyncService::class.java).apply {
            action = TrailSyncService.ACTION_START_LOADED_SESSION
        }
        startService(intent)
    }
    
    private fun createSessionService(sessionName: String) {
        val intent = Intent(this, TrailSyncService::class.java).apply {
            action = TrailSyncService.ACTION_CREATE_SESSION
            putExtra(TrailSyncService.EXTRA_SESSION_NAME, sessionName)
        }
        startForegroundService(intent)
    }
    
    private fun startRecordingWithCurrentSessionService() {
        val intent = Intent(this, TrailSyncService::class.java).apply {
            action = TrailSyncService.ACTION_START_CURRENT_SESSION
        }
        startService(intent)
    }
    
    private fun closeSessionService() {
        val intent = Intent(this, TrailSyncService::class.java).apply {
            action = TrailSyncService.ACTION_CLOSE_SESSION
        }
        startService(intent)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(serviceStateReceiver)
    }
}