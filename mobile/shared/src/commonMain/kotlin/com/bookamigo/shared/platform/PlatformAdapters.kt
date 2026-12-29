package com.bookamigo.shared.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.bookamigo.shared.model.AuthUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

data class NotificationDeepLinkTarget(
    val openScreen: String,
    val bookingId: String? = null,
    val offerId: String? = null,
)

object NotificationDeepLinkBus {
    private val _pendingTarget = MutableStateFlow<NotificationDeepLinkTarget?>(null)
    val pendingTarget: StateFlow<NotificationDeepLinkTarget?> = _pendingTarget.asStateFlow()

    fun publish(target: NotificationDeepLinkTarget) {
        _pendingTarget.value = target
    }

    fun clear() {
        _pendingTarget.value = null
    }
}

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

sealed interface RazorpayCheckoutResult {
    data class Success(
        val orderId: String,
        val paymentId: String,
        val signature: String,
    ) : RazorpayCheckoutResult

    data class Cancelled(val reason: String = "Payment cancelled.") : RazorpayCheckoutResult
    data class Error(val code: Int, val message: String, val reason: String = message) : RazorpayCheckoutResult
}

interface RazorpayCheckoutAdapter {
    fun isConfigured(): Boolean
    suspend fun openCheckout(
        keyId: String,
        orderId: String,
        amountPaise: Int,
        currency: String = "INR",
        description: String,
        customerName: String? = null,
        customerEmail: String? = null,
        customerPhone: String? = null,
    ): RazorpayCheckoutResult
}

expect fun createRazorpayCheckoutAdapter(): RazorpayCheckoutAdapter

expect fun createLocationProvider(): LocationProvider

@Composable
expect fun AuthorizedMap(latitude: Double, longitude: Double, label: String)

@Composable
expect fun InteractiveLocationPickerMap(
    latitude: Double,
    longitude: Double,
    markerLabel: String,
    onLocationChanged: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
)

expect fun openNavigation(latitude: Double, longitude: Double)

expect fun openExternalDirections(
    latitude: Double?,
    longitude: Double?,
    formattedAddress: String?,
    label: String? = null,
): Boolean

fun isValidCoordinatePair(latitude: Double?, longitude: Double?): Boolean {
    if (latitude == null || longitude == null) return false
    if (latitude.isNaN() || longitude.isNaN()) return false
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
    return !(latitude == 0.0 && longitude == 0.0)
}

fun percentEncodeQueryValue(raw: String): String = buildString {
    for (byte in raw.encodeToByteArray()) {
        val ch = byte.toInt() and 0xFF
        val isSafe = (ch in 'A'.code..'Z'.code) ||
            (ch in 'a'.code..'z'.code) ||
            (ch in '0'.code..'9'.code) ||
            ch == '-'.code || ch == '_'.code || ch == '.'.code || ch == '~'.code
        if (isSafe) {
            append(ch.toChar())
        } else if (ch == ' '.code) {
            append('+')
        } else {
            append('%')
            val hex = ch.toString(16).uppercase().padStart(2, '0')
            append(hex)
        }
    }
}

fun buildGoogleMapsDirectionsWebUrl(
    latitude: Double?,
    longitude: Double?,
    formattedAddress: String?,
): String? = when {
    isValidCoordinatePair(latitude, longitude) ->
        "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude"
    !formattedAddress.isNullOrBlank() ->
        "https://www.google.com/maps/dir/?api=1&destination=${percentEncodeQueryValue(formattedAddress.trim())}"
    else -> null
}

fun buildDirectionsDestinationLabel(
    latitude: Double?,
    longitude: Double?,
    formattedAddress: String?,
): String? = when {
    isValidCoordinatePair(latitude, longitude) -> "$latitude,$longitude"
    !formattedAddress.isNullOrBlank() -> percentEncodeQueryValue(formattedAddress.trim())
    else -> null
}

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

sealed interface MediaPickResult {
    data class Success(val file: SelectedFile) : MediaPickResult
    data object Cancelled : MediaPickResult
    data class PermissionDenied(val message: String) : MediaPickResult
    data class Error(val message: String) : MediaPickResult
}

interface MediaCaptureAdapter {
    fun isCameraSupported(): Boolean
    suspend fun capturePhoto(): MediaPickResult
    suspend fun pickImageFromGallery(): MediaPickResult
    suspend fun pickDocument(allowedMimeTypes: List<String>): MediaPickResult
}

expect fun createMediaCaptureAdapter(): MediaCaptureAdapter

sealed interface VoiceCaptureResult {
    data class Success(
        val transcript: String? = null,
        val audioFile: SelectedFile? = null,
    ) : VoiceCaptureResult
    data object Cancelled : VoiceCaptureResult
    data class PermissionDenied(val message: String) : VoiceCaptureResult
    data class Error(val message: String) : VoiceCaptureResult
}

interface VoiceBioAdapter {
    fun isSpeechRecognitionSupported(): Boolean
    fun isAudioRecordingSupported(): Boolean
    suspend fun speakAndTranscribe(languageTag: String): VoiceCaptureResult
    suspend fun startAudioRecording(): Result<Unit>
    suspend fun stopAudioRecording(): VoiceCaptureResult
    suspend fun playAudio(bytes: ByteArray): Result<Unit>
    suspend fun playAudioUrl(url: String): Result<Unit>
    fun stopPlayback()
}

expect fun createVoiceBioAdapter(): VoiceBioAdapter

expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?

expect fun currentUtcMillis(): Long

expect fun formatEpochMillisToDisplayDate(utcMillis: Long): String

expect fun registerBackHandler(onBack: (() -> Boolean)?)

expect fun areNotificationsEnabled(): Boolean

expect fun openNotificationSettings(): Boolean
