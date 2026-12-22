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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AdditionalWorkEligibleBookingDto
import com.bookamigo.shared.model.AdditionalWorkItemDto
import com.bookamigo.shared.model.AgentAdditionalWorkListResponse
import com.bookamigo.shared.model.CreateAgentAdditionalWorkRequest
import com.bookamigo.shared.model.QuoteAdditionalWorkRequest
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.network.BookingRealtimeManager
import com.bookamigo.shared.platform.MediaPickResult
import com.bookamigo.shared.platform.createMediaCaptureAdapter
import com.bookamigo.shared.platform.currentUtcMillis
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

internal fun validateAdditionalWorkProposalInput(
    bookingId: String?,
    title: String,
    description: String,
    reason: String,
    priceInrInput: String,
    durationInput: String,
): String? {
    if (bookingId.isNullOrBlank()) return "Select an active booking first."
    if (title.trim().isBlank()) return "Additional work title is required."
    if (description.trim().isBlank()) return "Provide a clear description of the additional work."
    if (reason.trim().isBlank()) return "Explain why this additional work is needed."
    val price = priceInrInput.trim().toIntOrNull()
    if (price == null || price <= 0) return "Enter a valid positive INR price."
    if (durationInput.isNotBlank()) {
        val dur = durationInput.trim().toIntOrNull()
        if (dur == null || dur < 15 || dur > 480) {
            return "Duration must be between 15 and 480 minutes."
        }
    }
    return null
}

internal fun additionalWorkStatusLabel(status: String): String = when (status.uppercase()) {
    "AWAITING_AGENT_QUOTE" -> "Needs Your Quote"
    "AWAITING_CUSTOMER_APPROVAL" -> "Awaiting Customer Approval"
    "APPROVED" -> "Customer Approved"
    "REJECTED" -> "Rejected by Customer"
    "CANCELLED" -> "Cancelled"
    "EXPIRED" -> "Expired"
    else -> status.replace("_", " ")
}

internal fun additionalWorkPaymentLabel(paymentStatus: String): String = when (paymentStatus.uppercase()) {
    "PAID" -> "Additional Payment Confirmed"
    "PENDING" -> "Additional Payment Pending"
    "FAILED" -> "Additional Payment Failed"
    "NOT_REQUIRED" -> "Not Charged"
    else -> paymentStatus.replace("_", " ")
}

/**
 * Screen 20 — Additional Work Proposals & Customer Request Management.
 *
 * Connects active bookings with Workflow A (Customer-initiated extra requests quoted by Agent)
 * and Workflow B (Agent-initiated proposals reviewed & explicitly approved/rejected by Customer).
 */
@Composable
fun AgentAdditionalWorkScreen(
    apiClient: BookAmigoApiClient,
    initialBookingId: String? = null,
    onBack: () -> Unit,
    onOpenBookingDetails: (bookingId: String) -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val realtimeManager = remember(apiClient) { BookingRealtimeManager(apiClient) }
    val mediaAdapter = remember { createMediaCaptureAdapter() }

    var data by remember { mutableStateOf<AgentAdditionalWorkListResponse?>(null) }
    var loading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorBanner by remember { mutableStateOf<String?>(null) }
    var infoBanner by remember { mutableStateOf<String?>(null) }

    var activeTab by remember { mutableStateOf(0) } // 0 = My Proposals, 1 = Customer Requests
    var showCreateSheet by remember { mutableStateOf(false) }
    var showReviewConfirm by remember { mutableStateOf(false) }
    var quotingItem by remember { mutableStateOf<AdditionalWorkItemDto?>(null) }

    // Proposal creation draft state
    var selectedBookingId by remember(initialBookingId) { mutableStateOf(initialBookingId) }
    var draftTitle by remember { mutableStateOf("") }
    var draftDescription by remember { mutableStateOf("") }
    var draftReason by remember { mutableStateOf("") }
    var draftPriceInr by remember { mutableStateOf("") }
    var draftDurationMins by remember { mutableStateOf("") }
    var uploadedEvidencePaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var uploadingEvidence by remember { mutableStateOf(false) }
    var submittingProposal by remember { mutableStateOf(false) }
    var draftIdempotencyKey by remember { mutableStateOf("aw-${currentUtcMillis()}") }

    suspend fun loadItems(silent: Boolean) {
        if (!silent && data == null) loading = true else isRefreshing = true
        when (val res = apiClient.getAgentAdditionalWork(bookingId = null)) {
            is ApiResult.Success -> {
                data = res.data
                errorBanner = null
                if (selectedBookingId.isNullOrBlank()) {
                    selectedBookingId = res.data.eligibleBookings.firstOrNull()?.bookingId
                }
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else errorBanner = res.message
            }
        }
        loading = false
        isRefreshing = false
    }

    LaunchedEffect(Unit) { loadItems(silent = false) }
    LaunchedEffect(initialBookingId, realtimeManager) {
        realtimeManager.observeBookingLiveEvents(bookingId = initialBookingId, fallbackSyncMs = 15_000L).collect {
            loadItems(silent = true)
        }
    }

    val eligibleBookings = data?.eligibleBookings.orEmpty()
    val customerRequests = data?.customerRequests.orEmpty()
    val agentProposals = data?.agentProposals.orEmpty()
    val selectedBooking: AdditionalWorkEligibleBookingDto? =
        eligibleBookings.firstOrNull { it.bookingId == selectedBookingId }

    fun attachEvidencePhoto() {
        val bid = selectedBookingId ?: return
        scope.launch {
            uploadingEvidence = true
            errorBanner = null
            when (val picked = mediaAdapter.pickImageFromGallery()) {
                is MediaPickResult.Success -> {
                    val file = picked.file
                    when (val signRes = apiClient.createAdditionalWorkEvidenceUploadUrl(bid, file.fileName, file.mimeType, file.bytes.size)) {
                        is ApiResult.Success -> {
                            when (val up = apiClient.uploadBytesToSignedUrl(signRes.data.signedUrl, file.mimeType, file.bytes)) {
                                is ApiResult.Success -> {
                                    uploadedEvidencePaths = uploadedEvidencePaths + signRes.data.path
                                    infoBanner = "Evidence photo attached (${file.fileName})."
                                }
                                is ApiResult.Error -> errorBanner = up.message
                            }
                        }
                        is ApiResult.Error -> errorBanner = signRes.message
                    }
                }
                is MediaPickResult.PermissionDenied -> errorBanner = picked.message
                is MediaPickResult.Error -> errorBanner = picked.message
                MediaPickResult.Cancelled -> Unit
            }
            uploadingEvidence = false
        }
    }

    // Customer Request Quote Dialog (Workflow A)
    quotingItem?.let { target ->
        var qPriceInr by remember(target.id) { mutableStateOf(target.proposedPricePaise?.div(100)?.toString().orEmpty()) }
        var qDuration by remember(target.id) { mutableStateOf(target.proposedDurationMins?.toString().orEmpty()) }
        var qReason by remember(target.id) { mutableStateOf("") }
        var qError by remember { mutableStateOf<String?>(null) }
        var sendingQuote by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!sendingQuote) quotingItem = null },
            title = { Text("Respond to Customer Request", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.bookingReference} • ${target.serviceName}", fontWeight = FontWeight.SemiBold, color = BookAmigoBrandColors.PrimaryNavy)
                    Text(target.description, style = MaterialTheme.typography.bodySmall)
                    Text("Original booking: ${formatInrFromPaise(target.originalBookingAmountPaise)}", style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                    OutlinedTextField(
                        value = qPriceInr,
                        onValueChange = { if (it.all(Char::isDigit)) qPriceInr = it.take(6); qError = null },
                        label = { Text("Additional Quote (₹ INR)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = qDuration,
                        onValueChange = { if (it.all(Char::isDigit)) qDuration = it.take(3); qError = null },
                        label = { Text("Additional Duration (mins, optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = qReason,
                        onValueChange = { qReason = it.take(300) },
                        label = { Text("Scope / Reason Note") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val parsedQ = qPriceInr.trim().toIntOrNull()
                    if (parsedQ != null && parsedQ > 0) {
                        Text(
                            text = "Revised Total for Customer Approval: ${formatInrFromPaise(target.originalBookingAmountPaise + parsedQ * 100)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                    }
                    if (!qError.isNullOrBlank()) {
                        Text(qError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !sendingQuote,
                    onClick = {
                        val price = qPriceInr.trim().toIntOrNull()
                        val dur = qDuration.trim().toIntOrNull()
                        if (price == null || price <= 0) {
                            qError = "Enter a positive INR quote."
                            return@Button
                        }
                        if (qDuration.isNotBlank() && (dur == null || dur < 15 || dur > 480)) {
                            qError = "Duration must be between 15 and 480 mins."
                            return@Button
                        }
                        scope.launch {
                            sendingQuote = true
                            when (
                                val res = apiClient.quoteCustomerAdditionalWorkRequest(
                                    target.id,
                                    QuoteAdditionalWorkRequest(
                                        proposedPricePaise = price * 100,
                                        proposedDurationMins = dur,
                                        reason = qReason.trim().takeIf { it.isNotEmpty() },
                                    ),
                                )
                            ) {
                                is ApiResult.Success -> {
                                    quotingItem = null
                                    infoBanner = "Quote sent to Customer for explicit approval."
                                    loadItems(silent = false)
                                }
                                is ApiResult.Error -> qError = res.message
                            }
                            sendingQuote = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                ) { Text(if (sendingQuote) "Sending..." else "Send Quote to Customer") }
            },
            dismissButton = { TextButton(enabled = !sendingQuote, onClick = { quotingItem = null }) { Text("Cancel") } },
        )
    }

    // Proposal Review Confirmation Dialog before Submit (Mandatory warning)
    if (showReviewConfirm && selectedBooking != null) {
        val addPaise = (draftPriceInr.trim().toIntOrNull() ?: 0) * 100
        val revisedTotal = selectedBooking.originalAmountPaise + addPaise
        AlertDialog(
            onDismissRequest = { if (!submittingProposal) showReviewConfirm = false },
            title = { Text("Review Additional Work Proposal", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailField("Booking", "${selectedBooking.reference} • ${selectedBooking.serviceName}")
                    DetailField("Work Title", draftTitle.trim())
                    DetailField("Original Amount", formatInrFromPaise(selectedBooking.originalAmountPaise))
                    DetailField("Additional Cost", formatInrFromPaise(addPaise))
                    DetailField("Revised Total", formatInrFromPaise(revisedTotal), highlightGold = true)
                    if (draftDurationMins.isNotBlank()) {
                        DetailField("Extra Time", "${draftDurationMins.trim()} mins")
                    }
                    DetailField("Attachments", "${uploadedEvidencePaths.size} photo(s)")
                    HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle)
                    Text(
                        text = "Your additional-work proposal will be sent to the Customer for approval. Do not begin the additional work until approval is confirmed.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoBrandColors.Error,
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !submittingProposal,
                    onClick = {
                        scope.launch {
                            submittingProposal = true
                            val res = apiClient.createAgentAdditionalWorkProposal(
                                CreateAgentAdditionalWorkRequest(
                                    bookingId = selectedBooking.bookingId,
                                    title = draftTitle.trim(),
                                    description = draftDescription.trim(),
                                    reason = draftReason.trim(),
                                    proposedPricePaise = addPaise,
                                    proposedDurationMins = draftDurationMins.trim().toIntOrNull(),
                                    evidencePaths = uploadedEvidencePaths,
                                    idempotencyKey = draftIdempotencyKey,
                                ),
                            )
                            when (res) {
                                is ApiResult.Success -> {
                                    showReviewConfirm = false
                                    showCreateSheet = false
                                    draftTitle = ""
                                    draftDescription = ""
                                    draftReason = ""
                                    draftPriceInr = ""
                                    draftDurationMins = ""
                                    uploadedEvidencePaths = emptyList()
                                    draftIdempotencyKey = "aw-${currentUtcMillis()}"
                                    infoBanner = "Proposal sent. Awaiting explicit Customer approval."
                                    errorBanner = null
                                    activeTab = 0
                                    loadItems(silent = false)
                                }
                                is ApiResult.Error -> {
                                    showReviewConfirm = false
                                    if (isSessionFailureCode(res.code)) onSessionExpired() else errorBanner = res.message
                                }
                            }
                            submittingProposal = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                ) { Text(if (submittingProposal) "Submitting..." else "Submit Proposal") }
            },
            dismissButton = {
                TextButton(enabled = !submittingProposal, onClick = { showReviewConfirm = false }) { Text("Edit") }
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
            Surface(modifier = Modifier.fillMaxWidth(), color = BookAmigoBrandColors.White, shadowElevation = 2.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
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
                                text = "Additional Work",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = "Customer requests & extra-work proposals",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { loadItems(silent = false) } }, enabled = !isRefreshing && !loading) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!errorBanner.isNullOrBlank()) {
                    item { StatusAlertCard(message = errorBanner.orEmpty(), isError = true) }
                }
                if (!infoBanner.isNullOrBlank()) {
                    item { StatusAlertCard(message = infoBanner.orEmpty(), isError = false) }
                }

                // Rule Banner & Action Button
                item {
                    SectionCard(title = "Additional Work Policy") {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Warning, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Additional work requires explicit Customer approval through BookAmigo before performing extra work or adding charges. Original booking quotes stay untouched.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                        }
                        Button(
                            onClick = { showCreateSheet = !showCreateSheet },
                            enabled = eligibleBookings.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                        ) {
                            Icon(Icons.Default.AddCircle, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    eligibleBookings.isEmpty() -> "No Active Jobs Eligible for Proposals"
                                    showCreateSheet -> "Hide Proposal Form"
                                    else -> "Propose Additional Work"
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Propose Additional Work Form
                if (showCreateSheet && eligibleBookings.isNotEmpty()) {
                    item {
                        SectionCard(title = "New Proposal Form") {
                            Text("Select Active Booking", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
                            eligibleBookings.forEach { b ->
                                FilterChip(
                                    selected = selectedBookingId == b.bookingId,
                                    onClick = { selectedBookingId = b.bookingId },
                                    label = { Text("${b.reference} • ${b.serviceName} (${formatInrFromPaise(b.originalAmountPaise)})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                        selectedLabelColor = BookAmigoBrandColors.SecondaryGold,
                                    ),
                                )
                            }
                            OutlinedTextField(
                                value = draftTitle,
                                onValueChange = { draftTitle = it.take(120) },
                                label = { Text("Additional Work Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = draftDescription,
                                onValueChange = { draftDescription = it.take(1500) },
                                label = { Text("Detailed Work Description") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                            )
                            OutlinedTextField(
                                value = draftReason,
                                onValueChange = { draftReason = it.take(800) },
                                label = { Text("Reason Additional Work Is Required") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = draftPriceInr,
                                    onValueChange = { if (it.all(Char::isDigit)) draftPriceInr = it.take(6) },
                                    label = { Text("Proposed Price (₹ INR)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = draftDurationMins,
                                    onValueChange = { if (it.all(Char::isDigit)) draftDurationMins = it.take(3) },
                                    label = { Text("Extra Mins (Optional)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            OutlinedButton(
                                onClick = ::attachEvidencePhoto,
                                enabled = !uploadingEvidence && uploadedEvidencePaths.size < 5,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.AttachFile, null, modifier = Modifier.size(16.dp), tint = BookAmigoBrandColors.PrimaryNavy)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (uploadingEvidence) "Uploading Evidence..." else "Attach Supporting Photo (${uploadedEvidencePaths.size}/5)",
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                            Button(
                                onClick = {
                                    val msg = validateAdditionalWorkProposalInput(
                                        bookingId = selectedBookingId,
                                        title = draftTitle,
                                        description = draftDescription,
                                        reason = draftReason,
                                        priceInrInput = draftPriceInr,
                                        durationInput = draftDurationMins,
                                    )
                                    if (msg != null) {
                                        errorBanner = msg
                                    } else {
                                        errorBanner = null
                                        showReviewConfirm = true
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                            ) {
                                Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp), tint = BookAmigoBrandColors.SecondaryGold)
                                Spacer(Modifier.width(8.dp))
                                Text("Review & Confirm Proposal", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Section Switcher: My Proposals vs Customer Requests
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = BookAmigoBrandColors.White, border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle)) {
                        TabRow(
                            selectedTabIndex = activeTab,
                            containerColor = BookAmigoBrandColors.White,
                            contentColor = BookAmigoBrandColors.PrimaryNavy,
                            indicator = { positions ->
                                TabRowDefaults.SecondaryIndicator(
                                    Modifier.tabIndicatorOffset(positions[activeTab]),
                                    color = BookAmigoBrandColors.SecondaryGold,
                                )
                            },
                        ) {
                            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("My Proposals (${agentProposals.size})", fontWeight = FontWeight.SemiBold) })
                            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Customer Requests (${customerRequests.size})", fontWeight = FontWeight.SemiBold) })
                        }
                    }
                }

                if (loading && data == null) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                        }
                    }
                } else {
                    val displayed = if (activeTab == 0) agentProposals else customerRequests
                    if (displayed.isEmpty()) {
                        item {
                            SectionCard(
                                title = if (activeTab == 0) "No Proposals Submitted" else "No Customer Requests",
                            ) {
                                Text(
                                    text = if (activeTab == 0) {
                                        "Proposals you create for active jobs appear here with live Customer approval and payment status."
                                    } else {
                                        "Additional work requests sent by Customers on your active bookings appear here for quotation."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                )
                            }
                        }
                    } else {
                        items(displayed, key = { it.id }) { item ->
                            AdditionalWorkCard(
                                item = item,
                                onQuoteCustomerRequest = { quotingItem = item },
                                onOpenJob = { onOpenBookingDetails(item.bookingId) },
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun AdditionalWorkCard(
    item: AdditionalWorkItemDto,
    onQuoteCustomerRequest: () -> Unit,
    onOpenJob: () -> Unit,
) {
    SectionCard(title = "${item.bookingReference} • ${item.title}") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${item.serviceName} • ${item.customerDisplayName}", style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText, modifier = Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(50),
                color = when (item.status.uppercase()) {
                    "APPROVED" -> BookAmigoBrandColors.Success.copy(alpha = 0.14f)
                    "REJECTED", "CANCELLED" -> BookAmigoBrandColors.Error.copy(alpha = 0.12f)
                    else -> BookAmigoBrandColors.GoldTintSurface
                },
            ) {
                Text(
                    text = additionalWorkStatusLabel(item.status),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = when (item.status.uppercase()) {
                        "APPROVED" -> BookAmigoBrandColors.Success
                        "REJECTED", "CANCELLED" -> BookAmigoBrandColors.Error
                        else -> BookAmigoBrandColors.PrimaryNavy
                    },
                )
            }
        }

        Text(item.description, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.PrimaryText)
        if (!item.reason.isNullOrBlank()) {
            DetailField("Reason", item.reason)
        }
        if (!item.preferredTiming.isNullOrBlank()) {
            DetailField("Customer Timing", item.preferredTiming)
        }
        DetailField("Original Booking", formatInrFromPaise(item.originalBookingAmountPaise))
        if (item.proposedPricePaise != null && item.proposedPricePaise > 0) {
            DetailField("Additional Charge", formatInrFromPaise(item.proposedPricePaise))
            DetailField("Revised Total", formatInrFromPaise(item.revisedTotalPaise), highlightGold = true)
        }
        if (item.proposedDurationMins != null) {
            DetailField("Extra Duration", "${item.proposedDurationMins} mins")
        }
        if (item.evidence.isNotEmpty()) {
            DetailField("Evidence Photos", "${item.evidence.size} private attachment(s) stored")
        }
        if (!item.customerDecisionNote.isNullOrBlank()) {
            DetailField("Customer Note", item.customerDecisionNote)
        }
        if (item.status == "APPROVED") {
            DetailField("Payment Status", additionalWorkPaymentLabel(item.paymentStatus), highlightGold = item.paymentStatus != "PAID")
        }
        DetailField("Submitted", formatIsoToIstShort(item.createdAt))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.initiatedBy == "CUSTOMER" && item.status == "AWAITING_AGENT_QUOTE") {
                Button(
                    onClick = onQuoteCustomerRequest,
                    modifier = Modifier.weight(1.2f),
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                ) { Text("Send Quote", fontWeight = FontWeight.Bold) }
            }
            OutlinedButton(onClick = onOpenJob, modifier = Modifier.weight(1f)) {
                Text("Job Details", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
