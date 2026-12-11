package com.bookamigo.shared.platform

import androidx.compose.runtime.Composable

interface SecureTokenStorage {
    suspend fun saveToken(token: String)
    suspend fun getToken(): String?
    suspend fun clearToken()
}

class InMemoryTokenStorage : SecureTokenStorage {
    private var token: String? = null
    override suspend fun saveToken(token: String) {
        this.token = token
    }
    override suspend fun getToken(): String? = token
    override suspend fun clearToken() {
        token = null
    }
}

data class AppConfig(
    val apiBaseUrl: String,
    val marketplaceBaseUrl: String? = null,
    val isProduction: Boolean = false,
)

expect fun platformName(): String

expect fun createPlatformTokenStorage(): SecureTokenStorage

sealed interface FirebasePhoneAuthResult {
    data class CodeSent(val verificationId: String) : FirebasePhoneAuthResult
    data class Verified(val idToken: String) : FirebasePhoneAuthResult
    data class Unavailable(val reason: String) : FirebasePhoneAuthResult
    data class Error(val message: String) : FirebasePhoneAuthResult
}

interface FirebaseAuthAdapter {
    fun isConfigured(): Boolean
    suspend fun sendOtp(phoneNumber: String): FirebasePhoneAuthResult
    suspend fun verifyOtp(verificationId: String, code: String): FirebasePhoneAuthResult
}

interface PushNotificationAdapter {
    fun isConfigured(): Boolean
    suspend fun requestPermission(): Boolean
    suspend fun getFcmToken(): String?
}

data class LocationSample(val latitude: Double, val longitude: Double, val recordedAt: String)

interface LocationProvider {
    fun isConfigured(): Boolean
    suspend fun requestPermission(): Boolean
    fun startUpdates(intervalMillis: Long = 15_000L, onUpdate: (LocationSample) -> Unit)
    fun stopUpdates()
}

expect fun createLocationProvider(): LocationProvider

@Composable
expect fun AuthorizedMap(latitude: Double, longitude: Double, label: String)

expect fun openNavigation(latitude: Double, longitude: Double)

expect fun createFirebaseAuthAdapter(): FirebaseAuthAdapter

expect fun createPushNotificationAdapter(): PushNotificationAdapter

expect fun upcomingIstDates(days: Int = 4): List<Pair<String, String>>

data class SelectedFile(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
)

interface FilePickerAdapter {
    fun isConfigured(): Boolean
    suspend fun pickFile(allowedMimeTypes: List<String>): SelectedFile?
}

expect fun createFilePickerAdapter(): FilePickerAdapter

expect fun registerBackHandler(onBack: (() -> Boolean)?)
