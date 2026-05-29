
# Changelog

## Version 1.0.0 (2026-05-29)

### Initial Release

#### Features
- Native Android app with Material Design
- Secure login with credential persistence
- Full WebView-based terminal interface
- Mobile-optimized controls (on-screen arrow keys)
- Settings screen for server configuration
- Session management and auto-logout
- WebSocket support for real-time terminal communication
- Auto-reconnect functionality

#### Technical Specifications
- **Minimum SDK**: 24 (Android 7.0 Nougat)
- **Target SDK**: 34 (Android 14)
- **Compile SDK**: 34
- **Java Version**: 21
- **Kotlin**: 1.9.22 with JVM Target 21
- **Gradle**: 9.1

#### Build Requirements
- Android Studio Arctic Fox or later
- JDK 21 or later
- Android SDK 34

#### Dependencies
- AndroidX Core KTX 1.12.0
- AppCompat 1.6.1
- Material Components 1.11.0
- ConstraintLayout 2.1.4
- WebKit 1.9.0
- Preference KTX 1.2.1
- OkHttp 4.12.0
- Gson 2.10.1

#### Known Limitations
- Requires active network connection to terminal server
- WebView-based (not native terminal emulator)
- Copy/paste functionality limited by WebView
- No offline mode

#### Security Features
- Encrypted credential storage (Android 6.0+)
- Session cookie management
- HTTPS support ready
- Cleartext traffic allowed for development (should be disabled in production)
