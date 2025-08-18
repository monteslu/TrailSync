package com.monteslu.trailsync.gopro

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.*

class GoProManager(private val context: Context) {
    private val TAG = "GoProManager"
    
    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothManager.adapter
    }
    
    private var bluetoothGatt: BluetoothGatt? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    // For sequential notification setup
    private var pendingNotificationSetup = mutableListOf<() -> Unit>()
    
    private val _connectionState = MutableStateFlow(GoProConnectionState())
    val connectionState: StateFlow<GoProConnectionState> = _connectionState
    
    private var statusUpdateJob: Job? = null
    
    companion object {
        private const val STATUS_UPDATE_INTERVAL = 2000L // 2 seconds - reduced to avoid command interference
        private const val EXTENDED_STATUS_INTERVAL = 5000L // 5 seconds - extended status updates
        
        // Standard BLE Services (work on all devices including Hero 13)
        private const val BLE_BATTERY_SERVICE_UUID = "0000180f-0000-1000-8000-00805f9b34fb"
        private const val BLE_BATTERY_LEVEL_UUID = "00002a19-0000-1000-8000-00805f9b34fb"
        
        // GoPro BLE UUIDs for Hero 9+ (official Open GoPro API)
        private const val GOPRO_SERVICE_UUID = "0000fea6-0000-1000-8000-00805f9b34fb"
        private const val GOPRO_COMMAND_REQ_UUID = "b5f90072-aa8d-11e3-9046-0002a5d5c51b"  // GP-0072
        private const val GOPRO_COMMAND_RSP_UUID = "b5f90073-aa8d-11e3-9046-0002a5d5c51b"  // GP-0073
        private const val GOPRO_QUERY_REQ_UUID = "b5f90076-aa8d-11e3-9046-0002a5d5c51b"    // GP-0076
        private const val GOPRO_QUERY_RSP_UUID = "b5f90077-aa8d-11e3-9046-0002a5d5c51b"    // GP-0077
        
        // GoPro Commands (Open GoPro BLE API - Hero 13 format)
        private val CMD_SET_VIDEO_MODE = byteArrayOf(0x03, 0x02, 0x01, 0x00)  // Set Setting, Mode ID 2, Length 1, Value 0 (Video mode)
        
        // Multiple command formats to try for Hero 13 recording
        private val CMD_START_RECORDING = byteArrayOf(0x03, 0x03, 0x01, 0x01)  // Set Setting, Setting ID 3 (Recording), Length 1, Value 1 (Start)
        private val CMD_STOP_RECORDING = byteArrayOf(0x03, 0x03, 0x01, 0x00)   // Set Setting, Setting ID 3 (Recording), Length 1, Value 0 (Stop)
        
        // Alternative command formats for Hero 13 (if above doesn't work)
        private val CMD_START_RECORDING_ALT1 = byteArrayOf(0x01, 0x01, 0x01)    // Simple command format
        private val CMD_STOP_RECORDING_ALT1 = byteArrayOf(0x01, 0x01, 0x00)
        private val CMD_START_RECORDING_ALT2 = byteArrayOf(0x03, 0x01, 0x01, 0x01)  // Setting ID 1 (Shutter)
        private val CMD_STOP_RECORDING_ALT2 = byteArrayOf(0x03, 0x01, 0x01, 0x00)
        
        // Additional stop command formats for Hero 13
        private val CMD_STOP_RECORDING_ALT3 = byteArrayOf(0x02, 0x01, 0x00)         // Command type 2
        private val CMD_STOP_RECORDING_ALT4 = byteArrayOf(0x01, 0x02, 0x00)         // Different length
        private val CMD_STOP_RECORDING_ALT5 = byteArrayOf(0x03, 0x02, 0x01, 0x01)   // Set video mode to stop
        private val CMD_STOP_RECORDING_ALT6 = byteArrayOf(0x01, 0x01, 0x02)         // Value 2 instead of 0
        
        // GoPro Status Query IDs (Open GoPro BLE API)
        private const val STATUS_BATTERY_PERCENTAGE = 70  // Internal battery level as percentage
        private const val STATUS_ENCODING = 10            // Is the system currently encoding?
        private const val STATUS_BUSY = 8                 // Is the camera busy?
        private const val STATUS_TURBO_TRANSFER = 27      // Turbo transfer mode
        private const val STATUS_SHUTTER = 1              // Shutter status (might indicate recording)
        private const val STATUS_VIDEO_DURATION = 13      // Video duration in seconds (while recording)
        private const val STATUS_REMAINING_TIME = 35      // Remaining video recording time
        private const val STATUS_SD_SPACE = 54            // Remaining SD card space in KB
        private const val STATUS_TOO_COLD = 85            // Is camera too cold to record?
        private const val STATUS_SYSTEM_READY = 82        // System ready to accept commands?
        
        // Hero 13 Status Query Commands - correct format for rewritten BLE stack
        private val QUERY_ALL_STATUS = byteArrayOf(
            0x13 // Query ID 0x13 with no status IDs = query all statuses
        )
        
        private val QUERY_ESSENTIAL_STATUS = byteArrayOf(
            0x13, // Query ID 0x13 (status query)
            STATUS_BATTERY_PERCENTAGE.toByte(),    // Battery level
            STATUS_ENCODING.toByte(),              // Is encoding (recording)
            STATUS_SYSTEM_READY.toByte()           // System ready
        )
        
        private val QUERY_BATTERY_ONLY = byteArrayOf(
            0x13, // Query ID 0x13 (status query)
            STATUS_BATTERY_PERCENTAGE.toByte()     // Battery level only
        )
        
        // Try different status IDs to find one that indicates recording
        private val QUERY_SHUTTER_STATUS = byteArrayOf(
            0x13, // Query ID 0x13
            STATUS_SHUTTER.toByte()                // Status ID for shutter
        )
        
        private val QUERY_BUSY_STATUS = byteArrayOf(
            0x13, // Query ID 0x13
            STATUS_BUSY.toByte()                   // Status ID for busy
        )
        
        private val QUERY_ENCODING_STATUS = byteArrayOf(
            0x13, // Query ID 0x13
            STATUS_ENCODING.toByte()               // Status ID for encoding
        )
        
        // Extended status - Hero 13 correct format
        private val QUERY_EXTENDED_STATUS = byteArrayOf(
            0x13, // Query ID 0x13
            STATUS_VIDEO_DURATION.toByte()         // Status ID for recording duration
        )
    }
    
    fun startScanning() {
        Log.d(TAG, "Starting GoPro scan")
        
        // Check permissions first
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "BLUETOOTH_SCAN permission not granted")
            _connectionState.value = _connectionState.value.copy(
                isConnected = false,
                errorMessage = "Bluetooth permission required"
            )
            return
        }
        
        bluetoothAdapter?.let { adapter ->
            if (!adapter.isEnabled) {
                Log.e(TAG, "Bluetooth is not enabled")
                _connectionState.value = _connectionState.value.copy(
                    isConnected = false,
                    errorMessage = "Please enable Bluetooth"
                )
                return
            }
            
            val scanner = adapter.bluetoothLeScanner
            if (scanner == null) {
                Log.e(TAG, "BluetoothLeScanner is null")
                return
            }
            
            // Set scanning status
            _connectionState.value = _connectionState.value.copy(
                isScanning = true,
                errorMessage = null
            )
            
            try {
                // Use scan settings for better results
                val scanSettings = ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build()
                
                Log.d(TAG, "Starting BLE scan...")
                scanner.startScan(null, scanSettings, scanCallback)
                
                // Stop scanning after 10 seconds if nothing found
                scope.launch {
                    delay(10000)
                    if (_connectionState.value.isScanning && !_connectionState.value.isConnected) {
                        Log.d(TAG, "Scan timeout, stopping scan")
                        stopScanning()
                        _connectionState.value = _connectionState.value.copy(
                            isScanning = false,
                            errorMessage = "No GoPro found. Make sure GoPro is powered on and in pairing mode."
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start scan", e)
                _connectionState.value = _connectionState.value.copy(
                    isScanning = false,
                    errorMessage = "Failed to start Bluetooth scan: ${e.message}"
                )
            }
        } ?: run {
            Log.e(TAG, "BluetoothAdapter is null")
            _connectionState.value = _connectionState.value.copy(
                isConnected = false,
                errorMessage = "Bluetooth not available on this device"
            )
        }
    }
    
    fun stopScanning() {
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
                bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
                _connectionState.value = _connectionState.value.copy(isScanning = false)
                Log.d(TAG, "Stopped BLE scan")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping scan", e)
        }
    }
    
    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            try {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    Log.e(TAG, "BLUETOOTH_CONNECT permission not granted")
                    return
                }
                
                val device = result.device
                val deviceName = device.name
                
                Log.d(TAG, "Found BLE device: $deviceName (${device.address})")
                
                // Check for GoPro devices - they might show as "GoPro XXXX" or start with "GP"
                if (deviceName != null && (deviceName.contains("GoPro", ignoreCase = true) || deviceName.startsWith("GP"))) {
                    Log.d(TAG, "Found GoPro device: $deviceName")
                    stopScanning()
                    connectToDevice(device)
                }
            } catch (e: SecurityException) {
                Log.e(TAG, "Security exception in scan callback", e)
            }
        }
        
        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE scan failed with error: $errorCode")
        }
    }
    
    private fun connectToDevice(device: BluetoothDevice) {
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                Log.e(TAG, "BLUETOOTH_CONNECT permission not granted")
                return
            }
            
            Log.d(TAG, "Attempting to connect to ${device.name}")
            _connectionState.value = _connectionState.value.copy(
                isScanning = false,
                isConnecting = true,
                deviceName = device.name
            )
            
            bluetoothGatt = device.connectGatt(context, false, gattCallback)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to connect to device", e)
            _connectionState.value = _connectionState.value.copy(
                isConnecting = false,
                errorMessage = "Failed to connect: ${e.message}"
            )
        }
    }
    
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothGatt.STATE_CONNECTED -> {
                    Log.d(TAG, "Connected to GoPro via Bluetooth")
                    gatt.discoverServices()
                }
                BluetoothGatt.STATE_DISCONNECTED -> {
                    Log.d(TAG, "Disconnected from GoPro")
                    _connectionState.value = _connectionState.value.copy(isConnected = false)
                    stopStatusUpdates()
                }
            }
        }
        
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "Services discovered, GoPro connected via BLE")
                
                // Log available services for debugging
                gatt.services.forEach { service ->
                    Log.d(TAG, "Available service: ${service.uuid}")
                    service.characteristics.forEach { char ->
                        Log.d(TAG, "  Characteristic: ${char.uuid} (properties: ${char.properties})")
                    }
                }
                
                // Enable notifications for command responses
                enableNotifications(gatt)
                
                val currentTime = System.currentTimeMillis()
                
                _connectionState.value = _connectionState.value.copy(
                    isConnected = true,
                    isConnecting = false,
                    deviceName = gatt.device.name ?: "Unknown GoPro",
                    syncOffset = 0L, // BLE-only connection
                    lastSyncTime = currentTime
                )
                
                // Start status updates
                startStatusUpdates()
                
                // Immediately query status on connection to sync initial state
                scope.launch {
                    delay(500) // Brief delay to ensure notifications are fully setup
                    updateEssentialStatus()
                    Log.d(TAG, "Initial status query sent on connection")
                }
                
                Log.d(TAG, "GoPro BLE-only connection established successfully")
            } else {
                Log.e(TAG, "Service discovery failed with status: $status")
                _connectionState.value = _connectionState.value.copy(
                    isConnecting = false,
                    errorMessage = "Failed to discover GoPro services"
                )
            }
        }
        
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: android.bluetooth.BluetoothGattCharacteristic) {
            when (characteristic.uuid.toString()) {
                GOPRO_COMMAND_RSP_UUID -> {
                    val response = characteristic.value
                    Log.d(TAG, "GoPro command response: ${response.contentToString()}")
                    // Parse response to determine if command was successful
                    if (response.isNotEmpty() && response[0] == 0x02.toByte()) {
                        Log.d(TAG, "GoPro command executed successfully")
                        // Hero 13 sends status responses on command channel - parse them
                        parseStatusResponse(response)
                    } else {
                        Log.w(TAG, "GoPro command may have failed: ${response.contentToString()}")
                    }
                }
                GOPRO_QUERY_RSP_UUID -> {
                    val response = characteristic.value
                    Log.d(TAG, "GoPro query response: ${response.contentToString()}")
                    parseStatusResponse(response)
                }
            }
        }
        
        override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: android.bluetooth.BluetoothGattCharacteristic, status: Int) {
            when (characteristic.uuid.toString()) {
                BLE_BATTERY_LEVEL_UUID -> {
                    if (status == BluetoothGatt.GATT_SUCCESS) {
                        val batteryLevel = characteristic.value?.get(0)?.toInt() ?: 0
                        Log.i(TAG, "✅ Standard BLE battery level: $batteryLevel%")
                        
                        // Update connection state with battery level
                        _connectionState.value = _connectionState.value.copy(
                            batteryLevel = batteryLevel
                        )
                    } else {
                        Log.w(TAG, "❌ Failed to read standard BLE battery, status: $status")
                    }
                }
            }
        }
        
        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: android.bluetooth.BluetoothGattDescriptor, status: Int) {
            Log.d(TAG, "Descriptor write completed for ${descriptor.uuid}, status: $status")
            if (status == BluetoothGatt.GATT_SUCCESS) {
                // Process next pending notification setup
                if (pendingNotificationSetup.isNotEmpty()) {
                    val nextSetup = pendingNotificationSetup.removeAt(0)
                    nextSetup.invoke()
                }
            }
        }
    }
    
    private fun parseStatusResponse(response: ByteArray) {
        try {
            if (response.size < 3) {
                Log.w(TAG, "Status response too short: ${response.contentToString()}")
                return
            }
            
            Log.d(TAG, "Parsing query response: ${response.contentToString()}")
            
            // Handle multi-packet responses by checking if this looks like a continuation packet
            val firstByte = response[0].toInt()
            if (firstByte < 0 || firstByte > 50) {
                Log.d(TAG, "Skipping continuation packet: ${response.contentToString()}")
                return
            }
            
            // Check if this is a Hero 13 simple response format: [command_response_id][status_id][value]
            if (response.size == 3 && response[0] == 2.toByte()) {
                val statusId = response[1].toInt() and 0xFF
                val value = response[2].toInt() and 0xFF
                
                Log.d(TAG, "Hero 13 simple response: statusId=$statusId, value=$value")
                
                when (statusId) {
                    STATUS_ENCODING -> {
                        val isRecording = value == 1
                        Log.i(TAG, "🎥 Hero 13 Encoding status: $isRecording (value=$value)")
                        _connectionState.value = _connectionState.value.copy(isRecording = isRecording)
                    }
                    STATUS_SHUTTER -> {
                        val shutterActive = value == 1
                        Log.i(TAG, "📷 Hero 13 Shutter status: $shutterActive (value=$value)")
                        // Use shutter status as backup for recording detection
                        if (_connectionState.value.isRecording == null) {
                            _connectionState.value = _connectionState.value.copy(isRecording = shutterActive)
                        }
                    }
                    STATUS_BATTERY_PERCENTAGE -> {
                        Log.i(TAG, "🔋 Hero 13 Battery status: $value%")
                        _connectionState.value = _connectionState.value.copy(batteryLevel = value)
                    }
                    else -> {
                        Log.d(TAG, "Hero 13 Unknown status ID $statusId = $value")
                    }
                }
                return
            }
            
            // Parse complex GoPro status response: [response_id][sub_id][status][id][length][value]...
            // Based on observed format: [8, 19, 0, 10, 1, 1, 70, 1, 46]
            val responseId = response[0].toInt() and 0xFF
            val subId = response[1].toInt() and 0xFF
            val status = response[2].toInt() and 0xFF
            
            if (status == 0x00) { // Success status
                var index = 3
                var batteryLevel: Int? = null
                var isRecording: Boolean? = null
                var videoDuration: Int? = null
                var remainingTime: Int? = null
                var sdSpaceKB: Int? = null
                var tooCold: Boolean? = null
                var systemReady: Boolean? = null
                
                while (index < response.size - 2) {
                    val statusId = response[index].toInt() and 0xFF
                    val length = response[index + 1].toInt() and 0xFF
                    
                    if (index + 2 + length > response.size) break
                    
                    when (statusId) {
                        STATUS_BATTERY_PERCENTAGE -> {
                            if (length == 1) {
                                batteryLevel = response[index + 2].toInt() and 0xFF
                                Log.d(TAG, "Battery level: $batteryLevel%")
                            }
                        }
                        STATUS_ENCODING -> {
                            if (length == 1) {
                                isRecording = response[index + 2].toInt() == 1
                                Log.d(TAG, "Encoding status: $isRecording")
                            }
                        }
                        STATUS_SHUTTER -> {
                            if (length == 1) {
                                val shutterValue = response[index + 2].toInt() and 0xFF
                                isRecording = shutterValue == 1
                                Log.d(TAG, "Shutter status: $shutterValue (recording: $isRecording)")
                            }
                        }
                        STATUS_BUSY -> {
                            if (length == 1) {
                                val busyValue = response[index + 2].toInt() and 0xFF
                                isRecording = busyValue == 1
                                Log.d(TAG, "Busy status: $busyValue (recording: $isRecording)")
                            }
                        }
                        STATUS_VIDEO_DURATION -> {
                            if (length == 4) {
                                videoDuration = ((response[index + 2].toInt() and 0xFF) shl 24) or
                                             ((response[index + 3].toInt() and 0xFF) shl 16) or
                                             ((response[index + 4].toInt() and 0xFF) shl 8) or
                                             (response[index + 5].toInt() and 0xFF)
                                Log.d(TAG, "Video duration: ${videoDuration}s")
                            }
                        }
                        STATUS_REMAINING_TIME -> {
                            if (length == 4) {
                                remainingTime = ((response[index + 2].toInt() and 0xFF) shl 24) or
                                              ((response[index + 3].toInt() and 0xFF) shl 16) or
                                              ((response[index + 4].toInt() and 0xFF) shl 8) or
                                              (response[index + 5].toInt() and 0xFF)
                                Log.d(TAG, "Remaining time: ${remainingTime}s")
                            }
                        }
                        STATUS_SD_SPACE -> {
                            if (length == 4) {
                                sdSpaceKB = ((response[index + 2].toInt() and 0xFF) shl 24) or
                                          ((response[index + 3].toInt() and 0xFF) shl 16) or
                                          ((response[index + 4].toInt() and 0xFF) shl 8) or
                                          (response[index + 5].toInt() and 0xFF)
                                Log.d(TAG, "SD space: ${sdSpaceKB}KB")
                            }
                        }
                        STATUS_TOO_COLD -> {
                            if (length == 1) {
                                tooCold = response[index + 2].toInt() == 1
                                Log.d(TAG, "Too cold: $tooCold")
                            }
                        }
                        STATUS_SYSTEM_READY -> {
                            if (length == 1) {
                                systemReady = response[index + 2].toInt() == 1
                                Log.d(TAG, "System ready: $systemReady")
                            }
                        }
                    }
                    
                    index += 2 + length
                }
                
                // Calculate estimated file size (GoPro typical bitrate: ~60 Mbps for 4K, ~35 Mbps for 1080p)
                // Using conservative estimate of 50 Mbps average
                val estimatedFileSizeMB = if (videoDuration != null && videoDuration > 0) {
                    (videoDuration * 50 * 1024 * 1024 / 8) / (1024 * 1024) // Convert bits to MB
                } else null
                
                // Update connection state with new values
                val currentState = _connectionState.value
                _connectionState.value = currentState.copy(
                    batteryLevel = batteryLevel,
                    isRecording = isRecording ?: currentState.isRecording,
                    videoDurationSeconds = videoDuration,
                    remainingTimeSeconds = remainingTime,
                    sdSpaceKB = sdSpaceKB,
                    tooCold = tooCold,
                    systemReady = systemReady,
                    estimatedFileSizeMB = estimatedFileSizeMB
                )
                
                Log.d(TAG, "Updated GoPro status - Battery: $batteryLevel%, Recording: $isRecording, Duration: ${videoDuration}s, Remaining: ${remainingTime}s, SD: ${sdSpaceKB}KB")
            } else {
                Log.w(TAG, "Query response status error: responseId=$responseId, subId=$subId, status=$status")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse status response", e)
        }
    }
    
    private fun enableNotifications(gatt: BluetoothGatt) {
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                Log.e(TAG, "BLUETOOTH_CONNECT permission not granted for notifications")
                return
            }
            
            val service = gatt.getService(java.util.UUID.fromString(GOPRO_SERVICE_UUID))
            if (service == null) {
                Log.e(TAG, "GoPro service not found for notifications")
                return
            }
            
            // Clear any pending setup
            pendingNotificationSetup.clear()
            
            // Setup command response notifications
            val responseCharacteristic = service.getCharacteristic(java.util.UUID.fromString(GOPRO_COMMAND_RSP_UUID))
            if (responseCharacteristic != null) {
                val success = gatt.setCharacteristicNotification(responseCharacteristic, true)
                Log.d(TAG, "Command response notifications enabled: $success")
                
                val descriptor = responseCharacteristic.getDescriptor(java.util.UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                if (descriptor != null) {
                    // Add query notification setup to pending list
                    val queryCharacteristic = service.getCharacteristic(java.util.UUID.fromString(GOPRO_QUERY_RSP_UUID))
                    if (queryCharacteristic != null) {
                        pendingNotificationSetup.add {
                            val querySuccess = gatt.setCharacteristicNotification(queryCharacteristic, true)
                            Log.d(TAG, "Query response notifications enabled: $querySuccess")
                            
                            val queryDescriptor = queryCharacteristic.getDescriptor(java.util.UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                            if (queryDescriptor != null) {
                                queryDescriptor.value = android.bluetooth.BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                val queryDescriptorWriteSuccess = gatt.writeDescriptor(queryDescriptor)
                                Log.d(TAG, "Query response notification descriptor write initiated: $queryDescriptorWriteSuccess")
                            } else {
                                Log.e(TAG, "Query response descriptor not found")
                            }
                        }
                    }
                    
                    // Start the sequence by writing the first descriptor
                    descriptor.value = android.bluetooth.BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    val descriptorWriteSuccess = gatt.writeDescriptor(descriptor)
                    Log.d(TAG, "Command response notification descriptor write initiated: $descriptorWriteSuccess")
                } else {
                    Log.e(TAG, "Command response descriptor not found")
                }
            } else {
                Log.e(TAG, "Command response characteristic not found")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enable notifications", e)
        }
    }
    
    private fun startStatusUpdates() {
        statusUpdateJob = scope.launch {
            var extendedUpdateCounter = 0
            while (isActive && _connectionState.value.isConnected) {
                try {
                    // Essential status every 0.5 seconds (battery, recording, duration)
                    updateEssentialStatus()
                    
                    // Extended status every 5 seconds (SD space, temperature, etc.)
                    extendedUpdateCounter++
                    if (extendedUpdateCounter >= (EXTENDED_STATUS_INTERVAL / STATUS_UPDATE_INTERVAL)) {
                        updateExtendedStatus()
                        extendedUpdateCounter = 0
                    }
                    
                    delay(STATUS_UPDATE_INTERVAL)
                } catch (e: Exception) {
                    Log.e(TAG, "Error updating GoPro status", e)
                    delay(STATUS_UPDATE_INTERVAL)
                }
            }
        }
    }
    
    private fun stopStatusUpdates() {
        statusUpdateJob?.cancel()
    }
    
    private suspend fun updateEssentialStatus() {
        // Use standard BLE battery + GoPro-specific recording status
        try {
            Log.d(TAG, "Hero 13: Using standard BLE battery + GoPro recording queries")
            
            // Read standard BLE battery level (should work on all devices)
            readStandardBatteryLevel()
            
            delay(50)
            
            // Try GoPro-specific recording status
            val encodingSuccess = sendBLEQuery(QUERY_ENCODING_STATUS)
            if (encodingSuccess) {
                Log.i(TAG, "✅ GoPro encoding query successful!")
            }
            
            delay(50)
            val shutterSuccess = sendBLEQuery(QUERY_SHUTTER_STATUS)
            if (shutterSuccess) {
                Log.i(TAG, "✅ GoPro shutter query successful!")
            }
            
            Log.d(TAG, "Status update - Standard battery + GoPro queries: Encoding: $encodingSuccess, Shutter: $shutterSuccess")
            
        } catch (e: Exception) {
            Log.e(TAG, "Error updating Hero 13 status", e)
        }
    }
    
    private suspend fun readStandardBatteryLevel() {
        // Read standard BLE battery service (0x180F)
        try {
            val gatt = bluetoothGatt
            if (gatt == null || !_connectionState.value.isConnected) {
                Log.w(TAG, "Cannot read battery - not connected")
                return
            }
            
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                Log.e(TAG, "BLUETOOTH_CONNECT permission not granted")
                return
            }
            
            val batteryService = gatt.getService(java.util.UUID.fromString(BLE_BATTERY_SERVICE_UUID))
            if (batteryService == null) {
                Log.w(TAG, "Standard BLE battery service not found")
                return
            }
            
            val batteryCharacteristic = batteryService.getCharacteristic(java.util.UUID.fromString(BLE_BATTERY_LEVEL_UUID))
            if (batteryCharacteristic == null) {
                Log.w(TAG, "Standard BLE battery characteristic not found")
                return
            }
            
            val success = gatt.readCharacteristic(batteryCharacteristic)
            if (success) {
                Log.d(TAG, "✅ Standard BLE battery read initiated")
            } else {
                Log.w(TAG, "❌ Failed to read standard BLE battery")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error reading standard BLE battery", e)
        }
    }
    
    private suspend fun updateExtendedStatus() {
        // Query extended GoPro status via BLE (slower updates)
        try {
            val success = sendBLEQuery(QUERY_EXTENDED_STATUS)
            if (!success) {
                Log.w(TAG, "Failed to send extended status query")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error querying extended GoPro status", e)
        }
    }
    
    suspend fun startRecording(): Boolean {
        // Just send commands, don't rely on reading state
        Log.d(TAG, "Sending start recording commands to GoPro")
        
        // Set video mode first
        sendBLECommand(CMD_SET_VIDEO_MODE)
        delay(200)
        
        // Try all start command formats
        sendBLECommand(CMD_START_RECORDING)
        delay(100)
        sendBLECommand(CMD_START_RECORDING_ALT1)
        delay(100)
        sendBLECommand(CMD_START_RECORDING_ALT2)
        
        Log.i(TAG, "Sent all start recording commands")
        return true
    }
    
    suspend fun stopRecording(): Boolean {
        // Always send stop command regardless of state (we can't reliably read Hero 13 state)
        Log.d(TAG, "Sending stop recording commands to GoPro")
        
        // Try all command formats - don't check state since we can't read it reliably
        sendBLECommand(CMD_STOP_RECORDING)
        delay(100)
        sendBLECommand(CMD_STOP_RECORDING_ALT1)
        delay(100)
        sendBLECommand(CMD_STOP_RECORDING_ALT2)
        delay(100)
        sendBLECommand(CMD_STOP_RECORDING_ALT3)
        delay(100)
        sendBLECommand(CMD_STOP_RECORDING_ALT4)
        delay(100)
        sendBLECommand(CMD_STOP_RECORDING_ALT5)
        delay(100)
        sendBLECommand(CMD_STOP_RECORDING_ALT6)
        
        Log.i(TAG, "Sent all stop recording commands")
        return true
    }
    
    private suspend fun sendBLECommand(command: ByteArray): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val gatt = bluetoothGatt
                if (gatt == null || !_connectionState.value.isConnected) {
                    Log.e(TAG, "GoPro not connected via BLE")
                    return@withContext false
                }
                
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    Log.e(TAG, "BLUETOOTH_CONNECT permission not granted")
                    return@withContext false
                }
                
                val service = gatt.getService(java.util.UUID.fromString(GOPRO_SERVICE_UUID))
                if (service == null) {
                    Log.e(TAG, "GoPro service (${GOPRO_SERVICE_UUID}) not found")
                    // List all available services for debugging
                    gatt.services.forEach { availableService ->
                        Log.d(TAG, "Available service: ${availableService.uuid}")
                    }
                    return@withContext false
                }
                
                val characteristic = service.getCharacteristic(java.util.UUID.fromString(GOPRO_COMMAND_REQ_UUID))
                if (characteristic == null) {
                    Log.e(TAG, "GoPro command characteristic (${GOPRO_COMMAND_REQ_UUID}) not found")
                    // List all characteristics in the service
                    service.characteristics.forEach { char ->
                        Log.d(TAG, "Available characteristic in service: ${char.uuid}")
                    }
                    return@withContext false
                }
                
                Log.d(TAG, "Sending Hero 13 BLE command: ${command.contentToString()}")
                characteristic.value = command
                val success = gatt.writeCharacteristic(characteristic)
                
                if (success) {
                    Log.i(TAG, "✅ Hero 13 BLE command SENT: ${command.contentToString()}")
                } else {
                    Log.e(TAG, "❌ Failed to send Hero 13 BLE command: ${command.contentToString()}")
                }
                
                success
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send BLE command: ${e.message}", e)
                false
            }
        }
    }
    
    private suspend fun sendBLEQuery(query: ByteArray): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val gatt = bluetoothGatt
                if (gatt == null || !_connectionState.value.isConnected) {
                    Log.e(TAG, "GoPro not connected via BLE")
                    return@withContext false
                }
                
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    Log.e(TAG, "BLUETOOTH_CONNECT permission not granted")
                    return@withContext false
                }
                
                val service = gatt.getService(java.util.UUID.fromString(GOPRO_SERVICE_UUID))
                if (service == null) {
                    Log.e(TAG, "GoPro service not found for query")
                    return@withContext false
                }
                
                val characteristic = service.getCharacteristic(java.util.UUID.fromString(GOPRO_COMMAND_REQ_UUID))
                if (characteristic == null) {
                    Log.e(TAG, "GoPro query characteristic not found")
                    return@withContext false
                }
                
                Log.d(TAG, "Sending BLE query: ${query.contentToString()}")
                characteristic.value = query
                val success = gatt.writeCharacteristic(characteristic)
                
                if (success) {
                    Log.d(TAG, "BLE query write initiated successfully")
                } else {
                    Log.e(TAG, "Failed to initiate BLE query write")
                }
                
                success
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send BLE query: ${e.message}", e)
                false
            }
        }
    }
    
    fun disconnect() {
        stopScanning()
        stopStatusUpdates()
        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        _connectionState.value = GoProConnectionState()
    }
    
    fun getCurrentSyncOffset(): Long? {
        return _connectionState.value.syncOffset
    }
    
    fun forceSyncStatus() {
        if (_connectionState.value.isConnected) {
            scope.launch {
                Log.d(TAG, "Manual status sync requested")
                updateEssentialStatus()
            }
        }
    }
}