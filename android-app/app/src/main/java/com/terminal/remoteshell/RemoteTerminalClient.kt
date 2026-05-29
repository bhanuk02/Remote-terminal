package com.terminal.remoteshell

import okhttp3.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * WebSocket client to connect to self-hosted remote terminal server
 * Server URL: ws://10.100.27.182:3000 (local) or ws://YOUR_PUBLIC_IP:3000 (internet)
 */
class RemoteTerminalClient(
    private val serverUrl: String = "ws://10.100.27.182:3000"
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // No timeout for long-running connection
        .build()
    
    private var webSocket: WebSocket? = null
    var onOutputReceived: ((String) -> Unit)? = null
    var onConnectionStateChanged: ((Boolean) -> Unit)? = null
    
    fun connect() {
        val request = Request.Builder()
            .url(serverUrl)
            .build()
        
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onConnectionStateChanged?.invoke(true)
                // Send initial terminal size
                sendResize(80, 30)
            }
            
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    when (json.getString("type")) {
                        "output" -> {
                            val data = json.getString("data")
                            onOutputReceived?.invoke(data)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onConnectionStateChanged?.invoke(false)
                t.printStackTrace()
                
                // Auto-reconnect after 2 seconds
                Thread.sleep(2000)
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
     * Send input to terminal (commands, keypresses, etc.)
     */
    fun sendInput(input: String) {
        val json = JSONObject().apply {
            put("type", "input")
            put("input", input)
        }
        webSocket?.send(json.toString())
    }
    
    /**
     * Send arrow key press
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
     * Send terminal resize event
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
     * Send special keys (Enter, Tab, Backspace, etc.)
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
