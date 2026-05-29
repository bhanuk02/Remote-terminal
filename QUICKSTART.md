# 🚀 Quick Start Guide - Remote Terminal Access

## 📋 Prerequisites

✅ Relay server deployed at: `https://relay-service-x0uz.onrender.com`
✅ Local terminal server code ready
✅ Android app with OkHttp library

## 🖥️ Starting the System

### Step 1: Start Local Terminal Server

Open Terminal 1:
```bash
cd /Users/bhanu.kandregula@grofers.com/Downloads/pp
npm start
```

**Expected output:**
```
Server listening on port 3000
```

Keep this terminal running!

---

### Step 2: Start Relay Client (Connect to Render)

Open Terminal 2:
```bash
cd /Users/bhanu.kandregula@grofers.com/Downloads/pp
RELAY_SERVER=wss://relay-service-x0uz.onrender.com node relay-client.js
```

**Expected output:**
```
🌉 Terminal Relay Client
========================
Relay Server: wss://relay-service-x0uz.onrender.com
Local Server: ws://localhost:3000
Terminal ID: terminal-1780054542820

✅ Connected to relay server

═══════════════════════════════════════════════════════════
✅ Terminal Successfully Registered!
═══════════════════════════════════════════════════════════

📱 Terminal ID: terminal-1780054542820
🔑 Secret Key:  850327121d2977875492f5e28391a796ab936655658b96442d9d352234f302d4

⚠️  IMPORTANT: Save both values! Clients need them to connect.

═══════════════════════════════════════════════════════════

✅ Connected to local terminal server

🚀 Bridge is ready! Clients can now connect remotely.
```

**SAVE THESE VALUES:**
- Terminal ID: `terminal-1780054542820`
- Secret Key: `850327121d2977875492f5e28391a796ab936655658b96442d9d352234f302d4`

Keep this terminal running!

---

## 📱 Android App Setup

### Option 1: Using Existing Terminal ID (Same as above)

If the Terminal ID is `terminal-1780054542820` with the Secret Key shown above:

```kotlin
// In your MainActivity or connection Activity:
import com.terminal.remoteshell.RelayTerminalClient
import com.terminal.remoteshell.ImprovedTerminalView

class MainActivity : AppCompatActivity() {
    
    private lateinit var terminalView: ImprovedTerminalView
    private lateinit var client: RelayTerminalClient
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        terminalView = findViewById(R.id.terminalView)
        
        // Initialize client with YOUR credentials
        client = RelayTerminalClient(
            relayServerUrl = "wss://relay-service-x0uz.onrender.com",
            terminalId = "terminal-1780054542820",  // Copy from relay-client.js output
            secretKey = "850327121d2977875492f5e28391a796ab936655658b96442d9d352234f302d4"  // Copy from relay-client.js output
        )
        
        // Handle output from terminal
        client.onOutputReceived = { data ->
            runOnUiThread {
                terminalView.appendData(data)
            }
        }
        
        // Handle connection status
        client.onConnectionStateChanged = { connected ->
            runOnUiThread {
                if (connected) {
                    Toast.makeText(this, "✅ Connected to remote terminal", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "❌ Disconnected", Toast.LENGTH_SHORT).show()
                }
            }
        }
        
        // Handle terminal going offline
        client.onTerminalDisconnected = {
            runOnUiThread {
                Toast.makeText(this, "⚠️ Terminal offline", Toast.LENGTH_LONG).show()
            }
        }
        
        // Connect!
        client.connect()
    }
    
    // Send commands
    fun sendCommand(command: String) {
        client.sendInput(command + "\r")  // \r = Enter key
    }
    
    // Send arrow keys
    fun sendArrowUp() {
        client.sendArrowKey("up")
    }
    
    fun sendArrowDown() {
        client.sendArrowKey("down")
    }
    
    fun sendArrowLeft() {
        client.sendArrowKey("left")
    }
    
    fun sendArrowRight() {
        client.sendArrowKey("right")
    }
    
    override fun onDestroy() {
        super.onDestroy()
        client.disconnect()
    }
}
```

### Option 2: Dynamic Credentials (User enters them)

```kotlin
class MainActivity : AppCompatActivity() {
    
    private lateinit var terminalView: ImprovedTerminalView
    private var client: RelayTerminalClient? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        terminalView = findViewById(R.id.terminalView)
        val terminalIdInput = findViewById<EditText>(R.id.terminalIdInput)
        val secretKeyInput = findViewById<EditText>(R.id.secretKeyInput)
        val connectButton = findViewById<Button>(R.id.connectButton)
        
        connectButton.setOnClickListener {
            val terminalId = terminalIdInput.text.toString()
            val secretKey = secretKeyInput.text.toString()
            
            if (terminalId.isNotEmpty() && secretKey.isNotEmpty()) {
                connectToTerminal(terminalId, secretKey)
            } else {
                Toast.makeText(this, "Please enter both Terminal ID and Secret Key", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun connectToTerminal(terminalId: String, secretKey: String) {
        client = RelayTerminalClient(
            relayServerUrl = "wss://relay-service-x0uz.onrender.com",
            terminalId = terminalId,
            secretKey = secretKey
        )
        
        client?.onOutputReceived = { data ->
            runOnUiThread { terminalView.appendData(data) }
        }
        
        client?.onConnectionStateChanged = { connected ->
            runOnUiThread {
                if (connected) {
                    Toast.makeText(this, "✅ Connected!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "❌ Disconnected", Toast.LENGTH_SHORT).show()
                }
            }
        }
        
        client?.connect()
    }
}
```

---

## 🎯 Complete Usage Flow

### 1. Terminal Commands

**On your computer:**
```bash
# Terminal 1
npm start

# Terminal 2
RELAY_SERVER=wss://relay-service-x0uz.onrender.com node relay-client.js
# Copy Terminal ID and Secret Key from output
```

### 2. Android App

**Update app with credentials:**
```kotlin
val client = RelayTerminalClient(
    "wss://relay-service-x0uz.onrender.com",
    "terminal-XXXXXXXXXX",  // Your Terminal ID
    "your-64-char-secret-key-here"  // Your Secret Key
)
client.connect()
```

### 3. Test It

**In Android app:**
1. App connects automatically
2. Type: `ls -la`
3. See live output!
4. Use arrow key buttons to navigate

---

## 🔄 Daily Use

**Every time you want to use remote terminal:**

1. **Start servers:**
   ```bash
   npm start  # Terminal 1
   RELAY_SERVER=wss://relay-service-x0uz.onrender.com node relay-client.js  # Terminal 2
   ```

2. **Open Android app** - it connects automatically

3. **Start typing commands!**

**To stop:**
- Press Ctrl+C in both terminals
- Close Android app

---

## 🛠️ Sending Commands from Android

### Basic Command
```kotlin
client.sendInput("ls -la\r")  // \r = Enter
```

### Arrow Keys
```kotlin
client.sendArrowKey("up")     // Previous command
client.sendArrowKey("down")   // Next command
client.sendArrowKey("left")   // Move cursor left
client.sendArrowKey("right")  // Move cursor right
```

### Special Keys
```kotlin
client.sendSpecialKey("enter")      // Enter
client.sendSpecialKey("tab")        // Tab (autocomplete)
client.sendSpecialKey("backspace")  // Backspace
client.sendSpecialKey("ctrl_c")     // Ctrl+C (cancel)
client.sendSpecialKey("ctrl_d")     // Ctrl+D (exit)
```

### Terminal Resize
```kotlin
client.sendResize(cols = 80, rows = 30)
```

---

## 🧪 Testing Connection

### Test 1: Check Relay Server
```bash
curl https://relay-service-x0uz.onrender.com/health
```
Expected: `{"status":"ok","terminals":1,"clients":0}`

### Test 2: List Active Terminals
```bash
curl https://relay-service-x0uz.onrender.com/terminals
```
Expected: `[{"id":"terminal-1780054542820","clients":0}]`

### Test 3: Wrong Secret Key
If you use wrong secret key in Android app:
- Connection rejected immediately
- Error: "Invalid secret key. Access denied."

---

## 🔐 Security Notes

**Your local IP is HIDDEN:**
- ✅ `10.100.27.182` never exposed to internet
- ✅ Only relay server (Render.com) has public IP
- ✅ Secret key required for all connections

**To revoke access:**
1. Stop relay-client.js (Ctrl+C)
2. Restart it - new secret key generated
3. Old keys become invalid
4. Share new key only with authorized devices

---

## 🐛 Troubleshooting

### "Terminal not found"
- ✅ Check Terminal ID matches relay-client.js output
- ✅ Ensure relay-client.js is running

### "Invalid secret key"
- ✅ Copy-paste secret key (no typos)
- ✅ Verify it matches relay-client.js output

### "Connection refused"
- ✅ Check local terminal server is running (`npm start`)
- ✅ Verify relay-client.js shows "Connected to local terminal server"

### No output in Android app
- ✅ Check `onOutputReceived` callback is set
- ✅ Verify terminalView is updating on UI thread

---

## 📚 Files Reference

- **Relay Server**: Already deployed at Render.com
- **Relay Client**: [`relay-client.js`](relay-client.js:1)
- **Android Client**: [`RelayTerminalClient.kt`](android-app/app/src/main/java/com/terminal/remoteshell/RelayTerminalClient.kt:1)
- **Terminal View**: [`ImprovedTerminalView.kt`](android-app/app/src/main/java/com/terminal/remoteshell/ImprovedTerminalView.kt:1)
- **Full Guide**: [`SECURE_RELAY_SETUP.md`](SECURE_RELAY_SETUP.md:1)

You're all set! 🎉
