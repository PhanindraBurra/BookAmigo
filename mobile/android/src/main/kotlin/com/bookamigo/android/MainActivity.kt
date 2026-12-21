package com.bookamigo.android

import android.Manifest
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.bookamigo.shared.platform.AndroidFilePickerBridge
import com.bookamigo.shared.platform.AndroidFirebaseBridge
import com.bookamigo.shared.platform.AndroidLocationBridge
import com.bookamigo.shared.platform.AndroidNavigationBridge
import com.bookamigo.shared.platform.AndroidRazorpayBridge
import com.bookamigo.shared.platform.AndroidAppContext
import com.bookamigo.shared.platform.FilePickerAdapter
import com.bookamigo.shared.platform.FirebaseAuthAdapter
import com.bookamigo.shared.platform.FirebasePhoneAuthResult
import com.bookamigo.shared.platform.PushNotificationAdapter
import com.bookamigo.shared.platform.RazorpayCheckoutAdapter
import com.bookamigo.shared.platform.RazorpayCheckoutResult
import com.bookamigo.shared.platform.SelectedFile
import com.bookamigo.shared.platform.LocationProvider
import com.bookamigo.shared.platform.LocationSample
import com.bookamigo.shared.platform.GeocodedAddress
import com.bookamigo.shared.platform.platformName
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import com.razorpay.Checkout
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import org.json.JSONObject
import com.bookamigo.shared.ui.BookAmigoApp
import com.bookamigo.shared.ui.screens.PhoneOtpScreen
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.messaging.FirebaseMessaging
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import java.time.Instant

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
    private var permissionDeferred: CompletableDeferred<Boolean>? = null
    private var filePickerDeferred: CompletableDeferred<SelectedFile?>? = null
    private var locationPermissionDeferred: CompletableDeferred<Boolean>? = null
    private var locationCallback: LocationCallback? = null
    private var razorpayDeferred: CompletableDeferred<RazorpayCheckoutResult>? = null
    private var pendingRazorpayOrderId: String? = null

    private val openDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val selected = uri?.let { readUriToSelectedFile(it) }
            filePickerDeferred?.complete(selected)
            filePickerDeferred = null
        }

    private fun readUriToSelectedFile(uri: Uri): SelectedFile? {
        val maxBytes = 5L * 1024L * 1024L
        val mime = contentResolver.getType(uri) ?: "application/octet-stream"
        var name = "document"
        var size = -1L
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        if (size > maxBytes) return null
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.size > maxBytes) return null
        return SelectedFile(fileName = name, mimeType = mime, bytes = bytes)
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionDeferred?.complete(granted)
            permissionDeferred = null
        }

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            locationPermissionDeferred?.complete(
                grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            )
            locationPermissionDeferred = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        AndroidAppContext.applicationContext = applicationContext
        AndroidNavigationBridge.open = { latitude, longitude ->
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$latitude,$longitude")))
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.rgb(250, 246, 238),
                android.graphics.Color.rgb(250, 246, 238),
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.rgb(250, 246, 238),
                android.graphics.Color.rgb(250, 246, 238),
            ),
        )
        super.onCreate(savedInstanceState)
        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            android.util.Log.i("BookAmigoDebug", "build=${BuildConfig.DEBUG_BUILD_ID} applicationId=${BuildConfig.APPLICATION_ID}")
            installDebugCrashHandler()
            showPendingCrashReportIfAny()
        }
        runCatching { FirebaseApp.initializeApp(this) }
        runCatching { Checkout.preload(applicationContext) }
        runCatching { wireFirebaseAdapters() }
        wireRazorpayAdapter()
        wireLocationAdapter()
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val handled = com.bookamigo.shared.platform.AndroidBackBridge.onBack?.invoke() ?: false
                if (!handled) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })
        setContent {
            if (isDebuggable && intent.getBooleanExtra("BOOKAMIGO_OTP_FIXTURE", false)) {
                PhoneOtpScreen(
                    firebaseAuth = DebugOtpFixtureAdapter,
                    initialPhoneDigits = "9876543210",
                    initialVerificationId = "fixture-verification-id",
                    initialCooldownSeconds = 42,
                    onVerifiedIdToken = { _, _ -> Result.failure(IllegalStateException("Fixture does not authenticate")) },
                    onFallbackEmailLogin = { finish() },
                )
            } else {
                BookAmigoApp(
                    platform = platformName(),
                    apiBaseUrl = BuildConfig.API_BASE_URL,
                    marketplaceBaseUrl = BuildConfig.MARKETPLACE_BASE_URL.takeIf { it.isNotBlank() },
                )
            }
        }
    }

    private object DebugOtpFixtureAdapter : FirebaseAuthAdapter {
        override fun isConfigured(): Boolean = true
        override suspend fun sendOtp(phoneNumber: String): FirebasePhoneAuthResult =
            FirebasePhoneAuthResult.CodeSent("fixture-verification-id")
        override suspend fun verifyOtp(verificationId: String, code: String): FirebasePhoneAuthResult =
            FirebasePhoneAuthResult.Error("Fixture error: enter a valid test code.")
    }

    private fun installDebugCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val raw = android.util.Log.getStackTraceString(throwable)
                val redacted = raw
                    .replace(Regex("Bearer\\s+[A-Za-z0-9._-]+"), "Bearer [REDACTED]")
                    .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[EMAIL]")
                    .replace(Regex("\\+\\d{8,15}"), "[PHONE]")
                java.io.File(filesDir, "last_crash.txt").writeText(redacted.take(4000))
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun showPendingCrashReportIfAny() {
        val file = java.io.File(filesDir, "last_crash.txt")
        if (!file.exists()) return
        val report = runCatching { file.readText() }.getOrNull().orEmpty()
        file.delete()
        if (report.isBlank()) return
        AlertDialog.Builder(this)
            .setTitle("Debug Crash Report")
            .setMessage(report.take(1500))
            .setPositiveButton("Copy") { _, _ ->
                val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("BookAmigo Crash", report))
            }
            .setNegativeButton("Dismiss", null)
            .show()
    }

    private fun wireFirebaseAdapters() {
        val isReady = FirebaseApp.getApps(this).isNotEmpty()
        val auth = if (isReady) FirebaseAuth.getInstance() else null

        AndroidFilePickerBridge.pickerAdapter = object : FilePickerAdapter {
            override fun isConfigured(): Boolean = true
            override suspend fun pickFile(allowedMimeTypes: List<String>): SelectedFile? {
                val deferred = CompletableDeferred<SelectedFile?>()
                filePickerDeferred = deferred
                openDocumentLauncher.launch(allowedMimeTypes.toTypedArray())
                return deferred.await()
            }
        }

        AndroidFirebaseBridge.authAdapter = object : FirebaseAuthAdapter {
            private var lastResendPhone: String? = null
            private var lastResendToken: PhoneAuthProvider.ForceResendingToken? = null
            private var lastVerificationId: String? = null
            private var pendingAutoVerifiedVerificationId: String? = null
            private var pendingAutoVerifiedSmsCode: String? = null
            private var pendingAutoVerifiedResult: FirebasePhoneAuthResult.Verified? = null
            private var autoVerifiedListener: ((String, FirebasePhoneAuthResult) -> Unit)? = null

            override fun isConfigured(): Boolean = auth != null

            override fun setAutoVerifiedListener(
                listener: ((verificationId: String, result: FirebasePhoneAuthResult) -> Unit)?,
            ) {
                autoVerifiedListener = listener
            }

            override suspend fun sendOtp(phoneNumber: String): FirebasePhoneAuthResult {
                val firebaseAuth = auth
                    ?: return FirebasePhoneAuthResult.Unavailable("FirebaseApp not initialized.")
                pendingAutoVerifiedVerificationId = null
                pendingAutoVerifiedSmsCode = null
                pendingAutoVerifiedResult = null
                return suspendCancellableCoroutine { cont ->
                    var sessionVerificationId: String? = null
                    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                            firebaseAuth.signInWithCredential(credential)
                                .addOnSuccessListener { result ->
                                    result.user?.getIdToken(true)
                                        ?.addOnSuccessListener { tokenRes ->
                                            val token = tokenRes.token
                                            if (token != null) {
                                                val verified = FirebasePhoneAuthResult.Verified(token)
                                                if (cont.isActive) {
                                                    cont.resume(verified)
                                                } else {
                                                    val activeVid = sessionVerificationId ?: lastVerificationId.orEmpty()
                                                    pendingAutoVerifiedVerificationId = activeVid
                                                    pendingAutoVerifiedSmsCode = credential.smsCode
                                                    pendingAutoVerifiedResult = verified
                                                    runOnUiThread {
                                                        autoVerifiedListener?.invoke(activeVid, verified)
                                                    }
                                                }
                                            } else if (cont.isActive) {
                                                cont.resume(FirebasePhoneAuthResult.Error("Missing ID token."))
                                            }
                                        }
                                        ?.addOnFailureListener { e ->
                                            if (cont.isActive) {
                                                cont.resume(FirebasePhoneAuthResult.Error(e.message ?: "Token error"))
                                            }
                                        }
                                }
                                .addOnFailureListener { e ->
                                    if (cont.isActive) {
                                        cont.resume(FirebasePhoneAuthResult.Error(e.message ?: "Sign-in failed"))
                                    }
                                }
                        }

                        override fun onVerificationFailed(e: FirebaseException) {
                            if (cont.isActive) {
                                cont.resume(FirebasePhoneAuthResult.Error(e.message ?: "OTP send failed"))
                            }
                        }

                        override fun onCodeSent(
                            verificationId: String,
                            token: PhoneAuthProvider.ForceResendingToken,
                        ) {
                            lastResendPhone = phoneNumber
                            lastResendToken = token
                            lastVerificationId = verificationId
                            sessionVerificationId = verificationId
                            if (cont.isActive) {
                                cont.resume(FirebasePhoneAuthResult.CodeSent(verificationId))
                            }
                        }
                    }

                    val builder = PhoneAuthOptions.newBuilder(firebaseAuth)
                        .setPhoneNumber(phoneNumber)
                        .setTimeout(60L, TimeUnit.SECONDS)
                        .setActivity(this@MainActivity)
                        .setCallbacks(callbacks)
                    if (phoneNumber == lastResendPhone && lastResendToken != null) {
                        builder.setForceResendingToken(lastResendToken!!)
                    }
                    val options = builder.build()
                    runCatching { PhoneAuthProvider.verifyPhoneNumber(options) }
                        .onFailure { e ->
                            if (cont.isActive) {
                                cont.resume(FirebasePhoneAuthResult.Error(e.message ?: "Unable to send OTP"))
                            }
                        }
                }
            }

            override suspend fun verifyOtp(
                verificationId: String,
                code: String,
            ): FirebasePhoneAuthResult {
                val firebaseAuth = auth
                    ?: return FirebasePhoneAuthResult.Unavailable("FirebaseApp not initialized.")
                val cached = pendingAutoVerifiedResult
                if (
                    cached != null &&
                    verificationId == pendingAutoVerifiedVerificationId &&
                    (pendingAutoVerifiedSmsCode == null || pendingAutoVerifiedSmsCode == code)
                ) {
                    return cached
                }
                val credential = runCatching { PhoneAuthProvider.getCredential(verificationId, code) }
                    .getOrElse { e ->
                        return FirebasePhoneAuthResult.Error(e.message ?: "Invalid OTP")
                    }
                return suspendCancellableCoroutine { cont ->
                    firebaseAuth.signInWithCredential(credential)
                        .addOnSuccessListener { result ->
                            result.user?.getIdToken(true)
                                ?.addOnSuccessListener { tokenRes ->
                                    val token = tokenRes.token
                                    if (cont.isActive) {
                                        if (token != null) {
                                            cont.resume(FirebasePhoneAuthResult.Verified(token))
                                        } else {
                                            cont.resume(FirebasePhoneAuthResult.Error("Missing ID token."))
                                        }
                                    }
                                }
                                ?.addOnFailureListener { e ->
                                    if (cont.isActive) {
                                        cont.resume(FirebasePhoneAuthResult.Error(e.message ?: "Token error"))
                                    }
                                }
                        }
                        .addOnFailureListener { e ->
                            if (cont.isActive) {
                                cont.resume(FirebasePhoneAuthResult.Error(e.message ?: "Invalid OTP"))
                            }
                        }
                }
            }
        }

        AndroidFirebaseBridge.pushAdapter = object : PushNotificationAdapter {
            override fun isConfigured(): Boolean = isReady

            override suspend fun requestPermission(): Boolean {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
                val granted = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) return true
                val deferred = CompletableDeferred<Boolean>()
                permissionDeferred = deferred
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return deferred.await()
            }

            override suspend fun getFcmToken(): String? {
                if (!isReady) return null
                return suspendCancellableCoroutine { cont ->
                    FirebaseMessaging.getInstance().token
                        .addOnSuccessListener { token -> if (cont.isActive) cont.resume(token) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }
            }
        }
    }

    private fun wireLocationAdapter() {
        val client = LocationServices.getFusedLocationProviderClient(this)
        AndroidLocationBridge.provider = object : LocationProvider {
            override fun isConfigured(): Boolean = true

            override suspend fun requestPermission(): Boolean {
                val granted = ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (granted) return true
                val deferred = CompletableDeferred<Boolean>()
                locationPermissionDeferred = deferred
                locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                return deferred.await()
            }

            override suspend fun getCurrentLocation(): LocationSample? {
                val hasFine = ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val hasCoarse = ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (!hasFine && !hasCoarse) return null
                return suspendCancellableCoroutine { cont ->
                    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) {
                                if (loc != null) {
                                    cont.resume(LocationSample(loc.latitude, loc.longitude, Instant.ofEpochMilli(loc.time).toString()))
                                } else {
                                    client.lastLocation
                                        .addOnSuccessListener { last ->
                                            if (cont.isActive) {
                                                cont.resume(last?.let { LocationSample(it.latitude, it.longitude, Instant.ofEpochMilli(it.time).toString()) })
                                            }
                                        }
                                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                                }
                            }
                        }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }
            }

            @Suppress("DEPRECATION")
            override suspend fun reverseGeocode(latitude: Double, longitude: Double): GeocodedAddress? =
                withContext(Dispatchers.IO) {
                    runCatching {
                        val geocoder = Geocoder(this@MainActivity, Locale("en", "IN"))
                        val list = geocoder.getFromLocation(latitude, longitude, 1)
                        val addr = list?.firstOrNull() ?: return@runCatching null
                        val lineParts = listOfNotNull(
                            addr.featureName?.takeIf { it.isNotBlank() && !it.equals(addr.postalCode, true) },
                            addr.thoroughfare?.takeIf { it.isNotBlank() },
                            addr.subLocality?.takeIf { it.isNotBlank() },
                        ).distinct()
                        val fullLine = lineParts.joinToString(", ").ifBlank {
                            addr.getAddressLine(0).orEmpty().substringBefore(addr.locality.orEmpty()).trim(' ', ',')
                        }.ifBlank { "Current GPS Location" }
                        val city = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: "Rajahmundry"
                        val pin = addr.postalCode?.filter(Char::isDigit)?.take(6).orEmpty()
                        GeocodedAddress(
                            line1 = fullLine.take(120),
                            city = city.take(60),
                            pincode = pin,
                            landmark = addr.subLocality?.takeIf { it.isNotBlank() && !fullLine.contains(it, true) },
                        )
                    }.getOrNull()
                }

            override fun startUpdates(intervalMillis: Long, onUpdate: (LocationSample) -> Unit) {
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
                val callback = object : LocationCallback() {
                    override fun onLocationResult(result: LocationResult) {
                        result.lastLocation?.let { location ->
                            onUpdate(LocationSample(location.latitude, location.longitude, Instant.ofEpochMilli(location.time).toString()))
                        }
                    }
                }
                locationCallback = callback
                val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, intervalMillis)
                    .setMinUpdateDistanceMeters(25f)
                    .setWaitForAccurateLocation(false)
                    .build()
                client.requestLocationUpdates(request, callback, mainLooper)
            }

            override fun stopUpdates() {
                locationCallback?.let(client::removeLocationUpdates)
                locationCallback = null
            }
        }
    }

    private fun wireRazorpayAdapter() {
        AndroidRazorpayBridge.adapter = object : RazorpayCheckoutAdapter {
            override fun isConfigured(): Boolean = true

            override suspend fun openCheckout(
                keyId: String,
                orderId: String,
                amountPaise: Int,
                currency: String,
                description: String,
                customerName: String?,
                customerEmail: String?,
                customerPhone: String?,
            ): RazorpayCheckoutResult {
                if (keyId.isBlank() || orderId.isBlank()) {
                    return RazorpayCheckoutResult.Error(-1, "Missing Razorpay order details.")
                }
                val deferred = CompletableDeferred<RazorpayCheckoutResult>()
                razorpayDeferred = deferred
                pendingRazorpayOrderId = orderId
                runOnUiThread {
                    runCatching {
                        val checkout = Checkout()
                        checkout.setKeyID(keyId)
                        val options = JSONObject().apply {
                            put("name", "BookAmigo")
                            put("description", description)
                            put("order_id", orderId)
                            put("currency", currency)
                            put("amount", amountPaise)
                            put("theme", JSONObject().apply { put("color", "#0F213A") })
                            val prefill = JSONObject()
                            if (!customerName.isNullOrBlank()) prefill.put("name", customerName)
                            if (!customerEmail.isNullOrBlank()) prefill.put("email", customerEmail)
                            if (!customerPhone.isNullOrBlank()) prefill.put("contact", customerPhone)
                            if (prefill.length() > 0) put("prefill", prefill)
                        }
                        checkout.open(this@MainActivity, options)
                    }.onFailure { err ->
                        razorpayDeferred?.complete(RazorpayCheckoutResult.Error(-1, err.message ?: "Unable to open Razorpay checkout."))
                        razorpayDeferred = null
                    }
                }
                return deferred.await()
            }
        }
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        val deferred = razorpayDeferred ?: return
        razorpayDeferred = null
        val orderId = paymentData?.orderId ?: pendingRazorpayOrderId.orEmpty()
        val paymentId = razorpayPaymentId ?: paymentData?.paymentId.orEmpty()
        val signature = paymentData?.signature.orEmpty()
        deferred.complete(RazorpayCheckoutResult.Success(orderId = orderId, paymentId = paymentId, signature = signature))
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        val deferred = razorpayDeferred ?: return
        razorpayDeferred = null
        val parsedReason = runCatching {
            val obj = JSONObject(response.orEmpty())
            obj.optJSONObject("error")?.optString("description")?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: response?.takeIf { it.isNotBlank() } ?: "Payment did not complete."
        if (code == Checkout.PAYMENT_CANCELED) {
            deferred.complete(RazorpayCheckoutResult.Cancelled(parsedReason))
        } else {
            deferred.complete(RazorpayCheckoutResult.Error(code, parsedReason))
        }
    }
}

