package com.bookamigo.shared

import com.bookamigo.shared.auth.AgentAuthConfig
import com.bookamigo.shared.auth.AgentAuthMethod
import com.bookamigo.shared.auth.AgentAuthRequest
import com.bookamigo.shared.auth.AgentAuthValidator
import com.bookamigo.shared.auth.AgentLoginSubmissionResult
import com.bookamigo.shared.auth.PendingAgentAuthGateway
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentAuthGatewayTest {
    private val defaultIndia = AgentAuthConfig.defaultCountryCode

    @Test
    fun defaultsCountryCodeToIndiaPlus91AndSupportsOtherCodes() {
        assertEquals("+91", defaultIndia.code)
        assertTrue(AgentAuthConfig.supportedCountryCodes.size > 1)
    }

    @Test
    fun sanitizesNonDigitsAndCapsLength() {
        assertEquals("9876543210", AgentAuthValidator.sanitizePhoneDigits("98765-43210 ext 9", 10))
        assertEquals("9876543210", AgentAuthValidator.sanitizePhoneDigits("abc98765xyz4321099", 10))
    }

    @Test
    fun validatesMobileNumbers() {
        assertNotNull(AgentAuthValidator.validateMobileNumber(defaultIndia, ""))
        assertNotNull(AgentAuthValidator.validateMobileNumber(defaultIndia, "98765"))
        assertNotNull(AgentAuthValidator.validateMobileNumber(defaultIndia, "1234567890"))
        assertNull(AgentAuthValidator.validateMobileNumber(defaultIndia, "9876543210"))
    }

    @Test
    fun validatesEmailAddresses() {
        assertNotNull(AgentAuthValidator.validateEmailAddress(""))
        assertNotNull(AgentAuthValidator.validateEmailAddress("not-an-email"))
        assertNotNull(AgentAuthValidator.validateEmailAddress("agent@invalid"))
        assertNull(AgentAuthValidator.validateEmailAddress("agent.pro@bookamigo.in"))
    }

    @Test
    fun validatesStrongPasswordAndConfirmation() {
        assertNotNull(AgentAuthValidator.validateStrongPassword("short"))
        assertNotNull(AgentAuthValidator.validateStrongPassword("alllowercase1!"))
        assertNotNull(AgentAuthValidator.validateStrongPassword("NoSpecial123"))
        assertNotNull(AgentAuthValidator.validateStrongPassword("NoDigits!abc"))
        assertNull(AgentAuthValidator.validateStrongPassword("Strong@123"))
        assertNotNull(AgentAuthValidator.validateConfirmPassword("Strong@123", "Mismatch@1"))
        assertNull(AgentAuthValidator.validateConfirmPassword("Strong@123", "Strong@123"))
    }

    @Test
    fun pendingGatewayReturnsIntegrationPendingWithoutFakeOtpSuccess() = runBlocking {
        val gateway = PendingAgentAuthGateway()
        val mobileRes = gateway.requestAgentSignIn(
            AgentAuthRequest.MobileOtpStart("+91", "9876543210", "+919876543210"),
        )
        assertTrue(mobileRes is AgentLoginSubmissionResult.IntegrationPending)
        assertEquals(AgentAuthMethod.MOBILE, mobileRes.method)
        assertTrue(mobileRes.message.contains("Firebase SMS OTP", ignoreCase = true))

        val emailRes = gateway.requestAgentSignIn(
            AgentAuthRequest.EmailOtpStart("agent@bookamigo.in"),
        )
        assertTrue(emailRes is AgentLoginSubmissionResult.IntegrationPending)
        assertEquals(AgentAuthMethod.EMAIL, emailRes.method)
        assertTrue(emailRes.message.contains("Mobile Number", ignoreCase = true))
    }
}
