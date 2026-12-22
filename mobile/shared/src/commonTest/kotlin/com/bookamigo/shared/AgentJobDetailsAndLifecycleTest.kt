package com.bookamigo.shared

import com.bookamigo.shared.model.AgentJobDetailResponse
import com.bookamigo.shared.model.ApiEnvelope
import com.bookamigo.shared.ui.screens.mapDecisionErrorMessage
import com.bookamigo.shared.ui.screens.primaryActionForBookingStatus
import com.bookamigo.shared.ui.screens.stageIndexForBookingStatus
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentJobDetailsAndLifecycleTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun stageIndexMapsAllLifecycleStatesAccurately() {
        assertEquals(0, stageIndexForBookingStatus("ACCEPTED"))
        assertEquals(0, stageIndexForBookingStatus("ASSIGNED"))
        assertEquals(1, stageIndexForBookingStatus("ON_THE_WAY"))
        assertEquals(2, stageIndexForBookingStatus("ARRIVED"))
        assertEquals(3, stageIndexForBookingStatus("IN_PROGRESS"))
        assertEquals(4, stageIndexForBookingStatus("COMPLETED"))
        assertEquals(-1, stageIndexForBookingStatus("CANCELLED"))
    }

    @Test
    fun primaryActionEnforcesExactOrderAndOwnership() {
        assertNull(primaryActionForBookingStatus("ACCEPTED", assignedToMe = false))
        assertEquals("ON_THE_WAY", primaryActionForBookingStatus("ACCEPTED", true)?.nextStatus)
        assertEquals("ARRIVED", primaryActionForBookingStatus("ON_THE_WAY", true)?.nextStatus)
        assertEquals("IN_PROGRESS", primaryActionForBookingStatus("ARRIVED", true)?.nextStatus)
        assertEquals("COMPLETED", primaryActionForBookingStatus("IN_PROGRESS", true)?.nextStatus)
        assertNull(primaryActionForBookingStatus("COMPLETED", true))
        assertNull(primaryActionForBookingStatus("CANCELLED", true))
    }

    @Test
    fun decisionErrorMapperSurfacesClearConflictAndExpiryMessages() {
        assertTrue(mapDecisionErrorMessage("CONFLICT", "This offer has expired").contains("expired", ignoreCase = true))
        assertTrue(mapDecisionErrorMessage("CONFLICT", "Booking cancelled by customer").contains("cancelled", ignoreCase = true))
        assertTrue(mapDecisionErrorMessage("HTTP_409", "This job is no longer available").contains("claimed", ignoreCase = true))
        assertTrue(mapDecisionErrorMessage("CONFLICT", "SLOT_UNAVAILABLE").contains("overlapping", ignoreCase = true))
    }

    @Test
    fun deserializesAgentJobDetailPayloadWithTimelineAndPaymentStatus() {
        val raw = """
            {
              "ok": true,
              "data": {
                "job": {
                  "bookingId": "bk-200",
                  "offerId": "off-200",
                  "reference": "BA-K200",
                  "categoryName": "House Cleaning",
                  "serviceName": "Complete Home Cleaning",
                  "serviceDescription": "Full home deep clean",
                  "customerDisplayName": "Ramesh",
                  "areaSummary": "Danavaipeta, Rajahmundry, 533103",
                  "latitude": 17.0005,
                  "longitude": 81.8040,
                  "scheduledAt": "2026-12-22T05:30:00.000Z",
                  "durationMins": 60,
                  "totalAmountPaise": 149900,
                  "serviceRatePaise": 149900,
                  "estimatedEarningPaise": 149900,
                  "paymentStatus": "NOT_STARTED",
                  "status": "ON_THE_WAY",
                  "assignedToMe": true,
                  "canAccept": false,
                  "canDecline": false,
                  "canStartLifecycle": true,
                  "nextAllowedTransition": "ARRIVED",
                  "timeline": [
                    { "id": "ev-1", "status": "AWAITING_AGENT", "note": "Dispatched", "createdAt": "2026-12-22T05:00:00.000Z" },
                    { "id": "ev-2", "status": "ACCEPTED", "note": "Accepted", "createdAt": "2026-12-22T05:05:00.000Z" }
                  ]
                }
              }
            }
        """.trimIndent()

        val parsed = json.decodeFromString<ApiEnvelope<AgentJobDetailResponse>>(raw)
        assertTrue(parsed.ok)
        val job = parsed.data?.job
        assertNotNull(job)
        assertEquals("ON_THE_WAY", job.status)
        assertEquals("ARRIVED", job.nextAllowedTransition)
        assertEquals(2, job.timeline.size)
        assertEquals(149900, job.estimatedEarningPaise)
    }
}
