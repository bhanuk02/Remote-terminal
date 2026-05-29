
# Android App Quick Start

Get the Remote Terminal Android app running in 5 minutes!

## For Users

### Step 1: Install
1. Get the APK file
2. Enable "Install from Unknown Sources" on your Android device
3. Tap the APK to install

### Step 2: Connect
1. Make sure your terminal server is running: `npm start`
2. Find your server's IP address:
   ```bash
   # On server machine:
   ifconfig | grep "inet "  # macOS/Linux
   ipconfig                 # Windows
   ```
3. Open the Android app
4. Enter server URL: `http://YOUR_IP:3000`
5. Login with: `admin` / `secure123`

### Step 3: Use Terminal
- Type commands normally
- Use arrow buttons for navigation
- Menu (⋮) for reload, settings, logout

## For Developers

### Quick Build

```bash
cd android-app

# Open in Android Studio
# or

# Build from command line
./gradlew assembleDebug

# Install
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Troubleshooting

**Can't connect?**
- Check server is running
- Verify IP address is correct
- Ensure device and server on same network

**Can't login?**
- Default credentials: `admin` / `secure123`
- Check server logs for errors

**Terminal not working?**
- Tap reload in menu
- Clear app data and try again

## More Help

- Full documentation: [README.md](README.md)
- Build instructions: [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md)
- Main project: [../README.md](../README.md)
