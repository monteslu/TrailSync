# TrailSync Android App - Software Requirements Document

## 1. Project Overview

### 1.1 Purpose
TrailSync is an Android application designed to synchronize GoPro video recording with precise metadata collection from smartphone sensors. The app enables trail riders to capture stabilized video footage while maintaining frame-accurate environmental and location data for post-processing workflows.

### 1.2 Background
Current trail documentation solutions suffer from either poor video quality (phone-based recording) or lack of synchronized metadata (standalone GoPro usage). TrailSync bridges this gap by leveraging GoPro's superior stabilization and video quality while using the smartphone's comprehensive sensor suite for metadata collection.

### 1.3 Target Users
- Trail riders and cyclists documenting routes
- Content creators requiring synchronized video and metadata
- Researchers collecting GPS and environmental data during outdoor activities

## 2. System Architecture

### 2.1 Device Integration
- **Primary Device**: Android smartphone (Android 8.0+)
- **Secondary Device**: GoPro Hero 13 (or compatible GoPro with Open API)
- **Connection**: Bluetooth Low Energy and WiFi for GoPro communication
- **Power**: External power banks for extended operation

### 2.2 Data Flow
1. User starts session via smartphone app
2. App connects to GoPro via Bluetooth/WiFi
3. Time synchronization established between devices
4. Simultaneous recording initiation (GoPro video + phone metadata)
5. Continuous metadata logging at 10Hz with precise timestamps
6. Session pause/resume creates new video segments with maintained sync
7. Session end generates exportable metadata files

## 3. Functional Requirements

### 3.1 GoPro Integration

#### 3.1.1 Connection Management
- **REQ-001**: App shall discover and connect to GoPro Hero 13 via Bluetooth
- **REQ-002**: App shall establish WiFi connection for API communication
- **REQ-003**: App shall maintain persistent connection with automatic reconnection
- **REQ-004**: App shall display connection status (connected/disconnected/searching)
- **REQ-005**: App shall handle connection failures gracefully with user notification

#### 3.1.2 Camera Control
- **REQ-006**: App shall start GoPro video recording via API
- **REQ-007**: App shall stop GoPro video recording via API
- **REQ-008**: App shall pause/resume GoPro recording (creating new file segments)
- **REQ-009**: App shall retrieve current GoPro recording status
- **REQ-010**: App shall retrieve current GoPro battery level
- **REQ-011**: App shall retrieve current recording filename from GoPro

#### 3.1.3 Time Synchronization
- **REQ-012**: App shall retrieve GoPro system time via status API
- **REQ-013**: App shall calculate time offset between phone and GoPro
- **REQ-014**: App shall apply time offset to all metadata timestamps
- **REQ-015**: App shall periodically verify time sync during long sessions
- **REQ-016**: App shall store initial sync timestamp for post-processing reference

### 3.2 Metadata Collection

#### 3.2.1 High-Frequency Logging
- **REQ-017**: App shall generate metadata log entries every 100ms (10Hz)
- **REQ-018**: App shall include most recent data from all sensors in each log entry
- **REQ-019**: App shall timestamp each log entry with synchronized time
- **REQ-020**: App shall include acquisition timestamps for each data type
- **REQ-021**: App shall handle stale data gracefully by preserving last known values

#### 3.2.2 GPS Data Collection
- **REQ-022**: App shall collect GPS coordinates (latitude, longitude, altitude)
- **REQ-023**: App shall collect GPS accuracy and speed data
- **REQ-024**: App shall attempt GPS updates every 200ms (5Hz)
- **REQ-025**: App shall record GPS acquisition timestamp in each log entry
- **REQ-026**: App shall handle GPS signal loss by preserving last known position

#### 3.2.3 Sensor Data Collection
- **REQ-027**: App shall collect accelerometer data for motion detection
- **REQ-028**: App shall attempt sensor updates every 100ms (10Hz)
- **REQ-029**: App shall record sensor acquisition timestamps in each log entry
- **REQ-030**: App shall handle sensor failures by preserving last known values

#### 3.2.4 Weather Data Collection
- **REQ-032**: App shall fetch weather data from Open-Meteo API
- **REQ-033**: App shall collect temperature, wind speed, and wind direction
- **REQ-034**: App shall attempt weather updates every 300000ms (5 minutes)
- **REQ-035**: App shall record weather acquisition timestamp in each log entry
- **REQ-036**: App shall cache weather data for offline correlation
- **REQ-037**: App shall preserve last known weather data when API unavailable

#### 3.2.5 Location Data Collection
- **REQ-038**: App shall perform reverse geocoding using OpenStreetMap Nominatim API
- **REQ-039**: App shall collect road, neighborhood, city, county, state, and country information
- **REQ-040**: App shall trigger reverse geocoding at session start
- **REQ-041**: App shall trigger reverse geocoding when moved >250m from last lookup
- **REQ-042**: App shall trigger reverse geocoding after 2 minutes if no distance trigger
- **REQ-043**: App shall trigger reverse geocoding when session resumes after pause
- **REQ-044**: App shall record location data acquisition timestamp in each log entry
- **REQ-045**: App shall cache location data for offline correlation
- **REQ-046**: App shall preserve last known location data when API unavailable

#### 3.2.6 GoPro Status Collection
- **REQ-047**: App shall collect GoPro recording status and battery level
- **REQ-048**: App shall collect current GoPro filename
- **REQ-049**: App shall attempt GoPro status updates every 5000ms (0.2Hz)
- **REQ-050**: App shall record GoPro status acquisition timestamp in each log entry
- **REQ-051**: App shall preserve last known GoPro status when disconnected

### 3.3 Session Management

#### 3.3.1 Session Lifecycle
- **REQ-029**: App shall allow creation of named recording sessions
- **REQ-030**: App shall support session pause and resume functionality
- **REQ-031**: App shall track total session duration across pause/resume cycles
- **REQ-032**: App shall maintain session state across app restarts
- **REQ-033**: App shall allow session termination with data preservation

#### 3.3.2 File Management
- **REQ-034**: App shall generate unique session identifiers
- **REQ-035**: App shall create JSON metadata log files per session
- **REQ-036**: App shall track associated GoPro video filenames
- **REQ-037**: App shall organize files by date and session name
- **REQ-038**: App shall provide session deletion capability

### 3.4 User Interface

#### 3.4.1 Main Interface
- **REQ-039**: App shall display GoPro connection status prominently
- **REQ-040**: App shall show current recording status (recording/paused/stopped)
- **REQ-041**: App shall display real-time GPS and sensor data
- **REQ-042**: App shall show GoPro battery level and recording filename
- **REQ-043**: App shall provide large, accessible recording controls

#### 3.4.2 Lock Screen Integration
- **REQ-044**: App shall provide lock screen notification with recording controls
- **REQ-045**: App shall allow pause/resume from lock screen
- **REQ-046**: App shall display recording duration on lock screen
- **REQ-047**: App shall provide emergency stop functionality from lock screen

#### 3.4.3 Settings Interface
- **REQ-048**: App shall provide GoPro connection settings
- **REQ-049**: App shall allow metadata collection interval configuration
- **REQ-050**: App shall provide data export format options
- **REQ-051**: App shall allow weather API configuration

### 3.5 Background Operation

#### 3.5.1 Foreground Service
- **REQ-052**: App shall run as foreground service during recording
- **REQ-053**: App shall maintain GPS and sensor collection with screen off
- **REQ-054**: App shall preserve GoPro connection in background
- **REQ-055**: App shall minimize battery consumption during background operation

#### 3.5.2 Power Management
- **REQ-056**: App shall acquire partial wake lock during recording
- **REQ-057**: App shall release wake lock when recording stops
- **REQ-058**: App shall monitor device battery level
- **REQ-059**: App shall warn user of low battery conditions

### 3.6 Data Export

#### 3.6.1 Export Formats
- **REQ-060**: App shall export metadata in JSON format
- **REQ-061**: App shall export metadata in CSV format for spreadsheet analysis
- **REQ-062**: App shall export GPS tracks in GPX format
- **REQ-063**: App shall export location data in KML format for mapping

#### 3.6.2 Export Content
- **REQ-064**: App shall include all GPS coordinates with timestamps
- **REQ-065**: App shall include sensor data (acceleration)
- **REQ-066**: App shall include weather data with collection timestamps
- **REQ-067**: App shall include GoPro video filename mappings
- **REQ-068**: App shall include session metadata (name, duration, segments)

## 4. Non-Functional Requirements

### 4.1 Performance
- **REQ-069**: App shall generate log entries at 10Hz frequency (every 100ms)
- **REQ-070**: App shall collect GPS data at 5Hz frequency (every 200ms)
- **REQ-072**: App shall collect weather data every 5 minutes (300000ms)
- **REQ-073**: App shall collect GoPro status every 5 seconds (5000ms)
- **REQ-074**: App shall respond to user controls within 500ms
- **REQ-075**: App shall establish GoPro connection within 30 seconds
- **REQ-076**: App shall synchronize recording start within 1 second between devices

### 4.2 Reliability
- **REQ-074**: App shall handle GPS signal loss without data corruption
- **REQ-075**: App shall recover from temporary GoPro disconnections
- **REQ-076**: App shall preserve data integrity during unexpected shutdowns
- **REQ-077**: App shall validate all exported data formats
- **REQ-078**: App shall maintain session state across device reboots

### 4.3 Battery Life
- **REQ-079**: App shall operate for minimum 8 hours with external power
- **REQ-080**: App shall consume less than 10% battery per hour on background operation
- **REQ-081**: App shall disable non-essential features in power saving mode
- **REQ-082**: App shall provide battery usage estimates to user

### 4.4 Storage
- **REQ-083**: Metadata files shall not exceed 20MB per hour of recording (72,000 log entries)
- **REQ-084**: App shall warn when storage space falls below 500MB
- **REQ-085**: App shall compress exported data files when requested
- **REQ-086**: App shall clean up temporary files automatically
- **REQ-087**: App shall efficiently handle high-frequency logging without performance degradation

### 4.5 Compatibility
- **REQ-087**: App shall support Android 8.0 (API level 26) and higher
- **REQ-088**: App shall work with GoPro Hero 13 and compatible models
- **REQ-089**: App shall support both portrait and landscape orientations
- **REQ-090**: App shall provide optimized layouts for different screen sizes
- **REQ-091**: App shall support Bluetooth 5.0 and WiFi 802.11n minimum

## 5. Technical Specifications

### 5.1 Android Components
- **Foreground Service**: Continuous background operation
- **BroadcastReceiver**: System events (battery, connectivity)
- **LocationManager**: GPS data collection
- **SensorManager**: Compass and motion sensors
- **SharedPreferences**: Settings and session state persistence
- **WorkManager**: Scheduled tasks and data export

### 5.2 GoPro API Integration
- **HTTP Client**: OkHttp for REST API communication
- **Bluetooth LE**: Connection management and control
- **WiFi Management**: Network configuration and data transfer
- **JSON Parsing**: Status and response handling

### 5.3 Data Storage
- **SQLite Database**: Session metadata and settings
- **JSON Files**: Exportable metadata logs
- **File System**: Organized session directory structure

### 5.4 Network Requirements
- **Internet Access**: Weather API and GoPro firmware updates
- **Local Network**: GoPro WiFi communication
- **Bluetooth**: Device pairing and control

## 6. User Experience

### 6.1 Setup Flow
1. Initial app launch and permissions request
2. GoPro discovery and pairing
3. Connection test and time synchronization
4. Settings configuration (metadata intervals, export formats)
5. First session creation tutorial

### 6.2 Recording Workflow
1. Create new session with descriptive name
2. Verify GoPro connection and battery status
3. Start recording on both devices simultaneously
4. Monitor real-time data collection during ride
5. Pause/resume as needed for breaks or stops
6. End session and review collected data
7. Export metadata in desired format(s)

### 6.3 Error Handling
- Clear error messages with suggested solutions
- Automatic retry mechanisms for temporary failures
- Graceful degradation when GoPro disconnects
- Data preservation during unexpected interruptions

## 7. Security and Privacy

### 7.1 Data Protection
- **REQ-092**: All location data shall remain on device by default
- **REQ-093**: User shall control all data sharing and export
- **REQ-094**: No personal data shall be transmitted to external services
- **REQ-095**: Weather API calls shall not include identifying information

### 7.2 Permissions
- **REQ-096**: App shall request minimum necessary Android permissions
- **REQ-097**: Location permission for GPS functionality
- **REQ-098**: Storage permission for file management
- **REQ-099**: Bluetooth and WiFi permissions for GoPro communication

## 8. Testing Requirements

### 8.1 Unit Testing
- GoPro API communication functions
- Time synchronization algorithms
- Data collection and formatting
- Export functionality

### 8.2 Integration Testing
- End-to-end recording workflow
- GoPro connection and control
- Data integrity across pause/resume cycles
- Export format validation

### 8.3 Field Testing
- Extended recording sessions (4+ hours)
- Various weather and terrain conditions
- Battery life under real-world usage
- GPS accuracy in different environments

## 9. Deployment and Maintenance

### 9.1 Release Strategy
- Alpha testing with core development team
- Beta testing with small group of trail riders
- Gradual rollout with feedback collection
- Regular updates based on user feedback

### 9.2 Support and Updates
- GoPro firmware compatibility updates
- Android OS compatibility maintenance
- Weather API integration updates
- Performance optimization releases

## 10. Success Metrics

### 10.1 Technical Metrics
- Time synchronization accuracy within 1 second
- GPS data collection reliability > 95%
- GoPro connection uptime > 90% during sessions
- Battery life meeting 8-hour target with external power

### 10.2 User Experience Metrics
- Session setup time under 2 minutes
- User error rate during recording < 5%
- Data export success rate > 98%
- User satisfaction score > 4.0/5.0

---

## Appendices

### A. GoPro API Endpoints
- `/gopro/camera/state` - Get camera status and time
- `/gopro/camera/shutter/start` - Start recording
- `/gopro/camera/shutter/stop` - Stop recording
- `/gopro/media/list` - Get media file list

### B. Metadata JSON Schema
```json
{
  "sessionId": "string",
  "sessionName": "string", 
  "startTime": 1692259200000,
  "endTime": 1692266400000,
  "goProSyncOffset": 1500,
  "goProFiles": ["GX010123.MP4", "GX020123.MP4"],
  "logFrequency": 20,
  "metadata": [
    {
      "XMP-xmp:CreateDate": "2025:08:17 15:01:19.334Z",
      "XMP-xmp:CreatorTool": "TrailSync",
      "XMP-xmp:ModifyDate": "2025:08:17 15:01:19.334Z",
      "XMP-xmp:MetadataDate": "2025:08:17 15:01:19.334Z",
      "XMP-tiff:Make": "Google",
      "XMP-tiff:Model": "Pixel 7 Pro",
      "XMP-tiff:Software": "TrailSync Android",
      "XMP-exif:GPSLatitude": "33 deg 26' 6.90\" N",
      "XMP-exif:GPSLongitude": "111 deg 48' 57.71\" W",
      "XMP-exif:GPSAltitude": "353.20001220703125 m",
      "XMP-exif:GPSAltitudeRef": "Above Sea Level",
      "XMP-exif:GPSSpeed": 3.9633093,
      "XMP-exif:GPSSpeedRef": "mph",
      "XMP-exif:GPSImgDirection": 144.17119,
      "XMP-exif:GPSImgDirectionRef": "Magnetic North",
      "XMP-exif:GPSDateTime": "2025:08:17 15:01:19.334Z",
      "XMP-exif:GPSDOP": 0.67,
      "XMP-tt:TimestampMs": 1755442879334,
      "XMP-tt:Latitude": 33.4352489,
      "XMP-tt:Longitude": -111.8160292,
      "XMP-tt:Altitude": 353.20001220703125,
      "XMP-tt:Speed": 3.9633093,
      "XMP-tt:Accuracy": 3.338,
      "XMP-tt:GPSTimestamp": 1755442878400,
      "XMP-tt:WeatherTemperature": 31.2,
      "XMP-tt:WeatherTemperatureUnit": "C",
      "XMP-tt:WeatherWindSpeed": 4.2,
      "XMP-tt:WeatherWindSpeedUnit": "kmh",
      "XMP-tt:WeatherWindDirection": 211,
      "XMP-tt:WeatherCode": 0,
      "XMP-tt:WeatherIsDay": 1,
      "XMP-tt:WeatherInterval": 900,
      "XMP-tt:WeatherTime": "2025:08:17 15:00",
      "XMP-tt:WeatherTimeUnix": 1755442800,
      "XMP-tt:WeatherFetchedAtUnix": 1755442827,
      "XMP-tt:WeatherLatitude": 33.44729,
      "XMP-tt:WeatherLongitude": -111.80067,
      "XMP-tt:WeatherElevation": 382.0,
      "XMP-tt:WeatherGenerationTimeMs": 0.06711483,
      "XMP-tt:WeatherUtcOffsetSeconds": 0,
      "XMP-tt:WeatherTimezone": "GMT",
      "XMP-tt:WeatherTimezoneAbbreviation": "GMT",
      "XMP-tt:LocationRoad": "Porter Park Pathway",
      "XMP-tt:LocationNeighborhood": "Mesa Patios",
      "XMP-tt:LocationCity": "Mesa",
      "XMP-tt:LocationCounty": "Maricopa County",
      "XMP-tt:LocationState": "Arizona",
      "XMP-tt:LocationPostcode": "85203",
      "XMP-tt:LocationCountry": "United States",
      "XMP-tt:LocationCountryCode": "US",
      "XMP-tt:LocationDisplayName": "Porter Park Pathway, Mesa Patios, Mesa, Maricopa County, Arizona, 85203, United States",
      "XMP-tt:LocationFetchedAt": 1755442827,
      "XMP-tt:LocationUpdateReason": "session_start",
      "XMP-tt:GoProFilename": "GX010123.MP4",
      "XMP-tt:GoProSyncOffset": 1500,
      "XMP-tt:GoProBattery": 85,
      "XMP-tt:GoProRecording": true,
      "XMP-tt:GoProTimestamp": 1755442879334,
      "XMP-tt:AccelX": 0.1,
      "XMP-tt:AccelY": 0.2,
      "XMP-tt:AccelZ": 9.8,
      "XMP-tt:AccelTimestamp": 1755442879330
    }
  ]
}
```

### C. Export Format Examples
- **CSV**: Timestamp, Lat, Lon, Alt, GPS_Time, Temperature, Weather_Time, GoProFile, GoPro_Time, AccelX, AccelY, AccelZ
- **GPX**: Standard GPS track format with waypoints and acquisition timestamps
- **KML**: Google Earth compatible location data with timestamps and data staleness indicators

### D. Data Staleness Indicators
- **Fresh**: Data acquired within expected update interval
- **Stale**: Data older than 2x expected update interval
- **Very Stale**: Data older than 10x expected update interval
- **Missing**: No data ever acquired for this sensor type