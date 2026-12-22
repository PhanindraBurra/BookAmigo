package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AgentDashboardCountsDto
import com.bookamigo.shared.model.AgentDashboardResponse
import com.bookamigo.shared.model.AgentJobRequestCardDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.network.BookingRealtimeManager
import com.bookamigo.shared.platform.decodeImageBitmap
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin INR currency formatter safe across Android & iOS KMP targets.
 */
internal fun formatInrFromPaise(paise: Int): String {
    val safePaise = paise.coerceAtLeast(0)
    val wholeRupees = safePaise / 100
    val remPaise = safePaise % 100
    val raw = wholeRupees.toString()
    val grouped = formatIndianDigits(raw)
    return if (remPaise == 0) "₹$grouped" else "₹$grouped.${remPaise.toString().padStart(2, '0')}"
}

internal fun formatIndianDigits(digits: String): String {
    if (digits.length <= 3) return digits
    val last3 = digits.takeLast(3)
    val prefix = digits.dropLast(3)
    val pairs = prefix.reversed().chunked(2).joinToString(",").reversed()
    return "$pairs,$last3"
}

/**
 * Formats an ISO-8601 UTC/offset timestamp into concise IST display text (`DD Mon • h:mm AM/PM`).
 */
internal fun formatIsoToIstShort(iso: String?): String {
    val trimmed = iso?.trim().orEmpty()
    if (trimmed.length < 16) return trimmed.ifBlank { "Scheduled" }
    val year = trimmed.substring(0, 4).toIntOrNull() ?: return trimmed
    val month = trimmed.substring(5, 7).toIntOrNull() ?: return trimmed
    val day = trimmed.substring(8, 10).toIntOrNull() ?: return trimmed
    val hour = trimmed.substring(11, 13).toIntOrNull() ?: return trimmed
    val minute = trimmed.substring(14, 16).toIntOrNull() ?: return trimmed

    val isUtc = trimmed.endsWith("Z", ignoreCase = true) || trimmed.endsWith("+00:00")
    var totalMinutes = hour * 60 + minute + if (isUtc) 330 else 0
    var adjDay = day
    var adjMonth = month
    var adjYear = year
    if (totalMinutes >= 24 * 60) {
        totalMinutes -= 24 * 60
        adjDay += 1
        val dim = daysInMonth(adjYear, adjMonth)
        if (adjDay > dim) {
            adjDay = 1
            adjMonth += 1
            if (adjMonth > 12) {
                adjMonth = 1
                adjYear += 1
            }
        }
    }
    val istHour24 = totalMinutes / 60
    val istMin = totalMinutes % 60
    val amPm = if (istHour24 < 12) "AM" else "PM"
    val hour12 = when {
        istHour24 == 0 -> 12
        istHour24 > 12 -> istHour24 - 12
        else -> istHour24
    }
    val monthLabel = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        .getOrElse(adjMonth - 1) { "" }
    return "$adjDay $monthLabel • $hour12:${istMin.toString().padStart(2, '0')} $amPm"
}

private fun daysInMonth(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
    else -> 30
}

internal fun agentApprovalBadgeText(status: String): String = when (status.uppercase()) {
    "APPROVED" -> "Verified Partner"
    "UNDER_REVIEW", "SUBMITTED", "PENDING" -> "Verification Pending"
    "REJECTED" -> "Action Required"
    else -> status.replace('_', ' ')
}

internal fun bookingStatusBadgeLabel(status: String): String = when (status.uppercase()) {
    "AWAITING_AGENT", "PENDING" -> "New Request"
    "ACCEPTED", "CONFIRMED" -> "Accepted"
    "ASSIGNED", "ON_THE_WAY" -> "On the Way"
    "ARRIVED" -> "Arrived"
    "IN_PROGRESS" -> "In Progress"
    "COMPLETED" -> "Completed"
    "CANCELLED" -> "Cancelled"
    "REJECTED" -> "Declined"
    else -> status.replace('_', ' ')
}

/**
 * Screen 10 — Agent Dashboard.
 *
 * Displays live authenticated Agent metrics, Online/Offline availability backed by
 * `PUT /agent/online-status`, today's backend-calculated INR earnings, clickable booking overview
 * summary cards, real-time incoming request previews, active job resume banner, and shortcuts.
 */
@Composable
fun AgentDashboardScreen(
    apiClient: BookAmigoApiClient,
    fallbackVerificationStatus: String? = null,
    refreshSignal: Int = 0,
    onDashboardCountsUpdated: (AgentDashboardCountsDto) -> Unit = {},
    onOpenRequests: (tab: String, focusBookingId: String?) -> Unit,
    onOpenJobDetail: (bookingId: String) -> Unit = { id -> onOpenRequests("NEW", id) },
    onOpenActiveJob: (bookingId: String) -> Unit = { id -> onOpenRequests("ACTIVE", id) },
    onOpenAvailability: () -> Unit,
    onOpenServiceSettings: () -> Unit = {},
    onOpenEarnings: () -> Unit,
    onOpenRewards: () -> Unit = {},
    onOpenAdditionalWork: () -> Unit = {},
    onOpenPaymentSupport: () -> Unit = {},
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenReviews: () -> Unit = {},
    onOnlineStatusChanged: (Boolean) -> Unit = {},
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val realtimeManager = remember(apiClient) { BookingRealtimeManager(apiClient) }

    var dashboard by remember { mutableStateOf<AgentDashboardResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var isUpdatingAvailability by remember { mutableStateOf(false) }
    var availabilityError by remember { mutableStateOf<String?>(null) }
    var confirmedOnline by remember { mutableStateOf(false) }
    var showWorkTypeDialog by remember { mutableStateOf(false) }

    var avatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var loadedAvatarUrl by remember { mutableStateOf<String?>(null) }

    suspend fun loadDashboard(silent: Boolean) {
        if (!silent && dashboard == null) isLoading = true else isRefreshing = true
        when (val res = apiClient.getAgentDashboard()) {
            is ApiResult.Success -> {
                dashboard = res.data
                confirmedOnline = res.data.agent.isOnline
                loadError = null
                onDashboardCountsUpdated(res.data.counts)
                val photoUrl = res.data.agent.profilePhotoUrl
                if (!photoUrl.isNullOrBlank() && photoUrl != loadedAvatarUrl) {
                    loadedAvatarUrl = photoUrl
                    val bytes = apiClient.fetchMediaBytes(photoUrl)
                    avatarBitmap = bytes?.let { decodeImageBitmap(it) }
                }
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) {
                    onSessionExpired()
                } else {
                    loadError = res.message
                }
            }
        }
        isLoading = false
        isRefreshing = false
    }

    LaunchedEffect(refreshSignal) {
        loadDashboard(silent = dashboard != null)
    }

    LaunchedEffect(realtimeManager) {
        realtimeManager.observeAgentLiveEvents(fallbackSyncMs = 12_000L).collect {
            loadDashboard(silent = true)
        }
    }

    fun toggleAvailability(nextOnline: Boolean) {
        if (isUpdatingAvailability || nextOnline == confirmedOnline) return
        val previous = confirmedOnline
        availabilityError = null
        isUpdatingAvailability = true
        scope.launch {
            when (val res = apiClient.updateAgentOnlineStatus(nextOnline)) {
                is ApiResult.Success -> {
                    confirmedOnline = res.data.isOnline
                    dashboard = dashboard?.let { current ->
                        current.copy(
                            agent = current.agent.copy(
                                isOnline = res.data.isOnline,
                                availabilityUpdatedAt = res.data.availabilityUpdatedAt,
                            )
                        )
                    }
                    onOnlineStatusChanged(res.data.isOnline)
                    loadDashboard(silent = true)
                }
                is ApiResult.Error -> {
                    confirmedOnline = previous
                    if (isSessionFailureCode(res.code)) {
                        onSessionExpired()
                    } else {
                        availabilityError = res.message
                    }
                }
            }
            isUpdatingAvailability = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (isLoading && dashboard == null) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BookAmigoLogo(size = 56.dp)
                Spacer(Modifier.height(14.dp))
                CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Loading your Agent dashboard...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }
            return@Box
        }

        val current = dashboard
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // A. Header Section
            item {
                DashboardHeaderCard(
                    firstName = current?.agent?.firstName ?: "Partner",
                    verificationStatus = current?.agent?.verificationStatus ?: fallbackVerificationStatus ?: "PENDING",
                    unreadNotifications = current?.counts?.unreadNotifications ?: 0,
                    avatarBitmap = avatarBitmap,
                    isOnline = confirmedOnline,
                    isRefreshing = isRefreshing,
                    onRefresh = { scope.launch { loadDashboard(silent = false) } },
                    onOpenNotifications = onOpenNotifications,
                    onOpenProfile = onOpenProfile,
                )
            }

            // Network / API error banner without wiping existing data
            if (!loadError.isNullOrBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = BookAmigoBrandColors.Error.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = loadError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.Error,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { scope.launch { loadDashboard(silent = false) } }) {
                                Text("Retry", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // B. Agent Availability Card
            item {
                AvailabilityControlCard(
                    isOnline = confirmedOnline,
                    isUpdating = isUpdatingAvailability,
                    verificationStatus = current?.agent?.verificationStatus ?: fallbackVerificationStatus ?: "PENDING",
                    errorMessage = availabilityError,
                    coverageRadiusKm = current?.agent?.coverageRadiusKm ?: 10,
                    activeServicesCount = current?.agent?.activeServicesCount ?: 0,
                    onToggle = { toggleAvailability(it) },
                )
            }

            // B2. Work Type & Change Request Card
            item {
                WorkTypeDashboardCard(
                    workTypeState = current?.workType,
                    fallbackWorkTypeCode = current?.agent?.workType ?: "SERVICE_TO_SERVICE",
                    fallbackWorkTypeLabel = current?.agent?.workTypeLabel ?: "Service-to-Service",
                    onChangeRequested = { showWorkTypeDialog = true },
                    onCancelPending = { requestId ->
                        scope.launch {
                            when (val res = apiClient.cancelAgentWorkTypeRequest(requestId)) {
                                is ApiResult.Success -> loadDashboard(silent = true)
                                is ApiResult.Error -> loadError = res.message
                            }
                        }
                    },
                )
            }

            // C. Today's Earnings Summary
            item {
                EarningsSummaryCard(
                    todayPaise = current?.earnings?.todayPaise ?: 0,
                    totalPaidPaise = current?.earnings?.totalPaidPaise ?: 0,
                    pendingPayoutPaise = current?.earnings?.pendingPayoutPaise ?: 0,
                    dateLabel = current?.earnings?.dateLabel ?: "Today",
                    note = current?.earnings?.note.orEmpty(),
                    onOpenEarnings = onOpenEarnings,
                )
            }

            // D. Booking Overview Cards
            item {
                BookingOverviewGrid(
                    counts = current?.counts ?: AgentDashboardCountsDto(),
                    onOpenRequests = onOpenRequests,
                )
            }

            // D2. My Reviews Compact Summary Card
            item {
                MyReviewsSummaryCard(
                    reviewsSummary = current?.reviewsSummary,
                    onOpenReviews = onOpenReviews,
                )
            }

            // F. Active Job Preview (if accepted / active job exists)
            val activeJob = current?.activeJob
            if (activeJob != null) {
                item {
                    ActiveJobPreviewCard(
                        job = activeJob,
                        onContinueJob = { onOpenActiveJob(activeJob.bookingId) },
                    )
                }
            }

            // E. Incoming Booking Preview
            item {
                IncomingRequestsPreviewSection(
                    requests = current?.latestRequests.orEmpty(),
                    isOnline = confirmedOnline,
                    onViewAll = { onOpenRequests("NEW", null) },
                    onOpenRequest = { req -> onOpenJobDetail(req.bookingId) },
                )
            }

            // G. Quick Actions Section
            item {
                QuickActionsCard(
                    newRequestsCount = current?.counts?.newRequests ?: 0,
                    onOpenRequests = { onOpenRequests("NEW", null) },
                    onOpenAvailability = onOpenAvailability,
                    onOpenServiceSettings = onOpenServiceSettings,
                    onOpenEarnings = onOpenEarnings,
                    onOpenRewards = onOpenRewards,
                    onOpenAdditionalWork = onOpenAdditionalWork,
                    onOpenPaymentSupport = onOpenPaymentSupport,
                    onOpenProfile = onOpenProfile,
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showWorkTypeDialog) {
        WorkTypeChangeRequestDialog(
            apiClient = apiClient,
            initialActiveCode = dashboard?.workType?.activeWorkType
                ?: dashboard?.agent?.workType
                ?: "SERVICE_TO_SERVICE",
            onDismiss = { showWorkTypeDialog = false },
            onRequestChanged = { scope.launch { loadDashboard(silent = true) } },
            onSessionExpired = onSessionExpired,
        )
    }
}

@Composable
private fun DashboardHeaderCard(
    firstName: String,
    verificationStatus: String,
    unreadNotifications: Int,
    avatarBitmap: ImageBitmap?,
    isOnline: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BookAmigoLogo(size = 34.dp)
                    Column {
                        Text(
                            text = "BookAmigo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isOnline) BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryText),
                            )
                            Text(
                                text = agentApprovalBadgeText(verificationStatus),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (verificationStatus.equals("APPROVED", ignoreCase = true)) {
                                    BookAmigoBrandColors.Success
                                } else {
                                    BookAmigoBrandColors.SecondaryGold
                                },
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh dashboard",
                                tint = BookAmigoBrandColors.PrimaryNavy,
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.semantics { contentDescription = "Open notifications" },
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge(
                                        containerColor = BookAmigoBrandColors.SecondaryGold,
                                        contentColor = BookAmigoBrandColors.PrimaryNavy,
                                    ) {
                                        Text(
                                            text = if (unreadNotifications > 99) "99+" else unreadNotifications.toString(),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = BookAmigoBrandColors.PrimaryNavy,
                            )
                        }
                    }

                    Spacer(Modifier.width(4.dp))

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(BookAmigoBrandColors.GoldTintSurface)
                            .border(1.5.dp, BookAmigoBrandColors.SecondaryGold, CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .semantics { contentDescription = "Open profile" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap,
                                contentDescription = "Agent photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(
                                text = firstName.firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.7f))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Hello, $firstName",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Manage your availability, job requests, and earnings in one place.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }
        }
    }
}

@Composable
private fun AvailabilityControlCard(
    isOnline: Boolean,
    isUpdating: Boolean,
    verificationStatus: String,
    errorMessage: String?,
    coverageRadiusKm: Int,
    activeServicesCount: Int,
    onToggle: (Boolean) -> Unit,
) {
    val isApproved = verificationStatus.equals("APPROVED", ignoreCase = true)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isOnline) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
        ),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isOnline) BookAmigoBrandColors.Success.copy(alpha = 0.14f) else BookAmigoBrandColors.LightBackground,
                            border = BorderStroke(
                                1.dp,
                                if (isOnline) BookAmigoBrandColors.Success else BookAmigoBrandColors.BorderSubtle,
                            ),
                        ) {
                            Text(
                                text = when {
                                    isUpdating -> "Updating..."
                                    isOnline -> "Online"
                                    else -> "Offline"
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isOnline) BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryText,
                            )
                        }
                        Text(
                            text = "Duty Status",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                    }
                    Text(
                        text = when {
                            isUpdating -> "Updating availability on BookAmigo server..."
                            !isApproved -> "Approval required before receiving new customer job offers."
                            isOnline -> "Receiving live requests • $activeServicesCount active services • ${coverageRadiusKm} km radius"
                            else -> "Paused for new offers. Your accepted and active jobs remain accessible."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }

                if (isUpdating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                } else {
                    Switch(
                        checked = isOnline,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = BookAmigoBrandColors.White,
                            checkedTrackColor = BookAmigoBrandColors.SecondaryGold,
                            uncheckedThumbColor = BookAmigoBrandColors.White,
                            uncheckedTrackColor = BookAmigoBrandColors.SecondaryText.copy(alpha = 0.45f),
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = BookAmigoBrandColors.Error.copy(alpha = 0.09f),
                ) {
                    Text(
                        text = "Availability update failed: $errorMessage",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.Error,
                    )
                }
            }
        }
    }
}

@Composable
private fun EarningsSummaryCard(
    todayPaise: Int,
    totalPaidPaise: Int,
    pendingPayoutPaise: Int,
    dateLabel: String,
    note: String,
    onOpenEarnings: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.PrimaryNavy,
        shadowElevation = 3.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "TODAY'S EARNINGS (${dateLabel.uppercase()})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.SecondaryGold,
                    )
                    Text(
                        text = formatInrFromPaise(todayPaise),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.White,
                    )
                }
                OutlinedButton(
                    onClick = onOpenEarnings,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoBrandColors.SecondaryGold),
                ) {
                    Text("Earnings", fontWeight = FontWeight.SemiBold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                EarningsSubMetric(
                    label = "Pending Manager Review",
                    value = formatInrFromPaise(pendingPayoutPaise),
                    modifier = Modifier.weight(1f),
                )
                EarningsSubMetric(
                    label = "Bank Credited",
                    value = formatInrFromPaise(totalPaidPaise),
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = note.ifBlank { "Your manager is reviewing your work and payment will be distributed to your bank account within your payout tenure." },
                style = MaterialTheme.typography.labelSmall,
                color = BookAmigoBrandColors.White.copy(alpha = 0.86f),
            )
        }
    }
}

@Composable
private fun EarningsSubMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = BookAmigoBrandColors.White.copy(alpha = 0.1f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.White.copy(alpha = 0.78f))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.SecondaryGold)
        }
    }
}

@Composable
private fun BookingOverviewGrid(
    counts: AgentDashboardCountsDto,
    onOpenRequests: (tab: String, focusBookingId: String?) -> Unit,
) {
    val cards = listOf(
        Triple("Today's Bookings", counts.todaysBookings.toString(), "ACCEPTED"),
        Triple("New Requests", counts.newRequests.toString(), "NEW"),
        Triple("Active Jobs", counts.activeJobs.toString(), "ACTIVE"),
        Triple("Completed Jobs", counts.completedJobs.toString(), "COMPLETED"),
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Bookings Overview",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BookAmigoBrandColors.PrimaryNavy,
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useFourColumns = maxWidth >= 600.dp
            if (useFourColumns) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    cards.forEach { (title, countText, tab) ->
                        OverviewMetricCard(
                            title = title,
                            countText = countText,
                            highlight = tab == "NEW" && counts.newRequests > 0,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenRequests(tab, null) },
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        cards.take(2).forEach { (title, countText, tab) ->
                            OverviewMetricCard(
                                title = title,
                                countText = countText,
                                highlight = tab == "NEW" && counts.newRequests > 0,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenRequests(tab, null) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        cards.drop(2).forEach { (title, countText, tab) ->
                            OverviewMetricCard(
                                title = title,
                                countText = countText,
                                highlight = false,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenRequests(tab, null) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewMetricCard(
    title: String,
    countText: String,
    highlight: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) BookAmigoBrandColors.GoldTintSurface else BookAmigoBrandColors.White,
        border = BorderStroke(
            width = if (highlight) 1.5.dp else 1.dp,
            color = if (highlight) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = countText,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (highlight) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.PrimaryText,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = BookAmigoBrandColors.SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = BookAmigoBrandColors.SecondaryGold,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun ActiveJobPreviewCard(
    job: AgentJobRequestCardDto,
    onContinueJob: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.5.dp, BookAmigoBrandColors.PrimaryNavy),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Active Job",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = BookAmigoBrandColors.GoldTintSurface,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold),
                ) {
                    Text(
                        text = bookingStatusBadgeLabel(job.status),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            }

            Text(
                text = "${job.categoryName} • ${job.serviceName}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = BookAmigoBrandColors.PrimaryText,
            )
            Text(
                text = "Ref ${job.reference.ifBlank { job.bookingId.take(8).uppercase() }} • ${formatIsoToIstShort(job.scheduledAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
            )
            if (job.areaSummary.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = BookAmigoBrandColors.SecondaryGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = job.areaSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                }
            }

            Button(
                onClick = onContinueJob,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BookAmigoBrandColors.SecondaryGold,
                    contentColor = BookAmigoBrandColors.PrimaryNavy,
                ),
            ) {
                Text("Continue Job", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun IncomingRequestsPreviewSection(
    requests: List<AgentJobRequestCardDto>,
    isOnline: Boolean,
    onViewAll: () -> Unit,
    onOpenRequest: (AgentJobRequestCardDto) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Incoming Job Requests",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                )
                TextButton(onClick = onViewAll) {
                    Text(
                        text = "View Requests",
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            }

            if (requests.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = BookAmigoBrandColors.LightBackground,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.WorkOutline,
                            contentDescription = null,
                            tint = BookAmigoBrandColors.SecondaryGold,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = if (isOnline) "No new booking requests right now" else "You are currently Offline",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                        Text(
                            text = if (isOnline) {
                                "New matching customer bookings will appear here automatically."
                            } else {
                                "Switch your status to Online above to receive matching customer bookings."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                }
            } else {
                requests.forEach { request ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRequest(request) },
                        shape = RoundedCornerShape(12.dp),
                        color = BookAmigoBrandColors.LightBackground,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${request.categoryName} • ${request.serviceName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formatInrFromPaise(request.estimatedEarningPaise),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.Success,
                                )
                            }
                            Text(
                                text = "Customer: ${request.customerDisplayName} • Ref ${request.reference}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Schedule, null, tint = BookAmigoBrandColors.SecondaryText, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = formatIsoToIstShort(request.scheduledAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookAmigoBrandColors.SecondaryText,
                                    )
                                }
                                val locLabel = buildString {
                                    append(request.areaSummary.ifBlank { "Service area" })
                                    if (request.distanceKm != null) append(" • ${request.distanceKm} km")
                                }
                                Text(
                                    text = locLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!request.expiresAt.isNullOrBlank()) {
                                Text(
                                    text = "Respond by ${formatIsoToIstShort(request.expiresAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BookAmigoBrandColors.SecondaryGold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionsCard(
    newRequestsCount: Int,
    onOpenRequests: () -> Unit,
    onOpenAvailability: () -> Unit,
    onOpenServiceSettings: () -> Unit,
    onOpenEarnings: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenAdditionalWork: () -> Unit,
    onOpenPaymentSupport: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BookAmigoBrandColors.PrimaryNavy,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionTile(
                    icon = Icons.Default.CheckCircle,
                    label = if (newRequestsCount > 0) "Requests ($newRequestsCount)" else "Job Requests",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenRequests,
                )
                QuickActionTile(
                    icon = Icons.Default.CalendarMonth,
                    label = "Availability",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAvailability,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionTile(
                    icon = Icons.Default.Build,
                    label = "Service Settings",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenServiceSettings,
                )
                QuickActionTile(
                    icon = Icons.Default.AccountBalanceWallet,
                    label = "Earnings",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenEarnings,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionTile(
                    icon = Icons.Default.EmojiEvents,
                    label = "Rewards",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenRewards,
                )
                QuickActionTile(
                    icon = Icons.Default.AddCircle,
                    label = "Extra Work",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAdditionalWork,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionTile(
                    icon = Icons.Default.Person,
                    label = "My Profile",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenProfile,
                )
                QuickActionTile(
                    icon = Icons.Default.SupportAgent,
                    label = "Payment Help",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPaymentSupport,
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = BookAmigoBrandColors.GoldTintSurface,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = BookAmigoBrandColors.PrimaryNavy, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = BookAmigoBrandColors.PrimaryNavy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Read-only Agent Earnings overview explaining Manager Review and tenure-based Bank disbursement,
 * displaying real today / pending review / bank-credited totals alongside completed jobs.
 */
@Composable
fun AgentEarningsSummaryScreen(
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var dashboard by remember { mutableStateOf<AgentDashboardResponse?>(null) }
    var completedJobs by remember { mutableStateOf<List<AgentJobRequestCardDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun loadEarnings() {
        isLoading = true
        errorMessage = null
        when (val dashRes = apiClient.getAgentDashboard()) {
            is ApiResult.Success -> dashboard = dashRes.data
            is ApiResult.Error -> {
                if (isSessionFailureCode(dashRes.code)) {
                    onSessionExpired()
                    isLoading = false
                    return
                }
                errorMessage = dashRes.message
            }
        }
        when (val reqRes = apiClient.getAgentRequests(tab = "COMPLETED", page = 1, limit = 30)) {
            is ApiResult.Success -> completedJobs = reqRes.data.requests
            is ApiResult.Error -> Unit
        }
        isLoading = false
    }

    LaunchedEffect(Unit) { loadEarnings() }

    val earnings = dashboard?.earnings
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = BookAmigoBrandColors.PrimaryNavy,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "YOUR EARNINGS OVERVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.SecondaryGold,
                            )
                            Text(
                                text = formatInrFromPaise(earnings?.todayPaise ?: 0),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.White,
                            )
                            Text(
                                text = "Today's completed work (${earnings?.dateLabel ?: "Today"})",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.White.copy(alpha = 0.8f),
                            )
                        }
                        IconButton(onClick = { scope.launch { loadEarnings() } }, enabled = !isLoading) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh earnings", tint = BookAmigoBrandColors.SecondaryGold)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EarningsSubMetric(
                            label = "Pending Manager Review",
                            value = formatInrFromPaise(earnings?.pendingPayoutPaise ?: 0),
                            modifier = Modifier.weight(1f),
                        )
                        EarningsSubMetric(
                            label = "Credited to Bank",
                            value = formatInrFromPaise(earnings?.totalPaidPaise ?: 0),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = BookAmigoBrandColors.GoldTintSurface,
                border = BorderStroke(1.5.dp, BookAmigoBrandColors.SecondaryGold),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Manager Review & Bank Payout Policy",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                    Text(
                        text = "Your manager is reviewing your completed work. You can track your earned booking totals here, and your approved total earnings will be distributed directly to your registered bank account within your payout tenure.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item { StatusAlertCard(message = errorMessage.orEmpty(), isError = true) }
        }

        if (isLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                }
            }
        } else {
            item {
                Text(
                    text = "Completed Jobs (${completedJobs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                )
            }
            if (completedJobs.isEmpty()) {
                item {
                    SectionCard(title = "No Completed Jobs Yet") {
                        Text(
                            text = "Completed customer bookings will appear here for manager review and bank disbursement.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                }
            } else {
                completedJobs.forEach { job ->
                    item(key = job.bookingId) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = BookAmigoBrandColors.White,
                            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${job.serviceName} • ${job.reference}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = formatInrFromPaise(job.estimatedEarningPaise),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.Success,
                                    )
                                }
                                DetailField("Scheduled", formatIsoToIstShort(job.scheduledAt))
                                DetailField("Payout Status", "Under Manager Review (Bank Tenure)", highlightGold = true)
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
            ) {
                Text("Back to Dashboard", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
            }
        }
    }
}
