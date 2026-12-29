package com.bookamigo.shared.platform

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.interop.UIKitView
import androidx.compose.ui.unit.dp
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanFalse
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.Foundation.*
import platform.MapKit.MKCoordinateRegionMakeWithDistance
import platform.MapKit.MKMapView
import platform.MapKit.MKPointAnnotation
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.kSecAttrAccount
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString

actual fun platformName(): String = "iOS"

@OptIn(ExperimentalForeignApi::class)
private class IosKeychainSessionStorage : SecureTokenStorage {
    private val service = "com.bookamigo.session"
    private val json = Json { ignoreUnknownKeys = true }

    private fun queryMap(returnData: Boolean = false): MutableMap<Any?, Any?> = mutableMapOf(
        kSecClass to kSecClassGenericPassword,
        kSecAttrAccount to service,
        kSecMatchLimit to kSecMatchLimitOne,
        kSecReturnData to if (returnData) kCFBooleanTrue else kCFBooleanFalse,
    )

    @Suppress("UNCHECKED_CAST")
    private fun <T> withCFDictionary(map: Map<Any?, Any?>, block: (CFDictionaryRef?) -> T): T {
        val cfRef = CFBridgingRetain(map)
        return try {
            block(cfRef as CFDictionaryRef?)
        } finally {
            if (cfRef != null) CFRelease(cfRef)
        }
    }

    override suspend fun saveSession(
        token: String,
        user: com.bookamigo.shared.model.AuthUser,
        refreshToken: String?,
    ) {
        val bytes = json.encodeToString(StoredAuthSession(token, user, refreshToken)).encodeToByteArray()
        if (bytes.isEmpty()) return
        val data = bytes.usePinned { pinned ->
            NSData.dataWithBytes(bytes = pinned.addressOf(0), length = bytes.size.toULong())
        }
        val deleteQuery = mutableMapOf<Any?, Any?>(
            kSecClass to kSecClassGenericPassword,
            kSecAttrAccount to service,
        )
        withCFDictionary(deleteQuery) { cfDel ->
            SecItemDelete(cfDel)
        }
        val addQuery = mutableMapOf<Any?, Any?>(
            kSecClass to kSecClassGenericPassword,
            kSecAttrAccount to service,
            kSecValueData to data,
        )
        val status = withCFDictionary(addQuery) { cfAdd ->
            SecItemAdd(cfAdd, null)
        }
        check(status == 0) { "Unable to persist Keychain session (status=$status)." }
    }

    override suspend fun getSession(): StoredAuthSession? = memScoped {
        val result = alloc<CFTypeRefVar>()
        val status = withCFDictionary(queryMap(returnData = true)) { cfQuery ->
            SecItemCopyMatching(cfQuery, result.ptr)
        }
        if (status != 0) return@memScoped null
        val data = CFBridgingRelease(result.value) as? NSData ?: return@memScoped null
        val length = data.length.toInt()
        if (length <= 0) return@memScoped null
        val bytes = ByteArray(length)
        bytes.usePinned { pinned ->
            data.getBytes(pinned.addressOf(0), data.length)
        }
        runCatching { json.decodeFromString<StoredAuthSession>(bytes.decodeToString()) }.getOrNull()
    }

    override suspend fun clearSession() {
        val deleteQuery = mutableMapOf<Any?, Any?>(
            kSecClass to kSecClassGenericPassword,
            kSecAttrAccount to service,
        )
        withCFDictionary(deleteQuery) { cfDel ->
            SecItemDelete(cfDel)
        }
    }
}

actual fun createPlatformTokenStorage(): SecureTokenStorage = IosKeychainSessionStorage()

/**
 * Native iOS Firebase bridge populated by `BookAmigoApp.swift` using `FirebaseAuth`
 * (`PhoneAuthProvider.provider()`) and `FirebaseMessaging` (`Messaging.messaging()`).
 */
object IosFirebaseBridge {
    var authAdapter: FirebaseAuthAdapter? = null
    var pushAdapter: PushNotificationAdapter? = null
}

object IosLocationBridge { var provider: LocationProvider? = null }

private class DefaultIosLocationProvider : LocationProvider {
    override fun isConfigured() = IosLocationBridge.provider?.isConfigured() ?: false
    override suspend fun requestPermission() = IosLocationBridge.provider?.requestPermission() ?: false
    override suspend fun getCurrentLocation() = IosLocationBridge.provider?.getCurrentLocation()
    override suspend fun reverseGeocode(latitude: Double, longitude: Double) = IosLocationBridge.provider?.reverseGeocode(latitude, longitude)
    override fun startUpdates(intervalMillis: Long, onUpdate: (LocationSample) -> Unit) = IosLocationBridge.provider?.startUpdates(intervalMillis, onUpdate) ?: Unit
    override fun stopUpdates() { IosLocationBridge.provider?.stopUpdates() }
}

actual fun createLocationProvider(): LocationProvider = DefaultIosLocationProvider()

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun AuthorizedMap(latitude: Double, longitude: Double, label: String) {
    UIKitView(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
        factory = {
            MKMapView().apply {
                val coordinate = CLLocationCoordinate2DMake(latitude, longitude)
                setRegion(MKCoordinateRegionMakeWithDistance(coordinate, 1200.0, 1200.0), animated = false)
                addAnnotation(MKPointAnnotation().apply {
                    setCoordinate(coordinate)
                    setTitle(label)
                })
            }
        },
    )
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun InteractiveLocationPickerMap(
    latitude: Double,
    longitude: Double,
    markerLabel: String,
    onLocationChanged: (Double, Double) -> Unit,
    modifier: Modifier,
) {
    UIKitView(
        modifier = modifier.fillMaxWidth().height(176.dp),
        factory = {
            MKMapView().apply {
                val coordinate = CLLocationCoordinate2DMake(latitude, longitude)
                setRegion(MKCoordinateRegionMakeWithDistance(coordinate, 900.0, 900.0), animated = false)
                addAnnotation(MKPointAnnotation().apply { setCoordinate(coordinate); setTitle(markerLabel) })
            }
        },
        update = { mapView ->
            val coordinate = CLLocationCoordinate2DMake(latitude, longitude)
            mapView.setRegion(MKCoordinateRegionMakeWithDistance(coordinate, 900.0, 900.0), animated = true)
            mapView.removeAnnotations(mapView.annotations)
            mapView.addAnnotation(MKPointAnnotation().apply { setCoordinate(coordinate); setTitle(markerLabel) })
        },
    )
}

actual fun openNavigation(latitude: Double, longitude: Double) {
    openExternalDirections(latitude, longitude, null, null)
}

actual fun openExternalDirections(
    latitude: Double?,
    longitude: Double?,
    formattedAddress: String?,
    label: String?,
): Boolean {
    val dest = buildDirectionsDestinationLabel(latitude, longitude, formattedAddress) ?: return false
    val app = UIApplication.sharedApplication
    val googleUrl = NSURL(string = "comgooglemaps://?daddr=$dest&directionsmode=driving")
    if (googleUrl != null && app.canOpenURL(googleUrl)) {
        return app.openURL(googleUrl)
    }
    val appleUrl = NSURL(string = "https://maps.apple.com/?daddr=$dest&dirflg=d")
    if (appleUrl != null && app.canOpenURL(appleUrl)) {
        return app.openURL(appleUrl)
    }
    return false
}

private class DefaultIosFirebaseAuthAdapter : FirebaseAuthAdapter {
    override fun isConfigured(): Boolean = IosFirebaseBridge.authAdapter?.isConfigured() ?: false

    override suspend fun sendOtp(phoneNumber: String): FirebasePhoneAuthResult =
        IosFirebaseBridge.authAdapter?.sendOtp(phoneNumber)
            ?: FirebasePhoneAuthResult.Unavailable(
                "iOS FirebaseAuth bridge is not initialized."
            )

    override suspend fun verifyOtp(
        verificationId: String,
        code: String,
    ): FirebasePhoneAuthResult =
        IosFirebaseBridge.authAdapter?.verifyOtp(verificationId, code)
            ?: FirebasePhoneAuthResult.Unavailable(
                "iOS FirebaseAuth bridge is not initialized."
            )
}

private class DefaultIosPushNotificationAdapter : PushNotificationAdapter {
    override fun isConfigured(): Boolean = IosFirebaseBridge.pushAdapter?.isConfigured() ?: false
    override suspend fun requestPermission(): Boolean =
        IosFirebaseBridge.pushAdapter?.requestPermission() ?: false
    override suspend fun getFcmToken(): String? =
        IosFirebaseBridge.pushAdapter?.getFcmToken()
}

actual fun createFirebaseAuthAdapter(): FirebaseAuthAdapter = DefaultIosFirebaseAuthAdapter()

actual fun createPushNotificationAdapter(): PushNotificationAdapter =
    DefaultIosPushNotificationAdapter()

actual fun upcomingIstDates(days: Int): List<Pair<String, String>> {
    val tz = NSTimeZone.timeZoneWithName("Asia/Kolkata") ?: NSTimeZone.localTimeZone
    val cal = NSCalendar.currentCalendar.apply { setTimeZone(tz) }
    val now = NSDate()
    val isoFmt = NSDateFormatter().apply {
        setTimeZone(tz)
        setDateFormat("yyyy-MM-dd")
    }
    val labelFmt = NSDateFormatter().apply {
        setTimeZone(tz)
        setDateFormat("MMM d")
    }
    return (0 until days).map { offset ->
        val target = cal.dateByAddingUnit(
            NSCalendarUnitDay,
            offset.toLong(),
            now,
            0uL,
        ) ?: now
        labelFmt.stringFromDate(target) to isoFmt.stringFromDate(target)
    }
}

object IosFilePickerBridge {
    var pickerAdapter: FilePickerAdapter? = null
}

actual fun createFilePickerAdapter(): FilePickerAdapter = object : FilePickerAdapter {
    override fun isConfigured(): Boolean = IosFilePickerBridge.pickerAdapter?.isConfigured() ?: false
    override suspend fun pickFile(allowedMimeTypes: List<String>): SelectedFile? =
        IosFilePickerBridge.pickerAdapter?.pickFile(allowedMimeTypes)
}

object IosMediaCaptureBridge {
    var captureAdapter: MediaCaptureAdapter? = null
}

actual fun createMediaCaptureAdapter(): MediaCaptureAdapter = object : MediaCaptureAdapter {
    override fun isCameraSupported(): Boolean =
        IosMediaCaptureBridge.captureAdapter?.isCameraSupported() ?: false

    override suspend fun capturePhoto(): MediaPickResult =
        IosMediaCaptureBridge.captureAdapter?.capturePhoto()
            ?: MediaPickResult.Error("Camera capture is unavailable on this device.")

    override suspend fun pickImageFromGallery(): MediaPickResult =
        IosMediaCaptureBridge.captureAdapter?.pickImageFromGallery()
            ?: MediaPickResult.Error("Photo library picker is unavailable on this device.")

    override suspend fun pickDocument(allowedMimeTypes: List<String>): MediaPickResult =
        IosMediaCaptureBridge.captureAdapter?.pickDocument(allowedMimeTypes)
            ?: IosFilePickerBridge.pickerAdapter?.pickFile(allowedMimeTypes)?.let {
                MediaPickResult.Success(it)
            }
            ?: MediaPickResult.Cancelled
}

object IosVoiceBioBridge {
    var adapter: VoiceBioAdapter? = null
}

actual fun createVoiceBioAdapter(): VoiceBioAdapter = object : VoiceBioAdapter {
    override fun isSpeechRecognitionSupported(): Boolean =
        IosVoiceBioBridge.adapter?.isSpeechRecognitionSupported() ?: false

    override fun isAudioRecordingSupported(): Boolean =
        IosVoiceBioBridge.adapter?.isAudioRecordingSupported() ?: false

    override suspend fun speakAndTranscribe(languageTag: String): VoiceCaptureResult =
        IosVoiceBioBridge.adapter?.speakAndTranscribe(languageTag)
            ?: VoiceCaptureResult.Error("Speech recognition requires iOS native speech permissions.")

    override suspend fun startAudioRecording(): Result<Unit> =
        IosVoiceBioBridge.adapter?.startAudioRecording()
            ?: Result.failure(IllegalStateException("Audio recording is unavailable on iOS simulator."))

    override suspend fun stopAudioRecording(): VoiceCaptureResult =
        IosVoiceBioBridge.adapter?.stopAudioRecording()
            ?: VoiceCaptureResult.Error("Audio recording is unavailable.")

    override suspend fun playAudio(bytes: ByteArray): Result<Unit> =
        IosVoiceBioBridge.adapter?.playAudio(bytes)
            ?: Result.failure(IllegalStateException("Audio playback is unavailable."))

    override suspend fun playAudioUrl(url: String): Result<Unit> =
        IosVoiceBioBridge.adapter?.playAudioUrl(url)
            ?: Result.failure(IllegalStateException("Audio playback is unavailable."))

    override fun stopPlayback() {
        IosVoiceBioBridge.adapter?.stopPlayback()
    }
}

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? = runCatching {
    org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
}.getOrNull()

actual fun currentUtcMillis(): Long =
    (NSDate().timeIntervalSinceReferenceDate + 978307200.0).toLong() * 1000L

actual fun formatEpochMillisToDisplayDate(utcMillis: Long): String {
    val secondsSince1970 = utcMillis.toDouble() / 1000.0
    val date = NSDate.dateWithTimeIntervalSince1970(secondsSince1970)
    val formatter = NSDateFormatter().apply {
        setTimeZone(NSTimeZone.timeZoneWithName("UTC") ?: NSTimeZone.localTimeZone)
        setDateFormat("dd MMM yyyy")
    }
    return formatter.stringFromDate(date)
}

actual fun registerBackHandler(onBack: (() -> Boolean)?) {
    // iOS uses SwiftUI / Compose navigation back button and swipe gestures.
}

object IosRazorpayBridge {
    var adapter: RazorpayCheckoutAdapter? = null
}

actual fun createRazorpayCheckoutAdapter(): RazorpayCheckoutAdapter = object : RazorpayCheckoutAdapter {
    override fun isConfigured(): Boolean = IosRazorpayBridge.adapter?.isConfigured() ?: false
    override suspend fun openCheckout(
        keyId: String,
        orderId: String,
        amountPaise: Int,
        currency: String,
        description: String,
        customerName: String?,
        customerEmail: String?,
        customerPhone: String?,
    ): RazorpayCheckoutResult = IosRazorpayBridge.adapter?.openCheckout(
        keyId = keyId,
        orderId = orderId,
        amountPaise = amountPaise,
        currency = currency,
        description = description,
        customerName = customerName,
        customerEmail = customerEmail,
        customerPhone = customerPhone,
    ) ?: RazorpayCheckoutResult.Error(-1, "Razorpay checkout is not initialized on iOS.")
}

actual fun areNotificationsEnabled(): Boolean = IosFirebaseBridge.pushAdapter?.isConfigured() ?: false

actual fun openNotificationSettings(): Boolean {
    val app = UIApplication.sharedApplication
    val settingsUrl = NSURL(string = UIApplicationOpenSettingsURLString) ?: return false
    return if (app.canOpenURL(settingsUrl)) app.openURL(settingsUrl) else false
}
