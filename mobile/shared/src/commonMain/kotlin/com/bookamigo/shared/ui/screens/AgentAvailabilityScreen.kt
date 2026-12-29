package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AgentScheduleDto
import com.bookamigo.shared.model.AgentTimeOffDto
import com.bookamigo.shared.model.CreateTimeOffRequest
import com.bookamigo.shared.model.ScheduleBreakDto
import com.bookamigo.shared.model.UpdateWeeklyHourItemRequest
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.upcomingIstDates
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

internal data class WeeklyHourDraft(
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val isClosed: Boolean,
)

internal val ORDERED_WEEKDAYS = listOf(1, 2, 3, 4, 5, 6, 0) // Mon .. Sun

internal fun weekdayFullName(dayOfWeek: Int): String = when (dayOfWeek) {
    0 -> "Sunday"
    1 -> "Monday"
    2 -> "Tuesday"
    3 -> "Wednesday"
    4 -> "Thursday"
    5 -> "Friday"
    6 -> "Saturday"
    else -> "Day $dayOfWeek"
}

private val STRICT_HHMM_RE = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")
private val STRICT_DATE_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")

internal fun parseScheduleHhmmMinutes(hhmm: String): Int? {
    val m = STRICT_HHMM_RE.matchEntire(hhmm.trim()) ?: return null
    val h = m.groupValues[1].toInt()
    val min = m.groupValues[2].toInt()
    return h * 60 + min
}

internal fun formatTime12hLabel(hhmm: String): String {
    val mins = parseScheduleHhmmMinutes(hhmm) ?: return hhmm
    val h24 = mins / 60
    val m = mins % 60
    val suffix = if (h24 < 12) "AM" else "PM"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return "$h12:${m.toString().padStart(2, '0')} $suffix"
}

internal fun buildInitialWeeklyDrafts(schedule: AgentScheduleDto): Map<Int, WeeklyHourDraft> {
    val byDay = schedule.weeklyHours.associateBy { it.dayOfWeek }
    return ORDERED_WEEKDAYS.associateWith { day ->
        val existing = byDay[day]
        if (existing != null) {
            WeeklyHourDraft(
                dayOfWeek = day,
                startTime = existing.startTime,
                endTime = existing.endTime,
                isClosed = existing.isClosed,
            )
        } else {
            // Do not force all days working by default when none exist; start safe & explicit
            WeeklyHourDraft(
                dayOfWeek = day,
                startTime = "09:00",
                endTime = "18:00",
                isClosed = byDay.isNotEmpty() || day == 0,
            )
        }
    }
}

internal fun validateWeeklyScheduleDraft(
    drafts: Collection<WeeklyHourDraft>,
    breaks: List<ScheduleBreakDto>,
): String? {
    for (d in drafts) {
        val s = parseScheduleHhmmMinutes(d.startTime)
        val e = parseScheduleHhmmMinutes(d.endTime)
        if (s == null || e == null) {
            return "Use 24-hour HH:mm format for ${weekdayFullName(d.dayOfWeek)}."
        }
        val dayBreaks = breaks.filter { it.dayOfWeek == d.dayOfWeek }
        if (d.isClosed) {
            if (dayBreaks.isNotEmpty()) {
                return "Remove breaks on ${weekdayFullName(d.dayOfWeek)} before marking it Not Working."
            }
            continue
        }
        if (e <= s) {
            return "End time must be after start time on ${weekdayFullName(d.dayOfWeek)}."
        }
        for (br in dayBreaks) {
            val bs = parseScheduleHhmmMinutes(br.startTime) ?: continue
            val be = parseScheduleHhmmMinutes(br.endTime) ?: continue
            if (bs < s || be > e) {
                return "Break ${br.startTime}–${br.endTime} on ${weekdayFullName(d.dayOfWeek)} falls outside your new working hours."
            }
        }
    }
    return null
}

internal fun validateNewBreakDraft(
    dayOfWeek: Int,
    startTime: String,
    endTime: String,
    dayDraft: WeeklyHourDraft,
    existingBreaks: List<ScheduleBreakDto>,
): String? {
    if (dayDraft.isClosed) {
        return "${weekdayFullName(dayOfWeek)} is marked Not Working."
    }
    val bs = parseScheduleHhmmMinutes(startTime) ?: return "Break start time must use HH:mm format."
    val be = parseScheduleHhmmMinutes(endTime) ?: return "Break end time must use HH:mm format."
    if (be <= bs) return "Break end time must be after start time."
    val ws = parseScheduleHhmmMinutes(dayDraft.startTime) ?: 0
    val we = parseScheduleHhmmMinutes(dayDraft.endTime) ?: 1439
    if (bs < ws || be > we) {
        return "Break must stay within ${weekdayFullName(dayOfWeek)} working hours (${dayDraft.startTime}–${dayDraft.endTime})."
    }
    val overlaps = existingBreaks.any { existing ->
        if (existing.dayOfWeek != dayOfWeek) return@any false
        val es = parseScheduleHhmmMinutes(existing.startTime) ?: return@any false
        val ee = parseScheduleHhmmMinutes(existing.endTime) ?: return@any false
        bs < ee && be > es
    }
    if (overlaps) return "Breaks on ${weekdayFullName(dayOfWeek)} cannot overlap."
    return null
}

private fun daysInMonthGre(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
    else -> 30
}

private fun parseIsoToIstDateHm(rawIso: String): Pair<String, String>? {
    val t = rawIso.trim()
    if (t.length < 16) return null
    val y = t.substring(0, 4).toIntOrNull() ?: return null
    val m = t.substring(5, 7).toIntOrNull() ?: return null
    val d = t.substring(8, 10).toIntOrNull() ?: return null
    val h = t.substring(11, 13).toIntOrNull() ?: return null
    val min = t.substring(14, 16).toIntOrNull() ?: return null

    val offsetMinutes = when {
        t.endsWith("Z", ignoreCase = true) || t.endsWith("+00:00") -> 330
        t.endsWith("+05:30") -> 0
        else -> 0
    }
    var adjY = y
    var adjM = m
    var adjD = d
    var totalMins = h * 60 + min + offsetMinutes
    while (totalMins >= 1440) {
        totalMins -= 1440
        adjD += 1
        val dim = daysInMonthGre(adjY, adjM)
        if (adjD > dim) {
            adjD = 1
            adjM += 1
            if (adjM > 12) {
                adjM = 1
                adjY += 1
            }
        }
    }
    val dateStr = "${adjY}-${adjM.toString().padStart(2, '0')}-${adjD.toString().padStart(2, '0')}"
    val hmStr = "${(totalMins / 60).toString().padStart(2, '0')}:${(totalMins % 60).toString().padStart(2, '0')}"
    return dateStr to hmStr
}

internal fun formatIstTimeOffDisplay(item: AgentTimeOffDto, timezoneId: String = "Asia/Kolkata"): String {
    val s = parseIsoToIstDateHm(item.startAt)
    val e = parseIsoToIstDateHm(item.endAt)
    if (s == null || e == null) return "${item.startAt.take(16)} to ${item.endAt.take(16)}"
    val (sDate, sHm) = s
    val (eDate, eHm) = e
    return if (item.kind == "HOLIDAY") {
        if (sDate == eDate) sDate else "$sDate to $eDate"
    } else {
        if (sDate == eDate) "$sDate • $sHm – $eHm" else "$sDate $sHm – $eDate $eHm"
    }
}

internal fun istWeekdayFromIsoDate(isoDate: String): Int? {
    val parts = isoDate.split("-")
    if (parts.size != 3) return null
    val y0 = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31) return null
    val t = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
    val y = if (m < 3) y0 - 1 else y0
    return (y + y / 4 - y / 100 + y / 400 + t[m - 1] + d) % 7
}

/**
 * Screen 17 — Agent Availability & Weekly Schedule Management.
 *
 * Manages Monday–Sunday working hours, break windows, holidays, and temporary time off
 * via Supabase Edge `/agent/schedule*` endpoints with conflict checks against accepted bookings
 * and timezone-consistent Asia/Kolkata interpretation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentAvailabilityScreen(
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onScheduleUpdated: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val upcomingDates = remember { upcomingIstDates(21) }
    val todayIsoDate = remember(upcomingDates) { upcomingDates.firstOrNull()?.second.orEmpty() }
    val tomorrowIsoDate = remember(upcomingDates) { upcomingDates.getOrNull(1)?.second.orEmpty() }
    val lockedTodayDow = remember(todayIsoDate) { istWeekdayFromIsoDate(todayIsoDate) }

    var loading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var scheduleData by remember { mutableStateOf<AgentScheduleDto?>(null) }

    var weekDrafts by remember { mutableStateOf<Map<Int, WeeklyHourDraft>>(emptyMap()) }
    var hasUnsavedWeekChanges by remember { mutableStateOf(false) }
    var savingWeek by remember { mutableStateOf(false) }
    var actionBusy by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    // Modal editors
    var editingDayHours by remember { mutableStateOf<WeeklyHourDraft?>(null) }
    var addingBreakDay by remember { mutableStateOf<Int?>(null) }
    var breakStartInput by remember { mutableStateOf("13:00") }
    var breakEndInput by remember { mutableStateOf("14:00") }
    var copySourceDay by remember { mutableStateOf<Int?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    // Holidays & Temporary Time-off form
    var timeOffMode by remember { mutableStateOf("HOLIDAY") } // HOLIDAY or TIME_OFF
    var holidayStartDate by remember { mutableStateOf(upcomingDates.getOrNull(1)?.second ?: "") }
    var holidayEndDate by remember { mutableStateOf(upcomingDates.getOrNull(1)?.second ?: "") }
    var tempOffStartTime by remember { mutableStateOf("09:00") }
    var tempOffEndTime by remember { mutableStateOf("13:00") }
    var timeOffReason by remember { mutableStateOf("") }

    fun applyServerSchedule(s: AgentScheduleDto, resetDraft: Boolean) {
        scheduleData = s
        if (resetDraft || weekDrafts.isEmpty()) {
            weekDrafts = buildInitialWeeklyDrafts(s)
            hasUnsavedWeekChanges = false
        }
    }

    suspend fun loadSchedule(initial: Boolean, resetDraft: Boolean = true) {
        if (initial) loading = true else isRefreshing = true
        loadError = null
        when (val res = apiClient.getAgentSchedule()) {
            is ApiResult.Success -> {
                val s = res.data.schedule
                if (s != null) {
                    applyServerSchedule(s, resetDraft = resetDraft)
                } else {
                    loadError = "Schedule profile is unavailable."
                }
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else loadError = res.message
            }
        }
        loading = false
        isRefreshing = false
    }

    LaunchedEffect(Unit) { loadSchedule(initial = true, resetDraft = true) }

    fun handleBack() {
        if (hasUnsavedWeekChanges && !savingWeek) showDiscardDialog = true else onBack()
    }

    fun saveWeeklySchedule(confirmDrafts: Map<Int, WeeklyHourDraft> = weekDrafts) {
        val breaks = scheduleData?.breaks.orEmpty()
        val validationMsg = validateWeeklyScheduleDraft(confirmDrafts.values, breaks)
        if (validationMsg != null) {
            statusBanner = validationMsg
            statusIsError = true
            return
        }
        scope.launch {
            savingWeek = true
            statusBanner = null
            val days = ORDERED_WEEKDAYS.mapNotNull { day ->
                val d = confirmDrafts[day] ?: return@mapNotNull null
                UpdateWeeklyHourItemRequest(
                    dayOfWeek = day,
                    startTime = d.startTime.trim(),
                    endTime = d.endTime.trim(),
                    isClosed = d.isClosed,
                )
            }
            when (val res = apiClient.updateAgentWeeklySchedule(days)) {
                is ApiResult.Success -> {
                    res.data.schedule?.let { applyServerSchedule(it, resetDraft = true) }
                    statusBanner = "Weekly schedule saved. Customer booking slots now follow your updated hours."
                    statusIsError = false
                    onScheduleUpdated()
                }
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) onSessionExpired()
                    else {
                        statusBanner = res.message
                        statusIsError = true
                    }
                }
            }
            savingWeek = false
        }
    }

    fun submitAddBreak(dayOfWeek: Int) {
        val draft = weekDrafts[dayOfWeek] ?: return
        val err = validateNewBreakDraft(
            dayOfWeek = dayOfWeek,
            startTime = breakStartInput.trim(),
            endTime = breakEndInput.trim(),
            dayDraft = draft,
            existingBreaks = scheduleData?.breaks.orEmpty(),
        )
        if (err != null) {
            statusBanner = err
            statusIsError = true
            return
        }
        addingBreakDay = null
        scope.launch {
            actionBusy = true
            statusBanner = null
            when (val res = apiClient.addScheduleBreak(dayOfWeek, breakStartInput.trim(), breakEndInput.trim())) {
                is ApiResult.Success -> {
                    res.data.schedule?.let { applyServerSchedule(it, resetDraft = false) }
                    statusBanner = "Break added for ${weekdayFullName(dayOfWeek)}."
                    statusIsError = false
                    onScheduleUpdated()
                }
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) onSessionExpired()
                    else {
                        statusBanner = res.message
                        statusIsError = true
                    }
                }
            }
            actionBusy = false
        }
    }

    fun submitTimeOff() {
        val sDate = holidayStartDate.trim()
        val eDate = holidayEndDate.trim().ifBlank { sDate }
        if (!STRICT_DATE_RE.matches(sDate) || !STRICT_DATE_RE.matches(eDate) || eDate < sDate) {
            statusBanner = "Choose valid start and end dates (YYYY-MM-DD, end on or after start)."
            statusIsError = true
            return
        }
        if (todayIsoDate.isNotEmpty() && sDate <= todayIsoDate) {
            statusBanner = "Schedule changes require 24 hours advance notice. Choose ${tomorrowIsoDate.ifBlank { "tomorrow" }} or a future date."
            statusIsError = true
            return
        }
        val req = if (timeOffMode == "HOLIDAY") {
            CreateTimeOffRequest(
                kind = "HOLIDAY",
                startDate = sDate,
                endDate = eDate,
                reason = timeOffReason.trim().takeIf { it.isNotEmpty() },
            )
        } else {
            val sm = parseScheduleHhmmMinutes(tempOffStartTime.trim())
            val em = parseScheduleHhmmMinutes(tempOffEndTime.trim())
            if (sm == null || em == null || (sDate == eDate && em <= sm)) {
                statusBanner = "Enter valid HH:mm times (end must be after start)."
                statusIsError = true
                return
            }
            CreateTimeOffRequest(
                kind = "TIME_OFF",
                startAt = "${sDate}T${tempOffStartTime.trim()}:00+05:30",
                endAt = "${eDate}T${tempOffEndTime.trim()}:00+05:30",
                reason = timeOffReason.trim().takeIf { it.isNotEmpty() },
            )
        }

        scope.launch {
            actionBusy = true
            statusBanner = null
            when (val res = apiClient.createAgentTimeOffSchedule(req)) {
                is ApiResult.Success -> {
                    res.data.schedule?.let { applyServerSchedule(it, resetDraft = false) }
                    timeOffReason = ""
                    statusBanner = if (timeOffMode == "HOLIDAY") {
                        "Holiday saved ($sDate${if (eDate != sDate) " to $eDate" else ""})."
                    } else {
                        "Temporary time-off scheduled."
                    }
                    statusIsError = false
                    onScheduleUpdated()
                }
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) onSessionExpired()
                    else {
                        statusBanner = res.message
                        statusIsError = true
                    }
                }
            }
            actionBusy = false
        }
    }

    // Time Editor Dialog for a Weekday
    editingDayHours?.let { target ->
        var modalStart by remember(target.dayOfWeek) { mutableStateOf(target.startTime) }
        var modalEnd by remember(target.dayOfWeek) { mutableStateOf(target.endTime) }
        var modalError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingDayHours = null },
            title = { Text("Edit ${weekdayFullName(target.dayOfWeek)} Hours", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Quick shift presets (Asia/Kolkata IST):", style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("08:00" to "17:00", "09:00" to "18:00", "10:00" to "20:00").forEach { (ps, pe) ->
                            FilterChip(
                                selected = modalStart == ps && modalEnd == pe,
                                onClick = {
                                    modalStart = ps
                                    modalEnd = pe
                                    modalError = null
                                },
                                label = { Text("$ps–$pe", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = modalStart,
                        onValueChange = { modalStart = it.take(5); modalError = null },
                        label = { Text("Start Time (HH:mm 24h)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = modalEnd,
                        onValueChange = { modalEnd = it.take(5); modalError = null },
                        label = { Text("End Time (HH:mm 24h)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (modalError != null) {
                        Text(modalError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sM = parseScheduleHhmmMinutes(modalStart)
                        val eM = parseScheduleHhmmMinutes(modalEnd)
                        if (sM == null || eM == null || eM <= sM) {
                            modalError = "Enter valid 24h times where End is after Start (e.g. 09:00 to 18:00)."
                        } else {
                            weekDrafts = weekDrafts + (target.dayOfWeek to target.copy(
                                startTime = modalStart.trim(),
                                endTime = modalEnd.trim(),
                                isClosed = false,
                            ))
                            hasUnsavedWeekChanges = true
                            editingDayHours = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { editingDayHours = null }) { Text("Cancel") }
            },
        )
    }

    // Add Break Modal
    addingBreakDay?.let { day ->
        AlertDialog(
            onDismissRequest = { addingBreakDay = null },
            title = { Text("Add Break • ${weekdayFullName(day)}", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Breaks block Customer slots within your working shift without cancelling accepted jobs.", style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("13:00" to "14:00", "16:00" to "16:30").forEach { (bs, be) ->
                            FilterChip(
                                selected = breakStartInput == bs && breakEndInput == be,
                                onClick = {
                                    breakStartInput = bs
                                    breakEndInput = be
                                },
                                label = { Text("$bs–$be") },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = breakStartInput,
                        onValueChange = { breakStartInput = it.take(5) },
                        label = { Text("Break Start (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = breakEndInput,
                        onValueChange = { breakEndInput = it.take(5) },
                        label = { Text("Break End (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { submitAddBreak(day) },
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                ) { Text("Save Break") }
            },
            dismissButton = {
                TextButton(onClick = { addingBreakDay = null }) { Text("Cancel") }
            },
        )
    }

    // Copy Day Modal
    copySourceDay?.let { srcDay ->
        val srcDraft = weekDrafts[srcDay]
        AlertDialog(
            onDismissRequest = { copySourceDay = null },
            title = { Text("Copy ${weekdayFullName(srcDay)} Hours", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (srcDraft?.isClosed == true) "Copy Not Working status to other days?" else "Copy ${srcDraft?.startTime}–${srcDraft?.endTime} to:",
                    )
                    Button(
                        onClick = {
                            if (srcDraft != null) {
                                val next = weekDrafts.toMutableMap()
                                listOf(1, 2, 3, 4, 5).filter { it != srcDay && it != lockedTodayDow }.forEach { d ->
                                    next[d] = srcDraft.copy(dayOfWeek = d)
                                }
                                weekDrafts = next
                                hasUnsavedWeekChanges = true
                            }
                            copySourceDay = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                    ) { Text("Copy to Editable Weekdays (Mon–Fri)") }
                    OutlinedButton(
                        onClick = {
                            if (srcDraft != null) {
                                val next = weekDrafts.toMutableMap()
                                ORDERED_WEEKDAYS.filter { it != srcDay && it != lockedTodayDow }.forEach { d ->
                                    next[d] = srcDraft.copy(dayOfWeek = d)
                                }
                                weekDrafts = next
                                hasUnsavedWeekChanges = true
                            }
                            copySourceDay = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Copy to All Editable Days", color = BookAmigoBrandColors.PrimaryNavy) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { copySourceDay = null }) { Text("Cancel") } },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard unsaved schedule edits?", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = { Text("Save your weekly hours first, or discard your draft edits.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.Error),
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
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
                        IconButton(onClick = ::handleBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                        BookAmigoLogo(size = 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Availability & Schedule",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = "Timezone: ${scheduleData?.timezone ?: "Asia/Kolkata"} • Upcoming jobs: ${scheduleData?.upcomingBookingsCount ?: 0}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { loadSchedule(initial = false, resetDraft = true) } }, enabled = !isRefreshing && !savingWeek && !actionBusy) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh schedule", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                    }
                }
            }

            if (loading && scheduleData == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                        Text("Loading your working schedule...", style = MaterialTheme.typography.bodyMedium, color = BookAmigoBrandColors.SecondaryText)
                    }
                }
                return@Column
            }

            if (loadError != null && scheduleData == null) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    SectionCard(title = "Schedule Unavailable") {
                        Text(loadError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { scope.launch { loadSchedule(initial = true, resetDraft = true) } },
                            colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                        ) { Text("Retry") }
                    }
                }
                return@Column
            }

            val schedule = scheduleData!!
            val breaksByDay = schedule.breaks.groupBy { it.dayOfWeek }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!statusBanner.isNullOrBlank()) {
                    item { StatusAlertCard(message = statusBanner.orEmpty(), isError = statusIsError) }
                }

                // Clear distinction between Screen 10 Live Online/Offline and Screen 17 Planned Schedule
                item {
                    SectionCard(title = "Duty vs Planned Schedule") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Schedule, null, tint = BookAmigoBrandColors.SecondaryGold)
                                Text(
                                    text = if (schedule.isOnline) "Live Duty: Online on Dashboard" else "Live Duty: Offline on Dashboard",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (schedule.isOnline) BookAmigoBrandColors.Success else BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                        }
                        Text(
                            text = "Dashboard Online/Offline pauses live incoming offers immediately. Your weekly working hours, breaks, and holidays below define when customers can book your slots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                }

                item {
                    Text(
                        text = "Weekly Working Hours (Mon – Sun)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "24-hour advance rule: Today is locked once started. Edits apply to tomorrow onwards.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }

                ORDERED_WEEKDAYS.forEach { day ->
                    val draft = weekDrafts[day] ?: WeeklyHourDraft(day, "09:00", "18:00", false)
                    val dayBreaks = breaksByDay[day].orEmpty()
                    val isLockedToday = day == lockedTodayDow
                    item(key = "day-$day") {
                        SectionCard(title = if (isLockedToday) "${weekdayFullName(day)} • Today (Locked)" else weekdayFullName(day)) {
                            if (isLockedToday) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Default.Lock, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Locked within 24h window — edit tomorrow (${weekdayFullName((day + 1) % 7)}) onwards.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (draft.isClosed) "Not Working" else "${formatTime12hLabel(draft.startTime)} – ${formatTime12hLabel(draft.endTime)}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (draft.isClosed) BookAmigoBrandColors.SecondaryText else BookAmigoBrandColors.PrimaryText,
                                    )
                                    Text(
                                        text = if (draft.isClosed) "No customer slots offered" else "IST • ${draft.startTime} to ${draft.endTime}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookAmigoBrandColors.SecondaryText,
                                    )
                                }
                                Switch(
                                    checked = !draft.isClosed,
                                    enabled = !isLockedToday,
                                    onCheckedChange = { working ->
                                        if (!working && dayBreaks.isNotEmpty()) {
                                            statusBanner = "Remove breaks on ${weekdayFullName(day)} before marking it Not Working."
                                            statusIsError = true
                                        } else {
                                            weekDrafts = weekDrafts + (day to draft.copy(isClosed = !working))
                                            hasUnsavedWeekChanges = true
                                            statusBanner = null
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = BookAmigoBrandColors.White,
                                        checkedTrackColor = BookAmigoBrandColors.Success,
                                    ),
                                )
                            }

                            if (!draft.isClosed && !isLockedToday) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { editingDayHours = draft },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Edit Hours", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                                    }
                                    OutlinedButton(
                                        onClick = { addingBreakDay = day },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = BookAmigoBrandColors.PrimaryNavy)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Break", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                                    }
                                    IconButton(onClick = { copySourceDay = day }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy day hours", tint = BookAmigoBrandColors.PrimaryNavy)
                                    }
                                }
                            }

                            if (dayBreaks.isNotEmpty()) {
                                HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.6f))
                                dayBreaks.forEach { br ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Break • ${formatTime12hLabel(br.startTime)} – ${formatTime12hLabel(br.endTime)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BookAmigoBrandColors.PrimaryText,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        IconButton(
                                            enabled = !actionBusy && !isLockedToday,
                                            onClick = {
                                                scope.launch {
                                                    actionBusy = true
                                                    when (val r = apiClient.deleteAgentBreak(br.id)) {
                                                        is ApiResult.Success -> {
                                                            loadSchedule(initial = false, resetDraft = false)
                                                            statusBanner = "Break removed."
                                                            statusIsError = false
                                                            onScheduleUpdated()
                                                        }
                                                        is ApiResult.Error -> {
                                                            statusBanner = r.message
                                                            statusIsError = true
                                                        }
                                                    }
                                                    actionBusy = false
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete break", tint = BookAmigoBrandColors.Error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Holidays & Temporary Time Off Section
                item {
                    SectionCard(title = "Holidays & Temporary Time Off") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.BeachAccess, null, tint = BookAmigoBrandColors.SecondaryGold)
                            Text(
                                text = "Mark planned holidays or temporary time off. Dates with accepted bookings remain protected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = timeOffMode == "HOLIDAY",
                                onClick = { timeOffMode = "HOLIDAY" },
                                label = { Text("Holiday (Date / Range)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                    selectedLabelColor = BookAmigoBrandColors.SecondaryGold,
                                ),
                            )
                            FilterChip(
                                selected = timeOffMode == "TIME_OFF",
                                onClick = { timeOffMode = "TIME_OFF" },
                                label = { Text("Temporary Time Off") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                    selectedLabelColor = BookAmigoBrandColors.SecondaryGold,
                                ),
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            upcomingDates.drop(1).take(7).forEach { (label, isoDate) ->
                                FilterChip(
                                    selected = holidayStartDate == isoDate,
                                    onClick = {
                                        holidayStartDate = isoDate
                                        if (holidayEndDate.isBlank() || holidayEndDate < isoDate) holidayEndDate = isoDate
                                    },
                                    label = { Text(label) },
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = holidayStartDate,
                                onValueChange = { holidayStartDate = it.take(10) },
                                label = { Text("Start Date (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BookAmigoBrandColors.PrimaryNavy),
                            )
                            OutlinedTextField(
                                value = holidayEndDate,
                                onValueChange = { holidayEndDate = it.take(10) },
                                label = { Text("End Date (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BookAmigoBrandColors.PrimaryNavy),
                            )
                        }

                        if (timeOffMode == "TIME_OFF") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = tempOffStartTime,
                                    onValueChange = { tempOffStartTime = it.take(5) },
                                    label = { Text("From (HH:mm IST)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = tempOffEndTime,
                                    onValueChange = { tempOffEndTime = it.take(5) },
                                    label = { Text("Until (HH:mm IST)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = timeOffReason,
                            onValueChange = { timeOffReason = it.take(200) },
                            label = { Text("Note / Reason (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Button(
                            onClick = ::submitTimeOff,
                            enabled = !actionBusy,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                        ) {
                            Text(if (timeOffMode == "HOLIDAY") "Add Holiday" else "Schedule Temporary Time Off", fontWeight = FontWeight.Bold)
                        }

                        if (schedule.timeOffs.isNotEmpty()) {
                            HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.6f))
                            Text("Scheduled Holidays & Time Off", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
                            schedule.timeOffs.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${if (item.kind == "HOLIDAY") "[Holiday]" else "[Time Off]"} ${formatIstTimeOffDisplay(item, schedule.timezone)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = BookAmigoBrandColors.PrimaryText,
                                        )
                                        if (!item.reason.isNullOrBlank()) {
                                            Text(item.reason, style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                                        }
                                    }
                                    OutlinedButton(
                                        enabled = !actionBusy,
                                        onClick = {
                                            scope.launch {
                                                actionBusy = true
                                                when (val r = apiClient.deleteAgentTimeOff(item.id)) {
                                                    is ApiResult.Success -> {
                                                        r.data.schedule?.let { applyServerSchedule(it, resetDraft = false) }
                                                        statusBanner = "Schedule entry removed — normal weekly hours resumed."
                                                        statusIsError = false
                                                        onScheduleUpdated()
                                                    }
                                                    is ApiResult.Error -> {
                                                        statusBanner = r.message
                                                        statusIsError = true
                                                    }
                                                }
                                                actionBusy = false
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text("Remove", color = BookAmigoBrandColors.Error, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }

            // Sticky Weekly Save Bar
            Surface(modifier = Modifier.fillMaxWidth(), color = BookAmigoBrandColors.White, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (hasUnsavedWeekChanges) {
                        OutlinedButton(
                            onClick = {
                                weekDrafts = buildInitialWeeklyDrafts(schedule)
                                hasUnsavedWeekChanges = false
                                statusBanner = null
                            },
                            enabled = !savingWeek,
                            modifier = Modifier.weight(0.9f).height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Discard", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Button(
                        onClick = { saveWeeklySchedule() },
                        enabled = !savingWeek,
                        modifier = Modifier.weight(1.6f).height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoBrandColors.PrimaryNavy,
                            contentColor = BookAmigoBrandColors.White,
                        ),
                    ) {
                        if (savingWeek) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Saving Schedule...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp), tint = BookAmigoBrandColors.SecondaryGold)
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasUnsavedWeekChanges) "Save Weekly Schedule" else "Save / Confirm Weekly Hours", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
