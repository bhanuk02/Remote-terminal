
package com.terminal.remoteshell

import android.util.Log
import okhttp3.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class WebSocketManager(
    private val serverUrl: String,
    private val onConnected: () -> Unit,
    private val onDisconnected: () -> Unit,
    private val onMessage: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private var webSocket: WebSocket? = null
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.d(TAG, "WebSocket connected")
            onConnected()
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                val json = JSONObject(text)
                val type = json.optString("type")
                
                when (type) {
                    "output" -> {
                        val data = json.optString("data")
                        onMessage(data)
                    }
                    "exit" -> {
                        val data = json.optString("data")
                        onMessage("\r\n$data\r\n")
                    }
                    "error" -> {
                        val data = json.optString("data")
                        onError(data)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error parsing message", e)
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "WebSocket closing: $reason")
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "WebSocket closed: $reason")
            onDisconnected()
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.e(TAG, "WebSocket error", t)
            onError(t.message ?: "Connection failed")
            onDisconnected()
        }
    }

    fun connect() {
        disconnect()
        
        val wsUrl = serverUrl.replace("http://", "ws://").replace("https://", "wss://")
        val request = Request.Builder()
            .url(wsUrl)
            .build()
        
        webSocket = client.newWebSocket(request, listener)
    }

    fun disconnect() {
        webSocket?.close(1000, "User disconnected")
        webSocket = null
    }

    fun sendInput(input: String) {
        webSocket?.let { ws ->
            try {
                val json = JSONObject().apply {
                    put("type", "input")
                    put("input", input)
                }
                ws.send(json.toString())
            } catch (e: Exception) {
                Log.e(TAG, "Error sending input", e)
            }
        }
    }

    fun sendCommand(command: String) {
        webSocket?.let { ws ->
            try {
                val json = JSONObject().apply {
                    put("type", "command")
                    put("command", command)
                }
                ws.send(json.toString())
            } catch (e: Exception) {
                Log.e(TAG, "Error sending command", e)
            }
        }
    }

    fun resize(cols: Int, rows: Int) {
        webSocket?.let { ws ->
            try {
                val json = JSONObject().apply {
                    put("type", "resize")
                    put("cols", cols)
                    put("rows", rows)
                }
                ws.send(json.toString())
            } catch (e: Exception) {
                Log.e(TAG, "Error sending resize", e)
            }
        }
    }

    fun isConnected(): Boolean {
        return webSocket != null
    }

    companion object {
        private const val TAG = "WebSocketManager"
    }
}
