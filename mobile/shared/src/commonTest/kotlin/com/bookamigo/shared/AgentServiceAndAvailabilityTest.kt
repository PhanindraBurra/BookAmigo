package com.bookamigo.shared

import com.bookamigo.shared.model.AgentScheduleDto
import com.bookamigo.shared.model.AgentTimeOffDto
import com.bookamigo.shared.model.CatalogCategoryWithServicesDto
import com.bookamigo.shared.model.CatalogServiceDto
import com.bookamigo.shared.model.ScheduleBreakDto
import com.bookamigo.shared.model.WeeklyHourDto
import com.bookamigo.shared.ui.screens.WeeklyHourDraft
import com.bookamigo.shared.ui.screens.buildInitialWeeklyDrafts
import com.bookamigo.shared.ui.screens.computeServiceSettingsSummary
import com.bookamigo.shared.ui.screens.formatIstTimeOffDisplay
import com.bookamigo.shared.ui.screens.formatTime12hLabel
import com.bookamigo.shared.ui.screens.istWeekdayFromIsoDate
import com.bookamigo.shared.ui.screens.parseScheduleHhmmMinutes
import com.bookamigo.shared.ui.screens.validateAgentServiceConfiguration
import com.bookamigo.shared.ui.screens.validateNewBreakDraft
import com.bookamigo.shared.ui.screens.validateWeeklyScheduleDraft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentServiceAndAvailabilityTest {

    @Test
    fun `service settings summary distinguishes active vs inactive offerings without inventing data`() {
        val cats = listOf(
            CatalogCategoryWithServicesDto(
                id = "c1",
                name = "House Cleaning",
                slug = "house-cleaning",
                services = listOf(CatalogServiceDto(id = "s1", categoryId = "c1", name = "Deep Clean", slug = "deep-clean", basePrice = 49900)),
            ),
            CatalogCategoryWithServicesDto(
                id = "c2",
                name = "Laundry",
                slug = "laundry",
                services = listOf(CatalogServiceDto(id = "s2", categoryId = "c2", name = "Ironing", slug = "ironing", basePrice = 29900)),
            ),
        )
        val summary = computeServiceSettingsSummary(
            categories = cats,
            selectedServiceIds = setOf("s1", "s2"),
            activeMap = mapOf("s1" to true, "s2" to false),
            radiusInput = "25",
            defaultRateInput = "550",
            fallbackRadius = 10,
            fallbackRate = 400,
        )
        assertEquals(1, summary.activeCategoriesCount)
        assertEquals(1, summary.activeServicesCount)
        assertEquals(2, summary.configuredServicesCount)
        assertEquals(25, summary.radiusKm)
        assertEquals(550, summary.defaultRateInr)
    }

    @Test
    fun `weekly schedule validation rejects reverse shift and orphaned breaks`() {
        val reverseShift = listOf(WeeklyHourDraft(dayOfWeek = 1, startTime = "18:00", endTime = "09:00", isClosed = false))
        assertNotNull(validateWeeklyScheduleDraft(reverseShift, emptyList()))

        val closedWithBreak = listOf(WeeklyHourDraft(dayOfWeek = 2, startTime = "09:00", endTime = "18:00", isClosed = true))
        val tuesdayBreak = listOf(ScheduleBreakDto(id = "b1", dayOfWeek = 2, startTime = "13:00", endTime = "14:00"))
        assertNotNull(validateWeeklyScheduleDraft(closedWithBreak, tuesdayBreak))

        val validShift = listOf(WeeklyHourDraft(dayOfWeek = 1, startTime = "09:00", endTime = "18:00", isClosed = false))
        val lunchBreak = listOf(ScheduleBreakDto(id = "b2", dayOfWeek = 1, startTime = "13:00", endTime = "14:00"))
        assertNull(validateWeeklyScheduleDraft(validShift, lunchBreak))
    }

    @Test
    fun `break validation enforces working bounds and prevents overlaps`() {
        val mondayShift = WeeklyHourDraft(dayOfWeek = 1, startTime = "09:00", endTime = "18:00", isClosed = false)
        val existing = listOf(ScheduleBreakDto(id = "b1", dayOfWeek = 1, startTime = "13:00", endTime = "14:00"))

        assertNotNull(validateNewBreakDraft(1, "08:00", "08:30", mondayShift, existing))
        assertNotNull(validateNewBreakDraft(1, "13:30", "14:30", mondayShift, existing))
        assertNull(validateNewBreakDraft(1, "16:00", "16:30", mondayShift, existing))
    }

    @Test
    fun `timezone formatting preserves Asia Kolkata IST dates and initial schedule hydration`() {
        assertEquals(540, parseScheduleHhmmMinutes("09:00"))
        assertEquals("6:00 PM", formatTime12hLabel("18:00"))

        val holiday = AgentTimeOffDto(
            id = "t1",
            startAt = "2026-12-24T18:30:00Z", // 2026-12-25 00:00 IST
            endAt = "2026-12-25T18:29:59Z",   // 2026-12-25 23:59 IST
            kind = "HOLIDAY",
            reason = "Holiday",
        )
        assertEquals("2026-12-25", formatIstTimeOffDisplay(holiday, "Asia/Kolkata"))

        val hydrated = buildInitialWeeklyDrafts(
            AgentScheduleDto(
                id = "a1",
                weeklyHours = listOf(WeeklyHourDto(dayOfWeek = 3, startTime = "10:00", endTime = "19:00", isClosed = false)),
            ),
        )
        assertEquals("10:00", hydrated[3]?.startTime)
        assertTrue(hydrated[4]?.isClosed == true)
    }

    @Test
    fun `optional hourly rate configuration passes when blank and istWeekdayFromIsoDate matches calendar`() {
        val noRateErrors = validateAgentServiceConfiguration(
            selectedServiceIds = setOf("svc_el_fan_reg"),
            perServiceRatesInr = emptyMap(),
            defaultRateInrInput = "",
            radiusKmInput = "10",
            minRadiusKm = 1,
            maxRadiusKm = 200,
        )
        assertTrue(noRateErrors.isEmpty())

        val zeroRateErrors = validateAgentServiceConfiguration(
            selectedServiceIds = setOf("svc_el_fan_reg"),
            perServiceRatesInr = emptyMap(),
            defaultRateInrInput = "0",
            radiusKmInput = "10",
            minRadiusKm = 1,
            maxRadiusKm = 200,
        )
        assertTrue(zeroRateErrors.containsKey("defaultRate"))

        assertEquals(1, istWeekdayFromIsoDate("2026-12-28")) // Monday
        assertEquals(2, istWeekdayFromIsoDate("2026-12-29")) // Tuesday
        assertEquals(0, istWeekdayFromIsoDate("2026-12-27")) // Sunday
        assertEquals(5, istWeekdayFromIsoDate("2027-01-01")) // Friday
    }
}
