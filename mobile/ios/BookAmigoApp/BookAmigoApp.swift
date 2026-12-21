import SwiftUI
import UserNotifications
import UniformTypeIdentifiers
import FirebaseCore
import FirebaseAuth
import FirebaseMessaging
import CoreLocation
import BookAmigoShared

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
        IosFilePickerBridge.shared.pickerAdapter = IosNativeFilePickerAdapter()
        IosLocationBridge.shared.provider = IosNativeLocationProvider()
    }
}

private final class IosNativeLocationProvider: NSObject, LocationProvider, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private let geocoder = CLGeocoder()
    private var callback: ((LocationSample) -> Void)?
    private var oneShotContinuation: CheckedContinuation<LocationSample?, Never>?

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
        manager.distanceFilter = 25
    }

    func isConfigured() -> Bool { CLLocationManager.locationServicesEnabled() }

    func requestPermission() async throws -> KotlinBoolean {
        let status = manager.authorizationStatus
        if status == .authorizedAlways || status == .authorizedWhenInUse {
            return KotlinBoolean(bool: true)
        }
        if status == .denied || status == .restricted {
            return KotlinBoolean(bool: false)
        }
        manager.requestWhenInUseAuthorization()
        for _ in 0..<20 {
            try await Task.sleep(nanoseconds: 250_000_000)
            let updated = manager.authorizationStatus
            if updated == .authorizedAlways || updated == .authorizedWhenInUse { return KotlinBoolean(bool: true) }
            if updated == .denied || updated == .restricted { return KotlinBoolean(bool: false) }
        }
        return KotlinBoolean(bool: false)
    }

    func getCurrentLocation() async throws -> LocationSample? {
        if let last = manager.location, abs(last.timestamp.timeIntervalSinceNow) < 60 {
            return LocationSample(
                latitude: last.coordinate.latitude,
                longitude: last.coordinate.longitude,
                recordedAt: ISO8601DateFormatter().string(from: last.timestamp)
            )
        }
        return await withCheckedContinuation { continuation in
            if let existing = self.oneShotContinuation {
                self.oneShotContinuation = nil
                existing.resume(returning: nil)
            }
            self.oneShotContinuation = continuation
            DispatchQueue.main.async {
                self.manager.requestLocation()
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 10) { [weak self] in
                guard let self = self, let pending = self.oneShotContinuation else { return }
                self.oneShotContinuation = nil
                pending.resume(returning: nil)
            }
        }
    }

    func reverseGeocode(latitude: Double, longitude: Double) async throws -> GeocodedAddress? {
        let location = CLLocation(latitude: latitude, longitude: longitude)
        return await withCheckedContinuation { continuation in
            geocoder.reverseGeocodeLocation(location) { placemarks, _ in
                guard let place = placemarks?.first else {
                    continuation.resume(returning: nil)
                    return
                }
                let streetParts = [place.subThoroughfare, place.thoroughfare, place.subLocality]
                    .compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }
                    .filter { !$0.isEmpty }
                let line1 = streetParts.joined(separator: ", ")
                let city = (place.locality ?? place.subAdministrativeArea ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                let pincode = (place.postalCode ?? "").filter { $0.isNumber }
                let landmark = place.areasOfInterest?.first?.trimmingCharacters(in: .whitespacesAndNewlines)
                if line1.isEmpty && city.isEmpty && pincode.isEmpty {
                    continuation.resume(returning: nil)
                    return
                }
                continuation.resume(
                    returning: GeocodedAddress(
                        line1: line1,
                        city: city,
                        pincode: pincode,
                        landmark: landmark?.isEmpty == false ? landmark : nil
                    )
                )
            }
        }
    }

    func startUpdates(intervalMillis: Int64, onUpdate: @escaping (LocationSample) -> Void) {
        callback = onUpdate
        manager.startUpdatingLocation()
    }

    func stopUpdates() {
        manager.stopUpdatingLocation()
        callback = nil
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let location = locations.last else { return }
        let sample = LocationSample(
            latitude: location.coordinate.latitude,
            longitude: location.coordinate.longitude,
            recordedAt: ISO8601DateFormatter().string(from: location.timestamp)
        )
        if let pending = oneShotContinuation {
            oneShotContinuation = nil
            pending.resume(returning: sample)
        }
        callback?(sample)
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        if let pending = oneShotContinuation {
            oneShotContinuation = nil
            pending.resume(returning: nil)
        }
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

private final class IosNativeFilePickerAdapter: NSObject, FilePickerAdapter, UIDocumentPickerDelegate {
    private var continuation: CheckedContinuation<SelectedFile?, Never>?

    func isConfigured() -> Bool {
        return true
    }

    func pickFile(allowedMimeTypes: [String]) async throws -> SelectedFile? {
        return await withCheckedContinuation { cont in
            self.continuation = cont
            DispatchQueue.main.async {
                let types: [UTType] = [.pdf, .jpeg, .png]
                let picker = UIDocumentPickerViewController(forOpeningContentTypes: types, asCopy: true)
                picker.delegate = self
                let scene = UIApplication.shared.connectedScenes
                    .compactMap { $0 as? UIWindowScene }
                    .first(where: { $0.activationState == .foregroundActive })
                let root = scene?.windows.first(where: { $0.isKeyWindow })?.rootViewController
                    ?? scene?.windows.first?.rootViewController
                root?.present(picker, animated: true)
            }
        }
    }

    func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) {
        continuation?.resume(returning: nil)
        continuation = nil
    }

    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        guard let url = urls.first else {
            continuation?.resume(returning: nil)
            continuation = nil
            return
        }
        let scoped = url.startAccessingSecurityScopedResource()
        defer { if scoped { url.stopAccessingSecurityScopedResource() } }
        let maxBytes = 5 * 1024 * 1024
        if let attrs = try? FileManager.default.attributesOfItem(atPath: url.path),
           let fileSize = attrs[.size] as? Int, fileSize > maxBytes {
            continuation?.resume(returning: nil)
            continuation = nil
            return
        }
        guard let data = try? Data(contentsOf: url), data.count <= maxBytes else {
            continuation?.resume(returning: nil)
            continuation = nil
            return
        }
        let ext = url.pathExtension.lowercased()
        let mime = ext == "pdf" ? "application/pdf" : (ext == "png" ? "image/png" : "image/jpeg")
        let bytes = data.withUnsafeBytes { raw -> KotlinByteArray in
            let ptr = raw.bindMemory(to: Int8.self)
            let arr = KotlinByteArray(size: Int32(data.count))
            for i in 0..<data.count { arr.set(index: Int32(i), value: ptr[i]) }
            return arr
        }
        continuation?.resume(returning: SelectedFile(fileName: url.lastPathComponent, mimeType: mime, bytes: bytes))
        continuation = nil
    }
}

@main
struct BookAmigoApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate

    var body: some Scene {
        WindowGroup {
            ContentView()
                .preferredColorScheme(.light)
        }
    }
}
