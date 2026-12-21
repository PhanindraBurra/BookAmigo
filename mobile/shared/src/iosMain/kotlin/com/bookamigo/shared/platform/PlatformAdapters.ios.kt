package com.bookamigo.shared.platform

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.interop.UIKitView
import androidx.compose.ui.unit.dp
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.MKCoordinateRegionMakeWithDistance
import platform.MapKit.MKMapView
import platform.MapKit.MKPointAnnotation
import platform.UIKit.UIApplication
import platform.Foundation.NSLocale
import platform.Foundation.NSURL
import platform.Foundation.NSData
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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.CFTypeRefVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.addressOf
import platform.CoreFoundation.kCFBooleanTrue

actual fun platformName(): String = "iOS"

@OptIn(ExperimentalForeignApi::class)
private class IosKeychainSessionStorage : SecureTokenStorage {
    private val service = "com.bookamigo.session"
    private val json = Json { ignoreUnknownKeys = true }

    private fun query(returnData: Boolean = false): MutableMap<Any?, Any?> = mutableMapOf(
        kSecClass as Any? to kSecClassGenericPassword as Any?,
        kSecAttrAccount as Any? to service,
        kSecMatchLimit as Any? to kSecMatchLimitOne,
        kSecReturnData as Any? to if (returnData) kCFBooleanTrue else false,
    )

    override suspend fun saveSession(token: String, user: com.bookamigo.shared.model.AuthUser, refreshToken: String?) {
        val bytes = json.encodeToString(StoredAuthSession(token, user, refreshToken)).encodeToByteArray()
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        SecItemDelete(query().toMap())
        val item = query().apply { put(kSecValueData as Any?, data) }
        check(SecItemAdd(item.toMap(), null) == 0) { "Unable to persist Keychain session." }
    }

    override suspend fun getSession(): StoredAuthSession? = memScoped {
        val result = alloc<CFTypeRefVar<Any?>>()
        if (SecItemCopyMatching(query(returnData = true).toMap(), result.ptr) != 0) return@memScoped null
        val data = result.value as? NSData ?: return@memScoped null
        val bytes = ByteArray(data.length.toInt())
        bytes.usePinned { data.getBytes(it.addressOf(0), data.length) }
        runCatching { json.decodeFromString<StoredAuthSession>(bytes.decodeToString()) }.getOrNull()
    }
    override suspend fun clearSession() { SecItemDelete(query().toMap()) }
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
            .height(240.dp)
            .clip(RoundedCornerShape(12.dp)),
        factory = {
            MKMapView().apply {
                val coordinate = CLLocationCoordinate2DMake(latitude, longitude)
                setRegion(MKCoordinateRegionMakeWithDistance(coordinate, 1200.0, 1200.0), animated = false)
                addAnnotation(MKPointAnnotation().apply { setCoordinate(coordinate); title = label })
            }
        },
        update = { mapView ->
            val coordinate = CLLocationCoordinate2DMake(latitude, longitude)
            mapView.removeAnnotations(mapView.annotations)
            mapView.addAnnotation(MKPointAnnotation().apply { setCoordinate(coordinate); title = label })
            mapView.setRegion(MKCoordinateRegionMakeWithDistance(coordinate, 1200.0, 1200.0), animated = true)
        },
    )
}

actual fun openNavigation(latitude: Double, longitude: Double) {
    val url = NSURL(string = "https://maps.apple.com/?daddr=$latitude,$longitude") ?: return
    UIApplication.sharedApplication.openURL(
        url = url,
        options = emptyMap<Any?, Any?>(),
        completionHandler = null,
    )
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
    val tz = platform.Foundation.NSTimeZone.timeZoneWithName("Asia/Kolkata")
        ?: platform.Foundation.NSTimeZone.localTimeZone
    val posixLocale = NSLocale(localeIdentifier = "en_US_POSIX")
    val cal = platform.Foundation.NSCalendar.currentCalendar.apply { timeZone = tz }
    val now = platform.Foundation.NSDate()
    val isoFmt = platform.Foundation.NSDateFormatter().apply {
        locale = posixLocale
        timeZone = tz
        dateFormat = "yyyy-MM-dd"
    }
    val labelFmt = platform.Foundation.NSDateFormatter().apply {
        locale = posixLocale
        timeZone = tz
        dateFormat = "MMM d"
    }
    return (0 until days).map { offset ->
        val target = cal.dateByAddingUnit(
            platform.Foundation.NSCalendarUnitDay,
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

actual fun registerBackHandler(onBack: (() -> Boolean)?) {
    // iOS uses SwiftUI / Compose navigation back button and swipe gestures.
}
