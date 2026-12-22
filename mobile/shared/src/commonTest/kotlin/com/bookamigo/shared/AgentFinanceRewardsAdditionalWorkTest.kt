package com.bookamigo.shared

import com.bookamigo.shared.ui.screens.additionalWorkPaymentLabel
import com.bookamigo.shared.ui.screens.additionalWorkStatusLabel
import com.bookamigo.shared.ui.screens.payoutStatusDisplay
import com.bookamigo.shared.ui.screens.rewardProgramStatusLabel
import com.bookamigo.shared.ui.screens.validateAdditionalWorkProposalInput
import com.bookamigo.shared.ui.screens.validateBankPayoutInputs
import com.bookamigo.shared.ui.screens.validateCustomDateRange
import com.bookamigo.shared.ui.screens.validateUpiIdInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AgentFinanceRewardsAdditionalWorkTest {

    @Test
    fun `screen 18 custom date range, bank, and upi validation enforce strict rules`() {
        assertNull(validateCustomDateRange("2026-12-01", "2026-12-19"))
        assertNotNull(validateCustomDateRange("2026-12-19", "2026-12-01"))
        assertNotNull(validateCustomDateRange("12-01-2026", "2026-12-19"))

        assertNull(validateUpiIdInput("veera.partner@okaxis"))
        assertNotNull(validateUpiIdInput("invalid-upi"))

        assertNull(validateBankPayoutInputs("Veera Partner", "SBI", "123456789012", "SBIN0001234"))
        assertNotNull(validateBankPayoutInputs("Veera", "SBI", "1234", "SBIN0001234"))
        assertNotNull(validateBankPayoutInputs("Veera", "SBI", "123456789012", "BADIFSC"))

        assertEquals("Credited to Bank", payoutStatusDisplay("PAID"))
        assertEquals("Failed", payoutStatusDisplay("FAILED"))
    }

    @Test
    fun `screen 19 reward program statuses map cleanly`() {
        assertEquals("Active", rewardProgramStatusLabel("ACTIVE"))
        assertEquals("Completed", rewardProgramStatusLabel("COMPLETED"))
        assertEquals("Unavailable", rewardProgramStatusLabel("UNAVAILABLE"))
    }

    @Test
    fun `screen 20 additional work proposal validator enforces booking, description, reason, positive price, and duration`() {
        assertNotNull(validateAdditionalWorkProposalInput(null, "Extra Valve", "Replace valve", "Leaking", "350", "30"))
        assertNotNull(validateAdditionalWorkProposalInput("b1", "Extra Valve", "", "Leaking", "350", "30"))
        assertNotNull(validateAdditionalWorkProposalInput("b1", "Extra Valve", "Replace valve", "", "350", "30"))
        assertNotNull(validateAdditionalWorkProposalInput("b1", "Extra Valve", "Replace valve", "Leaking", "0", "30"))
        assertNotNull(validateAdditionalWorkProposalInput("b1", "Extra Valve", "Replace valve", "Leaking", "350", "10"))
        assertNull(validateAdditionalWorkProposalInput("b1", "Extra Valve", "Replace valve", "Leaking", "350", "45"))

        assertEquals("Awaiting Customer Approval", additionalWorkStatusLabel("AWAITING_CUSTOMER_APPROVAL"))
        assertEquals("Customer Approved", additionalWorkStatusLabel("APPROVED"))
        assertEquals("Additional Payment Pending", additionalWorkPaymentLabel("PENDING"))
    }
}
