package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.AgentAuthConfig
import com.bookamigo.shared.auth.AgentAuthGateway
import com.bookamigo.shared.auth.AgentAuthMethod
import com.bookamigo.shared.auth.AgentAuthRequest
import com.bookamigo.shared.auth.AgentAuthValidator
import com.bookamigo.shared.auth.AgentLoginSubmissionResult
import com.bookamigo.shared.auth.CountryDialCode
import com.bookamigo.shared.auth.PendingAgentAuthGateway
import com.bookamigo.shared.model.AgentOnboardingStateDto
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.model.UserRole
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.AuthIcons
import com.bookamigo.shared.ui.components.BookAmigoBrandLockup
import com.bookamigo.shared.ui.components.BookAmigoLegalFooter
import kotlinx.coroutines.launch

/**
 * Screen 02: Agent Login / Service Professional Authentication Entry Screen.
 *
 * Allows existing Agents to enter and validate a Mobile Number or Email Address and
 * hands off validated requests to [AgentAuthGateway] (Firebase Phone Auth / backend
 * email OTP will be connected in the next milestone). Never simulates authentication
 * or grants Agent permissions client-side.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentLoginScreen(
    onBack: () -> Unit,
    onNavigateRegister: () -> Unit,
    onContinueMobileOtp: ((String) -> Unit)? = null,
    onPasswordLoginSuccess: ((AuthUser, AgentOnboardingStateDto?) -> Unit)? = null,
    onForgotPassword: (() -> Unit)? = null,
    apiClient: BookAmigoApiClient? = null,
    countryCodes: List<CountryDialCode> = AgentAuthConfig.supportedCountryCodes,
    authGateway: AgentAuthGateway = remember { PendingAgentAuthGateway() },
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val fontScale = LocalDensity.current.fontScale

    var useOtpMode by rememberSaveable { mutableStateOf(false) }
    var pwIdentifier by rememberSaveable { mutableStateOf("") }
    var pwPassword by rememberSaveable { mutableStateOf("") }
    var pwVisible by rememberSaveable { mutableStateOf(false) }

    var activeMethod by rememberSaveable { mutableStateOf(AgentAuthMethod.MOBILE) }
    var selectedCountryCodeStr by rememberSaveable {
        mutableStateOf(countryCodes.firstOrNull()?.code ?: AgentAuthConfig.defaultCountryCode.code)
    }
    val selectedCountry = remember(selectedCountryCodeStr, countryCodes) {
        countryCodes.firstOrNull { it.code == selectedCountryCodeStr }
            ?: countryCodes.firstOrNull()
            ?: AgentAuthConfig.defaultCountryCode
    }

    var mobileDigits by rememberSaveable { mutableStateOf("") }
    var emailAddress by rememberSaveable { mutableStateOf("") }

    var mobileError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var submissionBanner by remember { mutableStateOf<AgentLoginSubmissionResult?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    fun submitPasswordLogin() {
        if (isSubmitting) return
        focusManager.clearFocus()
        submissionBanner = null
        val raw = pwIdentifier.trim()
        if (raw.isBlank() || pwPassword.isBlank()) {
            submissionBanner = AgentLoginSubmissionResult.Error("Please enter your email or 10-digit mobile number and password.")
            return
        }
        val client = apiClient
        if (client == null) {
            submissionBanner = AgentLoginSubmissionResult.Error("Sign-in service is unavailable right now.")
            return
        }
        val isEmail = raw.contains("@")
        val normalizedPhoneOrEmail = if (isEmail) {
            raw.lowercase()
        } else {
            val digits = raw.filter { it.isDigit() }
            when {
                raw.startsWith("+") && digits.length in 8..15 -> "+$digits"
                digits.length == 10 -> "${selectedCountry.code}$digits"
                digits.length == 12 && digits.startsWith("91") -> "+$digits"
                else -> {
                    submissionBanner = AgentLoginSubmissionResult.Error("Please enter a valid email address or 10-digit mobile number.")
                    return
                }
            }
        }
        scope.launch {
            isSubmitting = true
            when (val res = client.agentPasswordLogin(normalizedPhoneOrEmail, pwPassword)) {
                is ApiResult.Success -> {
                    isSubmitting = false
                    val user = res.data.user
                    if (user != null && !res.data.token.isNullOrBlank()) {
                        onPasswordLoginSuccess?.invoke(user, res.data.onboarding)
                    } else {
                        submissionBanner = AgentLoginSubmissionResult.Error("Could not complete Agent sign-in. Please try again.")
                    }
                }
                is ApiResult.Error -> {
                    // Seamless fallback for live auth v15 where agent/auth/password-login only accepts E.164 phone
                    if (isEmail && res.code == "VALIDATION_ERROR") {
                        when (val fallback = client.login(normalizedPhoneOrEmail, pwPassword, UserRole.AGENT)) {
                            is ApiResult.Success -> {
                                isSubmitting = false
                                val user = fallback.data.user
                                if (user != null && fallback.data.token.isNotBlank()) {
                                    client.persistAuth(fallback.data)
                                    onPasswordLoginSuccess?.invoke(user, null)
                                } else {
                                    submissionBanner = AgentLoginSubmissionResult.Error("Could not complete Agent sign-in. Please try again.")
                                }
                            }
                            is ApiResult.Error -> {
                                isSubmitting = false
                                submissionBanner = AgentLoginSubmissionResult.Error(fallback.message)
                            }
                        }
                    } else {
                        isSubmitting = false
                        submissionBanner = AgentLoginSubmissionResult.Error(res.message)
                    }
                }
            }
        }
    }

    fun submitCurrentMethod() {
        if (isSubmitting) return
        focusManager.clearFocus()
        submissionBanner = null

        when (activeMethod) {
            AgentAuthMethod.MOBILE -> {
                val validationError = AgentAuthValidator.validateMobileNumber(selectedCountry, mobileDigits)
                mobileError = validationError
                if (validationError != null) return

                val normalizedDigits = mobileDigits.trim()
                val e164 = "${selectedCountry.code}$normalizedDigits"
                if (onContinueMobileOtp != null) {
                    if (apiClient != null) {
                        scope.launch {
                            isSubmitting = true
                            when (val check = apiClient.checkAgentMobileRegistered(e164)) {
                                is ApiResult.Success -> {
                                    isSubmitting = false
                                    if (check.data.registered) {
                                        onContinueMobileOtp(e164)
                                    } else {
                                        submissionBanner = AgentLoginSubmissionResult.Error(
                                            "No Agent account is registered for this mobile number. Please register as an Agent first."
                                        )
                                    }
                                }
                                is ApiResult.Error -> {
                                    isSubmitting = false
                                    submissionBanner = AgentLoginSubmissionResult.Error(check.message)
                                }
                            }
                        }
                    } else {
                        onContinueMobileOtp(e164)
                    }
                    return
                }
                val request = AgentAuthRequest.MobileOtpStart(
                    countryCode = selectedCountry.code,
                    nationalNumber = normalizedDigits,
                    e164Number = e164,
                )
                scope.launch {
                    isSubmitting = true
                    submissionBanner = authGateway.requestAgentSignIn(request)
                    isSubmitting = false
                }
            }

            AgentAuthMethod.EMAIL -> {
                val validationError = AgentAuthValidator.validateEmailAddress(emailAddress)
                emailError = validationError
                if (validationError != null) return

                val normalizedEmail = emailAddress.trim().lowercase()
                val request = AgentAuthRequest.EmailOtpStart(email = normalizedEmail)
                scope.launch {
                    isSubmitting = true
                    submissionBanner = authGateway.requestAgentSignIn(request)
                    isSubmitting = false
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
        // Subtle ambient brand geometry matching Screen 01
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.045f),
                radius = size.minDimension * 0.40f,
                center = Offset(size.width * 0.94f, size.height * 0.05f),
            )
            drawCircle(
                color = BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.08f),
                radius = size.minDimension * 0.28f,
                center = Offset(size.width * 0.06f, size.height * 0.95f),
            )
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
        ) {
            val isWideLayout = maxWidth >= 600.dp
            val containerMaxWidth = if (isWideLayout) 620.dp else 520.dp
            val viewportHeight = maxHeight

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = containerMaxWidth)
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = viewportHeight)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        // Top bar with Back navigation and Agent role badge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        if (useOtpMode) {
                                            useOtpMode = false
                                            submissionBanner = null
                                        } else {
                                            onBack()
                                        }
                                    }
                                    .padding(end = 10.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        if (useOtpMode) {
                                            useOtpMode = false
                                            submissionBanner = null
                                        } else {
                                            onBack()
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                }
                                Text(
                                    text = if (useOtpMode) "Back to Password" else "Back",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }

                            Surface(
                                color = BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.45f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = AuthIcons.Professional,
                                        contentDescription = null,
                                        tint = BookAmigoBrandColors.PrimaryNavy,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Agent / Service Professional",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                }
                            }
                        }

                        // Centralized branding reused from Screen 01
                        BookAmigoBrandLockup(
                            logoSize = if (isWideLayout) 72.dp else 64.dp,
                            tagline = null,
                            showAccentBar = true,
                        )

                        // Welcome copy
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Welcome Back!",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryText,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Sign in to manage your services, bookings and earnings.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = BookAmigoBrandColors.SecondaryText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 420.dp),
                            )
                        }

                        // Authentication Card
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
                                if (!useOtpMode) {
                                    OutlinedTextField(
                                        value = pwIdentifier,
                                        onValueChange = {
                                            pwIdentifier = it
                                            submissionBanner = null
                                        },
                                        label = { Text("Email or 10-digit Mobile Number") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = AuthIcons.Email,
                                                contentDescription = null,
                                                tint = BookAmigoBrandColors.PrimaryNavy,
                                            )
                                        },
                                        singleLine = true,
                                        enabled = !isSubmitting,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Next,
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BookAmigoBrandColors.PrimaryNavy,
                                            unfocusedBorderColor = BookAmigoBrandColors.BorderSubtle,
                                            focusedLabelColor = BookAmigoBrandColors.PrimaryNavy,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = pwPassword,
                                        onValueChange = {
                                            pwPassword = it
                                            submissionBanner = null
                                        },
                                        label = { Text("Password") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = AuthIcons.Password,
                                                contentDescription = null,
                                                tint = BookAmigoBrandColors.PrimaryNavy,
                                            )
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { pwVisible = !pwVisible }) {
                                                Icon(
                                                    imageVector = if (pwVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                    contentDescription = if (pwVisible) "Hide password" else "Show password",
                                                    tint = BookAmigoBrandColors.PrimaryNavy,
                                                )
                                            }
                                        },
                                        visualTransformation = if (pwVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        enabled = !isSubmitting,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done,
                                        ),
                                        keyboardActions = KeyboardActions(onDone = { submitPasswordLogin() }),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BookAmigoBrandColors.PrimaryNavy,
                                            unfocusedBorderColor = BookAmigoBrandColors.BorderSubtle,
                                            focusedLabelColor = BookAmigoBrandColors.PrimaryNavy,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (onForgotPassword != null) {
                                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                            TextButton(onClick = onForgotPassword) {
                                                Text(
                                                    text = "Forgot Password?",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = BookAmigoBrandColors.PrimaryNavy,
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = ::submitPasswordLogin,
                                        enabled = !isSubmitting,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = BookAmigoBrandColors.SecondaryGold,
                                            contentColor = BookAmigoBrandColors.PrimaryNavy,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp),
                                    ) {
                                        if (isSubmitting) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = BookAmigoBrandColors.PrimaryNavy,
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text("Signing in...", style = MaterialTheme.typography.titleSmall, color = BookAmigoBrandColors.PrimaryNavy)
                                        } else {
                                            Text("Sign In →", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            useOtpMode = true
                                            submissionBanner = null
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.5.dp, BookAmigoBrandColors.PrimaryNavy),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoBrandColors.PrimaryNavy),
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = AuthIcons.Mobile,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Sign in with Mobile OTP", fontWeight = FontWeight.SemiBold)
                                    }
                                    submissionBanner?.let { banner ->
                                        AgentSubmissionBanner(banner = banner)
                                    }
                                } else {
                                AgentAuthMethodSelector(
                                    activeMethod = activeMethod,
                                    onSelectMethod = { method ->
                                        activeMethod = method
                                        submissionBanner = null
                                    },
                                )

                                when (activeMethod) {
                                    AgentAuthMethod.MOBILE -> {
                                        AgentMobileNumberInputSection(
                                            countryCodes = countryCodes,
                                            selectedCountry = selectedCountry,
                                            onSelectCountry = { dial ->
                                                selectedCountryCodeStr = dial.code
                                                mobileDigits = AgentAuthValidator.sanitizePhoneDigits(
                                                    mobileDigits,
                                                    dial.maxDigits,
                                                )
                                                mobileError = null
                                                submissionBanner = null
                                            },
                                            phoneDigits = mobileDigits,
                                            onPhoneDigitsChange = { raw ->
                                                mobileDigits = AgentAuthValidator.sanitizePhoneDigits(
                                                    raw,
                                                    selectedCountry.maxDigits,
                                                )
                                                mobileError = null
                                                submissionBanner = null
                                            },
                                            errorText = mobileError,
                                            enabled = !isSubmitting,
                                            stackFields = fontScale > 1.3f,
                                            onDone = ::submitCurrentMethod,
                                        )
                                    }

                                    AgentAuthMethod.EMAIL -> {
                                        AgentEmailInputSection(
                                            email = emailAddress,
                                            onEmailChange = { raw ->
                                                emailAddress = raw
                                                emailError = null
                                                submissionBanner = null
                                            },
                                            errorText = emailError,
                                            enabled = !isSubmitting,
                                            onDone = ::submitCurrentMethod,
                                        )
                                    }
                                }

                                // Primary Continue Action
                                Button(
                                    onClick = ::submitCurrentMethod,
                                    enabled = !isSubmitting,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BookAmigoBrandColors.SecondaryGold,
                                        contentColor = BookAmigoBrandColors.PrimaryNavy,
                                        disabledContainerColor = BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.55f),
                                        disabledContentColor = BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.65f),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = BookAmigoBrandColors.PrimaryNavy,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Checking...",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BookAmigoBrandColors.PrimaryNavy,
                                        )
                                    } else {
                                        Text(
                                            text = "Continue",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BookAmigoBrandColors.PrimaryNavy,
                                        )
                                    }
                                }

                                // Integration-boundary / error banner (never claims OTP sent)
                                submissionBanner?.let { banner ->
                                    AgentSubmissionBanner(banner = banner)
                                }
                                TextButton(
                                    onClick = {
                                        useOtpMode = false
                                        submissionBanner = null
                                    },
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                ) {
                                    Text(
                                        text = "← Sign in with Email / Password instead",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                }
                                }
                            }
                        }

                        // Registration navigation section
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "New to BookAmigo?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BookAmigoBrandColors.SecondaryText,
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .padding(end = 4.dp),
                            )
                            TextButton(
                                onClick = onNavigateRegister,
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                            ) {
                                Text(
                                    text = "Register as Agent",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                        }
                    }

                    // Shared legal footer
                    BookAmigoLegalFooter(
                        termsLabel = "Terms & Conditions",
                        privacyLabel = "Privacy Policy",
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AgentAuthMethodSelector(
    activeMethod: AgentAuthMethod,
    onSelectMethod: (AgentAuthMethod) -> Unit,
) {
    Surface(
        color = BookAmigoBrandColors.LightBackground,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AuthMethodTab(
                label = "Mobile Number",
                selected = activeMethod == AgentAuthMethod.MOBILE,
                onClick = { onSelectMethod(AgentAuthMethod.MOBILE) },
                modifier = Modifier.weight(1f),
            )
            AuthMethodTab(
                label = "Email Address",
                selected = activeMethod == AgentAuthMethod.EMAIL,
                onClick = { onSelectMethod(AgentAuthMethod.EMAIL) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AuthMethodTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.LightBackground,
        border = if (selected) BorderStroke(1.5.dp, BookAmigoBrandColors.SecondaryGold) else null,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier.defaultMinSize(minHeight = 44.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) BookAmigoBrandColors.White else BookAmigoBrandColors.SecondaryText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AgentMobileNumberInputSection(
    countryCodes: List<CountryDialCode>,
    selectedCountry: CountryDialCode,
    onSelectCountry: (CountryDialCode) -> Unit,
    phoneDigits: String,
    onPhoneDigitsChange: (String) -> Unit,
    errorText: String?,
    enabled: Boolean,
    stackFields: Boolean,
    onDone: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Registered Mobile Number",
            style = MaterialTheme.typography.labelLarge,
            color = BookAmigoBrandColors.PrimaryText,
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useStacked = stackFields || maxWidth < 310.dp

            if (useStacked) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CountryCodeSelectorButton(
                        countryCodes = countryCodes,
                        selectedCountry = selectedCountry,
                        expanded = menuExpanded,
                        onExpandChange = { menuExpanded = it },
                        onSelectCountry = onSelectCountry,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MobileDigitsTextField(
                        phoneDigits = phoneDigits,
                        onPhoneDigitsChange = onPhoneDigitsChange,
                        maxDigits = selectedCountry.maxDigits,
                        isError = errorText != null,
                        enabled = enabled,
                        onDone = onDone,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    CountryCodeSelectorButton(
                        countryCodes = countryCodes,
                        selectedCountry = selectedCountry,
                        expanded = menuExpanded,
                        onExpandChange = { menuExpanded = it },
                        onSelectCountry = onSelectCountry,
                        enabled = enabled,
                        modifier = Modifier.widthIn(min = 100.dp),
                    )
                    MobileDigitsTextField(
                        phoneDigits = phoneDigits,
                        onPhoneDigitsChange = onPhoneDigitsChange,
                        maxDigits = selectedCountry.maxDigits,
                        isError = errorText != null,
                        enabled = enabled,
                        onDone = onDone,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (errorText != null) {
            AgentFieldValidationError(message = errorText)
        } else {
            Text(
                text = "Enter your ${selectedCountry.minDigits}-digit registered mobile number (${selectedCountry.code}).",
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
            )
        }
    }
}

@Composable
private fun CountryCodeSelectorButton(
    countryCodes: List<CountryDialCode>,
    selectedCountry: CountryDialCode,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onSelectCountry: (CountryDialCode) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BookAmigoBrandColors.LightBackground,
            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = enabled, role = Role.DropdownList) { onExpandChange(true) }
                .defaultMinSize(minHeight = 56.dp)
                .semantics { contentDescription = "Country code ${selectedCountry.label}" },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${selectedCountry.iso} ${selectedCountry.code}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Select country code",
                    tint = BookAmigoBrandColors.PrimaryNavy,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandChange(false) },
        ) {
            countryCodes.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (item.code == selectedCountry.code) FontWeight.Bold else FontWeight.Normal,
                            color = BookAmigoBrandColors.PrimaryText,
                        )
                    },
                    onClick = {
                        onExpandChange(false)
                        onSelectCountry(item)
                    },
                )
            }
        }
    }
}

@Composable
private fun MobileDigitsTextField(
    phoneDigits: String,
    onPhoneDigitsChange: (String) -> Unit,
    maxDigits: Int,
    isError: Boolean,
    enabled: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = phoneDigits,
        onValueChange = onPhoneDigitsChange,
        placeholder = { Text("Enter $maxDigits-digit number") },
        leadingIcon = {
            Icon(
                imageVector = AuthIcons.Mobile,
                contentDescription = null,
                tint = BookAmigoBrandColors.PrimaryNavy,
            )
        },
        isError = isError,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = RoundedCornerShape(14.dp),
        colors = agentInputColors(),
        modifier = modifier,
    )
}

@Composable
private fun AgentEmailInputSection(
    email: String,
    onEmailChange: (String) -> Unit,
    errorText: String?,
    enabled: Boolean,
    onDone: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Registered Email Address",
            style = MaterialTheme.typography.labelLarge,
            color = BookAmigoBrandColors.PrimaryText,
        )

        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            placeholder = { Text("name@example.com") },
            leadingIcon = {
                Icon(
                    imageVector = AuthIcons.Email,
                    contentDescription = null,
                    tint = BookAmigoBrandColors.PrimaryNavy,
                )
            },
            isError = errorText != null,
            enabled = enabled,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            shape = RoundedCornerShape(14.dp),
            colors = agentInputColors(),
            modifier = Modifier.fillMaxWidth(),
        )

        if (errorText != null) {
            AgentFieldValidationError(message = errorText)
        } else {
            Text(
                text = "We will verify your registered email with a 6-digit verification code once OTP delivery is enabled.",
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
            )
        }
    }
}

@Composable
private fun agentInputColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = BookAmigoBrandColors.PrimaryText,
    unfocusedTextColor = BookAmigoBrandColors.PrimaryText,
    focusedPlaceholderColor = BookAmigoBrandColors.SecondaryText,
    unfocusedPlaceholderColor = BookAmigoBrandColors.SecondaryText,
    focusedBorderColor = BookAmigoBrandColors.PrimaryNavy,
    unfocusedBorderColor = BookAmigoBrandColors.BorderSubtle,
    errorBorderColor = BookAmigoBrandColors.Error,
    cursorColor = BookAmigoBrandColors.SecondaryGold,
    focusedContainerColor = BookAmigoBrandColors.White,
    unfocusedContainerColor = BookAmigoBrandColors.White,
)

@Composable
private fun AgentFieldValidationError(message: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = AuthIcons.Warning,
            contentDescription = null,
            tint = BookAmigoBrandColors.Error,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = BookAmigoBrandColors.Error,
        )
    }
}

@Composable
private fun AgentSubmissionBanner(banner: AgentLoginSubmissionResult) {
    val (bgColor, borderColor, contentColor, icon, text) = when (banner) {
        is AgentLoginSubmissionResult.IntegrationPending -> Quintuple(
            BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.06f),
            BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.25f),
            BookAmigoBrandColors.PrimaryText,
            Icons.Filled.Info,
            banner.message,
        )
        is AgentLoginSubmissionResult.Error -> Quintuple(
            BookAmigoBrandColors.Error.copy(alpha = 0.10f),
            BookAmigoBrandColors.Error.copy(alpha = 0.35f),
            BookAmigoBrandColors.Error,
            AuthIcons.Warning,
            banner.message,
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (banner is AgentLoginSubmissionResult.Error) {
                    BookAmigoBrandColors.Error
                } else {
                    BookAmigoBrandColors.PrimaryNavy
                },
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
            )
        }
    }
}

private data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
)
