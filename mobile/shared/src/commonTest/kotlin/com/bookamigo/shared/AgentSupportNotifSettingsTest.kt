package com.bookamigo.shared

import com.bookamigo.shared.model.NotificationDto
import com.bookamigo.shared.ui.screens.AGENT_NOTIFICATION_FILTERS
import com.bookamigo.shared.ui.screens.agentSettingsStringsFor
import com.bookamigo.shared.ui.screens.paymentSupportStatusLabel
import com.bookamigo.shared.ui.screens.resolveNotificationRouteTarget
import com.bookamigo.shared.ui.screens.validateAgentSettingsProfileInput
import com.bookamigo.shared.ui.screens.validatePaymentSupportInput
import com.bookamigo.shared.ui.screens.whatsappEscalationNote
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentSupportNotifSettingsTest {

    @Test
    fun `screen 21 payment support validator blocks missing fields and sensitive card or pin strings`() {
        assertNotNull(validatePaymentSupportInput(null, "Pending payment", "Waiting since yesterday"))
        assertNotNull(validatePaymentSupportInput("PENDING_PAYMENT", "", "Waiting since yesterday"))
        assertNotNull(validatePaymentSupportInput("PENDING_PAYMENT", "Payout delayed", "short"))
        assertNotNull(
            validatePaymentSupportInput(
                "FAILED_TRANSACTION",
                "Failed card",
                "My card 4111 2222 3333 4444 failed and cvv 123 was rejected",
            )
        )
        assertNull(
            validatePaymentSupportInput(
                "AGENT_EARNINGS_QUERY",
                "Booking #BA-123456 settlement question",
                "Completed job on Dec 18 shows pending manager review.",
                paymentReference = "pay_Pxyz1234",
            )
        )
        assertEquals("In Review", paymentSupportStatusLabel("IN_REVIEW"))
        assertTrue(whatsappEscalationNote("NOT_CONFIGURED").contains("Admin Panel"))
    }

    @Test
    fun `screen 22 notification center filters and deep link routes resolve safely`() {
        assertEquals(8, AGENT_NOTIFICATION_FILTERS.size)
        val chatItem = NotificationDto(
            id = "n1",
            title = "New customer message",
            body = "Please arrive at gate 2",
            category = "CHAT",
            bookingId = "bk-99",
        )
        assertEquals("BOOKING_CHAT" to "bk-99", resolveNotificationRouteTarget(chatItem))

        val supportItem = NotificationDto(
            id = "n2",
            title = "Support Case SUP-123456 Updated",
            body = "Marked in review",
            category = "PAYMENT",
        )
        assertEquals("AGENT_PAYMENT_SUPPORT" to null, resolveNotificationRouteTarget(supportItem))

        val rewardItem = NotificationDto(
            id = "n3",
            title = "Milestone Unlocked",
            body = "+100 points",
            category = "REWARDS",
            deepLinkScreen = "AGENT_REWARDS",
        )
        assertEquals("AGENT_REWARDS" to null, resolveNotificationRouteTarget(rewardItem))
    }

    @Test
    fun `screen 23 profile settings validator and bilingual strings work cleanly`() {
        assertNotNull(validateAgentSettingsProfileInput("", "Experienced electrician", listOf("English")))
        assertNotNull(validateAgentSettingsProfileInput("Veera Partner", "", listOf("English")))
        assertNotNull(validateAgentSettingsProfileInput("Veera Partner", "Experienced electrician", emptyList()))
        assertNull(validateAgentSettingsProfileInput("Veera Partner", "Experienced electrician", listOf("English", "Telugu")))

        val en = agentSettingsStringsFor("en")
        val te = agentSettingsStringsFor("te")
        assertEquals("Profile & Settings", en.screenTitle)
        assertEquals("ప్రొఫైల్ & సెట్టింగ్స్", te.screenTitle)
    }
}
