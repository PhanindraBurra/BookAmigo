package com.bookamigo.shared.platform

import androidx.compose.runtime.Composable
import com.bookamigo.shared.model.AuthUser
import kotlinx.serialization.Serializable

interface SecureTokenStorage {
    suspend fun saveSession(token: String, user: AuthUser, refreshToken: String? = null)
    suspend fun getSession(): StoredAuthSession?
    suspend fun clearSession()

    suspend fun saveToken(token: String) {
        val existing = getSession()
        if (existing != null) saveSession(token, existing.user, existing.refreshToken)
    }
    suspend fun getToken(): String? = getSession()?.token
    suspend fun getRefreshToken(): String? = getSession()?.refreshToken
    suspend fun clearToken() = clearSession()
}

class InMemoryTokenStorage : SecureTokenStorage {
    private var session: StoredAuthSession? = null
    override suspend fun saveSession(token: String, user: AuthUser, refreshToken: String?) { session = StoredAuthSession(token, user, refreshToken) }
    override suspend fun getSession(): StoredAuthSession? = session
    override suspend fun clearSession() { session = null }
}

@Serializable
data class StoredAuthSession(val token: String, val user: AuthUser, val refreshToken: String? = null)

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
    fun setAutoVerifiedListener(listener: ((verificationId: String, result: FirebasePhoneAuthResult) -> Unit)?) {}
}

interface PushNotificationAdapter {
    fun isConfigured(): Boolean
    suspend fun requestPermission(): Boolean
    suspend fun getFcmToken(): String?
}

data class LocationSample(val latitude: Double, val longitude: Double, val recordedAt: String)

data class GeocodedAddress(
    val line1: String,
    val city: String,
    val pincode: String,
    val landmark: String? = null,
)

interface LocationProvider {
    fun isConfigured(): Boolean
    suspend fun requestPermission(): Boolean
    suspend fun getCurrentLocation(): LocationSample? = null
    suspend fun reverseGeocode(latitude: Double, longitude: Double): GeocodedAddress? = null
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

sealed interface RazorpayCheckoutResult {
    data class Success(val orderId: String, val paymentId: String, val signature: String) : RazorpayCheckoutResult
    data class Cancelled(val reason: String) : RazorpayCheckoutResult
    data class Error(val code: Int, val reason: String) : RazorpayCheckoutResult
}

interface RazorpayCheckoutAdapter {
    fun isConfigured(): Boolean
    suspend fun openCheckout(
        keyId: String,
        orderId: String,
        amountPaise: Int,
        currency: String = "INR",
        description: String = "BookAmigo Service Booking",
        customerName: String? = null,
        customerEmail: String? = null,
        customerPhone: String? = null,
    ): RazorpayCheckoutResult
}

expect fun createRazorpayCheckoutAdapter(): RazorpayCheckoutAdapter

expect fun registerBackHandler(onBack: (() -> Boolean)?)
