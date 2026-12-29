package com.bookamigo.shared

import com.bookamigo.shared.auth.AgentRegistrationConfig
import com.bookamigo.shared.auth.AgentRegistrationFormState
import com.bookamigo.shared.auth.AgentRegistrationStep
import com.bookamigo.shared.auth.AgentRegistrationSubmission
import com.bookamigo.shared.auth.AgentRegistrationSubmitResult
import com.bookamigo.shared.auth.AgentRegistrationValidator
import com.bookamigo.shared.auth.AgentDraftSaveResult
import com.bookamigo.shared.auth.AgentWorkTypeOption
import com.bookamigo.shared.auth.ApiAgentRegistrationGateway
import com.bookamigo.shared.auth.BookAmigoCategoryCatalog
import com.bookamigo.shared.auth.ContactVerificationStatus
import com.bookamigo.shared.auth.RegistrationAttachment
import com.bookamigo.shared.model.ServiceCategoryDto
import com.bookamigo.shared.platform.SelectedFile
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentRegistrationContractTest {
    private val config = AgentRegistrationConfig()
    private val nowMillis = 1_800_000_000_000L

    private fun validImageFile(name: String = "photo.jpg") = SelectedFile(
        fileName = name,
        mimeType = "image/jpeg",
        bytes = ByteArray(1024) { 1 },
    )

    private fun validState(): AgentRegistrationFormState = AgentRegistrationFormState(
        fullName = "  Ravi Kumar  ",
        profilePhoto = RegistrationAttachment(validImageFile("profile.jpg")),
        dateOfBirthUtcMillis = 900_000_000_000L,
        dateOfBirthDisplay = "10 Jul 1998",
        mobileDigits = "9876543210",
        email = "Ravi.Pro@BookAmigo.in",
        password = "Strong@123",
        confirmPassword = "Strong@123",
        bio = "Experienced residential electrician and appliance technician.",
        selectedExperienceId = "3_TO_5",
        selectedLanguages = setOf("English", "Telugu"),
        selectedWorkType = AgentWorkTypeOption.SERVICE_TO_SERVICE,
        selectedCategorySlugs = setOf("electricians", "plumbers"),
        defaultHourlyRateInput = "450",
        serviceRadiusKmInput = "15",
        aadhaarDocument = RegistrationAttachment(SelectedFile("aadhaar_1234.pdf", "application/pdf", ByteArray(2048) { 2 })),
        termsAccepted = true,
        privacyAccepted = true,
    )

    @Test
    fun catalogHasAll18ExactCategoriesAndMergesBackendIds() {
        assertEquals(18, BookAmigoCategoryCatalog.defaultCategories.size)
        val merged = BookAmigoCategoryCatalog.mergeWithBackend(
            listOf(ServiceCategoryDto(id = "real-elec-id", name = "Electricians", slug = "electricians", icon = "electrical")),
        )
        assertEquals(18, merged.size)
        val elec = merged.first { it.slug == "electricians" }
        assertEquals("real-elec-id", elec.id)
        assertTrue(elec.isActiveInMarketplace)
    }

    @Test
    fun validatorAcceptsCompleteValidStateAndRejectsMissingOrInvalidInputs() {
        val okErrors = AgentRegistrationValidator.validateAll(validState(), config, nowMillis)
        assertFalse(okErrors.hasAny)

        val badState = validState().copy(
            fullName = "   ",
            dateOfBirthUtcMillis = nowMillis + 86_400_000L,
            defaultHourlyRateInput = "0",
            serviceRadiusKmInput = "0",
            selectedCategorySlugs = emptySet(),
            termsAccepted = false,
            profilePhoto = RegistrationAttachment(SelectedFile("bad.pdf", "application/pdf", ByteArray(100))),
        )
        val badErrors = AgentRegistrationValidator.validateAll(badState, config, nowMillis)
        assertTrue(badErrors.hasAny)
        assertNotNull(badErrors.fullName)
        assertNotNull(badErrors.profilePhoto)
        assertNotNull(badErrors.dateOfBirth)
        assertNotNull(badErrors.categories)
        assertNotNull(badErrors.hourlyRate)
        assertNotNull(badErrors.serviceRadius)
        assertNotNull(badErrors.legalAcceptance)
        assertEquals(AgentRegistrationStep.PERSONAL, badErrors.firstErrorStep())

        val missingWorkTypeErrors = AgentRegistrationValidator.validateAll(
            validState().copy(selectedWorkType = null),
            config,
            nowMillis,
        )
        assertNotNull(missingWorkTypeErrors.workType)
        assertEquals(AgentRegistrationStep.PROFESSIONAL, missingWorkTypeErrors.firstErrorStep())

        // Change 11: Blank hourly rate is optional and passes validation cleanly
        val blankRateErrors = AgentRegistrationValidator.validateAll(
            validState().copy(defaultHourlyRateInput = ""),
            config,
            nowMillis,
        )
        assertNull(blankRateErrors.hourlyRate)
        assertFalse(blankRateErrors.hasAny)
    }

    @Test
    fun validatorRejectsOversizedAadhaarFileAndMasksLabel() {
        val oversized = SelectedFile("aadhaar_9876.jpg", "image/jpeg", ByteArray(5 * 1024 * 1024 + 1))
        assertNotNull(AgentRegistrationValidator.validateAttachment(oversized, config.aadhaarDocRule))
        assertNull(AgentRegistrationValidator.validateAttachment(validImageFile(), config.profilePhotoRule))
        val masked = AgentRegistrationValidator.maskAadhaarDocumentLabel("my_aadhaar_9876.pdf")
        assertTrue(masked.contains("9876"))
        assertFalse(masked.contains("my_aadhaar"))
    }

    @Test
    fun gatewayHonestlyReportsMissingBackendContractsWithoutFakingSubmissionOrDraftSave() = runBlocking {
        val gateway = ApiAgentRegistrationGateway(apiClient = null)
        assertFalse(gateway.supportsServerDraftPersistence)
        val submission = AgentRegistrationSubmission(
            fullName = "Ravi Kumar",
            dateOfBirthUtcMillis = null,
            countryCode = "+91",
            mobileDigits = "9876543210",
            e164Phone = "+919876543210",
            email = "ravi.pro@bookamigo.in",
            mobileVerificationStatus = ContactVerificationStatus.NOT_VERIFIED,
            emailVerificationStatus = ContactVerificationStatus.NOT_VERIFIED,
            bio = "Experienced residential electrician.",
            experienceOptionId = "3_TO_5",
            experienceYearsApprox = 3,
            languages = listOf("English", "Telugu"),
            categorySlugs = listOf("electricians"),
            defaultHourlyRateInr = 450,
            categoryRatesInr = emptyMap(),
            serviceRadiusKm = 15,
            hasProfilePhoto = true,
            hasAadhaarDocument = true,
            termsVersion = config.termsVersion,
            termsAccepted = true,
            privacyAccepted = true,
            idempotencyKey = "key-1",
        )
        val draftRes = gateway.saveDraft(submission)
        assertTrue(draftRes is AgentDraftSaveResult.UnsupportedOnBackend)
        val submitRes = gateway.submitRegistration(submission)
        assertTrue(submitRes is AgentRegistrationSubmitResult.IntegrationPending)
        assertTrue(submitRes.missingBackendContracts.isNotEmpty())
    }
}
