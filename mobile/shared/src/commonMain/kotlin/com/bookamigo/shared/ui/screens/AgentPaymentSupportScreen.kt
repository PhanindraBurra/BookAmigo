package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.CreatePaymentSupportRequest
import com.bookamigo.shared.model.PaymentSupportBookingRefDto
import com.bookamigo.shared.model.PaymentSupportCategoryDto
import com.bookamigo.shared.model.PaymentSupportOverviewResponse
import com.bookamigo.shared.model.SupportTicketDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.MediaPickResult
import com.bookamigo.shared.platform.createMediaCaptureAdapter
import com.bookamigo.shared.platform.currentUtcMillis
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

private val SENSITIVE_CARD_REGEX = Regex("\\b(?:\\d[ -]?){15,19}\\b")
private val SENSITIVE_SECRET_REGEX = Regex("(?i)\\b(cvv|cvc|upi\\s*pin|atm\\s*pin|otp)\\b\\s*[:=]?\\s*\\d{3,6}")

internal fun validatePaymentSupportInput(
    categoryId: String?,
    subject: String,
    message: String,
    paymentReference: String = "",
    transactionReference: String = "",
): String? {
    if (categoryId.isNullOrBlank()) return "Select a payment support category first."
    if (subject.trim().isBlank()) return "Enter a brief subject for your support request."
    if (message.trim().length < 10) return "Describe the payment issue in at least 10 characters."
    val combined = "$subject $message $paymentReference $transactionReference"
    if (SENSITIVE_CARD_REGEX.containsMatchIn(combined) || SENSITIVE_SECRET_REGEX.containsMatchIn(combined)) {
        return "Never enter full card numbers, CVV, OTPs, or PINs in support queries."
    }
    return null
}

internal fun paymentSupportStatusLabel(status: String): String = when (status.uppercase()) {
    "OPEN" -> "Open"
    "IN_REVIEW" -> "In Review"
    "RESOLVED" -> "Resolved"
    "CLOSED" -> "Closed"
    else -> status.replace('_', ' ')
}

internal fun whatsappEscalationNote(status: String): String = when (status.uppercase()) {
    "SENT" -> "Administrator WhatsApp notification sent."
    "FAILED" -> "Saved in Admin Panel; WhatsApp delivery failed and will require manual review."
    else -> "Saved in Admin Panel (WhatsApp Business webhook is not configured in environment)."
}

/**
 * Screen 21 — Agent Payment Support Assistant.
 */
@Composable
fun AgentPaymentSupportScreen(
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onOpenBookingDetails: (String) -> Unit = {},
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val mediaAdapter = remember { createMediaCaptureAdapter() }

    var overview by remember { mutableStateOf<PaymentSupportOverviewResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var selectedBookingId by remember { mutableStateOf<String?>(null) }
    var subjectInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }
    var paymentRefInput by remember { mutableStateOf("") }
    var txnRefInput by remember { mutableStateOf("") }
    var uploadedEvidencePaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var uploadingEvidence by remember { mutableStateOf(false) }

    var formError by remember { mutableStateOf<String?>(null) }
    var submitSuccessTicket by remember { mutableStateOf<SupportTicketDto?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var idempotencyKey by remember { mutableStateOf("sup-${currentUtcMillis()}") }
    var expandedTicketId by remember { mutableStateOf<String?>(null) }

    suspend fun loadSupport(silent: Boolean) {
        if (!silent && overview == null) isLoading = true else isRefreshing = true
        when (val res = apiClient.getAgentPaymentSupport()) {
            is ApiResult.Success -> {
                overview = res.data
                loadError = null
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else loadError = res.message
            }
        }
        isLoading = false
        isRefreshing = false
    }

    LaunchedEffect(Unit) { loadSupport(silent = false) }

    fun attachSupportEvidence() {
        if (uploadingEvidence) return
        scope.launch {
            uploadingEvidence = true
            formError = null
            when (val picked = mediaAdapter.pickDocument(listOf("image/*", "application/pdf"))) {
                is MediaPickResult.Success -> {
                    val file = picked.file
                    when (val signRes = apiClient.createSupportEvidenceUploadUrl(file.fileName, file.mimeType, file.bytes.size)) {
                        is ApiResult.Success -> {
                            when (val up = apiClient.uploadBytesToSignedUrl(signRes.data.signedUrl, file.mimeType, file.bytes)) {
                                is ApiResult.Success -> uploadedEvidencePaths = uploadedEvidencePaths + signRes.data.path
                                is ApiResult.Error -> formError = up.message
                            }
                        }
                        is ApiResult.Error -> {
                            if (isSessionFailureCode(signRes.code)) onSessionExpired() else formError = signRes.message
                        }
                    }
                }
                is MediaPickResult.PermissionDenied -> formError = picked.message
                is MediaPickResult.Error -> formError = picked.message
                MediaPickResult.Cancelled -> Unit
            }
            uploadingEvidence = false
        }
    }

    fun submitSupportCase() {
        if (isSubmitting) return
        val validation = validatePaymentSupportInput(
            categoryId = selectedCategoryId,
            subject = subjectInput,
            message = messageInput,
            paymentReference = paymentRefInput,
            transactionReference = txnRefInput,
        )
        if (validation != null) {
            formError = validation
            return
        }
        val catId = selectedCategoryId ?: return
        isSubmitting = true
        formError = null
        scope.launch {
            val req = CreatePaymentSupportRequest(
                category = catId,
                subject = subjectInput.trim(),
                message = messageInput.trim(),
                bookingId = selectedBookingId,
                paymentReference = paymentRefInput.trim().takeIf { it.isNotBlank() },
                transactionReference = txnRefInput.trim().takeIf { it.isNotBlank() },
                evidencePaths = uploadedEvidencePaths,
                idempotencyKey = idempotencyKey,
            )
            when (val res = apiClient.createAgentPaymentSupportCase(req)) {
                is ApiResult.Success -> {
                    submitSuccessTicket = res.data.ticket
                    messageInput = ""
                    paymentRefInput = ""
                    txnRefInput = ""
                    uploadedEvidencePaths = emptyList()
                    idempotencyKey = "sup-${currentUtcMillis()}"
                    loadSupport(silent = true)
                }
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) onSessionExpired() else formError = res.message
                }
            }
            isSubmitting = false
        }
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
                                text = "Payment Support Assistant",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = overview?.let { "${it.userRole} • ${it.agentReference}" } ?: "Partner Payment Helpdesk",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { loadSupport(silent = true) } }, enabled = !isRefreshing) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh support cases", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                    }
                }
            }

            if (isLoading && overview == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                    Spacer(Modifier.height(10.dp))
                    Text("Loading Payment Support Assistant...", color = BookAmigoBrandColors.SecondaryText)
                }
                return@Column
            }

            val data = overview
            val categories = data?.categories.orEmpty()
            val eligibleBookings = data?.eligibleBookings.orEmpty()
            val tickets = data?.tickets.orEmpty()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (loadError != null) {
                    item {
                        SupportBanner(
                            title = "Could not load support history",
                            message = loadError!!,
                            isError = true,
                        )
                    }
                }

                // Hero prompt + privacy guard
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.SupportAgent, contentDescription = null, tint = BookAmigoBrandColors.PrimaryNavy)
                                Text(
                                    text = "How can we help you with payments?",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                            Text(
                                text = "Select a payment topic below to raise a tracked support case. Security note: never share full card numbers, CVV, OTPs, UPI PINs, or bank passwords.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                }

                // Confirmation card after submitting
                submitSuccessTicket?.let { created ->
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = BookAmigoBrandColors.Success.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, BookAmigoBrandColors.Success.copy(alpha = 0.45f)),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BookAmigoBrandColors.Success)
                                    Text(
                                        text = "Support Case Created • ${created.caseReference ?: created.id}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.Success,
                                    )
                                }
                                Text(
                                    text = "Status: ${paymentSupportStatusLabel(created.status)} • Role: ${created.userRole}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoBrandColors.PrimaryText,
                                )
                                Text(
                                    text = whatsappEscalationNote(created.whatsappEscalationStatus),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                )
                            }
                        }
                    }
                }

                // Selectable Categories
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "1. Select Issue Category",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                        categories.forEach { cat ->
                            val isSelected = selectedCategoryId == cat.id
                            CategoryCard(
                                category = cat,
                                selected = isSelected,
                                onClick = {
                                    selectedCategoryId = cat.id
                                    if (subjectInput.isBlank() || categories.any { it.title == subjectInput }) {
                                        subjectInput = cat.title
                                    }
                                    formError = null
                                },
                            )
                        }
                    }
                }

                // Structured Form once a category is picked
                if (selectedCategoryId != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = BookAmigoBrandColors.White,
                            border = BorderStroke(1.5.dp, BookAmigoBrandColors.SecondaryGold),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "2. Case Details",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    InfoPill("Role: ${data?.userRole ?: "AGENT"}")
                                    if (!data?.agentReference.isNullOrBlank()) {
                                        InfoPill("Ref: ${data?.agentReference}")
                                    }
                                }

                                if (eligibleBookings.isNotEmpty()) {
                                    Text(
                                        text = "Link Booking (Optional)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilterChip(
                                                selected = selectedBookingId == null,
                                                onClick = { selectedBookingId = null },
                                                label = { Text("No Booking") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                                    selectedLabelColor = BookAmigoBrandColors.White,
                                                ),
                                            )
                                        }
                                        eligibleBookings.take(6).forEach { bk ->
                                            BookingRefChip(
                                                booking = bk,
                                                selected = selectedBookingId == bk.bookingId,
                                                onClick = { selectedBookingId = bk.bookingId },
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = subjectInput,
                                    onValueChange = { subjectInput = it },
                                    label = { Text("Subject") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = paymentRefInput,
                                        onValueChange = { paymentRefInput = it },
                                        label = { Text("Payment Ref (optional)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        value = txnRefInput,
                                        onValueChange = { txnRefInput = it },
                                        label = { Text("Txn ID (optional)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                OutlinedTextField(
                                    value = messageInput,
                                    onValueChange = { messageInput = it },
                                    label = { Text("Describe what happened *") },
                                    placeholder = { Text("Include amount, date/time, and exact error seen...") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                OutlinedButton(
                                    onClick = { attachSupportEvidence() },
                                    enabled = !uploadingEvidence && !isSubmitting,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Default.AttachFile, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (uploadingEvidence) {
                                            "Uploading screenshot / receipt..."
                                        } else if (uploadedEvidencePaths.isEmpty()) {
                                            "Attach Screenshot or PDF (optional, <= 5 MB)"
                                        } else {
                                            "Attached ${uploadedEvidencePaths.size} file(s) • Add another"
                                        },
                                    )
                                }

                                formError?.let {
                                    SupportBanner(title = "Check your entry", message = it, isError = true)
                                }

                                Button(
                                    onClick = { submitSupportCase() },
                                    enabled = !isSubmitting && !uploadingEvidence,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BookAmigoBrandColors.PrimaryNavy,
                                        contentColor = BookAmigoBrandColors.White,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Submitting Case...")
                                    } else {
                                        Text("Submit Support Request", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Existing support case history
                item {
                    HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "My Support Requests (${tickets.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }

                if (tickets.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = BookAmigoBrandColors.White,
                            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                        ) {
                            Text(
                                text = "No support cases submitted yet. Select a category above if you need assistance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(tickets, key = { it.id }) { ticket ->
                        val isExpanded = expandedTicketId == ticket.id
                        SupportTicketCard(
                            ticket = ticket,
                            expanded = isExpanded,
                            onToggleExpand = { expandedTicketId = if (isExpanded) null else ticket.id },
                            onOpenBooking = { bid -> onOpenBookingDetails(bid) },
                        )
                    }
                }
            }
        }
    }
}

private fun iconForSupportCategory(id: String): ImageVector = when (id.uppercase()) {
    "PAYMENT_CONFIRMATION" -> Icons.Default.CheckCircle
    "FAILED_TRANSACTION" -> Icons.Default.ErrorOutline
    "PENDING_PAYMENT" -> Icons.Default.HourglassEmpty
    "PAYMENT_ERROR" -> Icons.Default.ReportProblem
    "AGENT_EARNINGS_QUERY" -> Icons.Default.AccountBalanceWallet
    "AGENT_PAYOUT_QUERY" -> Icons.Default.AccountBalance
    else -> Icons.Default.HelpOutline
}

@Composable
private fun CategoryCard(
    category: PaymentSupportCategoryDto,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) BookAmigoBrandColors.GoldTintSurface else BookAmigoBrandColors.White,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = iconForSupportCategory(category.id),
                contentDescription = null,
                tint = BookAmigoBrandColors.PrimaryNavy,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                )
                if (category.description.isNotBlank()) {
                    Text(
                        text = category.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookingRefChip(
    booking: PaymentSupportBookingRefDto,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.LightBackground,
        border = BorderStroke(1.dp, if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.BorderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${booking.reference} • ${booking.serviceName}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) BookAmigoBrandColors.White else BookAmigoBrandColors.PrimaryNavy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = formatInrFromPaise(booking.totalAmountPaise),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.SecondaryText,
            )
        }
    }
}

@Composable
private fun SupportTicketCard(
    ticket: SupportTicketDto,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenBooking: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleExpand),
        shape = RoundedCornerShape(14.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ticket.caseReference ?: "#${ticket.id.takeLast(6).uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                    Text(
                        text = ticket.subject,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                }
                val isResolved = ticket.status.equals("RESOLVED", true) || ticket.status.equals("CLOSED", true)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isResolved) BookAmigoBrandColors.Success.copy(alpha = 0.12f) else BookAmigoBrandColors.GoldTintSurface,
                ) {
                    Text(
                        text = paymentSupportStatusLabel(ticket.status),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isResolved) BookAmigoBrandColors.Success else BookAmigoBrandColors.PrimaryNavy,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = ticket.message,
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
                maxLines = if (expanded) 20 else 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (expanded) {
                HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.6f))
                Text(
                    text = "Category: ${ticket.category.replace('_', ' ')} • ${whatsappEscalationNote(ticket.whatsappEscalationStatus)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
                ticket.paymentReference?.let { Text("Payment Ref: $it", style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.PrimaryText) }
                ticket.transactionReference?.let { Text("Txn ID: $it", style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.PrimaryText) }
                if (ticket.evidence.isNotEmpty()) {
                    Text("Attachments: ${ticket.evidence.size} file(s)", style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.PrimaryNavy)
                }
                ticket.adminNote?.let { note ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BookAmigoBrandColors.GoldTintSurface,
                    ) {
                        Text(
                            text = "Team Update: $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoBrandColors.PrimaryNavy,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                ticket.bookingId?.let { bid ->
                    OutlinedButton(onClick = { onOpenBooking(bid) }) {
                        Text("Open Booking ${ticket.bookingReference ?: ""}".trim())
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = BookAmigoBrandColors.GoldTintSurface,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = BookAmigoBrandColors.PrimaryNavy,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SupportBanner(title: String, message: String, isError: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isError) BookAmigoBrandColors.Error.copy(alpha = 0.08f) else BookAmigoBrandColors.GoldTintSurface,
        border = BorderStroke(1.dp, if (isError) BookAmigoBrandColors.Error.copy(alpha = 0.4f) else BookAmigoBrandColors.BorderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = if (isError) BookAmigoBrandColors.Error else BookAmigoBrandColors.PrimaryNavy,
            )
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryText)
                Text(message, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
            }
        }
    }
}
