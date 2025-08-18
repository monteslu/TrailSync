package com.monteslu.trailsync.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monteslu.trailsync.data.Session

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onCreateSession: (String) -> Unit,
    onStartRecording: (String) -> Unit,
    onLoadSession: (Session) -> Unit,
    onStartLoadedSession: () -> Unit,
    onStartRecordingWithCurrentSession: () -> Unit,
    onStopRecording: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onCloseSession: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val sessions by viewModel.sessions.collectAsState()
    val sessionFrameCounts by viewModel.sessionFrameCounts.collectAsState()
    
    var sessionNameInput by remember { mutableStateOf("") }
    var showSessionDialog by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    
    // Generate suggested session name when dialog opens
    LaunchedEffect(showSessionDialog) {
        if (showSessionDialog && sessionNameInput.isEmpty()) {
            val suggestedName = generateSessionName(uiState.addressData.city)
            sessionNameInput = suggestedName
        }
    }
    
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                SessionsDrawerContent(
                    sessions = sessions,
                    sessionFrameCounts = sessionFrameCounts,
                    viewModel = viewModel,
                    uiState = uiState,
                    onLoadSession = onLoadSession,
                    onCloseDrawer = { scope.launch { drawerState.close() } },
                    onShowSettings = { showSettings = true }
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("TrailSync") },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
        
        // Error message
        uiState.errorMessage?.let { error ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.clearError() }) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss")
                    }
                }
            }
        }
        
        // Export progress/message
        if (uiState.isExporting || uiState.exportMessage != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (uiState.isExporting) 
                        MaterialTheme.colorScheme.primaryContainer 
                    else 
                        MaterialTheme.colorScheme.secondaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Success",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.exportMessage ?: "Exporting...",
                            color = if (uiState.isExporting) 
                                MaterialTheme.colorScheme.onPrimaryContainer 
                            else 
                                MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    
                    uiState.exportProgress?.let { progress ->
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = progress,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        
        if (uiState.hasPermissions) {
            // GoPro Connection Status
            GoProStatusCard(uiState = uiState, onConnect = { viewModel.connectToGoPro() })
            
            // Sensor Data Display - hide when sessions are shown
            if (!uiState.showSessions) {
                SensorDataCard(uiState = uiState)
            }
            
            // Recording Controls
            RecordingControlsCard(
                uiState = uiState,
                onCreateSession = { 
                    showSessionDialog = true
                },
                onStartRecordingWithCurrentSession = {
                    if (uiState.isLoadedSession && uiState.currentSessionId != null) {
                        // Start recording with loaded session
                        onStartLoadedSession()
                        viewModel.onStartLoadedSession()
                    } else {
                        // Start recording with current created session
                        onStartRecordingWithCurrentSession()
                        viewModel.onStartRecordingWithCurrentSession()
                    }
                },
                onStopRecording = {
                    viewModel.onStopRecording()
                    onStopRecording()  // Also call the service
                },
                onPauseRecording = {
                    viewModel.onPauseRecording()
                    onPauseRecording()  // Also call the service
                },
                onResumeRecording = {
                    viewModel.onResumeRecording()
                    onResumeRecording()  // Also call the service
                },
                onCloseSession = {
                    viewModel.onCloseSession()
                    onCloseSession()
                }
            )
            
            // Sessions moved to hamburger menu
            
        } else {
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "Permissions",
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Permissions Required",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "TrailSync needs location, Bluetooth, and storage permissions to function.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        }
    }
    }
    
    // Session Name Dialog
    if (showSessionDialog) {
        AlertDialog(
            onDismissRequest = { showSessionDialog = false },
            title = { Text("Create New Session") },
            text = {
                OutlinedTextField(
                    value = sessionNameInput,
                    onValueChange = { sessionNameInput = it },
                    label = { Text("Session Name") },
                    placeholder = { Text("Auto-suggested name will appear here") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sessionName = sessionNameInput.ifBlank { 
                            generateSessionName(uiState.addressData.city)
                        }
                        viewModel.onCreateSession(sessionName)
                        onCreateSession(sessionName)
                        showSessionDialog = false
                        sessionNameInput = ""
                    }
                ) {
                    Text("Create Session")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSessionDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
    
    // Settings Screen Overlay
    if (showSettings) {
        SettingsScreen(
            onDismiss = { showSettings = false }
        )
    }
}

@Composable
fun SessionsDrawerContent(
    sessions: List<Session>,
    sessionFrameCounts: Map<String, Int>,
    viewModel: MainViewModel,
    uiState: MainUiState,
    onLoadSession: (Session) -> Unit,
    onCloseDrawer: () -> Unit,
    onShowSettings: () -> Unit
) {
    var showSessions by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var sessionToDelete by remember { mutableStateOf<Session?>(null) }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header with close button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TrailSync",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onCloseDrawer) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Close menu",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        
        if (!showSessions) {
            // Main menu
            MenuOption(
                icon = Icons.Default.MoreVert,
                title = "Recent Sessions",
                subtitle = "${sessions.size} sessions",
                onClick = { showSessions = true }
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            MenuOption(
                icon = Icons.Default.Settings,
                title = "Settings",
                subtitle = "Units and preferences",
                onClick = {
                    onShowSettings()
                    onCloseDrawer()
                }
            )
        } else {
            // Sessions screen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showSessions = false }) {
                    Icon(
                        Icons.Default.Add, // Using Add as back arrow (will import proper back icon)
                        contentDescription = "Back",
                        modifier = Modifier.rotate(45f) // Rotate to make it look like back
                    )
                }
                Text(
                    text = "Recent Sessions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium
                )
            }
            
            if (sessions.isEmpty()) {
                Text(
                    text = "No sessions yet",
                    color = MaterialTheme.colorScheme.outline,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sessions.take(20)) { session ->
                        SessionItem(
                            session = session,
                            frameCount = sessionFrameCounts[session.sessionId] ?: 0,
                            isCurrentSession = uiState.currentSessionId == session.sessionId,
                            isExporting = uiState.isExporting,
                            onLoadSession = { selectedSession ->
                                onLoadSession(selectedSession)
                                viewModel.loadSession(selectedSession)
                                onCloseDrawer()
                            },
                            onExportSession = { 
                                viewModel.exportSession(it)
                                onCloseDrawer()
                            },
                            onDeleteSession = { session ->
                                sessionToDelete = session
                                showDeleteDialog = true
                            }
                        )
                    }
                }
            }
        }
    }
    
    // Delete Confirmation Dialog
    if (showDeleteDialog && sessionToDelete != null) {
        AlertDialog(
            onDismissRequest = { 
                showDeleteDialog = false
                sessionToDelete = null
            },
            title = { Text("Delete Session") },
            text = {
                Text("Are you sure you want to delete \"${sessionToDelete!!.sessionName}\"?\n\nThis will permanently remove the session and all its recorded data.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        sessionToDelete?.let { viewModel.deleteSession(it) }
                        showDeleteDialog = false
                        sessionToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { 
                        showDeleteDialog = false
                        sessionToDelete = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun GoProStatusCard(
    uiState: MainUiState,
    onConnect: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            when {
                uiState.goProConnectionState.isConnected -> {
                    Column {
                        // Header: GoPro Status <status>
                        Text(
                            "GoPro Connected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        // Second line: Connected <device name> <battery %>
                        Row {
                            Text("Connected", color = MaterialTheme.colorScheme.primary)
                            uiState.goProConnectionState.deviceName?.let { name ->
                                Text(" $name")
                            }
                            uiState.goProConnectionState.batteryLevel?.let { battery ->
                                Text(" $battery%")
                            }
                        }
                    }
                }
                uiState.goProConnectionState.isConnecting -> {
                    Row {
                        Text(
                            "GoPro Status: Connecting...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
                uiState.goProConnectionState.isScanning -> {
                    Row {
                        Text(
                            "GoPro Status: Scanning...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
                else -> {
                    Row {
                        Text(
                            "GoPro Status: Not Connected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Button(onClick = onConnect) {
                            Text("Connect")
                        }
                    }
                }
            }
            
            // Warning indicators (only when connected)
            if (uiState.goProConnectionState.isConnected) {
                uiState.goProConnectionState.tooCold?.let { cold ->
                    if (cold) {
                        Text("⚠️ Too Cold", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun SensorDataCard(uiState: MainUiState) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("trailsync_settings", Context.MODE_PRIVATE)
    val useImperial = prefs.getBoolean("use_imperial", true)
    
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Column {
                // First line: globe emoji <lat> <lon> <uncertainty distance>
                if (uiState.locationData.latitude != 0.0) {
                    Row {
                        Text("🌍 ", fontSize = 12.sp)
                        Text("${String.format("%.6f", uiState.locationData.latitude)} ", fontSize = 12.sp)
                        Text("${String.format("%.6f", uiState.locationData.longitude)}", fontSize = 12.sp)
                        uiState.locationData.accuracy?.let { acc ->
                            if (useImperial) {
                                Text(" ±${String.format("%.1f", acc * 3.28084)}ft", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                            } else {
                                Text(" ±${String.format("%.1f", acc)}m", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                } else {
                    Text("🌍 No GPS signal", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
                
                // Second line: Speed
                Row {
                    uiState.locationData.speed?.let { speed ->
                        if (useImperial) {
                            Text("${String.format("%.1f", speed * 2.237)} mph", fontSize = 12.sp)
                        } else {
                            Text("${String.format("%.1f", speed * 3.6)} km/h", fontSize = 12.sp)
                        }
                    } ?: run {
                        if (useImperial) {
                            Text("0.0 mph", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                        } else {
                            Text("0.0 km/h", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                    
                    // Add altitude on same line if available
                    uiState.locationData.altitude?.let { alt ->
                        Text(
                            if (useImperial) {
                                " • ${String.format("%.0f", alt * 3.28084)}ft"
                            } else {
                                " • ${String.format("%.0f", alt)}m"
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                
                // Third line: Frames <frame count> <calculated duration>
                Row {
                    Text("Frames: ", fontSize = 12.sp)
                    Text("${uiState.frameCount}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(" ${formatDuration(uiState.frameCount)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                }
                
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            Divider()
            Spacer(modifier = Modifier.height(8.dp))
            
            // Weather and Wind on one line
            if (uiState.weatherData.temperature != null || uiState.weatherData.windSpeed != null) {
                Row {
                    if (uiState.weatherData.temperature != null) {
                        if (useImperial) {
                            val fahrenheit = uiState.weatherData.temperature * 9/5 + 32
                            Text("${fahrenheit.toInt()}°F", fontSize = 12.sp)
                        } else {
                            Text("${uiState.weatherData.temperature.toInt()}°C", fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    
                    if (uiState.weatherData.windSpeed != null) {
                        if (useImperial) {
                            val mph = uiState.weatherData.windSpeed * 0.621371
                            Text("${String.format("%.1f", mph)} mph", fontSize = 12.sp)
                        } else {
                            Text("${String.format("%.1f", uiState.weatherData.windSpeed)} km/h", fontSize = 12.sp)
                        }
                        uiState.weatherData.windDirection?.let { dir ->
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(getWindDirection(dir.toInt()), fontSize = 12.sp)
                        }
                    }
                }
            }
            
            // Location on next line
            val locationParts = buildList {
                uiState.addressData.road?.let { if (it.isNotEmpty()) add(it) }
                uiState.addressData.neighborhood?.let { if (it.isNotEmpty()) add(it) }
                uiState.addressData.city?.let { if (it.isNotEmpty()) add(it) }
                uiState.addressData.state?.let { if (it.isNotEmpty()) add(it) }
            }
            
            if (locationParts.isNotEmpty()) {
                Text(locationParts.joinToString(", "), fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun RecordingControlsCard(
    uiState: MainUiState,
    onCreateSession: () -> Unit,
    onStartRecordingWithCurrentSession: () -> Unit,
    onStopRecording: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onCloseSession: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            
            when {
                // No session created - show "Create Session" button
                !uiState.hasActiveSession -> {
                    Button(
                        onClick = onCreateSession,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create Session")
                    }
                }
                
                // Session created but not recording - show session info and Start button
                uiState.hasActiveSession && !uiState.isRecording && !uiState.isPaused -> {
                    uiState.currentSessionName?.let { name ->
                        val sessionText = if (uiState.isLoadedSession) {
                            "Loaded: $name"
                        } else {
                            "Created: $name"
                        }
                        Text(
                            text = sessionText,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onStartRecordingWithCurrentSession,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Start")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Start")
                        }
                        
                        Button(
                            onClick = onCloseSession,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Close")
                        }
                    }
                }
                
                // Currently recording - show recording info and Pause/Close buttons
                uiState.isRecording -> {
                    uiState.currentSessionName?.let { name ->
                        Text(
                            text = name,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Recording",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onStopRecording,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Pause")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pause")
                        }
                        
                        Button(
                            onClick = onCloseSession,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Close")
                        }
                    }
                }
                
                // Session paused - show paused info and Resume/Close buttons
                uiState.isPaused -> {
                    uiState.currentSessionName?.let { name ->
                        Text(
                            text = name,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Paused",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onResumeRecording,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Resume")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Resume")
                        }
                        
                        Button(
                            onClick = onCloseSession,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}

// SessionsCard moved to hamburger menu drawer

@Composable
fun SessionItem(
    session: Session,
    frameCount: Int,
    isCurrentSession: Boolean = false,
    isExporting: Boolean = false,
    onLoadSession: (Session) -> Unit,
    onExportSession: (Session) -> Unit,
    onDeleteSession: (Session) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (isCurrentSession) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "Session",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = session.sessionName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (isCurrentSession) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ACTIVE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = formatTimestamp(session.startTime),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = "$frameCount frames",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (session.endTime != null) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Completed",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "In Progress",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onLoadSession(session) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📁", fontSize = 14.sp)
                        Text("Load", fontSize = 10.sp)
                    }
                }
                Button(
                    onClick = { onExportSession(session) },
                    enabled = !isExporting,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.dp
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("📤", fontSize = 14.sp)
                            Text("Export", fontSize = 10.sp)
                        }
                    }
                }
                Button(
                    onClick = { onDeleteSession(session) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🗑️", fontSize = 14.sp)
                        Text("Del", fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

private fun formatTimestamp(timestamp: Long): String {
    val date = java.util.Date(timestamp)
    val format = java.text.SimpleDateFormat("MMM dd, HH:mm", java.util.Locale.getDefault())
    return format.format(date)
}

private fun getWeatherDescription(code: Int): String {
    return when (code) {
        0 -> "Clear sky"
        1, 2, 3 -> "Partly cloudy"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing rain"
        71, 73, 75 -> "Snow"
        77 -> "Snow grains"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm with hail"
        else -> "Unknown"
    }
}

private fun getWindDirection(degrees: Int): String {
    val normalized = ((degrees % 360) + 360) % 360
    return when {
        normalized < 22.5 || normalized >= 337.5 -> "N"
        normalized < 67.5 -> "NE"
        normalized < 112.5 -> "E"
        normalized < 157.5 -> "SE"
        normalized < 202.5 -> "S"
        normalized < 247.5 -> "SW"
        normalized < 292.5 -> "W"
        else -> "NW"
    }
}

private fun formatDuration(frameCount: Int): String {
    // Calculate duration from frame count at 10Hz (10 frames per second)
    val totalSeconds = frameCount / 10
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

private fun generateSessionName(city: String?): String {
    val dateFormat = java.text.SimpleDateFormat("dd-MM-yyyy_HH:mm", java.util.Locale.getDefault())
    val timestamp = dateFormat.format(java.util.Date())
    
    return if (!city.isNullOrBlank()) {
        // Clean up city name (remove spaces, special characters)
        val cleanCity = city.replace(Regex("[^A-Za-z0-9]"), "_")
        "${cleanCity}_${timestamp}"
    } else {
        "Trail_Ride_${timestamp}"
    }
}

@Composable
fun SettingsScreen(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("trailsync_settings", Context.MODE_PRIVATE)
    var useImperial by remember { mutableStateOf(prefs.getBoolean("use_imperial", true)) }
    
    // Full screen overlay
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() }
    ) {
        Card(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(32.dp)
                .fillMaxWidth(0.85f)
                .clickable { /* Prevent dismissing when clicking card */ },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close settings"
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Units Setting
                Text(
                    text = "Units",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Imperial/Metric Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (useImperial) "Imperial" else "Metric",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = if (useImperial) "Miles, mph, °F" else "Kilometers, km/h, °C",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                    
                    Switch(
                        checked = useImperial,
                        onCheckedChange = { newValue ->
                            useImperial = newValue
                            // Save to SharedPreferences
                            prefs.edit().putBoolean("use_imperial", newValue).apply()
                        }
                    )
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Done button
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
fun MenuOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 16.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        Icon(
            Icons.Default.Add,
            contentDescription = "Navigate",
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier
                .size(16.dp)
                .rotate(-90f)
        )
    }
}
