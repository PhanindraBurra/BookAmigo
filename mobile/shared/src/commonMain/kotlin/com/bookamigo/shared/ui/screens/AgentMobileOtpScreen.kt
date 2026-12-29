package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.AgentRegistrationSubmission
import com.bookamigo.shared.model.AgentMobileVerifyRequest
import com.bookamigo.shared.model.AgentOnboardingStateDto
import com.bookamigo.shared.model.AgentRegistrationPayloadDto
import com.bookamigo.shared.model.AgentVerificationStatusResponse
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.model.UpdateAgentProfileRequest
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.FirebaseAuthAdapter
import com.bookamigo.shared.platform.FirebasePhoneAuthResult
import com.bookamigo.shared.platform.createFirebaseAuthAdapter
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.AuthIcons
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class MobileOtpState(val label: String) {
    NOT_STARTED("Not started"),
    SENDING_OTP("Sending OTP"),
    OTP_SENT("OTP sent"),
    VERIFYING("Verifying"),
    VERIFIED("Verified"),
    EXPIRED("Expired"),
    FAILED("Failed"),
}

internal fun maskPhoneForDisplay(e164Phone: String): String {
    val clean = e164Phone.trim()
    if (clean.length <= 6) return clean
    val plusPrefix = if (clean.startsWith("+")) clean.take(3) else ""
    val tail = clean.takeLast(4)
    val hiddenCount = (clean.length - plusPrefix.length - tail.length).coerceAtLeast(3)
    val masked = "•".repeat(hiddenCount)
    return if (plusPrefix.isNotEmpty()) "$plusPrefix $masked $tail" else "$masked $tail"
}

internal fun isExpiredFirebaseMessage(message: String): Boolean =
    message.contains("expired", ignoreCase = true) ||
        message.contains("session", ignoreCase = true) && message.contains("invalid", ignoreCase = true)

/**
 * Screen 04: Real Firebase Mobile Number OTP Verification for Agent Sign-In & Onboarding.
 *
 * Uses native Firebase Phone Authentication (`PhoneAuthProvider`) to send and verify SMS OTPs,
 * then sends the Firebase ID token to the BookAmigo backend for cryptographic verification and
 * authoritative Agent status/role lookup. Never grants dashboard access client-side.
 */
@Composable
fun AgentMobileOtpScreen(
    e164Phone: String,
    apiClient: BookAmigoApiClient,
    registration: AgentRegistrationSubmission? = null,
    firebaseAuth: FirebaseAuthAdapter = remember { createFirebaseAuthAdapter() },
    resendCooldownSeconds: Int = 60,
    onVerifiedApproved: (AuthUser) -> Unit,
    onOnboardingSessionReady: ((AuthUser, AgentOnboardingStateDto?) -> Unit)? = null,
    onChangeMobileNumber: () -> Unit,
    onBackToWelcome: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val otpFocusRequester = remember { FocusRequester() }

    var otpState by remember(e164Phone) { mutableStateOf(MobileOtpState.NOT_STARTED) }
    var verificationId by remember(e164Phone) { mutableStateOf<String?>(null) }
    var otpDigits by remember(e164Phone) { mutableStateOf("") }
    var cooldownSeconds by remember(e164Phone) { mutableStateOf(0) }
    var statusMessage by remember(e164Phone) { mutableStateOf<String?>(null) }
    var errorMessage by remember(e164Phone) { mutableStateOf<String?>(null) }
    var backendResult by remember(e164Phone) { mutableStateOf<AgentVerificationStatusResponse?>(null) }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    LaunchedEffect(otpState) {
        if (otpState == MobileOtpState.OTP_SENT) {
            runCatching { otpFocusRequester.requestFocus() }
        }
    }

    suspend fun verifyFirebaseTokenWithBackend(idToken: String) {
        otpState = MobileOtpState.VERIFYING
        errorMessage = null
        val regPayload = registration?.let {
            AgentRegistrationPayloadDto(
                fullName = it.fullName,
                email = it.email.takeIf { em -> em.isNotBlank() },
                password = it.password.takeIf { pw -> pw.isNotBlank() },
                bio = it.bio.ifBlank { if (it.bioAudioFile != null) "Voice introduction recorded" else "" },
                bioAudioLanguage = it.bioAudioLanguage,
                experienceYearsApprox = it.experienceYearsApprox,
                experienceLabel = it.experienceOptionId,
                languages = it.languages,
                workType = it.workType,
                serviceRadiusKm = it.serviceRadiusKm,
                hourlyRateInr = it.defaultHourlyRateInr,
                categorySlugs = it.categorySlugs,
                termsAccepted = it.termsAccepted,
                privacyAccepted = it.privacyAccepted,
                payoutType = it.payoutType,
                upiId = it.upiId,
                bankName = it.bankName,
                accountNumber = it.accountNumber,
                ifsc = it.ifsc,
            )
        }
        val req = AgentMobileVerifyRequest(
            idToken = idToken,
            expectedPhone = e164Phone,
            registration = regPayload,
        )
        when (val res = apiClient.verifyAgentFirebaseMobile(req)) {
            is ApiResult.Success -> {
                backendResult = res.data
                otpState = MobileOtpState.VERIFIED
                statusMessage = when {
                    res.data.onboarding?.canAccessDashboard == true -> "Mobile number verified. Signing you in…"
                    !res.data.token.isNullOrBlank() -> "Mobile number verified. Continuing to Agent onboarding…"
                    res.data.verificationStatus == "REJECTED" || res.data.verificationStatus == "SUSPENDED" ->
                        "Mobile number verified, but this Agent profile is currently ${res.data.verificationStatus.lowercase()}."
                    else -> "Mobile number verified. Your Agent profile is awaiting admin verification."
                }
                if (res.data.user != null && !res.data.token.isNullOrBlank()) {
                    // Upload registration profile photo & verification ID document right after session is created
                    val photoFile = registration?.profilePhotoFile
                    val docFile = registration?.aadhaarDocumentFile
                    val audioFile = registration?.bioAudioFile
                    if (photoFile != null || docFile != null || audioFile != null) {
                        statusMessage = "Uploading your profile photo, voice intro & verification document…"
                        var uploadedPhotoPath: String? = null
                        var uploadedDocPath: String? = null
                        var uploadedAudioPath: String? = null
                        if (photoFile != null) {
                            val safeName = photoFile.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "profile.jpg" }
                            val signRes = apiClient.requestAgentProfilePhotoUploadUrl(safeName, photoFile.mimeType, photoFile.bytes.size)
                            if (signRes is ApiResult.Success) {
                                val putRes = apiClient.uploadBytesToSignedUrl(signRes.data.signedUrl, photoFile.mimeType, photoFile.bytes)
                                if (putRes is ApiResult.Success) uploadedPhotoPath = signRes.data.path
                            }
                        }
                        if (docFile != null) {
                            val safeName = docFile.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "id-document.pdf" }
                            val signRes = apiClient.requestAgentVerificationDocUploadUrl(safeName, docFile.mimeType, docFile.bytes.size)
                            if (signRes is ApiResult.Success) {
                                val putRes = apiClient.uploadBytesToSignedUrl(signRes.data.signedUrl, docFile.mimeType, docFile.bytes)
                                if (putRes is ApiResult.Success) uploadedDocPath = signRes.data.path
                            }
                        }
                        if (audioFile != null) {
                            val safeName = audioFile.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "voice-bio.m4a" }
                            val signRes = apiClient.requestAgentBioAudioUploadUrl(safeName, audioFile.mimeType, audioFile.bytes.size)
                            if (signRes is ApiResult.Success) {
                                val putRes = apiClient.uploadBytesToSignedUrl(signRes.data.signedUrl, audioFile.mimeType, audioFile.bytes)
                                if (putRes is ApiResult.Success) uploadedAudioPath = signRes.data.path
                            }
                        }
                        if (uploadedPhotoPath != null || uploadedDocPath != null || uploadedAudioPath != null) {
                            apiClient.updateAgentOnboardingProfile(
                                UpdateAgentProfileRequest(
                                    fullName = registration?.fullName?.trim().orEmpty().ifBlank { res.data.user.name.orEmpty() },
                                    bio = registration?.bio?.trim().orEmpty().ifBlank { "BookAmigo Service Professional" },
                                    experienceYears = registration?.experienceYearsApprox,
                                    experienceLabel = registration?.experienceOptionId,
                                    languages = registration?.languages?.ifEmpty { listOf("English") } ?: listOf("English"),
                                    profilePhotoPath = uploadedPhotoPath,
                                    verificationDocPath = uploadedDocPath,
                                    bioAudioPath = uploadedAudioPath,
                                    bioAudioLanguage = registration?.bioAudioLanguage,
                                )
                            )
                        }
                    }
                    if (onOnboardingSessionReady != null) {
                        onOnboardingSessionReady(res.data.user, res.data.onboarding)
                    } else if (res.data.nextAllowedAction == "ENTER_DASHBOARD" && res.data.verificationStatus == "APPROVED") {
                        onVerifiedApproved(res.data.user)
                    }
                }
            }

            is ApiResult.Error -> {
                val expired = isExpiredFirebaseMessage(res.message)
                otpState = if (expired) {
                    verificationId = null
                    cooldownSeconds = 0
                    MobileOtpState.EXPIRED
                } else {
                    MobileOtpState.FAILED
                }
                errorMessage = res.message
            }
        }
    }

    fun sendOtp() {
        if (otpState == MobileOtpState.SENDING_OTP || otpState == MobileOtpState.VERIFYING) return
        if (!firebaseAuth.isConfigured()) {
            otpState = MobileOtpState.FAILED
            errorMessage = "Firebase Phone Authentication is not configured on this build. Check google-services.json / GoogleService-Info.plist."
            return
        }
        scope.launch {
            otpState = MobileOtpState.SENDING_OTP
            errorMessage = null
            statusMessage = null
            otpDigits = ""
            when (val res = firebaseAuth.sendOtp(e164Phone)) {
                is FirebasePhoneAuthResult.CodeSent -> {
                    verificationId = res.verificationId
                    otpState = MobileOtpState.OTP_SENT
                    cooldownSeconds = resendCooldownSeconds
                    statusMessage = "A 6-digit SMS verification code has been requested for ${maskPhoneForDisplay(e164Phone)}."
                }

                is FirebasePhoneAuthResult.Verified -> {
                    verifyFirebaseTokenWithBackend(res.idToken)
                }

                is FirebasePhoneAuthResult.Unavailable -> {
                    otpState = MobileOtpState.FAILED
                    errorMessage = res.reason
                }

                is FirebasePhoneAuthResult.Error -> {
                    val expired = isExpiredFirebaseMessage(res.message)
                    otpState = if (expired) {
                        verificationId = null
                        cooldownSeconds = 0
                        MobileOtpState.EXPIRED
                    } else {
                        MobileOtpState.FAILED
                    }
                    errorMessage = res.message
                }
            }
        }
    }

    fun verifyEnteredOtp() {
        if (otpState == MobileOtpState.VERIFYING || otpState == MobileOtpState.SENDING_OTP) return
        focusManager.clearFocus()
        val currentVerificationId = verificationId
        if (currentVerificationId.isNullOrBlank()) {
            errorMessage = "Tap Send OTP first to request an SMS code."
            return
        }
        if (otpDigits.length != 6 || otpDigits.any { !it.isDigit() }) {
            errorMessage = "Enter the complete 6-digit verification code."
            return
        }
        scope.launch {
            otpState = MobileOtpState.VERIFYING
            errorMessage = null
            when (val res = firebaseAuth.verifyOtp(currentVerificationId, otpDigits)) {
                is FirebasePhoneAuthResult.Verified -> {
                    verifyFirebaseTokenWithBackend(res.idToken)
                }

                is FirebasePhoneAuthResult.CodeSent -> {
                    verificationId = res.verificationId
                    otpState = MobileOtpState.OTP_SENT
                }

                is FirebasePhoneAuthResult.Unavailable -> {
                    otpState = MobileOtpState.FAILED
                    errorMessage = res.reason
                }

                is FirebasePhoneAuthResult.Error -> {
                    val expired = isExpiredFirebaseMessage(res.message)
                    otpState = if (expired) {
                        verificationId = null
                        cooldownSeconds = 0
                        MobileOtpState.EXPIRED
                    } else {
                        MobileOtpState.FAILED
                    }
                    errorMessage = res.message
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            verificationId = null
                            otpDigits = ""
                            onChangeMobileNumber()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Change mobile number",
                            tint = BookAmigoBrandColors.PrimaryNavy,
                        )
                    }
                    Text(
                        text = "Back",
                        style = MaterialTheme.typography.labelLarge,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
                BookAmigoLogo(size = 38.dp)
            }

            // Screen heading
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Verify Your Account",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Verify your mobile number to continue.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BookAmigoBrandColors.SecondaryText,
                    textAlign = TextAlign.Center,
                )
            }

            val completedResult = backendResult
            if (completedResult != null && otpState == MobileOtpState.VERIFIED) {
                AgentVerificationOutcomeCard(
                    result = completedResult,
                    maskedPhone = maskPhoneForDisplay(e164Phone),
                    onBackToWelcome = onBackToWelcome,
                )
            } else {
                // Section A: Mobile Number Verification Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = BookAmigoBrandColors.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Sms,
                                    contentDescription = null,
                                    tint = BookAmigoBrandColors.PrimaryNavy,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Verify Mobile Number",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryText,
                                )
                            }
                            VerificationStatusBadge(
                                label = otpState.label,
                                isPositive = otpState == MobileOtpState.VERIFIED || otpState == MobileOtpState.OTP_SENT,
                                isWarning = otpState == MobileOtpState.FAILED || otpState == MobileOtpState.EXPIRED,
                            )
                        }

                        // Masked phone display + Change mobile number
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BookAmigoBrandColors.LightBackground,
                            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "Mobile number",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookAmigoBrandColors.SecondaryText,
                                    )
                                    Text(
                                        text = maskPhoneForDisplay(e164Phone),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryText,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        verificationId = null
                                        otpDigits = ""
                                        otpState = MobileOtpState.NOT_STARTED
                                        onChangeMobileNumber()
                                    },
                                    enabled = otpState != MobileOtpState.SENDING_OTP && otpState != MobileOtpState.VERIFYING,
                                ) {
                                    Text(
                                        text = "Change",
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        if (verificationId == null) {
                            Button(
                                onClick = ::sendOtp,
                                enabled = otpState != MobileOtpState.SENDING_OTP,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BookAmigoBrandColors.SecondaryGold,
                                    contentColor = BookAmigoBrandColors.PrimaryNavy,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                            ) {
                                if (otpState == MobileOtpState.SENDING_OTP) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Sending OTP…", fontWeight = FontWeight.Bold)
                                } else {
                                    Text("Send OTP", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            // Six individual OTP boxes backed by an accessible BasicTextField
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Enter 6-digit SMS verification code",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BookAmigoBrandColors.PrimaryText,
                                )
                                SixDigitOtpBoxes(
                                    code = otpDigits,
                                    enabled = otpState != MobileOtpState.VERIFYING && otpState != MobileOtpState.SENDING_OTP,
                                    focusRequester = otpFocusRequester,
                                    onCodeChange = { raw ->
                                        otpDigits = raw.filter { it.isDigit() }.take(6)
                                        errorMessage = null
                                    },
                                    onDone = ::verifyEnteredOtp,
                                )
                            }

                            Button(
                                onClick = ::verifyEnteredOtp,
                                enabled = otpState != MobileOtpState.VERIFYING && otpState != MobileOtpState.SENDING_OTP,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BookAmigoBrandColors.SecondaryGold,
                                    contentColor = BookAmigoBrandColors.PrimaryNavy,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                            ) {
                                if (otpState == MobileOtpState.VERIFYING) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Verifying…", fontWeight = FontWeight.Bold)
                                } else {
                                    Text("Verify Mobile Number", fontWeight = FontWeight.Bold)
                                }
                            }

                            OutlinedButton(
                                onClick = ::sendOtp,
                                enabled = cooldownSeconds == 0 && otpState != MobileOtpState.SENDING_OTP && otpState != MobileOtpState.VERIFYING,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                            ) {
                                Text(
                                    text = if (cooldownSeconds > 0) "Resend OTP in ${cooldownSeconds}s" else "Resend OTP",
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        statusMessage?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.06f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoBrandColors.PrimaryText,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        errorMessage?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = BookAmigoBrandColors.Error.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(
                                        imageVector = AuthIcons.Warning,
                                        contentDescription = null,
                                        tint = BookAmigoBrandColors.Error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BookAmigoBrandColors.Error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SixDigitOtpBoxes(
    code: String,
    enabled: Boolean,
    focusRequester: FocusRequester,
    onCodeChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { runCatching { focusRequester.requestFocus() } },
    ) {
        // Hidden/overlay BasicTextField preserves single-field paste, autofill, backspace & focus behavior
        BasicTextField(
            value = code,
            onValueChange = onCodeChange,
            enabled = enabled,
            singleLine = true,
            cursorBrush = SolidColor(BookAmigoBrandColors.PrimaryNavy),
            textStyle = TextStyle(color = BookAmigoBrandColors.PrimaryText.copy(alpha = 0f)),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .focusRequester(focusRequester)
                .alpha(0.01f)
                .semantics { contentDescription = "6-digit mobile verification code" },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(6) { index ->
                val digit = code.getOrNull(index)?.toString().orEmpty()
                val isCurrent = index == code.length.coerceAtMost(5)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BookAmigoBrandColors.LightBackground)
                        .border(
                            width = if (isCurrent || digit.isNotEmpty()) 1.75.dp else 1.dp,
                            color = if (isCurrent) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.BorderSubtle,
                            shape = RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = digit,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                }
            }
        }
    }
}

@Composable
private fun AgentVerificationOutcomeCard(
    result: AgentVerificationStatusResponse,
    maskedPhone: String,
    onBackToWelcome: () -> Unit,
) {
    val isRejected = result.verificationStatus == "REJECTED" || result.verificationStatus == "SUSPENDED"
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (isRejected) AuthIcons.Warning else if (result.verificationStatus == "APPROVED") Icons.Filled.CheckCircle else Icons.Filled.HourglassTop,
                contentDescription = null,
                tint = if (isRejected) BookAmigoBrandColors.Error else BookAmigoBrandColors.Success,
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = if (isRejected) "Profile Verification ${result.verificationStatus.lowercase().replaceFirstChar { it.uppercase() }}" else "Mobile Verified • Awaiting Admin Review",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = BookAmigoBrandColors.PrimaryText,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Your mobile number ($maskedPhone) is verified on your Agent account (#${result.agentId.takeLast(6)}). Dashboard access stays locked until an administrator approves your identity verification.",
                style = MaterialTheme.typography.bodyMedium,
                color = BookAmigoBrandColors.SecondaryText,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VerificationStatusBadge(label = "Mobile Verified", isPositive = true)
                VerificationStatusBadge(
                    label = "Admin: ${result.verificationStatus}",
                    isPositive = result.verificationStatus == "APPROVED",
                    isWarning = isRejected,
                )
            }
            if (!result.rejectionReason.isNullOrBlank()) {
                Text(
                    text = "Reason: ${result.rejectionReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.Error,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onBackToWelcome,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BookAmigoBrandColors.SecondaryGold,
                    contentColor = BookAmigoBrandColors.PrimaryNavy,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    }
}
