
# Android App Build Instructions

Quick guide to build and install the Remote Terminal Android app.

## Prerequisites

1. **Install Android Studio**
   - Download from: https://developer.android.com/studio
   - Install with default settings

2. **Install JDK 21 or later**
   - Android Studio usually includes this
   - Or download from: https://www.oracle.com/java/technologies/downloads/
   - Or use OpenJDK: https://adoptium.net/

## Quick Start

### Method 1: Using Android Studio (Recommended)

1. **Open Project**
   ```bash
   # Navigate to the android-app directory
   cd android-app
   ```
   - Launch Android Studio
   - Click "Open" and select the `android-app` folder
   - Wait for Gradle sync to complete

2. **Connect Device or Start Emulator**
   - **Physical Device**: 
     - Enable USB Debugging on your phone
     - Connect via USB
     - Accept debugging prompt on phone
   - **Emulator**: 
     - Click "Device Manager" in Android Studio
     - Create a new virtual device (Pixel 5 recommended)

3. **Run the App**
   - Click the green "Run" button (▶️)
   - Or press `Shift + F10`
   - Select your device/emulator
   - App will build and install automatically

### Method 2: Command Line

1. **Initial Setup**
   ```bash
   cd android-app
   
   # Create local.properties file
   echo "sdk.dir=/Users/YourUsername/Library/Android/sdk" > local.properties
   # For Windows: echo sdk.dir=C:\\Users\\YourUsername\\AppData\\Local\\Android\\Sdk > local.properties
   # For Linux: echo "sdk.dir=/home/YourUsername/Android/Sdk" > local.properties
   ```

2. **Build Debug APK**
   ```bash
   # macOS/Linux
   ./gradlew assembleDebug
   
   # Windows
   gradlew.bat assembleDebug
   ```

3. **Install on Device**
   ```bash
   # Install to connected device
   adb install app/build/outputs/apk/debug/app-debug.apk
   
   # Or if multiple devices connected
   adb -s DEVICE_ID install app/build/outputs/apk/debug/app-debug.apk
   ```

## Configuration

### Setting Up Your Server URL

Before running the app, ensure your Node.js server is running:

1. **Start the server** (in the main project directory):
   ```bash
   npm start
   ```

2. **Find your server's IP address**:
   
   **macOS/Linux:**
   ```bash
   ifconfig | grep "inet " | grep -v 127.0.0.1
   # Look for something like: inet 192.168.1.100
   ```
   
   **Windows:**
   ```bash
   ipconfig
   # Look for IPv4 Address under your active network adapter
   ```

3. **In the Android app**:
   - Enter: `http://YOUR_IP:3000`
   - Example: `http://192.168.1.100:3000`
   - Username: `admin`
   - Password: `secure123`

## Troubleshooting

### Gradle Sync Failed

**Issue**: "Could not resolve dependencies"

**Solution**:
```bash
# Clear Gradle cache
rm -rf ~/.gradle/caches/

# Or in Android Studio: File → Invalidate Caches → Invalidate and Restart
```

### SDK Not Found

**Issue**: "SDK location not found"

**Solution**:
1. Create `local.properties` file in `android-app/` directory
2. Add line: `sdk.dir=/path/to/your/android/sdk`
3. Find SDK path in Android Studio: Tools → SDK Manager → Android SDK Location

### Build Tools Version Error

**Issue**: "Failed to find Build Tools revision X.X.X"

**Solution**:
1. Open Android Studio
2. Tools → SDK Manager
3. SDK Tools tab
4. Check "Show Package Details"
5. Install the required build tools version

### Device Not Detected

**Issue**: `adb devices` shows no devices

**Solution**:
```bash
# Restart adb
adb kill-server
adb start-server

# Check connection
adb devices
```

For Android device:
1. Enable Developer Options (tap Build Number 7 times)
2. Enable USB Debugging
3. Accept debugging prompt when connecting

### App Installation Failed

**Issue**: "INSTALL_FAILED_UPDATE_INCOMPATIBLE"

**Solution**:
```bash
# Uninstall existing app
adb uninstall com.terminal.remoteshell

# Reinstall
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Building Release APK

For production deployment:

1. **Generate Keystore**
   ```bash
   keytool -genkey -v -keystore release-key.jks \
           -keyalg RSA -keysize 2048 -validity 10000 \
           -alias release
   ```

2. **Configure Signing** (in `app/build.gradle`):
   ```gradle
   android {
       signingConfigs {
           release {
               storeFile file("../release-key.jks")
               storePassword "your_password"
               keyAlias "release"
               keyPassword "your_password"
           }
       }
       buildTypes {
           release {
               signingConfig signingConfigs.release
               minifyEnabled true
           }
       }
   }
   ```

3. **Build**
   ```bash
   ./gradlew assembleRelease
   
   # Output: app/build/outputs/apk/release/app-release.apk
   ```

## Gradle Wrapper Setup

If `gradlew` is missing:

```bash
# Install Gradle (if not already installed)
# macOS:
brew install gradle

# Linux:
sudo apt-get install gradle

# Then generate wrapper
gradle wrapper
```

## Testing

### Run Unit Tests
```bash
./gradlew test
```

### Run Instrumented Tests
```bash
./gradlew connectedAndroidTest
```

### Generate Test Coverage Report
```bash
./gradlew jacocoTestReport
```

## Common Commands

```bash
# Clean build
./gradlew clean

# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease

# Install debug APK
./gradlew installDebug

# Uninstall app
./gradlew uninstallDebug

# Run lint checks
./gradlew lint

# List all tasks
./gradlew tasks
```

## Gradle & Java Compatibility

This project uses:
- **Gradle 9.1** (supports Java 8-21)
- **Java 21** (required)
- **Android Gradle Plugin 8.7.3**

If you encounter Gradle version issues, the wrapper will automatically download the correct version on first build.

## IDE Setup

### Android Studio Recommendations

1. **Install Kotlin Plugin** (usually included)
2. **Enable Auto-Import** for dependencies
3. **Set up Code Style**: 
   - Settings → Editor → Code Style → Kotlin
   - Set from: Kotlin Style Guide

### VS Code (Alternative)

While Android Studio is recommended, you can also use VS Code:

1. Install extensions:
   - Kotlin Language
   - Android iOS Emulator
   - Gradle for Java

2. Configure paths in `.vscode/settings.json`:
   ```json
   {
     "android.sdk": "/path/to/android/sdk",
     "java.home": "/path/to/jdk"
   }
   ```

## Project Structure

```
android-app/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/           # Kotlin source files
│   │   │   ├── res/            # Resources (layouts, strings, etc.)
│   │   │   └── AndroidManifest.xml
│   │   ├── test/               # Unit tests
│   │   └── androidTest/        # Instrumented tests
│   ├── build.gradle            # App-level build configuration
│   └── proguard-rules.pro      # ProGuard rules
├── gradle/
│   └── wrapper/                # Gradle wrapper files
├── build.gradle                # Project-level build configuration
├── settings.gradle             # Project settings
└── local.properties            # SDK location (not in VCS)
```

## Next Steps

After successful build:

1. **Configure Server**: Ensure your terminal server is accessible
2. **Test Connection**: Try logging in with default credentials
3. **Customize**: Modify themes, strings, or layouts as needed
4. **Deploy**: Build release APK for distribution

## Resources

- [Android Developer Guide](https://developer.android.com/guide)
- [Kotlin Documentation](https://kotlinlang.org/docs/home.html)
- [Gradle User Manual](https://docs.gradle.org/current/userguide/userguide.html)
- [Main Project README](../README.md)

## Support

For build issues:
1. Check Android Studio's Build Output panel
2. Review Gradle console logs
3. Search error messages online
4. Check the main [README.md](README.md) for app usage help
