# TrailSync - Project Specification v2.0

**Last Updated**: August 2025  
**Status**: Production Ready

## 📋 Project Overview

TrailSync is a comprehensive Android application that synchronizes GoPro video recordings with high-precision smartphone sensor metadata. The app captures GPS, weather, and environmental data at 10Hz frequency while automatically controlling GoPro recording via Bluetooth LE.

### Core Value Proposition
- **Precision Synchronization**: Millisecond-accurate alignment between video and sensor data
- **Automated Workflow**: Seamless GoPro integration with minimal user intervention
- **Rich Metadata**: Comprehensive environmental and location data for every frame
- **Professional Export**: Industry-standard JSON format for analysis and post-processing

## 🎯 Feature Specification

### 1. GoPro Integration
**Status**: ✅ Complete
- **Bluetooth LE Communication**: Automatic device discovery and pairing
- **Synchronized Recording Control**: Start/stop video recording from app
- **Real-time Status**: Battery level, recording state, current filename
- **Time Synchronization**: Precise timestamp offset calculation and application
- **Supported Models**: Hero 9, 10, 11, 12 (Bluetooth LE enabled)

### 2. Sensor Data Collection
**Status**: ✅ Complete
- **GPS Tracking**: 10Hz precision location capture
  - Latitude/Longitude with 6-decimal precision
  - Altitude, speed, bearing, accuracy indicators
  - Timestamp synchronization with video
- **Weather Integration**: OpenWeatherMap API
  - Temperature, wind speed/direction, weather conditions
  - Intelligent polling based on location changes
- **Address Resolution**: Nominatim reverse geocoding
  - Road, neighborhood, city, state, country
  - Smart caching to reduce API calls

### 3. Session Management
**Status**: ✅ Complete
- **Smart Session Creation**: Auto-generated names with city + timestamp
- **Session Loading**: Resume previous sessions for continued recording
- **Pause/Resume**: Flexible recording control with state persistence
- **Session History**: Complete list of all recording sessions
- **Session Actions**: Load, Export, Delete with confirmation dialogs

### 4. User Interface
**Status**: ✅ Complete
- **Material 3 Design**: Modern Android UI with proper theming
- **Dark Mode**: OLED-optimized true black theme for battery efficiency
- **Responsive Layout**: Optimized for various screen sizes
- **Real-time Updates**: Live sensor data and recording status
- **Navigation Menu**: Clean hamburger menu with logical organization
- **Settings Screen**: Imperial/Metric units toggle with persistence

### 5. Data Export
**Status**: ✅ Complete
- **JSON Format**: Structured metadata with session information
- **ZIP Compression**: Efficient packaging for large datasets
- **Progress Tracking**: Real-time export progress with status updates
- **File Management**: Automatic saving to Downloads folder
- **Timestamp Naming**: Unique filenames with creation timestamp

### 6. Performance & Reliability
**Status**: ✅ Complete
- **Background Service**: Continues recording when app is backgrounded
- **Battery Optimization**: Low-priority notifications, efficient wake lock usage
- **Memory Management**: SharedPreferences caching for UI performance
- **Error Handling**: Comprehensive exception handling with user feedback
- **Data Integrity**: Atomic operations and transaction safety

## 🏗️ Architecture Specification

### Application Architecture
- **Pattern**: MVVM (Model-View-ViewModel)
- **UI Framework**: Jetpack Compose
- **Database**: Room (SQLite)
- **Async Operations**: Kotlin Coroutines + StateFlow
- **Dependency Injection**: Manual (lightweight approach)

### Key Components

#### TrailSyncService (Background Service)
- **Purpose**: Continuous data collection and GoPro management
- **Lifecycle**: Foreground service with notification
- **Data Collection**: 10Hz timer-based metadata capture
- **State Management**: SharedPreferences for UI synchronization

#### MainViewModel (UI State Management)
- **Purpose**: Coordinate UI state and business logic
- **Data Flows**: StateFlow for reactive UI updates
- **Operations**: Session management, export handling, permission control

#### GoProManager (Hardware Integration)
- **Purpose**: Bluetooth LE communication with GoPro devices
- **Features**: Device discovery, connection management, recording control
- **Synchronization**: Time offset calculation and application

#### TrailSyncRepository (Data Layer)
- **Purpose**: Database abstraction and data operations
- **Operations**: CRUD operations for sessions and metadata
- **Export**: JSON generation and file management

### Database Schema

#### Session Table
```sql
CREATE TABLE sessions (
    sessionId TEXT PRIMARY KEY,
    sessionName TEXT NOT NULL,
    startTime INTEGER NOT NULL,
    endTime INTEGER,
    deviceMake TEXT,
    deviceModel TEXT,
    isPaused BOOLEAN DEFAULT 0,
    lastLoaded INTEGER
);
```

#### MetadataEntry Table
```sql
CREATE TABLE metadata_entries (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    sessionId TEXT NOT NULL,
    timestamp INTEGER NOT NULL,
    -- GPS fields
    latitude REAL,
    longitude REAL,
    altitude REAL,
    speed REAL,
    accuracy REAL,
    -- Weather fields
    weatherTemperature REAL,
    weatherWindSpeed REAL,
    weatherWindDirection REAL,
    -- GoPro fields
    goProFilename TEXT,
    goProSyncOffset INTEGER,
    goProBattery INTEGER,
    -- Additional fields...
    FOREIGN KEY(sessionId) REFERENCES sessions(sessionId)
);
```

## 📊 Data Format Specification

### Export JSON Structure
```json
{
  "session": {
    "id": "uuid-string",
    "name": "session-name",
    "startTime": 1234567890000,
    "endTime": 1234567895000,
    "device": "Manufacturer Model",
    "frameCount": 500
  },
  "metadata": [
    {
      "timestamp": 1234567890000,
      "gps": {
        "latitude": 40.123456,
        "longitude": -74.123456,
        "altitude": 123.45,
        "speed": 5.5,
        "accuracy": 3.2,
        "direction": 180.0,
        "timestamp": 1234567890000
      },
      "weather": {
        "temperature": 22.5,
        "temperatureUnit": "°C",
        "windSpeed": 10.2,
        "windSpeedUnit": "km/h",
        "windDirection": 180,
        "weatherCode": 800,
        "fetchedAt": 1234567890000
      },
      "location": {
        "road": "Main Street",
        "neighborhood": "Downtown",
        "city": "City Name",
        "state": "State",
        "country": "Country",
        "fetchedAt": 1234567890000
      },
      "goPro": {
        "filename": "GX010123.MP4",
        "syncOffset": 1500,
        "battery": 85,
        "isRecording": true,
        "timestamp": 1234567890000
      }
    }
  ]
}
```

## ⚙️ Configuration Specification

### App Settings
- **Units Preference**: Imperial/Metric toggle
  - Imperial: mph, °F, feet
  - Metric: km/h, °C, meters
  - Affects display only, not data storage
- **Theme**: Automatic dark/light mode with OLED optimization

### Service Configuration
- **Collection Frequency**: 10Hz (100ms intervals)
- **Notification Priority**: LOW (non-intrusive)
- **Wake Lock**: PARTIAL_WAKE_LOCK for background operation

### API Integration
- **Weather**: OpenWeatherMap (requires API key)
- **Geocoding**: Nominatim (public service, rate-limited)

## 🔧 Build & Deployment Specification

### Development Environment
- **Android Studio**: Hedgehog (2023.1.1) or newer
- **Kotlin**: 1.9.20+
- **Gradle**: 8.0+
- **Target SDK**: 34 (Android 14)
- **Minimum SDK**: 26 (Android 8.0)

### Dependencies
```kotlin
// Core Android
implementation "androidx.core:core-ktx:1.12.0"
implementation "androidx.lifecycle:lifecycle-runtime-ktx:2.7.0"

// Compose UI
implementation "androidx.compose.ui:ui:1.5.4"
implementation "androidx.compose.material3:material3:1.1.2"
implementation "androidx.activity:activity-compose:1.8.1"

// Database
implementation "androidx.room:room-runtime:2.6.0"
implementation "androidx.room:room-ktx:2.6.0"
kapt "androidx.room:room-compiler:2.6.0"

// Networking
implementation "com.squareup.retrofit2:retrofit:2.9.0"
implementation "com.squareup.retrofit2:converter-gson:2.9.0"

// Bluetooth LE
// (Android built-in APIs)
```

### Build Configuration
```kotlin
android {
    compileSdk 34
    defaultConfig {
        applicationId "com.monteslu.trailsync"
        minSdk 26
        targetSdk 34
        versionCode 1
        versionName "1.0"
    }
    buildFeatures {
        compose true
    }
    composeOptions {
        kotlinCompilerExtensionVersion "1.5.4"
    }
}
```

## 🧪 Testing Specification

### Test Coverage Areas
- **Unit Tests**: Repository, ViewModel, data transformations
- **Integration Tests**: Database operations, API calls
- **UI Tests**: Compose components, navigation flows
- **Bluetooth Tests**: Mock GoPro communication
- **Service Tests**: Background operation, notification handling

### Performance Benchmarks
- **Battery Usage**: < 5% per hour during recording
- **Memory Usage**: < 100MB during active recording
- **Database Performance**: < 100ms for metadata insertion
- **UI Responsiveness**: < 16ms frame rendering

## 🚀 Future Roadmap

### Phase 1 Enhancements (Next Release)
- **Multiple GoPro Support**: Connect to multiple cameras simultaneously
- **Cloud Backup**: Optional Google Drive/Dropbox integration
- **Advanced Analytics**: Real-time charts and statistics
- **Custom Data Fields**: User-defined metadata fields

### Phase 2 Features
- **Video Preview**: Live GoPro stream within app
- **Route Visualization**: GPS track mapping
- **Sharing Integration**: Direct social media posting
- **Wear OS Support**: Smartwatch companion app

### Phase 3 Expansion
- **Cross-Platform**: iOS version development
- **Professional Tools**: Advanced export formats (CSV, KML, GPX)
- **API Integration**: Third-party analysis platform support
- **Enterprise Features**: Fleet management, bulk operations

## 📋 Quality Assurance

### Code Quality Standards
- **Kotlin Style Guide**: Official Android conventions
- **Architecture**: Clean Architecture principles
- **Error Handling**: Comprehensive exception management
- **Documentation**: KDoc for all public APIs
- **Version Control**: Git with conventional commits

### Performance Requirements
- **Startup Time**: < 2 seconds cold start
- **Memory Leaks**: Zero tolerance policy
- **ANR Prevention**: All blocking operations on background threads
- **Battery Life**: Minimal impact on device battery

### Security Considerations
- **Data Privacy**: All data stored locally by default
- **Permissions**: Minimal required permissions only
- **API Security**: Secure API key management
- **User Control**: Complete data ownership and control

---

**Project Status**: Production Ready ✅  
**Maintainer**: Development Team  
**License**: MIT License