package com.terminal.remoteshell

import okhttp3.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Client that connects to the relay server (VPS/Cloud)
 * instead of directly to local terminal
 *
 * Architecture:
 * Android App → Relay Server (VPS) → Your Local Computer
 *
 * Security: Requires secret key to authenticate with terminal
 */
class RelayTerminalClient(
    private val relayServerUrl: String,  // e.g., "ws://YOUR_VPS_IP:8080"
    private val terminalId: String,      // Terminal ID from relay-client.js
    private val secretKey: String        // Secret key from relay-client.js (REQUIRED)
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    
    private var webSocket: WebSocket? = null
    var onOutputReceived: ((String) -> Unit)? = null
    var onConnectionStateChanged: ((Boolean) -> Unit)? = null
    var onTerminalDisconnected: (() -> Unit)? = null
    
    fun connect() {
        val request = Request.Builder()
            .url(relayServerUrl)
            .build()
        
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                // Register as client with terminal ID and secret key
                val registerMsg = JSONObject().apply {
                    put("type", "register")
                    put("role", "client")
                    put("terminalId", terminalId)
                    put("secretKey", secretKey)  // Required for authentication
                }
                webSocket.send(registerMsg.toString())
            }
            
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    
                    when (json.getString("type")) {
                        "registered" -> {
                            val connected = json.optBoolean("connected", false)
                            onConnectionStateChanged?.invoke(connected)
                            
                            if (connected) {
                                // Send initial terminal size
                                sendResize(80, 30)
                            }
                        }
                        
                        "output" -> {
                            val data = json.getString("data")
                            onOutputReceived?.invoke(data)
                        }
                        
                        "terminal_disconnected" -> {
                            onTerminalDisconnected?.invoke()
                            onConnectionStateChanged?.invoke(false)
                        }
                        
                        "error" -> {
                            val message = json.optString("message", "Unknown error")
                            // Handle error (terminal not connected, etc.)
                            onConnectionStateChanged?.invoke(false)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onConnectionStateChanged?.invoke(false)
                t.printStackTrace()
                
                // Auto-reconnect after 3 seconds
                Thread.sleep(3000)
                connect()
            }
            
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                onConnectionStateChanged?.invoke(false)
            }
            
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onConnectionStateChanged?.invoke(false)
            }
        })
    }
    
    /**
     * Send input to terminal
     */
    fun sendInput(input: String) {
        val json = JSONObject().apply {
            put("type", "input")
            put("input", input)
        }
        webSocket?.send(json.toString())
    }
    
    /**
     * Send arrow key
     */
    fun sendArrowKey(direction: String) {
        val arrowKeys = mapOf(
            "up" to "\u001b[A",
            "down" to "\u001b[B",
            "right" to "\u001b[C",
            "left" to "\u001b[D"
        )
        
        arrowKeys[direction]?.let { key ->
            val json = JSONObject().apply {
                put("type", "input")
                put("input", key)
            }
            webSocket?.send(json.toString())
        }
    }
    
    /**
     * Send terminal resize
     */
    fun sendResize(cols: Int, rows: Int) {
        val json = JSONObject().apply {
            put("type", "resize")
            put("cols", cols)
            put("rows", rows)
        }
        webSocket?.send(json.toString())
    }
    
    /**
     * Send special keys
     */
    fun sendSpecialKey(key: String) {
        val specialKeys = mapOf(
            "enter" to "\r",
            "tab" to "\t",
            "backspace" to "\u007f",
            "escape" to "\u001b",
            "ctrl_c" to "\u0003",
            "ctrl_d" to "\u0004",
            "ctrl_z" to "\u001a"
        )
        
        specialKeys[key]?.let { sendInput(it) }
    }
    
    fun disconnect() {
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
    }
    
    fun isConnected(): Boolean {
        return webSocket != null
    }
}
