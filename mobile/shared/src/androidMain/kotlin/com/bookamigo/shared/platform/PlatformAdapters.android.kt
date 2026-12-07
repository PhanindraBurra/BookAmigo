package com.bookamigo.shared.platform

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
