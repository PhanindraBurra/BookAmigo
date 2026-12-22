package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AgentLegalDocumentsResponse
import com.bookamigo.shared.model.AgentSettingsResponse
import com.bookamigo.shared.model.UpdateAgentSettingsRequest
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.areNotificationsEnabled
import com.bookamigo.shared.platform.decodeImageBitmap
import com.bookamigo.shared.platform.openNotificationSettings
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

private val AVAILABLE_SPOKEN_LANGUAGES = listOf("English", "Telugu", "Hindi", "Tamil", "Kannada", "Urdu")

internal data class AgentSettingsStrings(
    val screenTitle: String,
    val profileSectionTitle: String,
    val languageSectionTitle: String,
    val notificationsSectionTitle: String,
    val legalSectionTitle: String,
    val securitySectionTitle: String,
    val logoutLabel: String,
    val deleteAccountLabel: String,
)

internal fun agentSettingsStringsFor(code: String): AgentSettingsStrings = if (code == "te") {
    AgentSettingsStrings(
        screenTitle = "ప్రొఫైల్ & సెట్టింగ్స్",
        profileSectionTitle = "వృత్తిపరమైన ప్రొఫైల్ వివరాలు",
        languageSectionTitle = "యాప్ భాష ప్రాధాన్యత",
        notificationsSectionTitle = "నోటిఫికేషన్ సెట్టింగ్స్",
        legalSectionTitle = "నిబంధనలు & గోప్యతా విధానం",
        securitySectionTitle = "భద్రత & ఖాతా నియంత్రణలు",
        logoutLabel = "లాగ్ అవుట్",
        deleteAccountLabel = "ఖాతా తొలగింపు అభ్యర్థన",
    )
} else {
    AgentSettingsStrings(
        screenTitle = "Profile & Settings",
        profileSectionTitle = "Professional Details",
        languageSectionTitle = "App Language Preference",
        notificationsSectionTitle = "Notification Preferences",
        legalSectionTitle = "Terms, Privacy & Consent",
        securitySectionTitle = "Security & Account Controls",
        logoutLabel = "Log Out",
        deleteAccountLabel = "Request Account Deletion",
    )
}

internal fun validateAgentSettingsProfileInput(
    fullName: String,
    bio: String,
    languages: List<String>,
): String? {
    val cleanName = fullName.trim()
    if (cleanName.isBlank() || cleanName.length > 100) {
        return "Full name must be between 1 and 100 characters."
    }
    val cleanBio = bio.trim()
    if (cleanBio.isBlank() || cleanBio.length > 500) {
        return "Biography must be between 1 and 500 characters."
    }
    if (languages.isEmpty()) {
        return "Select at least one language you speak."
    }
    return null
}

/**
 * Screen 23 — Agent Profile & Settings.
 * Reuses Screens 03 & 06 profile data, enforces server role/identity verification boundaries,
 * persists language & notification preferences, surfaces legal docs, and handles Logout vs Delete Account separately.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentProfileSettingsScreen(
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onOpenOnboardingProfile: () -> Unit,
    onOpenVerificationStatus: (String) -> Unit,
    onOpenServiceSettings: () -> Unit,
    onOpenAvailability: () -> Unit,
    onOpenEarnings: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenAdditionalWork: () -> Unit,
    onOpenPaymentSupport: () -> Unit,
    onOpenForgotPassword: () -> Unit,
    onLoggedOut: () -> Unit,
    onAccountDeleted: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf<AgentSettingsResponse?>(null) }
    var legalDocs by remember { mutableStateOf<AgentLegalDocumentsResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var fullNameInput by remember { mutableStateOf("") }
    var bioInput by remember { mutableStateOf("") }
    var selectedLanguages by remember { mutableStateOf<List<String>>(emptyList()) }
    var preferredLanguage by remember { mutableStateOf("en") }

    var prefBooking by remember { mutableStateOf(true) }
    var prefChat by remember { mutableStateOf(true) }
    var prefRewards by remember { mutableStateOf(true) }
    var prefMarketing by remember { mutableStateOf(false) }
    var osPushEnabled by remember { mutableStateOf(areNotificationsEnabled()) }

    var avatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var loadedPhotoUrl by remember { mutableStateOf<String?>(null) }

    var savingProfile by remember { mutableStateOf(false) }
    var savingPreferences by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showTermsModal by remember { mutableStateOf(false) }
    var showPrivacyModal by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var loggingOut by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf(false) }

    suspend fun loadSettings(silent: Boolean) {
        if (!silent && settings == null) isLoading = true else isRefreshing = true
        osPushEnabled = areNotificationsEnabled()
        when (val res = apiClient.getAgentSettings()) {
            is ApiResult.Success -> {
                val data = res.data
                settings = data
                fullNameInput = data.profile.fullName
                bioInput = data.profile.bio
                selectedLanguages = data.profile.languages
                preferredLanguage = data.preferences.preferredLanguage
                prefBooking = data.preferences.bookingUpdates
                prefChat = data.preferences.chatMessages
                prefRewards = data.preferences.rewardUpdates
                prefMarketing = data.preferences.marketing
                loadError = null

                val photoUrl = data.profile.profilePhotoUrl
                if (!photoUrl.isNullOrBlank() && photoUrl != loadedPhotoUrl) {
                    loadedPhotoUrl = photoUrl
                    avatarBitmap = apiClient.fetchMediaBytes(photoUrl)?.let { decodeImageBitmap(it) }
                }
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else loadError = res.message
            }
        }
        if (legalDocs == null) {
            when (val docs = apiClient.getAgentLegalDocuments()) {
                is ApiResult.Success -> legalDocs = docs.data
                is ApiResult.Error -> Unit
            }
        }
        isLoading = false
        isRefreshing = false
    }

    LaunchedEffect(Unit) { loadSettings(silent = false) }

    fun saveProfileChanges() {
        if (savingProfile) return
        val validation = validateAgentSettingsProfileInput(fullNameInput, bioInput, selectedLanguages)
        if (validation != null) {
            errorMessage = validation
            statusMessage = null
            return
        }
        savingProfile = true
        errorMessage = null
        statusMessage = null
        scope.launch {
            val req = UpdateAgentSettingsRequest(
                fullName = fullNameInput.trim(),
                bio = bioInput.trim(),
                languages = selectedLanguages,
                preferredLanguage = preferredLanguage,
            )
            when (val res = apiClient.updateAgentSettings(req)) {
                is ApiResult.Success -> {
                    settings = res.data
                    statusMessage = "Profile settings saved."
                }
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) onSessionExpired() else errorMessage = res.message
                }
            }
            savingProfile = false
        }
    }

    fun persistAppLanguage(code: String) {
        if (savingPreferences || preferredLanguage == code) return
        preferredLanguage = code
        savingPreferences = true
        errorMessage = null
        scope.launch {
            when (
                val res = apiClient.updateNotificationPreferences(
                    bookingUpdates = prefBooking,
                    chatMessages = prefChat,
                    marketing = prefMarketing,
                    rewardUpdates = prefRewards,
                    preferredLanguage = code,
                )
            ) {
                is ApiResult.Success -> statusMessage = if (code == "te") "యాప్ భాష తెలుగు కు మార్చబడింది." else "App language updated to English."
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) onSessionExpired() else errorMessage = res.message
                }
            }
            savingPreferences = false
        }
    }

    fun persistNotificationToggles(
        booking: Boolean = prefBooking,
        chat: Boolean = prefChat,
        rewards: Boolean = prefRewards,
        marketing: Boolean = prefMarketing,
    ) {
        prefBooking = booking
        prefChat = chat
        prefRewards = rewards
        prefMarketing = marketing
        savingPreferences = true
        errorMessage = null
        scope.launch {
            when (
                val res = apiClient.updateNotificationPreferences(
                    bookingUpdates = booking,
                    chatMessages = chat,
                    marketing = marketing,
                    rewardUpdates = rewards,
                    preferredLanguage = preferredLanguage,
                )
            ) {
                is ApiResult.Success -> statusMessage = "Notification preferences updated."
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) onSessionExpired() else errorMessage = res.message
                }
            }
            savingPreferences = false
        }
    }

    val strings = agentSettingsStringsFor(preferredLanguage)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
            Surface(color = BookAmigoBrandColors.White, shadowElevation = 1.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                        BookAmigoLogo(size = 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = strings.screenTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = settings?.profile?.agentReference ?: "BookAmigo Partner",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { loadSettings(silent = true) } }, enabled = !isRefreshing) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh settings", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                    }
                }
            }

            if (isLoading && settings == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                    Spacer(Modifier.height(10.dp))
                    Text("Loading your profile & settings...", color = BookAmigoBrandColors.SecondaryText)
                }
                return@Column
            }

            val profile = settings?.profile
            val security = settings?.security
            val legal = settings?.legal

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                loadError?.let {
                    item {
                        SettingsMessageCard(title = "Could not load settings", body = it, isError = true)
                    }
                }
                statusMessage?.let {
                    item {
                        SettingsMessageCard(title = "Saved", body = it, isError = false)
                    }
                }
                errorMessage?.let {
                    item {
                        SettingsMessageCard(title = "Check settings", body = it, isError = true)
                    }
                }

                // 1. Identity & Verification Status Header Card (reuses Screens 03 & 06)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(BookAmigoBrandColors.GoldTintSurface)
                                        .border(1.5.dp, BookAmigoBrandColors.SecondaryGold, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (avatarBitmap != null) {
                                        Image(
                                            bitmap = avatarBitmap!!,
                                            contentDescription = "Profile photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(
                                            text = (profile?.fullName?.firstOrNull() ?: 'A').uppercaseChar().toString(),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BookAmigoBrandColors.PrimaryNavy,
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = profile?.fullName?.takeIf { it.isNotBlank() } ?: "BookAmigo Partner",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = BookAmigoBrandColors.Success, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "${profile?.role ?: "AGENT"} • ${agentApprovalBadgeText(profile?.verificationStatus ?: "PENDING")}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = BookAmigoBrandColors.PrimaryText,
                                        )
                                    }
                                    profile?.maskedPhone?.let { phone ->
                                        Text(
                                            text = "Mobile: $phone ${if (profile.mobileVerified) "(OTP Verified)" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BookAmigoBrandColors.SecondaryText,
                                        )
                                    }
                                    profile?.maskedEmail?.let { email ->
                                        Text(
                                            text = "Email: $email",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BookAmigoBrandColors.SecondaryText,
                                        )
                                    }
                                }
                            }

                            profile?.verificationReason?.takeIf { it.isNotBlank() }?.let { reason ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = BookAmigoBrandColors.GoldTintSurface,
                                ) {
                                    Text(
                                        text = "Admin Note: $reason",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onOpenOnboardingProfile,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Photo & Docs")
                                }
                                OutlinedButton(
                                    onClick = { onOpenVerificationStatus(profile?.verificationStatus ?: "PENDING") },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Verification Info")
                                }
                            }
                        }
                    }
                }

                // 2. Editable Professional Details
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = strings.profileSectionTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            OutlinedTextField(
                                value = fullNameInput,
                                onValueChange = { fullNameInput = it },
                                label = { Text("Display Full Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = bioInput,
                                onValueChange = { bioInput = it },
                                label = { Text("Professional Biography") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "Languages Spoken",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AVAILABLE_SPOKEN_LANGUAGES.forEach { lang ->
                                    val chosen = selectedLanguages.any { it.equals(lang, ignoreCase = true) }
                                    FilterChip(
                                        selected = chosen,
                                        onClick = {
                                            selectedLanguages = if (chosen) {
                                                selectedLanguages.filterNot { it.equals(lang, ignoreCase = true) }
                                            } else {
                                                selectedLanguages + lang
                                            }
                                        },
                                        label = { Text(lang) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                            selectedLabelColor = BookAmigoBrandColors.White,
                                        ),
                                    )
                                }
                            }

                            Button(
                                onClick = { saveProfileChanges() },
                                enabled = !savingProfile,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BookAmigoBrandColors.PrimaryNavy,
                                    contentColor = BookAmigoBrandColors.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (savingProfile) "Saving..." else "Save Profile Changes", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 3. Language Preference (English / Telugu)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Translate, contentDescription = null, tint = BookAmigoBrandColors.PrimaryNavy)
                                Text(
                                    text = strings.languageSectionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val options = settings?.preferences?.supportedLanguages.takeIf { !it.isNullOrEmpty() }
                                    ?: listOf(
                                        com.bookamigo.shared.model.AgentLanguageOptionDto("en", "English"),
                                        com.bookamigo.shared.model.AgentLanguageOptionDto("te", "తెలుగు (Telugu)"),
                                    )
                                options.forEach { opt ->
                                    val selected = preferredLanguage == opt.code
                                    FilterChip(
                                        selected = selected,
                                        onClick = { persistAppLanguage(opt.code) },
                                        label = { Text(opt.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                            selectedLabelColor = BookAmigoBrandColors.White,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Partner Management Shortcuts & Payment Support
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Partner Shortcuts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            ShortcutButton(Icons.Default.Build, "Service Settings (${profile?.activeServicesCount ?: 0} active, ${profile?.coverageRadiusKm ?: 10} km)", onOpenServiceSettings)
                            ShortcutButton(Icons.Default.CalendarMonth, "Availability & Weekly Schedule", onOpenAvailability)
                            ShortcutButton(Icons.Default.AccountBalanceWallet, "Earnings & Payouts", onOpenEarnings)
                            ShortcutButton(Icons.Default.EmojiEvents, "Professional Rewards", onOpenRewards)
                            ShortcutButton(Icons.Default.AddCircle, "Additional Work Proposals", onOpenAdditionalWork)
                            ShortcutButton(Icons.Default.SupportAgent, "Payment Support Assistant", onOpenPaymentSupport)
                        }
                    }
                }

                // 5. Notification Preferences
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Notifications, contentDescription = null, tint = BookAmigoBrandColors.PrimaryNavy)
                                    Text(
                                        text = strings.notificationsSectionTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                }
                                TextButton(onClick = { openNotificationSettings() }) {
                                    Text(if (osPushEnabled) "OS On" else "Enable OS")
                                }
                            }
                            PreferenceToggleRow("Job Requests & Booking Updates", prefBooking, !savingPreferences) {
                                persistNotificationToggles(booking = it)
                            }
                            PreferenceToggleRow("Customer Chat Messages", prefChat, !savingPreferences) {
                                persistNotificationToggles(chat = it)
                            }
                            PreferenceToggleRow("Rewards & Milestone Alerts", prefRewards, !savingPreferences) {
                                persistNotificationToggles(rewards = it)
                            }
                            PreferenceToggleRow("Platform Announcements", prefMarketing, !savingPreferences) {
                                persistNotificationToggles(marketing = it)
                            }
                        }
                    }
                }

                // 6. Security & Legal
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = BookAmigoBrandColors.PrimaryNavy)
                                Text(
                                    text = strings.securitySectionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                            Text(
                                text = "Firebase Phone OTP: ${if (security?.phoneOtpEnabled != false) "Active" else "Pending"} • Password Login: ${if (security?.passwordConfigured == true) "Configured" else "Not set"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                            Text(
                                text = security?.roleLockNote ?: "Role and verified phone changes require server authorization.",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                            OutlinedButton(onClick = onOpenForgotPassword, modifier = Modifier.fillMaxWidth()) {
                                Text("Reset / Update Password via Mobile OTP")
                            }

                            HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle)

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = BookAmigoBrandColors.PrimaryNavy)
                                Text(
                                    text = strings.legalSectionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                            Text(
                                text = if (!legal?.termsVersion.isNullOrBlank()) {
                                    "Accepted Terms v${legal?.termsVersion} & Privacy v${legal?.privacyVersion ?: "-"}"
                                } else {
                                    "No legal acceptance version recorded yet."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { showTermsModal = true }, modifier = Modifier.weight(1f)) {
                                    Text("Terms")
                                }
                                OutlinedButton(onClick = { showPrivacyModal = true }, modifier = Modifier.weight(1f)) {
                                    Text("Privacy")
                                }
                            }
                        }
                    }
                }

                // 7. Distinct Logout vs Account Deletion Boundary
                item {
                    OutlinedButton(
                        onClick = { if (!loggingOut) showLogoutConfirm = true },
                        enabled = !loggingOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoBrandColors.Error),
                        border = BorderStroke(1.5.dp, BookAmigoBrandColors.Error),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (loggingOut) "Signing out..." else strings.logoutLabel, fontWeight = FontWeight.Bold)
                    }
                }

                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.Error.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, tint = BookAmigoBrandColors.Error)
                                Text(
                                    text = "Account Deletion Policy",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.Error,
                                )
                            }
                            Text(
                                text = settings?.accountDeletion?.note
                                    ?: "Account deletion is blocked if active bookings exist and retains financial/audit records under BookAmigo compliance rules.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                            TextButton(
                                onClick = { if (!deletingAccount) showDeleteConfirm = true },
                                colors = ButtonDefaults.textButtonColors(contentColor = BookAmigoBrandColors.Error),
                            ) {
                                Text(if (deletingAccount) "Deleting..." else strings.deleteAccountLabel, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTermsModal || showPrivacyModal) {
        val doc = if (showTermsModal) legalDocs?.terms else legalDocs?.privacy
        AlertDialog(
            onDismissRequest = {
                showTermsModal = false
                showPrivacyModal = false
            },
            title = {
                Text(doc?.title ?: if (showTermsModal) "Terms & Conditions" else "Privacy Policy")
            },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    doc?.let { d ->
                        item {
                            Text("Version ${d.version} • Updated ${d.lastUpdated}", style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                        }
                        items(d.paragraphs.size) { idx ->
                            Text(d.paragraphs[idx], style = MaterialTheme.typography.bodySmall)
                        }
                    } ?: item {
                        Text("Legal document text could not be fetched right now. Please check your connection and retry.")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTermsModal = false; showPrivacyModal = false }) { Text("Close") }
            },
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { if (!loggingOut) showLogoutConfirm = false },
            title = { Text("Log out of BookAmigo?") },
            text = { Text("Your active session token on this device will be revoked cleanly. You will stay registered as a BookAmigo Partner.") },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }, enabled = !loggingOut) { Text("Cancel") }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (loggingOut) return@TextButton
                        loggingOut = true
                        scope.launch {
                            apiClient.logout()
                            showLogoutConfirm = false
                            onLoggedOut()
                        }
                    },
                    enabled = !loggingOut,
                ) { Text("Log Out", color = BookAmigoBrandColors.Error, fontWeight = FontWeight.Bold) }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!deletingAccount) showDeleteConfirm = false },
            title = { Text("Permanently delete account?") },
            text = {
                Text(
                    "This action removes personal account access and is blocked if you have active or ongoing bookings. Financial and compliance records remain retained as required by law."
                )
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }, enabled = !deletingAccount) { Text("Keep Account") }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (deletingAccount) return@TextButton
                        deletingAccount = true
                        scope.launch {
                            when (val res = apiClient.deleteAccount()) {
                                is ApiResult.Success -> {
                                    apiClient.logout()
                                    showDeleteConfirm = false
                                    onAccountDeleted()
                                }
                                is ApiResult.Error -> {
                                    showDeleteConfirm = false
                                    if (isSessionFailureCode(res.code)) {
                                        onSessionExpired()
                                    } else {
                                        errorMessage = res.message
                                    }
                                }
                            }
                            deletingAccount = false
                        }
                    },
                    enabled = !deletingAccount,
                ) { Text("Delete Account", color = BookAmigoBrandColors.Error, fontWeight = FontWeight.Bold) }
            },
        )
    }
}

@Composable
private fun ShortcutButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = BookAmigoBrandColors.PrimaryNavy, modifier = Modifier.size(18.dp))
            Text(label, color = BookAmigoBrandColors.PrimaryNavy, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = BookAmigoBrandColors.PrimaryText,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = BookAmigoBrandColors.White,
                checkedTrackColor = BookAmigoBrandColors.PrimaryNavy,
            ),
        )
    }
}

@Composable
private fun SettingsMessageCard(title: String, body: String, isError: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isError) BookAmigoBrandColors.Error.copy(alpha = 0.08f) else BookAmigoBrandColors.Success.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, if (isError) BookAmigoBrandColors.Error.copy(alpha = 0.4f) else BookAmigoBrandColors.Success.copy(alpha = 0.4f)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isError) BookAmigoBrandColors.Error else BookAmigoBrandColors.Success,
            )
            Text(text = body, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.PrimaryText)
        }
    }
}
