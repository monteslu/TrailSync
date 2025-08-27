<p align="center">
  <img src="logo.svg" alt="TrailSync Logo" width="128" height="128"/>
</p>

# TrailSync

[![Build APK](https://github.com/monteslu/TrailSync/actions/workflows/build.yml/badge.svg)](https://github.com/monteslu/TrailSync/actions/workflows/build.yml)
[![Release APK](https://github.com/monteslu/TrailSync/actions/workflows/release.yml/badge.svg)](https://github.com/monteslu/TrailSync/actions/workflows/release.yml)
[![Latest Release](https://img.shields.io/github/v/release/monteslu/TrailSync)](https://github.com/monteslu/TrailSync/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/monteslu/TrailSync/total)](https://github.com/monteslu/TrailSync/releases)

**High-precision sensor metadata collection for video synchronization at 10Hz**

TrailSync is an Android app that records comprehensive metadata (GPS, weather, device sensors) while you capture video with any camera, enabling precise video-to-data synchronization for outdoor activities, sports analysis, and adventure documentation.

## 🚀 Features

### Core Functionality
- **📍 High-Precision GPS**: 10Hz location tracking with accuracy indicators
- **🌤️ Weather Data**: Real-time temperature, wind speed/direction from OpenWeatherMap
- **🏠 Location Intelligence**: Reverse geocoding for roads, neighborhoods, cities
- **⏱️ Time Synchronization**: Precise timestamp alignment for any video recording
- **📊 Session Management**: Create, load, pause/resume, and manage recording sessions
- **📹 Universal Compatibility**: Works with any camera - GoPro, phone, DSLR, action cam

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
- **Recording Controls**: Start/Stop/Pause with session management
- **Weather Display**: Current temperature, wind conditions with direction
- **Frame Counter**: Live metadata collection count with duration calculation

### Session Management
- **Recent Sessions**: List view with frame counts, timestamps, completion status
- **Session Actions**: Load, Export, Delete with progress indicators
- **Smart Loading**: Continue previous sessions seamlessly

### Settings
- **Units Preference**: Imperial (mph, °F, feet) or Metric (km/h, °C, meters)
- **Dark Mode**: OLED-optimized true black theme for battery savings

## 🆕 Recent Updates

### Universal Camera Support (Latest)
- **Simplified workflow**: Manual camera control with automatic sensor data collection
- **Universal compatibility**: Works with any camera, action cam, or recording device
- **Optimized UI layout**: Clean, focused interface for sensor data monitoring
- **Enhanced reliability**: Removed complex BLE integration for maximum stability

### Data Collection Optimizations  
- **High-precision timestamps**: Millisecond accuracy for perfect video synchronization
- **Comprehensive sensor data**: GPS, weather, location, device orientation
- **UI performance improvements**: Real-time frame count updates with SharedPreferences caching

## 🛠️ Technical Specifications

### Hardware Requirements
- Android 8.0+ (API Level 26)
- GPS/Location services
- Internet connection (for weather/geocoding)
- Any camera or recording device

### Supported Recording Devices
- **Universal Compatibility**: Works with any camera that records video
- **GoPro Models**: All GoPro cameras (manual control)
- **Smartphone Cameras**: Built-in camera apps
- **Action Cameras**: Any brand with manual controls
- **Professional Cameras**: DSLRs, mirrorless, camcorders
- **Note**: No wireless connectivity required - pure sensor data collection approach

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
1. **Grant Permissions**: Location and Storage when prompted
2. **Set Units**: Choose Imperial or Metric in Settings  
3. **Start Recording**: Name your session and begin sensor data collection
4. **Use Any Camera**: Start recording with your preferred camera device

### Typical Workflow
1. **Open TrailSync** and wait for GPS lock
2. **Start Recording** with auto-generated or custom session name
3. **Start Camera** manually on your recording device
4. **Monitor Progress** with real-time frame count and sensor data
5. **Pause/Resume** as needed during activity
6. **Stop Camera** manually when finished
7. **Stop TrailSync Recording** to complete the session
8. **Export Data** for analysis and video synchronization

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
- **SensorManager**: GPS and device sensor collection
- **WeatherManager**: OpenWeatherMap API integration
- **LocationManager**: Reverse geocoding for address data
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
- **Android Team** for excellent development tools
- **Open Source Community** for inspiring this simplified approach

## 📞 Support

- **Issues**: [GitHub Issues](https://github.com/monteslu/TrailSync/issues)
- **Discussions**: [GitHub Discussions](https://github.com/monteslu/TrailSync/discussions)
- **Documentation**: [Wiki](https://github.com/monteslu/TrailSync/wiki)

---

**TrailSync** - Bringing precision data to your adventures! 🏔️📹📊