package com.monitorwhatsapp.models

import android.os.Build

data class DeviceRegistration(
    val device_id: String,
    val device_name: String,
    val device_model: String,
    val manufacturer: String,
    val os_type: String = "android",
    val os_version: String,
    val app_version: String = "1.0.0",
    val phone_number: String = "",
    val imei: String = ""
) {
    companion object {
        fun fromContext(): DeviceRegistration {
            return DeviceRegistration(
                device_id = Build.getSerial() ?: "unknown",
                device_name = Build.MODEL,
                device_model = Build.MODEL,
                manufacturer = Build.MANUFACTURER,
                os_version = Build.VERSION.RELEASE,
                phone_number = ""  // Será preenchido depois
            )
        }
    }
}