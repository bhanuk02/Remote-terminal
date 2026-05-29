
# Android App for Remote Terminal

A native Android application has been created for the Remote Terminal project! This allows you to access your terminal server directly from your Android device.

## What's Included

The `android-app/` directory contains a complete Android Studio project with:

### Core Features
- ✅ **Native terminal emulator** - Custom-built with Canvas rendering (NEW!)
- ✅ **Direct WebSocket connection** - No WebView dependency
- ✅ **ANSI color support** - Full 16-color palette
- ✅ Secure login screen with credentials storage
- ✅ WebView terminal option (legacy mode)
- ✅ Mobile-optimized controls (arrow keys, Tab, Ctrl+C)
- ✅ Settings screen for server configuration
- ✅ Session management and auto-logout
- ✅ Supports Android 7.0+ (API 24+)

### Project Structure

```
android-app/
├── app/
│   ├── src/main/
│   │   ├── java/com/terminal/remoteshell/
│   │   │   ├── LoginActivity.kt              # Login screen
│   │   │   ├── NativeTerminalActivity.kt     # Native terminal (NEW!)
│   │   │   ├── TerminalView.kt               # Custom terminal view (NEW!)
│   │   │   ├── WebSocketManager.kt           # WebSocket client (NEW!)
│   │   │   ├── MainActivity.kt               # WebView terminal (legacy)
│   │   │   └── SettingsActivity.kt           # Settings
│   │   ├── res/
│   │   │   ├── layout/              # UI layouts
│   │   │   ├── menu/                # Menu definitions
│   │   │   ├── drawable/            # Icons and shapes (NEW!)
│   │   │   ├── values/              # Strings, themes, colors
│   │   │   └── xml/                 # Preferences and backup rules
│   │   └── AndroidManifest.xml      # App configuration
│   └── build.gradle                 # App dependencies
├── build.gradle                     # Project build configuration
├── settings.gradle                  # Module configuration
├── gradle.properties                # Gradle settings
├── README.md                        # Detailed app documentation
├── BUILD_INSTRUCTIONS.md            # Step-by-step build guide
├── NATIVE_TERMINAL.md               # Native terminal docs (NEW!)
└── QUICKSTART.md                    # Quick start guide
```

## Quick Start Guide

### For Users (Installing the App)

1. **Prerequisites**
   - Android device running Android 7.0 or higher
   - Your terminal server running and accessible on the network

2. **Get the APK**
   - Build it yourself (see below), or
   - Get a pre-built APK from your developer

3. **Install**
   - Transfer APK to your Android device
   - Enable "Install from Unknown Sources" in settings
   - Tap the APK file to install

4. **First Launch**
   - Open the app
   - Enter your server URL (e.g., `http://192.168.1.100:3000`)
   - Enter credentials (default: `admin` / `secure123`)
   - Tap Login

### For Developers (Building the App)

1. **Prerequisites**
   - Android Studio Arctic Fox or later
   - JDK 17+
   - Android SDK with Build Tools 34

2. **Open Project**
   ```bash
   cd android-app
   # Open this directory in Android Studio
   ```

3. **Build & Run**
   - Connect your Android device via USB (enable USB debugging)
   - Click the Run button (▶️) in Android Studio
   - Or build APK: `./gradlew assembleDebug`

4. **Detailed Instructions**
   - See [`android-app/BUILD_INSTRUCTIONS.md`](android-app/BUILD_INSTRUCTIONS.md)
   - See [`android-app/README.md`](android-app/README.md)

## How It Works

### Architecture

```
┌─────────────────┐
│  Android App    │
│  (WebView)      │
└────────┬────────┘
         │ HTTP/WebSocket
         │
┌────────▼────────┐
│  Node.js Server │
│  (Express + WS) │
└────────┬────────┘
         │
┌────────▼────────┐
│   node-pty      │
│  (Terminal)     │
└─────────────────┘
```

1. **Android App** - Native Kotlin app with WebView
2. **WebView** - Loads the terminal web interface
3. **Node.js Server** - Your existing Express server
4. **Terminal** - Full PTY terminal via node-pty

### Key Components

#### LoginActivity
- Handles user authentication
- Validates server connection
- Stores credentials securely
- Auto-login on subsequent launches

#### MainActivity
- Loads terminal interface in WebView
- Manages WebSocket connections
- Injects mobile-friendly CSS
- Provides menu options (reload, settings, logout)

#### SettingsActivity
- Configure server URL
- Update username
- View app version

### Security Features

- Credentials stored in SharedPreferences (encrypted on Android 6+)
- Session cookies managed by WebView
- HTTPS support (recommended for production)
- Certificate validation
- Auto-logout on connection issues

### Mobile Optimizations

- **Arrow Key Controls**: Floating buttons for terminal navigation
- **Responsive Layout**: Adapts to different screen sizes
- **Keyboard Management**: Proper soft keyboard handling
- **Touch-Friendly**: Large tap targets for mobile use
- **Material Design**: Native Android look and feel

## Configuration

### Server Setup

Ensure your Node.js server is accessible:

1. **Find Your Server IP**
   ```bash
   # macOS/Linux
   ifconfig | grep "inet " | grep -v 127.0.0.1
   
   # Windows
   ipconfig
   ```

2. **Use in Android App**
   - Server URL: `http://YOUR_IP:3000`
   - Example: `http://192.168.1.100:3000`

3. **Network Requirements**
   - Android device and server on same network, or
   - Port forwarding configured for remote access
   - Firewall allows port 3000

### App Configuration

Edit these files to customize:

- **App Name**: [`android-app/app/src/main/res/values/strings.xml`](android-app/app/src/main/res/values/strings.xml)
- **Theme Colors**: [`android-app/app/src/main/res/values/themes.xml`](android-app/app/src/main/res/values/themes.xml)
- **Package Name**: [`android-app/app/build.gradle`](android-app/app/build.gradle) (line 6)
- **Credentials**: Server-side in [`server.js`](server.js:25-26)

## Features Comparison

| Feature | Web App | Android App |
|---------|---------|-------------|
| Terminal Emulation | ✅ Full | ✅ Full (via WebView) |
| Authentication | ✅ Session | ✅ Persistent Login |
| Mobile Keyboard | ⚠️ Basic | ✅ Optimized |
| Arrow Keys | ✅ Desktop | ✅ On-Screen Buttons |
| Offline Access | ❌ | ❌ (requires server) |
| Native Feel | ❌ | ✅ Material Design |
| Installation | ❌ Not needed | ✅ APK Install |
| Auto-Start | ❌ | ✅ Saved Credentials |

## Troubleshooting

### Common Issues

#### "Connection Failed"
- **Check**: Server is running (`npm start`)
- **Check**: Server URL is correct
- **Check**: Device can reach server (ping test)
- **Solution**: Verify IP address and port

#### "Login Failed"
- **Check**: Using correct credentials
- **Check**: Server logs for errors
- **Solution**: Try `admin` / `secure123` (defaults)

#### "Terminal Not Loading"
- **Check**: JavaScript enabled (should be automatic)
- **Check**: WebView is updated
- **Solution**: Tap reload in menu

#### "Can't Type"
- **Check**: Terminal has focus
- **Solution**: Tap on terminal area
- **Solution**: Use arrow key controls for navigation

### Debug Mode

Enable WebView debugging:
1. Connect device via USB
2. Open Chrome on desktop
3. Navigate to `chrome://inspect`
4. Select your device and inspect WebView

## Production Deployment

### Before Release

1. **Change Default Credentials**
   - Update server-side in [`server.js`](server.js:25-26)
   - Document new credentials

2. **Enable HTTPS**
   - Configure SSL on server
   - Update Android app to use `https://`
   - Disable cleartext traffic in AndroidManifest

3. **Sign APK**
   - Generate release keystore
   - Configure signing in build.gradle
   - Build release APK: `./gradlew assembleRelease`

4. **Test Thoroughly**
   - Test on multiple devices
   - Test different Android versions
   - Test various network conditions

### Distribution Options

1. **Direct APK**
   - Share APK file directly
   - Users enable "Unknown Sources"
   - Simple but no auto-updates

2. **Google Play Store**
   - Create developer account ($25 one-time)
   - Follow Play Store guidelines
   - Auto-updates for users

3. **Enterprise Distribution**
   - MDM solution deployment
   - Internal app stores
   - Better for corporate environments

## Future Enhancements

Possible improvements:

- [ ] Native terminal emulator (no WebView)
- [ ] SSH key authentication
- [ ] Multiple server profiles
- [ ] Biometric authentication
- [ ] Offline command history
- [ ] Copy/paste improvements
- [ ] Split-screen support
- [ ] Tablet optimization
- [ ] Landscape mode enhancements

## Technical Details

### Dependencies

- **AndroidX**: Modern Android libraries
- **Material Components**: UI components
- **WebKit**: WebView support
- **OkHttp**: HTTP client
- **Gson**: JSON parsing

### Build Configuration

- **Min SDK**: 24 (Android 7.0)
- **Target SDK**: 34 (Android 14)
- **Compile SDK**: 34
- **Build Tools**: 34.0.0
- **Java**: 21
- **Kotlin**: 1.9.22 (JVM Target: 21)
- **Gradle**: 9.1

### File Sizes

- **Debug APK**: ~5-6 MB
- **Release APK**: ~3-4 MB (with ProGuard)
- **Installed Size**: ~8-10 MB

## Resources

### Documentation
- [Android App README](android-app/README.md)
- [Build Instructions](android-app/BUILD_INSTRUCTIONS.md)
- [Main Project README](README.md)

### External Links
- [Android Developer Docs](https://developer.android.com/)
- [Kotlin Language](https://kotlinlang.org/)
- [Material Design](https://material.io/)
- [WebView Guide](https://developer.android.com/guide/webapps/webview)

## Support

### Getting Help

1. **Build Issues**: Check [BUILD_INSTRUCTIONS.md](android-app/BUILD_INSTRUCTIONS.md)
2. **App Usage**: Check [android-app/README.md](android-app/README.md)
3. **Server Issues**: Check main [README.md](README.md)

### Contributing

To contribute to the Android app:

1. Fork the repository
2. Make changes in `android-app/` directory
3. Test on multiple devices
4. Submit pull request with description

## License

Same as main project: ISC

## Credits

- Built with Android Studio and Kotlin
- Uses WebView for terminal interface
- Integrates with existing Node.js backend
- Terminal powered by xterm.js and node-pty
