package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.platform.FirebaseAuthAdapter
import com.bookamigo.shared.platform.FirebasePhoneAuthResult
import com.bookamigo.shared.platform.createFirebaseAuthAdapter
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.BookAmigoCard
import com.bookamigo.shared.ui.components.AuthIcons
import com.bookamigo.shared.ui.components.BookAmigoPrimaryButton
import com.bookamigo.shared.ui.components.BookAmigoSecondaryButton
import com.bookamigo.shared.ui.components.BookAmigoTextField
import com.bookamigo.shared.ui.components.TermsConsentDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TermsConsentRequiredException(
    val idToken: String,
    val role: String,
) : Exception("Please accept the Terms of Service & Privacy Policy to complete registration.")

@Composable
fun PhoneOtpScreen(
    role: String = "CUSTOMER",
    firebaseAuth: FirebaseAuthAdapter = remember { createFirebaseAuthAdapter() },
    onVerifiedIdToken: suspend (idToken: String, role: String) -> Result<Unit>,
    onCompleteConsent: (suspend (idToken: String, role: String, marketingConsent: Boolean) -> Result<Unit>)? = null,
    onFallbackEmailLogin: () -> Unit,
    initialPhoneDigits: String = "",
    initialVerificationId: String? = null,
    initialCooldownSeconds: Int = 0,
) {
    val scope = rememberCoroutineScope()
    var phoneDigits by remember { mutableStateOf(initialPhoneDigits) }
    var selectedRole by remember { mutableStateOf(role) }
    val normalizedPhone = "+91$phoneDigits"
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf(initialVerificationId) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var cooldownSeconds by remember { mutableStateOf(initialCooldownSeconds) }
    var pendingConsent by remember { mutableStateOf<TermsConsentRequiredException?>(null) }
    var lastAutoSubmittedOtp by remember { mutableStateOf<String?>(null) }
    val otpFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun formatOtpError(raw: String): String = when {
        raw.contains("BILLING_NOT_ENABLED", ignoreCase = true) ->
            "SMS OTP is temporarily unavailable. Please sign in with Email & Password below."
        raw.contains("blocked all requests", ignoreCase = true) || raw.contains("TOO_MANY_REQUESTS", ignoreCase = true) ->
            "Too many OTP attempts from this device. Wait for Firebase's cooldown before trying again, or use Email & Password below."
        else -> raw
    }

    suspend fun completeVerifiedLogin(idToken: String) {
        onVerifiedIdToken(idToken, selectedRole)
            .onFailure { err ->
                if (err is TermsConsentRequiredException) {
                    pendingConsent = err
                } else {
                    statusMessage = err.message ?: "Unable to complete sign-in."
                }
            }
    }

    suspend fun submitOtpVerification() {
        val vid = verificationId ?: return
        if (otpCode.length != 6 || isLoading) return
        isLoading = true
        statusMessage = null
        when (val res = firebaseAuth.verifyOtp(vid, otpCode)) {
            is FirebasePhoneAuthResult.Verified -> completeVerifiedLogin(res.idToken)
            is FirebasePhoneAuthResult.Unavailable -> statusMessage = res.reason
            is FirebasePhoneAuthResult.Error -> statusMessage = formatOtpError(res.message)
            is FirebasePhoneAuthResult.CodeSent -> Unit
        }
        isLoading = false
    }

    suspend fun requestOtpCode() {
        isLoading = true
        statusMessage = null
        lastAutoSubmittedOtp = null
        when (val res = firebaseAuth.sendOtp(normalizedPhone)) {
            is FirebasePhoneAuthResult.CodeSent -> {
                verificationId = res.verificationId
                otpCode = ""
                cooldownSeconds = 60
            }
            is FirebasePhoneAuthResult.Verified -> completeVerifiedLogin(res.idToken)
            is FirebasePhoneAuthResult.Unavailable -> statusMessage = res.reason
            is FirebasePhoneAuthResult.Error -> statusMessage = formatOtpError(res.message)
        }
        isLoading = false
    }

    val currentVerificationId by rememberUpdatedState(verificationId)
    val currentPendingConsent by rememberUpdatedState(pendingConsent)
    val currentIsLoading by rememberUpdatedState(isLoading)
    DisposableEffect(firebaseAuth) {
        firebaseAuth.setAutoVerifiedListener { vid, result ->
            if (result is FirebasePhoneAuthResult.Verified &&
                (vid.isBlank() || vid == currentVerificationId) &&
                currentPendingConsent == null &&
                !currentIsLoading
            ) {
                isLoading = true
                statusMessage = null
                scope.launch {
                    completeVerifiedLogin(result.idToken)
                    isLoading = false
                }
            }
        }
        onDispose {
            firebaseAuth.setAutoVerifiedListener(null)
        }
    }

    LaunchedEffect(otpCode, verificationId) {
        if (verificationId != null && otpCode.length == 6 && !isLoading && otpCode != lastAutoSubmittedOtp) {
            lastAutoSubmittedOtp = otpCode
            submitOtpVerification()
        }
    }

    pendingConsent?.let { consentReq ->
        TermsConsentDialog(
            requireAcceptance = true,
            showOptionalMarketing = true,
            onboardingSubtitle = "Almost done! Review and accept the terms below to open your BookAmigo account.",
            onAccept = { marketingConsent ->
                pendingConsent = null
                isLoading = true
                statusMessage = null
                scope.launch {
                    val complete = onCompleteConsent?.invoke(consentReq.idToken, consentReq.role, marketingConsent)
                        ?: onVerifiedIdToken(consentReq.idToken, consentReq.role)
                    complete.onFailure { statusMessage = it.message ?: "Unable to complete sign-in." }
                    isLoading = false
                }
            },
            onDismiss = {
                pendingConsent = null
                statusMessage = "Terms & Privacy Policy acceptance is required to create your account."
            },
        )
    }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    LaunchedEffect(verificationId) {
        if (verificationId != null) {
            delay(120L)
            runCatching { otpFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    AuthAdaptiveScaffold {
        AuthBrandHeader()
        AuthHeroBanner(
            title = if (selectedRole == "AGENT") "Service Professional\nSign-In" else "Mobile Number\nSign-In",
            subtitle = "Get a secure OTP to access\nyour BookAmigo account.",
        )
        AuthRoleSelector(
            selectedRole = selectedRole,
            onSelectRole = { selectedRole = it },
        )

            if (!firebaseAuth.isConfigured()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Mobile OTP is not yet configured on this build. Use Email/Password sign-in below.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            AuthInputField(
                value = phoneDigits,
                onValueChange = { input -> phoneDigits = input.filter { it.isDigit() }.take(10) },
                label = "Mobile Number",
                leadingIcon = AuthIcons.Mobile,
                keyboardType = KeyboardType.Phone,
                enabled = !isLoading && verificationId == null,
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (verificationId != null) {
                Text(
                    text = "Enter the 6-digit code sent to +91 ${phoneDigits.take(2)}••••••${phoneDigits.takeLast(2)}",
                    color = BookAmigoColors.NightNavyPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isLoading) {
                            runCatching { otpFocusRequester.requestFocus() }
                            keyboardController?.show()
                        },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        repeat(6) { index ->
                            val digit = otpCode.getOrNull(index)?.toString().orEmpty()
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .border(
                                        width = if (index == otpCode.length && !isLoading) 2.dp else 1.5.dp,
                                        color = if (index == otpCode.length && !isLoading) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavySecondary,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .background(Color.White, RoundedCornerShape(12.dp)),
                                contentAlignment = androidx.compose.ui.Alignment.Center,
                            ) {
                                Text(digit, style = MaterialTheme.typography.headlineSmall, color = BookAmigoColors.NightNavyPrimary)
                            }
                        }
                    }
                    BasicTextField(
                        value = otpCode,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() }.take(6)
                            if (filtered != otpCode) {
                                otpCode = filtered
                                statusMessage = null
                                if (filtered.length < 6) {
                                    lastAutoSubmittedOtp = null
                                }
                            }
                        },
                        enabled = !isLoading,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(color = Color.Transparent),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.Transparent),
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.01f)
                            .focusRequester(otpFocusRequester)
                            .semantics { contentDescription = "6-digit OTP input" },
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            statusMessage?.let { msg ->
                Surface(
                    color = BookAmigoColors.ErrorRed.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        color = BookAmigoColors.ErrorRed,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (verificationId == null) {
                    AuthGradientButton(
                        text = if (isLoading) "Sending OTP..." else "Send OTP",
                        loading = isLoading,
                        loadingText = "Sending OTP...",
                        onClick = {
                            if (phoneDigits.length != 10) {
                                statusMessage = "Please enter a valid 10-digit mobile number."
                                return@AuthGradientButton
                            }
                            scope.launch { requestOtpCode() }
                        },
                    )
            } else {
                AuthGradientButton(
                    text = if (isLoading) "Verifying..." else "Verify OTP",
                    loading = isLoading,
                    loadingText = "Verifying...",
                    enabled = !isLoading && otpCode.length == 6,
                    onClick = {
                        scope.launch { submitOtpVerification() }
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (cooldownSeconds == 0) {
                            scope.launch { requestOtpCode() }
                        }
                    },
                    enabled = !isLoading && cooldownSeconds == 0,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (cooldownSeconds > 0) "Resend OTP (${cooldownSeconds}s)" else "Resend OTP")
                }
                TextButton(
                    onClick = {
                        verificationId = null
                        otpCode = ""
                        lastAutoSubmittedOtp = null
                        statusMessage = null
                        cooldownSeconds = 0
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Change Number", color = BookAmigoColors.NightNavySecondary)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onFallbackEmailLogin,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Sign in with Email & Password instead", color = BookAmigoColors.NightNavyPrimary)
            }
    }
}
