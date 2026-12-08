package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.platform.FirebaseAuthAdapter
import com.bookamigo.shared.platform.FirebasePhoneAuthResult
import com.bookamigo.shared.platform.createFirebaseAuthAdapter
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.BookAmigoCard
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
) {
    val scope = rememberCoroutineScope()
    var phoneDigits by remember { mutableStateOf("") }
    val normalizedPhone = "+91$phoneDigits"
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var cooldownSeconds by remember { mutableStateOf(0) }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BookAmigoColors.WarmBeigeBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            BookAmigoCard {
                Text(
                    text = if (role == "AGENT") "Professional Mobile Sign-In" else "Mobile Number Sign-In",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.NightNavyPrimary,
                )
                Text(
                    text = "BookAmigo · Trusted Home Services",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoColors.NightNavySecondary,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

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

            OutlinedTextField(
                value = phoneDigits,
                onValueChange = { input -> phoneDigits = input.filter { it.isDigit() }.take(10) },
                label = { Text("Mobile Number") },
                prefix = { Text("+91 ") },
                placeholder = { Text("10-digit mobile number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                enabled = !isLoading && verificationId == null,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (verificationId != null) {
                OutlinedTextField(
                    value = otpCode,
                    onValueChange = { input -> otpCode = input.filter { it.isDigit() }.take(6) },
                    label = { Text("6-Digit OTP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth(),
                )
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
                Button(
                    onClick = {
                        isLoading = true
                        statusMessage = null
                        scope.launch {
                            when (val res = firebaseAuth.sendOtp(normalizedPhone)) {
                                is FirebasePhoneAuthResult.CodeSent -> {
                                    verificationId = res.verificationId
                                    cooldownSeconds = 60
                                }
                                is FirebasePhoneAuthResult.Verified -> {
                                    onVerifiedIdToken(res.idToken, role)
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
                    enabled = !isLoading && phoneDigits.length == 10,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (isLoading) "Sending OTP..." else "Send OTP")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = {
                            val vid = verificationId ?: return@Button
                            isLoading = true
                            statusMessage = null
                            scope.launch {
                                when (val res = firebaseAuth.verifyOtp(vid, otpCode.trim())) {
                                    is FirebasePhoneAuthResult.Verified -> {
                                        onVerifiedIdToken(res.idToken, role)
                                            .onFailure { statusMessage = it.message }
                                    }
                                    is FirebasePhoneAuthResult.Unavailable -> {
                                        statusMessage = res.reason
                                    }
                                    is FirebasePhoneAuthResult.Error -> {
                                        statusMessage = res.message
                                    }
                                    is FirebasePhoneAuthResult.CodeSent -> Unit
                                }
                                isLoading = false
                            }
                        },
                        enabled = !isLoading && otpCode.trim().length == 6,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isLoading) "Verifying..." else "Verify OTP")
                    }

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
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(
                onClick = onFallbackEmailLogin,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Sign in with Email & Password instead")
            }
        }
    }
}
