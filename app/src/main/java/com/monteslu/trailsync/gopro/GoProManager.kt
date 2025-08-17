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
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.*

class GoProManager(private val context: Context) {
    private val TAG = "GoProManager"
    
    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothManager.adapter
    }
    
    private val wifiManager: WifiManager by lazy {
        context.getSystemService(Context.WIFI_SERVICE) as WifiManager
    }
    
    private var bluetoothGatt: BluetoothGatt? = null
    private var goProApi: GoProApi? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    private val _connectionState = MutableStateFlow(GoProConnectionState())
    val connectionState: StateFlow<GoProConnectionState> = _connectionState
    
    private var statusUpdateJob: Job? = null
    
    companion object {
        private const val GOPRO_WIFI_SSID_PREFIX = "GP"
        private const val GOPRO_DEFAULT_PASSWORD = "goprohero"
        private const val GOPRO_API_BASE_URL = "http://10.5.5.9:8080/"
        private const val STATUS_UPDATE_INTERVAL = 5000L // 5 seconds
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
                Log.d(TAG, "Services discovered, attempting WiFi connection")
                scope.launch {
                    connectToGoProWifi()
                }
            }
        }
    }
    
    private suspend fun connectToGoProWifi() {
        withContext(Dispatchers.Main) {
            try {
                // Setup Retrofit for GoPro API communication
                val retrofit = Retrofit.Builder()
                    .baseUrl(GOPRO_API_BASE_URL)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                
                goProApi = retrofit.create(GoProApi::class.java)
                
                // Test connection and sync time
                val stateResponse = goProApi?.getCameraState()
                if (stateResponse?.isSuccessful == true) {
                    val currentTime = System.currentTimeMillis()
                    val goProBootTime = stateResponse.body()?.status?.`70`?.toLong() ?: 0
                    val syncOffset = currentTime - goProBootTime
                    
                    _connectionState.value = _connectionState.value.copy(
                        isConnected = true,
                        syncOffset = syncOffset,
                        lastSyncTime = currentTime
                    )
                    
                    startStatusUpdates()
                    Log.d(TAG, "Connected to GoPro API, sync offset: $syncOffset ms")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect to GoPro WiFi", e)
            }
        }
    }
    
    private fun startStatusUpdates() {
        statusUpdateJob = scope.launch {
            while (isActive && _connectionState.value.isConnected) {
                try {
                    updateGoProStatus()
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
    
    private suspend fun updateGoProStatus() {
        try {
            val stateResponse = goProApi?.getCameraState()
            if (stateResponse?.isSuccessful == true) {
                val status = stateResponse.body()?.status
                val batteryLevel = status?.`2`
                val recordingState = status?.`8` == 1
                
                // Get current filename if recording
                var currentFilename: String? = null
                if (recordingState) {
                    val mediaResponse = goProApi?.getMediaList()
                    if (mediaResponse?.isSuccessful == true) {
                        currentFilename = mediaResponse.body()?.media
                            ?.lastOrNull()?.fs?.lastOrNull()?.n
                    }
                }
                
                _connectionState.value = _connectionState.value.copy(
                    batteryLevel = batteryLevel,
                    isRecording = recordingState,
                    currentFilename = currentFilename
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update GoPro status", e)
        }
    }
    
    suspend fun startRecording(): Boolean {
        return try {
            val response = goProApi?.startRecording()
            response?.isSuccessful == true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            false
        }
    }
    
    suspend fun stopRecording(): Boolean {
        return try {
            val response = goProApi?.stopRecording()
            response?.isSuccessful == true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop recording", e)
            false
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
}