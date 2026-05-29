# Connect Android App to Self-Hosted Server

## Server Setup
Your Node.js server is already running and ready for remote connections!

## Android App Configuration

Update your Android app's WebSocket connection URL:

```kotlin
// In your MainActivity or connection class:
val serverUrl = "ws://YOUR_SERVER_IP:3000"  // Replace with your server IP

// For local network:
val serverUrl = "ws://192.168.1.100:3000"

// For internet access (if you set up port forwarding):
val serverUrl = "ws://your-public-ip:3000"
```

## Connection Flow

1. **Authentication**: The server requires login first
   - Username: `admin`
   - Password: `secure123`
   - You'll need to POST to `/login` first to get a session cookie

2. **WebSocket Connection**: After authentication, connect to WebSocket
   - URL: `ws://YOUR_SERVER:3000`
   - Send messages: `{"type": "input", "input": "command\n"}`
   - Receive: `{"type": "output", "data": "terminal output"}`

## Example OkHttp + WebSocket Code

```kotlin
import okhttp3.*
import org.json.JSONObject

class TerminalConnection(private val serverUrl: String) {
    private val client = OkHttpClient()
    private var webSocket: WebSocket? = null
    
    fun connect(onMessage: (String) -> Unit) {
        val request = Request.Builder()
            .url(serverUrl)
            .build()
            
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val json = JSONObject(text)
                if (json.getString("type") == "output") {
                    onMessage(json.getString("data"))
                }
            }
            
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                // Handle connection failure
            }
        })
    }
    
    fun sendInput(command: String) {
        val json = JSONObject().apply {
            put("type", "input")
            put("input", command)
        }
        webSocket?.send(json.toString())
    }
    
    fun sendArrowKey(direction: String) {
        val arrowKeys = mapOf(
            "up" to "\u001b[A",
            "down" to "\u001b[B",
            "right" to "\u001b[C",
            "left" to "\u001b[D"
        )
        
        val json = JSONObject().apply {
            put("type", "input")
            put("input", arrowKeys[direction])
        }
        webSocket?.send(json.toString())
    }
}
```

## Quick Test

1. Start your Node.js server: `npm start`
2. Find your computer's IP: `ifconfig` (Mac/Linux) or `ipconfig` (Windows)
3. Update Android app URL to `ws://YOUR_IP:3000`
4. Run the app!

## Security Notes

⚠️ **Important**: 
- Change default credentials in `server.js` (admin/secure123)
- Use HTTPS/WSS in production
- Consider using SSH tunneling for internet access
- Add IP whitelisting if needed

## Features Available

✅ Full terminal emulation (PTY)
✅ Interactive programs (vim, python3, etc.)
✅ Command history
✅ ANSI color support
✅ Auto-reconnection
✅ Mobile arrow key buttons (web interface)
