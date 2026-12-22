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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.AgentWorkTypeOption
import com.bookamigo.shared.model.AgentBookingReviewResponse
import com.bookamigo.shared.model.AgentCustomerReviewDto
import com.bookamigo.shared.model.AgentReviewsResponse
import com.bookamigo.shared.model.AgentReviewsSummaryDto
import com.bookamigo.shared.model.AgentWorkTypeStateDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.theme.BookAmigoBrandColors
import kotlinx.coroutines.launch

@Composable
internal fun WorkTypeDashboardCard(
    workTypeState: AgentWorkTypeStateDto?,
    fallbackWorkTypeCode: String,
    fallbackWorkTypeLabel: String,
    onChangeRequested: () -> Unit,
    onCancelPending: (String) -> Unit,
) {
    val activeLabel = workTypeState?.activeWorkTypeLabel?.takeIf { it.isNotBlank() } ?: fallbackWorkTypeLabel
    val pending = workTypeState?.pendingRequest
    val latestDecision = workTypeState?.latestDecision

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BookAmigoBrandColors.GoldTintSurface,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.WorkOutline,
                                contentDescription = null,
                                tint = BookAmigoBrandColors.PrimaryNavy,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Work Type",
                            style = MaterialTheme.typography.labelMedium,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                        Text(
                            text = activeLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onChangeRequested,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (pending != null) "View" else "Change",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            }

            if (pending != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = BookAmigoBrandColors.GoldTintSurface,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.55f)),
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
                                text = "Pending Change (${pending.referenceCode})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.25f),
                            ) {
                                Text(
                                    text = "Pending Review",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                        }
                        Text(
                            text = "Requested: ${pending.requestedWorkTypeLabel}. Your active work type remains $activeLabel until Super Admin approval.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoBrandColors.PrimaryText,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { onCancelPending(pending.id) }) {
                                Text(
                                    text = "Cancel Request",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BookAmigoBrandColors.Error,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            } else if (latestDecision != null && latestDecision.status == "REJECTED") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = BookAmigoBrandColors.Error.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = "Last request (${latestDecision.requestedWorkTypeLabel}) was rejected: ${latestDecision.rejectionReason ?: "Not approved."}",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.Error,
                    )
                }
            } else if (fallbackWorkTypeCode.isNotBlank()) {
                Text(
                    text = "Need to switch work model? Submit a change request for Super Admin approval.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }
        }
    }
}

@Composable
internal fun WorkTypeChangeRequestDialog(
    apiClient: BookAmigoApiClient,
    initialActiveCode: String,
    onDismiss: () -> Unit,
    onRequestChanged: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<AgentWorkTypeStateDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }
    var selectedCode by remember { mutableStateOf<String?>(null) }
    var reasonInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        loading = true
        when (val res = apiClient.getAgentWorkType()) {
            is ApiResult.Success -> {
                state = res.data
                errorMsg = null
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else errorMsg = res.message
            }
        }
        loading = false
    }

    val activeCode = state?.activeWorkType ?: initialActiveCode
    val pending = state?.pendingRequest

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        containerColor = BookAmigoBrandColors.White,
        title = {
            Text(
                text = "BookAmigo Work Type",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BookAmigoBrandColors.PrimaryNavy,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (loading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BookAmigoBrandColors.PrimaryNavy)
                        Text("Loading work type details...", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text(
                        text = "Current Active Work Type: ${AgentWorkTypeOption.displayLabel(activeCode)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )

                    if (pending != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BookAmigoBrandColors.GoldTintSurface,
                            border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold),
                        ) {
                            Text(
                                text = "Request ${pending.referenceCode} to change to ${pending.requestedWorkTypeLabel} is currently PENDING Super Admin approval.",
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                        }
                    } else {
                        Text(
                            text = "Select the work type you want to request:",
                            style = MaterialTheme.typography.labelMedium,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                        AgentWorkTypeOption.entries.forEach { opt ->
                            val isCurrent = opt.code == activeCode
                            val isSelected = selectedCode == opt.code
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isCurrent -> BookAmigoBrandColors.LightBackground
                                    isSelected -> BookAmigoBrandColors.PrimaryNavy
                                    else -> BookAmigoBrandColors.White
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isCurrent && !submitting) {
                                        selectedCode = opt.code
                                        errorMsg = null
                                    },
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = opt.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) BookAmigoBrandColors.White else BookAmigoBrandColors.PrimaryNavy,
                                        )
                                        if (isCurrent) {
                                            Text(
                                                text = "Active",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = BookAmigoBrandColors.Success,
                                            )
                                        }
                                    }
                                    Text(
                                        text = opt.shortDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) BookAmigoBrandColors.White.copy(alpha = 0.85f) else BookAmigoBrandColors.SecondaryText,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = reasonInput,
                            onValueChange = { reasonInput = it.take(300) },
                            label = { Text("Reason for change (optional)") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                        )

                        Text(
                            text = "Note: Changes apply only after Super Admin approval and do not alter completed historical bookings.",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                    }
                    if (!successMsg.isNullOrBlank()) {
                        Text(successMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Success, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            if (pending == null && !loading) {
                Button(
                    enabled = selectedCode != null && !submitting && successMsg == null,
                    onClick = {
                        val nextCode = selectedCode ?: return@Button
                        submitting = true
                        errorMsg = null
                        scope.launch {
                            when (val res = apiClient.requestAgentWorkTypeChange(nextCode, reasonInput.trim().ifBlank { null })) {
                                is ApiResult.Success -> {
                                    successMsg = res.data.acknowledgement.ifBlank {
                                        "Work type change request submitted for Super Admin review."
                                    }
                                    onRequestChanged()
                                }
                                is ApiResult.Error -> {
                                    if (isSessionFailureCode(res.code)) onSessionExpired() else errorMsg = res.message
                                }
                            }
                            submitting = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BookAmigoBrandColors.PrimaryNavy,
                        contentColor = BookAmigoBrandColors.White,
                    ),
                ) {
                    Text(if (submitting) "Submitting..." else "Submit Request")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text("Close", color = BookAmigoBrandColors.PrimaryNavy)
            }
        },
    )
}

@Composable
internal fun MyReviewsSummaryCard(
    reviewsSummary: AgentReviewsSummaryDto?,
    onOpenReviews: () -> Unit,
) {
    val total = reviewsSummary?.totalReviews ?: 0
    val avg = reviewsSummary?.averageRating

    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onOpenReviews() },
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BookAmigoBrandColors.GoldTintSurface,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = BookAmigoBrandColors.SecondaryGold,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column {
                    Text(
                        text = "My Reviews",
                        style = MaterialTheme.typography.labelMedium,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                    Text(
                        text = if (total > 0 && avg != null) "${avg} ★ ($total verified)" else "No customer reviews yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenReviews,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "View Reviews",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                )
            }
        }
    }
}

@Composable
fun AgentReviewsScreen(
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var response by remember { mutableStateOf<AgentReviewsResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    suspend fun loadReviews() {
        isLoading = true
        when (val res = apiClient.getAgentReviews()) {
            is ApiResult.Success -> {
                response = res.data
                errorMsg = null
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else errorMsg = res.message
            }
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadReviews()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = BookAmigoBrandColors.White,
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                        Column {
                            Text(
                                text = "My Customer Reviews",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = "Verified completed-job feedback (read-only)",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { loadReviews() } }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = BookAmigoBrandColors.PrimaryNavy)
                    }
                }
            }

            if (isLoading && response == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                }
            } else {
                val summary = response?.summary ?: AgentReviewsSummaryDto()
                val reviews = response?.reviews.orEmpty()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!errorMsg.isNullOrBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = BookAmigoBrandColors.Error.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(errorMsg.orEmpty(), modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                            }
                        }
                    }

                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = BookAmigoBrandColors.PrimaryNavy,
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = "Overall Average Rating",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BookAmigoBrandColors.White.copy(alpha = 0.8f),
                                        )
                                        Text(
                                            text = summary.averageRating?.let { "$it ★" } ?: "No ratings yet",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = BookAmigoBrandColors.SecondaryGold,
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = BookAmigoBrandColors.White.copy(alpha = 0.14f),
                                    ) {
                                        Text(
                                            text = "${summary.totalReviews} Reviews",
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = BookAmigoBrandColors.White,
                                        )
                                    }
                                }

                                val maxCount = summary.totalReviews.coerceAtLeast(1)
                                listOf(
                                    "5 ★" to summary.breakdown.fiveStar,
                                    "4 ★" to summary.breakdown.fourStar,
                                    "3 ★" to summary.breakdown.threeStar,
                                    "2 ★" to summary.breakdown.twoStar,
                                    "1 ★" to summary.breakdown.oneStar,
                                ).forEach { (label, count) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BookAmigoBrandColors.White,
                                            modifier = Modifier.width(30.dp),
                                        )
                                        LinearProgressIndicator(
                                            progress = { count.toFloat() / maxCount.toFloat() },
                                            color = BookAmigoBrandColors.SecondaryGold,
                                            trackColor = BookAmigoBrandColors.White.copy(alpha = 0.18f),
                                            modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape),
                                        )
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BookAmigoBrandColors.White.copy(alpha = 0.9f),
                                            modifier = Modifier.width(24.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (reviews.isEmpty()) {
                        item {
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
                                    Icon(Icons.Default.RateReview, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(36.dp))
                                    Text(
                                        text = "No customer reviews yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                    Text(
                                        text = "When customers rate completed bookings, their feedback appears here and contributes to Super Admin performance recognition.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BookAmigoBrandColors.SecondaryText,
                                    )
                                }
                            }
                        }
                    } else {
                        items(reviews, key = { it.id }) { rev ->
                            CustomerReviewItemCard(rev)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CustomerReviewItemCard(review: AgentCustomerReviewDto) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.serviceName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                    Text(
                        text = "${review.referenceCode} • Customer: ${review.customerDisplayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = BookAmigoBrandColors.GoldTintSurface,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold),
                ) {
                    Text(
                        text = "${review.rating} ★",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            }
            HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.6f))
            Text(
                text = review.comment?.takeIf { it.isNotBlank() } ?: "Customer submitted a ${review.rating}-star rating without written remarks.",
                style = MaterialTheme.typography.bodySmall,
                color = if (review.comment.isNullOrBlank()) BookAmigoBrandColors.SecondaryText else BookAmigoBrandColors.PrimaryText,
            )
            if (review.createdAt.isNotBlank()) {
                Text(
                    text = formatIsoToIstShort(review.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }
        }
    }
}

@Composable
internal fun AgentCustomerReviewDialog(
    bookingId: String,
    apiClient: BookAmigoApiClient,
    onDismiss: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    var payload by remember(bookingId) { mutableStateOf<AgentBookingReviewResponse?>(null) }
    var loading by remember(bookingId) { mutableStateOf(true) }
    var errorMsg by remember(bookingId) { mutableStateOf<String?>(null) }

    LaunchedEffect(bookingId) {
        loading = true
        when (val res = apiClient.getBookingCustomerReview(bookingId)) {
            is ApiResult.Success -> {
                payload = res.data
                errorMsg = null
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else errorMsg = res.message
            }
        }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BookAmigoBrandColors.White,
        title = {
            Text(
                text = "Customer Review",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BookAmigoBrandColors.PrimaryNavy,
            )
        },
        text = {
            when {
                loading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BookAmigoBrandColors.PrimaryNavy)
                    Text("Loading review...", style = MaterialTheme.typography.bodySmall)
                }
                !errorMsg.isNullOrBlank() -> Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.Error,
                )
                payload?.review != null -> CustomerReviewItemCard(payload!!.review!!)
                else -> Text(
                    text = "Customer has not submitted a review for ${payload?.referenceCode ?: "this booking"} yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
            }
        },
    )
}
