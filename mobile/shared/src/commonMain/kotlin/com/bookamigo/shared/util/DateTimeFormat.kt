package com.bookamigo.shared.util

private val MONTH_ABBR = arrayOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)

private fun isLeapYear(year: Int): Boolean =
    (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

private fun daysInMonth(year: Int, month1Based: Int): Int = when (month1Based) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    2 -> if (isLeapYear(year)) 29 else 28
    else -> 30
}

private data class DateTimeParts(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
)

private fun parseIsoToIst(iso: String): DateTimeParts? {
    val trimmed = iso.trim()
    if (trimmed.length < 16) return null
    val match = Regex("""^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})(?::\d{2}(?:\.\d+)?)?(Z|[+-]\d{2}:\d{2})?$""")
        .matchEntire(trimmed) ?: return null

    var year = match.groupValues[1].toIntOrNull() ?: return null
    var month = match.groupValues[2].toIntOrNull() ?: return null
    var day = match.groupValues[3].toIntOrNull() ?: return null
    var hour = match.groupValues[4].toIntOrNull() ?: return null
    var minute = match.groupValues[5].toIntOrNull() ?: return null
    val tz = match.groupValues[6]

    // Convert from source offset to UTC minutes, then add +05:30 (330 mins) for IST.
    val sourceOffsetMins = when {
        tz.isEmpty() || tz == "Z" -> 0
        else -> {
            val sign = if (tz[0] == '-') -1 else 1
            val oh = tz.substring(1, 3).toIntOrNull() ?: 0
            val om = tz.substring(4, 6).toIntOrNull() ?: 0
            sign * (oh * 60 + om)
        }
    }
    var totalMins = hour * 60 + minute - sourceOffsetMins + 330
    while (totalMins >= 1440) {
        totalMins -= 1440
        day += 1
        if (day > daysInMonth(year, month)) {
            day = 1
            month += 1
            if (month > 12) {
                month = 1
                year += 1
            }
        }
    }
    while (totalMins < 0) {
        totalMins += 1440
        day -= 1
        if (day < 1) {
            month -= 1
            if (month < 1) {
                month = 12
                year -= 1
            }
            day = daysInMonth(year, month)
        }
    }
    hour = totalMins / 60
    minute = totalMins % 60
    return DateTimeParts(year, month, day, hour, minute)
}

private fun format12Hour(hour24: Int, minute: Int): String {
    val suffix = if (hour24 >= 12) "PM" else "AM"
    val h12 = ((hour24 + 11) % 12) + 1
    return "${h12.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')} $suffix"
}

/** Converts an ISO-8601 timestamp (e.g. `2026-12-20T03:30:00.000Z`) to `09:00 AM`. */
fun formatIstTime(iso: String): String {
    val parts = parseIsoToIst(iso) ?: return iso.substringAfter("T", iso).take(5)
    return format12Hour(parts.hour, parts.minute)
}

/** Converts an ISO-8601 timestamp to `Dec 20, 09:00 AM IST`. */
fun formatIstDateTime(iso: String, includeZone: Boolean = true): String {
    val parts = parseIsoToIst(iso) ?: return iso.take(16).replace("T", " ")
    val monthName = MONTH_ABBR.getOrElse(parts.month - 1) { "Jan" }
    val zone = if (includeZone) " IST" else ""
    return "$monthName ${parts.day}, ${format12Hour(parts.hour, parts.minute)}$zone"
}

/** Formats duration in minutes cleanly (e.g. `60` -> `1 hr`, `120` -> `2 hrs`, `90` -> `1 hr 30 mins`). */
fun formatDurationLabel(durationMins: Int): String {
    if (durationMins < 60) return "$durationMins mins"
    val hrs = durationMins / 60
    val rem = durationMins % 60
    val hrWord = if (hrs == 1) "hr" else "hrs"
    return if (rem == 0) "$hrs $hrWord" else "$hrs $hrWord $rem mins"
}
