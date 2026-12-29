package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.AgentAuthValidator
import com.bookamigo.shared.auth.AgentDraftSaveResult
import com.bookamigo.shared.auth.AgentRegistrationConfig
import com.bookamigo.shared.auth.AgentRegistrationFieldErrors
import com.bookamigo.shared.auth.AgentRegistrationFormState
import com.bookamigo.shared.auth.AgentRegistrationGateway
import com.bookamigo.shared.auth.AgentRegistrationStep
import com.bookamigo.shared.auth.AgentRegistrationSubmission
import com.bookamigo.shared.auth.AgentRegistrationSubmitResult
import com.bookamigo.shared.auth.AgentRegistrationValidator
import com.bookamigo.shared.auth.AgentWorkTypeOption
import com.bookamigo.shared.auth.ApiAgentRegistrationGateway
import com.bookamigo.shared.auth.BookAmigoCategoryCatalog
import com.bookamigo.shared.auth.CountryDialCode
import com.bookamigo.shared.auth.DocumentUploadStatus
import com.bookamigo.shared.auth.RegistrationAttachment
import com.bookamigo.shared.auth.ServiceCategoryItem
import com.bookamigo.shared.auth.UploadRuleConfig
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.MediaCaptureAdapter
import com.bookamigo.shared.platform.MediaPickResult
import com.bookamigo.shared.platform.currentUtcMillis
import com.bookamigo.shared.platform.createMediaCaptureAdapter
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.AuthIcons
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

/**
 * Screen 03: Agent Registration & Professional Onboarding.
 *
 * Multi-section scrollable onboarding form with progress indicator across all 6 stages
 * (Personal, Contact, Professional, Services, Identity & Terms, Review & Submit).
 * Preserves all form state across step navigation and separates unimplemented backend
 * registration, OTP, and private storage endpoints behind [AgentRegistrationGateway].
 */
@Composable
fun AgentRegistrationScreen(
    apiClient: BookAmigoApiClient? = null,
    config: AgentRegistrationConfig = remember { AgentRegistrationConfig() },
    registrationGateway: AgentRegistrationGateway = remember(apiClient) {
        ApiAgentRegistrationGateway(apiClient)
    },
    mediaCapture: MediaCaptureAdapter = remember { createMediaCaptureAdapter() },
    onBack: () -> Unit,
    onNavigateLogin: () -> Unit = onBack,
    onProceedToMobileOtp: ((AgentRegistrationSubmission) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val contentScrollState = rememberScrollState()

    var currentStep by remember { mutableStateOf(AgentRegistrationStep.PERSONAL) }
    var formState by remember {
        mutableStateOf(
            AgentRegistrationFormState(serviceRadiusKmInput = config.defaultRadiusKm.toString())
        )
    }
    var fieldErrors by remember { mutableStateOf(AgentRegistrationFieldErrors()) }
    var categories by remember { mutableStateOf(BookAmigoCategoryCatalog.defaultCategories) }
    var categoriesLoading by remember { mutableStateOf(true) }

    var submitting by remember { mutableStateOf(false) }
    var submitResult by remember { mutableStateOf<AgentRegistrationSubmitResult?>(null) }
    var draftMessage by remember { mutableStateOf<String?>(null) }
    var idempotencyKey by remember { mutableStateOf("agent-reg-${currentUtcMillis()}") }

    LaunchedEffect(registrationGateway) {
        categoriesLoading = true
        categories = registrationGateway.loadServiceCategories()
        categoriesLoading = false
    }

    LaunchedEffect(currentStep) {
        contentScrollState.animateScrollTo(0)
    }

    fun handleMediaPick(
        rule: UploadRuleConfig,
        current: RegistrationAttachment?,
        onUpdate: (RegistrationAttachment?) -> Unit,
        onError: (String?) -> Unit,
        pickerAction: suspend () -> MediaPickResult,
    ) {
        scope.launch {
            onError(null)
            when (val picked = pickerAction()) {
                is MediaPickResult.Success -> {
                    val validationErr = AgentRegistrationValidator.validateAttachment(picked.file, rule)
                    if (validationErr != null) {
                        onUpdate(
                            RegistrationAttachment(
                                file = picked.file,
                                uploadStatus = DocumentUploadStatus.FAILED,
                                errorMessage = validationErr,
                            )
                        )
                        onError(validationErr)
                    } else {
                        onUpdate(
                            RegistrationAttachment(
                                file = picked.file,
                                uploadStatus = DocumentUploadStatus.READY_LOCAL,
                            )
                        )
                        onError(null)
                    }
                }
                MediaPickResult.Cancelled -> Unit
                is MediaPickResult.PermissionDenied -> {
                    if (current != null) onUpdate(current)
                    onError(picked.message)
                }
                is MediaPickResult.Error -> {
                    if (current != null) {
                        onUpdate(current.copy(uploadStatus = DocumentUploadStatus.FAILED, errorMessage = picked.message))
                    }
                    onError(picked.message)
                }
            }
        }
    }

    fun buildSubmissionPayload(): AgentRegistrationSubmission? {
        val exp = config.experienceOptions.firstOrNull { it.id == formState.selectedExperienceId } ?: return null
        val rate = formState.defaultHourlyRateInput.trim().toIntOrNull()?.takeIf { it > 0 } ?: 0
        val radius = formState.serviceRadiusKmInput.trim().toIntOrNull() ?: return null
        val digits = formState.mobileDigits.trim()
        return AgentRegistrationSubmission(
            fullName = formState.fullName.trim(),
            dateOfBirthUtcMillis = formState.dateOfBirthUtcMillis,
            countryCode = formState.countryCode.code,
            mobileDigits = digits,
            e164Phone = "${formState.countryCode.code}$digits",
            email = formState.email.trim().lowercase(),
            password = formState.password,
            mobileVerificationStatus = formState.mobileVerificationStatus,
            emailVerificationStatus = formState.emailVerificationStatus,
            bio = formState.bio.trim(),
            bioAudioLanguage = formState.bioAudioLanguage.takeIf { formState.bioAudio != null || formState.bio.isNotBlank() },
            experienceOptionId = exp.id,
            experienceYearsApprox = exp.approxYears,
            languages = formState.selectedLanguages.toList(),
            workType = formState.selectedWorkType?.code ?: AgentWorkTypeOption.SERVICE_TO_SERVICE.code,
            categorySlugs = formState.selectedCategorySlugs.toList(),
            defaultHourlyRateInr = rate,
            categoryRatesInr = formState.categoryRatesInr,
            serviceRadiusKm = radius,
            hasProfilePhoto = formState.profilePhoto != null,
            hasAadhaarDocument = formState.aadhaarDocument != null,
            termsVersion = config.termsVersion,
            termsAccepted = formState.termsAccepted,
            privacyAccepted = formState.privacyAccepted,
            idempotencyKey = idempotencyKey,
            payoutType = formState.payoutType.takeIf { it.isNotBlank() },
            upiId = formState.payoutUpiId.trim().takeIf { formState.payoutType == "UPI" && it.isNotBlank() },
            bankName = formState.payoutBankName.trim().takeIf { formState.payoutType == "BANK" && it.isNotBlank() },
            accountNumber = formState.payoutAccountNumber.filter { it.isDigit() }.takeIf { formState.payoutType == "BANK" && it.isNotBlank() },
            ifsc = formState.payoutIfsc.trim().uppercase().takeIf { formState.payoutType == "BANK" && it.isNotBlank() },
            profilePhotoFile = formState.profilePhoto?.file,
            aadhaarDocumentFile = formState.aadhaarDocument?.file,
            bioAudioFile = formState.bioAudio?.file,
        )
    }

    fun submitRegistration() {
        if (submitting) return
        submitResult = null
        draftMessage = null
        val errors = AgentRegistrationValidator.validateAll(formState, config, currentUtcMillis())
        fieldErrors = errors
        if (errors.hasAny) {
            errors.firstErrorStep()?.let { currentStep = it }
            return
        }
        val payload = buildSubmissionPayload() ?: return
        if (onProceedToMobileOtp != null) {
            onProceedToMobileOtp(payload)
            return
        }
        scope.launch {
            submitting = true
            val result = registrationGateway.submitRegistration(payload)
            submitResult = result
            if (result is AgentRegistrationSubmitResult.Submitted) {
                formState = formState.copy(verificationStatus = result.verificationStatus)
            }
            submitting = false
        }
    }

    fun saveDraft() {
        val payload = AgentRegistrationSubmission(
            fullName = formState.fullName.trim(),
            dateOfBirthUtcMillis = formState.dateOfBirthUtcMillis,
            countryCode = formState.countryCode.code,
            mobileDigits = formState.mobileDigits.trim(),
            e164Phone = "${formState.countryCode.code}${formState.mobileDigits.trim()}",
            email = formState.email.trim().lowercase(),
            password = formState.password,
            mobileVerificationStatus = formState.mobileVerificationStatus,
            emailVerificationStatus = formState.emailVerificationStatus,
            bio = formState.bio.trim(),
            experienceOptionId = formState.selectedExperienceId ?: "",
            experienceYearsApprox = config.experienceOptions.firstOrNull { it.id == formState.selectedExperienceId }?.approxYears ?: 0,
            languages = formState.selectedLanguages.toList(),
            categorySlugs = formState.selectedCategorySlugs.toList(),
            defaultHourlyRateInr = formState.defaultHourlyRateInput.trim().toIntOrNull() ?: 0,
            categoryRatesInr = formState.categoryRatesInr,
            serviceRadiusKm = formState.serviceRadiusKmInput.trim().toIntOrNull() ?: config.defaultRadiusKm,
            hasProfilePhoto = formState.profilePhoto != null,
            hasAadhaarDocument = formState.aadhaarDocument != null,
            termsVersion = config.termsVersion,
            termsAccepted = formState.termsAccepted,
            privacyAccepted = formState.privacyAccepted,
            idempotencyKey = idempotencyKey,
            payoutType = formState.payoutType.takeIf { it.isNotBlank() },
            upiId = formState.payoutUpiId.trim().takeIf { formState.payoutType == "UPI" && it.isNotBlank() },
            bankName = formState.payoutBankName.trim().takeIf { formState.payoutType == "BANK" && it.isNotBlank() },
            accountNumber = formState.payoutAccountNumber.filter { it.isDigit() }.takeIf { formState.payoutType == "BANK" && it.isNotBlank() },
            ifsc = formState.payoutIfsc.trim().uppercase().takeIf { formState.payoutType == "BANK" && it.isNotBlank() },
        )
        scope.launch {
            draftMessage = when (val res = registrationGateway.saveDraft(payload)) {
                is AgentDraftSaveResult.Saved -> res.message
                is AgentDraftSaveResult.UnsupportedOnBackend -> res.message
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        // Top Header + 6-Step Progress Bar
        Surface(
            color = BookAmigoBrandColors.White,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = BookAmigoBrandColors.PrimaryNavy,
                            )
                        }
                        Column {
                            Text(
                                text = "Agent Registration",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                            Text(
                                text = "Step ${currentStep.number} of ${AgentRegistrationStep.entries.size} • ${currentStep.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    BookAmigoLogo(size = 36.dp)
                }

                LinearProgressIndicator(
                    progress = { currentStep.number.toFloat() / AgentRegistrationStep.entries.size.toFloat() },
                    color = BookAmigoBrandColors.PrimaryNavy,
                    trackColor = BookAmigoBrandColors.BorderSubtle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AgentRegistrationStep.entries.forEach { step ->
                        val active = step == currentStep
                        Surface(
                            onClick = { currentStep = step },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.LightBackground,
                            border = BorderStroke(
                                1.dp,
                                if (active) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.BorderSubtle,
                            ),
                        ) {
                            Text(
                                text = "${step.number}. ${step.shortTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) BookAmigoBrandColors.White else BookAmigoBrandColors.PrimaryText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        // Scrollable Section Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(contentScrollState),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (currentStep) {
                    AgentRegistrationStep.PERSONAL -> PersonalDetailsSection(
                        state = formState,
                        errors = fieldErrors,
                        onNameChange = { raw ->
                            formState = formState.copy(fullName = raw)
                            fieldErrors = fieldErrors.copy(fullName = null)
                        },
                        onCaptureProfilePhoto = {
                            handleMediaPick(
                                rule = config.profilePhotoRule,
                                current = formState.profilePhoto,
                                onUpdate = { formState = formState.copy(profilePhoto = it) },
                                onError = { fieldErrors = fieldErrors.copy(profilePhoto = it) },
                                pickerAction = { mediaCapture.capturePhoto() },
                            )
                        },
                        onPickProfilePhotoGallery = {
                            handleMediaPick(
                                rule = config.profilePhotoRule,
                                current = formState.profilePhoto,
                                onUpdate = { formState = formState.copy(profilePhoto = it) },
                                onError = { fieldErrors = fieldErrors.copy(profilePhoto = it) },
                                pickerAction = { mediaCapture.pickImageFromGallery() },
                            )
                        },
                        onRemoveProfilePhoto = {
                            formState = formState.copy(profilePhoto = null)
                            fieldErrors = fieldErrors.copy(profilePhoto = null)
                        },
                        onDobSelected = { millis, formatted ->
                            formState = formState.copy(dateOfBirthUtcMillis = millis, dateOfBirthDisplay = formatted)
                            fieldErrors = fieldErrors.copy(dateOfBirth = null)
                        },
                        onClearDob = {
                            formState = formState.copy(dateOfBirthUtcMillis = null, dateOfBirthDisplay = "")
                            fieldErrors = fieldErrors.copy(dateOfBirth = null)
                        },
                    )

                    AgentRegistrationStep.CONTACT -> ContactDetailsSection(
                        state = formState,
                        errors = fieldErrors,
                        onCountryCodeChange = { dial ->
                            formState = formState.copy(
                                countryCode = dial,
                                mobileDigits = AgentAuthValidator.sanitizePhoneDigits(formState.mobileDigits, dial.maxDigits),
                            )
                            fieldErrors = fieldErrors.copy(mobileNumber = null)
                        },
                        onCustomCountryCodeInput = { raw ->
                            val cleaned = "+" + raw.filter { it.isDigit() }.take(4)
                            formState = formState.copy(
                                countryCode = CountryDialCode(
                                    code = cleaned,
                                    iso = "INTL",
                                    label = cleaned,
                                    minDigits = 6,
                                    maxDigits = 15,
                                ),
                            )
                            fieldErrors = fieldErrors.copy(mobileNumber = null)
                        },
                        onMobileChange = { raw ->
                            formState = formState.copy(
                                mobileDigits = AgentAuthValidator.sanitizePhoneDigits(raw, formState.countryCode.maxDigits),
                            )
                            fieldErrors = fieldErrors.copy(mobileNumber = null)
                        },
                        onEmailChange = { raw ->
                            formState = formState.copy(email = raw)
                            fieldErrors = fieldErrors.copy(email = null)
                        },
                        onPasswordChange = { raw ->
                            formState = formState.copy(password = raw)
                            fieldErrors = fieldErrors.copy(password = null, confirmPassword = null)
                        },
                        onConfirmPasswordChange = { raw ->
                            formState = formState.copy(confirmPassword = raw)
                            fieldErrors = fieldErrors.copy(confirmPassword = null)
                        },
                    )

                    AgentRegistrationStep.PROFESSIONAL -> ProfessionalDetailsSection(
                        state = formState,
                        config = config,
                        errors = fieldErrors,
                        onBioChange = { raw ->
                            formState = formState.copy(bio = raw)
                            fieldErrors = fieldErrors.copy(bio = null)
                        },
                        onBioAudioLanguageChange = { langTag ->
                            formState = formState.copy(bioAudioLanguage = langTag)
                        },
                        onVoiceTranscriptCaptured = { transcript, capturedAudio ->
                            val mergedBio = if (formState.bio.isBlank()) {
                                transcript
                            } else {
                                "${formState.bio.trim()} $transcript"
                            }.take(config.maxBioLength)
                            formState = formState.copy(
                                bio = mergedBio,
                                bioAudio = capturedAudio?.let { RegistrationAttachment(file = it) } ?: formState.bioAudio,
                            )
                            fieldErrors = fieldErrors.copy(bio = null)
                        },
                        onVoiceAudioRecorded = { recordedFile ->
                            formState = formState.copy(bioAudio = RegistrationAttachment(file = recordedFile))
                            fieldErrors = fieldErrors.copy(bio = null)
                        },
                        onRemoveBioAudio = {
                            formState = formState.copy(bioAudio = null)
                        },
                        onSelectExperience = { expId ->
                            formState = formState.copy(selectedExperienceId = expId)
                            fieldErrors = fieldErrors.copy(experience = null)
                        },
                        onToggleLanguage = { lang ->
                            val next = if (lang in formState.selectedLanguages) {
                                formState.selectedLanguages - lang
                            } else {
                                formState.selectedLanguages + lang
                            }
                            formState = formState.copy(selectedLanguages = next)
                            fieldErrors = fieldErrors.copy(languages = null)
                        },
                        onSelectWorkType = { option ->
                            formState = formState.copy(selectedWorkType = option)
                            fieldErrors = fieldErrors.copy(workType = null)
                        },
                    )

                    AgentRegistrationStep.SERVICES -> ServicesAndPreferencesSection(
                        state = formState,
                        config = config,
                        categories = categories,
                        categoriesLoading = categoriesLoading,
                        errors = fieldErrors,
                        onToggleCategory = { slug ->
                            val next = if (slug in formState.selectedCategorySlugs) {
                                formState.selectedCategorySlugs - slug
                            } else {
                                formState.selectedCategorySlugs + slug
                            }
                            formState = formState.copy(selectedCategorySlugs = next)
                            fieldErrors = fieldErrors.copy(categories = null)
                        },
                        onHourlyRateChange = { raw ->
                            formState = formState.copy(
                                defaultHourlyRateInput = AgentRegistrationValidator.sanitizeDecimalDigits(raw, 6),
                            )
                            fieldErrors = fieldErrors.copy(hourlyRate = null)
                        },
                        onSelectRadiusPreset = { km ->
                            formState = formState.copy(serviceRadiusKmInput = km.toString())
                            fieldErrors = fieldErrors.copy(serviceRadius = null)
                        },
                        onRadiusInputChange = { raw ->
                            formState = formState.copy(
                                serviceRadiusKmInput = AgentRegistrationValidator.sanitizeDecimalDigits(raw, 3),
                            )
                            fieldErrors = fieldErrors.copy(serviceRadius = null)
                        },
                    )

                    AgentRegistrationStep.IDENTITY -> IdentityAndLegalSection(
                        state = formState,
                        errors = fieldErrors,
                        onCaptureAadhaar = {
                            handleMediaPick(
                                rule = config.aadhaarDocRule,
                                current = formState.aadhaarDocument,
                                onUpdate = { formState = formState.copy(aadhaarDocument = it) },
                                onError = { fieldErrors = fieldErrors.copy(aadhaarDocument = it) },
                                pickerAction = { mediaCapture.capturePhoto() },
                            )
                        },
                        onPickAadhaarGallery = {
                            handleMediaPick(
                                rule = config.aadhaarDocRule,
                                current = formState.aadhaarDocument,
                                onUpdate = { formState = formState.copy(aadhaarDocument = it) },
                                onError = { fieldErrors = fieldErrors.copy(aadhaarDocument = it) },
                                pickerAction = { mediaCapture.pickImageFromGallery() },
                            )
                        },
                        onPickAadhaarDocument = {
                            handleMediaPick(
                                rule = config.aadhaarDocRule,
                                current = formState.aadhaarDocument,
                                onUpdate = { formState = formState.copy(aadhaarDocument = it) },
                                onError = { fieldErrors = fieldErrors.copy(aadhaarDocument = it) },
                                pickerAction = { mediaCapture.pickDocument(config.aadhaarDocRule.allowedMimeTypes) },
                            )
                        },
                        onRemoveAadhaar = {
                            formState = formState.copy(aadhaarDocument = null)
                            fieldErrors = fieldErrors.copy(aadhaarDocument = null)
                        },
                        onRetryAadhaar = {
                            handleMediaPick(
                                rule = config.aadhaarDocRule,
                                current = formState.aadhaarDocument,
                                onUpdate = { formState = formState.copy(aadhaarDocument = it) },
                                onError = { fieldErrors = fieldErrors.copy(aadhaarDocument = it) },
                                pickerAction = { mediaCapture.pickDocument(config.aadhaarDocRule.allowedMimeTypes) },
                            )
                        },
                        onScrolledTermsToEnd = {
                            formState = formState.copy(hasScrolledTermsToEnd = true)
                        },
                        onScrolledPrivacyToEnd = {
                            formState = formState.copy(hasScrolledPrivacyToEnd = true)
                        },
                        onToggleTermsAccepted = { checked ->
                            formState = formState.copy(termsAccepted = checked)
                            fieldErrors = fieldErrors.copy(legalAcceptance = null)
                        },
                        onTogglePrivacyAccepted = { checked ->
                            formState = formState.copy(privacyAccepted = checked)
                            fieldErrors = fieldErrors.copy(legalAcceptance = null)
                        },
                        onPayoutTypeChange = { type ->
                            formState = formState.copy(payoutType = type)
                            fieldErrors = fieldErrors.copy(payoutDetails = null)
                        },
                        onPayoutUpiChange = { v ->
                            formState = formState.copy(payoutUpiId = v)
                            fieldErrors = fieldErrors.copy(payoutDetails = null)
                        },
                        onPayoutBankNameChange = { v ->
                            formState = formState.copy(payoutBankName = v)
                            fieldErrors = fieldErrors.copy(payoutDetails = null)
                        },
                        onPayoutAccountNumberChange = { v ->
                            formState = formState.copy(payoutAccountNumber = v.filter { it.isDigit() }.take(18))
                            fieldErrors = fieldErrors.copy(payoutDetails = null)
                        },
                        onPayoutIfscChange = { v ->
                            formState = formState.copy(payoutIfsc = v.uppercase().take(11))
                            fieldErrors = fieldErrors.copy(payoutDetails = null)
                        },
                    )

                    AgentRegistrationStep.REVIEW -> {
                        ReviewBeforeSubmissionSection(
                            state = formState,
                            config = config,
                            categories = categories,
                            onEditStep = { step -> currentStep = step },
                        )

                        submitResult?.let { res ->
                            RegistrationResultBanner(
                                result = res,
                                onNavigateExistingAccount = onNavigateLogin,
                            )
                        }

                        draftMessage?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = BookAmigoBrandColors.White,
                                border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Action Bar
        Surface(
            color = BookAmigoBrandColors.White,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle)
                val entries = AgentRegistrationStep.entries
                val currentIdx = entries.indexOf(currentStep)
                val isLastStep = currentStep == AgentRegistrationStep.REVIEW

                if (isLastStep) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = ::submitRegistration,
                            enabled = !submitting,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BookAmigoBrandColors.SecondaryGold,
                                contentColor = BookAmigoBrandColors.PrimaryNavy,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) {
                            if (submitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Submitting…", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            } else {
                                Text(
                                    text = "Submit Registration",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { currentStep = entries[currentIdx - 1] },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                            ) {
                                Text("Previous", color = BookAmigoBrandColors.PrimaryText)
                            }
                            OutlinedButton(
                                onClick = ::saveDraft,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                            ) {
                                Text("Save as Draft", color = BookAmigoBrandColors.PrimaryNavy)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (currentIdx > 0) currentStep = entries[currentIdx - 1] else onBack()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text(
                                text = if (currentIdx > 0) "Previous" else "Back",
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                        }
                        Button(
                            onClick = { currentStep = entries[currentIdx + 1] },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BookAmigoBrandColors.SecondaryGold,
                                contentColor = BookAmigoBrandColors.PrimaryNavy,
                            ),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp),
                        ) {
                            Text(
                                text = "Next: ${entries[currentIdx + 1].shortTitle}",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegistrationResultBanner(
    result: AgentRegistrationSubmitResult,
    onNavigateExistingAccount: () -> Unit,
) {
    when (result) {
        is AgentRegistrationSubmitResult.Submitted -> Surface(
            shape = RoundedCornerShape(16.dp),
            color = BookAmigoBrandColors.Success.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, BookAmigoBrandColors.Success.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = BookAmigoBrandColors.Success,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                    Text(
                        text = "Reference: ${result.referenceId} • Status: ${result.verificationStatus.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.Success,
                    )
                }
            }
        }

        is AgentRegistrationSubmitResult.DuplicateAccount -> Surface(
            shape = RoundedCornerShape(16.dp),
            color = BookAmigoBrandColors.Error.copy(alpha = 0.09f),
            border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.Error,
                )
                TextButton(onClick = onNavigateExistingAccount) {
                    Text("Sign in with existing account", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                }
            }
        }

        is AgentRegistrationSubmitResult.IntegrationPending -> Surface(
            shape = RoundedCornerShape(16.dp),
            color = BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = BookAmigoBrandColors.PrimaryNavy,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Registration Ready • Backend Integration Pending",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                result.missingBackendContracts.forEach { dep ->
                    Text(
                        text = "• $dep",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
            }
        }

        is AgentRegistrationSubmitResult.Error -> Surface(
            shape = RoundedCornerShape(16.dp),
            color = BookAmigoBrandColors.Error.copy(alpha = 0.09f),
            border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(AuthIcons.Warning, contentDescription = null, tint = BookAmigoBrandColors.Error, modifier = Modifier.size(18.dp))
                Text(result.message, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
            }
        }
    }
}
