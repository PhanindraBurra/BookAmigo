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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PhoneOtpScreen(
    role: String = "CUSTOMER",
    firebaseAuth: FirebaseAuthAdapter = remember { createFirebaseAuthAdapter() },
    onVerifiedIdToken: suspend (idToken: String, role: String) -> Result<Unit>,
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
    val otpFocusRequester = remember { FocusRequester() }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    LaunchedEffect(verificationId) {
        if (verificationId != null) otpFocusRequester.requestFocus()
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
                        .height(1.dp)
                        .alpha(0.01f)
                        .focusRequester(otpFocusRequester)
                        .semantics { contentDescription = "6-digit OTP input" },
                ) {
                    BasicTextField(
                        value = otpCode,
                        onValueChange = { input -> otpCode = input.filter { it.isDigit() }.take(6) },
                        enabled = !isLoading,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(color = Color.Transparent),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.Transparent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isLoading) { otpFocusRequester.requestFocus() },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(6) { index ->
                        val digit = otpCode.getOrNull(index)?.toString().orEmpty()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .border(1.5.dp, BookAmigoColors.NightNavySecondary, RoundedCornerShape(12.dp))
                                .background(Color.White, RoundedCornerShape(12.dp)),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            Text(digit, style = MaterialTheme.typography.headlineSmall, color = BookAmigoColors.NightNavyPrimary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (verificationId == null) {
                    AuthGradientButton(
                        text = if (isLoading) "Sending OTP..." else "Send OTP",
                        loading = isLoading,
                        onClick = {
                            if (phoneDigits.length != 10) {
                                statusMessage = "Please enter a valid 10-digit mobile number."
                                return@AuthGradientButton
                            }
                            isLoading = true
                            statusMessage = null
                            scope.launch {
                                when (val res = firebaseAuth.sendOtp(normalizedPhone)) {
                                    is FirebasePhoneAuthResult.CodeSent -> {
                                        verificationId = res.verificationId
                                        cooldownSeconds = 60
                                    }
                                    is FirebasePhoneAuthResult.Verified -> {
                                        onVerifiedIdToken(res.idToken, selectedRole)
                                            .onFailure { statusMessage = it.message }
                                    }
                                    is FirebasePhoneAuthResult.Unavailable -> {
                                        statusMessage = res.reason
                                    }
                                    is FirebasePhoneAuthResult.Error -> {
                                        statusMessage = if (res.message.contains("BILLING_NOT_ENABLED", ignoreCase = true)) {
                                            "SMS OTP is temporarily unavailable. Please sign in with Email & Password below."
                                        } else {
                                            res.message
                                        }
                                    }
                                }
                                isLoading = false
                            }
                        },
                    )
            } else {
                AuthGradientButton(
                    text = if (isLoading) "Verifying..." else "Verify OTP",
                    loading = isLoading,
                    enabled = !isLoading && otpCode.length == 6,
                    onClick = {
                        val vid = verificationId ?: return@AuthGradientButton
                        isLoading = true
                        statusMessage = null
                        scope.launch {
                            when (val res = firebaseAuth.verifyOtp(vid, otpCode)) {
                                is FirebasePhoneAuthResult.Verified -> onVerifiedIdToken(res.idToken, selectedRole)
                                    .onFailure { statusMessage = it.message }
                                is FirebasePhoneAuthResult.Unavailable -> statusMessage = res.reason
                                is FirebasePhoneAuthResult.Error -> statusMessage = res.message
                                is FirebasePhoneAuthResult.CodeSent -> Unit
                            }
                            isLoading = false
                        }
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (cooldownSeconds == 0) {
                            isLoading = true
                            statusMessage = null
                            scope.launch {
                                when (val res = firebaseAuth.sendOtp(normalizedPhone)) {
                                    is FirebasePhoneAuthResult.CodeSent -> {
                                        verificationId = res.verificationId
                                        cooldownSeconds = 60
                                    }
                                    is FirebasePhoneAuthResult.Unavailable -> statusMessage = res.reason
                                    is FirebasePhoneAuthResult.Error -> statusMessage = res.message
                                    is FirebasePhoneAuthResult.Verified -> Unit
                                }
                                isLoading = false
                            }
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
                        statusMessage = null
                        cooldownSeconds = 0
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Change Number", color = BookAmigoColors.NightNavySecondary)
                }
                /*
                OutlinedButton(
                        onClick = {
                            if (cooldownSeconds == 0) {
                                isLoading = true
                                statusMessage = null
                                scope.launch {
                                    when (val res = firebaseAuth.sendOtp(normalizedPhone)) {
                                        is FirebasePhoneAuthResult.CodeSent -> {
                                            verificationId = res.verificationId
                                            cooldownSeconds = 60
                                        }
                                        is FirebasePhoneAuthResult.Unavailable -> statusMessage = res.reason
                                        is FirebasePhoneAuthResult.Error -> statusMessage = res.message
                                        is FirebasePhoneAuthResult.Verified -> Unit
                                    }
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading && cooldownSeconds == 0,
                    ) {
                        Text(if (cooldownSeconds > 0) "Resend (${cooldownSeconds}s)" else "Resend")
                    }
                    TextButton(
                        onClick = {
                            verificationId = null
                            otpCode = ""
                            statusMessage = null
                        },
                        enabled = !isLoading,
                    ) {
                        Text("Change Number", color = BookAmigoColors.NightNavySecondary)
                    }
                }
                */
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
