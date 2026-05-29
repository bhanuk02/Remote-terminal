package com.terminal.remoteshell

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Connection setup screen where users enter:
 * - Relay Server URL
 * - Terminal ID
 * - Secret Key
 */
class ConnectionActivity : AppCompatActivity() {
    
    private lateinit var serverUrlInput: EditText
    private lateinit var terminalIdInput: EditText
    private lateinit var secretKeyInput: EditText
    private lateinit var connectButton: Button
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_connection)
        
        // Initialize views
        serverUrlInput = findViewById(R.id.serverUrlInput)
        terminalIdInput = findViewById(R.id.terminalIdInput)
        secretKeyInput = findViewById(R.id.secretKeyInput)
        connectButton = findViewById(R.id.connectButton)
        
        // Load saved credentials if any
        loadSavedCredentials()
        
        // Set up connect button
        connectButton.setOnClickListener {
            validateAndConnect()
        }
    }
    
    private fun loadSavedCredentials() {
        val prefs = getSharedPreferences("relay_credentials", MODE_PRIVATE)
        
        serverUrlInput.setText(prefs.getString("server_url", "wss://relay-service-x0uz.onrender.com"))
        terminalIdInput.setText(prefs.getString("terminal_id", ""))
        secretKeyInput.setText(prefs.getString("secret_key", ""))
    }
    
    private fun saveCredentials(serverUrl: String, terminalId: String, secretKey: String) {
        val prefs = getSharedPreferences("relay_credentials", MODE_PRIVATE)
        prefs.edit().apply {
            putString("server_url", serverUrl)
            putString("terminal_id", terminalId)
            putString("secret_key", secretKey)
            apply()
        }
    }
    
    private fun validateAndConnect() {
        val serverUrl = serverUrlInput.text.toString().trim()
        val terminalId = terminalIdInput.text.toString().trim()
        val secretKey = secretKeyInput.text.toString().trim()
        
        // Validate inputs
        when {
            serverUrl.isEmpty() -> {
                Toast.makeText(this, "Please enter Relay Server URL", Toast.LENGTH_SHORT).show()
                serverUrlInput.requestFocus()
                return
            }
            !serverUrl.startsWith("ws://") && !serverUrl.startsWith("wss://") -> {
                Toast.makeText(this, "Server URL must start with ws:// or wss://", Toast.LENGTH_LONG).show()
                serverUrlInput.requestFocus()
                return
            }
            terminalId.isEmpty() -> {
                Toast.makeText(this, "Please enter Terminal ID", Toast.LENGTH_SHORT).show()
                terminalIdInput.requestFocus()
                return
            }
            !terminalId.startsWith("terminal-") -> {
                Toast.makeText(this, "Terminal ID should start with 'terminal-'", Toast.LENGTH_LONG).show()
                terminalIdInput.requestFocus()
                return
            }
            secretKey.isEmpty() -> {
                Toast.makeText(this, "Please enter Secret Key", Toast.LENGTH_SHORT).show()
                secretKeyInput.requestFocus()
                return
            }
            secretKey.length != 64 -> {
                Toast.makeText(this, "Secret Key should be 64 characters long", Toast.LENGTH_LONG).show()
                secretKeyInput.requestFocus()
                return
            }
        }
        
        // Save credentials
        saveCredentials(serverUrl, terminalId, secretKey)
        
        // Navigate to terminal activity
        val intent = Intent(this, TerminalActivity::class.java).apply {
            putExtra("server_url", serverUrl)
            putExtra("terminal_id", terminalId)
            putExtra("secret_key", secretKey)
        }
        startActivity(intent)
        finish()
    }
}
