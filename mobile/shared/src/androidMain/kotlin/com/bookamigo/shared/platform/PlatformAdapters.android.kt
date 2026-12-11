package com.bookamigo.shared.platform

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import android.content.Intent
import android.net.Uri

actual fun platformName(): String = "Android"

actual fun createPlatformTokenStorage(): SecureTokenStorage = InMemoryTokenStorage()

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
    override fun startUpdates(intervalMillis: Long, onUpdate: (LocationSample) -> Unit) = AndroidLocationBridge.provider?.startUpdates(intervalMillis, onUpdate) ?: Unit
    override fun stopUpdates() { AndroidLocationBridge.provider?.stopUpdates() }
}

actual fun createLocationProvider(): LocationProvider = DefaultAndroidLocationProvider()

@Composable
actual fun AuthorizedMap(latitude: Double, longitude: Double, label: String) {
    val point = LatLng(latitude, longitude)
    val camera = rememberCameraPositionState()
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

actual fun createFilePickerAdapter(): FilePickerAdapter = object : FilePickerAdapter {
    override fun isConfigured(): Boolean = AndroidFilePickerBridge.pickerAdapter?.isConfigured() ?: false
    override suspend fun pickFile(allowedMimeTypes: List<String>): SelectedFile? =
        AndroidFilePickerBridge.pickerAdapter?.pickFile(allowedMimeTypes)
}
