package com.bookamigo.shared.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import bookamigo.shared.generated.resources.Res
import bookamigo.shared.generated.resources.bookamigo_logo
import org.jetbrains.compose.resources.painterResource
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.*
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.AppConfig
import com.bookamigo.shared.platform.createPlatformTokenStorage
import com.bookamigo.shared.platform.createPushNotificationAdapter
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.theme.BookAmigoTheme
import com.bookamigo.shared.ui.components.*
import com.bookamigo.shared.ui.screens.*
import com.bookamigo.shared.ui.screens.PhoneOtpScreen
import com.bookamigo.shared.ui.screens.TermsConsentRequiredException
import com.bookamigo.shared.ui.screens.WelcomeScreen
import kotlinx.coroutines.launch

sealed class Screen {
    data object Welcome : Screen()
    data object Login : Screen()
    data class PhoneOtp(val role: String = "CUSTOMER") : Screen()
    data object Register : Screen()
    data object CustomerHome : Screen()
    data object CustomerAddresses : Screen()
    data class CustomerServices(val categoryId: String, val categoryName: String) : Screen()
    data class CustomerProfessionals(val service: ServiceDto) : Screen()
    data class CustomerProfessionalDetail(val service: ServiceDto, val agentId: String) : Screen()
    data class CustomerBook(val service: ServiceDto, val agentId: String? = null) : Screen()
    data class CustomerBookAddress(
        val service: ServiceDto,
        val durationMins: Int,
        val couponCode: String?,
        val discountPaise: Int,
        val agentId: String? = null,
    ) : Screen()
    data class CustomerBookSummary(
        val service: ServiceDto,
        val durationMins: Int,
        val couponCode: String?,
        val discountPaise: Int,
        val address: AddressDto,
        val agentId: String? = null,
    ) : Screen()
    data object CustomerBookings : Screen()
    data class CustomerTracking(val bookingId: String) : Screen()
    data object AgentDashboard : Screen()
    data object AgentJobs : Screen()
    data object Notifications : Screen()
    data object Wallet : Screen()
    data object Favorites : Screen()
    data class BookingChat(val bookingId: String) : Screen()
    data object Profile : Screen()
    data object LegacyProfile : Screen()
    data object Support : Screen()
    data object PayoutMethods : Screen()
}

@Composable
fun BookAmigoApp(
    platform: String,
    apiBaseUrl: String = "https://bndavxvdlrmfumiywbcs.supabase.co/functions/v1/auth",
    marketplaceBaseUrl: String? = null,
) {
    BookAmigoTheme {
        val scope = rememberCoroutineScope()
        val tokenStorage = remember { createPlatformTokenStorage() }
        val apiClient = remember(apiBaseUrl, marketplaceBaseUrl) {
            BookAmigoApiClient(
                config = AppConfig(apiBaseUrl = apiBaseUrl, marketplaceBaseUrl = marketplaceBaseUrl),
                tokenStorage = tokenStorage,
            )
        }

        val backStack = remember { mutableStateListOf<Screen>(Screen.Login) }
        val screen = backStack.lastOrNull() ?: Screen.Login
        fun navigateTo(target: Screen) {
            if (backStack.lastOrNull() != target) backStack.add(target)
        }
        fun navigateBack() {
            if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        }
        fun replaceRoot(target: Screen) {
            backStack.clear()
            backStack.add(target)
        }
        var customerHomeBackHandler by remember { mutableStateOf<(() -> Boolean)?>(null) }
        val currentScreen by rememberUpdatedState(screen)
        val currentCustomerHomeBackHandler by rememberUpdatedState(customerHomeBackHandler)
        DisposableEffect(Unit) {
            com.bookamigo.shared.platform.registerBackHandler {
                if (currentScreen == Screen.CustomerHome && currentCustomerHomeBackHandler?.invoke() == true) {
                    true
                } else if (backStack.size > 1) {
                    navigateBack()
                    true
                } else {
                    false
                }
            }
            onDispose {
                com.bookamigo.shared.platform.registerBackHandler(null)
            }
        }
        var currentUser by remember { mutableStateOf<AuthUser?>(null) }
        var loading by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        var sessionReady by remember { mutableStateOf(false) }

        val pushAdapter = remember { createPushNotificationAdapter() }
        fun registerDevicePushToken() {
            scope.launch {
                runCatching {
                    if (pushAdapter.isConfigured()) {
                        pushAdapter.requestPermission()
                        val fcmToken = pushAdapter.getFcmToken()
                        if (!fcmToken.isNullOrBlank()) {
                            apiClient.registerDeviceToken(fcmToken, platform.lowercase())
                        }
                    }
                }
            }
        }

        LaunchedEffect(apiClient) {
            when (val restored = apiClient.restoreSession()) {
                is ApiResult.Success -> {
                    val resolvedUser = when (val me = apiClient.getMe()) {
                        is ApiResult.Success -> {
                            apiClient.updateStoredUser(me.data.user)
                            me.data.user
                        }
                        is ApiResult.Error -> restored.data.user
                    }
                    if (resolvedUser != null) {
                        currentUser = resolvedUser
                        registerDevicePushToken()
                        replaceRoot(if (resolvedUser.role == UserRole.AGENT) Screen.AgentDashboard else Screen.CustomerHome)
                    }
                }
                is ApiResult.Error -> Unit
            }
            sessionReady = true
        }

        val isAuthenticated = currentUser != null &&
            screen != Screen.Welcome &&
            screen != Screen.Login &&
            screen != Screen.Register &&
            screen !is Screen.PhoneOtp

        if (!sessionReady) {
            Box(
                modifier = Modifier.fillMaxSize().background(BookAmigoColors.WarmBeigeBackground),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Image(
                        painter = painterResource(Res.drawable.bookamigo_logo),
                        contentDescription = "BookAmigo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(190.dp).clip(RoundedCornerShape(24.dp)),
                    )
                    CircularProgressIndicator(color = BookAmigoColors.GoldenYellowAccent)
                }
            }
        } else Scaffold(
            containerColor = BookAmigoColors.WarmBeigeBackground,
            topBar = {
                if (isAuthenticated && screen != Screen.CustomerHome && screen != Screen.CustomerBookings && screen != Screen.Notifications && screen != Screen.Profile) {
                    val customerPrimary = false
                    val title = when (screen) {
                        Screen.CustomerBookings -> "Bookings"
                        Screen.Notifications -> "Alerts"
                        Screen.Profile -> "Profile"
                        else -> if (currentUser?.role == UserRole.AGENT) "Professional" else "BookAmigo"
                    }
                    BookAmigoCompactTopBar(title = title, showBack = !customerPrimary && backStack.size > 1, onBack = { navigateBack() })
                }
            },
            bottomBar = {
                if (isAuthenticated) {
                    val isAgent = currentUser?.role == UserRole.AGENT
                    if (!isAgent) NavigationBar(
                        containerColor = BookAmigoColors.NightNavyPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).heightIn(min = 68.dp).clip(RoundedCornerShape(24.dp)),
                    ) {
                        val customerNavColors = NavigationBarItemDefaults.colors(selectedIconColor = BookAmigoColors.GoldenYellowAccent, selectedTextColor = BookAmigoColors.GoldenYellowAccent, unselectedIconColor = BookAmigoColors.WarmBeigeSurface, unselectedTextColor = BookAmigoColors.WarmBeigeSurface, indicatorColor = BookAmigoColors.NightNavyPrimary)
                        NavigationBarItem(selected = screen == Screen.CustomerHome, onClick = { replaceRoot(Screen.CustomerHome) }, label = { Text("Home") }, icon = { Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) { Icon(Icons.Default.Home, contentDescription = "Home"); if (screen == Screen.CustomerHome) Box(Modifier.width(16.dp).height(2.dp).background(BookAmigoColors.GoldenYellowAccent)) } }, colors = customerNavColors)
                        NavigationBarItem(selected = screen == Screen.CustomerBookings, onClick = { navigateTo(Screen.CustomerBookings) }, label = { Text("Bookings") }, icon = { Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) { Icon(Icons.Default.CalendarMonth, contentDescription = "Bookings"); if (screen == Screen.CustomerBookings) Box(Modifier.width(16.dp).height(2.dp).background(BookAmigoColors.GoldenYellowAccent)) } }, colors = customerNavColors)
                        NavigationBarItem(selected = screen == Screen.Notifications, onClick = { navigateTo(Screen.Notifications) }, label = { Text("Alerts") }, icon = { Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) { Icon(Icons.Default.NotificationsNone, contentDescription = "Alerts"); if (screen == Screen.Notifications) Box(Modifier.width(16.dp).height(2.dp).background(BookAmigoColors.GoldenYellowAccent)) } }, colors = customerNavColors)
                        NavigationBarItem(selected = screen == Screen.Profile, onClick = { navigateTo(Screen.Profile) }, label = { Text("Profile") }, icon = { Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) { Icon(Icons.Default.Person, contentDescription = "Profile"); if (screen == Screen.Profile) Box(Modifier.width(16.dp).height(2.dp).background(BookAmigoColors.GoldenYellowAccent)) } }, colors = customerNavColors)
                    } else NavigationBar(containerColor = BookAmigoColors.WarmBeigeSurface) {
                        NavigationBarItem(
                            selected = screen == Screen.CustomerHome || screen == Screen.AgentDashboard,
                            onClick = { replaceRoot(if (isAgent) Screen.AgentDashboard else Screen.CustomerHome) },
                            label = { Text(if (isAgent) "Dashboard" else "Home") },
                            icon = { Text(if (isAgent) "▣" else "⌂") },
                        )
                        NavigationBarItem(
                            selected = screen == Screen.CustomerBookings || screen == Screen.AgentJobs,
                            onClick = { navigateTo(if (isAgent) Screen.AgentJobs else Screen.CustomerBookings) },
                            label = { Text(if (isAgent) "Jobs" else "Bookings") },
                            icon = { Text(if (isAgent) "✓" else "▤") },
                        )
                        NavigationBarItem(
                            selected = screen == Screen.Profile,
                            onClick = { navigateTo(Screen.Profile) },
                            label = { Text("Profile") },
                            icon = { Text("◉") },
                        )
                        if (!isAgent) NavigationBarItem(
                            selected = screen == Screen.Favorites,
                            onClick = { navigateTo(Screen.Favorites) },
                            label = { Text("Saved") },
                            icon = { Text("♡") },
                        )
                        NavigationBarItem(selected = screen == Screen.Support, onClick = { navigateTo(Screen.Support) }, label = { Text("Support") }, icon = { Text("?") })
                        if (isAgent) NavigationBarItem(selected = screen == Screen.PayoutMethods, onClick = { navigateTo(Screen.PayoutMethods) }, label = { Text("Payout") }, icon = {})
                    }
                }
            },
        ) { innerPadding ->
            // Auth screens own their safe-area and scroll viewport. Applying the authenticated
            // shell padding here was reserving a second top/bottom region and clipping auth content.
            val contentModifier = if (isAuthenticated) {
                Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 20.dp)
            } else {
                Modifier.fillMaxSize()
            }
            Box(modifier = contentModifier) {
                when (val active = screen) {
                    Screen.Welcome -> WelcomeScreen(
                        onGetStarted = { navigateTo(Screen.Register) },
                        onLogin = { navigateTo(Screen.Login) },
                    )

                    Screen.Login -> LoginScreen(
                        platform = platform,
                        apiClient = apiClient,
                        tokenStorage = tokenStorage,
                        onLoginSuccess = { user ->
                            currentUser = user
                            registerDevicePushToken()
                            replaceRoot(if (user.role == UserRole.AGENT) Screen.AgentDashboard else Screen.CustomerHome)
                        },
                        onNavigateRegister = { navigateTo(Screen.Register) },
                        onNavigatePhoneOtp = { role -> navigateTo(Screen.PhoneOtp(role)) },
                    )

                    is Screen.PhoneOtp -> PhoneOtpScreen(
                        role = active.role,
                        onVerifiedIdToken = { idToken, role ->
                            when (val res = apiClient.verifyOtp(idToken, role)) {
                                is com.bookamigo.shared.network.ApiResult.Success -> {
                                    if (res.data.requiresTermsConsent) {
                                        Result.failure(TermsConsentRequiredException(idToken, role))
                                    } else {
                                        val user = res.data.user
                                        if (user != null && res.data.token.isNotBlank()) {
                                            currentUser = user
                                            registerDevicePushToken()
                                            replaceRoot(
                                                if (user.role == UserRole.AGENT) {
                                                    Screen.AgentDashboard
                                                } else {
                                                    Screen.CustomerHome
                                                }
                                            )
                                            Result.success(Unit)
                                        } else {
                                            Result.failure(Exception("Unable to complete OTP sign-in."))
                                        }
                                    }
                                }
                                is com.bookamigo.shared.network.ApiResult.Error -> {
                                    Result.failure(Exception(res.message))
                                }
                            }
                        },
                        onCompleteConsent = { idToken, role, marketingConsent ->
                            when (
                                val res = apiClient.verifyOtp(
                                    idToken = idToken,
                                    role = role,
                                    termsAccepted = true,
                                    termsVersion = BOOKAMIGO_LEGAL_VERSION,
                                    marketingConsent = marketingConsent,
                                )
                            ) {
                                is com.bookamigo.shared.network.ApiResult.Success -> {
                                    val user = res.data.user
                                    if (user != null && res.data.token.isNotBlank()) {
                                        currentUser = user
                                        registerDevicePushToken()
                                        replaceRoot(
                                            if (user.role == UserRole.AGENT) {
                                                Screen.AgentDashboard
                                            } else {
                                                Screen.CustomerHome
                                            }
                                        )
                                        Result.success(Unit)
                                    } else {
                                        Result.failure(Exception("Unable to complete account creation."))
                                    }
                                }
                                is com.bookamigo.shared.network.ApiResult.Error -> {
                                    Result.failure(Exception(res.message))
                                }
                            }
                        },
                        onFallbackEmailLogin = { navigateBack() },
                    )

                    Screen.Register -> RegisterScreen(
                        apiClient = apiClient,
                        tokenStorage = tokenStorage,
                        onRegisterSuccess = { user ->
                            currentUser = user
                            registerDevicePushToken()
                            replaceRoot(Screen.CustomerHome)
                        },
                        onBackToLogin = { navigateBack() },
                    )

                    Screen.CustomerHome -> CustomerHomeScreen(
                        userName = currentUser?.name,
                        apiClient = apiClient,
                        onSelectCategory = { cat -> navigateTo(Screen.CustomerServices(cat.id, cat.name)) },
                        onOpenNotifications = { navigateTo(Screen.Notifications) },
                        onOpenProfile = { navigateTo(Screen.CustomerAddresses) },
                        onOpenLocation = { navigateTo(Screen.CustomerAddresses) },
                        onBackHandlerChanged = { customerHomeBackHandler = it },
                    )

                    Screen.CustomerAddresses -> CustomerAddressSelectorScreen(apiClient = apiClient)

                    is Screen.CustomerServices -> CustomerServicesScreen(
                        categoryId = active.categoryId,
                        categoryName = active.categoryName,
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onSelectAddress = { navigateTo(Screen.CustomerAddresses) },
                        onSelectService = { svc -> navigateTo(Screen.CustomerBook(svc)) },
                    )

                    is Screen.CustomerProfessionals -> CustomerProfessionalsScreen(
                        service = active.service,
                        apiClient = apiClient,
                        onSelectProfessional = { agentId -> navigateTo(Screen.CustomerProfessionalDetail(active.service, agentId)) },
                    )

                    is Screen.CustomerProfessionalDetail -> CustomerProfessionalDetailScreen(
                        service = active.service,
                        agentId = active.agentId,
                        apiClient = apiClient,
                        onBook = { navigateTo(Screen.CustomerBook(active.service, active.agentId)) },
                    )

                    is Screen.CustomerBook -> CustomerBookScreen(
                        service = active.service,
                        apiClient = apiClient,
                        initialAgentId = active.agentId,
                        onNextAddress = { durationMins, couponCode, discountPaise ->
                            navigateTo(
                                Screen.CustomerBookAddress(
                                    service = active.service,
                                    durationMins = durationMins,
                                    couponCode = couponCode,
                                    discountPaise = discountPaise,
                                    agentId = active.agentId,
                                )
                            )
                        },
                        onBack = { navigateBack() },
                    )

                    is Screen.CustomerBookAddress -> CustomerBookAddressScreen(
                        service = active.service,
                        durationMins = active.durationMins,
                        discountPaise = active.discountPaise,
                        apiClient = apiClient,
                        onNextSummary = { address ->
                            navigateTo(
                                Screen.CustomerBookSummary(
                                    service = active.service,
                                    durationMins = active.durationMins,
                                    couponCode = active.couponCode,
                                    discountPaise = active.discountPaise,
                                    address = address,
                                    agentId = active.agentId,
                                )
                            )
                        },
                        onBack = { navigateBack() },
                    )

                    is Screen.CustomerBookSummary -> CustomerBookSummaryScreen(
                        service = active.service,
                        durationMins = active.durationMins,
                        couponCode = active.couponCode,
                        discountPaise = active.discountPaise,
                        address = active.address,
                        apiClient = apiClient,
                        initialAgentId = active.agentId,
                        onBrowseProfessionals = { navigateTo(Screen.CustomerProfessionals(active.service)) },
                        onBookingCreated = { bookingId ->
                            backStack.clear()
                            backStack.add(Screen.CustomerHome)
                            backStack.add(Screen.CustomerTracking(bookingId))
                        },
                        onBack = { navigateBack() },
                    )

                    Screen.CustomerBookings -> CustomerBookingsScreen(
                        apiClient = apiClient,
                        onTrackBooking = { id -> navigateTo(Screen.CustomerTracking(id)) },
                        onBookService = { replaceRoot(Screen.CustomerHome) },
                        onSessionExpired = { currentUser = null; replaceRoot(Screen.Login) },
                    )

                    is Screen.CustomerTracking -> CustomerTrackingScreen(
                        bookingId = active.bookingId,
                        apiClient = apiClient,
                        currentUser = currentUser,
                        onOpenChat = { id -> navigateTo(Screen.BookingChat(id)) },
                    )

                    Screen.AgentDashboard -> AgentDashboardScreen(
                        agentStatus = currentUser?.agentStatus,
                        apiClient = apiClient,
                    )

                    Screen.AgentJobs -> AgentJobsScreen(
                        apiClient = apiClient,
                        onOpenChat = { id -> navigateTo(Screen.BookingChat(id)) },
                    )

                    Screen.Notifications -> NotificationsScreen(apiClient = apiClient)

                    Screen.Wallet -> WalletScreen(apiClient = apiClient)

                    Screen.Favorites -> FavoritesScreen(apiClient = apiClient)

                    is Screen.BookingChat -> BookingChatScreen(
                        bookingId = active.bookingId,
                        apiClient = apiClient,
                    )

                    Screen.Profile -> CustomerProfileScreen(
                        user = currentUser,
                        apiClient = apiClient,
                        onOpenBookings = { navigateTo(Screen.CustomerBookings) },
                        onOpenAlerts = { navigateTo(Screen.Notifications) },
                        onOpenWallet = { navigateTo(Screen.Wallet) },
                        onOpenSupport = { navigateTo(Screen.Support) },
                        onUserUpdated = { updated -> currentUser = updated },
                        onLogout = { currentUser = null; replaceRoot(Screen.Login) },
                    )

                    Screen.LegacyProfile -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        BookAmigoSectionHeader(
                            title = "Your account",
                            subtitle = "Manage your details, bookings and support in one place",
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BookAmigoAccountShortcut("▣", "Bookings", { navigateTo(Screen.CustomerBookings) }, Modifier.weight(1f))
                            BookAmigoAccountShortcut("♡", "Saved", { navigateTo(Screen.Favorites) }, Modifier.weight(1f))
                            BookAmigoAccountShortcut("₹", "Wallet", { navigateTo(Screen.Wallet) }, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BookAmigoAccountShortcut("?", "Support", { navigateTo(Screen.Support) }, Modifier.weight(1f))
                            BookAmigoAccountShortcut("◉", "Alerts", { navigateTo(Screen.Notifications) }, Modifier.weight(1f))
                        }
                        if (errorMessage != null) BookAmigoErrorBanner(errorMessage!!)
                        var editName by remember(currentUser?.id) { mutableStateOf(currentUser?.name ?: "") }
                        var editPhone by remember(currentUser?.id) { mutableStateOf("") }
                        var profileStatus by remember { mutableStateOf<String?>(null) }
                        var confirmDeleteAccount by remember { mutableStateOf(false) }
                        var confirmLogout by remember { mutableStateOf(false) }
                        var loggingOut by remember { mutableStateOf(false) }
                        BookAmigoCard {
                            Text(currentUser?.name ?: "Your account", fontWeight = FontWeight.Bold)
                            Text("Customer account", color = BookAmigoColors.NightNavySecondary, style = MaterialTheme.typography.bodySmall)
                            com.bookamigo.shared.ui.components.BookAmigoTextField(
                                value = editName,
                                onValueChange = { editName = it },
                                label = "Full Name",
                            )
                            Text("Email: ${currentUser?.email.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                            BookAmigoPrimaryButton(
                                text = "Save Profile",
                                onClick = {
                                    scope.launch {
                                        when (val res = apiClient.updateProfile(editName.trim(), "")) {
                                            is ApiResult.Success -> profileStatus = "Profile saved"
                                            is ApiResult.Error -> profileStatus = res.message
                                        }
                                    }
                                },
                            )
                            profileStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            Text("Support & payment help", fontWeight = FontWeight.SemiBold)
                            Text("For payment failures, include your booking number. BookAmigo support will verify the payment state before any retry or refund action.", style = MaterialTheme.typography.bodySmall)
                            Text("Privacy and legal terms are available in the approved web legal pages.", style = MaterialTheme.typography.bodySmall)
                            BookAmigoSecondaryButton(
                                text = if (confirmDeleteAccount) "Confirm permanent deletion" else "Delete account",
                                onClick = {
                                    if (!confirmDeleteAccount) confirmDeleteAccount = true
                                    else scope.launch {
                                        when (val result = apiClient.deleteAccount()) {
                                            is ApiResult.Success -> {
                                                apiClient.logout()
                                                currentUser = null
                                                replaceRoot(Screen.Login)
                                            }
                                            is ApiResult.Error -> profileStatus = result.message
                                        }
                                        confirmDeleteAccount = false
                                    }
                                },
                            )
                            if (confirmDeleteAccount) Text("This permanently removes your account after active bookings are resolved.", style = MaterialTheme.typography.labelSmall)
                            BookAmigoSecondaryButton(text = "Open support & payment help", onClick = { navigateTo(Screen.Support) })
                        }
                        var savedAddresses by remember { mutableStateOf<List<com.bookamigo.shared.model.AddressDto>>(emptyList()) }
                        var confirmDeleteId by remember { mutableStateOf<String?>(null) }
                        LaunchedEffect(Unit) {
                            when (val res = apiClient.getAddresses()) {
                                is ApiResult.Success -> savedAddresses = res.data.addresses
                                is ApiResult.Error -> Unit
                            }
                        }
                        if (savedAddresses.isNotEmpty()) {
                            BookAmigoCard {
                                Text("Saved Addresses", fontWeight = FontWeight.Bold)
                                savedAddresses.forEach { addr ->
                                    var editing by remember(addr.id) { mutableStateOf(false) }
                                    var editLabel by remember(addr.id) { mutableStateOf(addr.label) }
                                    var editLine1 by remember(addr.id) { mutableStateOf(addr.line1) }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("${addr.label}: ${addr.line1}", modifier = Modifier.weight(1f))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            BookAmigoSecondaryButton(
                                                text = if (editing) "Cancel" else "Edit",
                                                onClick = { editing = !editing },
                                            )
                                            BookAmigoSecondaryButton(
                                                text = if (confirmDeleteId == addr.id) "Confirm Delete" else "Delete",
                                                onClick = {
                                                    if (confirmDeleteId == addr.id) {
                                                        scope.launch {
                                                            when (apiClient.deleteAddress(addr.id)) {
                                                                is ApiResult.Success -> {
                                                                    savedAddresses = savedAddresses.filterNot { it.id == addr.id }
                                                                    confirmDeleteId = null
                                                                }
                                                                is ApiResult.Error -> confirmDeleteId = null
                                                            }
                                                        }
                                                    } else {
                                                        confirmDeleteId = addr.id
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    if (editing) {
                                        com.bookamigo.shared.ui.components.BookAmigoTextField(
                                            value = editLabel,
                                            onValueChange = { editLabel = it },
                                            label = "Label",
                                        )
                                        com.bookamigo.shared.ui.components.BookAmigoTextField(
                                            value = editLine1,
                                            onValueChange = { editLine1 = it },
                                            label = "Address Line 1",
                                        )
                                        BookAmigoPrimaryButton(
                                            text = "Save Address",
                                            onClick = {
                                                scope.launch {
                                                    when (apiClient.updateAddress(addr.id, editLabel.trim(), editLine1.trim(), addr.city, addr.pincode)) {
                                                        is ApiResult.Success -> {
                                                            savedAddresses = savedAddresses.map {
                                                                if (it.id == addr.id) it.copy(label = editLabel.trim(), line1 = editLine1.trim()) else it
                                                            }
                                                            editing = false
                                                        }
                                                        is ApiResult.Error -> Unit
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookAmigoSecondaryButton(
                                text = "Wallet",
                                modifier = Modifier.weight(1f),
                                onClick = { navigateTo(Screen.Wallet) },
                            )
                            BookAmigoSecondaryButton(
                                text = "Notifications",
                                modifier = Modifier.weight(1f),
                                onClick = { navigateTo(Screen.Notifications) },
                            )
                        }
                        val nextRole = if (currentUser?.role == UserRole.AGENT) UserRole.CUSTOMER else UserRole.AGENT
                        BookAmigoPrimaryButton(
                            text = "Switch to ${if (nextRole == UserRole.AGENT) "Professional" else "Customer"} Mode",
                            loading = loading,
                            onClick = {
                                scope.launch {
                                    loading = true
                                    errorMessage = null
                                    when (val res = apiClient.switchRole(nextRole)) {
                                        is ApiResult.Success -> {
                                            val updatedUser = currentUser?.copy(role = res.data.role)
                                            if (updatedUser != null) apiClient.persistAuth(AuthResponse(res.data.token, updatedUser))
                                            currentUser = updatedUser
                                            replaceRoot(if (res.data.role == UserRole.AGENT) Screen.AgentDashboard else Screen.CustomerHome)
                                        }
                                        is ApiResult.Error -> errorMessage = "${res.code}: ${res.message}"
                                    }
                                    loading = false
                                }
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { if (!loggingOut) confirmLogout = true },
                            enabled = !loggingOut,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoColors.ErrorRed),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BookAmigoColors.ErrorRed),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Default.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (loggingOut) "Logging out…" else "Log out")
                        }
                        if (confirmLogout) AlertDialog(
                            onDismissRequest = { if (!loggingOut) confirmLogout = false },
                            title = { Text("Log out of BookAmigo?") },
                            text = { Text("You will need to sign in again to access your account and bookings.") },
                            dismissButton = { TextButton(onClick = { confirmLogout = false }, enabled = !loggingOut) { Text("Cancel") } },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        if (!loggingOut) scope.launch {
                                            loggingOut = true
                                            apiClient.logout()
                                            currentUser = null
                                            confirmLogout = false
                                            replaceRoot(Screen.Login)
                                        }
                                    },
                                    enabled = !loggingOut,
                                ) { Text("Log out", color = BookAmigoColors.ErrorRed) }
                            },
                        )
                    }

                    Screen.Support -> SupportScreen(apiClient)
                    Screen.PayoutMethods -> AgentPayoutMethodScreen(apiClient)
                }
            }
        }
    }
}
