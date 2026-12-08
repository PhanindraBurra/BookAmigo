package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.BookingSummaryDto
import com.bookamigo.shared.model.PayoutTotalsDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.launch

@Composable
fun AgentDashboardScreen(
    agentStatus: String?,
    apiClient: BookAmigoApiClient,
) {
    var earnings by remember { mutableStateOf<PayoutTotalsDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        error = null
        when (val res = apiClient.getAgentEarnings()) {
            is ApiResult.Success -> earnings = res.data.totals
            is ApiResult.Error -> error = "${res.code}: ${res.message}"
        }
        loading = false
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        BookAmigoCard {
            Text("Professional Dashboard", fontWeight = FontWeight.Bold)
            BookAmigoStatusBadge(
                label = "Status: ${agentStatus ?: "PENDING"}",
                isPositive = agentStatus == "APPROVED",
            )
        }
        if (loading) {
            BookAmigoSkeletonCard()
        } else if (error != null) {
            BookAmigoErrorBanner(error!!)
        } else {
            BookAmigoCard {
                Text("Earnings Summary", fontWeight = FontWeight.SemiBold)
                Text("Total: ₹${(earnings?.totalPaise ?: 0) / 100}")
                Text("Paid: ₹${(earnings?.paidPaise ?: 0) / 100}")
                Text("Pending: ₹${(earnings?.pendingPaise ?: 0) / 100}")
            }
            var docStatus by remember { mutableStateOf<String?>(null) }
            BookAmigoCard {
                Text("Verification & Profile", fontWeight = FontWeight.SemiBold)
                BookAmigoSecondaryButton(
                    text = "Request Verification Doc Upload URL",
                    onClick = {
                        scope.launch {
                            when (val res = apiClient.requestSignedUploadUrl("verification-docs", "id-proof.pdf", "application/pdf", 1024)) {
                                is ApiResult.Success -> docStatus = "Signed upload URL ready"
                                is ApiResult.Error -> docStatus = res.message
                            }
                        }
                    },
                )
                docStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
fun AgentJobsScreen(apiClient: BookAmigoApiClient) {
    val scope = rememberCoroutineScope()
    var jobs by remember { mutableStateOf<List<BookingSummaryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            when (val res = apiClient.getAgentJobs()) {
                is ApiResult.Success -> jobs = res.data.jobs
                is ApiResult.Error -> error = "${res.code}: ${res.message}"
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (loading) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item { BookAmigoErrorBanner(error!!) }
        } else if (jobs.isEmpty()) {
            item { BookAmigoEmptyState("No Assigned Jobs", "Incoming job requests will appear here once approved.") }
        } else {
            items(jobs) { j ->
                BookAmigoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Job #${j.id.takeLast(6)}", fontWeight = FontWeight.SemiBold)
                        BookAmigoStatusBadge(label = j.status, isPositive = j.status == "COMPLETED")
                    }
                    Text("Amount: ₹${j.totalAmount / 100}")
                    when (j.status) {
                        "AWAITING_AGENT" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookAmigoPrimaryButton(
                                text = "Accept",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        when (val r = apiClient.acceptJob(j.id)) {
                                            is ApiResult.Success -> refresh()
                                            is ApiResult.Error -> error = "${r.code}: ${r.message}"
                                        }
                                    }
                                },
                            )
                            BookAmigoSecondaryButton(
                                text = "Reject",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        when (val r = apiClient.rejectJob(j.id)) {
                                            is ApiResult.Success -> refresh()
                                            is ApiResult.Error -> error = "${r.code}: ${r.message}"
                                        }
                                    }
                                },
                            )
                        }
                        "ACCEPTED" -> BookAmigoPrimaryButton(
                            text = "Start Job",
                            onClick = {
                                scope.launch {
                                    when (val r = apiClient.updateJobStatus(j.id, "IN_PROGRESS")) {
                                        is ApiResult.Success -> refresh()
                                        is ApiResult.Error -> error = "${r.code}: ${r.message}"
                                    }
                                }
                            },
                        )
                        "IN_PROGRESS" -> BookAmigoPrimaryButton(
                            text = "Complete Job",
                            onClick = {
                                scope.launch {
                                    when (val r = apiClient.updateJobStatus(j.id, "COMPLETED")) {
                                        is ApiResult.Success -> refresh()
                                        is ApiResult.Error -> error = "${r.code}: ${r.message}"
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
