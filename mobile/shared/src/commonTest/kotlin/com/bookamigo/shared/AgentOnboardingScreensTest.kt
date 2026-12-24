package com.bookamigo.shared

import com.bookamigo.shared.model.AcceptAgentLegalRequest
import com.bookamigo.shared.model.AgentLegalDocumentsResponse
import com.bookamigo.shared.model.AgentOnboardingStateDto
import com.bookamigo.shared.model.ApiEnvelope
import com.bookamigo.shared.model.LegalAcceptanceRecordDto
import com.bookamigo.shared.model.LegalDocumentContentDto
import com.bookamigo.shared.ui.Screen
import com.bookamigo.shared.ui.resolveAgentPostAuthScreen
import com.bookamigo.shared.ui.screens.calculateProfileCompletion
import com.bookamigo.shared.ui.screens.isLegalAcceptanceCheckboxEnabled
import com.bookamigo.shared.ui.screens.validateAgentServiceConfiguration
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgentOnboardingScreensTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun legalCheckboxStaysDisabledUntilBothDocumentsScrolledOrAlreadyAccepted() {
        val docs = AgentLegalDocumentsResponse(
            terms = LegalDocumentContentDto("TERMS", "2027-01-01", "Service Provider Terms & Conditions", "2027-01-01", listOf("Clause 1")),
            privacy = LegalDocumentContentDto("PRIVACY", "2027-01-01", "Privacy Policy", "2027-01-01", listOf("Clause 1")),
            acceptance = LegalAcceptanceRecordDto(accepted = false),
        )
        assertFalse(isLegalAcceptanceCheckboxEnabled(null, true, true))
        assertFalse(isLegalAcceptanceCheckboxEnabled(docs, false, false))
        assertFalse(isLegalAcceptanceCheckboxEnabled(docs, true, false))
        assertFalse(isLegalAcceptanceCheckboxEnabled(docs, false, true))
        assertTrue(isLegalAcceptanceCheckboxEnabled(docs, true, true))

        val emptyPrivacyDocs = docs.copy(
            privacy = docs.privacy.copy(paragraphs = emptyList()),
        )
        assertFalse(isLegalAcceptanceCheckboxEnabled(emptyPrivacyDocs, true, true))
    }

    @Test
    fun profileCompletionComputesAccuratePercentageFromRequiredFields() {
        val incomplete = calculateProfileCompletion(
            fullName = "Veera",
            hasProfilePhoto = false,
            bio = "Experienced cleaner",
            selectedExperienceId = "3_TO_5",
            selectedLanguages = setOf("English", "Telugu"),
        )
        assertEquals(80, incomplete.percent)
        assertEquals("INCOMPLETE", incomplete.status)
        assertEquals(listOf("profilePhoto"), incomplete.missingFields)

        val complete = calculateProfileCompletion(
            fullName = "Veera",
            hasProfilePhoto = true,
            bio = "Experienced cleaner",
            selectedExperienceId = "3_TO_5",
            selectedLanguages = setOf("English", "Telugu"),
        )
        assertEquals(100, complete.percent)
        assertEquals("COMPLETE", complete.status)
        assertTrue(complete.missingFields.isEmpty())
    }

    @Test
    fun serviceConfigValidationRejectsMissingCategoriesZeroRatesAndBadRadius() {
        val bad = validateAgentServiceConfiguration(
            selectedServiceIds = emptySet(),
            perServiceRatesInr = emptyMap(),
            defaultRateInrInput = "0",
            radiusKmInput = "0",
            minRadiusKm = 1,
            maxRadiusKm = 200,
        )
        assertTrue("services" in bad)
        assertTrue("defaultRate" in bad)
        assertTrue("radius" in bad)

        val ok = validateAgentServiceConfiguration(
            selectedServiceIds = setOf("svc-1"),
            perServiceRatesInr = mapOf("svc-1" to "499"),
            defaultRateInrInput = "499",
            radiusKmInput = "15",
            minRadiusKm = 1,
            maxRadiusKm = 200,
        )
        assertTrue(ok.isEmpty())
    }

    @Test
    fun serverDrivenOnboardingRouterMatchesAuthoritativeBackendStages() {
        assertEquals(
            Screen.AgentLegalAcceptance,
            resolveAgentPostAuthScreen(AgentOnboardingStateDto(currentStage = "LEGAL_ACCEPTANCE")),
        )
        assertEquals(
            Screen.AgentProfileOnboarding,
            resolveAgentPostAuthScreen(AgentOnboardingStateDto(currentStage = "PROFILE_COMPLETION")),
        )
        assertEquals(
            Screen.AgentServiceConfig,
            resolveAgentPostAuthScreen(AgentOnboardingStateDto(currentStage = "SERVICE_CONFIGURATION")),
        )
        assertEquals(
            Screen.AgentVerificationPending("PENDING"),
            resolveAgentPostAuthScreen(
                AgentOnboardingStateDto(
                    currentStage = "DASHBOARD",
                    verificationStatus = "APPROVED",
                    canAccessDashboard = false,
                ),
            ),
        )
        assertEquals(
            Screen.AgentDashboard,
            resolveAgentPostAuthScreen(
                AgentOnboardingStateDto(
                    currentStage = "DASHBOARD",
                    verificationStatus = "APPROVED",
                    canAccessDashboard = true,
                ),
            ),
        )
    }

    @Test
    fun deserializesOnboardingStatusEnvelope() {
        val raw = """{"ok":true,"data":{"userId":"u1","agentId":"a1","role":"AGENT","mobileVerified":true,"emailVerified":false,"legalAccepted":true,"profileCompleted":false,"servicesConfigured":false,"activeServicesCount":1,"verificationStatus":"PENDING","currentStage":"PROFILE_COMPLETION","canAccessDashboard":false}}"""
        val parsed = json.decodeFromString<ApiEnvelope<AgentOnboardingStateDto>>(raw)
        assertTrue(parsed.ok)
        assertEquals("PROFILE_COMPLETION", parsed.data?.currentStage)
        assertFalse(parsed.data?.canAccessDashboard ?: true)
    }

    @Test
    fun legalAcceptanceRequestEncodesDefaultBooleanFields() {
        val strictClientJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
            explicitNulls = false
        }
        val encoded = strictClientJson.encodeToString(
            AcceptAgentLegalRequest(termsVersion = "2027-01-01", privacyVersion = "2027-01-01"),
        )
        assertTrue(encoded.contains("\"accepted\":true"))
        assertTrue(encoded.contains("\"termsVersion\":\"2027-01-01\""))
    }
}
