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
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.Foundation.*
import platform.MapKit.MKCoordinateRegionMakeWithDistance
import platform.MapKit.MKMapView
import platform.MapKit.MKPointAnnotation
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecDuplicateItem
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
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
    private val service = "com.bookamigo.app.auth"
    private val account = "com.bookamigo.session"
    private val json = Json { ignoreUnknownKeys = true }

    // Safe in-memory mirror so restricted Keychain entitlements (e.g. free Personal Team)
    // or simulator glitches never crash the app to a blank screen right after login/OTP.
    private var memoryCache: StoredAuthSession? = null

    private fun withBaseQuery(
        includeData: NSData? = null,
        returnData: Boolean = false,
        block: (CFDictionaryRef?) -> Unit,
    ) {
        val dict: CFMutableDictionaryRef = CFDictionaryCreateMutable(
            kCFAllocatorDefault,
            0,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr,
        ) ?: return
        val retainedRefs = mutableListOf<CFTypeRef>()
        fun retain(obj: Any): CFTypeRef? {
            val r = CFBridgingRetain(obj)
            if (r != null) retainedRefs.add(r)
            return r
        }
        try {
            CFDictionarySetValue(dict, kSecClass, kSecClassGenericPassword)
            retain(service)?.let { CFDictionarySetValue(dict, kSecAttrService, it) }
            retain(account)?.let { CFDictionarySetValue(dict, kSecAttrAccount, it) }
            if (includeData != null) {
                CFDictionarySetValue(dict, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
                retain(includeData)?.let { CFDictionarySetValue(dict, kSecValueData, it) }
            }
            if (returnData) {
                CFDictionarySetValue(dict, kSecMatchLimit, kSecMatchLimitOne)
                CFDictionarySetValue(dict, kSecReturnData, kCFBooleanTrue)
            }
            block(dict)
        } finally {
            retainedRefs.forEach { CFRelease(it) }
            CFRelease(dict)
        }
    }

    override suspend fun saveSession(
        token: String,
        user: com.bookamigo.shared.model.AuthUser,
        refreshToken: String?,
    ) {
        val session = StoredAuthSession(token, user, refreshToken)
        memoryCache = session
        runCatching {
            val bytes = json.encodeToString(session).encodeToByteArray()
            if (bytes.isEmpty()) return@runCatching
            val data = bytes.usePinned { pinned ->
                NSData.dataWithBytes(bytes = pinned.addressOf(0), length = bytes.size.toULong())
            }
            var addStatus = -1
            withBaseQuery(includeData = data) { addQuery ->
                addStatus = SecItemAdd(addQuery, null)
            }
            if (addStatus == errSecDuplicateItem) {
                val attrsDict: CFMutableDictionaryRef = CFDictionaryCreateMutable(
                    kCFAllocatorDefault,
                    0,
                    kCFTypeDictionaryKeyCallBacks.ptr,
                    kCFTypeDictionaryValueCallBacks.ptr,
                ) ?: return@runCatching
                val retainedData = CFBridgingRetain(data)
                try {
                    if (retainedData != null) {
                        CFDictionarySetValue(attrsDict, kSecValueData, retainedData)
                    }
                    CFDictionarySetValue(
                        attrsDict,
                        kSecAttrAccessible,
                        kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
                    )
                    withBaseQuery { matchQuery ->
                        SecItemUpdate(matchQuery, attrsDict)
                    }
                } finally {
                    if (retainedData != null) CFRelease(retainedData)
                    CFRelease(attrsDict)
                }
            }
        }
    }

    override suspend fun getSession(): StoredAuthSession? = memScoped {
        memoryCache?.let { return@memScoped it }
        val parsed = runCatching {
            val result = alloc<CFTypeRefVar>()
            var status = -1
            withBaseQuery(returnData = true) { query ->
                status = SecItemCopyMatching(query, result.ptr)
            }
            if (status != errSecSuccess) return@runCatching null
            val rawValue = result.value ?: return@runCatching null
            val data = CFBridgingRelease(rawValue) as? NSData ?: return@runCatching null
            val length = data.length.toInt()
            if (length <= 0) return@runCatching null
            val bytes = ByteArray(length)
            bytes.usePinned { pinned ->
                data.getBytes(pinned.addressOf(0), data.length)
            }
            json.decodeFromString<StoredAuthSession>(bytes.decodeToString())
        }.getOrNull()
        if (parsed != null) memoryCache = parsed
        parsed
    }

    override suspend fun clearSession() {
        memoryCache = null
        runCatching {
            withBaseQuery { query ->
                SecItemDelete(query)
            }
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
        update = { mapView ->
            val coordinate = CLLocationCoordinate2DMake(latitude, longitude)
            mapView.setRegion(MKCoordinateRegionMakeWithDistance(coordinate, 1200.0, 1200.0), animated = false)
            mapView.removeAnnotations(mapView.annotations)
            mapView.addAnnotation(MKPointAnnotation().apply {
                setCoordinate(coordinate)
                setTitle(label)
            })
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
        runCatching {
            IosFirebaseBridge.authAdapter?.sendOtp(phoneNumber)
                ?: FirebasePhoneAuthResult.Unavailable("iOS FirebaseAuth bridge is not initialized.")
        }.getOrElse { err ->
            FirebasePhoneAuthResult.Error(err.message ?: "Unable to send OTP on iOS right now.")
        }

    override suspend fun verifyOtp(
        verificationId: String,
        code: String,
    ): FirebasePhoneAuthResult =
        runCatching {
            IosFirebaseBridge.authAdapter?.verifyOtp(verificationId, code)
                ?: FirebasePhoneAuthResult.Unavailable("iOS FirebaseAuth bridge is not initialized.")
        }.getOrElse { err ->
            FirebasePhoneAuthResult.Error(err.message ?: "Unable to verify OTP on iOS right now.")
        }
}

private class DefaultIosPushNotificationAdapter : PushNotificationAdapter {
    override fun isConfigured(): Boolean = IosFirebaseBridge.pushAdapter?.isConfigured() ?: false
    override suspend fun requestPermission(): Boolean =
        runCatching { IosFirebaseBridge.pushAdapter?.requestPermission() ?: false }.getOrDefault(false)
    override suspend fun getFcmToken(): String? =
        runCatching { IosFirebaseBridge.pushAdapter?.getFcmToken() }.getOrNull()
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
        runCatching { IosFilePickerBridge.pickerAdapter?.pickFile(allowedMimeTypes) }.getOrNull()
}

object IosMediaCaptureBridge {
    var captureAdapter: MediaCaptureAdapter? = null
}

actual fun createMediaCaptureAdapter(): MediaCaptureAdapter = object : MediaCaptureAdapter {
    override fun isCameraSupported(): Boolean =
        IosMediaCaptureBridge.captureAdapter?.isCameraSupported() ?: false

    override suspend fun capturePhoto(): MediaPickResult =
        runCatching {
            IosMediaCaptureBridge.captureAdapter?.capturePhoto()
                ?: MediaPickResult.Error("Camera capture is unavailable on this device.")
        }.getOrElse { MediaPickResult.Error(it.message ?: "Unable to capture photo.") }

    override suspend fun pickImageFromGallery(): MediaPickResult =
        runCatching {
            IosMediaCaptureBridge.captureAdapter?.pickImageFromGallery()
                ?: MediaPickResult.Error("Photo library picker is unavailable on this device.")
        }.getOrElse { MediaPickResult.Error(it.message ?: "Unable to open photo library.") }

    override suspend fun pickDocument(allowedMimeTypes: List<String>): MediaPickResult =
        runCatching {
            IosMediaCaptureBridge.captureAdapter?.pickDocument(allowedMimeTypes)
                ?: IosFilePickerBridge.pickerAdapter?.pickFile(allowedMimeTypes)?.let {
                    MediaPickResult.Success(it)
                }
                ?: MediaPickResult.Cancelled
        }.getOrElse { MediaPickResult.Error(it.message ?: "Unable to pick document.") }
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
            ?: Result.failure(IllegalStateException("Audio recording is unavailable on this device."))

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
    ): RazorpayCheckoutResult = runCatching {
        IosRazorpayBridge.adapter?.openCheckout(
            keyId = keyId,
            orderId = orderId,
            amountPaise = amountPaise,
            currency = currency,
            description = description,
            customerName = customerName,
            customerEmail = customerEmail,
            customerPhone = customerPhone,
        ) ?: RazorpayCheckoutResult.Error(-1, "Razorpay checkout is not initialized on iOS.")
    }.getOrElse { err ->
        RazorpayCheckoutResult.Error(-1, err.message ?: "Payment checkout failed on iOS.")
    }
}

actual fun areNotificationsEnabled(): Boolean = IosFirebaseBridge.pushAdapter?.isConfigured() ?: false

actual fun openNotificationSettings(): Boolean {
    val app = UIApplication.sharedApplication
    val settingsUrl = NSURL(string = UIApplicationOpenSettingsURLString) ?: return false
    return if (app.canOpenURL(settingsUrl)) app.openURL(settingsUrl) else false
}
