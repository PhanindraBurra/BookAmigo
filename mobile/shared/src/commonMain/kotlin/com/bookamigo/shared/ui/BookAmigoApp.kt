package com.bookamigo.shared.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.AgentRegistrationSubmission
import com.bookamigo.shared.model.*
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.AppConfig
import com.bookamigo.shared.platform.NotificationDeepLinkBus
import com.bookamigo.shared.platform.PlatformIntroVideoOverlay
import com.bookamigo.shared.platform.createPlatformTokenStorage
import com.bookamigo.shared.platform.createPushNotificationAdapter
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.theme.BookAmigoTheme
import com.bookamigo.shared.ui.components.*
import com.bookamigo.shared.ui.screens.*
import com.bookamigo.shared.ui.screens.AgentForgotPasswordScreen
import com.bookamigo.shared.ui.screens.AgentLegalAcceptanceScreen
import com.bookamigo.shared.ui.screens.AgentLoginScreen
import com.bookamigo.shared.ui.screens.AgentMobileOtpScreen
import com.bookamigo.shared.ui.screens.AgentProfileOnboardingScreen
import com.bookamigo.shared.ui.screens.AgentRegistrationScreen
import com.bookamigo.shared.ui.screens.AgentServiceConfigScreen
import com.bookamigo.shared.ui.screens.AgentVerificationPendingScreen
import com.bookamigo.shared.ui.screens.PhoneOtpScreen
import com.bookamigo.shared.ui.screens.WelcomeScreen
import com.bookamigo.shared.ui.screens.isSessionFailureCode
import kotlinx.coroutines.launch

sealed class Screen {
    data object Welcome : Screen()
    data object AgentLogin : Screen()
    data object AgentRegister : Screen()
    data class AgentMobileOtp(
        val e164Phone: String,
        val registration: AgentRegistrationSubmission? = null,
    ) : Screen()
    data object AgentLegalAcceptance : Screen()
    data object AgentProfileOnboarding : Screen()
    data object AgentServiceConfig : Screen()
    data class AgentVerificationPending(val status: String = "PENDING") : Screen()
    data class AgentForgotPassword(val initialPhoneDigits: String = "") : Screen()
    data object Login : Screen()
    data class PhoneOtp(val role: String = "CUSTOMER") : Screen()
    data object Register : Screen()
    data object CustomerHome : Screen()
    data object CustomerAddresses : Screen()
    data class CustomerServices(val categoryId: String, val categoryName: String) : Screen()
    data class CustomerChooseBestAgent(val categoryId: String, val categoryName: String) : Screen()
    data class CustomerProfessionals(val service: ServiceDto) : Screen()
    data class CustomerProfessionalDetail(val service: ServiceDto, val agentId: String) : Screen()
    data class CustomerBook(
        val service: ServiceDto,
        val agentId: String? = null,
        val initialSpec: BookingServiceSpec = BookingServiceSpec(),
    ) : Screen()
    data class CustomerBookAddress(
        val service: ServiceDto,
        val durationMins: Int,
        val couponCode: String?,
        val discountPaise: Int,
        val agentId: String? = null,
        val spec: BookingServiceSpec = BookingServiceSpec(),
    ) : Screen()
    data class CustomerBookSummary(
        val service: ServiceDto,
        val durationMins: Int,
        val couponCode: String?,
        val discountPaise: Int,
        val address: AddressDto,
        val agentId: String? = null,
        val spec: BookingServiceSpec = BookingServiceSpec(),
    ) : Screen()
    data object CustomerBookings : Screen()
    data class CustomerTracking(val bookingId: String) : Screen()
    data object CustomerBucket : Screen()
    data object CustomerBucketCheckout : Screen()
    data object AgentDashboard : Screen()
    data object AgentJobs : Screen()
    data class AgentJobDetails(val bookingId: String) : Screen()
    data class AgentActiveJob(val bookingId: String) : Screen()
    data class AgentCustomerLocation(val bookingId: String) : Screen()
    data object AgentServiceSettings : Screen()
    data object AgentAvailability : Screen()
    data object AgentEarnings : Screen()
    data object AgentRewards : Screen()
    data object AgentReviews : Screen()
    data class AgentAdditionalWork(val bookingId: String? = null) : Screen()
    data object AgentPaymentSupport : Screen()
    data object AgentProfileSettings : Screen()
    data object Notifications : Screen()
    data object Wallet : Screen()
    data object Favorites : Screen()
    data class BookingChat(val bookingId: String) : Screen()
    data object Profile : Screen()
    data object LegacyProfile : Screen()
    data object Support : Screen()
    data object PayoutMethods : Screen()
}

internal fun resolveAgentPostAuthScreen(onboarding: AgentOnboardingStateDto?): Screen {
    if (onboarding == null) return Screen.AgentLegalAcceptance
    return when (onboarding.currentStage) {
        "LEGAL_ACCEPTANCE" -> Screen.AgentLegalAcceptance
        "PROFILE_COMPLETION" -> Screen.AgentProfileOnboarding
        "SERVICE_CONFIGURATION" -> Screen.AgentServiceConfig
        "DASHBOARD" -> if (onboarding.canAccessDashboard) {
            Screen.AgentDashboard
        } else {
            Screen.AgentVerificationPending(
                if (onboarding.verificationStatus == "APPROVED") "PENDING" else onboarding.verificationStatus
            )
        }
        "REJECTED" -> Screen.AgentVerificationPending("REJECTED")
        "IDENTITY_VERIFICATION_PENDING" -> Screen.AgentVerificationPending(onboarding.verificationStatus)
        else -> Screen.AgentLegalAcceptance
    }
}

@Composable
fun BookAmigoApp(
    platform: String,
    apiBaseUrl: String = "https://bndavxvdlrmfumiywbcs.supabase.co/functions/v1/auth",
    marketplaceBaseUrl: String? = null,
    introVideoUri: String? = null,
) {
    BookAmigoTheme {
        var showIntroVideo by rememberSaveable(introVideoUri) {
            mutableStateOf(!introVideoUri.isNullOrBlank())
        }
        Box(modifier = Modifier.fillMaxSize()) {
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
        var agentOnboardingState by remember { mutableStateOf<AgentOnboardingStateDto?>(null) }
        var agentDashboardCounts by remember { mutableStateOf(AgentDashboardCountsDto()) }
        var selectedRequestsTab by remember { mutableStateOf("NEW") }
        var focusRequestBookingId by remember { mutableStateOf<String?>(null) }
        var agentRefreshSignal by remember { mutableStateOf(0) }
        var loading by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        var sessionReady by remember { mutableStateOf(false) }
        var pendingCustomerConsent by remember { mutableStateOf<Pair<String, String>?>(null) }
        val customerBrowseState = rememberCustomerBrowseState()
        var bucketState by remember { mutableStateOf(BucketStateDto()) }
        var bucketLoading by remember { mutableStateOf(false) }
        var bucketError by remember { mutableStateOf<String?>(null) }
        var addingBucketServiceId by remember { mutableStateOf<String?>(null) }
        var addedBucketPopupLabel by remember { mutableStateOf<String?>(null) }

        fun refreshBucket() {
            scope.launch {
                bucketLoading = true
                when (val res = apiClient.getCustomerBucket()) {
                    is ApiResult.Success -> {
                        bucketState = res.data
                        bucketError = null
                    }
                    is ApiResult.Error -> bucketError = res.message
                }
                bucketLoading = false
            }
        }

        fun addServiceToBucket(
            service: ServiceDto,
            subcategoryKey: String,
            subcategoryLabel: String,
            quantity: Int,
            spec: BookingServiceSpec,
        ) {
            if (addingBucketServiceId != null) return
            scope.launch {
                addingBucketServiceId = service.id
                bucketError = null
                when (
                    val res = apiClient.addToCustomerBucket(
                        AddBucketItemRequest(
                            serviceId = service.id,
                            subcategoryKey = subcategoryKey,
                            subcategoryLabel = subcategoryLabel,
                            quantity = quantity.coerceIn(1, 20),
                            spec = spec,
                        ),
                    )
                ) {
                    is ApiResult.Success -> {
                        bucketState = res.data
                        val label = if (quantity > 1) "$subcategoryLabel ($quantity×)" else subcategoryLabel
                        addedBucketPopupLabel = label
                    }
                    is ApiResult.Error -> {
                        bucketError = res.message
                    }
                }
                addingBucketServiceId = null
            }
        }

        fun openAgentRequests(tab: String = "NEW", focusBookingId: String? = null) {
            selectedRequestsTab = tab
            focusRequestBookingId = focusBookingId
            navigateTo(Screen.AgentJobs)
        }

        fun signOutAgentToLogin() {
            scope.launch {
                apiClient.logout()
                currentUser = null
                agentOnboardingState = null
                agentDashboardCounts = AgentDashboardCountsDto()
                customerBrowseState.clearSessionCaches()
                bucketState = BucketStateDto()
                replaceRoot(Screen.Login)
            }
        }

        LaunchedEffect(currentUser?.id, currentUser?.role) {
            val user = currentUser ?: return@LaunchedEffect
            if (user.role == UserRole.CUSTOMER) {
                refreshBucket()
            } else {
                bucketState = BucketStateDto()
            }
            runCatching {
                val push = createPushNotificationAdapter()
                if (push.isConfigured()) {
                    push.requestPermission()
                    val token = push.getFcmToken()
                    if (!token.isNullOrBlank()) {
                        apiClient.registerDeviceToken(token = token, platform = platform)
                    }
                }
            }
        }

        val pendingDeepLink by NotificationDeepLinkBus.pendingTarget.collectAsState()
        LaunchedEffect(pendingDeepLink, currentUser?.id, sessionReady) {
            val target = pendingDeepLink ?: return@LaunchedEffect
            val user = currentUser ?: return@LaunchedEffect
            if (!sessionReady) return@LaunchedEffect

            if (target.openScreen == "BOOKING_CHAT" && !target.bookingId.isNullOrBlank()) {
                navigateTo(Screen.BookingChat(target.bookingId))
                NotificationDeepLinkBus.clear()
            } else if (user.role == UserRole.CUSTOMER && target.openScreen == "CUSTOMER_BOOKINGS") {
                replaceRoot(Screen.CustomerBookings)
                NotificationDeepLinkBus.clear()
            } else if (user.role == UserRole.AGENT && (agentOnboardingState?.canAccessDashboard == true || user.agentStatus == "APPROVED")) {
                agentRefreshSignal += 1
                when {
                    target.openScreen == "AGENT_PAYMENT_SUPPORT" -> navigateTo(Screen.AgentPaymentSupport)
                    target.openScreen == "AGENT_PROFILE_SETTINGS" -> navigateTo(Screen.AgentProfileSettings)
                    target.openScreen == "AGENT_EARNINGS" -> navigateTo(Screen.AgentEarnings)
                    target.openScreen == "AGENT_REWARDS" -> navigateTo(Screen.AgentRewards)
                    target.openScreen == "AGENT_ADDITIONAL_WORK" -> navigateTo(Screen.AgentAdditionalWork(target.bookingId))
                    target.openScreen == "AGENT_CUSTOMER_LOCATION" && !target.bookingId.isNullOrBlank() ->
                        navigateTo(Screen.AgentCustomerLocation(target.bookingId))
                    target.openScreen == "AGENT_ACTIVE_JOB" && !target.bookingId.isNullOrBlank() ->
                        navigateTo(Screen.AgentActiveJob(target.bookingId))
                    target.openScreen == "AGENT_JOB_DETAILS" && !target.bookingId.isNullOrBlank() ->
                        navigateTo(Screen.AgentJobDetails(target.bookingId))
                    target.openScreen == "AGENT_JOB_REQUESTS" || !target.bookingId.isNullOrBlank() -> {
                        openAgentRequests(tab = "NEW", focusBookingId = target.bookingId)
                    }
                    else -> replaceRoot(Screen.AgentDashboard)
                }
                NotificationDeepLinkBus.clear()
            }
        }

        LaunchedEffect(apiClient) {
            when (val restored = apiClient.restoreSession()) {
                is ApiResult.Success -> {
                    val restoredUser = restored.data.user
                    if (restoredUser != null) {
                        currentUser = restoredUser
                        if (restoredUser.role == UserRole.AGENT) {
                            when (val obRes = apiClient.getAgentOnboardingStatus()) {
                                is ApiResult.Success -> {
                                    agentOnboardingState = obRes.data
                                    replaceRoot(resolveAgentPostAuthScreen(obRes.data))
                                }
                                is ApiResult.Error -> {
                                    if (isSessionFailureCode(obRes.code)) {
                                        apiClient.logout()
                                        currentUser = null
                                        agentOnboardingState = null
                                        agentDashboardCounts = AgentDashboardCountsDto()
                                        replaceRoot(Screen.Login)
                                    } else {
                                        replaceRoot(Screen.AgentVerificationPending(restoredUser.agentStatus ?: "PENDING"))
                                    }
                                }
                            }
                        } else {
                            replaceRoot(Screen.CustomerHome)
                        }
                    }
                }
                is ApiResult.Error -> Unit
            }
            sessionReady = true
        }

        val isAuthenticated = currentUser != null &&
            screen != Screen.Welcome &&
            screen != Screen.AgentLogin &&
            screen != Screen.AgentRegister &&
            screen !is Screen.AgentMobileOtp &&
            screen != Screen.AgentLegalAcceptance &&
            screen != Screen.AgentProfileOnboarding &&
            screen != Screen.AgentServiceConfig &&
            screen !is Screen.AgentVerificationPending &&
            screen !is Screen.AgentForgotPassword &&
            screen != Screen.Login &&
            screen != Screen.Register &&
            screen !is Screen.PhoneOtp

        if (!sessionReady) {
            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                CircularProgressIndicator(color = BookAmigoColors.GoldenYellowAccent)
                Text("BookAmigo", modifier = Modifier.padding(top = 72.dp), color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.Bold)
            }
        } else Scaffold(
            containerColor = BookAmigoColors.WarmBeigeBackground,
            topBar = {
                if (isAuthenticated &&
                    screen != Screen.CustomerHome &&
                    screen != Screen.CustomerBookings &&
                    screen != Screen.Notifications &&
                    screen != Screen.Profile &&
                    screen != Screen.AgentDashboard &&
                    screen != Screen.AgentJobs &&
                    screen !is Screen.AgentJobDetails &&
                    screen !is Screen.AgentActiveJob &&
                    screen !is Screen.AgentCustomerLocation &&
                    screen != Screen.AgentServiceSettings &&
                    screen != Screen.AgentAvailability &&
                    screen != Screen.AgentEarnings &&
                    screen != Screen.PayoutMethods &&
                    screen != Screen.AgentRewards &&
                    screen !is Screen.AgentAdditionalWork &&
                    screen != Screen.AgentPaymentSupport &&
                    screen != Screen.AgentProfileSettings &&
                    screen !is Screen.BookingChat
                ) {
                    val customerPrimary = false
                    val title = when (screen) {
                        Screen.CustomerBookings -> "Bookings"
                        Screen.Notifications -> "Alerts"
                        Screen.Profile -> "Profile"
                        Screen.AgentAvailability -> "Availability"
                        Screen.AgentEarnings -> "Earnings Summary"
                        Screen.PayoutMethods -> "Earnings & Payouts"
                        else -> if (currentUser?.role == UserRole.AGENT) "BookAmigo Partner" else "BookAmigo"
                    }
                    BookAmigoCompactTopBar(title = title, showBack = !customerPrimary && backStack.size > 1, onBack = { navigateBack() })
                }
            },
            bottomBar = {
                if (isAuthenticated &&
                    screen !is Screen.AgentJobDetails &&
                    screen !is Screen.AgentActiveJob &&
                    screen !is Screen.AgentCustomerLocation &&
                    screen != Screen.AgentServiceSettings &&
                    screen != Screen.AgentAvailability &&
                    screen != Screen.AgentEarnings &&
                    screen != Screen.PayoutMethods &&
                    screen != Screen.AgentRewards &&
                    screen !is Screen.AgentAdditionalWork &&
                    screen != Screen.AgentPaymentSupport &&
                    !(screen == Screen.Notifications && currentUser?.role == UserRole.AGENT) &&
                    screen !is Screen.BookingChat
                ) {
                    val isAgent = currentUser?.role == UserRole.AGENT
                    if (!isAgent) NavigationBar(
                        containerColor = BookAmigoColors.NightNavyPrimary,
                        windowInsets = WindowInsets(0),
                        modifier = Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp).height(64.dp).clip(RoundedCornerShape(26.dp)),
                    ) {
                        val customerNavColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BookAmigoColors.GoldenYellowAccent,
                            selectedTextColor = BookAmigoColors.GoldenYellowAccent,
                            unselectedIconColor = androidx.compose.ui.graphics.Color.White,
                            unselectedTextColor = androidx.compose.ui.graphics.Color.White,
                            indicatorColor = BookAmigoColors.NightNavyPrimary,
                        )
                        NavigationBarItem(selected = screen == Screen.CustomerHome, onClick = { replaceRoot(Screen.CustomerHome) }, label = { Text("Home", fontWeight = if (screen == Screen.CustomerHome) FontWeight.Bold else FontWeight.Medium) }, icon = { Icon(Icons.Default.Home, contentDescription = "Home") }, colors = customerNavColors)
                        NavigationBarItem(selected = screen == Screen.CustomerBookings, onClick = { navigateTo(Screen.CustomerBookings) }, label = { Text("Bookings", fontWeight = if (screen == Screen.CustomerBookings) FontWeight.Bold else FontWeight.Medium) }, icon = { Icon(Icons.Default.CalendarMonth, contentDescription = "Bookings") }, colors = customerNavColors)
                        NavigationBarItem(selected = screen == Screen.Notifications, onClick = { navigateTo(Screen.Notifications) }, label = { Text("Alerts", fontWeight = if (screen == Screen.Notifications) FontWeight.Bold else FontWeight.Medium) }, icon = { Icon(Icons.Default.NotificationsNone, contentDescription = "Alerts") }, colors = customerNavColors)
                        NavigationBarItem(selected = screen == Screen.Profile, onClick = { navigateTo(Screen.Profile) }, label = { Text("Profile", fontWeight = if (screen == Screen.Profile) FontWeight.Bold else FontWeight.Medium) }, icon = { Icon(Icons.Default.Person, contentDescription = "Profile") }, colors = customerNavColors)
                    } else NavigationBar(
                        containerColor = BookAmigoBrandColors.PrimaryNavy,
                        tonalElevation = 4.dp,
                    ) {
                        val agentNavColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BookAmigoBrandColors.SecondaryGold,
                            selectedTextColor = BookAmigoBrandColors.SecondaryGold,
                            unselectedIconColor = BookAmigoBrandColors.White.copy(alpha = 0.78f),
                            unselectedTextColor = BookAmigoBrandColors.White.copy(alpha = 0.78f),
                            indicatorColor = BookAmigoBrandColors.White.copy(alpha = 0.12f),
                        )
                        NavigationBarItem(
                            selected = screen == Screen.AgentDashboard,
                            onClick = { replaceRoot(Screen.AgentDashboard) },
                            label = { Text("Home", maxLines = 1) },
                            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                            colors = agentNavColors,
                        )
                        NavigationBarItem(
                            selected = screen == Screen.AgentJobs,
                            onClick = { openAgentRequests("NEW", null) },
                            label = { Text("Jobs", maxLines = 1) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (agentDashboardCounts.newRequests > 0) {
                                            Badge(
                                                containerColor = BookAmigoBrandColors.SecondaryGold,
                                                contentColor = BookAmigoBrandColors.PrimaryNavy,
                                            ) {
                                                Text(agentDashboardCounts.newRequests.toString(), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    },
                                ) {
                                    Icon(Icons.Default.WorkOutline, contentDescription = "Jobs")
                                }
                            },
                            colors = agentNavColors,
                        )
                        NavigationBarItem(
                            selected = screen == Screen.AgentAvailability,
                            onClick = { navigateTo(Screen.AgentAvailability) },
                            label = { Text("Schedule", maxLines = 1) },
                            icon = { Icon(Icons.Default.Schedule, contentDescription = "Availability") },
                            colors = agentNavColors,
                        )
                        NavigationBarItem(
                            selected = screen == Screen.AgentEarnings || screen == Screen.PayoutMethods,
                            onClick = { navigateTo(Screen.AgentEarnings) },
                            label = { Text("Earnings", maxLines = 1) },
                            icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Earnings") },
                            colors = agentNavColors,
                        )
                        NavigationBarItem(
                            selected = screen == Screen.Profile || screen == Screen.AgentProfileSettings,
                            onClick = { navigateTo(Screen.Profile) },
                            label = { Text("Profile", maxLines = 1) },
                            icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                            colors = agentNavColors,
                        )
                    }
                }
            },
        ) { innerPadding ->
            // Auth screens own their safe-area and scroll viewport. Applying the authenticated
            // shell padding here was reserving a second top/bottom region and clipping auth content.
            val contentModifier = if (isAuthenticated) {
                if (screen == Screen.CustomerHome) {
                    Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding())
                } else if (screen == Screen.AgentDashboard ||
                    screen == Screen.AgentJobs ||
                    screen is Screen.AgentJobDetails ||
                    screen is Screen.AgentActiveJob ||
                    screen is Screen.AgentCustomerLocation ||
                    screen == Screen.AgentPaymentSupport ||
                    screen == Screen.AgentProfileSettings ||
                    (screen == Screen.Notifications && currentUser?.role == UserRole.AGENT) ||
                    (screen == Screen.Profile && currentUser?.role == UserRole.AGENT) ||
                    screen is Screen.BookingChat
                ) {
                    Modifier.fillMaxSize().padding(innerPadding)
                } else {
                    Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 20.dp)
                }
            } else {
                Modifier.fillMaxSize()
            }
            Box(modifier = contentModifier) {
                Crossfade(
                    targetState = screen,
                    animationSpec = tween(durationMillis = 160),
                    label = "screen_crossfade",
                ) { active ->
                when (active) {
                    Screen.Welcome -> WelcomeScreen(
                        onSelectCustomer = { navigateTo(Screen.PhoneOtp("CUSTOMER")) },
                        onSelectAgent = { navigateTo(Screen.PhoneOtp("AGENT")) },
                    )

                    Screen.AgentLogin -> AgentLoginScreen(
                        onBack = {
                            if (backStack.size > 1) navigateBack() else replaceRoot(Screen.Login)
                        },
                        onNavigateRegister = { navigateTo(Screen.AgentRegister) },
                        onContinueMobileOtp = { e164Phone ->
                            navigateTo(Screen.AgentMobileOtp(e164Phone = e164Phone))
                        },
                        onPasswordLoginSuccess = { user, onboarding ->
                            currentUser = user
                            if (onboarding != null) {
                                agentOnboardingState = onboarding
                                replaceRoot(resolveAgentPostAuthScreen(onboarding))
                            } else {
                                scope.launch {
                                    when (val obRes = apiClient.getAgentOnboardingStatus()) {
                                        is ApiResult.Success -> {
                                            agentOnboardingState = obRes.data
                                            replaceRoot(resolveAgentPostAuthScreen(obRes.data))
                                        }
                                        is ApiResult.Error -> {
                                            replaceRoot(
                                                if (user.agentStatus == "APPROVED") Screen.AgentDashboard
                                                else Screen.AgentVerificationPending(user.agentStatus ?: "PENDING"),
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        onForgotPassword = { navigateTo(Screen.AgentForgotPassword()) },
                        apiClient = apiClient,
                    )

                    Screen.AgentRegister -> AgentRegistrationScreen(
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onNavigateLogin = { replaceRoot(Screen.Login) },
                        onProceedToMobileOtp = { submission ->
                            navigateTo(
                                Screen.AgentMobileOtp(
                                    e164Phone = submission.e164Phone,
                                    registration = submission,
                                )
                            )
                        },
                    )

                    is Screen.AgentMobileOtp -> AgentMobileOtpScreen(
                        e164Phone = active.e164Phone,
                        apiClient = apiClient,
                        registration = active.registration,
                        onVerifiedApproved = { user ->
                            currentUser = user
                            replaceRoot(Screen.AgentDashboard)
                        },
                        onOnboardingSessionReady = { user, onboarding ->
                            currentUser = user
                            agentOnboardingState = onboarding
                            replaceRoot(resolveAgentPostAuthScreen(onboarding))
                        },
                        onChangeMobileNumber = { navigateBack() },
                        onBackToWelcome = { replaceRoot(Screen.Login) },
                    )

                    Screen.AgentLegalAcceptance -> AgentLegalAcceptanceScreen(
                        apiClient = apiClient,
                        onboarding = agentOnboardingState,
                        onAccepted = { updatedOnboarding ->
                            if (updatedOnboarding != null) agentOnboardingState = updatedOnboarding
                            navigateTo(Screen.AgentProfileOnboarding)
                        },
                        onContinueAlreadyAccepted = { navigateTo(Screen.AgentProfileOnboarding) },
                        onSessionExpired = ::signOutAgentToLogin,
                        onLogout = ::signOutAgentToLogin,
                    )

                    Screen.AgentProfileOnboarding -> AgentProfileOnboardingScreen(
                        apiClient = apiClient,
                        onboarding = agentOnboardingState,
                        onBack = { navigateBack() },
                        onContinueToServices = { updatedOnboarding ->
                            if (updatedOnboarding != null) agentOnboardingState = updatedOnboarding
                            navigateTo(Screen.AgentServiceConfig)
                        },
                        onSessionExpired = ::signOutAgentToLogin,
                        onLogout = ::signOutAgentToLogin,
                    )

                    Screen.AgentServiceConfig -> AgentServiceConfigScreen(
                        apiClient = apiClient,
                        onboarding = agentOnboardingState,
                        onBack = { navigateBack() },
                        onServicesSaved = { updatedOnboarding ->
                            if (updatedOnboarding != null) agentOnboardingState = updatedOnboarding
                            replaceRoot(resolveAgentPostAuthScreen(updatedOnboarding))
                        },
                        onSessionExpired = ::signOutAgentToLogin,
                        onLogout = ::signOutAgentToLogin,
                    )

                    is Screen.AgentVerificationPending -> AgentVerificationPendingScreen(
                        apiClient = apiClient,
                        status = active.status,
                        onboarding = agentOnboardingState,
                        onBackToServices = { replaceRoot(Screen.AgentServiceConfig) },
                        onEnterDashboard = { updatedOnboarding ->
                            agentOnboardingState = updatedOnboarding
                            if (updatedOnboarding.canAccessDashboard) {
                                replaceRoot(Screen.AgentDashboard)
                            }
                        },
                        onSessionExpired = ::signOutAgentToLogin,
                        onLogout = ::signOutAgentToLogin,
                    )

                    is Screen.AgentForgotPassword -> AgentForgotPasswordScreen(
                        apiClient = apiClient,
                        initialPhoneDigits = active.initialPhoneDigits,
                        onBack = { navigateBack() },
                        onPasswordResetSuccess = { user, onboarding ->
                            currentUser = user
                            agentOnboardingState = onboarding
                            replaceRoot(resolveAgentPostAuthScreen(onboarding))
                        },
                    )

                    Screen.Login -> LoginScreen(
                        platform = platform,
                        apiClient = apiClient,
                        tokenStorage = tokenStorage,
                        onLoginSuccess = { user ->
                            currentUser = user
                            replaceRoot(if (user.role == UserRole.AGENT) Screen.AgentDashboard else Screen.CustomerHome)
                        },
                        onNavigateRegister = { navigateTo(Screen.Register) },
                        onNavigatePhoneOtp = { role -> navigateTo(Screen.PhoneOtp(role)) },
                        onSelectAgentLogin = { navigateTo(Screen.AgentLogin) },
                        onBack = { if (backStack.size > 1) navigateBack() else replaceRoot(Screen.PhoneOtp("CUSTOMER")) },
                    )

                    is Screen.PhoneOtp -> {
                        var phoneOtpConsentError by remember { mutableStateOf<String?>(null) }
                        pendingCustomerConsent?.let { (consentIdToken, consentRole) ->
                            TermsConsentDialog(
                                requireAcceptance = true,
                                showOptionalMarketing = true,
                                onboardingSubtitle = "Almost done! Review and accept the terms below to open your BookAmigo account.",
                                onAccept = { marketingConsent ->
                                    pendingCustomerConsent = null
                                    phoneOtpConsentError = null
                                    scope.launch {
                                        when (val res = apiClient.verifyOtp(consentIdToken, consentRole, termsAccepted = true, marketingConsent = marketingConsent)) {
                                            is ApiResult.Success -> {
                                                val user = res.data.user
                                                if (user != null) {
                                                    currentUser = user
                                                    replaceRoot(if (user.role == UserRole.AGENT) Screen.AgentDashboard else Screen.CustomerHome)
                                                } else {
                                                    phoneOtpConsentError = res.data.message ?: "Unable to complete sign-in."
                                                }
                                            }
                                            is ApiResult.Error -> {
                                                phoneOtpConsentError = res.message
                                            }
                                        }
                                    }
                                },
                                onDismiss = { pendingCustomerConsent = null },
                            )
                        }
                        phoneOtpConsentError?.let { consentErr ->
                            AlertDialog(
                                onDismissRequest = { phoneOtpConsentError = null },
                                title = { Text("Sign-in issue") },
                                text = { Text(consentErr) },
                                confirmButton = {
                                    TextButton(onClick = { phoneOtpConsentError = null }) {
                                        Text("OK")
                                    }
                                },
                            )
                        }
                        PhoneOtpScreen(
                            role = active.role,
                            apiClient = apiClient,
                            onVerifiedIdToken = { idToken, role ->
                                when (val res = apiClient.verifyOtp(idToken, role)) {
                                    is ApiResult.Success -> {
                                        if (res.data.requiresTermsConsent) {
                                            pendingCustomerConsent = idToken to role
                                            Result.success(Unit)
                                        } else {
                                            val user = res.data.user
                                            if (user != null && res.data.token.isNotBlank()) {
                                                currentUser = user
                                                replaceRoot(
                                                    if (user.role == UserRole.AGENT) {
                                                        Screen.AgentDashboard
                                                    } else {
                                                        Screen.CustomerHome
                                                    }
                                                )
                                                Result.success(Unit)
                                            } else {
                                                Result.failure(Exception(res.data.message ?: "Unable to complete sign-in."))
                                            }
                                        }
                                    }
                                    is ApiResult.Error -> {
                                        Result.failure(Exception(res.message))
                                    }
                                }
                            },
                            onFallbackEmailLogin = { navigateTo(Screen.Login) },
                            onAgentPasswordLoginSuccess = { user, onboarding ->
                                currentUser = user
                                agentOnboardingState = onboarding
                                replaceRoot(resolveAgentPostAuthScreen(onboarding))
                            },
                            onAgentContinueMobileOtp = { e164Phone ->
                                navigateTo(Screen.AgentMobileOtp(e164Phone = e164Phone))
                            },
                            onAgentForgotPassword = { digits ->
                                navigateTo(Screen.AgentForgotPassword(initialPhoneDigits = digits))
                            },
                            onAgentRegister = { navigateTo(Screen.AgentRegister) },
                            onAgentEmailLogin = { navigateTo(Screen.AgentLogin) },
                            onBack = if (backStack.size > 1) { { navigateBack() } } else null,
                        )
                    }

                    Screen.Register -> RegisterScreen(
                        apiClient = apiClient,
                        tokenStorage = tokenStorage,
                        onRegisterSuccess = { user ->
                            currentUser = user
                            replaceRoot(Screen.CustomerHome)
                        },
                        onBackToLogin = { navigateBack() },
                    )

                    Screen.CustomerHome -> CustomerHomeScreen(
                        userName = currentUser?.name,
                        apiClient = apiClient,
                        browseState = customerBrowseState,
                        onSelectCategory = { cat -> navigateTo(Screen.CustomerServices(cat.id, cat.name)) },
                        onOpenNotifications = { navigateTo(Screen.Notifications) },
                        onOpenProfile = { navigateTo(Screen.Profile) },
                        onOpenLocation = { navigateTo(Screen.CustomerAddresses) },
                        onBackHandlerChanged = { customerHomeBackHandler = it },
                    )

                    Screen.CustomerAddresses -> CustomerAddressSelectorScreen(apiClient = apiClient)

                    is Screen.CustomerServices -> CustomerServicesScreen(
                        categoryId = active.categoryId,
                        categoryName = active.categoryName,
                        apiClient = apiClient,
                        browseState = customerBrowseState,
                        addingBucketServiceId = addingBucketServiceId,
                        onBack = { navigateBack() },
                        onSelectAddress = { navigateTo(Screen.CustomerAddresses) },
                        onSelectService = { svc, qty ->
                            navigateTo(
                                Screen.CustomerBook(
                                    service = svc,
                                    initialSpec = BookingServiceSpec(quantity = qty.coerceAtLeast(1)),
                                ),
                            )
                        },
                        onAddToBucket = { svc, subKey, subLabel, qty, spec ->
                            addServiceToBucket(svc, subKey, subLabel, qty, spec)
                        },
                        onChooseBestAgent = {
                            navigateTo(Screen.CustomerChooseBestAgent(active.categoryId, active.categoryName))
                        },
                    )

                    is Screen.CustomerChooseBestAgent -> CustomerChooseBestAgentScreen(
                        categoryId = active.categoryId,
                        categoryName = active.categoryName,
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onBookAgentService = { svc, agentId ->
                            navigateTo(Screen.CustomerBook(svc, agentId))
                        },
                        onOrderNowFallback = { svc ->
                            navigateTo(Screen.CustomerBook(svc, null))
                        },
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
                        initialSpec = active.initialSpec,
                        onAddToBucket = if (active.agentId == null) { svc, subKey, subLabel, qty, spec ->
                            addServiceToBucket(svc, subKey, subLabel, qty, spec)
                        } else null,
                        onNextAddress = { durationMins, couponCode, discountPaise, spec ->
                            navigateTo(
                                Screen.CustomerBookAddress(
                                    service = active.service,
                                    durationMins = durationMins,
                                    couponCode = couponCode,
                                    discountPaise = discountPaise,
                                    agentId = active.agentId,
                                    spec = spec,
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
                        spec = active.spec,
                        onNextSummary = { address ->
                            navigateTo(
                                Screen.CustomerBookSummary(
                                    service = active.service,
                                    durationMins = active.durationMins,
                                    couponCode = active.couponCode,
                                    discountPaise = active.discountPaise,
                                    address = address,
                                    agentId = active.agentId,
                                    spec = active.spec,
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
                        currentUser = currentUser,
                        initialAgentId = active.agentId,
                        spec = active.spec,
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
                        onOpenChat = { id -> navigateTo(Screen.BookingChat(id)) },
                        onBookService = { replaceRoot(Screen.CustomerHome) },
                        onSessionExpired = { currentUser = null; replaceRoot(Screen.Login) },
                    )

                    is Screen.CustomerTracking -> CustomerTrackingScreen(
                        bookingId = active.bookingId,
                        apiClient = apiClient,
                        currentUser = currentUser,
                        onOpenChat = { id -> navigateTo(Screen.BookingChat(id)) },
                    )

                    Screen.CustomerBucket -> CustomerBucketScreen(
                        bucket = bucketState,
                        loading = bucketLoading,
                        error = bucketError,
                        onBack = { navigateBack() },
                        onRefresh = { refreshBucket() },
                        onUpdateQuantity = { itemId, nextQty ->
                            scope.launch {
                                bucketLoading = true
                                when (val res = apiClient.updateBucketItemQuantity(itemId, nextQty)) {
                                    is ApiResult.Success -> {
                                        bucketState = res.data
                                        bucketError = null
                                    }
                                    is ApiResult.Error -> bucketError = res.message
                                }
                                bucketLoading = false
                            }
                        },
                        onRemoveItem = { itemId ->
                            scope.launch {
                                bucketLoading = true
                                when (val res = apiClient.removeBucketItem(itemId)) {
                                    is ApiResult.Success -> {
                                        bucketState = res.data
                                        bucketError = null
                                    }
                                    is ApiResult.Error -> bucketError = res.message
                                }
                                bucketLoading = false
                            }
                        },
                        onClearBucket = {
                            scope.launch {
                                bucketLoading = true
                                when (val res = apiClient.clearCustomerBucket()) {
                                    is ApiResult.Success -> {
                                        bucketState = res.data
                                        bucketError = null
                                    }
                                    is ApiResult.Error -> bucketError = res.message
                                }
                                bucketLoading = false
                            }
                        },
                        onProceedToAddressCheckout = { navigateTo(Screen.CustomerBucketCheckout) },
                        onExploreServices = { replaceRoot(Screen.CustomerHome) },
                    )

                    Screen.CustomerBucketCheckout -> CustomerBucketCheckoutScreen(
                        bucket = bucketState,
                        apiClient = apiClient,
                        currentUser = currentUser,
                        onBack = { navigateBack() },
                        onCheckoutSuccess = { primaryBookingId, totalBooked ->
                            bucketState = BucketStateDto()
                            backStack.clear()
                            backStack.add(Screen.CustomerHome)
                            if (totalBooked <= 1 && primaryBookingId.isNotBlank()) {
                                backStack.add(Screen.CustomerTracking(primaryBookingId))
                            } else {
                                backStack.add(Screen.CustomerBookings)
                            }
                        },
                    )

                    Screen.AgentDashboard -> AgentDashboardScreen(
                        apiClient = apiClient,
                        fallbackVerificationStatus = currentUser?.agentStatus,
                        refreshSignal = agentRefreshSignal,
                        onDashboardCountsUpdated = { counts -> agentDashboardCounts = counts },
                        onOpenRequests = { tab, focusId -> openAgentRequests(tab, focusId) },
                        onOpenJobDetail = { id -> navigateTo(Screen.AgentJobDetails(id)) },
                        onOpenActiveJob = { id -> navigateTo(Screen.AgentActiveJob(id)) },
                        onOpenAvailability = { navigateTo(Screen.AgentAvailability) },
                        onOpenServiceSettings = { navigateTo(Screen.AgentServiceSettings) },
                        onOpenEarnings = { navigateTo(Screen.AgentEarnings) },
                        onOpenRewards = { navigateTo(Screen.AgentRewards) },
                        onOpenAdditionalWork = { navigateTo(Screen.AgentAdditionalWork(null)) },
                        onOpenPaymentSupport = { navigateTo(Screen.AgentPaymentSupport) },
                        onOpenNotifications = { navigateTo(Screen.Notifications) },
                        onOpenProfile = { navigateTo(Screen.Profile) },
                        onOpenReviews = { navigateTo(Screen.AgentReviews) },
                        onOnlineStatusChanged = { agentRefreshSignal += 1 },
                        onSessionExpired = { signOutAgentToLogin() },
                    )

                    Screen.AgentReviews -> AgentReviewsScreen(
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onSessionExpired = { signOutAgentToLogin() },
                    )

                    Screen.AgentJobs -> AgentJobRequestsScreen(
                        apiClient = apiClient,
                        initialTab = selectedRequestsTab,
                        focusBookingId = focusRequestBookingId,
                        refreshSignal = agentRefreshSignal,
                        onBack = {
                            focusRequestBookingId = null
                            replaceRoot(Screen.AgentDashboard)
                        },
                        onOpenJobDetail = { id -> navigateTo(Screen.AgentJobDetails(id)) },
                        onAcceptedOpenActiveJob = { id ->
                            agentRefreshSignal += 1
                            navigateTo(Screen.AgentActiveJob(id))
                        },
                        onOpenChat = { id -> navigateTo(Screen.BookingChat(id)) },
                        onTabChanged = { nextTab -> selectedRequestsTab = nextTab },
                        onRequestsChanged = { agentRefreshSignal += 1 },
                        onSessionExpired = { signOutAgentToLogin() },
                    )

                    is Screen.AgentJobDetails -> AgentJobDetailsScreen(
                        bookingId = active.bookingId,
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onOpenSupport = { navigateTo(Screen.AgentPaymentSupport) },
                        onOpenChat = { id -> navigateTo(Screen.BookingChat(id)) },
                        onOpenLocation = { id -> navigateTo(Screen.AgentCustomerLocation(id)) },
                        onOpenAdditionalWork = { id -> navigateTo(Screen.AgentAdditionalWork(id)) },
                        onAcceptedOpenActiveJob = { id ->
                            agentRefreshSignal += 1
                            backStack.removeAt(backStack.lastIndex)
                            navigateTo(Screen.AgentActiveJob(id))
                        },
                        onDeclinedReturnToRequests = {
                            agentRefreshSignal += 1
                            selectedRequestsTab = "NEW"
                            focusRequestBookingId = null
                            navigateBack()
                        },
                        onSessionExpired = { signOutAgentToLogin() },
                    )

                    is Screen.AgentActiveJob -> AgentActiveJobScreen(
                        bookingId = active.bookingId,
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onOpenSupport = { navigateTo(Screen.AgentPaymentSupport) },
                        onOpenChat = { id -> navigateTo(Screen.BookingChat(id)) },
                        onOpenLocation = { id -> navigateTo(Screen.AgentCustomerLocation(id)) },
                        onOpenAdditionalWork = { id -> navigateTo(Screen.AgentAdditionalWork(id)) },
                        onReturnDashboard = {
                            agentRefreshSignal += 1
                            replaceRoot(Screen.AgentDashboard)
                        },
                        onOpenEarnings = { navigateTo(Screen.AgentEarnings) },
                        onLifecycleUpdated = { agentRefreshSignal += 1 },
                        onSessionExpired = { signOutAgentToLogin() },
                    )

                    is Screen.AgentCustomerLocation -> AgentCustomerLocationScreen(
                        bookingId = active.bookingId,
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onSessionExpired = { signOutAgentToLogin() },
                    )

                    Screen.AgentServiceSettings -> AgentServiceSettingsScreen(
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onSaved = { agentRefreshSignal += 1 },
                        onSessionExpired = { signOutAgentToLogin() },
                    )

                    Screen.AgentAvailability -> AgentAvailabilityScreen(
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onScheduleUpdated = { agentRefreshSignal += 1 },
                        onSessionExpired = { signOutAgentToLogin() },
                    )

                    Screen.Notifications -> if (currentUser?.role == UserRole.AGENT) {
                        AgentNotificationsScreen(
                            apiClient = apiClient,
                            onBack = { navigateBack() },
                            onUnreadCountUpdated = { unread ->
                                agentDashboardCounts = agentDashboardCounts.copy(unreadNotifications = unread)
                            },
                            onOpenDeepLink = { targetScreen, bookingId ->
                                when (targetScreen) {
                                    "AGENT_DASHBOARD" -> replaceRoot(Screen.AgentDashboard)
                                    "AGENT_REVIEWS" -> navigateTo(Screen.AgentReviews)
                                    "AGENT_PAYMENT_SUPPORT" -> navigateTo(Screen.AgentPaymentSupport)
                                    "AGENT_PROFILE_SETTINGS" -> navigateTo(Screen.AgentProfileSettings)
                                    "AGENT_EARNINGS" -> navigateTo(Screen.AgentEarnings)
                                    "AGENT_REWARDS" -> navigateTo(Screen.AgentRewards)
                                    "AGENT_ADDITIONAL_WORK" -> navigateTo(Screen.AgentAdditionalWork(bookingId))
                                    "BOOKING_CHAT" -> if (!bookingId.isNullOrBlank()) navigateTo(Screen.BookingChat(bookingId)) else openAgentRequests("ACTIVE", null)
                                    "AGENT_ACTIVE_JOB" -> if (!bookingId.isNullOrBlank()) navigateTo(Screen.AgentActiveJob(bookingId)) else openAgentRequests("ACTIVE", null)
                                    "AGENT_JOB_DETAILS" -> if (!bookingId.isNullOrBlank()) navigateTo(Screen.AgentJobDetails(bookingId)) else openAgentRequests("NEW", null)
                                    else -> openAgentRequests("NEW", bookingId)
                                }
                            },
                            onSessionExpired = { signOutAgentToLogin() },
                        )
                    } else {
                        NotificationsScreen(apiClient = apiClient)
                    }

                    Screen.Wallet -> WalletScreen(apiClient = apiClient)

                    Screen.Favorites -> FavoritesScreen(apiClient = apiClient)

                    is Screen.BookingChat -> BookingChatScreen(
                        bookingId = active.bookingId,
                        apiClient = apiClient,
                        currentUserId = currentUser?.id,
                        onBack = { navigateBack() },
                        onOpenBookingDetails = if (currentUser?.role == UserRole.AGENT) {
                            { navigateTo(Screen.AgentJobDetails(active.bookingId)) }
                        } else null,
                    )

                    Screen.Profile -> if (currentUser?.role == UserRole.AGENT) {
                        AgentProfileSettingsScreen(
                            apiClient = apiClient,
                            onBack = { navigateBack() },
                            onOpenOnboardingProfile = { navigateTo(Screen.AgentProfileOnboarding) },
                            onOpenVerificationStatus = { status -> navigateTo(Screen.AgentVerificationPending(status)) },
                            onOpenServiceSettings = { navigateTo(Screen.AgentServiceSettings) },
                            onOpenAvailability = { navigateTo(Screen.AgentAvailability) },
                            onOpenEarnings = { navigateTo(Screen.AgentEarnings) },
                            onOpenRewards = { navigateTo(Screen.AgentRewards) },
                            onOpenAdditionalWork = { navigateTo(Screen.AgentAdditionalWork(null)) },
                            onOpenPaymentSupport = { navigateTo(Screen.AgentPaymentSupport) },
                            onOpenForgotPassword = { navigateTo(Screen.AgentForgotPassword()) },
                            onLoggedOut = {
                                currentUser = null
                                agentOnboardingState = null
                                agentDashboardCounts = AgentDashboardCountsDto()
                                replaceRoot(Screen.Login)
                            },
                            onAccountDeleted = {
                                currentUser = null
                                agentOnboardingState = null
                                agentDashboardCounts = AgentDashboardCountsDto()
                                replaceRoot(Screen.Login)
                            },
                            onSessionExpired = { signOutAgentToLogin() },
                        )
                    } else {
                        CustomerProfileScreen(
                            user = currentUser,
                            apiClient = apiClient,
                            onOpenBookings = { navigateTo(Screen.CustomerBookings) },
                            onOpenAlerts = { navigateTo(Screen.Notifications) },
                            onOpenWallet = { navigateTo(Screen.Wallet) },
                            onOpenSupport = { navigateTo(Screen.Support) },
                            onUserUpdated = { updated -> currentUser = updated },
                            onLogout = {
                                currentUser = null
                                customerBrowseState.clearSessionCaches()
                                bucketState = BucketStateDto()
                                replaceRoot(Screen.Login)
                            },
                        )
                    }

                    Screen.AgentProfileSettings -> AgentProfileSettingsScreen(
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onOpenOnboardingProfile = { navigateTo(Screen.AgentProfileOnboarding) },
                        onOpenVerificationStatus = { status -> navigateTo(Screen.AgentVerificationPending(status)) },
                        onOpenServiceSettings = { navigateTo(Screen.AgentServiceSettings) },
                        onOpenAvailability = { navigateTo(Screen.AgentAvailability) },
                        onOpenEarnings = { navigateTo(Screen.AgentEarnings) },
                        onOpenRewards = { navigateTo(Screen.AgentRewards) },
                        onOpenAdditionalWork = { navigateTo(Screen.AgentAdditionalWork(null)) },
                        onOpenPaymentSupport = { navigateTo(Screen.AgentPaymentSupport) },
                        onOpenForgotPassword = { navigateTo(Screen.AgentForgotPassword()) },
                        onLoggedOut = {
                            currentUser = null
                            agentOnboardingState = null
                            agentDashboardCounts = AgentDashboardCountsDto()
                            replaceRoot(Screen.Login)
                        },
                        onAccountDeleted = {
                            currentUser = null
                            agentOnboardingState = null
                            agentDashboardCounts = AgentDashboardCountsDto()
                            replaceRoot(Screen.Login)
                        },
                        onSessionExpired = { signOutAgentToLogin() },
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
                                                    when (val res = apiClient.updateAddress(addr.id, editLabel.trim(), editLine1.trim(), addr.city, addr.pincode)) {
                                                        is ApiResult.Success -> {
                                                            savedAddresses = savedAddresses.map {
                                                                if (it.id == addr.id) it.copy(label = editLabel.trim(), line1 = editLine1.trim()) else it
                                                            }
                                                            editing = false
                                                        }
                                                        is ApiResult.Error -> {
                                                            errorMessage = res.message
                                                        }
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

                    Screen.AgentEarnings, Screen.PayoutMethods -> AgentEarningsPayoutsScreen(
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onOpenSupport = { navigateTo(Screen.AgentPaymentSupport) },
                        onSessionExpired = { signOutAgentToLogin() },
                    )
                    Screen.AgentPaymentSupport -> AgentPaymentSupportScreen(
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onOpenBookingDetails = { bid -> navigateTo(Screen.AgentJobDetails(bid)) },
                        onSessionExpired = { signOutAgentToLogin() },
                    )
                    Screen.AgentRewards -> AgentRewardsScreen(
                        apiClient = apiClient,
                        onBack = { navigateBack() },
                        onSessionExpired = { signOutAgentToLogin() },
                    )
                    is Screen.AgentAdditionalWork -> AgentAdditionalWorkScreen(
                        apiClient = apiClient,
                        initialBookingId = active.bookingId,
                        onBack = { navigateBack() },
                        onOpenBookingDetails = { bid -> navigateTo(Screen.AgentJobDetails(bid)) },
                        onSessionExpired = { signOutAgentToLogin() },
                    )
                    Screen.Support -> SupportScreen(apiClient)
                }
                }

                if (isAuthenticated &&
                    currentUser?.role == UserRole.CUSTOMER &&
                    bucketState.itemCount > 0 &&
                    screen != Screen.CustomerBucket &&
                    screen != Screen.CustomerBucketCheckout &&
                    screen !is Screen.BookingChat
                ) {
                    FloatingBucketButton(
                        bucket = bucketState,
                        onClick = { navigateTo(Screen.CustomerBucket) },
                        modifier = Modifier
                            .align(androidx.compose.ui.Alignment.BottomEnd)
                            .padding(end = 12.dp, bottom = 14.dp),
                    )
                }

                addedBucketPopupLabel?.let { addedLabel ->
                    BucketItemAddedDialog(
                        serviceLabel = addedLabel,
                        onContinueExploring = { addedBucketPopupLabel = null },
                        onVisitBucket = {
                            addedBucketPopupLabel = null
                            navigateTo(Screen.CustomerBucket)
                        },
                    )
                }
            }
        }

            AnimatedVisibility(
                visible = showIntroVideo && !introVideoUri.isNullOrBlank(),
                exit = fadeOut(animationSpec = tween(250)),
            ) {
                PlatformIntroVideoOverlay(
                    videoUri = introVideoUri.orEmpty(),
                    onFinished = { showIntroVideo = false },
                )
            }
        }
    }
}
