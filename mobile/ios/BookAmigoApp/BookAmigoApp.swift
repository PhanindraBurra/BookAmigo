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
import BookAmigoShared
#if canImport(Razorpay)
import Razorpay
#endif

private func topMostViewController() -> UIViewController? {
    let scene = UIApplication.shared.connectedScenes
        .compactMap { $0 as? UIWindowScene }
        .first { $0.activationState == .foregroundActive }
        ?? UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
    var top = scene?.windows.first { $0.isKeyWindow }?.rootViewController
        ?? scene?.windows.first?.rootViewController
    while let presented = top?.presentedViewController {
        top = presented
    }
    return top
}

private func toKotlinByteArray(_ data: Data) -> KotlinByteArray {
    let arr = KotlinByteArray(size: Int32(data.count))
    data.withUnsafeBytes { raw in
        guard let ptr = raw.bindMemory(to: Int8.self).baseAddress else { return }
        for i in 0..<data.count {
            arr.set(index: Int32(i), value: ptr[i])
        }
    }
    return arr
}

class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, MessagingDelegate {
    private let filePickerAdapter = IosNativeFilePickerAdapter()

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        if FirebaseApp.app() == nil,
           Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil {
            FirebaseApp.configure()
        }
        UNUserNotificationCenter.current().delegate = self
        Messaging.messaging().delegate = self
        wireIosBridges(application: application)
        return true
    }

    func application(
        _ application: UIApplication,
        didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data
    ) {
        Messaging.messaging().apnsToken = deviceToken
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .badge, .sound])
    }

    func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        // Token is fetched on demand via PushNotificationAdapter.getFcmToken().
    }

    private func wireIosBridges(application: UIApplication) {
        IosFirebaseBridge.shared.authAdapter = IosNativeFirebaseAuthAdapter()
        IosFirebaseBridge.shared.pushAdapter = IosNativePushNotificationAdapter(application: application)
        IosFilePickerBridge.shared.pickerAdapter = filePickerAdapter
        IosMediaCaptureBridge.shared.captureAdapter = IosNativeMediaCaptureAdapter(documentDelegate: filePickerAdapter)
        IosLocationBridge.shared.provider = IosNativeLocationProvider()
        IosRazorpayBridge.shared.adapter = IosNativeRazorpayAdapter()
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

    func isConfigured() -> Bool {
        CLLocationManager.locationServicesEnabled()
    }

    func requestPermission() async throws -> KotlinBoolean {
        let current = manager.authorizationStatus
        if current == .authorizedAlways || current == .authorizedWhenInUse {
            return KotlinBoolean(bool: true)
        }
        if current == .denied || current == .restricted {
            return KotlinBoolean(bool: false)
        }
        DispatchQueue.main.async {
            self.manager.requestWhenInUseAuthorization()
        }
        for _ in 0..<40 {
            try await Task.sleep(nanoseconds: 250_000_000)
            let status = manager.authorizationStatus
            if status == .authorizedAlways || status == .authorizedWhenInUse {
                return KotlinBoolean(bool: true)
            }
            if status == .denied || status == .restricted {
                return KotlinBoolean(bool: false)
            }
        }
        return KotlinBoolean(bool: false)
    }

    func getCurrentLocation() async throws -> LocationSample? {
        guard CLLocationManager.locationServicesEnabled() else { return nil }
        let status = manager.authorizationStatus
        guard status == .authorizedAlways || status == .authorizedWhenInUse else { return nil }
        return await withCheckedContinuation { continuation in
            if let existing = oneShotContinuation {
                existing.resume(returning: nil)
            }
            oneShotContinuation = continuation
            DispatchQueue.main.async {
                self.manager.requestLocation()
            }
        }
    }

    func reverseGeocode(latitude: Double, longitude: Double) async throws -> GeocodedAddress? {
        let location = CLLocation(latitude: latitude, longitude: longitude)
        return await withCheckedContinuation { continuation in
            geocoder.reverseGeocodeLocation(location) { placemarks, _ in
                guard let placemark = placemarks?.first else {
                    continuation.resume(returning: nil)
                    return
                }
                let streetParts = [
                    placemark.subThoroughfare,
                    placemark.thoroughfare,
                    placemark.subLocality,
                ].compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
                let line1 = streetParts.joined(separator: ", ")
                let city = (placemark.locality ?? placemark.subAdministrativeArea ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                let pincode = (placemark.postalCode ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                let landmark = placemark.areasOfInterest?.first?.trimmingCharacters(in: .whitespacesAndNewlines)
                if line1.isEmpty && city.isEmpty && pincode.isEmpty {
                    continuation.resume(returning: nil)
                    return
                }
                continuation.resume(
                    returning: GeocodedAddress(
                        line1: line1.isEmpty ? city : line1,
                        city: city,
                        pincode: pincode,
                        landmark: landmark?.isEmpty == true ? nil : landmark
                    )
                )
            }
        }
    }

    func startUpdates(intervalMillis: Int64, onUpdate: @escaping (LocationSample) -> Void) {
        callback = onUpdate
        DispatchQueue.main.async {
            self.manager.startUpdatingLocation()
        }
    }

    func stopUpdates() {
        DispatchQueue.main.async {
            self.manager.stopUpdatingLocation()
        }
        callback = nil
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let location = locations.last else { return }
        let sample = LocationSample(
            latitude: location.coordinate.latitude,
            longitude: location.coordinate.longitude,
            recordedAt: ISO8601DateFormatter().string(from: location.timestamp)
        )
        if let cont = oneShotContinuation {
            oneShotContinuation = nil
            cont.resume(returning: sample)
        }
        callback?(sample)
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        if let cont = oneShotContinuation {
            oneShotContinuation = nil
            cont.resume(returning: nil)
        }
    }
}

private final class IosNativeRazorpayAdapter: NSObject, RazorpayCheckoutAdapter {
    #if canImport(Razorpay)
    private var razorpay: RazorpayCheckout?
    private var continuation: CheckedContinuation<RazorpayCheckoutResult, Never>?
    private var pendingOrderId: String = ""
    #endif

    func isConfigured() -> Bool {
        #if canImport(Razorpay)
        return true
        #else
        return false
        #endif
    }

    func openCheckout(
        keyId: String,
        orderId: String,
        amountPaise: Int32,
        currency: String,
        description: String,
        customerName: String?,
        customerEmail: String?,
        customerPhone: String?
    ) async throws -> RazorpayCheckoutResult {
        #if canImport(Razorpay)
        return await withCheckedContinuation { cont in
            DispatchQueue.main.async {
                guard let presenter = topMostViewController() else {
                    cont.resume(returning: RazorpayCheckoutResultError(
                        code: -1,
                        message: "Unable to open Razorpay checkout screen.",
                        reason: "Unable to open Razorpay checkout screen."
                    ))
                    return
                }
                if let existing = self.continuation {
                    existing.resume(returning: RazorpayCheckoutResultCancelled(reason: "Replaced by a new checkout request."))
                }
                self.continuation = cont
                self.pendingOrderId = orderId
                let checkout = RazorpayCheckout.initWithKey(keyId, andDelegateWithData: self)
                self.razorpay = checkout
                var prefill: [String: Any] = [:]
                if let name = customerName, !name.isEmpty { prefill["name"] = name }
                if let email = customerEmail, !email.isEmpty { prefill["email"] = email }
                if let phone = customerPhone, !phone.isEmpty { prefill["contact"] = phone }
                let options: [String: Any] = [
                    "order_id": orderId,
                    "amount": amountPaise,
                    "currency": currency,
                    "name": "BookAmigo",
                    "description": description,
                    "prefill": prefill,
                    "theme": ["color": "#0B1739"],
                ]
                checkout.open(options, displayController: presenter)
            }
        }
        #else
        let msg = "Razorpay iOS SDK is not linked in this Xcode build yet. Add razorpay-pod via CocoaPods or SPM."
        return RazorpayCheckoutResultError(code: -1, message: msg, reason: msg)
        #endif
    }
}

#if canImport(Razorpay)
extension IosNativeRazorpayAdapter: RazorpayPaymentCompletionProtocolWithData {
    func onPaymentSuccess(_ payment_id: String, andData response: [AnyHashable: Any]?) {
        let resolvedOrderId = (response?["razorpay_order_id"] as? String) ?? pendingOrderId
        let signature = (response?["razorpay_signature"] as? String) ?? ""
        continuation?.resume(returning: RazorpayCheckoutResultSuccess(
            orderId: resolvedOrderId,
            paymentId: payment_id,
            signature: signature
        ))
        continuation = nil
        razorpay = nil
    }

    func onPaymentError(_ code: Int32, description str: String, andData response: [AnyHashable: Any]?) {
        if code == 0 || str.lowercased().contains("cancel") {
            continuation?.resume(returning: RazorpayCheckoutResultCancelled(reason: str))
        } else {
            continuation?.resume(returning: RazorpayCheckoutResultError(code: code, message: str, reason: str))
        }
        continuation = nil
        razorpay = nil
    }
}
#endif

private final class IosNativeFirebaseAuthAdapter: FirebaseAuthAdapter {
    func isConfigured() -> Bool {
        FirebaseApp.app() != nil
    }

    func setAutoVerifiedListener(listener: ((String, FirebasePhoneAuthResult) -> Void)?) {
        // Optional SMS auto-verification callback (Android SMS Retriever only).
    }

    func sendOtp(phoneNumber: String) async throws -> FirebasePhoneAuthResult {
        try await withCheckedThrowingContinuation { continuation in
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
        FirebaseApp.app() != nil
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
        try await withCheckedThrowingContinuation { continuation in
            Messaging.messaging().token { token, _ in
                continuation.resume(returning: token)
            }
        }
    }
}

private final class IosNativeFilePickerAdapter: NSObject, FilePickerAdapter, UIDocumentPickerDelegate {
    private var continuation: CheckedContinuation<SelectedFile?, Never>?

    func isConfigured() -> Bool {
        true
    }

    func pickFile(allowedMimeTypes: [String]) async throws -> SelectedFile? {
        await withCheckedContinuation { cont in
            self.continuation = cont
            DispatchQueue.main.async {
                var types: [UTType] = [.pdf, .jpeg, .png]
                if #available(iOS 14.0, *) {
                    types.append(.webP)
                }
                let picker = UIDocumentPickerViewController(forOpeningContentTypes: types, asCopy: true)
                picker.delegate = self
                topMostViewController()?.present(picker, animated: true)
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
        let mime: String
        switch ext {
        case "pdf": mime = "application/pdf"
        case "png": mime = "image/png"
        case "webp": mime = "image/webp"
        default: mime = "image/jpeg"
        }
        continuation?.resume(returning: SelectedFile(fileName: url.lastPathComponent, mimeType: mime, bytes: toKotlinByteArray(data)))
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
                topMostViewController()?.present(picker, animated: true)
            }
        }
    }

    func pickImageFromGallery() async throws -> MediaPickResult {
        await withCheckedContinuation { cont in
            self.continuation = cont
            DispatchQueue.main.async {
                var config = PHPickerConfiguration(photoLibrary: .shared())
                config.filter = .images
                config.selectionLimit = 1
                let picker = PHPickerViewController(configuration: config)
                picker.delegate = self
                topMostViewController()?.present(picker, animated: true)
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
        continuation?.resume(returning: MediaPickResultSuccess(file: SelectedFile(fileName: "camera-photo.jpg", mimeType: "image/jpeg", bytes: toKotlinByteArray(data))))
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
            self.continuation?.resume(returning: MediaPickResultSuccess(file: SelectedFile(fileName: "gallery-image.jpg", mimeType: "image/jpeg", bytes: toKotlinByteArray(data))))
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
