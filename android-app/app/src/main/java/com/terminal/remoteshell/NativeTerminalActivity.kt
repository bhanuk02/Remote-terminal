
package com.terminal.remoteshell

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.terminal.remoteshell.databinding.ActivityNativeTerminalBinding

class NativeTerminalActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNativeTerminalBinding
    private var serverUrl: String = ""
    private var wsManager: WebSocketManager? = null
    private var isConnected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNativeTerminalBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = "Native Terminal"

        // Get server URL from preferences
        val prefs = getSharedPreferences("terminal_prefs", Context.MODE_PRIVATE)
        serverUrl = prefs.getString("server_url", "") ?: ""
        
        if (serverUrl.isEmpty()) {
            navigateToLogin()
            return
        }

        setupTerminal()
        connectToServer()
    }

    private fun setupTerminal() {
        // Set up terminal input handler
        binding.terminalView.onKeyListener = { input ->
            wsManager?.sendInput(input)
        }

        // Keep the PTY in sync with the actual rendered geometry. Sending the initial
        // dimensions once via post() wasn't enough — the first layout pass often gave
        // us (80, 24) defaults, leaving the PTY with the wrong size after real layout.
        binding.terminalView.onResizeListener = { cols, rows ->
            wsManager?.resize(cols, rows)
        }
        binding.terminalView.post {
            val (cols, rows) = binding.terminalView.getTerminalSize()
            wsManager?.resize(cols, rows)
        }
    }

    private fun connectToServer() {
        updateConnectionStatus(false, "Connecting...")

        wsManager = WebSocketManager(
            serverUrl = serverUrl,
            onConnected = {
                runOnUiThread {
                    isConnected = true
                    updateConnectionStatus(true, "Connected")
                    
                    // Send initial terminal size
                    val (cols, rows) = binding.terminalView.getTerminalSize()
                    wsManager?.resize(cols, rows)
                }
            },
            onDisconnected = {
                runOnUiThread {
                    isConnected = false
                    updateConnectionStatus(false, "Disconnected")
                    
                    // Auto-reconnect after 2 seconds
                    binding.root.postDelayed({
                        if (!isConnected && !isFinishing) {
                            reconnect()
                        }
                    }, 2000)
                }
            },
            onMessage = { data ->
                runOnUiThread {
                    binding.terminalView.writeOutput(data)
                }
            },
            onError = { error ->
                runOnUiThread {
                    Toast.makeText(this, "Error: $error", Toast.LENGTH_SHORT).show()
                }
            }
        )

        wsManager?.connect()
    }

    private fun reconnect() {
        wsManager?.connect()
        updateConnectionStatus(false, "Reconnecting...")
    }

    private fun updateConnectionStatus(connected: Boolean, status: String) {
        binding.statusIndicator.setBackgroundResource(
            if (connected) R.drawable.status_connected 
            else R.drawable.status_disconnected
        )
        binding.statusText.text = status
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.terminal_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_clear -> {
                binding.terminalView.clear()
                true
            }
            R.id.action_reconnect -> {
                reconnect()
                true
            }
            R.id.action_keyboard -> {
                binding.terminalView.requestFocus()
                showKeyboard()
                true
            }
            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            R.id.action_logout -> {
                showLogoutConfirmation()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showLogoutConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Are you sure you want to logout?")
            .setPositiveButton("Logout") { _, _ ->
                logout()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun logout() {
        wsManager?.disconnect()
        
        val prefs = getSharedPreferences("terminal_prefs", Context.MODE_PRIVATE)
        prefs.edit().apply {
            putBoolean("is_logged_in", false)
            apply()
        }
        
        navigateToLogin()
    }

    private fun navigateToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun onBackPressed() {
        AlertDialog.Builder(this)
            .setTitle("Exit")
            .setMessage("Do you want to exit the terminal?")
            .setPositiveButton("Exit") { _, _ ->
                super.onBackPressed()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroy() {
        wsManager?.disconnect()
        super.onDestroy()
    }

    // Arrow key button handlers
    fun onArrowUpClick(view: View) {
        wsManager?.sendInput("" + binding.terminalView.keyForArrow('A'))
    }

    fun onArrowDownClick(view: View) {
        wsManager?.sendInput("" + binding.terminalView.keyForArrow('B'))
    }

    fun onArrowLeftClick(view: View) {
        wsManager?.sendInput("" + binding.terminalView.keyForArrow('D'))
    }

    fun onArrowRightClick(view: View) {
        wsManager?.sendInput("" + binding.terminalView.keyForArrow('C'))
    }

    fun onTabClick(view: View) {
        wsManager?.sendInput("\t")
    }

    fun onCtrlCClick(view: View) {
        wsManager?.sendInput("\u0003")
    }
    
    private fun showKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        imm?.showSoftInput(binding.terminalView, android.view.inputmethod.InputMethodManager.SHOW_FORCED)
    }
}
