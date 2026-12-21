package com.bookamigo.shared.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import android.content.Intent
import android.net.Uri
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore

actual fun platformName(): String = "Android"

private class AndroidKeystoreSessionStorage(private val context: Context) : SecureTokenStorage {
    private val prefs = context.getSharedPreferences("bookamigo_secure_session", Context.MODE_PRIVATE)
    private val alias = "bookamigo.session.v1"
    private val json = Json { ignoreUnknownKeys = true }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!store.containsAlias(alias)) {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setUserAuthenticationRequired(false)
                    .build())
                generateKey()
            }
        }
        return (store.getEntry(alias, null) as KeyStore.SecretKeyEntry).secretKey
    }

    override suspend fun saveSession(token: String, user: com.bookamigo.shared.model.AuthUser, refreshToken: String?) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val payload = json.encodeToString(StoredAuthSession(token, user, refreshToken)).toByteArray(Charsets.UTF_8)
        val value = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(cipher.doFinal(payload), Base64.NO_WRAP)
        check(prefs.edit().putString("session", value).commit()) { "Unable to persist secure session." }
    }

    override suspend fun getSession(): StoredAuthSession? = runCatching {
        val parts = prefs.getString("session", null)?.split(":", limit = 2) ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.DEFAULT)))
        }
        json.decodeFromString<StoredAuthSession>(cipher.doFinal(Base64.decode(parts[1], Base64.DEFAULT)).toString(Charsets.UTF_8))
    }.getOrNull()

    override suspend fun clearSession() { prefs.edit().remove("session").commit() }
}

object AndroidAppContext {
    var applicationContext: Context? = null
}


actual fun createPlatformTokenStorage(): SecureTokenStorage =
    AndroidAppContext.applicationContext?.let(::AndroidKeystoreSessionStorage)
        ?: InMemoryTokenStorage()

/**
 * Native Android Firebase bridge populated by `mobile/android` MainActivity/Application
 * using `com.google.firebase.auth.FirebaseAuth` and `FirebaseMessaging`.
 */
object AndroidFirebaseBridge {
    var authAdapter: FirebaseAuthAdapter? = null
    var pushAdapter: PushNotificationAdapter? = null
}

object AndroidLocationBridge { var provider: LocationProvider? = null }

private class DefaultAndroidLocationProvider : LocationProvider {
    override fun isConfigured() = AndroidLocationBridge.provider?.isConfigured() ?: false
    override suspend fun requestPermission() = AndroidLocationBridge.provider?.requestPermission() ?: false
    override suspend fun getCurrentLocation() = AndroidLocationBridge.provider?.getCurrentLocation()
    override suspend fun reverseGeocode(latitude: Double, longitude: Double) = AndroidLocationBridge.provider?.reverseGeocode(latitude, longitude)
    override fun startUpdates(intervalMillis: Long, onUpdate: (LocationSample) -> Unit) = AndroidLocationBridge.provider?.startUpdates(intervalMillis, onUpdate) ?: Unit
    override fun stopUpdates() { AndroidLocationBridge.provider?.stopUpdates() }
}

actual fun createLocationProvider(): LocationProvider = DefaultAndroidLocationProvider()

@Composable
actual fun AuthorizedMap(latitude: Double, longitude: Double, label: String) {
    val point = LatLng(latitude, longitude)
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(point, 15f)
    }
    LaunchedEffect(latitude, longitude) {
        camera.position = CameraPosition.fromLatLngZoom(point, 15f)
    }
    GoogleMap(modifier = Modifier.fillMaxWidth().height(240.dp), cameraPositionState = camera) {
        Marker(state = MarkerState(point), title = label)
    }
}

actual fun openNavigation(latitude: Double, longitude: Double) {
    AndroidNavigationBridge.open?.invoke(latitude, longitude)
}

object AndroidNavigationBridge { var open: ((Double, Double) -> Unit)? = null }

private class DefaultAndroidFirebaseAuthAdapter : FirebaseAuthAdapter {
    override fun isConfigured(): Boolean = AndroidFirebaseBridge.authAdapter?.isConfigured() ?: false

    override suspend fun sendOtp(phoneNumber: String): FirebasePhoneAuthResult =
        AndroidFirebaseBridge.authAdapter?.sendOtp(phoneNumber)
            ?: FirebasePhoneAuthResult.Unavailable(
                "Android FirebaseAuth bridge is not initialized."
            )

    override suspend fun verifyOtp(
        verificationId: String,
        code: String,
    ): FirebasePhoneAuthResult =
        AndroidFirebaseBridge.authAdapter?.verifyOtp(verificationId, code)
            ?: FirebasePhoneAuthResult.Unavailable(
                "Android FirebaseAuth bridge is not initialized."
            )

    override fun setAutoVerifiedListener(
        listener: ((verificationId: String, result: FirebasePhoneAuthResult) -> Unit)?,
    ) {
        AndroidFirebaseBridge.authAdapter?.setAutoVerifiedListener(listener)
    }
}

private class DefaultAndroidPushNotificationAdapter : PushNotificationAdapter {
    override fun isConfigured(): Boolean = AndroidFirebaseBridge.pushAdapter?.isConfigured() ?: false
    override suspend fun requestPermission(): Boolean =
        AndroidFirebaseBridge.pushAdapter?.requestPermission() ?: false
    override suspend fun getFcmToken(): String? =
        AndroidFirebaseBridge.pushAdapter?.getFcmToken()
}

actual fun createFirebaseAuthAdapter(): FirebaseAuthAdapter = DefaultAndroidFirebaseAuthAdapter()

actual fun createPushNotificationAdapter(): PushNotificationAdapter =
    DefaultAndroidPushNotificationAdapter()

actual fun upcomingIstDates(days: Int): List<Pair<String, String>> {
    val zone = java.time.ZoneId.of("Asia/Kolkata")
    val today = java.time.LocalDate.now(zone)
    val fmtLabel = java.time.format.DateTimeFormatter.ofPattern("MMM d")
    return (0 until days).map { offset ->
        val d = today.plusDays(offset.toLong())
        d.format(fmtLabel) to d.toString()
    }
}

object AndroidFilePickerBridge {
    var pickerAdapter: FilePickerAdapter? = null
}

object AndroidBackBridge {
    var onBack: (() -> Boolean)? = null
}

actual fun registerBackHandler(onBack: (() -> Boolean)?) {
    AndroidBackBridge.onBack = onBack
}

object AndroidRazorpayBridge {
    var adapter: RazorpayCheckoutAdapter? = null
}

actual fun createRazorpayCheckoutAdapter(): RazorpayCheckoutAdapter = object : RazorpayCheckoutAdapter {
    override fun isConfigured(): Boolean = AndroidRazorpayBridge.adapter?.isConfigured() ?: false
    override suspend fun openCheckout(
        keyId: String,
        orderId: String,
        amountPaise: Int,
        currency: String,
        description: String,
        customerName: String?,
        customerEmail: String?,
        customerPhone: String?,
    ): RazorpayCheckoutResult = AndroidRazorpayBridge.adapter?.openCheckout(
        keyId = keyId,
        orderId = orderId,
        amountPaise = amountPaise,
        currency = currency,
        description = description,
        customerName = customerName,
        customerEmail = customerEmail,
        customerPhone = customerPhone,
    ) ?: RazorpayCheckoutResult.Error(-1, "Razorpay checkout bridge is not initialized.")
}

actual fun createFilePickerAdapter(): FilePickerAdapter = object : FilePickerAdapter {
    override fun isConfigured(): Boolean = AndroidFilePickerBridge.pickerAdapter?.isConfigured() ?: false
    override suspend fun pickFile(allowedMimeTypes: List<String>): SelectedFile? =
        AndroidFilePickerBridge.pickerAdapter?.pickFile(allowedMimeTypes)
}
