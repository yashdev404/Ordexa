package com.example.ordexa.data.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Centralized Networking Configuration for the Ordexa Android client.
 * Connects the mobile application to the deployed backend service or local development environment.
 */
object NetworkConfig {

    // Default Android Emulator loopback mapped to host port 8080
    const val EMULATOR_LOCAL_URL = "http://10.0.2.2:8080/api/v1/"

    // Production / Cloud deployed backend URL (Render / Railway / AWS / Docker)
    const val DEPLOYED_BACKEND_URL = "https://ordexa-backend.onrender.com/api/v1/"

    // Active Base URL currently utilized by Retrofit
    private val _currentBaseUrl = MutableStateFlow(EMULATOR_LOCAL_URL)
    val currentBaseUrl: StateFlow<String> = _currentBaseUrl.asStateFlow()

    // Active JWT token for authenticated requests
    var authToken: String? = null

    fun updateBaseUrl(newUrl: String) {
        val sanitized = if (newUrl.endsWith("/")) newUrl else "$newUrl/"
        _currentBaseUrl.value = sanitized
        ApiClient.resetClient()
    }

    fun useDeployedBackend() {
        updateBaseUrl(DEPLOYED_BACKEND_URL)
    }

    fun useLocalBackend() {
        updateBaseUrl(EMULATOR_LOCAL_URL)
    }
}
