package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

@Composable
internal fun AuthBrandHeader() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Home,
            contentDescription = "BookAmigo",
            tint = BookAmigoColors.GoldenYellowAccent,
            modifier = Modifier.size(28.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Book",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = BookAmigoColors.NightNavyPrimary,
            )
            Text(
                text = "Amigo",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = BookAmigoColors.GoldenYellowAccent,
            )
        }
        Text(
            text = "— HOME SERVICES —",
            style = MaterialTheme.typography.labelSmall,
            color = BookAmigoColors.NightNavySecondary,
        )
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
                        imageVector = Icons.Filled.LocationOn,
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
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoColors.WarmBeigeBackground)
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(min = viewportHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun AuthRoleSelector(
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
                        icon = Icons.Filled.Person,
                        selected = selectedRole == "CUSTOMER",
                        onClick = { onSelectRole("CUSTOMER") },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    )
                    RolePill(
                        label = "Service Professional",
                        icon = Icons.Filled.Build,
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
                        icon = Icons.Filled.Person,
                        selected = selectedRole == "CUSTOMER",
                        onClick = { onSelectRole("CUSTOMER") },
                        modifier = Modifier.weight(1f).fillMaxHeight().defaultMinSize(minHeight = 48.dp),
                    )
                    RolePill(
                        label = "Service\nProfessional",
                        icon = Icons.Filled.Build,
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
private fun AuthInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: ImageVector,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = BookAmigoColors.NightNavySecondary,
            )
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
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun AuthGradientButton(
    text: String,
    loading: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = { if (!loading) onClick() },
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
                        imageVector = Icons.Filled.ArrowForward,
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Home,
                contentDescription = "BookAmigo",
                tint = BookAmigoColors.NightNavyPrimary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "BOOKAMIGO",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = BookAmigoColors.NightNavyPrimary,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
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
                            imageVector = Icons.Filled.LocationOn,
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
                    text = "Trusted Home\nServices",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.OnDark,
                )
                Text(
                    text = "Verified professionals at\nyour doorstep.",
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
        if (error != null) {
            BookAmigoErrorBanner(error!!)
        }
        Surface(
            color = BookAmigoColors.WarmBeigeBackground,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, BookAmigoColors.WarmBeigeSurface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                val custSelected = selectedRole == "CUSTOMER"
                Surface(
                    onClick = { selectedRole = "CUSTOMER" },
                    color = if (custSelected) BookAmigoColors.NightNavyPrimary else BookAmigoColors.WarmBeigeBackground,
                    shape = RoundedCornerShape(50),
                    border = if (custSelected) BorderStroke(1.5.dp, BookAmigoColors.GoldenYellowAccent) else null,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = if (custSelected) BookAmigoColors.OnDark else BookAmigoColors.NightNavyPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Customer",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (custSelected) BookAmigoColors.OnDark else BookAmigoColors.NightNavyPrimary,
                            )
                        }
                    }
                }
                val proSelected = selectedRole == "AGENT"
                Surface(
                    onClick = { selectedRole = "AGENT" },
                    color = if (proSelected) BookAmigoColors.NightNavyPrimary else BookAmigoColors.WarmBeigeBackground,
                    shape = RoundedCornerShape(50),
                    border = if (proSelected) BorderStroke(1.5.dp, BookAmigoColors.GoldenYellowAccent) else null,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(modifier = Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Build,
                                contentDescription = null,
                                tint = if (proSelected) BookAmigoColors.OnDark else BookAmigoColors.NightNavyPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Service\nProfessional",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (proSelected) BookAmigoColors.OnDark else BookAmigoColors.NightNavyPrimary,
                            )
                        }
                    }
                }
            }
        }
        AuthInputField(
            value = email,
            onValueChange = { email = it },
            label = "Email Address",
            leadingIcon = Icons.Filled.Email,
            keyboardType = KeyboardType.Email,
        )
        AuthInputField(
            value = password,
            onValueChange = { password = it },
            label = "Password",
            leadingIcon = Icons.Filled.Lock,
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
                            tokenStorage.saveToken(res.data.token)
                            onLoginSuccess(res.data.user)
                        }
                        is ApiResult.Error -> error = res.message
                    }
                    loading = false
                }
            },
        )
        OutlinedButton(
            onClick = { onNavigatePhoneOtp(selectedRole) },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, BookAmigoColors.NightNavyPrimary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoColors.NightNavyPrimary),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PhoneAndroid,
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
        Text(
            text = "Create Account",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = BookAmigoColors.NightNavyPrimary,
        )
        if (error != null) {
            BookAmigoErrorBanner(error!!)
        }
        AuthInputField(
            value = name,
            onValueChange = { name = it },
            label = "Full Name",
            leadingIcon = Icons.Filled.Person,
        )
        AuthRoleSelector(
            selectedRole = selectedRole,
            onSelectRole = { selectedRole = it },
        )
        AuthInputField(
            value = email,
            onValueChange = { email = it },
            label = "Email Address",
            leadingIcon = Icons.Filled.Email,
            keyboardType = KeyboardType.Email,
        )
        AuthInputField(
            value = password,
            onValueChange = { password = it },
            label = "Password (min 8 chars)",
            leadingIcon = Icons.Filled.Lock,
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
                            tokenStorage.saveToken(res.data.token)
                            onRegisterSuccess(res.data.user)
                        }
                        is ApiResult.Error -> error = res.message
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
