package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AgentJobRequestCardDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.network.BookingRealtimeManager
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

enum class AgentJobRequestsTab(val apiKey: String, val label: String) {
    NEW("NEW", "New Requests"),
    ACCEPTED("ACCEPTED", "Accepted"),
    ACTIVE("ACTIVE", "Active"),
    COMPLETED("COMPLETED", "Completed"),
    DECLINED("DECLINED", "Declined"),
}

internal fun tabFromKey(key: String): AgentJobRequestsTab =
    AgentJobRequestsTab.entries.firstOrNull { it.apiKey.equals(key, ignoreCase = true) }
        ?: AgentJobRequestsTab.NEW

/**
 * Screen 11 — Job Requests.
 *
 * Receives live Customer-created bookings from the shared BookAmigo backend via Supabase Realtime
 * and FCM notifications, lets the Agent filter requests across tabs, inspect details safely,
 * accept atomically (`POST /agent/jobs/{id}/accept`), or decline cleanly with a reason.
 */
@Composable
fun AgentJobRequestsScreen(
    apiClient: BookAmigoApiClient,
    initialTab: String = "NEW",
    focusBookingId: String? = null,
    refreshSignal: Int = 0,
    onBack: () -> Unit,
    onOpenJobDetail: (bookingId: String) -> Unit = {},
    onAcceptedOpenActiveJob: (bookingId: String) -> Unit = {},
    onOpenChat: (bookingId: String) -> Unit,
    onTabChanged: (String) -> Unit = {},
    onRequestsChanged: () -> Unit = {},
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val realtimeManager = remember(apiClient) { BookingRealtimeManager(apiClient) }

    var activeTab by remember(initialTab) { mutableStateOf(tabFromKey(initialTab)) }
    var requests by remember { mutableStateOf<List<AgentJobRequestCardDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var bannerMessage by remember { mutableStateOf<String?>(null) }

    var actionInFlightBookingId by remember { mutableStateOf<String?>(null) }
    var declineDialogRequest by remember { mutableStateOf<AgentJobRequestCardDto?>(null) }
    var declineReasonInput by remember { mutableStateOf("") }
    var detailPreviewRequest by remember { mutableStateOf<AgentJobRequestCardDto?>(null) }
    var reviewBookingId by remember { mutableStateOf<String?>(null) }

    suspend fun loadRequests(tab: AgentJobRequestsTab, silent: Boolean) {
        if (!silent) isLoading = true else isRefreshing = true
        when (val res = apiClient.getAgentRequests(tab = tab.apiKey, page = 1, limit = 30)) {
            is ApiResult.Success -> {
                requests = res.data.requests
                errorMessage = null
                if (!focusBookingId.isNullOrBlank() && detailPreviewRequest == null) {
                    val matched = res.data.requests.firstOrNull { it.bookingId == focusBookingId }
                    if (matched != null) detailPreviewRequest = matched
                }
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) {
                    onSessionExpired()
                } else {
                    errorMessage = res.message
                }
            }
        }
        isLoading = false
        isRefreshing = false
    }

    LaunchedEffect(activeTab, refreshSignal) {
        loadRequests(activeTab, silent = requests.isNotEmpty() && refreshSignal > 0)
    }

    LaunchedEffect(realtimeManager, activeTab) {
        realtimeManager.observeAgentLiveEvents(fallbackSyncMs = 12_000L).collect {
            loadRequests(activeTab, silent = true)
        }
    }

    fun performAccept(req: AgentJobRequestCardDto) {
        if (actionInFlightBookingId != null) return
        actionInFlightBookingId = req.bookingId
        errorMessage = null
        bannerMessage = null
        scope.launch {
            when (val res = apiClient.acceptJob(req.bookingId)) {
                is ApiResult.Success -> {
                    bannerMessage = "Job accepted (${req.reference.ifBlank { req.bookingId.take(8) }})."
                    detailPreviewRequest = null
                    onRequestsChanged()
                    onAcceptedOpenActiveJob(req.bookingId)
                }
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) {
                        onSessionExpired()
                    } else {
                        errorMessage = if (res.code.contains("409") || res.message.contains("already", ignoreCase = true)) {
                            "This job request is no longer available or has already been claimed."
                        } else {
                            res.message
                        }
                        loadRequests(activeTab, silent = true)
                    }
                }
            }
            actionInFlightBookingId = null
        }
    }

    fun performDecline(req: AgentJobRequestCardDto, reason: String) {
        if (actionInFlightBookingId != null) return
        actionInFlightBookingId = req.bookingId
        errorMessage = null
        bannerMessage = null
        scope.launch {
            when (val res = apiClient.rejectJob(req.bookingId, reason.trim().ifBlank { null })) {
                is ApiResult.Success -> {
                    bannerMessage = "Request ${req.reference.ifBlank { req.bookingId.take(8) }} declined."
                    declineDialogRequest = null
                    declineReasonInput = ""
                    detailPreviewRequest = null
                    onRequestsChanged()
                    loadRequests(activeTab, silent = true)
                }
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) {
                        onSessionExpired()
                    } else {
                        errorMessage = res.message
                        loadRequests(activeTab, silent = true)
                    }
                }
            }
            actionInFlightBookingId = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
        ) {
            // Top Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = BookAmigoBrandColors.White,
                shadowElevation = 2.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Dashboard",
                                    tint = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                            BookAmigoLogo(size = 28.dp)
                            Column {
                                Text(
                                    text = "Job Requests",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                                Text(
                                    text = "Live customer bookings matching your services",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                )
                            }
                        }

                        IconButton(
                            onClick = { scope.launch { loadRequests(activeTab, silent = false) } },
                            enabled = !isRefreshing && !isLoading,
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh job requests",
                                    tint = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                        }
                    }

                    // Filter Tabs Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AgentJobRequestsTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            Surface(
                                modifier = Modifier.clickable {
                                    if (activeTab != tab) {
                                        activeTab = tab
                                        onTabChanged(tab.apiKey)
                                        bannerMessage = null
                                        errorMessage = null
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.LightBackground,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.BorderSubtle,
                                ),
                            ) {
                                Text(
                                    text = tab.label,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.PrimaryText,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle)
                }
            }

            if (!bannerMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = BookAmigoBrandColors.Success.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, BookAmigoBrandColors.Success.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = bannerMessage.orEmpty(),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoBrandColors.Success,
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = BookAmigoBrandColors.Error.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoBrandColors.Error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { scope.launch { loadRequests(activeTab, silent = false) } }) {
                            Text("Retry", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                        Text(
                            text = "Loading ${activeTab.label.lowercase()}...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                }
            } else if (requests.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.WorkOutline,
                                contentDescription = null,
                                tint = BookAmigoBrandColors.SecondaryGold,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "No ${activeTab.label.lowercase()} found",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = when (activeTab) {
                                    AgentJobRequestsTab.NEW -> "Make sure your status is Online on the Dashboard. Eligible customer bookings appear automatically."
                                    AgentJobRequestsTab.ACCEPTED -> "Accepted bookings waiting to start will appear here."
                                    AgentJobRequestsTab.ACTIVE -> "Jobs currently in progress appear here."
                                    AgentJobRequestsTab.COMPLETED -> "Your completed customer jobs will appear here."
                                    AgentJobRequestsTab.DECLINED -> "Declined or expired requests appear here for reference."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(requests, key = { it.bookingId + (it.offerId ?: "") }) { req ->
                        val isHighlighted = !focusBookingId.isNullOrBlank() && req.bookingId == focusBookingId
                        JobRequestCard(
                            request = req,
                            tab = activeTab,
                            highlighted = isHighlighted,
                            actionBusy = actionInFlightBookingId == req.bookingId,
                            anyActionBusy = actionInFlightBookingId != null,
                            onInspectDetails = {
                                if (activeTab == AgentJobRequestsTab.ACCEPTED || activeTab == AgentJobRequestsTab.ACTIVE) {
                                    onAcceptedOpenActiveJob(req.bookingId)
                                } else {
                                    onOpenJobDetail(req.bookingId)
                                }
                            },
                            onAccept = { performAccept(req) },
                            onDecline = {
                                declineReasonInput = ""
                                declineDialogRequest = req
                            },
                            onOpenChat = { onOpenChat(req.bookingId) },
                            onViewCustomerReview = { reviewBookingId = req.bookingId },
                        )
                    }
                }
            }
        }
    }

    // Request Details Preview Modal (before Screen 12 full workflow)
    val preview = detailPreviewRequest
    if (preview != null) {
        AlertDialog(
            onDismissRequest = { if (actionInFlightBookingId == null) detailPreviewRequest = null },
            containerColor = BookAmigoBrandColors.White,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = preview.categoryName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.SecondaryGold,
                    )
                    Text(
                        text = preview.serviceName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailRow("Reference", preview.reference.ifBlank { preview.bookingId.take(8).uppercase() })
                    DetailRow("Customer", preview.customerDisplayName)
                    DetailRow("Schedule", formatIsoToIstShort(preview.scheduledAt))
                    DetailRow("Duration", "${preview.durationMins} mins")
                    DetailRow(
                        "Area",
                        buildString {
                            append(preview.areaSummary.ifBlank { "Shared after acceptance" })
                            if (preview.distanceKm != null) append(" (${preview.distanceKm} km)")
                        },
                    )
                    DetailRow("Estimated Earning", formatInrFromPaise(preview.estimatedEarningPaise))
                    if (!preview.expiresAt.isNullOrBlank() && activeTab == AgentJobRequestsTab.NEW) {
                        DetailRow("Respond By", formatIsoToIstShort(preview.expiresAt))
                    }
                    if (!preview.notes.isNullOrBlank()) {
                        DetailRow("Customer Notes", preview.notes.orEmpty())
                    }
                }
            },
            confirmButton = {
                if (activeTab == AgentJobRequestsTab.NEW) {
                    Button(
                        onClick = { performAccept(preview) },
                        enabled = actionInFlightBookingId == null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoBrandColors.PrimaryNavy,
                            contentColor = BookAmigoBrandColors.White,
                        ),
                    ) {
                        Text(if (actionInFlightBookingId == preview.bookingId) "Accepting..." else "Accept Job")
                    }
                } else {
                    TextButton(onClick = { detailPreviewRequest = null }) {
                        Text("Close", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                if (activeTab == AgentJobRequestsTab.NEW) {
                    TextButton(
                        onClick = {
                            detailPreviewRequest = null
                            declineReasonInput = ""
                            declineDialogRequest = preview
                        },
                        enabled = actionInFlightBookingId == null,
                    ) {
                        Text("Decline", color = BookAmigoBrandColors.Error, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
        )
    }

    // Decline Confirmation & Optional Reason Dialog
    val declining = declineDialogRequest
    if (declining != null) {
        val quickReasons = listOf("Schedule conflict", "Too far away", "Unavailable right now")
        AlertDialog(
            onDismissRequest = { if (actionInFlightBookingId == null) declineDialogRequest = null },
            containerColor = BookAmigoBrandColors.White,
            title = {
                Text(
                    text = "Decline Job Request?",
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${declining.serviceName} (${declining.reference}) will be reassigned to the next eligible service partner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        quickReasons.forEach { preset ->
                            Surface(
                                modifier = Modifier.clickable { declineReasonInput = preset },
                                shape = RoundedCornerShape(50),
                                color = if (declineReasonInput == preset) BookAmigoBrandColors.GoldTintSurface else BookAmigoBrandColors.LightBackground,
                                border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                            ) {
                                Text(
                                    text = preset,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = declineReasonInput,
                        onValueChange = { declineReasonInput = it.take(200) },
                        label = { Text("Reason (optional)") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { performDecline(declining, declineReasonInput) },
                    enabled = actionInFlightBookingId == null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BookAmigoBrandColors.Error,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(if (actionInFlightBookingId == declining.bookingId) "Declining..." else "Confirm Decline")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { declineDialogRequest = null },
                    enabled = actionInFlightBookingId == null,
                ) {
                    Text("Keep Request", color = BookAmigoBrandColors.PrimaryNavy)
                }
            },
        )
    }

    reviewBookingId?.let { bid ->
        AgentCustomerReviewDialog(
            bookingId = bid,
            apiClient = apiClient,
            onDismiss = { reviewBookingId = null },
            onSessionExpired = onSessionExpired,
        )
    }
}

@Composable
private fun JobRequestCard(
    request: AgentJobRequestCardDto,
    tab: AgentJobRequestsTab,
    highlighted: Boolean,
    actionBusy: Boolean,
    anyActionBusy: Boolean,
    onInspectDetails: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenChat: () -> Unit,
    onViewCustomerReview: () -> Unit = {},
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspectDetails),
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) BookAmigoBrandColors.GoldTintSurface else BookAmigoBrandColors.White,
        border = BorderStroke(
            width = if (highlighted || tab == AgentJobRequestsTab.NEW) 1.5.dp else 1.dp,
            color = if (highlighted) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
        ),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = BookAmigoBrandColors.PrimaryNavy,
                        ) {
                            Text(
                                text = request.categoryName,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.SecondaryGold,
                            )
                        }
                        if (request.reference.isNotBlank()) {
                            Text(
                                text = request.reference,
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    Text(
                        text = request.serviceName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInrFromPaise(request.estimatedEarningPaise),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.Success,
                    )
                    Text(
                        text = "Est. Payout",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
            }

            HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.7f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Person, null, tint = BookAmigoBrandColors.SecondaryText, modifier = Modifier.size(16.dp))
                    Text(
                        text = request.customerDisplayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AccessTime, null, tint = BookAmigoBrandColors.SecondaryText, modifier = Modifier.size(16.dp))
                    Text(
                        text = "${formatIsoToIstShort(request.scheduledAt)} • ${request.durationMins} mins",
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.LocationOn, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(16.dp))
                    Text(
                        text = buildString {
                            append(request.areaSummary.ifBlank { "Service area" })
                            if (request.distanceKm != null) append(" • ${request.distanceKm} km away")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.PrimaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!request.notes.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = BookAmigoBrandColors.LightBackground,
                ) {
                    Text(
                        text = "Note: ${request.notes}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.SecondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = BookAmigoBrandColors.GoldTintSurface,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                ) {
                    Text(
                        text = bookingStatusBadgeLabel(request.status),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
                if (!request.expiresAt.isNullOrBlank() && tab == AgentJobRequestsTab.NEW) {
                    Text(
                        text = "Expires ${formatIsoToIstShort(request.expiresAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoBrandColors.SecondaryGold,
                    )
                }
            }

            if (tab == AgentJobRequestsTab.NEW) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        enabled = !anyActionBusy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BookAmigoBrandColors.Error),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoBrandColors.Error),
                    ) {
                        Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Decline", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onAccept,
                        enabled = !anyActionBusy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoBrandColors.PrimaryNavy,
                            contentColor = BookAmigoBrandColors.White,
                        ),
                    ) {
                        if (actionBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = BookAmigoBrandColors.SecondaryGold,
                            )
                        } else {
                            Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (actionBusy) "Accepting..." else "Accept", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (tab == AgentJobRequestsTab.ACCEPTED || tab == AgentJobRequestsTab.ACTIVE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onInspectDetails,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoBrandColors.PrimaryNavy),
                    ) {
                        Text("Manage Job", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onOpenChat,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoBrandColors.SecondaryGold,
                            contentColor = BookAmigoBrandColors.PrimaryNavy,
                        ),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Chat", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (tab == AgentJobRequestsTab.COMPLETED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onInspectDetails,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                    ) {
                        Text("Job Summary", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onViewCustomerReview,
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoBrandColors.SecondaryGold,
                            contentColor = BookAmigoBrandColors.PrimaryNavy,
                        ),
                    ) {
                        Text(
                            text = if (request.hasCustomerReview && request.customerReviewRating != null) {
                                "View Review (${request.customerReviewRating} ★)"
                            } else {
                                "View Customer Review"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = BookAmigoBrandColors.SecondaryText,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = BookAmigoBrandColors.PrimaryText,
        )
    }
}
