
# Remote Terminal - Android App

Native Android application for the Remote Terminal web interface. This app provides a WebView-based interface to connect to your Node.js terminal server.

## Features

- ✅ **Native Android app** with Material Design
- ✅ **Secure login** with credentials saved locally
- ✅ **Full terminal support** via WebView
- ✅ **Mobile-optimized** with arrow key controls
- ✅ **Settings screen** for server configuration
- ✅ **Auto-reconnect** functionality
- ✅ **Supports Android 7.0+** (API 24+)

## Requirements

- Android Studio Arctic Fox or later
- Android SDK 34
- JDK 21 or later
- Minimum Android 7.0 (API 24)
- Target Android 14 (API 34)

## Installation

### Option 1: Build from Source

1. **Clone or copy the android-app directory**

2. **Open in Android Studio**
   - Open Android Studio
   - Select "Open an Existing Project"
   - Navigate to the `android-app` directory
   - Click "OK"

3. **Sync Gradle**
   - Android Studio will automatically sync Gradle dependencies
   - If not, click "File" → "Sync Project with Gradle Files"

4. **Build the APK**
   - Click "Build" → "Build Bundle(s) / APK(s)" → "Build APK(s)"
   - Or use command line:
     ```bash
     cd android-app
     ./gradlew assembleDebug
     ```

5. **Install on Device**
   - Connect your Android device via USB (with USB debugging enabled)
   - Click "Run" → "Run 'app'" in Android Studio
   - Or install the APK manually:
     ```bash
     adb install app/build/outputs/apk/debug/app-debug.apk
     ```

### Option 2: Direct APK Installation

If you have the APK file:

1. Transfer the APK to your Android device
2. Enable "Install from Unknown Sources" in device settings
3. Open the APK file and install

## Configuration

### First Launch

1. **Launch the app** - You'll see the login screen
2. **Enter server details**:
   - **Server URL**: Your terminal server URL (e.g., `http://192.168.1.100:3000`)
   - **Username**: `admin` (default)
   - **Password**: `secure123` (default)
3. **Tap Login** - The app will connect to your server

### Finding Your Server IP

On your server machine (where the Node.js app is running):

**macOS/Linux:**
```bash
# Find local IP
ifconfig | grep "inet " | grep -v 127.0.0.1

# Or
hostname -I
```

**Windows:**
```bash
ipconfig
```

Use this IP address in the Android app: `http://YOUR_IP:3000`

### Network Requirements

- Ensure your Android device and server are on the **same network**
- Or configure port forwarding if accessing over the internet
- The server must be accessible from your Android device

## Usage

### Main Terminal Screen

- The WebView loads your terminal interface
- All keyboard input works through the on-screen keyboard
- **Arrow keys** are available at the bottom-right for navigation
- Use the **menu** (three dots) for additional options

### Menu Options

- **Reload**: Refresh the terminal connection
- **Settings**: Change server URL or username
- **Logout**: Clear saved credentials and return to login

### Settings

Access via the menu to modify:
- Server URL
- Username
- App version info

## Project Structure

```
android-app/
├── app/
│   ├── src/
│   │   └── main/
│   │       ├── java/com/terminal/remoteshell/
│   │       │   ├── LoginActivity.kt       # Login screen
│   │       │   ├── MainActivity.kt        # Terminal WebView
│   │       │   └── SettingsActivity.kt    # Settings screen
│   │       ├── res/
│   │       │   ├── layout/               # UI layouts
│   │       │   ├── menu/                 # Menu definitions
│   │       │   ├── values/               # Strings, themes
│   │       │   └── xml/                  # Preferences, backup rules
│   │       └── AndroidManifest.xml
│   ├── build.gradle                      # App dependencies
│   └── proguard-rules.pro               # ProGuard configuration
├── build.gradle                          # Project configuration
├── settings.gradle                       # Module settings
└── README.md                            # This file
```

## Features Explained

### WebView Integration

The app uses Android WebView to display the terminal interface:
- Full JavaScript support for xterm.js
- WebSocket support for real-time communication
- Cookie management for session handling
- Mobile-optimized CSS injection

### Security

- Credentials stored in SharedPreferences (encrypted on Android 6.0+)
- Session cookies managed by WebView
- HTTPS support (configure your server accordingly)
- Cleartext traffic allowed for development (disable in production)

### Mobile Optimizations

- Arrow key controls injected for mobile devices
- Terminal resizing for different screen sizes
- Soft keyboard support with proper window adjustment
- Material Design theme matching terminal colors

## Troubleshooting

### Connection Failed

- **Check server is running**: Ensure your Node.js server is active
- **Verify IP address**: Make sure you're using the correct server IP
- **Check network**: Device and server must be on same network
- **Firewall**: Ensure port 3000 is not blocked

### Login Issues

- **Verify credentials**: Default is `admin` / `secure123`
- **Server logs**: Check server console for error messages
- **Clear app data**: Settings → Apps → Remote Terminal → Clear Data

### Terminal Not Loading

- **Enable JavaScript**: Already enabled in WebView settings
- **Check server URL**: Must include `http://` or `https://`
- **WebView updates**: Ensure Android System WebView is updated
- **Reload**: Use the reload button in the menu

### Can't Type in Terminal

- **Focus issue**: Tap on the terminal area
- **Keyboard not showing**: Tap the terminal again
- **Arrow keys**: Use the floating arrow buttons if needed

## Building for Production

### Generate Signed APK

1. **Create keystore** (first time only):
   ```bash
   keytool -genkey -v -keystore release-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias release
   ```

2. **Configure signing in `app/build.gradle`**:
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
               proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
           }
       }
   }
   ```

3. **Build release APK**:
   ```bash
   ./gradlew assembleRelease
   ```

### Security Recommendations

For production use:

1. **Disable cleartext traffic** in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml:17):
   ```xml
   android:usesCleartextTraffic="false"
   ```

2. **Use HTTPS** for server connection

3. **Implement certificate pinning** for added security

4. **Enable ProGuard** for code obfuscation (already configured)

## Dependencies

- **AndroidX Core**: Core Android libraries
- **Material Components**: Material Design UI components
- **WebKit**: WebView support
- **OkHttp**: HTTP client for login requests
- **Gson**: JSON parsing
- **Preference**: Settings UI

## Compatibility

- **Minimum SDK**: 24 (Android 7.0 Nougat)
- **Target SDK**: 34 (Android 14)
- **Compile SDK**: 34
- **Java Version**: 21
- **Kotlin JVM Target**: 21
- **Gradle**: 9.1

Tested on:
- Android 7.0+
- Various screen sizes (phones and tablets)
- Different Android manufacturers

## Known Issues

- **Keyboard overlapping**: Use `adjustResize` window mode (already configured)
- **WebSocket reconnection**: May require manual reload on connection loss
- **Copy/Paste**: Limited by WebView implementation

## Future Enhancements

- [ ] Native terminal emulator (without WebView)
- [ ] SSH key authentication support
- [ ] Multiple server profiles
- [ ] Dark/Light theme toggle
- [ ] Fingerprint/biometric authentication
- [ ] Connection status notifications
- [ ] Command history persistence

## License

ISC

## Support

For issues related to:
- **Android app**: Check this README
- **Server setup**: See main project [README.md](../README.md)
- **Terminal functionality**: Refer to server documentation

## Development

### Debug Build

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

### View Logs

```bash
adb logcat | grep RemoteTerminal
```

### Enable WebView Debugging

Already enabled in debug builds. Access via Chrome DevTools:
1. Open `chrome://inspect` in desktop Chrome
2. Connect Android device via USB
3. Select your device and inspect the WebView

## Credits

Built for the Remote Terminal project using:
- [xterm.js](https://xtermjs.org/) - Terminal emulator
- [node-pty](https://github.com/microsoft/node-pty) - PTY support
- Android WebView for mobile integration
