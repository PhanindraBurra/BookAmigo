package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import bookamigo.shared.generated.resources.Res
import bookamigo.shared.generated.resources.bookamigo_logo
import bookamigo.shared.generated.resources.rajahmundry_bridge_hero
import org.jetbrains.compose.resources.painterResource
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.model.UserRole
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.FirebaseAuthAdapter
import com.bookamigo.shared.platform.FirebasePhoneAuthResult
import com.bookamigo.shared.platform.SecureTokenStorage
import com.bookamigo.shared.platform.createFirebaseAuthAdapter
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun authCustomerError(message: String): String = when {
    message.contains("timeout", ignoreCase = true) || message.contains("connect", ignoreCase = true) || message.contains("network", ignoreCase = true) ->
        "We couldn't reach BookAmigo right now. Check your connection and try again."
    message.contains("registered as a", ignoreCase = true) -> message
    message.contains("not approved", ignoreCase = true) ->
        "Your Service Professional account is pending admin approval."
    message.contains("suspended", ignoreCase = true) || message.contains("inactive", ignoreCase = true) -> message
    message.contains("too many", ignoreCase = true) || message.contains("blocked all requests", ignoreCase = true) ->
        "Too many attempts right now. Please wait a bit before trying again."
    message.contains("no password", ignoreCase = true) ->
        "No password is set for this account yet. Sign in with Mobile OTP below."
    message.contains("already exists", ignoreCase = true) -> message
    message.contains("terms", ignoreCase = true) -> message
    message.contains("mismatch", ignoreCase = true) -> message
    message.contains("invalid", ignoreCase = true) || message.contains("credentials", ignoreCase = true) ->
        "The email/mobile number or password doesn't match our records."
    else -> message.ifBlank { "We couldn't sign you in right now. Please try again." }
}

private fun isValidEmailOrPhoneInput(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.contains("@")) {
        return trimmed.contains(".") && trimmed.length >= 5
    }
    val digits = trimmed.filter(Char::isDigit)
    return digits.length == 10 || (digits.length == 12 && digits.startsWith("91"))
}

@Composable
internal fun AuthBrandHeader() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color(0xFFFFFBF2),
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, BookAmigoColors.WarmBeigeSurface),
        ) {
            Image(
                painter = painterResource(Res.drawable.bookamigo_logo),
                contentDescription = "BookAmigo - Book. Relax. We'll Take Care.",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(148.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
internal fun AuthHeroBanner(
    title: String,
    subtitle: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 190.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(BookAmigoColors.NightNavyPrimary),
    ) {
        Image(
            painter = painterResource(Res.drawable.rajahmundry_bridge_hero),
            contentDescription = "Rajahmundry Godavari Bridge at sunset",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            BookAmigoColors.NightNavyPrimary.copy(alpha = 0.94f),
                            BookAmigoColors.NightNavyPrimary.copy(alpha = 0.72f),
                            Color.Transparent,
                        )
                    )
                )
        )
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                color = BookAmigoColors.GoldenYellowAccent,
                shape = RoundedCornerShape(999.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = AuthIcons.Location,
                        contentDescription = null,
                        tint = BookAmigoColors.NightNavyPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Now serving Rajahmundry",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = BookAmigoColors.OnDark,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoColors.WarmBeigeSurface,
            )
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(3.dp)
                    .background(BookAmigoColors.GoldenYellowAccent, RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
internal fun AuthAdaptiveScaffold(
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoColors.WarmBeigeBackground)
            .statusBarsPadding()
            .imePadding(),
    ) {
        Canvas(
            modifier = Modifier.fillMaxSize(),
        ) {
            val wave = Path().apply {
                val top = size.height - 120.dp.toPx()
                moveTo(0f, top + 24.dp.toPx())
                cubicTo(size.width * .2f, top - 8.dp.toPx(), size.width * .42f, top + 62.dp.toPx(), size.width * .68f, top + 28.dp.toPx())
                cubicTo(size.width * .84f, top + 4.dp.toPx(), size.width * .94f, top - 2.dp.toPx(), size.width, top - 18.dp.toPx())
            }
            drawPath(
                wave,
                BookAmigoColors.GoldenYellowAccent.copy(alpha = .12f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 24.dp.toPx()),
            )
            val lowerWave = Path().apply {
                val top = size.height - 92.dp.toPx()
                moveTo(0f, top + 20.dp.toPx())
                cubicTo(size.width * .22f, top - 10.dp.toPx(), size.width * .48f, top + 46.dp.toPx(), size.width * .72f, top + 18.dp.toPx())
                cubicTo(size.width * .86f, top + 2.dp.toPx(), size.width * .94f, top - 2.dp.toPx(), size.width, top - 12.dp.toPx())
            }
            drawPath(
                lowerWave,
                BookAmigoColors.GoldenYellowAccent.copy(alpha = .08f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 12.dp.toPx()),
            )
        }
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun AuthInlineError(message: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(imageVector = AuthIcons.Warning, contentDescription = null, tint = BookAmigoColors.ErrorRed, modifier = Modifier.size(18.dp))
        Text(message, color = BookAmigoColors.ErrorRed, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun AuthRoleSelector(
    selectedRole: String,
    onSelectRole: (String) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    Surface(
        color = BookAmigoColors.WarmBeigeBackground,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, BookAmigoColors.WarmBeigeSurface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
            val useStacked = maxWidth < 270.dp || fontScale > 1.35f
            if (useStacked) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RolePill(
                        label = "Customer",
                        icon = AuthIcons.Customer,
                        selected = selectedRole == "CUSTOMER",
                        onClick = { onSelectRole("CUSTOMER") },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    )
                    RolePill(
                        label = "Service Professional",
                        icon = AuthIcons.Professional,
                        selected = selectedRole == "AGENT",
                        onClick = { onSelectRole("AGENT") },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RolePill(
                        label = "Customer",
                        icon = AuthIcons.Customer,
                        selected = selectedRole == "CUSTOMER",
                        onClick = { onSelectRole("CUSTOMER") },
                        modifier = Modifier.weight(1f).fillMaxHeight().defaultMinSize(minHeight = 48.dp),
                    )
                    RolePill(
                        label = "Service\nProfessional",
                        icon = AuthIcons.Professional,
                        selected = selectedRole == "AGENT",
                        onClick = { onSelectRole("AGENT") },
                        modifier = Modifier.weight(1f).fillMaxHeight().defaultMinSize(minHeight = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RolePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = if (selected) BookAmigoColors.NightNavyPrimary else BookAmigoColors.WarmBeigeBackground,
        shape = RoundedCornerShape(20.dp),
        border = if (selected) BorderStroke(1.5.dp, BookAmigoColors.GoldenYellowAccent) else null,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) BookAmigoColors.OnDark else BookAmigoColors.NightNavyPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) BookAmigoColors.OnDark else BookAmigoColors.NightNavyPrimary,
                )
            }
        }
    }
}

@Composable
internal fun AuthInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: ImageVector,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(label) },
        leadingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = leadingIcon, contentDescription = null, tint = BookAmigoColors.NightNavySecondary)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.width(1.dp).height(30.dp).background(BookAmigoColors.NightNavySecondary.copy(alpha = .45f)))
            }
        },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        tint = BookAmigoColors.NightNavySecondary,
                    )
                }
            }
        } else null,
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = BookAmigoColors.NightNavyPrimary,
            unfocusedTextColor = BookAmigoColors.NightNavyPrimary,
            focusedPlaceholderColor = BookAmigoColors.NightNavySecondary,
            unfocusedPlaceholderColor = BookAmigoColors.NightNavySecondary,
            focusedBorderColor = BookAmigoColors.NightNavyPrimary,
            unfocusedBorderColor = BookAmigoColors.NightNavySecondary,
            cursorColor = BookAmigoColors.GoldenYellowAccent,
        ),
    )
}

@Composable
internal fun AuthGradientButton(
    text: String,
    loading: Boolean,
    enabled: Boolean = true,
    loadingText: String = "Signing in...",
    onClick: () -> Unit,
) {
    Surface(
        onClick = { if (enabled && !loading) onClick() },
        enabled = enabled && !loading,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().height(50.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(BookAmigoColors.GoldenYellowAccent, BookAmigoColors.GoldenYellowHighlight)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (loading) loadingText else text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.NightNavyPrimary,
                )
                if (!loading) {
                    Icon(
                        imageVector = AuthIcons.Arrow,
                        contentDescription = null,
                        tint = BookAmigoColors.NightNavyPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onLogin: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoColors.WarmBeigeBackground)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            color = BookAmigoColors.NightNavyPrimary,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AuthBrandHeader()
                Text(
                    text = "NOW SERVING RAJAHMUNDRY",
                    style = MaterialTheme.typography.labelSmall,
                    color = BookAmigoColors.GoldenYellowAccent,
                )
                Text(
                    text = "Trusted home care, right at your doorstep.",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.OnDark,
                )
                Text(
                    text = "Book background-verified AC technicians, electricians, plumbers, and home cleaners with transparent pricing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoColors.WarmBeigeSurface,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("Verified Pros", "Upfront Rates", "On-Time Slots").forEach { item ->
                Surface(
                    color = BookAmigoColors.WarmBeigeSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = item,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoColors.NightNavyPrimary,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BookAmigoPrimaryButton(text = "Get Started", onClick = onGetStarted)
            BookAmigoSecondaryButton(text = "Already have an account? Log in", onClick = onLogin)
        }
    }
}

@Composable
fun LoginScreen(
    platform: String,
    apiClient: BookAmigoApiClient,
    tokenStorage: SecureTokenStorage,
    onLoginSuccess: (AuthUser) -> Unit,
    onNavigateRegister: () -> Unit,
    onNavigatePhoneOtp: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var selectedRole by remember { mutableStateOf("CUSTOMER") }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AuthAdaptiveScaffold {
        AuthBrandHeader()
        AuthHeroBanner(title = "Trusted Home\nServices", subtitle = "Verified professionals at\nyour doorstep.")
        AuthRoleSelector(selectedRole = selectedRole, onSelectRole = { selectedRole = it })
        AuthInputField(
            value = identifier,
            onValueChange = { identifier = it; error = null },
            label = "Email or 10-digit Mobile Number",
            leadingIcon = AuthIcons.Email,
            keyboardType = KeyboardType.Text,
        )
        AuthInputField(
            value = password,
            onValueChange = { password = it; error = null },
            label = "Password",
            leadingIcon = AuthIcons.Password,
            isPassword = true,
            keyboardType = KeyboardType.Password,
        )
        AuthGradientButton(
            text = "Sign In",
            loading = loading,
            onClick = {
                val trimmedIdentifier = identifier.trim()
                if (trimmedIdentifier.isBlank() || password.isBlank()) {
                    error = "Please enter your email/mobile number and password."
                    return@AuthGradientButton
                }
                if (!isValidEmailOrPhoneInput(trimmedIdentifier)) {
                    error = "Please enter a valid email address or 10-digit mobile number."
                    return@AuthGradientButton
                }
                val expectedRole = if (selectedRole == "AGENT") UserRole.AGENT else UserRole.CUSTOMER
                scope.launch {
                    loading = true
                    error = null
                    when (val res = apiClient.login(trimmedIdentifier, password, expectedRole)) {
                        is ApiResult.Success -> {
                            val user = res.data.user
                            if (user != null && res.data.token.isNotBlank()) {
                                apiClient.persistAuth(res.data)
                                onLoginSuccess(user)
                            } else {
                                error = "We couldn't complete sign-in right now. Please try again."
                            }
                        }
                        is ApiResult.Error -> error = authCustomerError(res.message)
                    }
                    loading = false
                }
            },
        )
        if (error != null) AuthInlineError(error!!)
        OutlinedButton(
            onClick = { onNavigatePhoneOtp(selectedRole) },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, BookAmigoColors.NightNavyPrimary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoColors.NightNavyPrimary),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Icon(
                imageVector = AuthIcons.Mobile,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Sign in with Mobile OTP", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable { onNavigateRegister() }
                .padding(top = 8.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "New here? Create Account",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = BookAmigoColors.NightNavyPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .height(2.dp)
                    .background(BookAmigoColors.GoldenYellowAccent)
            )
        }
    }
}

@Composable
fun RegisterScreen(
    apiClient: BookAmigoApiClient,
    tokenStorage: SecureTokenStorage,
    onRegisterSuccess: (AuthUser) -> Unit,
    onBackToLogin: () -> Unit,
    firebaseAuth: FirebaseAuthAdapter = remember { createFirebaseAuthAdapter() },
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("CUSTOMER") }
    var email by remember { mutableStateOf("") }
    var phoneDigits by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var termsAccepted by remember { mutableStateOf(false) }
    var marketingConsent by remember { mutableStateOf(false) }
    var showTermsModal by remember { mutableStateOf(false) }
    var pendingApprovalMessage by remember { mutableStateOf<String?>(null) }
    var otpVerificationId by remember { mutableStateOf<String?>(null) }
    var otpCode by remember { mutableStateOf("") }
    var lastAutoSubmittedOtp by remember { mutableStateOf<String?>(null) }
    var cooldownSeconds by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val otpFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun normalizedPhone() = "+91$phoneDigits"

    suspend fun completeRegistrationWithOtp(idToken: String) {
        val targetRole = if (selectedRole == "AGENT") UserRole.AGENT else UserRole.CUSTOMER
        when (
            val res = apiClient.register(
                email = email.trim(),
                password = password,
                name = name.trim(),
                phone = normalizedPhone(),
                firebaseIdToken = idToken,
                role = targetRole,
                termsAccepted = true,
                termsVersion = BOOKAMIGO_LEGAL_VERSION,
                marketingConsent = marketingConsent,
            )
        ) {
            is ApiResult.Success -> {
                if (res.data.pendingApproval) {
                    pendingApprovalMessage = res.data.message
                        ?: "Your professional account was created and is pending admin approval."
                    otpVerificationId = null
                } else {
                    val user = res.data.user
                    if (user != null && res.data.token.isNotBlank()) {
                        apiClient.persistAuth(res.data)
                        onRegisterSuccess(user)
                    } else {
                        error = "We couldn't complete registration right now. Please try again."
                    }
                }
            }
            is ApiResult.Error -> error = authCustomerError(res.message)
        }
    }

    suspend fun verifyEnteredOtp() {
        val vid = otpVerificationId ?: return
        if (otpCode.length != 6 || loading) return
        loading = true
        error = null
        when (val otpRes = firebaseAuth.verifyOtp(vid, otpCode)) {
            is FirebasePhoneAuthResult.Verified -> completeRegistrationWithOtp(otpRes.idToken)
            is FirebasePhoneAuthResult.Unavailable -> error = otpRes.reason
            is FirebasePhoneAuthResult.Error -> error = authCustomerError(otpRes.message)
            is FirebasePhoneAuthResult.CodeSent -> Unit
        }
        loading = false
    }

    suspend fun requestRegistrationOtp() {
        loading = true
        error = null
        lastAutoSubmittedOtp = null
        when (val otpRes = firebaseAuth.sendOtp(normalizedPhone())) {
            is FirebasePhoneAuthResult.CodeSent -> {
                otpVerificationId = otpRes.verificationId
                otpCode = ""
                cooldownSeconds = 60
            }
            is FirebasePhoneAuthResult.Verified -> completeRegistrationWithOtp(otpRes.idToken)
            is FirebasePhoneAuthResult.Unavailable -> error = otpRes.reason
            is FirebasePhoneAuthResult.Error -> error = authCustomerError(otpRes.message)
        }
        loading = false
    }

    val currentVid by rememberUpdatedState(otpVerificationId)
    val currentLoading by rememberUpdatedState(loading)
    DisposableEffect(firebaseAuth) {
        firebaseAuth.setAutoVerifiedListener { vid, result ->
            if (result is FirebasePhoneAuthResult.Verified &&
                (vid.isBlank() || vid == currentVid) &&
                currentVid != null &&
                !currentLoading
            ) {
                loading = true
                error = null
                scope.launch {
                    completeRegistrationWithOtp(result.idToken)
                    loading = false
                }
            }
        }
        onDispose { firebaseAuth.setAutoVerifiedListener(null) }
    }

    LaunchedEffect(otpCode, otpVerificationId) {
        if (otpVerificationId != null && otpCode.length == 6 && !loading && otpCode != lastAutoSubmittedOtp) {
            lastAutoSubmittedOtp = otpCode
            verifyEnteredOtp()
        }
    }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    LaunchedEffect(otpVerificationId) {
        if (otpVerificationId != null) {
            delay(120L)
            runCatching { otpFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    if (showTermsModal) {
        TermsConsentDialog(
            requireAcceptance = true,
            showOptionalMarketing = false,
            onAccept = {
                termsAccepted = true
                showTermsModal = false
                error = null
            },
            onDismiss = { showTermsModal = false },
        )
    }

    AuthAdaptiveScaffold {
        AuthBrandHeader()
        AuthHeroBanner(
            title = if (otpVerificationId != null) "Verify Mobile\nNumber" else "Create Account",
            subtitle = if (otpVerificationId != null) {
                "Confirm the 6-digit OTP sent to +91 $phoneDigits."
            } else {
                "Enter your details and verify\nyour phone with a secure OTP."
            },
        )
        if (pendingApprovalMessage != null) {
            BookAmigoCard {
                Text(
                    text = "Account Created",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.NightNavyPrimary,
                )
                Text(
                    text = pendingApprovalMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoColors.NightNavySecondary,
                )
                AuthGradientButton(
                    text = "Back to Sign In",
                    loading = false,
                    onClick = onBackToLogin,
                )
            }
        } else if (otpVerificationId != null) {
            BookAmigoCard {
                Text(
                    text = "Confirm Phone Number",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.NightNavyPrimary,
                )
                Text(
                    text = "Enter the 6-digit OTP sent to +91 ${phoneDigits.take(2)}••••••${phoneDigits.takeLast(2)} to activate your account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoColors.NightNavySecondary,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !loading) {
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
                                        width = if (index == otpCode.length && !loading) 2.dp else 1.5.dp,
                                        color = if (index == otpCode.length && !loading) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavySecondary,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .background(Color.White, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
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
                                error = null
                                if (filtered.length < 6) lastAutoSubmittedOtp = null
                            }
                        },
                        enabled = !loading,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(color = Color.Transparent),
                        cursorBrush = SolidColor(Color.Transparent),
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.01f)
                            .focusRequester(otpFocusRequester)
                            .semantics { contentDescription = "Registration 6-digit OTP input" },
                    )
                }
                if (error != null) AuthInlineError(error!!)
                AuthGradientButton(
                    text = "Verify & Create Account",
                    loading = loading,
                    loadingText = "Verifying & Creating...",
                    enabled = !loading && otpCode.length == 6,
                    onClick = { scope.launch { verifyEnteredOtp() } },
                )
                OutlinedButton(
                    onClick = {
                        if (cooldownSeconds == 0) scope.launch { requestRegistrationOtp() }
                    },
                    enabled = !loading && cooldownSeconds == 0,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(if (cooldownSeconds > 0) "Resend OTP (${cooldownSeconds}s)" else "Resend OTP")
                }
                TextButton(
                    onClick = {
                        otpVerificationId = null
                        otpCode = ""
                        lastAutoSubmittedOtp = null
                        error = null
                        cooldownSeconds = 0
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Edit Details / Change Number", color = BookAmigoColors.NightNavySecondary)
                }
            }
        } else {
            AuthRoleSelector(
                selectedRole = selectedRole,
                onSelectRole = { selectedRole = it },
            )
            AuthInputField(
                value = name,
                onValueChange = { name = it; error = null },
                label = "Full Name",
                leadingIcon = AuthIcons.Customer,
                enabled = !loading,
            )
            AuthInputField(
                value = email,
                onValueChange = { email = it; error = null },
                label = "Email Address",
                leadingIcon = AuthIcons.Email,
                keyboardType = KeyboardType.Email,
                enabled = !loading,
            )
            AuthInputField(
                value = phoneDigits,
                onValueChange = { input ->
                    phoneDigits = input.filter { it.isDigit() }.take(10)
                    error = null
                },
                label = "10-digit Mobile Number (+91)",
                leadingIcon = AuthIcons.Mobile,
                keyboardType = KeyboardType.Phone,
                enabled = !loading,
            )
            AuthInputField(
                value = password,
                onValueChange = { password = it; error = null },
                label = "Create Password (min 8 chars)",
                leadingIcon = AuthIcons.Password,
                isPassword = true,
                keyboardType = KeyboardType.Password,
                enabled = !loading,
            )
            Surface(
                color = BookAmigoColors.WarmBeigeSurface.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BookAmigoColors.WarmBeigeSurface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !loading) {
                                if (!termsAccepted) showTermsModal = true else termsAccepted = false
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = termsAccepted,
                            onCheckedChange = { wantChecked ->
                                if (wantChecked) showTermsModal = true else termsAccepted = false
                            },
                            enabled = !loading,
                            colors = CheckboxDefaults.colors(
                                checkedColor = BookAmigoColors.NightNavyPrimary,
                                checkmarkColor = BookAmigoColors.GoldenYellowAccent,
                            ),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "I agree to the Terms of Service & Privacy Policy *",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BookAmigoColors.NightNavyPrimary,
                            )
                            TextButton(
                                onClick = { showTermsModal = true },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.heightIn(min = 24.dp),
                            ) {
                                Text(
                                    text = if (termsAccepted) "Accepted (v$BOOKAMIGO_LEGAL_VERSION) · View terms" else "Tap to read & accept Terms and Privacy Policy",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoColors.NightNavySecondary,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !loading) { marketingConsent = !marketingConsent },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = marketingConsent,
                            onCheckedChange = { marketingConsent = it },
                            enabled = !loading,
                            colors = CheckboxDefaults.colors(
                                checkedColor = BookAmigoColors.NightNavyPrimary,
                                checkmarkColor = BookAmigoColors.GoldenYellowAccent,
                            ),
                        )
                        Text(
                            text = "Send me service offers & updates via WhatsApp/notifications (optional)",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoColors.NightNavySecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (error != null) AuthInlineError(error!!)
            AuthGradientButton(
                text = "Send OTP & Verify Mobile",
                loading = loading,
                loadingText = "Sending OTP...",
                onClick = {
                    val trimmedName = name.trim()
                    val trimmedEmail = email.trim()
                    if (trimmedName.isBlank() || trimmedEmail.isBlank() || phoneDigits.length != 10 || password.length < 8) {
                        error = "Enter your full name, valid email, 10-digit mobile number, and 8+ character password."
                        return@AuthGradientButton
                    }
                    if (!trimmedEmail.contains("@") || !trimmedEmail.contains(".")) {
                        error = "Please enter a valid email address."
                        return@AuthGradientButton
                    }
                    if (!termsAccepted) {
                        error = "Please read and accept the Terms of Service and Privacy Policy to continue."
                        return@AuthGradientButton
                    }
                    val targetRole = if (selectedRole == "AGENT") UserRole.AGENT else UserRole.CUSTOMER
                    scope.launch {
                        loading = true
                        error = null
                        when (
                            val check = apiClient.checkRegistrationAvailable(
                                email = trimmedEmail,
                                phone = normalizedPhone(),
                                password = password,
                                name = trimmedName,
                                role = targetRole,
                                termsAccepted = true,
                            )
                        ) {
                            is ApiResult.Error -> {
                                error = authCustomerError(check.message)
                                loading = false
                                return@launch
                            }
                            is ApiResult.Success -> Unit
                        }
                        requestRegistrationOtp()
                    }
                },
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable { onBackToLogin() }
                .padding(top = 8.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Already have an account? Sign In",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = BookAmigoColors.NightNavyPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(2.dp)
                    .background(BookAmigoColors.GoldenYellowAccent)
            )
        }
    }
}
