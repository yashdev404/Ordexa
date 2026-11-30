package com.example.ordexa.data.remote

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Singleton API Client managing the Retrofit instance, OkHttpClient interceptors,
 * and base URL transitions between emulator local address and cloud deployed backend.
 */
object ApiClient {

    @Volatile
    private var service: OrdexaApiService? = null

    fun getService(): OrdexaApiService {
        return service ?: synchronized(this) {
            service ?: buildService().also { service = it }
        }
    }

    fun resetClient() {
        synchronized(this) {
            service = null
        }
    }

    private fun buildService(): OrdexaApiService {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val authInterceptor = Interceptor { chain ->
            val requestBuilder = chain.request().newBuilder()
            NetworkConfig.authToken?.let { token ->
                requestBuilder.addHeader("Authorization", "Bearer $token")
            }
            requestBuilder.addHeader("Accept", "application/json")
            chain.proceed(requestBuilder.build())
        }

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .addInterceptor(authInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(NetworkConfig.currentBaseUrl.value)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OrdexaApiService::class.java)
    }
}
