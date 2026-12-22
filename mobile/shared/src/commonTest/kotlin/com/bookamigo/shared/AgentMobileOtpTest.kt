package com.bookamigo.shared

import com.bookamigo.shared.model.AgentVerificationStatusResponse
import com.bookamigo.shared.model.ApiEnvelope
import com.bookamigo.shared.ui.screens.MobileOtpState
import com.bookamigo.shared.ui.screens.isExpiredFirebaseMessage
import com.bookamigo.shared.ui.screens.maskPhoneForDisplay
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentMobileOtpTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun masksPhoneNumberWhilePreservingCountryAndLast4() {
        val masked = maskPhoneForDisplay("+919876543210")
        assertTrue(masked.startsWith("+91"))
        assertTrue(masked.endsWith("3210"))
        assertFalse(masked.contains("987654"))
    }

    @Test
    fun detectsExpiredFirebaseMessagesAndModelsAllStates() {
        assertTrue(isExpiredFirebaseMessage("The sms code has expired. Please re-send the verification code."))
        assertFalse(isExpiredFirebaseMessage("Invalid verification code entered."))
        assertEquals(7, MobileOtpState.entries.size)
    }

    @Test
    fun parsesAuthoritativeAgentVerificationStatusResponse() {
        val raw = """{"ok":true,"data":{"agentId":"ag-1","mobileVerified":true,"emailVerified":false,"registrationStatus":"identity_verification_pending","verificationStatus":"PENDING","nextAllowedAction":"AWAIT_ADMIN_VERIFICATION"}}"""
        val parsed = json.decodeFromString<ApiEnvelope<AgentVerificationStatusResponse>>(raw)
        assertTrue(parsed.ok)
        assertEquals("ag-1", parsed.data?.agentId)
        assertTrue(parsed.data?.mobileVerified == true)
        assertFalse(parsed.data?.emailVerified ?: true)
        assertEquals("PENDING", parsed.data?.verificationStatus)
        assertNull(parsed.data?.token)
    }
}
