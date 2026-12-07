package com.bookamigo.shared.platform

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
