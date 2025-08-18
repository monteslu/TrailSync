<p align="center">
  <img src="logo.svg" alt="TrailSync Logo" width="128" height="128"/>
</p>

# TrailSync

[![Build APK](https://github.com/monteslu/TrailSync/actions/workflows/build.yml/badge.svg)](https://github.com/monteslu/TrailSync/actions/workflows/build.yml)
[![Release APK](https://github.com/monteslu/TrailSync/actions/workflows/release.yml/badge.svg)](https://github.com/monteslu/TrailSync/actions/workflows/release.yml)
[![Latest Release](https://img.shields.io/github/v/release/monteslu/TrailSync)](https://github.com/monteslu/TrailSync/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/monteslu/TrailSync/total)](https://github.com/monteslu/TrailSync/releases)

**Synchronize GoPro video recordings with smartphone sensor metadata at 10Hz precision**

TrailSync is an Android app that records comprehensive metadata (GPS, weather, device sensors) while your GoPro captures video, enabling precise video-to-data synchronization for outdoor activities, sports analysis, and adventure documentation.

## 🚀 Features

### Core Functionality
- **📹 GoPro Integration**: Automatic Bluetooth LE connection and synchronized recording control
- **📍 High-Precision GPS**: 10Hz location tracking with accuracy indicators
- **🌤️ Weather Data**: Real-time temperature, wind speed/direction from OpenWeatherMap
- **🏠 Location Intelligence**: Reverse geocoding for roads, neighborhoods, cities
- **⏱️ Time Synchronization**: Precise timestamp alignment between video and sensor data
- **📊 Session Management**: Create, load, pause/resume, and manage recording sessions

### User Interface
- **📱 Material 3 Design**: Modern Android UI with OLED-optimized dark mode
- **🎛️ Imperial/Metric Units**: Toggle between measurement systems (display only)
- **📋 Smart Session Names**: Auto-generated names with city and timestamp
- **🍔 Navigation Menu**: Clean hamburger menu with Recent Sessions and Settings
- **🔄 Real-time Updates**: Live frame count, duration, and sensor readings

### Data Management
- **💾 SQLite Database**: Robust local storage with Room database
- **📤 Export System**: ZIP files with JSON metadata for analysis
- **🔄 Session Continuity**: Load previous sessions and continue recording
- **🗑️ Session Control**: Delete unwanted sessions with confirmation

### Performance & Reliability
- **🚀 Optimized Performance**: SharedPreferences caching for smooth UI updates
- **🔋 Battery Efficiency**: Low-priority notifications, wake lock management
- **⚡ Background Service**: Continues recording when app is backgrounded
- **🛡️ Error Handling**: Comprehensive error recovery and user feedback

## 📱 Screens

### Main Interface
- **GPS & Sensor Data**: Real-time location, speed, altitude with accuracy indicators
- **GoPro Status**: Compact two-line display with connection state, device name, and battery level
- **Recording Controls**: Start/Stop/Pause with session management
- **Weather Display**: Current temperature, wind conditions with direction

### Session Management
- **Recent Sessions**: List view with frame counts, timestamps, completion status
- **Session Actions**: Load, Export, Delete with progress indicators
- **Smart Loading**: Continue previous sessions seamlessly

### Settings
- **Units Preference**: Imperial (mph, °F, feet) or Metric (km/h, °C, meters)
- **Dark Mode**: OLED-optimized true black theme for battery savings

## 🆕 Recent Updates

### Hero 13 Black Compatibility (Latest)
- **Full recording control** with specialized TLV command format
- **Standard BLE battery monitoring** using Battery Service (0x180F)
- **Optimized UI layout** with compact two-line GoPro status display
- **Improved pause/resume** with proper state synchronization

### Data Collection Optimizations
- **Timing-optimized operations**: Data collection starts before video, stops after video
- **Enhanced error handling**: Robust BLE communication with fallback mechanisms
- **UI performance improvements**: Real-time frame count updates with SharedPreferences caching

## 🛠️ Technical Specifications

### Hardware Requirements
- Android 8.0+ (API Level 26)
- Bluetooth LE support
- GPS/Location services
- Internet connection (for weather/geocoding)
- Compatible GoPro camera

### Supported GoPro Models
- **GoPro Hero 9, 10, 11, 12**: Full Open GoPro API support via Bluetooth LE
- **GoPro Hero 13**: Partial support with specialized compatibility layer
  - ✅ Recording control (start/stop) via TLV command format
  - ✅ Battery level via standard BLE Battery Service (0x180F)  
  - ⚠️ Limited status queries (Hero 13 not officially supported by Open GoPro API)
- Automatic device discovery and pairing via BLE only
- **Note**: WiFi connectivity is NOT used to conserve battery power - all GoPro communication is via Bluetooth LE

### Data Collection
- **Frequency**: 10Hz (10 samples per second)
- **GPS Precision**: Sub-meter accuracy when available
- **Time Sync**: Millisecond-precision timestamp alignment
- **Weather Updates**: Intelligent polling based on location changes

### Data Format
```json
{
  "session": {
    "id": "session_uuid",
    "name": "Mesa_17-08-2025_15:53",
    "startTime": 1755471131000,
    "endTime": 1755471231000,
    "device": "Google Pixel",
    "frameCount": 1000
  },
  "metadata": [
    {
      "timestamp": 1755471211983,
      "gps": {
        "latitude": 33.43109729234129,
        "longitude": -111.82529501616955,
        "altitude": 363.0,
        "speed": 0.2199999988079071,
        "accuracy": 3.0612244606018066,
        "direction": 338.8999938964844,
        "timestamp": 1755471211293
      },
      "weather": {
        "temperature": 39.1,
        "temperatureUnit": "C",
        "windSpeed": 7.2,
        "windSpeedUnit": "kmh",
        "windDirection": 297,
        "weatherCode": 0,
        "fetchedAt": 1755471131808
      },
      "location": {
        "road": "North Mesa Drive",
        "neighborhood": "Mesa Patios", 
        "city": "Mesa",
        "county": "Maricopa County",
        "state": "Arizona",
        "postcode": "85201",
        "country": "United States",
        "fetchedAt": 1755471135973,
        "updateReason": "periodic"
      },
      "goPro": {
        "filename": "GX010123.MP4",
        "syncOffset": 1500,
        "battery": 85,
        "isRecording": true,
        "timestamp": 1755471211983
      }
    }
  ]
}
```

## 🚀 Getting Started

### 📱 Easy Installation (Recommended)

**Download and sideload the latest APK:**

1. **Go to [Releases](https://github.com/monteslu/TrailSync/releases)**
2. **Download** the latest `TrailSync-vX.X.X.apk` file
3. **Enable Unknown Sources** on your Android device:
   - Go to Settings → Security → Install unknown apps
   - Enable for your browser or file manager
4. **Install the APK** by tapping the downloaded file
5. **Grant Permissions** when prompted (Location, Bluetooth, Storage)

### 🛠️ Developer Installation

**Build from source:**

1. **Enable Developer Options** on your Android device
2. **Clone Repository**:
   ```bash
   git clone https://github.com/monteslu/TrailSync.git
   cd TrailSync
   ```
3. **Build & Install**:
   ```bash
   ./gradlew assembleDebug
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

### 🔄 Automatic Updates

New versions are automatically built and released when updates are pushed. Check the [Releases page](https://github.com/monteslu/TrailSync/releases) for the latest features and improvements.

### First Use
1. **Grant Permissions**: Location, Bluetooth, Storage when prompted
2. **Configure GoPro**: Enable Bluetooth LE in GoPro settings
3. **Set Units**: Choose Imperial or Metric in Settings
4. **Connect GoPro**: Tap "Connect" when GoPro is nearby
5. **Start Recording**: Name your session and begin synchronized capture

### Typical Workflow
1. **Power on GoPro** and ensure Bluetooth LE is enabled
2. **Open TrailSync** and wait for GPS lock
3. **Connect to GoPro** via Bluetooth (automatic scanning)
4. **Start Recording** with auto-generated or custom session name
5. **Monitor Progress** with real-time frame count and sensor data
6. **Pause/Resume** as needed during activity
7. **Stop Recording** when complete
8. **Export Data** for analysis or backup

## 🔧 Configuration

### Settings Access
- Open hamburger menu (☰)
- Select "Settings"
- Toggle Imperial/Metric units
- Settings persist between app launches

### Session Management
- **Create New**: Start Recording → Enter name → Begin
- **Load Previous**: Menu → Recent Sessions → Select → Load → Continue Recording
- **Export Session**: Recent Sessions → Export (ZIP file to Downloads)
- **Delete Session**: Recent Sessions → Delete → Confirm

## 📊 Data Analysis

### Export Format
- **ZIP Archive**: Contains JSON metadata file
- **Timestamp Precision**: Millisecond accuracy for video sync
- **Comprehensive Data**: GPS, weather, device info, GoPro status
- **File Location**: Downloads folder with timestamp

### Video Synchronization
- Use `goProSyncOffset` for precise alignment
- Frame count at 10Hz provides exact timing reference
- `goProFilename` links metadata to specific video files

## 🔒 Privacy & Data

### Data Storage
- **Local Only**: All data stored on device
- **No Cloud Sync**: User controls all data export
- **Weather API**: Only coordinates sent for weather lookup
- **Geocoding**: Coordinates used for address resolution

### Permissions
- **Location**: Required for GPS tracking
- **Bluetooth**: Required for GoPro communication
- **Storage**: Required for data export
- **Internet**: Required for weather/address data

## 🛠️ Development

### Architecture
- **MVVM Pattern**: Clean separation of concerns
- **Jetpack Compose**: Modern declarative UI
- **Room Database**: Type-safe SQLite access
- **Coroutines**: Async operations and background tasks
- **StateFlow**: Reactive state management

### Key Components
- **TrailSyncService**: Background recording service
- **GoProManager**: Bluetooth LE communication
- **SensorManager**: GPS and device sensor collection
- **WeatherManager**: OpenWeatherMap API integration
- **Repository**: Database abstraction layer

### Build Requirements
- Android Studio Hedgehog+
- Kotlin 1.9+
- Gradle 8.0+
- Android SDK 34+

## 🤝 Contributing

1. Fork the repository
2. Create feature branch (`git checkout -b feature/amazing-feature`)
3. Commit changes (`git commit -m 'Add amazing feature'`)
4. Push to branch (`git push origin feature/amazing-feature`)
5. Open Pull Request

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## 🙏 Acknowledgments

- **OpenWeatherMap** for weather data API
- **Nominatim** for reverse geocoding services
- **GoPro** for Bluetooth LE protocol documentation
- **Android Team** for excellent development tools

## 📞 Support

- **Issues**: [GitHub Issues](https://github.com/monteslu/TrailSync/issues)
- **Discussions**: [GitHub Discussions](https://github.com/monteslu/TrailSync/discussions)
- **Documentation**: [Wiki](https://github.com/monteslu/TrailSync/wiki)

---

**TrailSync** - Bringing precision data to your adventures! 🏔️📹📊