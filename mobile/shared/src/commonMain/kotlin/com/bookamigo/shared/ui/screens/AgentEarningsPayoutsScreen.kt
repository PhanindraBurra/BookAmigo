package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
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
import com.bookamigo.shared.model.AgentEarningTransactionDto
import com.bookamigo.shared.model.EarningsResponse
import com.bookamigo.shared.model.PayoutDto
import com.bookamigo.shared.model.UpdatePayoutMethodBankRequest
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

internal data class EarningsPeriodOption(val code: String, val label: String)

internal val EARNINGS_PERIOD_OPTIONS = listOf(
    EarningsPeriodOption("TODAY", "Today"),
    EarningsPeriodOption("THIS_WEEK", "This Week"),
    EarningsPeriodOption("THIS_MONTH", "This Month"),
    EarningsPeriodOption("PREVIOUS_MONTH", "Prev Month"),
    EarningsPeriodOption("ALL", "All Time"),
    EarningsPeriodOption("CUSTOM", "Custom"),
)

internal fun validateCustomDateRange(from: String, to: String): String? {
    val re = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    if (!re.matches(from.trim()) || !re.matches(to.trim())) {
        return "Enter valid dates in YYYY-MM-DD format."
    }
    if (to.trim() < from.trim()) {
        return "End date must be on or after start date."
    }
    return null
}

internal fun validateBankPayoutInputs(
    holderName: String,
    bankName: String,
    accountNumber: String,
    ifsc: String,
): String? {
    if (holderName.trim().isBlank()) return "Account holder name is required."
    if (bankName.trim().isBlank()) return "Bank name is required."
    val cleanAcct = accountNumber.trim()
    if (!Regex("^\\d{9,18}$").matches(cleanAcct)) return "Account number must be 9 to 18 digits."
    if (!Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(ifsc.trim().uppercase())) {
        return "Enter a valid 11-character IFSC code."
    }
    return null
}

internal fun validateUpiIdInput(upiId: String): String? {
    if (!Regex("^[\\w.-]{2,64}@[a-zA-Z0-9.-]{2,64}$").matches(upiId.trim())) {
        return "Enter a valid UPI ID (e.g. name@bank)."
    }
    return null
}

internal fun payoutStatusDisplay(status: String): String = when (status.uppercase()) {
    "PAID" -> "Credited to Bank"
    "PROCESSING" -> "Processing"
    "PENDING" -> "Pending Manager Review"
    "FAILED" -> "Failed"
    "REVERSED" -> "Reversed"
    else -> status.replace("_", " ")
}

/**
 * Screen 18 — Earnings & Payouts.
 *
 * Server-authoritative financial dashboard with period filters (`Today`, `This Week`,
 * `This Month`, `Previous Month`, `Custom Date Range`), transaction ledger, payout history,
 * manager review & tenure bank disbursement policy banner, and masked UPI / Bank destination setup.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentEarningsPayoutsScreen(
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onOpenSupport: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    var selectedPeriod by remember { mutableStateOf("ALL") }
    var customFrom by remember { mutableStateOf("") }
    var customTo by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(0) } // 0 = Transactions, 1 = Payouts

    var earningsData by remember { mutableStateOf<EarningsResponse?>(null) }
    var transactions by remember { mutableStateOf<List<AgentEarningTransactionDto>>(emptyList()) }
    var currentPage by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var errorBanner by remember { mutableStateOf<String?>(null) }
    var infoBanner by remember { mutableStateOf<String?>(null) }

    var selectedTransaction by remember { mutableStateOf<AgentEarningTransactionDto?>(null) }
    var selectedPayout by remember { mutableStateOf<PayoutDto?>(null) }
    var showEditPayoutDialog by remember { mutableStateOf(false) }

    suspend fun loadEarnings(
        period: String = selectedPeriod,
        page: Int = 1,
        append: Boolean = false,
    ) {
        if (append) loadingMore = true else loading = true
        errorBanner = null
        val res = apiClient.getAgentEarnings(
            page = page,
            limit = 15,
            period = period,
            from = if (period == "CUSTOM") customFrom.trim() else null,
            to = if (period == "CUSTOM") customTo.trim() else null,
        )
        when (res) {
            is ApiResult.Success -> {
                earningsData = res.data
                transactions = if (append) {
                    (transactions + res.data.transactions).distinctBy { it.id }
                } else {
                    res.data.transactions
                }
                currentPage = res.data.pagination.page
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else errorBanner = res.message
            }
        }
        loading = false
        loadingMore = false
    }

    LaunchedEffect(Unit) { loadEarnings("ALL", 1, false) }

    selectedTransaction?.let { tx ->
        AlertDialog(
            onDismissRequest = { selectedTransaction = null },
            title = { Text("Transaction • ${tx.referenceCode}", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailField("Service", tx.serviceName)
                    DetailField("Customer", tx.customerDisplayName)
                    DetailField("Type", tx.entryType.replace("_", " "))
                    DetailField("Earned At", formatIsoToIstShort(tx.earnedAt))
                    DetailField("Gross Booking Total", formatInrFromPaise(tx.grossAmountPaise))
                    DetailField(
                        "Platform Deduction",
                        tx.platformFeePaise?.let { formatInrFromPaise(it) } ?: "Pending policy config",
                    )
                    DetailField("Net Recorded Total", formatInrFromPaise(tx.netEarningPaise), highlightGold = true)
                    DetailField("Status", tx.status.replace("_", " "))
                    if (!tx.note.isNullOrBlank()) {
                        HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle)
                        Text(tx.note, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedTransaction = null }) { Text("Close") }
            },
        )
    }

    selectedPayout?.let { payout ->
        AlertDialog(
            onDismissRequest = { selectedPayout = null },
            title = { Text("Payout ${payout.reference ?: "#${payout.id.takeLast(6)}"}", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailField("Amount", formatInrFromPaise(payout.amount), highlightGold = true)
                    DetailField("Status", payoutStatusDisplay(payout.status))
                    DetailField("Method", payout.method ?: "BANK")
                    if (!payout.maskedDestination.isNullOrBlank()) {
                        DetailField("Destination", payout.maskedDestination)
                    }
                    DetailField("Initiated", formatIsoToIstShort(payout.initiatedAt ?: payout.createdAt))
                    if (!payout.completedAt.isNullOrBlank()) {
                        DetailField("Completed", formatIsoToIstShort(payout.completedAt))
                    }
                    if (!payout.reference.isNullOrBlank()) {
                        DetailField("Settlement Ref", payout.reference)
                    }
                    if (!payout.failureReason.isNullOrBlank()) {
                        HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle)
                        Text("Failure reason: ${payout.failureReason}", style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedPayout = null }) { Text("Close") }
            },
            dismissButton = if (payout.status.equals("FAILED", ignoreCase = true)) {
                {
                    TextButton(onClick = {
                        selectedPayout = null
                        onOpenSupport()
                    }) { Text("Contact Support", color = BookAmigoBrandColors.Error) }
                }
            } else null,
        )
    }

    if (showEditPayoutDialog) {
        var methodType by remember { mutableStateOf(earningsData?.payoutDetails?.type ?: "UPI") }
        var upiId by remember { mutableStateOf("") }
        var holderName by remember { mutableStateOf("") }
        var bankName by remember { mutableStateOf("") }
        var accountNumber by remember { mutableStateOf("") }
        var ifsc by remember { mutableStateOf("") }
        var formError by remember { mutableStateOf<String?>(null) }
        var savingMethod by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!savingMethod) showEditPayoutDialog = false },
            title = { Text("Payout Details", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = methodType == "UPI",
                            onClick = { methodType = "UPI"; formError = null },
                            label = { Text("UPI") },
                        )
                        FilterChip(
                            selected = methodType == "BANK",
                            onClick = { methodType = "BANK"; formError = null },
                            label = { Text("Bank Account") },
                        )
                    }
                    if (methodType == "UPI") {
                        OutlinedTextField(
                            value = upiId,
                            onValueChange = { upiId = it; formError = null },
                            label = { Text("UPI ID (e.g. name@bank)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OutlinedTextField(
                            value = holderName,
                            onValueChange = { holderName = it; formError = null },
                            label = { Text("Account Holder Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = bankName,
                            onValueChange = { bankName = it; formError = null },
                            label = { Text("Bank Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = accountNumber,
                            onValueChange = { if (it.all(Char::isDigit)) accountNumber = it.take(18); formError = null },
                            label = { Text("Account Number (9–18 digits)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = ifsc,
                            onValueChange = { ifsc = it.uppercase().take(11); formError = null },
                            label = { Text("IFSC Code (11 chars)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(
                        text = "Details are masked before storage and reviewed by your BookAmigo manager. Never shared in plain text.",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                    if (!formError.isNullOrBlank()) {
                        Text(formError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !savingMethod,
                    onClick = {
                        val validation = if (methodType == "UPI") {
                            validateUpiIdInput(upiId)
                        } else {
                            validateBankPayoutInputs(holderName, bankName, accountNumber, ifsc)
                        }
                        if (validation != null) {
                            formError = validation
                            return@Button
                        }
                        scope.launch {
                            savingMethod = true
                            val res = if (methodType == "UPI") {
                                apiClient.updateAgentUpiPayoutMethod(upiId)
                            } else {
                                apiClient.updateAgentBankPayoutMethod(
                                    UpdatePayoutMethodBankRequest(
                                        accountHolderName = holderName.trim(),
                                        bankName = bankName.trim(),
                                        accountNumber = accountNumber.trim(),
                                        ifsc = ifsc.trim().uppercase(),
                                    ),
                                )
                            }
                            when (res) {
                                is ApiResult.Success -> {
                                    infoBanner = res.data.providerNote ?: "Masked payout details updated."
                                    showEditPayoutDialog = false
                                    loadEarnings(selectedPeriod, 1, false)
                                }
                                is ApiResult.Error -> {
                                    if (isSessionFailureCode(res.code)) {
                                        showEditPayoutDialog = false
                                        onSessionExpired()
                                    } else {
                                        formError = res.message
                                    }
                                }
                            }
                            savingMethod = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                ) {
                    Text(if (savingMethod) "Saving..." else "Save Masked Details")
                }
            },
            dismissButton = {
                TextButton(enabled = !savingMethod, onClick = { showEditPayoutDialog = false }) { Text("Cancel") }
            },
        )
    }

    val summary = earningsData?.summary
    val payouts = earningsData?.payouts.orEmpty()
    val payoutDetails = earningsData?.payoutDetails
    val totalCount = earningsData?.pagination?.total ?: 0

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
                                text = "Earnings & Payouts",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = earningsData?.filter?.label ?: "INR • Asia/Kolkata",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { loadEarnings(selectedPeriod, 1, false) } }, enabled = !loading) {
                        if (loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh earnings", tint = BookAmigoBrandColors.PrimaryNavy)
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

                // Financial Overview Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = BookAmigoBrandColors.PrimaryNavy,
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = if (selectedPeriod == "ALL") "TOTAL RECORDED EARNINGS" else "PERIOD EARNINGS",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.SecondaryGold,
                                    )
                                    Text(
                                        text = formatInrFromPaise(
                                            if (selectedPeriod == "ALL") summary?.totalEarningsPaise ?: 0
                                            else summary?.periodEarningsPaise ?: 0,
                                        ),
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.White,
                                    )
                                    Text(
                                        text = "${summary?.completedJobsCount ?: 0} completed jobs total",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookAmigoBrandColors.White.copy(alpha = 0.8f),
                                    )
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FinanceMetricBox("Today", formatInrFromPaise(summary?.todayEarningsPaise ?: 0), Modifier.weight(1f))
                                FinanceMetricBox("This Week", formatInrFromPaise(summary?.weekEarningsPaise ?: 0), Modifier.weight(1f))
                                FinanceMetricBox("This Month", formatInrFromPaise(summary?.monthEarningsPaise ?: 0), Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FinanceMetricBox("Pending Review", formatInrFromPaise(summary?.pendingReviewPaise ?: 0), Modifier.weight(1f))
                                FinanceMetricBox("Credited to Bank", formatInrFromPaise(summary?.paidOutPaise ?: 0), Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Manager Review & Bank Payout Policy Banner (preserves owner rule)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = BookAmigoBrandColors.GoldTintSurface,
                        border = BorderStroke(1.5.dp, BookAmigoBrandColors.SecondaryGold),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Manager Review & Bank Tenure Settlement",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = summary?.policyNote ?: "BookAmigo charges 0% commission on provider payouts (the 15% platform fee is charged to customers). Eligible completed bookings are settled every Saturday to your registered bank account or UPI.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                            if (summary?.commissionConfigured == false) {
                                Text(
                                    text = "Note: Weekly Saturday settlement statements show completed bookings, taxes and any approved adjustments. Any future provider fee requires prior disclosure and agreement.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                )
                            }
                        }
                    }
                }

                // Period Filter Section
                item {
                    SectionCard(title = "Period Filter") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EARNINGS_PERIOD_OPTIONS.forEach { opt ->
                                val selected = selectedPeriod == opt.code
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedPeriod = opt.code
                                        if (opt.code != "CUSTOM") {
                                            scope.launch { loadEarnings(opt.code, 1, false) }
                                        }
                                    },
                                    label = { Text(opt.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                        selectedLabelColor = BookAmigoBrandColors.SecondaryGold,
                                    ),
                                )
                            }
                        }
                        if (selectedPeriod == "CUSTOM") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = customFrom,
                                    onValueChange = { customFrom = it.take(10) },
                                    label = { Text("From (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = customTo,
                                    onValueChange = { customTo = it.take(10) },
                                    label = { Text("To (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Button(
                                onClick = {
                                    val err = validateCustomDateRange(customFrom, customTo)
                                    if (err != null) errorBanner = err else scope.launch { loadEarnings("CUSTOM", 1, false) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                            ) { Text("Apply Date Range") }
                        }
                    }
                }

                // Secured Payout Destination Card
                item {
                    SectionCard(title = "Saved Bank / UPI Details") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.AccountBalance, null, tint = BookAmigoBrandColors.PrimaryNavy)
                                Column {
                                    Text(
                                        text = if (payoutDetails?.configured == true) "${payoutDetails.type ?: "ACCOUNT"} • ${payoutDetails.maskedDisplay}" else "No payout destination saved",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BookAmigoBrandColors.PrimaryText,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.Lock, null, modifier = Modifier.size(12.dp), tint = BookAmigoBrandColors.SecondaryText)
                                        Text(
                                            text = "Verification: ${payoutDetails?.verificationStatus?.replace("_", " ") ?: "UNCONFIGURED"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BookAmigoBrandColors.SecondaryText,
                                        )
                                    }
                                }
                            }
                            OutlinedButton(onClick = { showEditPayoutDialog = true }) {
                                Text(if (payoutDetails?.configured == true) "Update" else "Add", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Transactions vs Payout History Tabs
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
                            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Transactions ($totalCount)", fontWeight = FontWeight.SemiBold) })
                            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Payout History (${payouts.size})", fontWeight = FontWeight.SemiBold) })
                        }
                    }
                }

                if (activeTab == 0) {
                    if (transactions.isEmpty() && !loading) {
                        item {
                            SectionCard(title = "No Earnings Transactions") {
                                Text(
                                    text = "No completed jobs or earnings ledger entries were recorded in this period.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                )
                            }
                        }
                    } else {
                        items(transactions, key = { it.id }) { tx ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { selectedTransaction = tx },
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
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${tx.serviceName} • ${tx.referenceCode}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
                                            Text("Customer: ${tx.customerDisplayName}", style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
                                        }
                                        Text(
                                            text = formatInrFromPaise(tx.netEarningPaise),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (tx.status == "REVERSED") BookAmigoBrandColors.Error else BookAmigoBrandColors.Success,
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(formatIsoToIstShort(tx.earnedAt), style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                                        Text(tx.status.replace("_", " "), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = BookAmigoBrandColors.PrimaryNavy)
                                    }
                                }
                            }
                        }
                        if (transactions.size < totalCount) {
                            item {
                                OutlinedButton(
                                    onClick = { scope.launch { loadEarnings(selectedPeriod, currentPage + 1, true) } },
                                    enabled = !loadingMore,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(if (loadingMore) "Loading..." else "Load Older Transactions", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    if (payouts.isEmpty() && !loading) {
                        item {
                            SectionCard(title = "No Payout Transfers Yet") {
                                Text(
                                    text = "Once your manager processes a bank disbursement for your tenure, the transfer status and reference will appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                )
                            }
                        }
                    } else {
                        items(payouts, key = { it.id }) { payout ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { selectedPayout = payout },
                                shape = RoundedCornerShape(14.dp),
                                color = BookAmigoBrandColors.White,
                                border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(payout.reference ?: "Payout #${payout.id.takeLast(6)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
                                            Text("${payout.method ?: "BANK"} ${payout.maskedDestination.orEmpty()}".trim(), style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                                        }
                                        Text(formatInrFromPaise(payout.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(formatIsoToIstShort(payout.initiatedAt ?: payout.createdAt), style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                                        Text(
                                            text = payoutStatusDisplay(payout.status),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = when (payout.status.uppercase()) {
                                                "PAID" -> BookAmigoBrandColors.Success
                                                "FAILED", "REVERSED" -> BookAmigoBrandColors.Error
                                                else -> BookAmigoBrandColors.PrimaryNavy
                                            },
                                        )
                                    }
                                    if (payout.status.equals("FAILED", ignoreCase = true)) {
                                        OutlinedButton(onClick = onOpenSupport, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Default.SupportAgent, null, modifier = Modifier.size(16.dp), tint = BookAmigoBrandColors.Error)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Get Payout Support", color = BookAmigoBrandColors.Error)
                                        }
                                    }
                                }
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
private fun FinanceMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = BookAmigoBrandColors.White.copy(alpha = 0.12f),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.White.copy(alpha = 0.8f))
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.SecondaryGold)
        }
    }
}
