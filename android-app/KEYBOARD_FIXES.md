
# Keyboard and Command History Fixes

## Changes Made

### 1. Keyboard Visibility
- Added automatic keyboard display on terminal touch
- Added automatic keyboard display on terminal initialization
- Added keyboard show in menu option
- Terminal now properly requests focus and shows keyboard

### 2. Backspace Handling
- Backspace now erases the character at cursor position
- Prevents character remnants when deleting

### 3. Character Overwrites
- Fixed character writing to properly handle cursor position
- Characters now overwrite correctly at cursor position

## Testing the Fixes

### Test Keyboard:
1. Open the terminal
2. Keyboard should appear automatically
3. If not, tap on the terminal screen
4. If still not showing, use menu → Keyboard option

### Test Command History:
The command history issue ("python3" becoming "claude3") happens because:

1. **Server-side behavior**: When you press Up arrow, your shell (bash/zsh) should:
   - Send `\r` (carriage return) to move cursor to start
   - Send escape sequence to clear line: `\u001b[K` or `\u001b[2K`
   - Send the previous command text

2. **Terminal behavior**: The terminal should:
   - Move cursor to column 0 on `\r`
   - Clear from cursor to end on `\u001b[K`
   - Write new text at cursor position

### Debugging Command History

If command history still shows corruption, check what escape sequences the server is sending:

1. Enable debug logging in `ImprovedTerminalView.kt`
2. Add this at the start of `processOutput()`:
   ```kotlin
   android.util.Log.d("Terminal", "Received: ${data.replace("\u001b", "ESC").replace("\r", "\\r").replace("\n", "\\n")}")
   ```

3. Watch logcat while using up arrow to see what sequences are sent

### Expected Sequence for Command History:
When pressing Up arrow, you should see something like:
```
ESC[K        (clear line from cursor)
\r           (move cursor to start)
python3      (previous command)
```

OR:
```
\r           (move cursor to start)
ESC[K        (clear line)
python3      (previous command)
```

## Potential Server-Side Fix

If the server isn't sending proper clear sequences, you may need to modify how the server handles terminal input. The server should be using a proper PTY (pseudo-terminal) that handles readline properly.

## Quick Test Commands

1. Type: `echo hello`
2. Press Enter
3. Press Up arrow
4. Should show: `echo hello` (not mixed text)
5. Press Down arrow
6. Should clear to empty line

If step 4 shows mixed text, the server isn't sending proper escape sequences.

## Alternative Fix: Force Line Clear on Carriage Return

If the server doesn't send proper escape sequences, we can add a workaround in the terminal to clear the line when it detects command history patterns. However, this is not ideal as it may interfere with other terminal operations.

Let me know if the issue persists and I can add additional handling.
