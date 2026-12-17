package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import bookamigo.shared.generated.resources.Res
import bookamigo.shared.generated.resources.rajahmundry_bridge_hero
import org.jetbrains.compose.resources.painterResource
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.SecureTokenStorage
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.launch

private fun authCustomerError(message: String): String = when {
    message.contains("timeout", ignoreCase = true) || message.contains("connect", ignoreCase = true) -> "We couldn't reach BookAmigo right now. Check your connection and try again."
    message.contains("invalid", ignoreCase = true) || message.contains("credentials", ignoreCase = true) -> "The email or password doesn't match our records."
    else -> "We couldn't sign you in right now. Please try again."
}

@Composable
internal fun AuthBrandHeader() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().height(52.dp)) {
            val navy = BookAmigoColors.NightNavyPrimary
            val gold = BookAmigoColors.GoldenYellowAccent
            drawLine(gold, Offset(size.width * .31f, size.height * .72f), Offset(size.width * .5f, size.height * .08f), 5.dp.toPx())
            drawLine(gold, Offset(size.width * .5f, size.height * .08f), Offset(size.width * .69f, size.height * .72f), 5.dp.toPx())
            val cell = 6.dp.toPx()
            for (row in 0..1) for (col in 0..1) {
                drawRect(gold, Offset(size.width * .5f - cell * 1.1f + col * cell * 1.25f, size.height * .27f + row * cell * 1.25f), Size(cell, cell))
            }
        }
        Row {
            Text("Book", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = BookAmigoColors.NightNavyPrimary)
            Text("Amigo", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = BookAmigoColors.GoldenYellowAccent)
        }
        Box(Modifier.width(180.dp).height(3.dp).background(BookAmigoColors.GoldenYellowAccent))
        Text("HOME SERVICES", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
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
                    text = if (loading) "Signing in..." else text,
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
                Text(
                    text = "BookAmigo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.OnDark,
                )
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
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AuthAdaptiveScaffold {
        AuthBrandHeader()
        AuthHeroBanner(title = "Trusted Home\nServices", subtitle = "Verified professionals at\nyour doorstep.")
        AuthRoleSelector(selectedRole = selectedRole, onSelectRole = { selectedRole = it })
        AuthInputField(
            value = email,
            onValueChange = { email = it },
            label = "Email Address",
            leadingIcon = AuthIcons.Email,
            keyboardType = KeyboardType.Email,
        )
        AuthInputField(
            value = password,
            onValueChange = { password = it },
            label = "Password",
            leadingIcon = AuthIcons.Password,
            isPassword = true,
            keyboardType = KeyboardType.Password,
        )
        AuthGradientButton(
            text = "Sign In",
            loading = loading,
            onClick = {
                if (email.isBlank() || password.isBlank()) {
                    error = "Please enter your email address and password."
                    return@AuthGradientButton
                }
                scope.launch {
                    loading = true
                    error = null
                    when (val res = apiClient.login(email.trim(), password)) {
                        is ApiResult.Success -> {
                            apiClient.persistAuth(res.data)
                            onLoginSuccess(res.data.user)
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
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("CUSTOMER") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AuthAdaptiveScaffold {
        AuthBrandHeader()
        AuthHeroBanner(
            title = "Create Account",
            subtitle = "Join BookAmigo to book\ntrusted home services.",
        )
        AuthRoleSelector(
            selectedRole = selectedRole,
            onSelectRole = { selectedRole = it },
        )
        if (error != null) {
            BookAmigoErrorBanner(error!!)
        }
        AuthInputField(
            value = name,
            onValueChange = { name = it },
            label = "Full Name",
            leadingIcon = AuthIcons.Customer,
        )
        AuthInputField(
            value = email,
            onValueChange = { email = it },
            label = "Email Address",
            leadingIcon = AuthIcons.Email,
            keyboardType = KeyboardType.Email,
        )
        AuthInputField(
            value = password,
            onValueChange = { password = it },
            label = "Password (min 8 chars)",
            leadingIcon = AuthIcons.Password,
            isPassword = true,
            keyboardType = KeyboardType.Password,
        )
        AuthGradientButton(
            text = "Create Account",
            loading = loading,
            onClick = {
                if (name.isBlank() || email.isBlank() || password.length < 8) {
                    error = "Please enter your name, email address, and an 8+ character password."
                    return@AuthGradientButton
                }
                scope.launch {
                    loading = true
                    error = null
                    when (val res = apiClient.register(email.trim(), password, name.trim())) {
                        is ApiResult.Success -> {
                            apiClient.persistAuth(res.data)
                            onRegisterSuccess(res.data.user)
                        }
                        is ApiResult.Error -> error = authCustomerError(res.message)
                    }
                    loading = false
                }
            },
        )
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
