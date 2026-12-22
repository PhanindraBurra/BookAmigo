import SwiftUI
import UIKit
import PhotosUI
import AVFoundation
import UserNotifications
import UniformTypeIdentifiers
import FirebaseCore
import FirebaseAuth
import FirebaseMessaging
import CoreLocation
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
        IosFilePickerBridge.shared.pickerAdapter = IosNativeFilePickerAdapter()
        IosMediaCaptureBridge.shared.captureAdapter = IosNativeMediaCaptureAdapter(documentDelegate: IosNativeFilePickerAdapter())
        IosLocationBridge.shared.provider = IosNativeLocationProvider()
    }
}

private final class IosNativeLocationProvider: NSObject, LocationProvider, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var callback: ((LocationSample) -> Void)?

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
        manager.distanceFilter = 25
    }

    func isConfigured() -> Bool { CLLocationManager.locationServicesEnabled() }

    func requestPermission() async throws -> KotlinBoolean {
        if manager.authorizationStatus == .authorizedAlways || manager.authorizationStatus == .authorizedWhenInUse {
            return KotlinBoolean(bool: true)
        }
        manager.requestWhenInUseAuthorization()
        for _ in 0..<20 {
            try await Task.sleep(nanoseconds: 250_000_000)
            let status = manager.authorizationStatus
            if status == .authorizedAlways || status == .authorizedWhenInUse { return KotlinBoolean(bool: true) }
            if status == .denied || status == .restricted { return KotlinBoolean(bool: false) }
        }
        return KotlinBoolean(bool: false)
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
        callback?(LocationSample(latitude: location.coordinate.latitude, longitude: location.coordinate.longitude, recordedAt: ISO8601DateFormatter().string(from: location.timestamp)))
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
                UIApplication.shared.connectedScenes
                    .compactMap { $0 as? UIWindowScene }
                    .first?.windows.first?.rootViewController?
                    .present(picker, animated: true)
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

private final class IosNativeMediaCaptureAdapter: NSObject, MediaCaptureAdapter, UIImagePickerControllerDelegate, UINavigationControllerDelegate, PHPickerViewControllerDelegate {
    private let documentDelegate: IosNativeFilePickerAdapter
    private var continuation: CheckedContinuation<MediaPickResult, Never>?

    init(documentDelegate: IosNativeFilePickerAdapter) {
        self.documentDelegate = documentDelegate
    }

    func isCameraSupported() -> Bool {
        UIImagePickerController.isSourceTypeAvailable(.camera)
    }

    func capturePhoto() async throws -> MediaPickResult {
        guard UIImagePickerController.isSourceTypeAvailable(.camera) else {
            return MediaPickResultError(message: "Camera is unavailable on this device.")
        }
        let status = AVCaptureDevice.authorizationStatus(for: .video)
        if status == .denied || status == .restricted {
            return MediaPickResultPermissionDenied(message: "Camera permission was denied. Enable camera access in Settings or select from library.")
        }
        if status == .notDetermined {
            let granted = await AVCaptureDevice.requestAccess(for: .video)
            if !granted {
                return MediaPickResultPermissionDenied(message: "Camera permission was denied. Enable camera access in Settings or select from library.")
            }
        }
        return await withCheckedContinuation { cont in
            self.continuation = cont
            DispatchQueue.main.async {
                let picker = UIImagePickerController()
                picker.sourceType = .camera
                picker.delegate = self
                UIApplication.shared.connectedScenes
                    .compactMap { $0 as? UIWindowScene }
                    .first?.windows.first?.rootViewController?
                    .present(picker, animated: true)
            }
        }
    }

    func pickImageFromGallery() async throws -> MediaPickResult {
        return await withCheckedContinuation { cont in
            self.continuation = cont
            DispatchQueue.main.async {
                var config = PHPickerConfiguration(photoLibrary: .shared())
                config.filter = .images
                config.selectionLimit = 1
                let picker = PHPickerViewController(configuration: config)
                picker.delegate = self
                UIApplication.shared.connectedScenes
                    .compactMap { $0 as? UIWindowScene }
                    .first?.windows.first?.rootViewController?
                    .present(picker, animated: true)
            }
        }
    }

    func pickDocument(allowedMimeTypes: [String]) async throws -> MediaPickResult {
        if let selected = try await documentDelegate.pickFile(allowedMimeTypes: allowedMimeTypes) {
            return MediaPickResultSuccess(file: selected)
        }
        return MediaPickResultCancelled.shared
    }

    func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
        picker.dismiss(animated: true)
        continuation?.resume(returning: MediaPickResultCancelled.shared)
        continuation = nil
    }

    func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
        picker.dismiss(animated: true)
        guard let image = info[.originalImage] as? UIImage,
              let data = image.jpegData(compressionQuality: 0.85) else {
            continuation?.resume(returning: MediaPickResultError(message: "Failed to process captured photo."))
            continuation = nil
            return
        }
        if data.count > 5 * 1024 * 1024 {
            continuation?.resume(returning: MediaPickResultError(message: "Selected photo exceeds the 5 MB limit."))
            continuation = nil
            return
        }
        let bytes = data.withUnsafeBytes { raw -> KotlinByteArray in
            let ptr = raw.bindMemory(to: Int8.self)
            let arr = KotlinByteArray(size: Int32(data.count))
            for i in 0..<data.count { arr.set(index: Int32(i), value: ptr[i]) }
            return arr
        }
        continuation?.resume(returning: MediaPickResultSuccess(file: SelectedFile(fileName: "camera-photo.jpg", mimeType: "image/jpeg", bytes: bytes)))
        continuation = nil
    }

    func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
        picker.dismiss(animated: true)
        guard let provider = results.first?.itemProvider else {
            continuation?.resume(returning: MediaPickResultCancelled.shared)
            continuation = nil
            return
        }
        provider.loadDataRepresentation(forTypeIdentifier: UTType.image.identifier) { data, _ in
            guard let data else {
                self.continuation?.resume(returning: MediaPickResultError(message: "Could not load selected image."))
                self.continuation = nil
                return
            }
            if data.count > 5 * 1024 * 1024 {
                self.continuation?.resume(returning: MediaPickResultError(message: "Selected image exceeds the 5 MB limit."))
                self.continuation = nil
                return
            }
            let bytes = data.withUnsafeBytes { raw -> KotlinByteArray in
                let ptr = raw.bindMemory(to: Int8.self)
                let arr = KotlinByteArray(size: Int32(data.count))
                for i in 0..<data.count { arr.set(index: Int32(i), value: ptr[i]) }
                return arr
            }
            self.continuation?.resume(returning: MediaPickResultSuccess(file: SelectedFile(fileName: "gallery-image.jpg", mimeType: "image/jpeg", bytes: bytes)))
            self.continuation = nil
        }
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
