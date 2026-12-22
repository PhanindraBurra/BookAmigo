package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AgentJobDetailDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.network.BookingRealtimeManager
import com.bookamigo.shared.platform.AuthorizedMap
import com.bookamigo.shared.platform.openExternalDirections
import com.bookamigo.shared.platform.openNavigation
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

internal enum class ActiveLifecycleStage(val stepIndex: Int, val label: String) {
    ACCEPTED(0, "Accepted"),
    ON_THE_WAY(1, "On the Way"),
    ARRIVED(2, "Arrived"),
    IN_PROGRESS(3, "In Progress"),
    COMPLETED(4, "Completed"),
}

internal fun stageIndexForBookingStatus(status: String): Int = when (status.uppercase()) {
    "ACCEPTED", "ASSIGNED", "CONFIRMED" -> 0
    "ON_THE_WAY" -> 1
    "ARRIVED" -> 2
    "IN_PROGRESS" -> 3
    "COMPLETED" -> 4
    else -> -1
}

internal data class LifecyclePrimaryAction(
    val nextStatus: String,
    val buttonLabel: String,
    val dialogTitle: String,
    val dialogMessage: String,
)

internal fun primaryActionForBookingStatus(status: String, assignedToMe: Boolean): LifecyclePrimaryAction? {
    if (!assignedToMe) return null
    return when (status.uppercase()) {
        "ACCEPTED", "ASSIGNED", "CONFIRMED" -> LifecyclePrimaryAction(
            nextStatus = "ON_THE_WAY",
            buttonLabel = "Start Travel (On the Way)",
            dialogTitle = "Start Travel?",
            dialogMessage = "This marks you as On the Way and notifies the customer to expect your arrival.",
        )
        "ON_THE_WAY" -> LifecyclePrimaryAction(
            nextStatus = "ARRIVED",
            buttonLabel = "Mark Arrived",
            dialogTitle = "Confirm Arrival",
            dialogMessage = "Confirm that you have reached the customer's service location.",
        )
        "ARRIVED" -> LifecyclePrimaryAction(
            nextStatus = "IN_PROGRESS",
            buttonLabel = "Start Service",
            dialogTitle = "Start Service?",
            dialogMessage = "This marks the job as In Progress and notifies the customer.",
        )
        "IN_PROGRESS" -> LifecyclePrimaryAction(
            nextStatus = "COMPLETED",
            buttonLabel = "Complete Job",
            dialogTitle = "Mark Job Completed?",
            dialogMessage = "Marking this job complete updates the booking status and notifies the customer. Settlement and payout status follow backend verification.",
        )
        else -> null
    }
}

/**
 * Screen 13 — Active Job Lifecycle.
 *
 * Manages backend-validated lifecycle execution (`ACCEPTED -> ON_THE_WAY -> ARRIVED -> IN_PROGRESS -> COMPLETED`),
 * fetches authoritative state on entry and over Realtime updates, handles Customer cancellations gracefully,
 * and shows an honest backend-backed completion summary.
 */
@Composable
fun AgentActiveJobScreen(
    bookingId: String,
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenChat: (bookingId: String) -> Unit,
    onOpenLocation: (bookingId: String) -> Unit = {},
    onOpenAdditionalWork: (bookingId: String) -> Unit = {},
    onReturnDashboard: () -> Unit,
    onOpenEarnings: () -> Unit,
    onLifecycleUpdated: () -> Unit = {},
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val realtimeManager = remember(apiClient) { BookingRealtimeManager(apiClient) }

    var detail by remember(bookingId) { mutableStateOf<AgentJobDetailDto?>(null) }
    var isLoading by remember(bookingId) { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var transitionError by remember { mutableStateOf<String?>(null) }
    var transitionSuccess by remember { mutableStateOf<String?>(null) }
    var transitionBusy by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<LifecyclePrimaryAction?>(null) }
    var showCustomerReviewDialog by remember { mutableStateOf(false) }

    suspend fun loadJob(silent: Boolean) {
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
        loadJob(silent = false)
    }

    LaunchedEffect(bookingId, realtimeManager) {
        realtimeManager.observeBookingLiveEvents(bookingId = bookingId, fallbackSyncMs = 10_000L).collect {
            loadJob(silent = true)
        }
    }

    fun executeTransition(action: LifecyclePrimaryAction) {
        if (transitionBusy) return
        transitionBusy = true
        transitionError = null
        transitionSuccess = null
        scope.launch {
            when (val res = apiClient.transitionAgentJob(jobId = bookingId, status = action.nextStatus)) {
                is ApiResult.Success -> {
                    pendingAction = null
                    transitionSuccess = "Updated to ${bookingStatusBadgeLabel(action.nextStatus)}. Customer has been notified."
                    onLifecycleUpdated()
                    loadJob(silent = true)
                }
                is ApiResult.Error -> {
                    pendingAction = null
                    if (isSessionFailureCode(res.code)) {
                        onSessionExpired()
                    } else {
                        transitionError = res.message
                        loadJob(silent = true)
                    }
                }
            }
            transitionBusy = false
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
                                text = "Active Job",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            val ref = detail?.reference ?: "BA-${bookingId.takeLast(6).uppercase()}"
                            val st = detail?.status ?: "LOADING"
                            Text(
                                text = "$ref • ${bookingStatusBadgeLabel(st)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { scope.launch { loadJob(silent = false) } }, enabled = !isRefreshing && !isLoading) {
                            if (isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh active job", tint = BookAmigoBrandColors.PrimaryNavy)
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
                        Text("Verifying active job assignment...", style = MaterialTheme.typography.bodyMedium, color = BookAmigoBrandColors.SecondaryText)
                    }
                }
                return@Column
            }

            if (detail == null) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    SectionCard(title = "Booking Unavailable") {
                        Text(loadError ?: "Unable to verify active job ownership.", style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                                Text("Back", color = BookAmigoBrandColors.PrimaryNavy)
                            }
                            Button(
                                onClick = { scope.launch { loadJob(silent = false) } },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
                return@Column
            }

            val job = detail!!
            val activeStageIndex = stageIndexForBookingStatus(job.status)
            val nextAction = primaryActionForBookingStatus(job.status, job.assignedToMe)

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!job.assignedToMe) {
                    item {
                        StatusAlertCard(
                            message = job.unavailableReason ?: "This booking is not currently assigned to your account.",
                            isError = true,
                        )
                    }
                } else if (job.status.equals("CANCELLED", ignoreCase = true)) {
                    item {
                        StatusAlertCard(
                            message = "This booking was cancelled by the customer. Further job actions are disabled.",
                            isError = true,
                        )
                    }
                }

                if (!transitionSuccess.isNullOrBlank()) {
                    item { StatusAlertCard(message = transitionSuccess.orEmpty(), isError = false) }
                }
                val errText = transitionError ?: loadError
                if (!errText.isNullOrBlank()) {
                    item { StatusAlertCard(message = errText, isError = true) }
                }

                // H. Completion Summary Card when COMPLETED
                if (job.status.equals("COMPLETED", ignoreCase = true)) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = BookAmigoBrandColors.White,
                            border = BorderStroke(1.5.dp, BookAmigoBrandColors.Success),
                            shadowElevation = 2.dp,
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Default.CheckCircle, null, tint = BookAmigoBrandColors.Success, modifier = Modifier.size(28.dp))
                                    Column {
                                        Text(
                                            text = "Job Completed Successfully",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = BookAmigoBrandColors.Success,
                                        )
                                        Text(
                                            text = "The customer has been notified of completion.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BookAmigoBrandColors.SecondaryText,
                                        )
                                    }
                                }
                                HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.7f))
                                DetailField("Reference", job.reference)
                                DetailField("Service", job.serviceName)
                                if (job.updatedAt.isNotBlank()) {
                                    DetailField("Completed At", formatIsoToIstShort(job.updatedAt))
                                }
                                DetailField("Booking Total", formatInrFromPaise(job.totalAmountPaise))
                                DetailField("Estimated Earning", formatInrFromPaise(job.estimatedEarningPaise))
                                DetailField("Backend Payment Status", job.paymentStatus.replace('_', ' '))
                            }
                        }
                    }
                }

                // C. Visual Job Progress Indicator
                if (activeStageIndex >= 0) {
                    item {
                        SectionCard(title = "Job Progress") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ActiveLifecycleStage.entries.forEach { stage ->
                                    val isDone = stage.stepIndex < activeStageIndex || (activeStageIndex == 4 && stage.stepIndex == 4)
                                    val isCurrent = stage.stepIndex == activeStageIndex && activeStageIndex < 4
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isDone -> BookAmigoBrandColors.Success
                                                        isCurrent -> BookAmigoBrandColors.SecondaryGold
                                                        else -> BookAmigoBrandColors.LightBackground
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isDone) {
                                                Icon(Icons.Default.Check, null, tint = BookAmigoBrandColors.White, modifier = Modifier.size(15.dp))
                                            } else {
                                                Text(
                                                    text = (stage.stepIndex + 1).toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCurrent) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.SecondaryText,
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stage.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isCurrent || isDone) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isDone || isCurrent) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.SecondaryText,
                                            )
                                        }
                                        if (isCurrent) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = BookAmigoBrandColors.GoldTintSurface,
                                                border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold),
                                            ) {
                                                Text(
                                                    text = "Current",
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = BookAmigoBrandColors.PrimaryNavy,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // B. Customer & Service Information + Chat
                item {
                    SectionCard(title = "Customer & Service") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(BookAmigoBrandColors.GoldTintSurface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Person, null, tint = BookAmigoBrandColors.PrimaryNavy)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(job.customerDisplayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
                                Text("${job.categoryName} • ${job.serviceName}", style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
                            }
                        }
                        HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.7f))
                        DetailField("Reference", job.reference)
                        DetailField("Scheduled", formatIsoToIstShort(job.scheduledAt))
                        DetailField("Duration", "${job.durationMins} mins")
                        if (job.assignedToMe && !job.status.equals("CANCELLED", ignoreCase = true)) {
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

                // D. Location & Directions
                item {
                    SectionCard(title = "Service Location") {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.LocationOn, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = job.areaSummary.ifBlank { "Location available after assignment" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BookAmigoBrandColors.PrimaryText,
                                )
                                if (!job.landmark.isNullOrBlank()) {
                                    Text("Landmark: ${job.landmark}", style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
                                }
                            }
                        }
                        if (job.assignedToMe && !job.status.equals("CANCELLED", ignoreCase = true)) {
                            if (job.latitude != null && job.longitude != null) {
                                Spacer(Modifier.height(4.dp))
                                AuthorizedMap(latitude = job.latitude, longitude = job.longitude, label = job.customerDisplayName)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onOpenLocation(job.bookingId) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                                ) {
                                    Text("Location", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = {
                                        val launched = openExternalDirections(
                                            latitude = job.latitude,
                                            longitude = job.longitude,
                                            formattedAddress = job.areaSummary,
                                            label = job.customerDisplayName,
                                        )
                                        if (!launched) {
                                            onOpenLocation(job.bookingId)
                                        }
                                    },
                                    modifier = Modifier.weight(1.3f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BookAmigoBrandColors.SecondaryGold,
                                        contentColor = BookAmigoBrandColors.PrimaryNavy,
                                    ),
                                ) {
                                    Icon(Icons.Default.Directions, null, tint = BookAmigoBrandColors.PrimaryNavy, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Get Directions", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // F. Customer Instructions
                item {
                    SectionCard(title = "Job Instructions") {
                        Text(
                            text = job.notes?.takeIf { it.isNotBlank() } ?: "No special instructions supplied for this job.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (job.notes.isNullOrBlank()) BookAmigoBrandColors.SecondaryText else BookAmigoBrandColors.PrimaryText,
                        )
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
            }

            // E. Primary Lifecycle Action Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = BookAmigoBrandColors.White,
                shadowElevation = 6.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    when {
                        nextAction != null -> {
                            Button(
                                onClick = { pendingAction = nextAction },
                                enabled = !transitionBusy,
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (nextAction.nextStatus == "COMPLETED") BookAmigoBrandColors.Success else BookAmigoBrandColors.PrimaryNavy,
                                    contentColor = BookAmigoBrandColors.White,
                                ),
                            ) {
                                if (transitionBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.SecondaryGold)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = if (transitionBusy) "Updating status..." else nextAction.buttonLabel,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        job.status.equals("COMPLETED", ignoreCase = true) -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { showCustomerReviewDialog = true },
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
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = onOpenEarnings,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                                    ) {
                                        Text("View Earnings", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = onReturnDashboard,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = BookAmigoBrandColors.SecondaryGold,
                                            contentColor = BookAmigoBrandColors.PrimaryNavy,
                                        ),
                                    ) {
                                        Text("Done • Home", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        else -> {
                            OutlinedButton(
                                onClick = onReturnDashboard,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                            ) {
                                Text("Return to Dashboard", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    val confirm = pendingAction
    if (confirm != null) {
        AlertDialog(
            onDismissRequest = { if (!transitionBusy) pendingAction = null },
            containerColor = BookAmigoBrandColors.White,
            title = { Text(confirm.dialogTitle, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = { Text(confirm.dialogMessage, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.PrimaryText) },
            confirmButton = {
                Button(
                    onClick = { executeTransition(confirm) },
                    enabled = !transitionBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (confirm.nextStatus == "COMPLETED") BookAmigoBrandColors.Success else BookAmigoBrandColors.PrimaryNavy,
                        contentColor = BookAmigoBrandColors.White,
                    ),
                ) {
                    Text(if (transitionBusy) "Updating..." else "Confirm", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }, enabled = !transitionBusy) {
                    Text("Cancel", color = BookAmigoBrandColors.SecondaryText)
                }
            },
        )
    }

    if (showCustomerReviewDialog) {
        AgentCustomerReviewDialog(
            bookingId = bookingId,
            apiClient = apiClient,
            onDismiss = { showCustomerReviewDialog = false },
            onSessionExpired = onSessionExpired,
        )
    }
}
