//package com.terminal.remoteshell
//
//import android.os.Bundle
//import android.widget.Button
//import android.widget.EditText
//import android.widget.TextView
//import androidx.appcompat.app.AppCompatActivity
//
///**
// * Example Activity showing how to use RemoteTerminalClient
// * to connect to your self-hosted terminal server
// */
//class RemoteTerminalActivity : AppCompatActivity() {
//
//    private lateinit var terminalView: ImprovedTerminalView
//    private lateinit var connectionStatus: TextView
//    private lateinit var inputField: EditText
//    private lateinit var sendButton: Button
//    private lateinit var arrowUpButton: Button
//    private lateinit var arrowDownButton: Button
//    private lateinit var arrowLeftButton: Button
//    private lateinit var arrowRightButton: Button
//
//    // Initialize client with your server IP
//    private val terminalClient = RemoteTerminalClient(
//        // For local network (same WiFi):
//        serverUrl = "ws://10.100.27.182:3000"
//
//        // For internet access (after port forwarding):
//        // serverUrl = "ws://YOUR_PUBLIC_IP:3000"
//    )
//
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        setContentView(R.layout.activity_remote_terminal)
//
//        // Initialize views
//        terminalView = findViewById(R.id.terminalView)
//        connectionStatus = findViewById(R.id.connectionStatus)
//        inputField = findViewById(R.id.inputField)
//        sendButton = findViewById(R.id.sendButton)
//        arrowUpButton = findViewById(R.id.arrowUpButton)
//        arrowDownButton = findViewById(R.id.arrowDownButton)
//        arrowLeftButton = findViewById(R.id.arrowLeftButton)
//        arrowRightButton = findViewById(R.id.arrowRightButton)
//
//        setupTerminalClient()
//        setupButtons()
//
//        // Connect to server
//        terminalClient.connect()
//    }
//
//    private fun setupTerminalClient() {
//        // Handle output from server
//        terminalClient.onOutputReceived = { data ->
//            runOnUiThread {
//                terminalView.appendData(data)
//            }
//        }
//
//        // Handle connection state
//        terminalClient.onConnectionStateChanged = { connected ->
//            runOnUiThread {
//                connectionStatus.text = if (connected) {
//                    "✅ Connected to 10.100.27.182:3000"
//                } else {
//                    "❌ Disconnected - Reconnecting..."
//                }
//            }
//        }
//    }
//
//    private fun setupButtons() {
//        // Send input
//        sendButton.setOnClickListener {
//            val input = inputField.text.toString()
//            if (input.isNotEmpty()) {
//                terminalClient.sendInput(input + "\r") // Add Enter
//                inputField.text.clear()
//            }
//        }
//
//        // Arrow keys
//        arrowUpButton.setOnClickListener {
//            terminalClient.sendArrowKey("up")
//        }
//
//        arrowDownButton.setOnClickListener {
//            terminalClient.sendArrowKey("down")
//        }
//
//        arrowLeftButton.setOnClickListener {
//            terminalClient.sendArrowKey("left")
//        }
//
//        arrowRightButton.setOnClickListener {
//            terminalClient.sendArrowKey("right")
//        }
//
//        // Enter key from keyboard
//        inputField.setOnEditorActionListener { _, _, _ ->
//            sendButton.performClick()
//            true
//        }
//    }
//
//    override fun onDestroy() {
//        super.onDestroy()
//        terminalClient.disconnect()
//    }
//}
