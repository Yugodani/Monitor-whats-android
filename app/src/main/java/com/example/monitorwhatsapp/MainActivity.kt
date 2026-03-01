package com.monitorwhatsapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.monitorwhatsapp.api.ApiClient
import com.monitorwhatsapp.databinding.ActivityMainBinding
import com.monitorwhatsapp.models.DeviceRegistration
import com.monitorwhatsapp.models.LoginRequest
import com.monitorwhatsapp.services.MonitoringService
import com.monitorwhatsapp.utils.TokenManager
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var tokenManager: TokenManager

    private val requestPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            startMonitoring()
        } else {
            Toast.makeText(this, "Permissões necessárias negadas", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tokenManager = TokenManager(this)

        setupListeners()

        // Se já estiver logado, inicia monitoramento
        if (tokenManager.isLoggedIn()) {
            checkPermissionsAndStart()
        }
    }

    private fun setupListeners() {
        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString()
            val password = binding.etPassword.text.toString()

            if (email.isNotEmpty() && password.isNotEmpty()) {
                login(email, password)
            } else {
                Toast.makeText(this, "Preencha email e senha", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun login(email: String, password: String) {
        lifecycleScope.launch {
            try {
                val response = ApiClient.apiService.login(LoginRequest(email, password))

                if (response.isSuccessful) {
                    val body = response.body()!!
                    tokenManager.saveTokens(body.access, body.refresh)

                    // Registrar dispositivo
                    registerDevice()
                } else {
                    Toast.makeText(this@MainActivity, "Erro no login", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private suspend fun registerDevice() {
        val deviceInfo = DeviceRegistration.fromContext()

        try {
            val response = ApiClient.apiService.registerDevice(deviceInfo)

            if (response.isSuccessful) {
                val device = response.body()!!
                tokenManager.saveDeviceId(device.device_id)

                runOnUiThread {
                    Toast.makeText(this@MainActivity, "Dispositivo registrado!", Toast.LENGTH_SHORT).show()
                    checkPermissionsAndStart()
                }
            }
        } catch (e: Exception) {
            runOnUiThread {
                Toast.makeText(this@MainActivity, "Erro ao registrar dispositivo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkPermissionsAndStart() {
        val permissions = mutableListOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.POST_NOTIFICATIONS
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missingPermissions = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missingPermissions.isNotEmpty()) {
            requestPermissions.launch(missingPermissions.toTypedArray())
        } else {
            startMonitoring()
        }
    }

    private fun startMonitoring() {
        val intent = Intent(this, MonitoringService::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        binding.statusText.text = "Monitorando..."
        binding.statusText.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_dark))
    }
}