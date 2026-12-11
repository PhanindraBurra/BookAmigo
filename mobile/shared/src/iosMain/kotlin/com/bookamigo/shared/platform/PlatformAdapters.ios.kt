package com.bookamigo.shared.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.MKCoordinateRegionMakeWithDistance
import platform.MapKit.MKMapView
import platform.MapKit.MKPointAnnotation
import platform.UIKit.UIApplication
import platform.Foundation.NSURL

actual fun platformName(): String = "iOS"

actual fun createPlatformTokenStorage(): SecureTokenStorage = InMemoryTokenStorage()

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
    override fun startUpdates(intervalMillis: Long, onUpdate: (LocationSample) -> Unit) = IosLocationBridge.provider?.startUpdates(intervalMillis, onUpdate) ?: Unit
    override fun stopUpdates() { IosLocationBridge.provider?.stopUpdates() }
}

actual fun createLocationProvider(): LocationProvider = DefaultIosLocationProvider()

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun AuthorizedMap(latitude: Double, longitude: Double, label: String) {
    UIKitView(factory = {
        MKMapView().apply {
            val coordinate = CLLocationCoordinate2DMake(latitude, longitude)
            setRegion(MKCoordinateRegionMakeWithDistance(coordinate, 1200.0, 1200.0), animated = false)
            addAnnotation(MKPointAnnotation().apply { setCoordinate(coordinate); title = label })
        }
    })
}

actual fun openNavigation(latitude: Double, longitude: Double) {
    NSURL(string = "http://maps.apple.com/?daddr=$latitude,$longitude")?.let { UIApplication.sharedApplication.openURL(it) }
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
    val cal = platform.Foundation.NSCalendar.currentCalendar.apply { timeZone = tz }
    val now = platform.Foundation.NSDate()
    val isoFmt = platform.Foundation.NSDateFormatter().apply {
        timeZone = tz
        dateFormat = "yyyy-MM-dd"
    }
    val labelFmt = platform.Foundation.NSDateFormatter().apply {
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

actual fun registerBackHandler(onBack: (() -> Boolean)?) {
    // iOS uses SwiftUI / Compose navigation back button and swipe gestures.
}
