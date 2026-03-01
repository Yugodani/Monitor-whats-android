package com.monitorwhatsapp.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log
import com.monitorwhatsapp.models.CallData
import java.text.SimpleDateFormat
import java.util.*

class CallReceiver : BroadcastReceiver() {

    private val TAG = "CallReceiver"
    private var lastState = TelephonyManager.CALL_STATE_IDLE
    private var incomingNumber: String? = null
    private var callStartTime: Long = 0

    override fun onReceive(context: Context, intent: Intent) {
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                // Chamada recebida
                incomingNumber = number
                lastState = TelephonyManager.CALL_STATE_RINGING
                Log.d(TAG, "Chamada recebida de: $number")
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                // Chamada atendida ou realizada
                if (lastState != TelephonyManager.CALL_STATE_OFFHOOK) {
                    callStartTime = System.currentTimeMillis()
                    lastState = TelephonyManager.CALL_STATE_OFFHOOK
                }
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                // Chamada finalizada
                if (lastState == TelephonyManager.CALL_STATE_OFFHOOK) {
                    // Chamada foi atendida
                    val duration = (System.currentTimeMillis() - callStartTime) / 1000

                    val callData = CallData(
                        phone_number = incomingNumber ?: "unknown",
                        contact_name = null,
                        call_type = if (incomingNumber != null) "incoming" else "outgoing",
                        duration = duration,
                        call_date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                            .format(Date(callStartTime))
                    )

                    Log.d(TAG, "Chamada finalizada: $duration segundos")

                    // Aqui você enviaria para a API
                }
                lastState = TelephonyManager.CALL_STATE_IDLE
            }
        }
    }
}