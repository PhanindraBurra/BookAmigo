package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.SecureTokenStorage
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.launch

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
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "BookAmigo",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = BookAmigoColors.NightNavyPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text("Trusted Home Services · $platform", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
        if (error != null) {
            BookAmigoErrorBanner(error!!)
            Spacer(Modifier.height(12.dp))
        }
        BookAmigoTextField(value = email, onValueChange = { email = it }, label = "Email")
        Spacer(Modifier.height(12.dp))
        BookAmigoTextField(value = password, onValueChange = { password = it }, label = "Password", isPassword = true)
        Spacer(Modifier.height(20.dp))
        BookAmigoPrimaryButton(
            text = "Sign In",
            loading = loading,
            enabled = email.isNotBlank() && password.isNotBlank(),
            onClick = {
                scope.launch {
                    loading = true
                    error = null
                    when (val res = apiClient.login(email.trim(), password)) {
                        is ApiResult.Success -> {
                            tokenStorage.saveToken(res.data.token)
                            onLoginSuccess(res.data.user)
                        }
                        is ApiResult.Error -> error = "${res.code}: ${res.message}"
                    }
                    loading = false
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        BookAmigoSecondaryButton(text = "Sign in with Mobile OTP", onClick = { onNavigatePhoneOtp("CUSTOMER") })
        Spacer(Modifier.height(8.dp))
        BookAmigoSecondaryButton(text = "Create Account", onClick = onNavigateRegister)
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
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text(
            text = "Create Account",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = BookAmigoColors.NightNavyPrimary,
        )
        Spacer(Modifier.height(16.dp))
        if (error != null) {
            BookAmigoErrorBanner(error!!)
            Spacer(Modifier.height(12.dp))
        }
        BookAmigoTextField(value = name, onValueChange = { name = it }, label = "Full Name")
        Spacer(Modifier.height(12.dp))
        BookAmigoTextField(value = email, onValueChange = { email = it }, label = "Email")
        Spacer(Modifier.height(12.dp))
        BookAmigoTextField(value = password, onValueChange = { password = it }, label = "Password (min 8 chars)", isPassword = true)
        Spacer(Modifier.height(20.dp))
        BookAmigoPrimaryButton(
            text = "Register",
            loading = loading,
            enabled = name.isNotBlank() && email.isNotBlank() && password.length >= 8,
            onClick = {
                scope.launch {
                    loading = true
                    error = null
                    when (val res = apiClient.register(email.trim(), password, name.trim())) {
                        is ApiResult.Success -> {
                            tokenStorage.saveToken(res.data.token)
                            onRegisterSuccess(res.data.user)
                        }
                        is ApiResult.Error -> error = "${res.code}: ${res.message}"
                    }
                    loading = false
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        BookAmigoSecondaryButton(text = "Back to Sign In", onClick = onBackToLogin)
    }
}
