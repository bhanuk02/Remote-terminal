
# Termux Terminal Emulator Integration

This document describes the integration of the Termux terminal emulator library into the Android app.

## Required Dependencies

Add the following dependencies to your `android-app/app/build.gradle` file in the `dependencies` section:

```gradle
dependencies {
    // Existing dependencies...
    implementation 'com.squareup.okhttp3:okhttp:4.12.0'
    
    // Termux Terminal Emulator (same library used by Termux app)
    implementation 'com.termux:terminal-view:0.118.0'
    implementation 'com.termux:terminal-emulator:0.118.0'
    
    // Other dependencies...
}
```

### Alternative: Manual Maven Repository Configuration

If the dependencies above don't resolve automatically, add the following repository to your `build.gradle` (Project level):

```gradle
allprojects {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}
```

Or in `settings.gradle` (for newer Android projects):

```gradle
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}
```

## What Was Changed

### 1. New TermuxTerminalView Wrapper
Created `TermuxTerminalView.kt` that wraps the Termux terminal emulator library. This provides:
- Full VT100/xterm terminal emulation
- Proper ANSI escape sequence support
- Arrow keys, function keys, and all special keys working correctly
- Same terminal experience as the Termux app

### 2. Updated Layout
Modified `activity_native_terminal.xml` to use `TermuxTerminalView` instead of the custom `TerminalView`.

### 3. Updated Activity
Modified `NativeTerminalActivity.kt` to add a size change listener for proper terminal resizing.

## Features

The Termux terminal emulator provides:
- **Full xterm/VT100 emulation**: All terminal features work correctly
- **ANSI color support**: 256 colors and true color
- **Arrow keys**: Up, down, left, right keys work properly for navigation and command history
- **Function keys**: F1-F12, Home, End, Page Up, Page Down all work
- **Ctrl sequences**: Ctrl+C, Ctrl+Z, and other control combinations
- **Mouse support**: Click and drag selection
- **Unicode support**: Full UTF-8 character support
- **Scrollback buffer**: Maintains terminal history
- **Clean UI**: Same polished UI as Termux

## Testing

After adding the dependencies:
1. Sync your Gradle project
2. Build and run the app
3. Connect to your server
4. Test arrow keys for command history navigation
5. Test Ctrl+C to interrupt commands
6. Test scrolling through output
7. Test all keyboard shortcuts

## Troubleshooting

### If dependencies don't resolve:
1. Check your internet connection
2. Invalidate caches and restart Android Studio
3. Try adding JitPack repository (see above)
4. Check Gradle sync output for specific errors

### If terminal doesn't display properly:
1. Check logcat for any errors
2. Ensure the terminal view has proper layout constraints
3. Verify WebSocket connection is working

### If keyboard input doesn't work:
1. Tap on the terminal to focus it
2. Check if the soft keyboard appears
3. Verify the `onKeyListener` is properly connected
