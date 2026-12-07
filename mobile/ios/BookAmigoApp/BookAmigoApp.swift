import SwiftUI
import UserNotifications
import FirebaseCore
import FirebaseAuth
import FirebaseMessaging
import shared

class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, MessagingDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        FirebaseApp.configure()
        UNUserNotificationCenter.current().delegate = self
        Messaging.messaging().delegate = self
        wireIosFirebaseBridge(application: application)
        return true
    }

    func application(
        _ application: UIApplication,
        didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data
    ) {
        Messaging.messaging().apnsToken = deviceToken
    }

    private func wireIosFirebaseBridge(application: UIApplication) {
        IosFirebaseBridge.shared.authAdapter = IosNativeFirebaseAuthAdapter()
        IosFirebaseBridge.shared.pushAdapter = IosNativePushNotificationAdapter(application: application)
    }
}

private final class IosNativeFirebaseAuthAdapter: FirebaseAuthAdapter {
    func isConfigured() -> Bool {
        return FirebaseApp.app() != nil
    }

    func sendOtp(phoneNumber: String) async throws -> FirebasePhoneAuthResult {
        return try await withCheckedThrowingContinuation { continuation in
            PhoneAuthProvider.provider().verifyPhoneNumber(phoneNumber, uiDelegate: nil) { verificationID, error in
                if let error = error {
                    continuation.resume(returning: FirebasePhoneAuthResultError(message: error.localizedDescription))
                    return
                }
                if let verificationID = verificationID {
                    continuation.resume(returning: FirebasePhoneAuthResultCodeSent(verificationId: verificationID))
                } else {
                    continuation.resume(returning: FirebasePhoneAuthResultError(message: "Missing verification ID."))
                }
            }
        }
    }

    func verifyOtp(verificationId: String, code: String) async throws -> FirebasePhoneAuthResult {
        let credential = PhoneAuthProvider.provider().credential(withVerificationID: verificationId, verificationCode: code)
        return try await withCheckedThrowingContinuation { continuation in
            Auth.auth().signIn(with: credential) { authResult, error in
                if let error = error {
                    continuation.resume(returning: FirebasePhoneAuthResultError(message: error.localizedDescription))
                    return
                }
                authResult?.user.getIDToken { idToken, tokenError in
                    if let tokenError = tokenError {
                        continuation.resume(returning: FirebasePhoneAuthResultError(message: tokenError.localizedDescription))
                    } else if let idToken = idToken {
                        continuation.resume(returning: FirebasePhoneAuthResultVerified(idToken: idToken))
                    } else {
                        continuation.resume(returning: FirebasePhoneAuthResultError(message: "Missing ID token."))
                    }
                }
            }
        }
    }
}

private final class IosNativePushNotificationAdapter: PushNotificationAdapter {
    private let application: UIApplication

    init(application: UIApplication) {
        self.application = application
    }

    func isConfigured() -> Bool {
        return FirebaseApp.app() != nil
    }

    func requestPermission() async throws -> KotlinBoolean {
        let granted = try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound])
        if granted {
            await MainActor.run {
                application.registerForRemoteNotifications()
            }
        }
        return KotlinBoolean(bool: granted)
    }

    func getFcmToken() async throws -> String? {
        return try await withCheckedThrowingContinuation { continuation in
            Messaging.messaging().token { token, _ in
                continuation.resume(returning: token)
            }
        }
    }
}

@main
struct BookAmigoApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
