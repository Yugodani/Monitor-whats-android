package com.monitorwhatsapp.api

import com.monitorwhatsapp.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val apiService: ApiService = retrofit.create(ApiService::class.java)
}

interface ApiService {

    @POST("api/token/")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @POST("api/devices/devices/")
    suspend fun registerDevice(@Body device: DeviceRegistration): Response<DeviceRegistration>

    @POST("api/calls/sync/bulk/")
    suspend fun syncCalls(@Body body: Map<String, Any>): Response<Map<String, Any>>

    @POST("api/messages/sync/bulk/")
    suspend fun syncMessages(@Body body: Map<String, Any>): Response<Map<String, Any>>

    @POST("api/whatsapp/sync/bulk/")
    suspend fun syncWhatsApp(@Body body: Map<String, Any>): Response<Map<String, Any>>
}