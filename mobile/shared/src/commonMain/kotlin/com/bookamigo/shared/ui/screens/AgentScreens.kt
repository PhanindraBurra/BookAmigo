package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.BookingSummaryDto
import com.bookamigo.shared.model.PayoutTotalsDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.createLocationProvider
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.launch

private fun agentError(message: String): String = when {
    message.contains("timeout", ignoreCase = true) || message.contains("connect", ignoreCase = true) -> "We couldn't reach BookAmigo right now. Check your connection and try again."
    message.contains("unauthorized", ignoreCase = true) || message.contains("forbidden", ignoreCase = true) -> "Your professional session needs attention. Please sign in again."
    else -> "We couldn't complete that request. Please try again."
}

@Composable
fun LegacyAgentDashboardScreen(
    agentStatus: String?,
    apiClient: BookAmigoApiClient,
) {
    val scope = rememberCoroutineScope()
    var earnings by remember { mutableStateOf<PayoutTotalsDto?>(null) }
    var payoutHistory by remember { mutableStateOf<List<com.bookamigo.shared.model.PayoutDto>>(emptyList()) }
    var payoutPage by remember { mutableStateOf(1) }
    var payoutTotal by remember { mutableStateOf(0) }
    var payoutLoading by remember { mutableStateOf(false) }
    var payoutDetail by remember { mutableStateOf<com.bookamigo.shared.model.PayoutDto?>(null) }
    var payoutDetailLoading by remember { mutableStateOf(false) }
    var jobs by remember { mutableStateOf<List<BookingSummaryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var locationStatus by remember { mutableStateOf<String?>(null) }
    val locationProvider = remember { createLocationProvider() }

    LaunchedEffect(Unit) {
        loading = true
        error = null
        when (val res = apiClient.getAgentEarnings(page = 1)) {
            is ApiResult.Success -> { earnings = res.data.totals; payoutHistory = res.data.payouts; payoutTotal = res.data.pagination.total }
            is ApiResult.Error -> error = agentError(res.message)
        }
        when (val res = apiClient.getAgentJobs()) {
            is ApiResult.Success -> jobs = res.data.jobs
            is ApiResult.Error -> if (error == null) error = agentError(res.message)
        }
        loading = false
    }

    val activeJob = jobs.firstOrNull { it.status == "ASSIGNED" || it.status == "IN_PROGRESS" }
    LaunchedEffect(activeJob?.id, activeJob?.status) {
        locationProvider.stopUpdates()
        val job = activeJob ?: return@LaunchedEffect
        if (!locationProvider.isConfigured()) {
            locationStatus = "Location sharing is unavailable on this device."
            return@LaunchedEffect
        }
        if (!locationProvider.requestPermission()) {
            locationStatus = "Location permission is required while this job is active."
            return@LaunchedEffect
        }
        locationStatus = "Location sharing is on for job #${job.id.takeLast(6)}."
        locationProvider.startUpdates(15_000L) { sample ->
            scope.launch {
                when (val result = apiClient.publishAgentLocation(job.id, sample.latitude, sample.longitude, sample.recordedAt)) {
                    is ApiResult.Error -> locationStatus = "Location update could not be sent; retrying securely."
                    is ApiResult.Success -> locationStatus = "Location shared just now."
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { locationProvider.stopUpdates() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            color = com.bookamigo.shared.theme.BookAmigoColors.NightNavyPrimary,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Your professional workspace", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = com.bookamigo.shared.theme.BookAmigoColors.OnDark)
                Text("Stay on top of today’s jobs and earnings.", color = com.bookamigo.shared.theme.BookAmigoColors.WarmBeigeSurface)
                BookAmigoStatusBadge(label = "${agentStatus ?: "PENDING"} profile", isPositive = agentStatus == "APPROVED")
            }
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
            BookAmigoCard {
                BookAmigoSectionHeader("Earnings & payouts", "Authoritative totals and payout history")
                if (payoutHistory.isEmpty()) {
                    Text("No payout records yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    payoutHistory.forEach { payout ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(payout.status, style = MaterialTheme.typography.bodySmall)
                                Text("₹${payout.amount / 100}", fontWeight = FontWeight.SemiBold)
                            }
                            BookAmigoSecondaryButton(
                                text = if (payoutDetailLoading) "Loading…" else "View payout details",
                                enabled = !payoutDetailLoading,
                                onClick = {
                                    payoutDetailLoading = true
                                    scope.launch {
                                        when (val res = apiClient.getAgentPayoutDetail(payout.id)) {
                                            is ApiResult.Success -> payoutDetail = res.data.payout
                                            is ApiResult.Error -> error = agentError(res.message)
                                        }
                                        payoutDetailLoading = false
                                    }
                                },
                            )
                        }
                    }
                    payoutDetail?.let { detail ->
                        BookAmigoCard {
                            Text("Payout details", fontWeight = FontWeight.SemiBold)
                            Text("Status: ${detail.status}")
                            Text("Amount: ₹${detail.amount / 100}")
                            detail.reference?.takeIf { it.isNotBlank() }?.let { Text("Reference: $it") }
                        }
                    }
                    if (payoutHistory.size < payoutTotal) {
                        BookAmigoSecondaryButton(
                            text = if (payoutLoading) "Loading…" else "Load more payouts",
                            enabled = !payoutLoading,
                            onClick = {
                                payoutLoading = true
                                scope.launch {
                                    when (val res = apiClient.getAgentEarnings(page = payoutPage + 1)) {
                                        is ApiResult.Success -> { payoutPage += 1; payoutHistory = payoutHistory + res.data.payouts }
                                        is ApiResult.Error -> error = agentError(res.message)
                                    }
                                    payoutLoading = false
                                }
                            },
                        )
                    }
                }
            }
            BookAmigoCard {
                Text("Job pipeline", fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf(
                        "Requests" to jobs.count { it.status == "AWAITING_AGENT" },
                        "Upcoming" to jobs.count { it.status == "ACCEPTED" },
                        "Active" to jobs.count { it.status == "IN_PROGRESS" },
                    ).forEach { (label, count) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            var schedule by remember { mutableStateOf<com.bookamigo.shared.model.AgentScheduleDto?>(null) }
            var scheduleDay by remember { mutableStateOf(1) }
            var breakStart by remember { mutableStateOf("12:00") }
            var breakEnd by remember { mutableStateOf("13:00") }
            var scheduleStatus by remember { mutableStateOf<String?>(null) }
            var scheduleLoading by remember { mutableStateOf(false) }
            fun loadSchedule() {
                scope.launch {
                    scheduleLoading = true
                    when (val res = apiClient.getAgentSchedule()) {
                        is ApiResult.Success -> schedule = res.data.schedule
                        is ApiResult.Error -> scheduleStatus = agentError(res.message)
                    }
                    scheduleLoading = false
                }
            }
            LaunchedEffect(Unit) { loadSchedule() }
            BookAmigoCard {
                BookAmigoSectionHeader("Weekly schedule", "Working hours and breaks · Asia/Kolkata")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEachIndexed { index, label ->
                        BookAmigoSecondaryButton(text = if (scheduleDay == index) "✓$label" else label, onClick = { scheduleDay = index })
                    }
                }
                val dayBreaks = schedule?.breaks?.filter { it.dayOfWeek == scheduleDay }.orEmpty()
                if (scheduleLoading) Text("Loading schedule…", style = MaterialTheme.typography.bodySmall)
                else if (dayBreaks.isEmpty()) Text("No breaks configured for this day.", style = MaterialTheme.typography.bodySmall)
                dayBreaks.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${item.startTime} – ${item.endTime}")
                        BookAmigoSecondaryButton(text = "Delete", onClick = {
                            scope.launch {
                                when (val res = apiClient.deleteAgentBreak(item.id)) {
                                    is ApiResult.Success -> { scheduleStatus = "Break removed"; loadSchedule() }
                                    is ApiResult.Error -> scheduleStatus = agentError(res.message)
                                }
                            }
                        })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.bookamigo.shared.ui.components.BookAmigoTextField(value = breakStart, onValueChange = { breakStart = it }, label = "Break start", modifier = Modifier.weight(1f))
                    com.bookamigo.shared.ui.components.BookAmigoTextField(value = breakEnd, onValueChange = { breakEnd = it }, label = "Break end", modifier = Modifier.weight(1f))
                }
                BookAmigoSecondaryButton(text = "Add Break", onClick = {
                    scope.launch {
                        when (val res = apiClient.createAgentBreak(scheduleDay, breakStart.trim(), breakEnd.trim())) {
                            is ApiResult.Success -> { scheduleStatus = "Break saved"; loadSchedule() }
                            is ApiResult.Error -> scheduleStatus = agentError(res.message)
                        }
                    }
                })
                BookAmigoSecondaryButton(
                    text = "Copy this day to all other days",
                    onClick = {
                        scope.launch {
                            val targets = (0..6).filter { it != scheduleDay }
                            when (val res = apiClient.copyAgentSchedule(scheduleDay, targets)) {
                                is ApiResult.Success -> { scheduleStatus = "Schedule copied"; loadSchedule() }
                                is ApiResult.Error -> scheduleStatus = agentError(res.message)
                            }
                        }
                    },
                )
                scheduleStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            var docStatus by remember { mutableStateOf<String?>(null) }
            var displayName by remember { mutableStateOf("") }
            var bio by remember { mutableStateOf("") }
            var profileStatus by remember { mutableStateOf<String?>(null) }
            BookAmigoCard {
                BookAmigoSectionHeader("Professional profile", "Build trust with an approved profile")
                com.bookamigo.shared.ui.components.BookAmigoTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = "Display Name",
                )
                com.bookamigo.shared.ui.components.BookAmigoTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = "Bio",
                )
                BookAmigoPrimaryButton(
                    text = "Save Profile",
                    onClick = {
                        scope.launch {
                            when (val res = apiClient.updateAgentProfile(displayName.trim(), bio.trim())) {
                                is ApiResult.Success -> profileStatus = "Profile updated"
                                is ApiResult.Error -> profileStatus = agentError(res.message)
                            }
                        }
                    },
                )
                profileStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            BookAmigoCard {
                BookAmigoSectionHeader("Verification", "Documents are reviewed securely by BookAmigo")
                BookAmigoSecondaryButton(
                    text = "Select & Upload Verification Doc",
                    onClick = {
                        scope.launch {
                            val picker = com.bookamigo.shared.platform.createFilePickerAdapter()
                            val file = picker.pickFile(listOf("application/pdf", "image/jpeg", "image/png"))
                            if (file == null) {
                                docStatus = "No file selected"
                                return@launch
                            }
                            when (val res = apiClient.requestSignedUploadUrl("verification-docs", file.fileName, file.mimeType, file.bytes.size)) {
                                is ApiResult.Success -> {
                                    val signedUrl = res.data["signedUrl"]
                                    if (signedUrl == null) {
                                        docStatus = "Missing signedUrl in response"
                                    } else {
                                        docStatus = "Uploading ${file.fileName}..."
                                        when (val up = apiClient.uploadBytesToSignedUrl(signedUrl, file.mimeType, file.bytes)) {
                                            is ApiResult.Success -> docStatus = "Uploaded ${file.fileName}"
                                            is ApiResult.Error -> docStatus = agentError(up.message)
                                        }
                                    }
                                }
                                is ApiResult.Error -> docStatus = agentError(res.message)
                            }
                        }
                    },
                )
                docStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            var startTime by remember { mutableStateOf("09:00") }
            var endTime by remember { mutableStateOf("18:00") }
            var selectedDay by remember { mutableStateOf(1) }
            var availStatus by remember { mutableStateOf<String?>(null) }
            val dayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            val scheduleDates = remember { com.bookamigo.shared.platform.upcomingIstDates(8) }
            BookAmigoCard {
                BookAmigoSectionHeader("Working hours", "Set availability without changing confirmed bookings")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayNames.forEachIndexed { idx, label ->
                        BookAmigoSecondaryButton(
                            text = if (selectedDay == idx) "✓$label" else label,
                            onClick = { selectedDay = idx },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.bookamigo.shared.ui.components.BookAmigoTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = "Start (HH:mm)",
                        modifier = Modifier.weight(1f),
                    )
                    com.bookamigo.shared.ui.components.BookAmigoTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = "End (HH:mm)",
                        modifier = Modifier.weight(1f),
                    )
                }
                BookAmigoSecondaryButton(
                    text = "Save Working Hours",
                    onClick = {
                        val timePattern = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
                        val startParts = startTime.trim().split(":")
                        val endParts = endTime.trim().split(":")
                        val startMinutes = startParts.getOrNull(0)?.toIntOrNull()?.times(60)?.plus(startParts.getOrNull(1)?.toIntOrNull() ?: 0)
                        val endMinutes = endParts.getOrNull(0)?.toIntOrNull()?.times(60)?.plus(endParts.getOrNull(1)?.toIntOrNull() ?: 0)
                        if (!timePattern.matches(startTime.trim()) || !timePattern.matches(endTime.trim()) || startMinutes == null || endMinutes == null || endMinutes <= startMinutes) {
                            availStatus = "Use 24-hour times such as 09:00 and 18:00."
                            return@BookAmigoSecondaryButton
                        }
                        val date = scheduleDates.getOrNull(selectedDay)?.second
                        if (date == null) {
                            availStatus = "Choose a day before saving working hours."
                        } else scope.launch {
                            when (val res = apiClient.createAgentAvailability(date, startTime.trim(), endTime.trim())) {
                                is ApiResult.Success -> availStatus = "Working hours saved for $date"
                                is ApiResult.Error -> availStatus = agentError(res.message)
                            }
                        }
                    },
                )
                availStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            var leaveReason by remember { mutableStateOf("") }
            var leaveStatus by remember { mutableStateOf<String?>(null) }
            BookAmigoCard {
                Text("Leave / Time-Off", fontWeight = FontWeight.SemiBold)
                com.bookamigo.shared.ui.components.BookAmigoTextField(
                    value = leaveReason,
                    onValueChange = { leaveReason = it },
                    label = "Reason (e.g. Personal)",
                )
                BookAmigoSecondaryButton(
                    text = "Add Tomorrow Leave",
                    onClick = {
                        val tomorrow = com.bookamigo.shared.platform.upcomingIstDates(2).lastOrNull()?.second ?: return@BookAmigoSecondaryButton
                        scope.launch {
                            when (val res = apiClient.addAgentTimeOff("${tomorrow}T00:00:00+05:30", "${tomorrow}T23:59:59+05:30", leaveReason.trim())) {
                                is ApiResult.Success -> leaveStatus = "Leave added for $tomorrow"
                                is ApiResult.Error -> leaveStatus = agentError(res.message)
                            }
                        }
                    },
                )
                leaveStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            var agentServices by remember { mutableStateOf<List<com.bookamigo.shared.model.ServiceDto>>(emptyList()) }
            var svcStatus by remember { mutableStateOf<String?>(null) }
            var savingServiceId by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                when (val sRes = apiClient.getAgentServices()) {
                    is ApiResult.Success -> agentServices = sRes.data.services
                    is ApiResult.Error -> Unit
                }
            }
            if (agentServices.isNotEmpty()) {
                BookAmigoCard {
                    BookAmigoSectionHeader("Services & pricing", "Server-validated hourly rates")
                    agentServices.take(5).forEach { svc ->
                        var priceInr by remember(svc.id) { mutableStateOf((svc.basePrice / 100).toString()) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(svc.name, modifier = Modifier.weight(1f))
                            com.bookamigo.shared.ui.components.BookAmigoTextField(
                                value = priceInr,
                                onValueChange = { priceInr = it },
                                label = "₹",
                                modifier = Modifier.weight(0.6f),
                            )
                            BookAmigoSecondaryButton(
                                text = if (savingServiceId == svc.id) "Saving…" else "Save",
                                enabled = savingServiceId == null,
                                onClick = {
                                    val rupees = priceInr.trim().toIntOrNull()
                                    if (rupees == null || rupees <= 0) {
                                        svcStatus = "Enter a whole-number hourly rate greater than ₹0."
                                    } else {
                                        val paise = rupees * 100
                                        savingServiceId = svc.id
                                        scope.launch {
                                            when (val res = apiClient.assignAgentService(svc.id, paise)) {
                                                is ApiResult.Success -> svcStatus = "Saved ${svc.name} (₹${paise / 100})"
                                                is ApiResult.Error -> svcStatus = agentError(res.message)
                                            }
                                            savingServiceId = null
                                        }
                                    }
                                },
                            )
                        }
                    }
                    svcStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
fun LegacyAgentJobsScreen(
    apiClient: BookAmigoApiClient,
    onOpenChat: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var jobs by remember { mutableStateOf<List<BookingSummaryDto>>(emptyList()) }
    var busyJobId by remember { mutableStateOf<String?>(null) }
    var locationStatus by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            when (val res = apiClient.getAgentJobs()) {
                is ApiResult.Success -> jobs = res.data.jobs
                is ApiResult.Error -> error = agentError(res.message)
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        refresh()
        com.bookamigo.shared.network.BookingRealtimeManager(apiClient)
            .observeSyncTicks()
            .collect { refresh() }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            BookAmigoSectionHeader("Your jobs", "Requests and active work in one focused view", actionLabel = "Refresh", onAction = { refresh() })
        }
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
                    Text("Booking #${j.id.takeLast(6)}", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("₹${j.totalAmount / 100}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(j.scheduledAt, style = MaterialTheme.typography.bodySmall)
                    }
                    when (j.status) {
                        "AWAITING_AGENT" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookAmigoPrimaryButton(
                                text = "Accept",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        when (val r = apiClient.acceptJob(j.id)) {
                                            is ApiResult.Success -> refresh()
                                            is ApiResult.Error -> error = agentError(r.message)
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
                                            is ApiResult.Error -> error = agentError(r.message)
                                        }
                                    }
                                },
                            )
                        }
                        "ACCEPTED" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookAmigoPrimaryButton(
                                text = "Start Job",
                                enabled = busyJobId != j.id,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        busyJobId = j.id
                                        try {
                                            when (val r = apiClient.updateJobStatus(j.id, "IN_PROGRESS")) {
                                                is ApiResult.Success -> refresh()
                                                is ApiResult.Error -> error = agentError(r.message)
                                            }
                                        } finally {
                                            busyJobId = null
                                        }
                                    }
                                },
                            )
                            BookAmigoSecondaryButton(text = "Chat", onClick = { onOpenChat(j.id) })
                        }
                        "IN_PROGRESS" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookAmigoPrimaryButton(
                                text = "Complete Job",
                                enabled = busyJobId != j.id,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        busyJobId = j.id
                                        try {
                                            when (val r = apiClient.updateJobStatus(j.id, "COMPLETED")) {
                                                is ApiResult.Success -> refresh()
                                                is ApiResult.Error -> error = agentError(r.message)
                                            }
                                        } finally {
                                            busyJobId = null
                                        }
                                    }
                                },
                            )
                            BookAmigoSecondaryButton(text = "Chat", onClick = { onOpenChat(j.id) })
                        }
                    }
                }
            }
        }
    }
}
