package com.bookamigo.shared.auth

import com.bookamigo.shared.model.ServiceCategoryDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.SelectedFile

enum class AgentWorkTypeOption(
    val code: String,
    val label: String,
    val shortDescription: String,
) {
    SERVICE_TO_SERVICE(
        code = "SERVICE_TO_SERVICE",
        label = "Service-to-Service",
        shortDescription = "Work and earning arrangement based on individual services/jobs.",
    ),
    HOURLY(
        code = "HOURLY",
        label = "Hourly Based",
        shortDescription = "Work arrangement based on approved hourly terms.",
    ),
    WEEKLY(
        code = "WEEKLY",
        label = "Weekly Based",
        shortDescription = "Work arrangement based on approved weekly terms.",
    ),
    MONTHLY(
        code = "MONTHLY",
        label = "Monthly Based",
        shortDescription = "Work arrangement based on approved monthly terms.",
    );

    companion object {
        fun fromCode(raw: String?): AgentWorkTypeOption? {
            val clean = raw?.trim()?.uppercase()?.replace('-', '_')?.replace(' ', '_') ?: return null
            return entries.firstOrNull { it.code == clean }
        }

        fun displayLabel(raw: String?): String = fromCode(raw)?.label ?: SERVICE_TO_SERVICE.label
    }
}

enum class AgentRegistrationStep(
    val number: Int,
    val title: String,
    val shortTitle: String,
) {
    PERSONAL(1, "Personal Details", "Personal"),
    CONTACT(2, "Contact Details", "Contact"),
    PROFESSIONAL(3, "Professional Details", "Profile"),
    SERVICES(4, "Services & Rates", "Services"),
    IDENTITY(5, "Identity & Terms", "Identity"),
    REVIEW(6, "Review & Submit", "Review"),
}

enum class ContactVerificationStatus(val label: String) {
    NOT_VERIFIED("Not verified"),
    VERIFICATION_PENDING("Verification pending"),
    VERIFIED("Verified"),
}

enum class DocumentUploadStatus(val label: String) {
    NOT_SELECTED("Not uploaded"),
    VALIDATING("Validating"),
    UPLOADING("Uploading"),
    READY_LOCAL("Validated (awaiting backend upload)"),
    UPLOADED("Uploaded"),
    FAILED("Upload failed"),
}

enum class AgentVerificationStatus(val label: String) {
    NOT_SUBMITTED("Not submitted"),
    UPLOADING("Uploading"),
    SUBMITTED("Submitted"),
    UNDER_REVIEW("Under review"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
}

/**
 * Proposed UI experience bracket options (configurable, not a confirmed SOW policy).
 */
data class ExperienceOption(
    val id: String,
    val label: String,
    val approxYears: Int,
)

data class UploadRuleConfig(
    val bucket: String,
    val allowedMimeTypes: List<String>,
    val maxBytes: Int,
    val isRequired: Boolean,
)

data class ServiceCategoryItem(
    val id: String,
    val name: String,
    val slug: String,
    val description: String,
    val iconKey: String,
    val isActiveInMarketplace: Boolean = false,
)

/**
 * Authoritative 18 BookAmigo service categories aligned with the client Service Category
 * Descriptions document and Supabase `ServiceCategory` slugs.
 */
object BookAmigoCategoryCatalog {
    val defaultCategories: List<ServiceCategoryItem> = listOf(
        ServiceCategoryItem(
            id = "cat-house-cleaning",
            name = "House Cleaning",
            slug = "house-cleaning",
            description = "Deep cleaning, regular home upkeep, kitchen and bathroom sanitizing.",
            iconKey = "cleaning",
        ),
        ServiceCategoryItem(
            id = "cat-home-cooks",
            name = "Home Cooks",
            slug = "home-cooks",
            description = "Fresh, hygienic home-cooked meals prepared in the customer's kitchen.",
            iconKey = "home-cooks",
        ),
        ServiceCategoryItem(
            id = "cat-elder-care",
            name = "Elder Care",
            slug = "elder-care",
            description = "Compassionate companionship, daily assistance, and elder support at home.",
            iconKey = "elder-care",
        ),
        ServiceCategoryItem(
            id = "cat-babysitters",
            name = "Babysitters",
            slug = "babysitters",
            description = "Attentive, reliable childcare and supervision at the customer's home.",
            iconKey = "babysitters",
        ),
        ServiceCategoryItem(
            id = "cat-plumbers",
            name = "Plumbers",
            slug = "plumbers",
            description = "Leak repairs, pipe fittings, tap installations, and drainage fixes.",
            iconKey = "plumbing",
        ),
        ServiceCategoryItem(
            id = "cat-electricians",
            name = "Electricians",
            slug = "electricians",
            description = "Wiring, switchboards, fans, lighting, and home electrical repairs.",
            iconKey = "electrical",
        ),
        ServiceCategoryItem(
            id = "cat-handymen",
            name = "Handymen",
            slug = "handymen",
            description = "Furniture assembly, drilling, curtain mounting, and general home fixes.",
            iconKey = "handymen",
        ),
        ServiceCategoryItem(
            id = "cat-gardening",
            name = "Gardening",
            slug = "gardening",
            description = "Lawn care, plant pruning, repotting, and home garden maintenance.",
            iconKey = "gardening",
        ),
        ServiceCategoryItem(
            id = "cat-tech-support",
            name = "Tech Support",
            slug = "tech-support",
            description = "Wi-Fi setup, smart TV, laptop, printer, and home device troubleshooting.",
            iconKey = "tech-support",
        ),
        ServiceCategoryItem(
            id = "cat-drivers",
            name = "Drivers",
            slug = "drivers",
            description = "Verified personal drivers for local trips, errands, and outstation travel.",
            iconKey = "drivers",
        ),
        ServiceCategoryItem(
            id = "cat-rent-a-car",
            name = "Rent a Car",
            slug = "rent-a-car",
            description = "Self-drive or chauffeur-assisted car rentals for local and outstation trips.",
            iconKey = "rent-a-car",
        ),
        ServiceCategoryItem(
            id = "cat-packers-movers",
            name = "Packers & Movers",
            slug = "packers-movers",
            description = "Safe packing, loading, shifting, and unpacking for home relocations.",
            iconKey = "packers-movers",
        ),
        ServiceCategoryItem(
            id = "cat-tutors",
            name = "Tutors",
            slug = "tutors",
            description = "Personalized one-on-one academic coaching and subject tutoring at home.",
            iconKey = "tutors",
        ),
        ServiceCategoryItem(
            id = "cat-personal-trainers",
            name = "Personal Trainers",
            slug = "personal-trainers",
            description = "Guided home fitness, strength, yoga, and wellness training sessions.",
            iconKey = "personal-trainers",
        ),
        ServiceCategoryItem(
            id = "cat-laundry",
            name = "Laundry",
            slug = "laundry",
            description = "Washing, drying, steam ironing, and careful garment folding.",
            iconKey = "laundry",
        ),
        ServiceCategoryItem(
            id = "cat-saree-draping",
            name = "Saree Draping",
            slug = "saree-draping",
            description = "Traditional and contemporary saree draping for weddings and events.",
            iconKey = "saree-draping",
        ),
        ServiceCategoryItem(
            id = "cat-bridal-makeup",
            name = "Bridal Makeup",
            slug = "bridal-makeup",
            description = "Professional bridal and occasion makeup and hairstyling at the venue.",
            iconKey = "bridal-makeup",
        ),
        ServiceCategoryItem(
            id = "cat-flower-decorations",
            name = "Flower Decorations",
            slug = "flower-decorations",
            description = "Fresh floral arrangements and traditional decor for pujas and events.",
            iconKey = "flower-decorations",
        ),
    )

    fun mergeWithBackend(remote: List<ServiceCategoryDto>): List<ServiceCategoryItem> {
        if (remote.isEmpty()) return defaultCategories
        val bySlug = remote.associateBy { it.slug.lowercase() }
        val byName = remote.associateBy { it.name.lowercase() }
        return defaultCategories.map { item ->
            val matched = bySlug[item.slug.lowercase()] ?: byName[item.name.lowercase()]
            if (matched != null) {
                item.copy(
                    id = matched.id,
                    iconKey = matched.icon ?: item.iconKey,
                    isActiveInMarketplace = true,
                )
            } else {
                item
            }
        }
    }
}

/**
 * Configurable onboarding rules aligned with `src/lib/supabaseStorage.ts` and `prisma/schema.prisma`.
 */
data class AgentRegistrationConfig(
    val maxBioLength: Int = 500,
    val isBioMandatory: Boolean = true,
    val isDobRequired: Boolean = false,
    val profilePhotoRule: UploadRuleConfig = UploadRuleConfig(
        bucket = "profile-photos",
        allowedMimeTypes = listOf("image/jpeg", "image/png", "image/webp"),
        maxBytes = 5 * 1024 * 1024,
        isRequired = true,
    ),
    val aadhaarDocRule: UploadRuleConfig = UploadRuleConfig(
        bucket = "verification-docs",
        allowedMimeTypes = listOf("image/jpeg", "image/png", "image/webp", "application/pdf"),
        maxBytes = 5 * 1024 * 1024,
        isRequired = true,
    ),
    val experienceOptions: List<ExperienceOption> = listOf(
        ExperienceOption("LESS_THAN_1", "Less than 1 year", 0),
        ExperienceOption("1_TO_2", "1–2 years", 1),
        ExperienceOption("3_TO_5", "3–5 years", 3),
        ExperienceOption("6_TO_10", "6–10 years", 6),
        ExperienceOption("MORE_THAN_10", "More than 10 years", 10),
    ),
    val languageOptions: List<String> = listOf(
        "English",
        "Telugu",
        "Hindi",
        "Tamil",
        "Kannada",
        "Urdu",
    ),
    val radiusOptionsKm: List<Int> = listOf(5, 10, 15, 25, 50),
    val defaultRadiusKm: Int = 10,
    val termsVersion: String = "2027-01-01",
)

data class RegistrationAttachment(
    val file: SelectedFile,
    val uploadStatus: DocumentUploadStatus = DocumentUploadStatus.READY_LOCAL,
    val storagePath: String? = null,
    val errorMessage: String? = null,
)

data class AgentRegistrationFormState(
    val fullName: String = "",
    val profilePhoto: RegistrationAttachment? = null,
    val dateOfBirthUtcMillis: Long? = null,
    val dateOfBirthDisplay: String = "",
    val countryCode: CountryDialCode = AgentAuthConfig.defaultCountryCode,
    val mobileDigits: String = "",
    val mobileVerificationStatus: ContactVerificationStatus = ContactVerificationStatus.NOT_VERIFIED,
    val email: String = "",
    val emailVerificationStatus: ContactVerificationStatus = ContactVerificationStatus.NOT_VERIFIED,
    val password: String = "",
    val confirmPassword: String = "",
    val bio: String = "",
    val bioAudio: RegistrationAttachment? = null,
    val bioAudioLanguage: String = "te-IN",
    val selectedExperienceId: String? = null,
    val selectedLanguages: Set<String> = emptySet(),
    val selectedWorkType: AgentWorkTypeOption? = null,
    val selectedCategorySlugs: Set<String> = emptySet(),
    val defaultHourlyRateInput: String = "",
    val categoryRatesInr: Map<String, Int> = emptyMap(),
    val serviceRadiusKmInput: String = "10",
    val aadhaarDocument: RegistrationAttachment? = null,
    val verificationStatus: AgentVerificationStatus = AgentVerificationStatus.NOT_SUBMITTED,
    val rejectionReason: String? = null,
    val payoutType: String = "",
    val payoutUpiId: String = "",
    val payoutBankName: String = "",
    val payoutAccountNumber: String = "",
    val payoutIfsc: String = "",
    val hasScrolledTermsToEnd: Boolean = false,
    val hasScrolledPrivacyToEnd: Boolean = false,
    val termsAccepted: Boolean = false,
    val privacyAccepted: Boolean = false,
)

data class AgentRegistrationFieldErrors(
    val fullName: String? = null,
    val profilePhoto: String? = null,
    val dateOfBirth: String? = null,
    val mobileNumber: String? = null,
    val email: String? = null,
    val password: String? = null,
    val confirmPassword: String? = null,
    val bio: String? = null,
    val experience: String? = null,
    val languages: String? = null,
    val workType: String? = null,
    val categories: String? = null,
    val hourlyRate: String? = null,
    val serviceRadius: String? = null,
    val aadhaarDocument: String? = null,
    val payoutDetails: String? = null,
    val legalAcceptance: String? = null,
) {
    val hasAny: Boolean
        get() = listOfNotNull(
            fullName,
            profilePhoto,
            dateOfBirth,
            mobileNumber,
            email,
            password,
            confirmPassword,
            bio,
            experience,
            languages,
            workType,
            categories,
            hourlyRate,
            serviceRadius,
            aadhaarDocument,
            payoutDetails,
            legalAcceptance,
        ).isNotEmpty()

    fun firstErrorStep(): AgentRegistrationStep? = when {
        fullName != null || profilePhoto != null || dateOfBirth != null -> AgentRegistrationStep.PERSONAL
        mobileNumber != null || email != null || password != null || confirmPassword != null -> AgentRegistrationStep.CONTACT
        bio != null || experience != null || languages != null || workType != null -> AgentRegistrationStep.PROFESSIONAL
        categories != null || hourlyRate != null || serviceRadius != null -> AgentRegistrationStep.SERVICES
        aadhaarDocument != null || payoutDetails != null || legalAcceptance != null -> AgentRegistrationStep.IDENTITY
        else -> null
    }
}

object AgentRegistrationValidator {
    fun validateAttachment(file: SelectedFile, rule: UploadRuleConfig): String? {
        val normalizedMime = file.mimeType.trim().lowercase()
        if (normalizedMime !in rule.allowedMimeTypes) {
            val allowed = rule.allowedMimeTypes.joinToString(", ") { it.substringAfter('/').uppercase() }
            return "Unsupported file format. Allowed formats: $allowed."
        }
        if (file.bytes.isEmpty() || file.bytes.size > rule.maxBytes) {
            val maxMb = rule.maxBytes / (1024 * 1024)
            return "File size must be between 1 byte and $maxMb MB."
        }
        return null
    }

    fun sanitizeDecimalDigits(input: String, maxLength: Int = 6): String =
        input.filter { it.isDigit() }.take(maxLength)

    fun maskAadhaarDocumentLabel(fileName: String?): String {
        if (fileName.isNullOrBlank()) return "Not submitted"
        val dotIdx = fileName.lastIndexOf('.')
        val ext = if (dotIdx > 0) fileName.substring(dotIdx) else ""
        val base = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
        val tail = base.takeLast(4)
        return "Protected document (••••$tail$ext)"
    }

    fun validateAll(
        state: AgentRegistrationFormState,
        config: AgentRegistrationConfig,
        nowUtcMillis: Long,
    ): AgentRegistrationFieldErrors {
        val trimmedName = state.fullName.trim()
        val fullNameErr = if (trimmedName.isEmpty()) {
            "Please enter your full name."
        } else null

        val photoErr = when {
            config.profilePhotoRule.isRequired && state.profilePhoto == null ->
                "Please upload a profile photograph."
            state.profilePhoto != null ->
                validateAttachment(state.profilePhoto.file, config.profilePhotoRule)
            else -> null
        }

        val dobErr = when {
            config.isDobRequired && state.dateOfBirthUtcMillis == null ->
                "Please select your date of birth."
            state.dateOfBirthUtcMillis != null && state.dateOfBirthUtcMillis > nowUtcMillis ->
                "Date of birth cannot be in the future."
            else -> null
        }

        val mobileErr = AgentAuthValidator.validateMobileNumber(state.countryCode, state.mobileDigits)
        val emailErr = AgentAuthValidator.validateOptionalEmailAddress(state.email)
        val passwordErr = AgentAuthValidator.validateStrongPassword(state.password)
        val confirmErr = AgentAuthValidator.validateConfirmPassword(state.password, state.confirmPassword)

        val trimmedBio = state.bio.trim()
        val bioErr = when {
            config.isBioMandatory && trimmedBio.isEmpty() && state.bioAudio == null ->
                "Please describe your experience or record a voice introduction."
            trimmedBio.length > config.maxBioLength ->
                "Biography must be ${config.maxBioLength} characters or fewer."
            else -> null
        }

        val expErr = if (state.selectedExperienceId == null) {
            "Please select your years of experience."
        } else null

        val langErr = if (state.selectedLanguages.isEmpty()) {
            "Select at least one language you speak."
        } else null

        val workTypeErr = if (state.selectedWorkType == null) {
            "Please select how you would like to work with BookAmigo."
        } else null

        val catErr = if (state.selectedCategorySlugs.isEmpty()) {
            "Select at least one service category."
        } else null

        val rateValue = state.defaultHourlyRateInput.trim().toIntOrNull()
        val rateErr = when {
            state.defaultHourlyRateInput.isBlank() -> null
            rateValue == null || rateValue <= 0 -> "Hourly rate must be greater than ₹0."
            else -> null
        }

        val radiusValue = state.serviceRadiusKmInput.trim().toIntOrNull()
        val radiusErr = when {
            state.serviceRadiusKmInput.isBlank() -> "Please enter your service radius in km."
            radiusValue == null || radiusValue <= 0 -> "Service radius must be greater than 0 km."
            else -> null
        }

        val aadhaarErr = when {
            config.aadhaarDocRule.isRequired && state.aadhaarDocument == null ->
                "Please upload Aadhaar verification material for admin review."
            state.aadhaarDocument != null ->
                validateAttachment(state.aadhaarDocument.file, config.aadhaarDocRule)
            else -> null
        }

        val payoutErr = when (state.payoutType.trim().uppercase()) {
            "" -> null
            "UPI" -> {
                val upi = state.payoutUpiId.trim()
                if (!Regex("""^[\w.-]{2,64}@[\w.-]{2,64}$""").matches(upi)) {
                    "Enter a valid UPI ID (e.g., name@upi)."
                } else null
            }
            "BANK" -> {
                val bank = state.payoutBankName.trim()
                val acc = state.payoutAccountNumber.filter { it.isDigit() }
                val ifsc = state.payoutIfsc.trim().uppercase()
                when {
                    bank.isEmpty() -> "Enter your bank name."
                    acc.length !in 9..18 -> "Enter a valid 9–18 digit bank account number."
                    !Regex("""^[A-Z]{4}0[A-Z0-9]{6}$""").matches(ifsc) -> "Enter a valid 11-character IFSC code."
                    else -> null
                }
            }
            else -> "Choose UPI or Bank Account."
        }

        val legalErr = if (!state.termsAccepted || !state.privacyAccepted) {
            "Please read and accept both Terms & Conditions and Privacy Policy before submitting."
        } else null

        return AgentRegistrationFieldErrors(
            fullName = fullNameErr,
            profilePhoto = photoErr,
            dateOfBirth = dobErr,
            mobileNumber = mobileErr,
            email = emailErr,
            password = passwordErr,
            confirmPassword = confirmErr,
            bio = bioErr,
            experience = expErr,
            languages = langErr,
            workType = workTypeErr,
            categories = catErr,
            hourlyRate = rateErr,
            serviceRadius = radiusErr,
            aadhaarDocument = aadhaarErr,
            payoutDetails = payoutErr,
            legalAcceptance = legalErr,
        )
    }
}

data class AgentRegistrationSubmission(
    val fullName: String,
    val dateOfBirthUtcMillis: Long?,
    val countryCode: String,
    val mobileDigits: String,
    val e164Phone: String,
    val email: String,
    val password: String = "",
    val mobileVerificationStatus: ContactVerificationStatus,
    val emailVerificationStatus: ContactVerificationStatus,
    val bio: String,
    val bioAudioLanguage: String? = null,
    val experienceOptionId: String,
    val experienceYearsApprox: Int,
    val languages: List<String>,
    val workType: String = AgentWorkTypeOption.SERVICE_TO_SERVICE.code,
    val categorySlugs: List<String>,
    val defaultHourlyRateInr: Int,
    val categoryRatesInr: Map<String, Int>,
    val serviceRadiusKm: Int,
    val hasProfilePhoto: Boolean,
    val hasAadhaarDocument: Boolean,
    val termsVersion: String,
    val termsAccepted: Boolean,
    val privacyAccepted: Boolean,
    val idempotencyKey: String,
    val payoutType: String? = null,
    val upiId: String? = null,
    val bankName: String? = null,
    val accountNumber: String? = null,
    val ifsc: String? = null,
    val profilePhotoFile: com.bookamigo.shared.platform.SelectedFile? = null,
    val aadhaarDocumentFile: com.bookamigo.shared.platform.SelectedFile? = null,
    val bioAudioFile: com.bookamigo.shared.platform.SelectedFile? = null,
)

sealed interface AgentRegistrationSubmitResult {
    data class Submitted(
        val referenceId: String,
        val verificationStatus: AgentVerificationStatus,
        val message: String,
    ) : AgentRegistrationSubmitResult

    data class DuplicateAccount(
        val conflictField: String,
        val message: String,
    ) : AgentRegistrationSubmitResult

    data class IntegrationPending(
        val message: String,
        val missingBackendContracts: List<String>,
    ) : AgentRegistrationSubmitResult

    data class Error(val message: String) : AgentRegistrationSubmitResult
}

sealed interface AgentDraftSaveResult {
    data class Saved(val message: String) : AgentDraftSaveResult
    data class UnsupportedOnBackend(val message: String) : AgentDraftSaveResult
}

/**
 * Clean backend integration boundary for Screen 03.
 *
 * Loads live marketplace categories when reachable, while clearly separating unimplemented
 * pre-auth Agent registration, OTP verification, private storage upload, and draft endpoints.
 */
interface AgentRegistrationGateway {
    val supportsServerDraftPersistence: Boolean
    suspend fun loadServiceCategories(): List<ServiceCategoryItem>
    suspend fun submitRegistration(submission: AgentRegistrationSubmission): AgentRegistrationSubmitResult
    suspend fun saveDraft(submission: AgentRegistrationSubmission): AgentDraftSaveResult
}

class ApiAgentRegistrationGateway(
    private val apiClient: BookAmigoApiClient? = null,
) : AgentRegistrationGateway {
    override val supportsServerDraftPersistence: Boolean = false

    override suspend fun loadServiceCategories(): List<ServiceCategoryItem> {
        val client = apiClient ?: return BookAmigoCategoryCatalog.defaultCategories
        return when (val res = client.getCategories()) {
            is ApiResult.Success -> BookAmigoCategoryCatalog.mergeWithBackend(res.data.categories)
            is ApiResult.Error -> BookAmigoCategoryCatalog.defaultCategories
        }
    }

    override suspend fun submitRegistration(submission: AgentRegistrationSubmission): AgentRegistrationSubmitResult {
        return AgentRegistrationSubmitResult.IntegrationPending(
            message = "All registration details passed validation, but the backend Agent onboarding API is not connected yet. No profile or verification record has been submitted to the server.",
            missingBackendContracts = listOf(
                "Pre-auth OTP-based Agent registration API (existing /api/v1/auth/register requires password and omits onboarding fields)",
                "Firebase Phone Auth & backend 6-digit email OTP verification endpoints",
                "Authenticated onboarding upload token for private profile-photos and verification-docs buckets",
                "Backend legal-acceptance audit record endpoint",
            ),
        )
    }

    override suspend fun saveDraft(submission: AgentRegistrationSubmission): AgentDraftSaveResult {
        return AgentDraftSaveResult.UnsupportedOnBackend(
            "Server draft persistence is not supported by the current backend. Your entries remain in this form only while the app stays open.",
        )
    }
}
