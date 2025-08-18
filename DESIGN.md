# TrailSync Technical Design Document

## Overview

TrailSync is an Android application that synchronizes GoPro video recordings with smartphone sensor metadata at 10Hz precision. This document explains the technical implementation choices, architecture decisions, and compatibility solutions that make precise video-to-data synchronization possible.

## Core Architecture

### MVVM Pattern with Jetpack Compose

**Choice**: Modern Android MVVM architecture with Jetpack Compose UI
**Rationale**: 
- Clean separation of concerns between UI, business logic, and data
- Reactive state management with StateFlow for real-time updates
- Declarative UI programming for complex sensor data display
- Future-proof architecture aligned with Android development trends

### Background Service Architecture

**Choice**: Foreground service with wake lock management
**Rationale**:
- Continuous 10Hz data collection requires background processing immunity
- Foreground service prevents Android from killing the process during recording
- Wake lock ensures consistent timing for precise synchronization
- User-visible notification provides recording status and controls

```kotlin
class TrailSyncService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var metadataCollectionJob: Job? = null
    
    private fun startMetadataCollection() {
        metadataCollectionJob = serviceScope.launch {
            while (isRecording && !isPaused) {
                collectMetadataEntry()
                delay(100L) // 10Hz precision
            }
        }
    }
}
```

## Data Collection Strategy

### 10Hz Sensor Sampling

**Choice**: Timer-based collection at exactly 100ms intervals
**Rationale**:
- Consistent timing is more important than sensor event frequency
- GPS updates are typically 1Hz, so 10Hz captures all available location data
- 10Hz provides sufficient granularity for video synchronization
- Balances data quality with storage efficiency

### Operation Timing Sequence

**Critical Design Choice**: Data collection starts BEFORE video, stops AFTER video

**Implementation**:
1. **Start Sequence**: Data collection → GoPro recording
2. **Stop Sequence**: GoPro recording → Data collection

**Rationale**:
- Ensures every video frame has corresponding metadata
- Missing sensor data is impossible to recover; extra data is easily trimmed
- Provides synchronization buffer zone for post-processing
- Professional approach for research-grade data collection

```kotlin
// Start recording sequence
fun startRecording() {
    // 1. Start data collection first
    startMetadataCollection()
    // 2. Then start GoPro recording
    goProManager.startRecording()
}

// Stop recording sequence  
fun pauseRecording() {
    // 1. Stop GoPro recording first
    goProManager.stopRecording()
    // 2. Then stop data collection
    metadataCollectionJob?.cancel()
}
```

## GoPro Integration Architecture

### Multi-Model Compatibility Layer

**Challenge**: Different GoPro models use different BLE protocols
**Solution**: Adaptive compatibility layer with model-specific implementations

#### Hero 9-12: Full Open GoPro API
```kotlin
// Standard Open GoPro commands
private val CMD_START_RECORDING = byteArrayOf(0x03, 0x01, 0x01, 0x01)
private val CMD_STOP_RECORDING = byteArrayOf(0x03, 0x01, 0x01, 0x00)
```

#### Hero 13: Specialized Compatibility
**Challenge**: Hero 13 is not officially supported by Open GoPro API
**Solution**: Hybrid approach combining standard BLE services with limited GoPro commands

```kotlin
// Hero 13 TLV format commands
private val CMD_START_RECORDING = byteArrayOf(0x01, 0x01, 0x01)
private val CMD_STOP_RECORDING = byteArrayOf(0x01, 0x01, 0x00)

// Standard BLE Battery Service for battery level
private const val BLE_BATTERY_SERVICE_UUID = "0000180f-0000-1000-8000-00805f9b34fb"
private const val BLE_BATTERY_LEVEL_UUID = "00002a19-0000-1000-8000-00805f9b34fb"
```

**Technical Implementation**:
- **Recording Control**: Works via TLV commands (Type-Length-Value format)
- **Battery Monitoring**: Uses standard BLE Battery Service instead of GoPro proprietary queries
- **Status Detection**: Limited due to Hero 13's broken Open GoPro API implementation
- **Fallback Strategy**: Graceful degradation when status queries fail

### BLE Communication Strategy

**Choice**: Pure Bluetooth LE communication (no WiFi)
**Rationale**:
- Significantly better battery life on both devices
- Maintains connection during movement and outdoor activities  
- Lower latency for recording control commands
- Simpler pairing and connection management

## State Management Design

### UI State Synchronization

**Challenge**: Keep UI state synchronized with background service state
**Solution**: Bidirectional state synchronization with SharedPreferences bridge

```kotlin
// ViewModel updates UI state
fun onPauseRecording() {
    _uiState.value = _uiState.value.copy(
        isRecording = true,  // Critical: maintain recording state
        isPaused = true
    )
    stopFrameCountUpdates()
}

// Service updates SharedPreferences for UI polling
private fun saveCurrentFrameCount(count: Int) {
    val prefs = getSharedPreferences("trailsync_service", Context.MODE_PRIVATE)
    prefs.edit().putInt("current_frame_count", count).apply()
}
```

**Key Design Decision**: Frame count updates use SharedPreferences instead of database queries
**Rationale**: 
- Database queries every 500ms would impact performance
- SharedPreferences provides near-instant access for UI updates
- Service writes every 10 frames (1 second) to minimize I/O overhead

### Pause/Resume State Logic

**Critical Implementation**: Proper state management for pause/resume cycles

```kotlin
// Frame count update condition
private fun updateFrameCount() {
    if (_uiState.value.isRecording && !_uiState.value.isPaused) {
        // Update frame count from SharedPreferences
    }
}
```

**Bug Prevention**: Resume must set `isRecording = true` to restart frame count updates
**Learning**: State consistency between UI and service is critical for proper operation

## Data Storage Architecture

### Room Database with Metadata Entity

**Choice**: SQLite with Room ORM for structured metadata storage
**Rationale**:
- Type-safe database access with compile-time query validation
- Efficient bulk inserts for 10Hz data collection
- Structured schema for complex sensor data relationships
- Export capability to JSON for external analysis

```kotlin
@Entity(tableName = "metadata_entries")
data class MetadataEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sessionId: String,
    val timestamp: Long,
    val gpsLatitude: String?,
    val gpsLongitude: String?,
    val weatherTemperature: Double?,
    val goProBattery: Int?,
    // ... comprehensive sensor data fields
)
```

### Session Management Strategy

**Design**: Sessions as first-class entities with metadata relationships
**Benefits**:
- Organize recordings by activity/location
- Resume interrupted sessions seamlessly  
- Export complete datasets with session context
- Track recording statistics and completion status

## UI/UX Design Decisions

### Compact Information Display

**Recent Optimization**: Two-line GoPro status display
**Before**: Complex nested layout with phone icon
**After**: 
```
GoPro Status: Connected
Connected GoPro Hero13 87%
```

**Rationale**: Reduces vertical space usage while maintaining all essential information

### Imperial/Metric Unit Support

**Choice**: Display-only unit conversion (data stored in metric)
**Implementation**: SharedPreferences-based user preference with real-time conversion
**Rationale**:
- Preserves data integrity with consistent internal units
- Provides familiar units for different user demographics
- Avoids complex data migration scenarios

### Real-time Updates Strategy

**Choice**: Multiple update frequencies for different data types
- **Frame count**: 500ms (UI responsiveness)
- **Sensor data**: 100ms (actual collection rate)  
- **GoPro status**: 2000ms (BLE communication rate)

**Rationale**: Balances responsiveness with battery efficiency

## Error Handling and Reliability

### BLE Communication Resilience

**Strategy**: Multi-layered error handling with graceful degradation

```kotlin
fun queryGoProStatus() {
    try {
        // Try GoPro proprietary queries first
        sendGoProQuery()
    } catch (e: Exception) {
        try {
            // Fallback to standard BLE services
            readStandardBatteryLevel()
        } catch (e: Exception) {
            // Graceful degradation - continue without status
            Log.w(TAG, "GoPro status unavailable")
        }
    }
}
```

**Hero 13 Specific**: Expected API failures are handled gracefully without disrupting core functionality

### Service Reliability Patterns

**Wake Lock Management**: Prevents system sleep during critical operations
**Foreground Service**: Ensures Android doesn't terminate background recording
**Coroutine Supervision**: Failed operations don't crash the entire service
**State Recovery**: App can reconnect to running service after process death

## Performance Optimizations

### Memory Management

- **Coroutine Scopes**: Proper lifecycle management prevents memory leaks
- **Database Batch Operations**: Efficient bulk inserts for high-frequency data
- **SharedPreferences Caching**: Avoids database queries for UI updates

### Battery Optimization

- **Low-priority Notifications**: Reduces system overhead
- **Efficient BLE Communication**: Minimizes radio usage
- **Wake Lock Scope**: Only active during actual recording

### Network Efficiency

- **Smart Weather Updates**: Only fetch when location changes significantly
- **Geocoding Optimization**: Cache recent location lookups
- **No Cloud Dependencies**: All processing local to device

## Synchronization and Timing

### Timestamp Strategy

**Choice**: Millisecond-precision timestamps with GoPro time synchronization
**Implementation**:
```kotlin
val syncOffset = goProManager.getCurrentSyncOffset() ?: 0L
val synchronizedTime = currentTime + syncOffset
```

**Rationale**: Enables frame-accurate video synchronization in post-processing

### Data Export Format

**Choice**: JSON with comprehensive metadata for each 10Hz sample
**Structure**: Session metadata + array of timestamped sensor readings
**Rationale**: 
- Human-readable format for analysis
- Preserves all collected data relationships
- Compatible with standard data analysis tools

## Future Extensibility

### Modular Sensor Architecture

**Design**: Pluggable sensor managers for different data types
**Current**: GPS, Weather, GoPro, Device sensors
**Future**: Easy to add new sensor types (heart rate, external devices, etc.)

### GoPro Compatibility Framework

**Design**: Abstract GoPro interface with model-specific implementations
**Benefit**: New GoPro models can be added without modifying core logic
**Current**: Supports Hero 9-13 with different capability levels

### Data Pipeline Architecture

**Design**: Decoupled collection, storage, and export stages
**Benefit**: Can modify export formats or add cloud sync without changing collection logic

---

This design document reflects the current state of TrailSync as a production-ready, research-grade data collection system optimized for outdoor activities and adventure documentation.