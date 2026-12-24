package com.bookamigo.shared.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AdditionalWorkItemDto
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.model.BookingDetailResponse
import com.bookamigo.shared.model.BookingLocationDto
import com.bookamigo.shared.model.BookingStatusEventDto
import com.bookamigo.shared.model.CreateCustomerAdditionalWorkRequest
import com.bookamigo.shared.model.PaymentStatusDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.AuthorizedMap
import com.bookamigo.shared.platform.RazorpayCheckoutResult
import com.bookamigo.shared.platform.createRazorpayCheckoutAdapter
import com.bookamigo.shared.platform.currentUtcMillis
import com.bookamigo.shared.platform.openNavigation
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.BookAmigoCard
import com.bookamigo.shared.ui.components.BookAmigoEmptyState
import com.bookamigo.shared.ui.components.BookAmigoErrorBanner
import com.bookamigo.shared.ui.components.BookAmigoPrimaryButton
import com.bookamigo.shared.ui.components.BookAmigoSecondaryButton
import com.bookamigo.shared.ui.components.BookAmigoSkeletonCard
import com.bookamigo.shared.ui.components.BookAmigoStatusBadge
import com.bookamigo.shared.ui.components.BookAmigoTextField
import com.bookamigo.shared.util.formatDurationLabel
import com.bookamigo.shared.util.formatIstDateTime
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

private data class TrackingMilestone(
    val title: String,
    val subtitle: String,
    val reached: Boolean,
    val active: Boolean,
    val timestamp: String? = null,
)

private fun buildTrackingMilestones(
    bookingStatus: String,
    payment: PaymentStatusDto?,
    history: List<BookingStatusEventDto>,
    escrow: com.bookamigo.shared.model.EscrowSplitDto? = null,
): List<TrackingMilestone> {
    val normalized = bookingStatus.uppercase()
    val paid = payment?.status == "PAID"
    val splitDone = escrow?.status == "SPLIT_COMPLETED" || (normalized == "COMPLETED" && paid)
    val cancelled = normalized in setOf("CANCELLED", "REJECTED", "DISPUTED")
    val stageRank = when (normalized) {
        "PENDING", "PENDING_PAYMENT" -> 1
        "AWAITING_AGENT" -> 3
        "ACCEPTED", "CONFIRMED", "ASSIGNED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS" -> 4
        "COMPLETED" -> 5
        else -> 1
    }
    fun timeFor(vararg statuses: String): String? =
        history.lastOrNull { it.status.uppercase() in statuses }?.createdAt?.let { formatIstDateTime(it, includeZone = false) }

    val paidAmountRs = (escrow?.totalPaidPaise?.takeIf { it > 0 } ?: payment?.amount ?: 0) / 100
    val platformFeeRs = (escrow?.platformFeePaise ?: 0) / 100
    val serviceFeeRs = (escrow?.serviceFeePaise ?: 0) / 100

    return listOf(
        TrackingMilestone(
            title = "1. Order Placed (Prepaid Only)",
            subtitle = "Booking registered on BookAmigo. Online payment required (no Cash on Delivery).",
            reached = true,
            active = !paid && !cancelled,
            timestamp = timeFor("PENDING_PAYMENT", "PENDING") ?: history.firstOrNull()?.createdAt?.let { formatIstDateTime(it, includeZone = false) },
        ),
        TrackingMilestone(
            title = "2. Payment Confirmed (Admin Wallet)",
            subtitle = if (paid) {
                "Paid ₹$paidAmountRs via Razorpay. Held securely in BookAmigo Admin escrow wallet until service completion."
            } else if (cancelled) {
                "Payment not completed before booking ended ($normalized)."
            } else {
                "Complete online payment via Razorpay to notify and assign a verified professional."
            },
            reached = paid,
            active = !paid && !cancelled,
            timestamp = payment?.createdAt?.let { formatIstDateTime(it, includeZone = false) },
        ),
        TrackingMilestone(
            title = "3. Agent Requested",
            subtitle = if (cancelled) {
                "Booking ended ($normalized)."
            } else if (paid) {
                "Payment verified! Request dispatched to verified BookAmigo professionals."
            } else {
                "Professionals will be notified immediately after online payment succeeds."
            },
            reached = paid && stageRank >= 3,
            active = paid && stageRank == 3 && !cancelled,
            timestamp = timeFor("AWAITING_AGENT"),
        ),
        TrackingMilestone(
            title = "4. Agent Visiting & Service",
            subtitle = when (normalized) {
                "ON_THE_WAY" -> "Professional is on the way to your address."
                "ARRIVED" -> "Professional has arrived at your address."
                "IN_PROGRESS" -> "Professional arrived and service work is in progress."
                "ACCEPTED", "CONFIRMED", "ASSIGNED" -> "Professional accepted and is visiting your location."
                else -> "Assigned professional visits your address and completes the service."
            },
            reached = stageRank >= 4,
            active = stageRank == 4 && !cancelled,
            timestamp = timeFor("ACCEPTED", "CONFIRMED", "ASSIGNED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS"),
        ),
        TrackingMilestone(
            title = "5. Work Completed & Split Settled",
            subtitle = when {
                splitDone && platformFeeRs > 0 && serviceFeeRs > 0 ->
                    "Service complete! ₹$platformFeeRs (15% platform fee) moved to Admin account & ₹$serviceFeeRs service fee credited to Agent for Saturday payout."
                splitDone ->
                    "Service complete! 15% platform fee routed to Admin account & service fee credited to Agent for Saturday payout."
                else ->
                    "Once work completes, 15% platform fee moves to Admin account and the full service fee moves to the Agent."
            },
            reached = splitDone,
            active = normalized == "COMPLETED" && !splitDone && !cancelled,
            timestamp = escrow?.splitAt?.let { formatIstDateTime(it, includeZone = false) } ?: timeFor("COMPLETED"),
        ),
    )
}

@Composable
fun CustomerTrackingScreen(
    bookingId: String,
    apiClient: BookAmigoApiClient,
    currentUser: AuthUser? = null,
    onOpenChat: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val razorpayAdapter = remember { createRazorpayCheckoutAdapter() }

    var detail by remember(bookingId) { mutableStateOf<BookingDetailResponse?>(null) }
    var loading by remember(bookingId) { mutableStateOf(true) }
    var error by remember(bookingId) { mutableStateOf<String?>(null) }

    var connected by remember(bookingId) { mutableStateOf(false) }
    var lastSignal by remember(bookingId) { mutableStateOf<String?>(null) }
    var location by remember(bookingId) { mutableStateOf<BookingLocationDto?>(null) }

    var paymentBusy by remember(bookingId) { mutableStateOf(false) }
    var paymentFeedback by remember(bookingId) { mutableStateOf<String?>(null) }
    var paymentError by remember(bookingId) { mutableStateOf<String?>(null) }

    var additionalWorkItems by remember(bookingId) { mutableStateOf<List<AdditionalWorkItemDto>>(emptyList()) }
    var showRequestAdditionalWork by remember(bookingId) { mutableStateOf(false) }
    var extraWorkTitle by remember(bookingId) { mutableStateOf("") }
    var extraWorkDescription by remember(bookingId) { mutableStateOf("") }
    var awBusyId by remember(bookingId) { mutableStateOf<String?>(null) }
    var awFeedback by remember(bookingId) { mutableStateOf<String?>(null) }
    var awError by remember(bookingId) { mutableStateOf<String?>(null) }

    var confirmCancel by remember(bookingId) { mutableStateOf(false) }
    var cancelBusy by remember(bookingId) { mutableStateOf(false) }
    var cancelError by remember(bookingId) { mutableStateOf<String?>(null) }

    var extraWorkAnswer by remember(bookingId) { mutableStateOf<String?>(null) }
    var reportedWorkText by remember(bookingId) { mutableStateOf("") }
    var reportedExtraAmountRupees by remember(bookingId) { mutableStateOf("") }
    var extraReportBusy by remember(bookingId) { mutableStateOf(false) }
    var extraReportMessage by remember(bookingId) { mutableStateOf<String?>(null) }
    var extraReportError by remember(bookingId) { mutableStateOf<String?>(null) }

    var reviewRating by remember(bookingId) { mutableStateOf(5) }
    var reviewComment by remember(bookingId) { mutableStateOf("") }
    var reviewSaved by remember(bookingId) { mutableStateOf(false) }
    var reviewBusy by remember(bookingId) { mutableStateOf(false) }
    var reviewMessage by remember(bookingId) { mutableStateOf<String?>(null) }

    fun loadDetail() {
        scope.launch {
            loading = detail == null
            error = null
            when (val res = apiClient.getBookingDetail(bookingId)) {
                is ApiResult.Success -> {
                    detail = res.data
                    res.data.location?.let { location = it }
                    res.data.extraWorkReport?.let { rep ->
                        extraWorkAnswer = "YES"
                        if (rep.workDescription.isNotBlank()) reportedWorkText = rep.workDescription
                        if (rep.extraPaidPaise > 0) reportedExtraAmountRupees = (rep.extraPaidPaise / 100).toString()
                    }
                    res.data.review?.let { rev ->
                        reviewSaved = true
                        if (rev.rating in 1..5) reviewRating = rev.rating
                        if (!rev.comment.isNullOrBlank()) reviewComment = rev.comment
                    }
                    when (val awRes = apiClient.getCustomerBookingAdditionalWork(bookingId)) {
                        is ApiResult.Success -> additionalWorkItems = awRes.data.items
                        is ApiResult.Error -> Unit
                    }
                }
                is ApiResult.Error -> error = res.message
            }
            loading = false
        }
    }

    fun launchAdditionalWorkPayment(item: AdditionalWorkItemDto) {
        scope.launch {
            awBusyId = item.id
            awError = null
            awFeedback = null
            when (val orderRes = apiClient.createAdditionalWorkPaymentOrder(item.id)) {
                is ApiResult.Error -> awError = orderRes.message
                is ApiResult.Success -> {
                    val order = orderRes.data
                    if (order.alreadyPaid) {
                        awFeedback = "Additional work payment is already confirmed."
                        loadDetail()
                    } else if (!razorpayAdapter.isConfigured()) {
                        awError = "Razorpay checkout is unavailable on this device."
                    } else {
                        val checkoutRes = razorpayAdapter.openCheckout(
                            keyId = order.keyId,
                            orderId = order.orderId,
                            amountPaise = order.amount,
                            currency = order.currency,
                            description = "Extra work: ${item.title}",
                            customerName = currentUser?.name,
                            customerEmail = currentUser?.email,
                            customerPhone = currentUser?.phone,
                        )
                        when (checkoutRes) {
                            is RazorpayCheckoutResult.Success -> {
                                val resolvedOrderId = checkoutRes.orderId.ifBlank { order.orderId }
                                when (val verifyRes = apiClient.verifyAdditionalWorkPayment(
                                    itemId = item.id,
                                    orderId = resolvedOrderId,
                                    paymentId = checkoutRes.paymentId,
                                    signature = checkoutRes.signature,
                                )) {
                                    is ApiResult.Success -> {
                                        awFeedback = "Extra work payment confirmed via Razorpay!"
                                        loadDetail()
                                    }
                                    is ApiResult.Error -> awError = verifyRes.message
                                }
                            }
                            is RazorpayCheckoutResult.Cancelled -> awError = "Extra work payment cancelled. You can retry anytime."
                            is RazorpayCheckoutResult.Error -> awError = checkoutRes.reason
                        }
                    }
                }
            }
            awBusyId = null
        }
    }

    fun connectRealtime() {
        scope.launch {
            when (val auth = apiClient.authorizeBookingRealtime(bookingId)) {
                is ApiResult.Error -> connected = false
                is ApiResult.Success -> {
                    connected = true
                    try {
                        apiClient.observeRealtime(auth.data["channel"].orEmpty()).collect {
                            lastSignal = "Live status updated just now"
                            loadDetail()
                            when (val update = apiClient.getBookingLocation(bookingId)) {
                                is ApiResult.Success -> location = update.data.location
                                is ApiResult.Error -> Unit
                            }
                        }
                    } catch (_: Exception) {
                        connected = false
                    }
                }
            }
        }
    }

    fun launchRazorpayPayment() {
        val currentBooking = detail?.booking ?: return
        scope.launch {
            paymentBusy = true
            paymentError = null
            paymentFeedback = null
            when (val orderRes = apiClient.createRazorpayOrder(bookingId)) {
                is ApiResult.Error -> paymentError = orderRes.message
                is ApiResult.Success -> {
                    val order = orderRes.data
                    if (order.alreadyPaid) {
                        paymentFeedback = "Payment is already confirmed."
                        loadDetail()
                    } else if (!razorpayAdapter.isConfigured()) {
                        paymentError = "Razorpay checkout is unavailable on this device."
                    } else {
                        val checkoutRes = razorpayAdapter.openCheckout(
                            keyId = order.keyId,
                            orderId = order.orderId,
                            amountPaise = order.amount,
                            currency = order.currency,
                            description = currentBooking.service?.name ?: "BookAmigo Home Service",
                            customerName = currentUser?.name,
                            customerEmail = currentUser?.email,
                            customerPhone = currentUser?.phone,
                        )
                        when (checkoutRes) {
                            is RazorpayCheckoutResult.Success -> {
                                val resolvedOrderId = checkoutRes.orderId.ifBlank { order.orderId }
                                when (val verifyRes = apiClient.verifyRazorpayPayment(
                                    bookingId = bookingId,
                                    orderId = resolvedOrderId,
                                    paymentId = checkoutRes.paymentId,
                                    signature = checkoutRes.signature,
                                )) {
                                    is ApiResult.Success -> {
                                        paymentFeedback = "Payment confirmed via Razorpay!"
                                        loadDetail()
                                    }
                                    is ApiResult.Error -> paymentError = verifyRes.message
                                }
                            }
                            is RazorpayCheckoutResult.Cancelled -> {
                                paymentError = "Payment cancelled. You can retry safely whenever ready."
                            }
                            is RazorpayCheckoutResult.Error -> {
                                apiClient.markRazorpayPaymentFailed(bookingId, order.orderId)
                                paymentError = checkoutRes.reason
                                loadDetail()
                            }
                        }
                    }
                }
            }
            paymentBusy = false
        }
    }

    LaunchedEffect(bookingId) {
        loadDetail()
        connectRealtime()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "Point-to-Point Tracking",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                    Text("Order #${bookingId.takeLast(8).uppercase()}", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                }
                IconButton(onClick = { loadDetail() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh status", tint = BookAmigoColors.NightNavyPrimary)
                }
            }
        }

        if (loading && detail == null) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null && detail == null) {
            item {
                BookAmigoErrorBanner(error!!)
                BookAmigoSecondaryButton(text = "Try again", onClick = { loadDetail() })
            }
        } else {
            val currentDetail = detail ?: return@LazyColumn
            val booking = currentDetail.booking
            val payment = currentDetail.payment
            val isPaid = payment?.status == "PAID"
            val isCancelled = booking.status in setOf("CANCELLED", "REJECTED", "DISPUTED")

            item {
                BookAmigoCard {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            booking.service?.name ?: "BookAmigo Service",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        BookAmigoStatusBadge(
                            label = booking.status.replace("_", " "),
                            isPositive = booking.status == "COMPLETED" || isPaid,
                            isWarning = isCancelled,
                        )
                    }
                    Text(
                        "Amount: ₹${booking.totalAmount / 100} · ${formatDurationLabel(booking.durationMins ?: 60)}",
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                    if (booking.scheduledAt.isNotBlank()) {
                        Text(
                            "Scheduled: ${formatIstDateTime(booking.scheduledAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                    }
                    booking.address?.let { addr ->
                        val gpsTag = if (addr.lat != null && addr.lng != null) " (GPS pinned)" else ""
                        Text("Address: ${addr.label} · ${addr.line1}, ${addr.city} ${addr.pincode}$gpsTag", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                    }
                    booking.agent?.name?.let { proName ->
                        Text("Professional: $proName", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                    if (!isCancelled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookAmigoSecondaryButton(
                                text = "Chat with Pro",
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenChat(bookingId) },
                            )
                            BookAmigoSecondaryButton(
                                text = if (connected) "Live Sync On" else "Sync Status",
                                modifier = Modifier.weight(1f),
                                onClick = { loadDetail(); if (!connected) connectRealtime() },
                            )
                        }
                        if (booking.status in setOf("PENDING_PAYMENT", "AWAITING_AGENT", "ACCEPTED", "CONFIRMED", "ASSIGNED")) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BookAmigoSecondaryButton(
                                    text = if (confirmCancel) "Keep Booking" else "Cancel Booking",
                                    modifier = Modifier.weight(1f),
                                    onClick = { confirmCancel = !confirmCancel; cancelError = null },
                                )
                                if (confirmCancel) {
                                    BookAmigoPrimaryButton(
                                        text = if (cancelBusy) "Cancelling..." else "Confirm Cancel",
                                        loading = cancelBusy,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            scope.launch {
                                                cancelBusy = true
                                                cancelError = null
                                                when (val cRes = apiClient.cancelBooking(bookingId)) {
                                                    is ApiResult.Success -> {
                                                        confirmCancel = false
                                                        loadDetail()
                                                    }
                                                    is ApiResult.Error -> cancelError = cRes.message
                                                }
                                                cancelBusy = false
                                            }
                                        },
                                    )
                                }
                            }
                            cancelError?.let { BookAmigoErrorBanner(it) }
                        }
                    }
                }
            }

            if (!isCancelled && (additionalWorkItems.isNotEmpty() || booking.status in setOf("ACCEPTED", "CONFIRMED", "ASSIGNED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS"))) {
                item {
                    BookAmigoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Additional Work & Quotes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoColors.NightNavyPrimary,
                                )
                                Text(
                                    "Request extra work or approve & pay your pro's quote.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoColors.NightNavySecondary,
                                )
                            }
                            if (booking.status != "COMPLETED") {
                                BookAmigoSecondaryButton(
                                    text = if (showRequestAdditionalWork) "Close" else "+ Extra Work",
                                    onClick = {
                                        showRequestAdditionalWork = !showRequestAdditionalWork
                                        awError = null
                                    },
                                )
                            }
                        }

                        awError?.let { BookAmigoErrorBanner(it) }
                        awFeedback?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.SemiBold)
                        }

                        if (showRequestAdditionalWork && booking.status != "COMPLETED") {
                            BookAmigoTextField(
                                value = extraWorkTitle,
                                onValueChange = { extraWorkTitle = it.take(120); awError = null },
                                label = "Extra work title (e.g., Fan Regulator Repair)",
                            )
                            BookAmigoTextField(
                                value = extraWorkDescription,
                                onValueChange = { extraWorkDescription = it.take(600); awError = null },
                                label = "Describe the extra work needed",
                            )
                            BookAmigoPrimaryButton(
                                text = if (awBusyId == "CREATE") "Sending Request..." else "Send Request to Pro",
                                loading = awBusyId == "CREATE",
                                enabled = awBusyId == null,
                                onClick = {
                                    val t = extraWorkTitle.trim()
                                    val d = extraWorkDescription.trim()
                                    if (t.length < 3 || d.length < 5) {
                                        awError = "Enter a clear title (min 3 chars) and description (min 5 chars)."
                                        return@BookAmigoPrimaryButton
                                    }
                                    scope.launch {
                                        awBusyId = "CREATE"
                                        awError = null
                                        awFeedback = null
                                        when (val createRes = apiClient.createCustomerAdditionalWorkRequest(
                                            bookingId = bookingId,
                                            request = CreateCustomerAdditionalWorkRequest(
                                                title = t,
                                                description = d,
                                                idempotencyKey = "cust_aw_${currentUtcMillis()}",
                                            ),
                                        )) {
                                            is ApiResult.Success -> {
                                                extraWorkTitle = ""
                                                extraWorkDescription = ""
                                                showRequestAdditionalWork = false
                                                awFeedback = "Extra work request sent to your professional."
                                                loadDetail()
                                            }
                                            is ApiResult.Error -> awError = createRes.message
                                        }
                                        awBusyId = null
                                    }
                                },
                            )
                        }

                        if (additionalWorkItems.isEmpty()) {
                            Text(
                                "No extra work items yet. Tap + Extra Work if you need anything added during the visit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoColors.NightNavySecondary,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                additionalWorkItems.forEach { item ->
                                    val normalizedStatus = item.status.uppercase()
                                    val isPaidExtra = item.paymentStatus.equals("PAID", ignoreCase = true) || normalizedStatus == "PAID"
                                    val pricePaise = item.proposedPricePaise ?: 0
                                    Surface(
                                        color = BookAmigoColors.WarmBeigeSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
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
                                                Text(item.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                                BookAmigoStatusBadge(
                                                    label = if (isPaidExtra) "PAID" else normalizedStatus,
                                                    isPositive = isPaidExtra || normalizedStatus == "APPROVED",
                                                    isWarning = normalizedStatus == "REJECTED",
                                                )
                                            }
                                            if (item.description.isNotBlank()) {
                                                Text(item.description, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                                            }
                                            Text(
                                                buildString {
                                                    append(if (item.initiatedBy == "CUSTOMER") "Your request" else "Pro quote")
                                                    if (pricePaise > 0) append(" · Quote: ₹${pricePaise / 100}")
                                                    if (item.proposedDurationMins != null && item.proposedDurationMins > 0) {
                                                        append(" · ${formatDurationLabel(item.proposedDurationMins)}")
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BookAmigoColors.NightNavyPrimary,
                                            )
                                            if (normalizedStatus == "PROPOSED" || (normalizedStatus == "SUBMITTED" && item.initiatedBy == "AGENT" && pricePaise > 0)) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    BookAmigoSecondaryButton(
                                                        text = "Decline",
                                                        modifier = Modifier.weight(1f),
                                                        onClick = {
                                                            if (awBusyId != null) return@BookAmigoSecondaryButton
                                                            scope.launch {
                                                                awBusyId = item.id
                                                                awError = null
                                                                when (val decRes = apiClient.decideAdditionalWorkProposal(item.id, "REJECT")) {
                                                                    is ApiResult.Success -> {
                                                                        awFeedback = "Quote declined."
                                                                        loadDetail()
                                                                    }
                                                                    is ApiResult.Error -> awError = decRes.message
                                                                }
                                                                awBusyId = null
                                                            }
                                                        },
                                                    )
                                                    BookAmigoPrimaryButton(
                                                        text = if (awBusyId == item.id) "Approving..." else "Approve ₹${pricePaise / 100}",
                                                        loading = awBusyId == item.id,
                                                        enabled = awBusyId == null,
                                                        modifier = Modifier.weight(1f),
                                                        onClick = {
                                                            scope.launch {
                                                                awBusyId = item.id
                                                                awError = null
                                                                when (val decRes = apiClient.decideAdditionalWorkProposal(item.id, "APPROVE")) {
                                                                    is ApiResult.Success -> {
                                                                        awFeedback = "Additional work quote approved."
                                                                        loadDetail()
                                                                    }
                                                                    is ApiResult.Error -> awError = decRes.message
                                                                }
                                                                awBusyId = null
                                                            }
                                                        },
                                                    )
                                                }
                                            } else if (normalizedStatus == "APPROVED" && pricePaise > 0 && !isPaidExtra) {
                                                BookAmigoPrimaryButton(
                                                    text = if (awBusyId == item.id) "Opening Razorpay..." else "Pay Extra ₹${pricePaise / 100}",
                                                    loading = awBusyId == item.id,
                                                    enabled = awBusyId == null,
                                                    onClick = { launchAdditionalWorkPayment(item) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isCancelled) {
                val escrow = currentDetail.escrow
                val workCompleted = booking.status == "COMPLETED"
                val splitDone = escrow?.status == "SPLIT_COMPLETED" || (workCompleted && isPaid)
                item {
                    BookAmigoCard {
                        Text(
                            when {
                                splitDone -> "Payment Split Completed"
                                isPaid -> "Held Safely in Admin Escrow Wallet"
                                else -> "Prepaid Payment Required (No COD)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        if (isPaid) {
                            val totalPaise = escrow?.totalPaidPaise?.takeIf { it > 0 } ?: payment?.amount ?: booking.totalAmount
                            val svcPaise = escrow?.serviceFeePaise ?: kotlin.math.round(totalPaise / 1.15).toInt()
                            val feePaise = escrow?.platformFeePaise ?: (totalPaise - svcPaise)
                            BookAmigoStatusBadge(
                                label = if (splitDone) {
                                    "Split Settled · ₹${totalPaise / 100}"
                                } else {
                                    "In Admin Escrow · ₹${totalPaise / 100}"
                                },
                                isPositive = true,
                            )
                            Text(
                                if (splitDone) {
                                    "Work completed! Your payment of ₹${totalPaise / 100} has been split: ₹${feePaise / 100} (15% platform fee) to Admin account and ₹${svcPaise / 100} service fee to your professional for weekly Saturday payout."
                                } else {
                                    "Paid via Razorpay (online only). ₹${totalPaise / 100} is held safely in the BookAmigo Admin wallet. Once work is completed, ₹${feePaise / 100} (15% platform fee) goes to Admin and ₹${svcPaise / 100} goes to your professional."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoColors.NightNavySecondary,
                            )
                        } else {
                            Text(
                                "Online payment via Razorpay (UPI, Cards, Netbanking) is required before we assign a professional. Cash on Delivery is not available. Your payment is held safely in the BookAmigo Admin wallet until work is completed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoColors.NightNavyPrimary,
                            )
                            paymentError?.let { BookAmigoErrorBanner(it) }
                            paymentFeedback?.let { Text(it, color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall) }
                            BookAmigoPrimaryButton(
                                text = if (paymentBusy) "Opening Razorpay..." else "Pay Now via Razorpay · ₹${booking.totalAmount / 100}",
                                loading = paymentBusy,
                                onClick = { if (!paymentBusy) launchRazorpayPayment() },
                            )
                        }
                    }
                }
            }

            item {
                val milestones = buildTrackingMilestones(booking.status, payment, currentDetail.statusHistory, currentDetail.escrow)
                BookAmigoCard {
                    Text("Order Journey", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        milestones.forEachIndexed { idx, step ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .background(
                                                color = when {
                                                    step.reached -> BookAmigoColors.GoldenYellowAccent
                                                    step.active -> BookAmigoColors.NightNavyPrimary
                                                    else -> BookAmigoColors.WarmBeigeSurface
                                                },
                                                shape = CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (step.reached) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BookAmigoColors.NightNavyPrimary, modifier = Modifier.size(16.dp))
                                        } else {
                                            Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, color = if (step.active) Color.White else BookAmigoColors.NightNavySecondary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (idx < milestones.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .height(22.dp)
                                                .background(if (step.reached) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.WarmBeigeSurface),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            step.title,
                                            modifier = Modifier.weight(1f),
                                            fontWeight = if (step.reached || step.active) FontWeight.Bold else FontWeight.Medium,
                                            color = if (step.reached || step.active) BookAmigoColors.NightNavyPrimary else BookAmigoColors.NightNavySecondary,
                                        )
                                        step.timestamp?.let { ts ->
                                            Text(
                                                ts,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BookAmigoColors.NightNavySecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    Text(step.subtitle, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                                }
                            }
                        }
                    }
                }
            }

            item {
                BookAmigoCard {
                    Text("Live Professional Location", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (location != null) {
                        Text("Last updated: ${formatIstDateTime(location!!.recordedAt)}", style = MaterialTheme.typography.bodySmall)
                        AuthorizedMap(location!!.latitude, location!!.longitude, booking.agent?.name ?: "Professional")
                        Spacer(Modifier.height(6.dp))
                        BookAmigoSecondaryButton(
                            text = "Open in Maps",
                            onClick = { openNavigation(location!!.latitude, location!!.longitude) },
                        )
                    } else {
                        Text(
                            lastSignal ?: "Live map appears automatically once the assigned professional starts visiting your address.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoColors.NightNavySecondary,
                        )
                    }
                }
            }

            if (booking.status == "COMPLETED") {
                val existingReport = detail?.extraWorkReport
                item {
                    BookAmigoCard {
                        Text(
                            "Was any extra work done outside this booking?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        Text(
                            "If extra work was performed and paid directly, report it here so Admin can review it and deduct that extra amount from the professional's next payout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoColors.NightNavySecondary,
                        )
                        if (existingReport != null) {
                            Surface(
                                color = BookAmigoColors.WarmBeigeSurface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        "Extra work reported to Admin",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoColors.NightNavyPrimary,
                                    )
                                    Text(
                                        "Work: ${existingReport.workDescription}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BookAmigoColors.NightNavyPrimary,
                                    )
                                    Text(
                                        "Extra paid: ₹${existingReport.extraPaidPaise / 100}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BookAmigoColors.NightNavyPrimary,
                                    )
                                    Text(
                                        "Status: ${existingReport.status.replace('_', ' ')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookAmigoColors.NightNavySecondary,
                                    )
                                    Text(
                                        "Queued for Admin verification and deduction from the agent's next work payout.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BookAmigoColors.NightNavySecondary,
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                listOf("NO" to "No extra work", "YES" to "Yes, extra work done").forEach { (key, label) ->
                                    val selected = extraWorkAnswer == key
                                    Surface(
                                        onClick = {
                                            extraWorkAnswer = key
                                            extraReportError = null
                                            extraReportMessage = null
                                        },
                                        color = if (selected) BookAmigoColors.NightNavyPrimary else BookAmigoColors.WarmBeigeSurface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = label,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) Color.White else BookAmigoColors.NightNavyPrimary,
                                        )
                                    }
                                }
                            }
                            if (extraWorkAnswer == "NO") {
                                Text(
                                    "Got it — no extra work reported. Please leave your rating & review below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoColors.NightNavySecondary,
                                )
                            } else if (extraWorkAnswer == "YES") {
                                BookAmigoTextField(
                                    value = reportedWorkText,
                                    onValueChange = { reportedWorkText = it.take(500); extraReportError = null },
                                    label = "What extra work was done?",
                                )
                                BookAmigoTextField(
                                    value = reportedExtraAmountRupees,
                                    onValueChange = { input ->
                                        reportedExtraAmountRupees = input.filter { it.isDigit() || it == '.' }.take(10)
                                        extraReportError = null
                                    },
                                    label = "How much extra did you pay (₹)?",
                                )
                                extraReportError?.let { BookAmigoErrorBanner(it) }
                                extraReportMessage?.let { msg ->
                                    Text(msg, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.SemiBold)
                                }
                                BookAmigoPrimaryButton(
                                    text = if (extraReportBusy) "Submitting to Admin..." else "Submit Extra Work Report",
                                    loading = extraReportBusy,
                                    enabled = !extraReportBusy,
                                    onClick = {
                                        val work = reportedWorkText.trim()
                                        val amountRupees = reportedExtraAmountRupees.toDoubleOrNull() ?: 0.0
                                        val amountPaise = (amountRupees * 100.0).toInt()
                                        if (work.length < 2) {
                                            extraReportError = "Please describe what extra work was done."
                                            return@BookAmigoPrimaryButton
                                        }
                                        if (amountPaise <= 0) {
                                            extraReportError = "Please enter a valid extra amount paid in ₹."
                                            return@BookAmigoPrimaryButton
                                        }
                                        scope.launch {
                                            extraReportBusy = true
                                            extraReportError = null
                                            extraReportMessage = null
                                            when (val res = apiClient.reportExtraWorkDone(bookingId, work, amountPaise)) {
                                                is ApiResult.Success -> {
                                                    extraReportMessage = "Submitted to Admin. This extra amount is queued to be deducted from the professional's next work."
                                                    loadDetail()
                                                }
                                                is ApiResult.Error -> extraReportError = res.message
                                            }
                                            extraReportBusy = false
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                item {
                    BookAmigoCard {
                        Text(
                            if (reviewSaved) "Your Rating & Review" else "Rate & Review Service",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            (1..5).forEach { star ->
                                Surface(
                                    onClick = { reviewRating = star },
                                    color = if (star <= reviewRating) BookAmigoColors.NightNavyPrimary else BookAmigoColors.WarmBeigeSurface,
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = "$star stars",
                                            tint = if (star <= reviewRating) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavySecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            "$star",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (star <= reviewRating) Color.White else BookAmigoColors.NightNavyPrimary,
                                        )
                                    }
                                }
                            }
                        }
                        BookAmigoTextField(
                            value = reviewComment,
                            onValueChange = { reviewComment = it.take(1000); reviewMessage = null },
                            label = "Share feedback about quality, punctuality & hygiene",
                        )
                        reviewMessage?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.bodySmall, color = if (reviewSaved) BookAmigoColors.NightNavyPrimary else BookAmigoColors.ErrorRed)
                        }
                        BookAmigoPrimaryButton(
                            text = if (reviewBusy) "Saving..." else if (reviewSaved) "Update Review" else "Submit Rating & Review",
                            loading = reviewBusy,
                            enabled = reviewRating in 1..5,
                            onClick = {
                                scope.launch {
                                    reviewBusy = true
                                    reviewMessage = null
                                    when (val res = apiClient.submitReview(bookingId, reviewRating, reviewComment.trim())) {
                                        is ApiResult.Success -> {
                                            reviewSaved = true
                                            reviewMessage = "Thank you! Your ${reviewRating}★ review was saved."
                                            loadDetail()
                                        }
                                        is ApiResult.Error -> reviewMessage = res.message
                                    }
                                    reviewBusy = false
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
