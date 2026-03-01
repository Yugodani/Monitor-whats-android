package com.monitorwhatsapp.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.monitorwhatsapp.models.MessageData
import com.monitorwhatsapp.services.MonitoringService
import com.monitorwhatsapp.utils.TokenManager
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

class SmsReceiver : BroadcastReceiver() {

    private val TAG = "SmsReceiver"
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)

            messages.forEach { sms ->
                val message = MessageData(
                    phone_number = sms.displayOriginatingAddress,
                    contact_name = null,
                    direction = "received",
                    content = sms.messageBody,
                    message_date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                        .format(Date()),
                    is_read = false
                )

                // Enviar para a API imediatamente
                scope.launch {
                    sendMessageToApi(context, message)
                }
            }
        }
    }

    private suspend fun sendMessageToApi(context: Context, message: MessageData) {
        val tokenManager = TokenManager(context)
        val deviceId = tokenManager.getDeviceId() ?: return
        val token = tokenManager.getAccessToken() ?: return

        // Aqui você chamaria a API para enviar a mensagem
        // Por simplicidade, vamos apenas logar
        Log.d(TAG, "SMS recebido: ${message.content}")
    }
}