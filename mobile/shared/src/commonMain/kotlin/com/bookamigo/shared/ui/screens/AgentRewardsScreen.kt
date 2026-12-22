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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AgentRewardEntryDto
import com.bookamigo.shared.model.AgentRewardsResponse
import com.bookamigo.shared.model.RewardProgramDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

internal fun rewardProgramStatusLabel(status: String): String = when (status.uppercase()) {
    "ACTIVE" -> "Active"
    "COMPLETED" -> "Completed"
    "ENDED" -> "Ended"
    "UNAVAILABLE" -> "Unavailable"
    else -> status.replace("_", " ")
}

/**
 * Screen 19 — Professional Rewards.
 *
 * Displays backend-driven reward balance, auditable reward ledger, and approved incentive
 * programmes without invented formulas, fake cash conversions, or simulated redemptions.
 */
@Composable
fun AgentRewardsScreen(
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var rewardsData by remember { mutableStateOf<AgentRewardsResponse?>(null) }
    var ledgerItems by remember { mutableStateOf<List<AgentRewardEntryDto>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var errorBanner by remember { mutableStateOf<String?>(null) }

    suspend fun loadRewards(nextPage: Int = 1, append: Boolean = false) {
        if (append) loadingMore = true else loading = true
        errorBanner = null
        when (val res = apiClient.getAgentRewards(page = nextPage, limit = 15)) {
            is ApiResult.Success -> {
                rewardsData = res.data
                ledgerItems = if (append) {
                    (ledgerItems + res.data.ledger).distinctBy { it.id }
                } else {
                    res.data.ledger
                }
                page = res.data.pagination.page
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else errorBanner = res.message
            }
        }
        loading = false
        loadingMore = false
    }

    LaunchedEffect(Unit) { loadRewards(1, false) }

    val summary = rewardsData?.summary
    val programs = rewardsData?.programs.orEmpty()
    val totalLedger = rewardsData?.pagination?.total ?: 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .statusBarsPadding(),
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
                                text = "Professional Rewards",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = "Verified loyalty & milestone ledger",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { loadRewards(1, false) } }, enabled = !loading) {
                        if (loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh rewards", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                    }
                }
            }

            if (loading && rewardsData == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                }
                return@Column
            }

            if (errorBanner != null && rewardsData == null) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    SectionCard(title = "Rewards Unavailable") {
                        Text(errorBanner.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { scope.launch { loadRewards(1, false) } },
                            colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                        ) { Text("Retry") }
                    }
                }
                return@Column
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!errorBanner.isNullOrBlank()) {
                    item { StatusAlertCard(message = errorBanner.orEmpty(), isError = true) }
                }

                // Rewards Balance Summary Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = BookAmigoBrandColors.PrimaryNavy,
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.EmojiEvents, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(30.dp))
                                Column {
                                    Text("AVAILABLE REWARD POINTS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.SecondaryGold)
                                    Text("${summary?.availablePoints ?: 0} pts", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.White)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RewardStatPill("Earned", "${summary?.totalEarnedPoints ?: 0}", Modifier.weight(1f))
                                RewardStatPill("Redeemed", "${summary?.redeemedPoints ?: 0}", Modifier.weight(1f))
                                RewardStatPill("Expired", "${summary?.expiredPoints ?: 0}", Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RewardStatPill("Active Programs", "${summary?.activeProgramsCount ?: 0}", Modifier.weight(1f))
                                RewardStatPill("Completed", "${summary?.completedProgramsCount ?: 0}", Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Redemption & Policy Disclosure
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = BookAmigoBrandColors.GoldTintSurface,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold),
                    ) {
                        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.Info, null, tint = BookAmigoBrandColors.PrimaryNavy, modifier = Modifier.size(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (summary?.redemptionAvailable == true) "Redemption Eligible" else "Redemption Status: Not Yet Enabled",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                                Text(
                                    text = summary?.policyNote ?: "Reward formulas & point redemption conversions await final client policy approval.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoBrandColors.PrimaryText,
                                )
                            }
                        }
                    }
                }

                // Approved Reward Programmes
                item {
                    Text(
                        text = "Incentive Programmes (${programs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }

                if (programs.isEmpty()) {
                    item {
                        SectionCard(title = "No Active Reward Programmes") {
                            Text(
                                text = "There are currently no active incentive programmes configured by BookAmigo administration.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                } else {
                    items(programs, key = { it.id }) { prog ->
                        RewardProgramCard(prog)
                    }
                }

                // Auditable Reward Ledger
                item {
                    Text(
                        text = "Reward Activity Ledger ($totalLedger)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }

                if (ledgerItems.isEmpty()) {
                    item {
                        SectionCard(title = "No Reward Entries Yet") {
                            Text(
                                text = "Earned points, programme milestones, and admin adjustments will appear in this auditable ledger.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                } else {
                    items(ledgerItems, key = { it.id }) { entry ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = BookAmigoBrandColors.White,
                            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Stars, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(18.dp))
                                        Column {
                                            Text(entry.title.ifBlank { entry.referenceCode }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
                                            Text("${entry.referenceCode} • ${entry.rewardType}", style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                                        }
                                    }
                                    val ptsSign = if (entry.pointsDelta >= 0) "+" else ""
                                    Text(
                                        text = "$ptsSign${entry.pointsDelta} pts",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (entry.pointsDelta >= 0 && entry.status != "EXPIRED") BookAmigoBrandColors.Success else BookAmigoBrandColors.Error,
                                    )
                                }
                                if (!entry.reason.isNullOrBlank()) {
                                    Text(entry.reason, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.PrimaryText)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(formatIsoToIstShort(entry.createdAt), style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                                    Text(entry.status, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = BookAmigoBrandColors.PrimaryNavy)
                                }
                            }
                        }
                    }
                    if (ledgerItems.size < totalLedger) {
                        item {
                            OutlinedButton(
                                onClick = { scope.launch { loadRewards(page + 1, true) } },
                                enabled = !loadingMore,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (loadingMore) "Loading..." else "Load More Reward History", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun RewardStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = BookAmigoBrandColors.White.copy(alpha = 0.12f)) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.White.copy(alpha = 0.8f))
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.SecondaryGold)
        }
    }
}

@Composable
private fun RewardProgramCard(prog: RewardProgramDto) {
    SectionCard(title = prog.title) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(prog.category.replace("_", " "), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
            Surface(
                shape = RoundedCornerShape(50),
                color = if (prog.status == "COMPLETED" || prog.status == "ACTIVE") BookAmigoBrandColors.Success.copy(alpha = 0.12f) else BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.4f),
            ) {
                Text(
                    text = rewardProgramStatusLabel(prog.status),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (prog.status == "COMPLETED" || prog.status == "ACTIVE") BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryText,
                )
            }
        }
        Text(prog.description, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.PrimaryText)
        DetailField("Reward Value", "${prog.pointsValue} pts", highlightGold = true)
        DetailField("Eligibility", prog.eligibilityCriteria)
        if (prog.targetCount != null && prog.currentCount != null) {
            DetailField("Verified Progress", "${prog.currentCount} / ${prog.targetCount}")
        }
        if (!prog.startsAt.isNullOrBlank() || !prog.endsAt.isNullOrBlank()) {
            DetailField("Window", "${prog.startsAt?.let { formatIsoToIstShort(it) } ?: "Open"} – ${prog.endsAt?.let { formatIsoToIstShort(it) } ?: "Ongoing"}")
        }
    }
}
