package com.monitorwhatsapp.services

import android.app.*
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.CallLog
import android.provider.Telephony
import android.util.Log
import androidx.core.app.NotificationCompat
import com.monitorwhatsapp.MainActivity
import com.monitorwhatsapp.R
import com.monitorwhatsapp.api.ApiClient
import com.monitorwhatsapp.models.CallData
import com.monitorwhatsapp.models.MessageData
import com.monitorwhatsapp.utils.TokenManager
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

class MonitoringService : Service() {

    private val TAG = "MonitoringService"
    private val CHANNEL_ID = "monitor_channel"
    private val NOTIFICATION_ID = 1001

    private lateinit var tokenManager: TokenManager
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var isRunning = false

    override fun onCreate() {
        super.onCreate()
        tokenManager = TokenManager(this)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!isRunning && tokenManager.isLoggedIn()) {
            isRunning = true
            startMonitoring()
        }
        return START_STICKY
    }

    private fun startMonitoring() {
        serviceScope.launch {
            while (isRunning) {
                try {
                    // Coletar e enviar dados a cada 5 minutos
                    collectAndSendData()
                    delay(5 * 60 * 1000) // 5 minutos
                } catch (e: Exception) {
                    Log.e(TAG, "Erro na coleta: ${e.message}")
                }
            }
        }
    }

    private suspend fun collectAndSendData() {
        val deviceId = tokenManager.getDeviceId() ?: return

        // Coletar ligações
        val calls = collectCalls()
        if (calls.isNotEmpty()) {
            sendCalls(deviceId, calls)
        }

        // Coletar SMS
        val messages = collectMessages()
        if (messages.isNotEmpty()) {
            sendMessages(deviceId, messages)
        }

        // WhatsApp será coletado via AccessibilityService
    }

    private fun collectCalls(): List<CallData> {
        val calls = mutableListOf<CallData>()
        val resolver: ContentResolver = contentResolver
        val uri: Uri = CallLog.Calls.CONTENT_URI

        // Últimas 100 ligações
        val cursor: Cursor? = resolver.query(
            uri,
            null,
            null,
            null,
            "${CallLog.Calls.DATE} DESC LIMIT 100"
        )

        cursor?.use {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            dateFormat.timeZone = TimeZone.getTimeZone("UTC")

            val numberIndex = it.getColumnIndex(CallLog.Calls.NUMBER)
            val typeIndex = it.getColumnIndex(CallLog.Calls.TYPE)
            val dateIndex = it.getColumnIndex(CallLog.Calls.DATE)
            val durationIndex = it.getColumnIndex(CallLog.Calls.DURATION)
            val nameIndex = it.getColumnIndex(CallLog.Calls.CACHED_NAME)

            while (it.moveToNext()) {
                val number = it.getString(numberIndex)
                val type = when (it.getInt(typeIndex)) {
                    CallLog.Calls.INCOMING_TYPE -> "incoming"
                    CallLog.Calls.OUTGOING_TYPE -> "outgoing"
                    CallLog.Calls.MISSED_TYPE -> "missed"
                    else -> "unknown"
                }
                val date = dateFormat.format(Date(it.getLong(dateIndex)))
                val duration = it.getLong(durationIndex)
                val name = if (nameIndex >= 0) it.getString(nameIndex) else null

                calls.add(
                    CallData(
                        phone_number = number,
                        contact_name = name,
                        call_type = type,
                        duration = duration,
                        call_date = date
                    )
                )
            }
        }

        return calls
    }

    private fun collectMessages(): List<MessageData> {
        val messages = mutableListOf<MessageData>()
        val resolver: ContentResolver = contentResolver
        val uri: Uri = Telephony.Sms.CONTENT_URI

        val cursor: Cursor? = resolver.query(
            uri,
            null,
            null,
            null,
            "${Telephony.Sms.DATE} DESC LIMIT 100"
        )

        cursor?.use {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            dateFormat.timeZone = TimeZone.getTimeZone("UTC")

            val addressIndex = it.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIndex = it.getColumnIndex(Telephony.Sms.BODY)
            val dateIndex = it.getColumnIndex(Telephony.Sms.DATE)
            val typeIndex = it.getColumnIndex(Telephony.Sms.TYPE)
            val readIndex = it.getColumnIndex(Telephony.Sms.READ)
            val personIndex = it.getColumnIndex(Telephony.Sms.PERSON)

            while (it.moveToNext()) {
                val number = it.getString(addressIndex)
                val content = it.getString(bodyIndex)
                val date = dateFormat.format(Date(it.getLong(dateIndex)))
                val type = if (it.getInt(typeIndex) == Telephony.Sms.MESSAGE_TYPE_SENT) "sent" else "received"
                val isRead = it.getInt(readIndex) == 1
                val contactName = if (personIndex >= 0) it.getString(personIndex) else null

                messages.add(
                    MessageData(
                        phone_number = number,
                        contact_name = contactName,
                        direction = type,
                        content = content,
                        message_date = date,
                        is_read = isRead
                    )
                )
            }
        }

        return messages
    }

    private suspend fun sendCalls(deviceId: String, calls: List<CallData>) {
        try {
            val response = ApiClient.apiService.syncCalls(
                mapOf(
                    "device_id" to deviceId,
                    "calls" to calls
                )
            )

            if (response.isSuccessful) {
                Log.d(TAG, "Ligações enviadas: ${calls.size}")
            } else {
                Log.e(TAG, "Erro ao enviar ligações: ${response.errorBody()?.string()}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exceção ao enviar ligações: ${e.message}")
        }
    }

    private suspend fun sendMessages(deviceId: String, messages: List<MessageData>) {
        try {
            val response = ApiClient.apiService.syncMessages(
                mapOf(
                    "device_id" to deviceId,
                    "messages" to messages
                )
            )

            if (response.isSuccessful) {
                Log.d(TAG, "Mensagens enviadas: ${messages.size}")
            } else {
                Log.e(TAG, "Erro ao enviar mensagens: ${response.errorBody()?.string()}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exceção ao enviar mensagens: ${e.message}")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Monitor WhatsApp",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Canal para serviço de monitoramento"
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Monitor WhatsApp")
            .setContentText("Coletando dados em background")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        serviceScope.cancel()
    }
}