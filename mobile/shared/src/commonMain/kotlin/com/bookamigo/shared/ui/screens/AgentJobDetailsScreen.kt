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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AgentJobDetailDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.network.BookingRealtimeManager
import com.bookamigo.shared.platform.AuthorizedMap
import com.bookamigo.shared.platform.openNavigation
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

/**
 * Pure helper mapping server error payloads into user-clear availability/conflict messages.
 */
internal fun mapDecisionErrorMessage(code: String, serverMessage: String): String {
    val upper = "$code $serverMessage".uppercase()
    return when {
        upper.contains("EXPIRED") -> "This job request has expired and can no longer be accepted."
        upper.contains("CANCELLED") -> "This booking was cancelled by the customer."
        upper.contains("SLOT_UNAVAILABLE") -> "You already have another confirmed booking overlapping this time slot."
        upper.contains("409") || upper.contains("JOB_NOT_AVAILABLE") || upper.contains("ALREADY") ->
            "This booking is no longer available or has already been claimed by another partner."
        else -> serverMessage.ifBlank { "Unable to complete your request. Please try again." }
    }
}

/**
 * Screen 12 — Job Details & Decisions.
 *
 * Fetches authoritative booking details from `GET /agent/jobs/{bookingId}`, enforces Customer
 * privacy (masked locality until acceptance), presents breakdown, schedule, and booking timeline,
 * and processes concurrency-safe Accept (navigating to Screen 13) or Decline decisions.
 */
@Composable
fun AgentJobDetailsScreen(
    bookingId: String,
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenChat: (bookingId: String) -> Unit,
    onOpenLocation: (bookingId: String) -> Unit = {},
    onOpenAdditionalWork: (bookingId: String) -> Unit = {},
    onAcceptedOpenActiveJob: (bookingId: String) -> Unit,
    onDeclinedReturnToRequests: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val realtimeManager = remember(apiClient) { BookingRealtimeManager(apiClient) }

    var detail by remember(bookingId) { mutableStateOf<AgentJobDetailDto?>(null) }
    var isLoading by remember(bookingId) { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var actionSuccess by remember { mutableStateOf<String?>(null) }
    var actionBusy by remember { mutableStateOf(false) }

    var showAcceptDialog by remember { mutableStateOf(false) }
    var showDeclineDialog by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var declineReason by remember { mutableStateOf("") }

    suspend fun loadDetail(silent: Boolean) {
        if (!silent && detail == null) isLoading = true else isRefreshing = true
        when (val res = apiClient.getAgentJobDetail(bookingId)) {
            is ApiResult.Success -> {
                detail = res.data.job
                loadError = null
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

    LaunchedEffect(bookingId) {
        loadDetail(silent = false)
    }

    LaunchedEffect(bookingId, realtimeManager) {
        realtimeManager.observeBookingLiveEvents(bookingId = bookingId, fallbackSyncMs = 10_000L).collect {
            loadDetail(silent = true)
        }
    }

    fun confirmAccept() {
        if (actionBusy) return
        actionBusy = true
        actionError = null
        scope.launch {
            when (val res = apiClient.acceptJob(bookingId)) {
                is ApiResult.Success -> {
                    showAcceptDialog = false
                    actionSuccess = "Booking accepted! Opening your active job workflow..."
                    loadDetail(silent = true)
                    actionBusy = false
                    onAcceptedOpenActiveJob(bookingId)
                }
                is ApiResult.Error -> {
                    showAcceptDialog = false
                    actionBusy = false
                    if (isSessionFailureCode(res.code)) {
                        onSessionExpired()
                    } else {
                        actionError = mapDecisionErrorMessage(res.code, res.message)
                        loadDetail(silent = true)
                    }
                }
            }
        }
    }

    fun confirmDecline() {
        if (actionBusy) return
        actionBusy = true
        actionError = null
        scope.launch {
            when (val res = apiClient.rejectJob(bookingId, declineReason.trim().ifBlank { null })) {
                is ApiResult.Success -> {
                    showDeclineDialog = false
                    actionBusy = false
                    onDeclinedReturnToRequests()
                }
                is ApiResult.Error -> {
                    showDeclineDialog = false
                    actionBusy = false
                    if (isSessionFailureCode(res.code)) {
                        onSessionExpired()
                    } else {
                        actionError = mapDecisionErrorMessage(res.code, res.message)
                        loadDetail(silent = true)
                    }
                }
            }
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
            // A. Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = BookAmigoBrandColors.White,
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                        BookAmigoLogo(size = 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Job Details",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            val jobRef = detail?.reference ?: "BA-${bookingId.takeLast(6).uppercase()}"
                            Text(
                                text = "$jobRef • ${bookingStatusBadgeLabel(detail?.status ?: "AWAITING_AGENT")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { scope.launch { loadDetail(silent = false) } }, enabled = !isRefreshing && !isLoading) {
                            if (isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh booking details", tint = BookAmigoBrandColors.PrimaryNavy)
                            }
                        }
                        IconButton(onClick = onOpenSupport) {
                            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Support", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                    }
                }
            }

            if (isLoading && detail == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                        Text("Loading authoritative booking details...", style = MaterialTheme.typography.bodyMedium, color = BookAmigoBrandColors.SecondaryText)
                    }
                }
                return@Column
            }

            if (detail == null && !loadError.isNullOrBlank()) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.4f)),
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Unable to load booking", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.Error)
                            Text(loadError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = onBack) { Text("Back to Requests", color = BookAmigoBrandColors.PrimaryNavy) }
                                Button(
                                    onClick = { scope.launch { loadDetail(silent = false) } },
                                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                                ) { Text("Retry") }
                            }
                        }
                    }
                }
                return@Column
            }

            val job = detail!!
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!actionSuccess.isNullOrBlank()) {
                    item {
                        StatusAlertCard(message = actionSuccess.orEmpty(), isError = false)
                    }
                }
                val bannerError = actionError ?: loadError ?: job.unavailableReason
                if (!bannerError.isNullOrBlank()) {
                    item {
                        StatusAlertCard(message = bannerError, isError = true)
                    }
                }

                // B. Booking Summary Card
                item {
                    SectionCard(title = "Booking Summary") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(shape = RoundedCornerShape(6.dp), color = BookAmigoBrandColors.PrimaryNavy) {
                                Text(
                                    text = job.categoryName,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.SecondaryGold,
                                )
                            }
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
                            text = job.serviceName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                        val svcDesc = job.serviceDescription?.takeIf { it.isNotBlank() }
                        if (svcDesc != null) {
                            Text(
                                text = svcDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                        HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.7f))
                        DetailField("Reference", job.reference)
                        DetailField("Scheduled", formatIsoToIstShort(job.scheduledAt))
                        DetailField("Duration", "${job.durationMins} mins")
                        if (job.createdAt.isNotBlank()) {
                            DetailField("Requested", formatIsoToIstShort(job.createdAt))
                        }
                        if (!job.expiresAt.isNullOrBlank() && job.canAccept) {
                            DetailField("Respond By", formatIsoToIstShort(job.expiresAt), highlightGold = true)
                        }
                    }
                }

                // C. Customer Information Card (Privacy-compliant)
                item {
                    SectionCard(title = "Customer") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(BookAmigoBrandColors.GoldTintSurface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = BookAmigoBrandColors.PrimaryNavy)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = job.customerDisplayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                                Text(
                                    text = if (job.assignedToMe) "Verified customer booking" else "Full contact details shared only as needed after acceptance",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                )
                            }
                        }
                        if (job.assignedToMe) {
                            OutlinedButton(
                                onClick = { onOpenChat(job.bookingId) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, null, modifier = Modifier.size(16.dp), tint = BookAmigoBrandColors.PrimaryNavy)
                                Spacer(Modifier.width(6.dp))
                                Text("Chat with Customer", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // D. Service Location Card
                item {
                    SectionCard(title = "Service Location") {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.LocationOn, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = job.areaSummary.ifBlank { "Service area confirmed" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BookAmigoBrandColors.PrimaryText,
                                )
                                if (!job.landmark.isNullOrBlank()) {
                                    Text(
                                        text = "Landmark: ${job.landmark}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BookAmigoBrandColors.SecondaryText,
                                    )
                                }
                                if (job.distanceKm != null) {
                                    Text(
                                        text = "Approx. ${job.distanceKm} km from your service base",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookAmigoBrandColors.SecondaryText,
                                    )
                                }
                            }
                        }
                        if (job.assignedToMe) {
                            if (job.latitude != null && job.longitude != null) {
                                Spacer(Modifier.height(4.dp))
                                AuthorizedMap(
                                    latitude = job.latitude,
                                    longitude = job.longitude,
                                    label = job.customerDisplayName,
                                )
                            }
                            if (!job.status.equals("CANCELLED", ignoreCase = true)) {
                                OutlinedButton(
                                    onClick = { onOpenLocation(job.bookingId) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                                ) {
                                    Icon(Icons.Default.Directions, null, tint = BookAmigoBrandColors.PrimaryNavy, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Customer Location & Get Directions", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // F. Service Requirements & Customer Instructions
                item {
                    SectionCard(title = "Customer Instructions") {
                        Text(
                            text = job.notes?.takeIf { it.isNotBlank() } ?: "No special instructions provided by the customer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (job.notes.isNullOrBlank()) BookAmigoBrandColors.SecondaryText else BookAmigoBrandColors.PrimaryText,
                        )
                    }
                }

                // G. Pricing & Earnings Card
                item {
                    SectionCard(title = "Pricing & Earnings") {
                        DetailField("Customer Booking Total", formatInrFromPaise(job.totalAmountPaise))
                        if (job.serviceRatePaise > 0) {
                            DetailField("Hourly / Service Rate", formatInrFromPaise(job.serviceRatePaise))
                        }
                        HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.7f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Estimated Agent Earning",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = formatInrFromPaise(job.estimatedEarningPaise),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.Success,
                            )
                        }
                        DetailField("Payment Status", job.paymentStatus.replace('_', ' '))
                        if (job.assignedToMe && job.status.uppercase() in setOf("ACCEPTED", "CONFIRMED", "ASSIGNED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS")) {
                            OutlinedButton(
                                onClick = { onOpenAdditionalWork(job.bookingId) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                            ) {
                                Text("Propose / Manage Additional Work", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // H. Booking Timeline
                if (job.timeline.isNotEmpty()) {
                    item {
                        SectionCard(title = "Booking Timeline") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                job.timeline.forEach { ev ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(BookAmigoBrandColors.SecondaryGold),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = bookingStatusBadgeLabel(ev.status),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = BookAmigoBrandColors.PrimaryNavy,
                                            )
                                            if (!ev.note.isNullOrBlank()) {
                                                Text(
                                                    text = ev.note.orEmpty(),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = BookAmigoBrandColors.SecondaryText,
                                                )
                                            }
                                            Text(
                                                text = formatIsoToIstShort(ev.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BookAmigoBrandColors.SecondaryText,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Decision / Active Job Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = BookAmigoBrandColors.White,
                shadowElevation = 6.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    when {
                        job.assignedToMe && (job.canStartLifecycle || job.status == "COMPLETED") -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (job.status == "COMPLETED") {
                                    OutlinedButton(
                                        onClick = { showReviewDialog = true },
                                        modifier = Modifier.fillMaxWidth().height(44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                                    ) {
                                        Text(
                                            text = if (job.customerReview != null) {
                                                "View Customer Review (${job.customerReview.rating} ★)"
                                            } else {
                                                "View Customer Review"
                                            },
                                            color = BookAmigoBrandColors.PrimaryNavy,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onAcceptedOpenActiveJob(job.bookingId) },
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BookAmigoBrandColors.SecondaryGold,
                                        contentColor = BookAmigoBrandColors.PrimaryNavy,
                                    ),
                                ) {
                                    Text(
                                        text = if (job.status == "COMPLETED") "View Completion Summary" else "Continue to Active Job",
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        job.canAccept || job.canDecline -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (job.canDecline) {
                                    OutlinedButton(
                                        onClick = {
                                            declineReason = ""
                                            showDeclineDialog = true
                                        },
                                        enabled = !actionBusy,
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.5.dp, BookAmigoBrandColors.Error),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoBrandColors.Error),
                                    ) {
                                        Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Decline", fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (job.canAccept) {
                                    Button(
                                        onClick = { showAcceptDialog = true },
                                        enabled = !actionBusy,
                                        modifier = Modifier.weight(1.3f).height(50.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = BookAmigoBrandColors.PrimaryNavy,
                                            contentColor = BookAmigoBrandColors.White,
                                        ),
                                    ) {
                                        Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (actionBusy) "Accepting..." else "Accept Booking", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        else -> {
                            OutlinedButton(
                                onClick = onBack,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                            ) {
                                Text("Back to Job Requests", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAcceptDialog) {
        AlertDialog(
            onDismissRequest = { if (!actionBusy) showAcceptDialog = false },
            containerColor = BookAmigoBrandColors.White,
            title = {
                Text("Confirm Acceptance", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
            },
            text = {
                Text(
                    text = "By accepting this booking, you commit to fulfilling ${detail?.serviceName ?: "this service"} on schedule under BookAmigo service guidelines.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.PrimaryText,
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirmAccept() },
                    enabled = !actionBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BookAmigoBrandColors.PrimaryNavy,
                        contentColor = BookAmigoBrandColors.White,
                    ),
                ) {
                    if (actionBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.SecondaryGold)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (actionBusy) "Confirming..." else "Confirm & Accept", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAcceptDialog = false }, enabled = !actionBusy) {
                    Text("Cancel", color = BookAmigoBrandColors.SecondaryText)
                }
            },
        )
    }

    if (showDeclineDialog) {
        val quickReasons = listOf("Schedule conflict", "Outside service area", "Unavailable right now")
        AlertDialog(
            onDismissRequest = { if (!actionBusy) showDeclineDialog = false },
            containerColor = BookAmigoBrandColors.White,
            title = {
                Text("Decline Job Request?", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "The booking will stay open for other eligible professionals without penalizing the customer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        quickReasons.forEach { preset ->
                            Surface(
                                modifier = Modifier.clickable { declineReason = preset },
                                shape = RoundedCornerShape(50),
                                color = if (declineReason == preset) BookAmigoBrandColors.GoldTintSurface else BookAmigoBrandColors.LightBackground,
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
                        value = declineReason,
                        onValueChange = { declineReason = it.take(200) },
                        label = { Text("Reason (optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { confirmDecline() },
                    enabled = !actionBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.Error, contentColor = Color.White),
                ) {
                    Text(if (actionBusy) "Declining..." else "Confirm Decline", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeclineDialog = false }, enabled = !actionBusy) {
                    Text("Keep Request", color = BookAmigoBrandColors.PrimaryNavy)
                }
            },
        )
    }

    if (showReviewDialog) {
        AgentCustomerReviewDialog(
            bookingId = bookingId,
            apiClient = apiClient,
            onDismiss = { showReviewDialog = false },
            onSessionExpired = onSessionExpired,
        )
    }
}

@Composable
internal fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BookAmigoBrandColors.PrimaryNavy,
            )
            content()
        }
    }
}

@Composable
internal fun DetailField(label: String, value: String, highlightGold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = BookAmigoBrandColors.SecondaryText,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlightGold) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.PrimaryText,
        )
    }
}

@Composable
internal fun StatusAlertCard(message: String, isError: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isError) BookAmigoBrandColors.Error.copy(alpha = 0.09f) else BookAmigoBrandColors.Success.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, (if (isError) BookAmigoBrandColors.Error else BookAmigoBrandColors.Success).copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (isError) Icons.Default.Info else Icons.Default.Check,
                contentDescription = null,
                tint = if (isError) BookAmigoBrandColors.Error else BookAmigoBrandColors.Success,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (isError) BookAmigoBrandColors.Error else BookAmigoBrandColors.Success,
            )
        }
    }
}
