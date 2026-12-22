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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.AgentAuthConfig
import com.bookamigo.shared.auth.AgentAuthValidator
import com.bookamigo.shared.model.AgentForgotPasswordResetRequest
import com.bookamigo.shared.model.AgentOnboardingStateDto
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.FirebaseAuthAdapter
import com.bookamigo.shared.platform.FirebasePhoneAuthResult
import com.bookamigo.shared.platform.createFirebaseAuthAdapter
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.AuthIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ForgotPasswordStep {
    ENTER_MOBILE,
    VERIFY_OTP,
    SET_NEW_PASSWORD,
}

/**
 * Forgot Password flow for BookAmigo Service Professionals (Agents).
 *
 * Step 1: Enter registered mobile number -> request Firebase SMS OTP.
 * Step 2: Verify 6-digit SMS OTP -> obtain verified Firebase ID token.
 * Step 3: Enter & confirm a strong new password -> persist via `/agent/auth/forgot-password/reset`.
 */
@Composable
fun AgentForgotPasswordScreen(
    apiClient: BookAmigoApiClient,
    initialPhoneDigits: String = "",
    firebaseAuth: FirebaseAuthAdapter = remember { createFirebaseAuthAdapter() },
    onBack: () -> Unit,
    onPasswordResetSuccess: (AuthUser, AgentOnboardingStateDto?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val otpFocusRequester = remember { FocusRequester() }

    var step by remember { mutableStateOf(ForgotPasswordStep.ENTER_MOBILE) }
    var phoneDigits by remember { mutableStateOf(initialPhoneDigits.filter { it.isDigit() }.take(10)) }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var otpCode by remember { mutableStateOf("") }
    var verifiedIdToken by remember { mutableStateOf<String?>(null) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var cooldownSeconds by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val e164Phone = "+91$phoneDigits"

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    LaunchedEffect(step) {
        if (step == ForgotPasswordStep.VERIFY_OTP) {
            runCatching { otpFocusRequester.requestFocus() }
        }
    }

    fun requestResetOtp() {
        if (loading) return
        focusManager.clearFocus()
        val phoneErr = AgentAuthValidator.validateMobileNumber(AgentAuthConfig.defaultCountryCode, phoneDigits)
        if (phoneErr != null) {
            errorMessage = phoneErr
            return
        }
        if (!firebaseAuth.isConfigured()) {
            errorMessage = "Firebase Phone Authentication is not configured on this build."
            return
        }
        scope.launch {
            loading = true
            errorMessage = null
            infoMessage = null
            when (val check = apiClient.checkAgentMobileRegistered(e164Phone)) {
                is ApiResult.Error -> {
                    loading = false
                    errorMessage = check.message
                    return@launch
                }
                is ApiResult.Success -> Unit
            }
            when (val res = firebaseAuth.sendOtp(e164Phone)) {
                is FirebasePhoneAuthResult.CodeSent -> {
                    verificationId = res.verificationId
                    otpCode = ""
                    cooldownSeconds = 60
                    step = ForgotPasswordStep.VERIFY_OTP
                    infoMessage = "We sent a 6-digit SMS code to ${maskPhoneForDisplay(e164Phone)}."
                }
                is FirebasePhoneAuthResult.Verified -> {
                    verifiedIdToken = res.idToken
                    step = ForgotPasswordStep.SET_NEW_PASSWORD
                    infoMessage = "Mobile number verified. Enter your new strong password."
                }
                is FirebasePhoneAuthResult.Unavailable -> errorMessage = res.reason
                is FirebasePhoneAuthResult.Error -> errorMessage = res.message
            }
            loading = false
        }
    }

    fun verifyResetOtp() {
        if (loading) return
        focusManager.clearFocus()
        val vid = verificationId
        if (vid.isNullOrBlank()) {
            errorMessage = "Request an OTP first."
            return
        }
        if (otpCode.length != 6) {
            errorMessage = "Enter the 6-digit SMS OTP code."
            return
        }
        scope.launch {
            loading = true
            errorMessage = null
            when (val res = firebaseAuth.verifyOtp(vid, otpCode)) {
                is FirebasePhoneAuthResult.Verified -> {
                    verifiedIdToken = res.idToken
                    step = ForgotPasswordStep.SET_NEW_PASSWORD
                    infoMessage = "OTP verified. Create and confirm your new strong password."
                }
                is FirebasePhoneAuthResult.CodeSent -> verificationId = res.verificationId
                is FirebasePhoneAuthResult.Unavailable -> errorMessage = res.reason
                is FirebasePhoneAuthResult.Error -> errorMessage = res.message
            }
            loading = false
        }
    }

    fun submitNewPassword() {
        if (loading) return
        focusManager.clearFocus()
        val token = verifiedIdToken
        if (token.isNullOrBlank()) {
            errorMessage = "OTP verification expired. Please request a new OTP."
            step = ForgotPasswordStep.ENTER_MOBILE
            return
        }
        val pwErr = AgentAuthValidator.validateStrongPassword(newPassword)
        if (pwErr != null) {
            errorMessage = pwErr
            return
        }
        val confirmErr = AgentAuthValidator.validateConfirmPassword(newPassword, confirmPassword)
        if (confirmErr != null) {
            errorMessage = confirmErr
            return
        }
        scope.launch {
            loading = true
            errorMessage = null
            val req = AgentForgotPasswordResetRequest(
                idToken = token,
                expectedPhone = e164Phone,
                newPassword = newPassword,
            )
            when (val res = apiClient.resetAgentForgotPassword(req)) {
                is ApiResult.Success -> {
                    loading = false
                    val user = res.data.user
                    if (user != null) {
                        onPasswordResetSuccess(user, res.data.onboarding)
                    } else {
                        onBack()
                    }
                }
                is ApiResult.Error -> {
                    loading = false
                    errorMessage = res.message
                }
            }
        }
    }

    AuthAdaptiveScaffold {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to sign in",
                    tint = BookAmigoBrandColors.PrimaryNavy,
                )
            }
            Text(
                text = "Back to Sign In",
                style = MaterialTheme.typography.labelLarge,
                color = BookAmigoBrandColors.PrimaryNavy,
                fontWeight = FontWeight.SemiBold,
            )
        }

        AuthBrandHeader()

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = BookAmigoBrandColors.White,
            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = when (step) {
                        ForgotPasswordStep.ENTER_MOBILE -> "Reset Your Password"
                        ForgotPasswordStep.VERIFY_OTP -> "Verify Mobile OTP"
                        ForgotPasswordStep.SET_NEW_PASSWORD -> "Create New Password"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = when (step) {
                        ForgotPasswordStep.ENTER_MOBILE -> "Enter your registered mobile number to verify via SMS OTP before setting a new password."
                        ForgotPasswordStep.VERIFY_OTP -> "Enter the 6-digit SMS verification code sent to ${maskPhoneForDisplay(e164Phone)}."
                        ForgotPasswordStep.SET_NEW_PASSWORD -> "Enter a strong password (min 8 chars with uppercase, lowercase, number & special character)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )

                infoMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BookAmigoBrandColors.GoldTintSurface,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = BookAmigoBrandColors.Success,
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                        }
                    }
                }

                when (step) {
                    ForgotPasswordStep.ENTER_MOBILE -> {
                        AuthInputField(
                            value = phoneDigits,
                            onValueChange = {
                                phoneDigits = it.filter { ch -> ch.isDigit() }.take(10)
                                errorMessage = null
                            },
                            label = "Registered 10-digit Mobile Number",
                            leadingIcon = AuthIcons.Mobile,
                            keyboardType = KeyboardType.Phone,
                            enabled = !loading,
                        )
                        AuthGradientButton(
                            text = if (loading) "Sending OTP..." else "Send OTP",
                            loading = loading,
                            onClick = ::requestResetOtp,
                        )
                    }

                    ForgotPasswordStep.VERIFY_OTP -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !loading) { runCatching { otpFocusRequester.requestFocus() } },
                        ) {
                            BasicTextField(
                                value = otpCode,
                                onValueChange = {
                                    otpCode = it.filter { ch -> ch.isDigit() }.take(6)
                                    errorMessage = null
                                },
                                enabled = !loading,
                                singleLine = true,
                                cursorBrush = SolidColor(BookAmigoBrandColors.PrimaryNavy),
                                textStyle = TextStyle(color = Color.Transparent),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { verifyResetOtp() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .focusRequester(otpFocusRequester)
                                    .alpha(0.01f)
                                    .semantics { contentDescription = "6-digit reset OTP input" },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                repeat(6) { idx ->
                                    val digit = otpCode.getOrNull(idx)?.toString().orEmpty()
                                    val isCurrent = idx == otpCode.length.coerceAtMost(5)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White)
                                            .border(
                                                width = if (isCurrent || digit.isNotEmpty()) 1.75.dp else 1.dp,
                                                color = if (isCurrent) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.35f),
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

                        AuthGradientButton(
                            text = if (loading) "Verifying..." else "Verify OTP",
                            loading = loading,
                            enabled = !loading && otpCode.length == 6,
                            onClick = ::verifyResetOtp,
                        )

                        OutlinedButton(
                            onClick = ::requestResetOtp,
                            enabled = !loading && cooldownSeconds == 0,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (cooldownSeconds > 0) "Resend OTP (${cooldownSeconds}s)" else "Resend OTP",
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                        }

                        TextButton(
                            onClick = {
                                step = ForgotPasswordStep.ENTER_MOBILE
                                verificationId = null
                                otpCode = ""
                                errorMessage = null
                            },
                            enabled = !loading,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Change Mobile Number", color = BookAmigoBrandColors.SecondaryText)
                        }
                    }

                    ForgotPasswordStep.SET_NEW_PASSWORD -> {
                        AuthInputField(
                            value = newPassword,
                            onValueChange = {
                                newPassword = it
                                errorMessage = null
                            },
                            label = "New Strong Password",
                            leadingIcon = AuthIcons.Password,
                            isPassword = true,
                            keyboardType = KeyboardType.Password,
                            enabled = !loading,
                        )
                        AuthInputField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPassword = it
                                errorMessage = null
                            },
                            label = "Confirm New Password",
                            leadingIcon = AuthIcons.Password,
                            isPassword = true,
                            keyboardType = KeyboardType.Password,
                            enabled = !loading,
                        )
                        AuthGradientButton(
                            text = if (loading) "Updating Password..." else "Reset Password & Sign In",
                            loading = loading,
                            onClick = ::submitNewPassword,
                        )
                    }
                }

                errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BookAmigoBrandColors.Error.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = err,
                            color = BookAmigoBrandColors.Error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}
