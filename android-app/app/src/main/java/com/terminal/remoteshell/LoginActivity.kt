
package com.terminal.remoteshell

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.terminal.remoteshell.databinding.ActivityLoginBinding
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding
    private val client = OkHttpClient()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Check if already logged in
        val prefs = getSharedPreferences("terminal_prefs", Context.MODE_PRIVATE)
        val isLoggedIn = prefs.getBoolean("is_logged_in", false)
        
        if (isLoggedIn) {
            navigateToMain()
            return
        }

        setupUI()
    }

    private fun setupUI() {
        binding.loginButton.setOnClickListener {
            val serverUrl = binding.serverUrlInput.text.toString().trim()
            val username = binding.usernameInput.text.toString().trim()
            val password = binding.passwordInput.text.toString().trim()

            if (validateInputs(serverUrl, username, password)) {
                performLogin(serverUrl, username, password)
            }
        }

        // Load saved server URL if exists
        val prefs = getSharedPreferences("terminal_prefs", Context.MODE_PRIVATE)
        val savedUrl = prefs.getString("server_url", "")
        if (!savedUrl.isNullOrEmpty()) {
            binding.serverUrlInput.setText(savedUrl)
        }
    }

    private fun validateInputs(serverUrl: String, username: String, password: String): Boolean {
        if (serverUrl.isEmpty()) {
            binding.serverUrlLayout.error = "Server URL is required"
            return false
        }
        if (username.isEmpty()) {
            binding.usernameLayout.error = "Username is required"
            return false
        }
        if (password.isEmpty()) {
            binding.passwordLayout.error = "Password is required"
            return false
        }
        
        binding.serverUrlLayout.error = null
        binding.usernameLayout.error = null
        binding.passwordLayout.error = null
        return true
    }

    private fun performLogin(serverUrl: String, username: String, password: String) {
        binding.loginButton.isEnabled = false
        binding.progressBar.visibility = View.VISIBLE

        // Normalize server URL
        var normalizedUrl = serverUrl
        if (!normalizedUrl.startsWith("http://") && !normalizedUrl.startsWith("https://")) {
            normalizedUrl = "http://$normalizedUrl"
        }
        if (normalizedUrl.endsWith("/")) {
            normalizedUrl = normalizedUrl.dropLast(1)
        }

        val formBody = FormBody.Builder()
            .add("username", username)
            .add("password", password)
            .build()

        val request = Request.Builder()
            .url("$normalizedUrl/login")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    binding.loginButton.isEnabled = true
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(
                        this@LoginActivity,
                        "Connection failed: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            override fun onResponse(call: Call, response: Response) {
                runOnUiThread {
                    binding.loginButton.isEnabled = true
                    binding.progressBar.visibility = View.GONE

                    if (response.isSuccessful || response.code == 302) {
                        // Save credentials
                        val prefs = getSharedPreferences("terminal_prefs", Context.MODE_PRIVATE)
                        prefs.edit().apply {
                            putString("server_url", normalizedUrl)
                            putString("username", username)
                            putString("password", password)
                            putBoolean("is_logged_in", true)
                            apply()
                        }

                        Toast.makeText(this@LoginActivity, "Login successful", Toast.LENGTH_SHORT).show()
                        navigateToMain()
                    } else {
                        Toast.makeText(
                            this@LoginActivity,
                            "Invalid credentials",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        })
    }

    private fun navigateToMain() {
        // Check user preference for terminal type
        val prefs = getSharedPreferences("terminal_prefs", Context.MODE_PRIVATE)
        val useNativeTerminal = prefs.getBoolean("use_native_terminal", true)
        
        val intent = if (useNativeTerminal) {
            Intent(this, NativeTerminalActivity::class.java)
        } else {
            Intent(this, MainActivity::class.java)
        }
        startActivity(intent)
        finish()
    }
}
