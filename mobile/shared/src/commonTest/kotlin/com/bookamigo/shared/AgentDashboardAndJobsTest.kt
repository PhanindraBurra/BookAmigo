package com.bookamigo.shared

import com.bookamigo.shared.model.AgentDashboardAgentDto
import com.bookamigo.shared.model.AgentDashboardCountsDto
import com.bookamigo.shared.model.AgentDashboardEarningsDto
import com.bookamigo.shared.model.AgentDashboardResponse
import com.bookamigo.shared.model.AgentJobRequestCardDto
import com.bookamigo.shared.model.AgentOnlineStatusResponse
import com.bookamigo.shared.model.AgentRequestsResponse
import com.bookamigo.shared.model.ApiEnvelope
import com.bookamigo.shared.platform.NotificationDeepLinkBus
import com.bookamigo.shared.platform.NotificationDeepLinkTarget
import com.bookamigo.shared.ui.screens.AgentJobRequestsTab
import com.bookamigo.shared.ui.screens.agentApprovalBadgeText
import com.bookamigo.shared.ui.screens.bookingStatusBadgeLabel
import com.bookamigo.shared.ui.screens.formatIndianDigits
import com.bookamigo.shared.ui.screens.formatInrFromPaise
import com.bookamigo.shared.ui.screens.formatIsoToIstShort
import com.bookamigo.shared.ui.screens.tabFromKey
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentDashboardAndJobsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun inrFormattingFormatsWholeAndPaiseAmountsCleanly() {
        assertEquals("₹0", formatInrFromPaise(0))
        assertEquals("₹499", formatInrFromPaise(49900))
        assertEquals("₹1,250", formatInrFromPaise(125000))
        assertEquals("₹1,05,400.50", formatInrFromPaise(10540050))
        assertEquals("12,34,567", formatIndianDigits("1234567"))
    }

    @Test
    fun isoUtcConvertsToIstShortDisplayString() {
        val formatted = formatIsoToIstShort("2026-12-22T05:30:00.000Z")
        assertTrue(formatted.contains("22 Dec"))
        assertTrue(formatted.contains("11:00 AM"))

        val rollover = formatIsoToIstShort("2026-12-31T20:00:00.000Z")
        assertTrue(rollover.contains("1 Jan"))
        assertTrue(rollover.contains("1:30 AM"))
    }

    @Test
    fun badgeAndTabMappersMapBackendKeysAccurately() {
        assertEquals("Verified Partner", agentApprovalBadgeText("APPROVED"))
        assertEquals("Verification Pending", agentApprovalBadgeText("PENDING"))
        assertEquals("New Request", bookingStatusBadgeLabel("AWAITING_AGENT"))
        assertEquals("In Progress", bookingStatusBadgeLabel("IN_PROGRESS"))
        assertEquals(AgentJobRequestsTab.NEW, tabFromKey("NEW"))
        assertEquals(AgentJobRequestsTab.ACTIVE, tabFromKey("active"))
        assertEquals(AgentJobRequestsTab.NEW, tabFromKey("UNKNOWN"))
    }

    @Test
    fun dashboardAndRequestsResponsesDeserializeBackendPayloadsCorrectly() {
        val dashboardRaw = """
            {
              "ok": true,
              "data": {
                "agent": {
                  "id": "agent-1",
                  "userId": "user-1",
                  "fullName": "Veera Partner",
                  "firstName": "Veera",
                  "verificationStatus": "APPROVED",
                  "accountStatus": "ACTIVE",
                  "isOnline": true,
                  "coverageRadiusKm": 12,
                  "activeServicesCount": 3
                },
                "earnings": {
                  "todayPaise": 75000,
                  "totalPaidPaise": 150000,
                  "pendingPayoutPaise": 75000,
                  "currency": "INR",
                  "dateLabel": "Today"
                },
                "counts": {
                  "todaysBookings": 2,
                  "newRequests": 1,
                  "acceptedJobs": 1,
                  "activeJobs": 0,
                  "completedJobs": 5,
                  "unreadNotifications": 2
                },
                "latestRequests": [
                  {
                    "bookingId": "bk-101",
                    "offerId": "off-1",
                    "reference": "BK-20261222-101",
                    "categoryName": "Plumbers",
                    "serviceName": "Tap & Pipe Repair",
                    "customerDisplayName": "Priya",
                    "areaSummary": "Rajahmundry",
                    "distanceKm": 3.4,
                    "scheduledAt": "2026-12-22T06:00:00.000Z",
                    "durationMins": 60,
                    "totalAmountPaise": 50000,
                    "estimatedEarningPaise": 42500,
                    "status": "AWAITING_AGENT",
                    "offerStatus": "PENDING"
                  }
                ],
                "realtimeChannel": "agent:agent-1"
              }
            }
        """.trimIndent()

        val decoded = json.decodeFromString<ApiEnvelope<AgentDashboardResponse>>(dashboardRaw)
        assertTrue(decoded.ok)
        val data = decoded.data!!
        assertEquals("Veera", data.agent.firstName)
        assertTrue(data.agent.isOnline)
        assertEquals(75000, data.earnings.todayPaise)
        assertEquals(1, data.counts.newRequests)
        assertEquals(1, data.latestRequests.size)
        assertEquals("BK-20261222-101", data.latestRequests.first().reference)
        assertEquals("agent:agent-1", data.realtimeChannel)

        val requestsRaw = """
            {
              "ok": true,
              "data": {
                "tab": "NEW",
                "requests": [
                  {
                    "bookingId": "bk-101",
                    "reference": "BK-20261222-101",
                    "categoryName": "Plumbers",
                    "serviceName": "Tap & Pipe Repair",
                    "estimatedEarningPaise": 42500
                  }
                ]
              }
            }
        """.trimIndent()
        val reqDecoded = json.decodeFromString<ApiEnvelope<AgentRequestsResponse>>(requestsRaw)
        assertEquals("NEW", reqDecoded.data?.tab)
        assertEquals(1, reqDecoded.data?.requests?.size)

        val onlineRes = json.decodeFromString<ApiEnvelope<AgentOnlineStatusResponse>>(
            """{"ok":true,"data":{"isOnline":false,"availabilityUpdatedAt":"2026-12-22T08:00:00.000Z"}}"""
        )
        assertFalse(onlineRes.data!!.isOnline)
    }

    @Test
    fun notificationDeepLinkBusPublishesAndClearsTarget() {
        NotificationDeepLinkBus.clear()
        assertNull(NotificationDeepLinkBus.pendingTarget.value)

        val target = NotificationDeepLinkTarget(
            openScreen = "AGENT_JOB_REQUESTS",
            bookingId = "bk-999",
            offerId = "off-1",
        )
        NotificationDeepLinkBus.publish(target)
        assertEquals(target, NotificationDeepLinkBus.pendingTarget.value)

        NotificationDeepLinkBus.clear()
        assertNull(NotificationDeepLinkBus.pendingTarget.value)
    }
}
