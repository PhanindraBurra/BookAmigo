package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.AgentRegistrationConfig
import com.bookamigo.shared.auth.AgentRegistrationValidator
import com.bookamigo.shared.auth.DocumentUploadStatus
import com.bookamigo.shared.model.AgentOnboardingStateDto
import com.bookamigo.shared.model.AgentProfileOnboardingResponse
import com.bookamigo.shared.model.ExperienceOptionDto
import com.bookamigo.shared.model.ProfileCompletionSummaryDto
import com.bookamigo.shared.model.UpdateAgentProfileRequest
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.MediaCaptureAdapter
import com.bookamigo.shared.platform.MediaPickResult
import com.bookamigo.shared.platform.SelectedFile
import com.bookamigo.shared.ui.components.VoiceBioAssistantCard
import com.bookamigo.shared.platform.createMediaCaptureAdapter
import com.bookamigo.shared.platform.decodeImageBitmap
import com.bookamigo.shared.theme.BookAmigoBrandColors
import kotlinx.coroutines.launch

/**
 * Pure helper computing live Screen 06 profile completion from required fields.
 */
internal fun calculateProfileCompletion(
    fullName: String,
    hasProfilePhoto: Boolean,
    bio: String,
    selectedExperienceId: String?,
    selectedLanguages: Set<String>,
): ProfileCompletionSummaryDto {
    val missing = mutableListOf<String>()
    if (fullName.trim().isEmpty()) missing.add("fullName")
    if (!hasProfilePhoto) missing.add("profilePhoto")
    if (bio.trim().isEmpty()) missing.add("bio")
    if (selectedExperienceId.isNullOrBlank()) missing.add("experience")
    if (selectedLanguages.isEmpty()) missing.add("languages")
    val completed = 5 - missing.size
    val percent = ((completed * 100) / 5)
    val status = when {
        missing.isEmpty() -> "COMPLETE"
        completed <= 2 -> "NEEDS_ATTENTION"
        else -> "INCOMPLETE"
    }
    return ProfileCompletionSummaryDto(
        percent = percent,
        status = status,
        missingFields = missing,
        completedCount = completed,
        totalRequired = 5,
    )
}

/**
 * Screen 06: Agent Professional Profile Review & Completion.
 *
 * Reuses existing Screen 03 data saved in Supabase without creating duplicate Agent profiles,
 * protects verified mobile/email from silent alteration, uploads profile photos privately via
 * signed URLs, and saves updates to `GET/PATCH /agent/profile`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentProfileOnboardingScreen(
    apiClient: BookAmigoApiClient,
    onboarding: AgentOnboardingStateDto?,
    config: AgentRegistrationConfig = remember { AgentRegistrationConfig() },
    mediaCapture: MediaCaptureAdapter = remember { createMediaCaptureAdapter() },
    onBack: () -> Unit,
    onContinueToServices: (AgentOnboardingStateDto?) -> Unit,
    onSessionExpired: () -> Unit,
    onLogout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var loadedResponse by remember { mutableStateOf<AgentProfileOnboardingResponse?>(null) }

    var fullName by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var bioAudioPath by remember { mutableStateOf<String?>(null) }
    var bioAudioUrl by remember { mutableStateOf<String?>(null) }
    var bioAudioLanguage by remember { mutableStateOf("te-IN") }
    var pendingBioAudioFile by remember { mutableStateOf<SelectedFile?>(null) }
    var bioAudioUploadStatus by remember { mutableStateOf(DocumentUploadStatus.NOT_SELECTED) }
    var removeBioAudioRequested by remember { mutableStateOf(false) }
    var selectedExperienceId by remember { mutableStateOf<String?>(null) }
    var selectedLanguages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var profilePhotoPath by remember { mutableStateOf<String?>(null) }
    var removePhotoRequested by remember { mutableStateOf(false) }

    var pendingPhotoFile by remember { mutableStateOf<SelectedFile?>(null) }
    var photoUploadStatus by remember { mutableStateOf(DocumentUploadStatus.NOT_SELECTED) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var showPhotoViewer by remember { mutableStateOf(false) }

    var verificationDocPath by remember { mutableStateOf<String?>(null) }
    var pendingDocFile by remember { mutableStateOf<SelectedFile?>(null) }
    var docUploadStatus by remember { mutableStateOf(DocumentUploadStatus.NOT_SELECTED) }
    var docError by remember { mutableStateOf<String?>(null) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var bioError by remember { mutableStateOf<String?>(null) }
    var expError by remember { mutableStateOf<String?>(null) }
    var langError by remember { mutableStateOf<String?>(null) }

    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var saveSuccess by remember { mutableStateOf<String?>(null) }

    val fallbackExperiences = remember(config) {
        config.experienceOptions.map {
            ExperienceOptionDto(id = it.id, label = it.label, approxYears = it.approxYears)
        }
    }

    suspend fun uploadSelectedPhoto(file: SelectedFile): String? {
        photoUploadStatus = DocumentUploadStatus.UPLOADING
        photoError = null
        val signRes = apiClient.requestAgentProfilePhotoUploadUrl(
            fileName = file.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "profile.jpg" },
            mimeType = file.mimeType,
            sizeBytes = file.bytes.size,
        )
        return when (signRes) {
            is ApiResult.Success -> {
                when (val putRes = apiClient.uploadBytesToSignedUrl(signRes.data.signedUrl, file.mimeType, file.bytes)) {
                    is ApiResult.Success -> {
                        photoUploadStatus = DocumentUploadStatus.UPLOADED
                        profilePhotoPath = signRes.data.path
                        removePhotoRequested = false
                        signRes.data.path
                    }
                    is ApiResult.Error -> {
                        photoUploadStatus = DocumentUploadStatus.FAILED
                        photoError = putRes.message
                        null
                    }
                }
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(signRes.code)) {
                    onSessionExpired()
                } else {
                    photoUploadStatus = DocumentUploadStatus.FAILED
                    photoError = signRes.message
                }
                null
            }
        }
    }

    suspend fun uploadSelectedVerificationDoc(file: SelectedFile): String? {
        docUploadStatus = DocumentUploadStatus.UPLOADING
        docError = null
        val safeName = file.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "verification-doc.pdf" }
        val signRes = apiClient.requestAgentVerificationDocUploadUrl(
            fileName = safeName,
            mimeType = file.mimeType,
            sizeBytes = file.bytes.size,
        )
        return when (signRes) {
            is ApiResult.Success -> {
                when (val putRes = apiClient.uploadBytesToSignedUrl(signRes.data.signedUrl, file.mimeType, file.bytes)) {
                    is ApiResult.Success -> {
                        docUploadStatus = DocumentUploadStatus.UPLOADED
                        verificationDocPath = signRes.data.path
                        signRes.data.path
                    }
                    is ApiResult.Error -> {
                        docUploadStatus = DocumentUploadStatus.FAILED
                        docError = putRes.message
                        null
                    }
                }
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(signRes.code)) {
                    onSessionExpired()
                } else {
                    docUploadStatus = DocumentUploadStatus.FAILED
                    docError = signRes.message
                }
                null
            }
        }
    }

    suspend fun uploadSelectedBioAudio(file: SelectedFile): String? {
        bioAudioUploadStatus = DocumentUploadStatus.UPLOADING
        val safeName = file.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "voice-bio.m4a" }
        val signRes = apiClient.requestAgentBioAudioUploadUrl(
            fileName = safeName,
            mimeType = file.mimeType,
            sizeBytes = file.bytes.size,
        )
        return when (signRes) {
            is ApiResult.Success -> {
                when (val putRes = apiClient.uploadBytesToSignedUrl(signRes.data.signedUrl, file.mimeType, file.bytes)) {
                    is ApiResult.Success -> {
                        bioAudioUploadStatus = DocumentUploadStatus.UPLOADED
                        bioAudioPath = signRes.data.path
                        removeBioAudioRequested = false
                        signRes.data.path
                    }
                    is ApiResult.Error -> {
                        bioAudioUploadStatus = DocumentUploadStatus.FAILED
                        saveError = putRes.message
                        null
                    }
                }
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(signRes.code)) {
                    onSessionExpired()
                } else {
                    bioAudioUploadStatus = DocumentUploadStatus.FAILED
                    saveError = signRes.message
                }
                null
            }
        }
    }

    suspend fun loadProfile() {
        loading = true
        loadError = null
        when (val res = apiClient.getAgentOnboardingProfile()) {
            is ApiResult.Success -> {
                loadedResponse = res.data
                val p = res.data.profile
                fullName = p.fullName
                bio = p.bio
                bioAudioPath = p.bioAudioPath
                bioAudioUrl = p.bioAudioUrl
                p.bioAudioLanguage?.takeIf { it.isNotBlank() }?.let { bioAudioLanguage = it }
                removeBioAudioRequested = false
                pendingBioAudioFile = null
                bioAudioUploadStatus = if (!p.bioAudioPath.isNullOrBlank()) DocumentUploadStatus.UPLOADED else DocumentUploadStatus.NOT_SELECTED
                val expOpts = res.data.config.experienceOptions.ifEmpty { fallbackExperiences }
                selectedExperienceId = p.experienceLabel
                    ?: expOpts.firstOrNull { it.approxYears == p.experienceYears }?.id
                selectedLanguages = p.languages.toSet()
                profilePhotoPath = p.profilePhotoPath
                removePhotoRequested = false
                verificationDocPath = p.verificationDocPath
                docUploadStatus = if (!p.verificationDocPath.isNullOrBlank()) DocumentUploadStatus.UPLOADED else DocumentUploadStatus.NOT_SELECTED
                if (!p.profilePhotoPath.isNullOrBlank()) {
                    photoUploadStatus = DocumentUploadStatus.UPLOADED
                    val url = p.profilePhotoUrl
                    if (!url.isNullOrBlank() && previewBitmap == null) {
                        val bytes = apiClient.fetchMediaBytes(url)
                        if (bytes != null) previewBitmap = decodeImageBitmap(bytes)
                    }
                } else {
                    photoUploadStatus = DocumentUploadStatus.NOT_SELECTED
                }
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) {
                    onSessionExpired()
                    return
                }
                loadError = res.message
            }
        }
        loading = false
    }

    LaunchedEffect(apiClient) {
        loadProfile()
    }

    fun handlePhotoPick(picker: suspend () -> MediaPickResult) {
        scope.launch {
            photoError = null
            saveError = null
            when (val res = picker()) {
                is MediaPickResult.Success -> {
                    val err = AgentRegistrationValidator.validateAttachment(res.file, config.profilePhotoRule)
                    if (err != null) {
                        photoUploadStatus = DocumentUploadStatus.FAILED
                        photoError = err
                    } else {
                        pendingPhotoFile = res.file
                        previewBitmap = decodeImageBitmap(res.file.bytes)
                        uploadSelectedPhoto(res.file)
                    }
                }
                is MediaPickResult.PermissionDenied -> {
                    photoError = res.message
                }
                is MediaPickResult.Error -> {
                    photoError = res.message
                }
                MediaPickResult.Cancelled -> Unit
            }
        }
    }

    val experienceOptions = loadedResponse?.config?.experienceOptions?.ifEmpty { fallbackExperiences } ?: fallbackExperiences
    val languageOptions = loadedResponse?.config?.languageOptions?.ifEmpty { config.languageOptions } ?: config.languageOptions
    val maxBio = loadedResponse?.config?.maxBioLength ?: config.maxBioLength

    val hasVoiceAudio = !removeBioAudioRequested && (!bioAudioPath.isNullOrBlank() || pendingBioAudioFile != null)
    val effectiveBioForCompletion = bio.ifBlank { if (hasVoiceAudio) "Voice introduction recorded" else "" }
    val liveCompletion = calculateProfileCompletion(
        fullName = fullName,
        hasProfilePhoto = !removePhotoRequested && !profilePhotoPath.isNullOrBlank(),
        bio = effectiveBioForCompletion,
        selectedExperienceId = selectedExperienceId,
        selectedLanguages = selectedLanguages,
    )

    fun saveProfile(continueNext: Boolean) {
        if (saving) return
        saveError = null
        saveSuccess = null

        val trimmedName = fullName.trim()
        val trimmedBio = bio.trim()
        val selectedExp = experienceOptions.firstOrNull { it.id == selectedExperienceId }

        nameError = if (trimmedName.isEmpty()) "Please enter your full name." else null
        bioError = when {
            trimmedBio.isEmpty() && !hasVoiceAudio -> "Please describe your experience or record a voice introduction."
            trimmedBio.length > maxBio -> "Biography must be $maxBio characters or fewer."
            else -> null
        }
        expError = if (selectedExp == null) "Please select your years of experience." else null
        langError = if (selectedLanguages.isEmpty()) "Select at least one language you speak." else null

        if (continueNext && (removePhotoRequested || profilePhotoPath.isNullOrBlank()) && pendingPhotoFile == null) {
            photoError = "Please upload your profile photo to complete your professional profile."
        }

        val hasFieldError = listOfNotNull(nameError, bioError, expError, langError).isNotEmpty() ||
            (continueNext && (removePhotoRequested || profilePhotoPath.isNullOrBlank()) && pendingPhotoFile == null)
        if (hasFieldError) return

        scope.launch {
            saving = true
            var resolvedPhotoPath = profilePhotoPath
            if (pendingPhotoFile != null && photoUploadStatus != DocumentUploadStatus.UPLOADED) {
                resolvedPhotoPath = uploadSelectedPhoto(pendingPhotoFile!!)
                if (resolvedPhotoPath == null) {
                    saving = false
                    return@launch
                }
            }
            var resolvedDocPath = verificationDocPath
            if (pendingDocFile != null && docUploadStatus != DocumentUploadStatus.UPLOADED) {
                resolvedDocPath = uploadSelectedVerificationDoc(pendingDocFile!!)
                if (resolvedDocPath == null) {
                    saving = false
                    return@launch
                }
            }
            var resolvedAudioPath = bioAudioPath
            if (pendingBioAudioFile != null && bioAudioUploadStatus != DocumentUploadStatus.UPLOADED) {
                resolvedAudioPath = uploadSelectedBioAudio(pendingBioAudioFile!!)
                if (resolvedAudioPath == null) {
                    saving = false
                    return@launch
                }
            }

            val req = UpdateAgentProfileRequest(
                fullName = trimmedName,
                bio = trimmedBio.ifBlank { if (!removeBioAudioRequested && !resolvedAudioPath.isNullOrBlank()) "Voice introduction recorded for admin review." else "" },
                experienceYears = selectedExp?.approxYears,
                experienceLabel = selectedExp?.id,
                languages = selectedLanguages.toList(),
                profilePhotoPath = if (removePhotoRequested) null else resolvedPhotoPath,
                removeProfilePhoto = removePhotoRequested,
                verificationDocPath = resolvedDocPath,
                bioAudioPath = if (removeBioAudioRequested) null else resolvedAudioPath,
                bioAudioLanguage = bioAudioLanguage,
                removeBioAudio = removeBioAudioRequested,
            )

            when (val res = apiClient.updateAgentOnboardingProfile(req)) {
                is ApiResult.Success -> {
                    loadedResponse = res.data
                    profilePhotoPath = res.data.profile.profilePhotoPath
                    verificationDocPath = res.data.profile.verificationDocPath
                    bioAudioPath = res.data.profile.bioAudioPath
                    bioAudioUrl = res.data.profile.bioAudioUrl
                    pendingPhotoFile = null
                    pendingDocFile = null
                    pendingBioAudioFile = null
                    saveSuccess = "Professional profile saved successfully."
                    saving = false
                    if (continueNext) {
                        if (res.data.completion.missingFields.isEmpty()) {
                            onContinueToServices(res.data.onboarding)
                        } else {
                            saveError = "Complete all required profile sections before continuing."
                        }
                    }
                }
                is ApiResult.Error -> {
                    saving = false
                    if (isSessionFailureCode(res.code)) {
                        onSessionExpired()
                    } else {
                        saveError = res.message
                    }
                }
            }
        }
    }

    if (showPhotoViewer && previewBitmap != null) {
        AlertDialog(
            onDismissRequest = { showPhotoViewer = false },
            confirmButton = {
                TextButton(onClick = { showPhotoViewer = false }) { Text("Close") }
            },
            title = { Text("Profile Photograph") },
            text = {
                Image(
                    bitmap = previewBitmap!!,
                    contentDescription = "Profile photo preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AgentOnboardingTopHeader(
                activeStage = AgentOnboardingUiStage.PROFILE,
                onboarding = loadedResponse?.onboarding ?: onboarding,
                canNavigateBack = true,
                onBack = onBack,
                onLogout = onLogout,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Your Professional Profile",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = "Complete your profile so customers can understand your experience and services.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }

            if (loading) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BookAmigoBrandColors.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                        Text("Loading your saved profile…", color = BookAmigoBrandColors.SecondaryText)
                    }
                }
            } else if (loadError != null && loadedResponse == null) {
                OnboardingErrorRetryBanner(
                    message = loadError!!,
                    onRetry = { scope.launch { loadProfile() } },
                )
            } else {
                // Live Profile Completion Indicator
                val completionLabel = when (liveCompletion.status) {
                    "COMPLETE" -> "Complete"
                    "NEEDS_ATTENTION" -> "Needs attention"
                    else -> "Incomplete"
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = BookAmigoBrandColors.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Profile completion: ${liveCompletion.percent}%",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                            VerificationStatusBadge(
                                label = completionLabel,
                                isPositive = liveCompletion.status == "COMPLETE",
                                isWarning = liveCompletion.status == "NEEDS_ATTENTION",
                            )
                        }
                        LinearProgressIndicator(
                            progress = { liveCompletion.percent / 100f },
                            color = if (liveCompletion.status == "COMPLETE") BookAmigoBrandColors.Success else BookAmigoBrandColors.PrimaryNavy,
                            trackColor = BookAmigoBrandColors.LightBackground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                    }
                }

                // SECTION A – PROFILE PHOTO
                ProfileSectionCard(title = "Section A • Profile Photo", subtitle = "Shown on your professional profile. Never displays identity documents.") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(BookAmigoBrandColors.LightBackground)
                                .border(1.5.dp, BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.35f), CircleShape)
                                .clickable(enabled = previewBitmap != null) { showPhotoViewer = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (previewBitmap != null && !removePhotoRequested) {
                                Image(
                                    bitmap = previewBitmap!!,
                                    contentDescription = "Profile photograph",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = BookAmigoBrandColors.SecondaryText,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = when {
                                    photoUploadStatus == DocumentUploadStatus.UPLOADING -> "Uploading photo…"
                                    photoUploadStatus == DocumentUploadStatus.UPLOADED && !removePhotoRequested -> "Profile photo ready"
                                    photoUploadStatus == DocumentUploadStatus.FAILED -> "Upload failed"
                                    else -> "No profile photo uploaded"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                            Text(
                                text = "JPEG, PNG or WEBP • Max 5 MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { handlePhotoPick { mediaCapture.capturePhoto() } },
                            enabled = photoUploadStatus != DocumentUploadStatus.UPLOADING,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera")
                        }
                        OutlinedButton(
                            onClick = { handlePhotoPick { mediaCapture.pickImageFromGallery() } },
                            enabled = photoUploadStatus != DocumentUploadStatus.UPLOADING,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery")
                        }
                        if (previewBitmap != null && !removePhotoRequested) {
                            OutlinedButton(
                                onClick = { showPhotoViewer = true },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("View")
                            }
                        }
                        if ((!profilePhotoPath.isNullOrBlank() || pendingPhotoFile != null) && !removePhotoRequested) {
                            OutlinedButton(
                                onClick = {
                                    removePhotoRequested = true
                                    pendingPhotoFile = null
                                    photoUploadStatus = DocumentUploadStatus.NOT_SELECTED
                                    photoError = null
                                },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = BookAmigoBrandColors.Error, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Remove", color = BookAmigoBrandColors.Error)
                            }
                        }
                    }

                    if (photoUploadStatus == DocumentUploadStatus.FAILED && pendingPhotoFile != null) {
                        OutlinedButton(
                            onClick = { scope.launch { uploadSelectedPhoto(pendingPhotoFile!!) } },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Retry Photo Upload")
                        }
                    }

                    photoError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                    }
                }

                // SECTION B – PERSONAL INFORMATION
                val profile = loadedResponse?.profile
                ProfileSectionCard(title = "Section B • Personal Information", subtitle = "Verified contact details are locked for account security.") {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            nameError = null
                            saveSuccess = null
                        },
                        label = { Text("Full Name") },
                        singleLine = true,
                        isError = nameError != null,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        colors = profileFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    nameError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error) }

                    ReadOnlyContactRow(
                        label = "Mobile Number",
                        value = profile?.phone.orEmpty().ifBlank { "Not available" },
                        badgeText = if (profile?.mobileVerified == true) "Verified" else "Not verified",
                        isVerified = profile?.mobileVerified == true,
                    )
                    ReadOnlyContactRow(
                        label = "Email Address",
                        value = profile?.email.orEmpty().ifBlank { "Not provided" },
                        badgeText = if (profile?.emailVerified == true) "Verified" else "Contact only",
                        isVerified = profile?.emailVerified == true,
                    )
                }

                // SECTION C – PROFESSIONAL BIOGRAPHY
                ProfileSectionCard(title = "Section C • About Your Professional Experience", subtitle = "Reused from registration when available. Type or speak in Telugu / English.") {
                    VoiceBioAssistantCard(
                        languageTag = bioAudioLanguage,
                        onLanguageChange = {
                            bioAudioLanguage = it
                            saveSuccess = null
                        },
                        hasAudioAttached = hasVoiceAudio,
                        audioBytes = pendingBioAudioFile?.bytes,
                        savedAudioUrl = if (removeBioAudioRequested) null else bioAudioUrl,
                        onTranscriptCaptured = { transcript, capturedAudio ->
                            bio = (if (bio.isBlank()) transcript else "${bio.trim()} $transcript").take(maxBio)
                            if (capturedAudio != null) {
                                pendingBioAudioFile = capturedAudio
                                bioAudioUploadStatus = DocumentUploadStatus.READY_LOCAL
                                removeBioAudioRequested = false
                            }
                            bioError = null
                            saveSuccess = null
                        },
                        onAudioRecorded = { recordedFile ->
                            pendingBioAudioFile = recordedFile
                            bioAudioUploadStatus = DocumentUploadStatus.READY_LOCAL
                            removeBioAudioRequested = false
                            bioError = null
                            saveSuccess = null
                        },
                        onRemoveAudio = {
                            pendingBioAudioFile = null
                            bioAudioPath = null
                            bioAudioUrl = null
                            removeBioAudioRequested = true
                            bioAudioUploadStatus = DocumentUploadStatus.NOT_SELECTED
                            saveSuccess = null
                        },
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { raw ->
                            if (raw.length <= maxBio) {
                                bio = raw
                                bioError = null
                                saveSuccess = null
                            }
                        },
                        label = { Text("About Your Professional Experience") },
                        placeholder = { Text("Describe your experience, reliability, and areas of work.") },
                        minLines = 3,
                        maxLines = 6,
                        isError = bioError != null,
                        colors = profileFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = bioError ?: "Trimmed automatically when saved.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (bioError != null) BookAmigoBrandColors.Error else BookAmigoBrandColors.SecondaryText,
                        )
                        Text(
                            text = "${bio.length}/$maxBio",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                }

                // SECTION D – EXPERIENCE
                ProfileSectionCard(title = "Section D • Experience", subtitle = "Select your professional experience range.") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        experienceOptions.forEach { option ->
                            val selected = selectedExperienceId == option.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedExperienceId = option.id
                                    expError = null
                                    saveSuccess = null
                                },
                                label = { Text(option.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BookAmigoBrandColors.SecondaryGold,
                                    selectedLabelColor = BookAmigoBrandColors.PrimaryNavy,
                                ),
                            )
                        }
                    }
                    expError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error) }
                }

                // SECTION E – LANGUAGES
                ProfileSectionCard(title = "Section E • Languages You Speak", subtitle = "Select all languages you can communicate with customers in.") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        languageOptions.forEach { language ->
                            val selected = language in selectedLanguages
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedLanguages = if (selected) {
                                        selectedLanguages - language
                                    } else {
                                        selectedLanguages + language
                                    }
                                    langError = null
                                    saveSuccess = null
                                },
                                label = { Text(language) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BookAmigoBrandColors.SecondaryGold,
                                    selectedLabelColor = BookAmigoBrandColors.PrimaryNavy,
                                ),
                            )
                        }
                    }
                    langError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error) }
                }

                // VERIFICATION DOCUMENT – Sent to Admin Panel for approval
                ProfileSectionCard(
                    title = "Verification Document (Admin Review)",
                    subtitle = "Upload your Aadhaar or Government ID proof. Admin must approve your document before your agent dashboard unlocks.",
                ) {
                    Text(
                        text = when {
                            docUploadStatus == DocumentUploadStatus.UPLOADING -> "Uploading document securely to Admin review…"
                            docUploadStatus == DocumentUploadStatus.UPLOADED && !verificationDocPath.isNullOrBlank() -> "Uploaded and sent for Admin review"
                            docUploadStatus == DocumentUploadStatus.FAILED -> "Upload failed — please retry"
                            else -> "No verification document uploaded yet (PDF, JPEG, PNG or WEBP • Max 5 MB)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (docUploadStatus == DocumentUploadStatus.UPLOADED) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (docUploadStatus == DocumentUploadStatus.FAILED) BookAmigoBrandColors.Error else BookAmigoBrandColors.PrimaryText,
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                docError = null
                                when (val picked = mediaCapture.pickDocument(listOf("image/jpeg", "image/png", "image/webp", "application/pdf"))) {
                                    is MediaPickResult.Success -> {
                                        val err = AgentRegistrationValidator.validateAttachment(picked.file, config.aadhaarDocRule)
                                        if (err != null) {
                                            docUploadStatus = DocumentUploadStatus.FAILED
                                            docError = err
                                        } else {
                                            pendingDocFile = picked.file
                                            uploadSelectedVerificationDoc(picked.file)
                                        }
                                    }
                                    is MediaPickResult.PermissionDenied -> docError = picked.message
                                    is MediaPickResult.Error -> docError = picked.message
                                    MediaPickResult.Cancelled -> Unit
                                }
                            }
                        },
                        enabled = docUploadStatus != DocumentUploadStatus.UPLOADING,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(if (verificationDocPath.isNullOrBlank()) "Upload ID Document" else "Replace ID Document")
                    }
                    docError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error) }
                }

                // SECTION F – PROFILE REVIEW & ACTIONS
                val selectedExpLabel = experienceOptions.firstOrNull { it.id == selectedExperienceId }?.label ?: "Not selected"
                ProfileSectionCard(title = "Section F • Profile Review", subtitle = "Verify details before continuing to service configuration.") {
                    ReviewSummaryRow("Name", fullName.trim().ifBlank { "Missing" })
                    ReviewSummaryRow("Photo", if (!removePhotoRequested && !profilePhotoPath.isNullOrBlank()) "Uploaded" else "Required")
                    ReviewSummaryRow("ID Document", if (!verificationDocPath.isNullOrBlank()) "Sent to Admin" else "Recommended")
                    ReviewSummaryRow("Experience", selectedExpLabel)
                    ReviewSummaryRow("Languages", selectedLanguages.joinToString(", ").ifBlank { "None selected" })
                    ReviewSummaryRow("Biography", bio.trim().take(90).ifBlank { "Missing" })
                }

                saveError?.let { err -> OnboardingErrorRetryBanner(message = err) }
                saveSuccess?.let { msg -> OnboardingSuccessBanner(message = msg) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { saveProfile(continueNext = false) },
                        enabled = !saving,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Text("Save Changes", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { saveProfile(continueNext = true) },
                        enabled = !saving,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoBrandColors.SecondaryGold,
                            contentColor = BookAmigoBrandColors.PrimaryNavy,
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(52.dp),
                    ) {
                        if (saving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Saving…", fontWeight = FontWeight.Bold)
                        } else {
                            Text("Save & Continue", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }
            content()
        }
    }
}

@Composable
private fun ReadOnlyContactRow(
    label: String,
    value: String,
    badgeText: String,
    isVerified: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = BookAmigoBrandColors.LightBackground,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = BookAmigoBrandColors.PrimaryText)
            }
            VerificationStatusBadge(label = badgeText, isPositive = isVerified)
        }
    }
}

@Composable
private fun ReviewSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = BookAmigoBrandColors.PrimaryText)
    }
}

@Composable
private fun profileFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = BookAmigoBrandColors.PrimaryText,
    unfocusedTextColor = BookAmigoBrandColors.PrimaryText,
    focusedBorderColor = BookAmigoBrandColors.PrimaryNavy,
    unfocusedBorderColor = BookAmigoBrandColors.BorderSubtle,
    errorBorderColor = BookAmigoBrandColors.Error,
    focusedContainerColor = BookAmigoBrandColors.White,
    unfocusedContainerColor = BookAmigoBrandColors.White,
)
