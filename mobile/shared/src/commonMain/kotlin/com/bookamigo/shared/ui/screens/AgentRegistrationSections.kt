package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Plumbing
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.AgentAuthConfig
import com.bookamigo.shared.auth.AgentAuthValidator
import com.bookamigo.shared.auth.AgentRegistrationConfig
import com.bookamigo.shared.auth.AgentRegistrationFieldErrors
import com.bookamigo.shared.auth.AgentRegistrationFormState
import com.bookamigo.shared.auth.AgentRegistrationStep
import com.bookamigo.shared.auth.AgentRegistrationValidator
import com.bookamigo.shared.platform.SelectedFile
import com.bookamigo.shared.ui.components.ServiceVisualThumbnail
import com.bookamigo.shared.ui.components.VoiceBioAssistantCard
import com.bookamigo.shared.ui.components.serviceCategoryDrawable
import com.bookamigo.shared.auth.AgentVerificationStatus
import com.bookamigo.shared.auth.AgentWorkTypeOption
import com.bookamigo.shared.auth.ContactVerificationStatus
import com.bookamigo.shared.auth.CountryDialCode
import com.bookamigo.shared.auth.DocumentUploadStatus
import com.bookamigo.shared.auth.RegistrationAttachment
import com.bookamigo.shared.auth.ServiceCategoryItem
import com.bookamigo.shared.platform.currentUtcMillis
import com.bookamigo.shared.platform.decodeImageBitmap
import com.bookamigo.shared.platform.formatEpochMillisToDisplayDate
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.AuthIcons
import com.bookamigo.shared.ui.components.BookAmigoLegalDocument
import com.bookamigo.shared.ui.components.BookAmigoLegalDialog

@Composable
internal fun RegistrationSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }
            content()
        }
    }
}

@Composable
internal fun RegistrationFieldError(message: String?) {
    if (message.isNullOrBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = AuthIcons.Warning,
            contentDescription = null,
            tint = BookAmigoBrandColors.Error,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = BookAmigoBrandColors.Error,
        )
    }
}

@Composable
internal fun registrationFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = BookAmigoBrandColors.PrimaryText,
    unfocusedTextColor = BookAmigoBrandColors.PrimaryText,
    focusedPlaceholderColor = BookAmigoBrandColors.SecondaryText,
    unfocusedPlaceholderColor = BookAmigoBrandColors.SecondaryText,
    focusedBorderColor = BookAmigoBrandColors.PrimaryNavy,
    unfocusedBorderColor = BookAmigoBrandColors.BorderSubtle,
    errorBorderColor = BookAmigoBrandColors.Error,
    cursorColor = BookAmigoBrandColors.SecondaryGold,
    focusedContainerColor = BookAmigoBrandColors.White,
    unfocusedContainerColor = BookAmigoBrandColors.White,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PersonalDetailsSection(
    state: AgentRegistrationFormState,
    errors: AgentRegistrationFieldErrors,
    onNameChange: (String) -> Unit,
    onCaptureProfilePhoto: () -> Unit,
    onPickProfilePhotoGallery: () -> Unit,
    onRemoveProfilePhoto: () -> Unit,
    onDobSelected: (Long, String) -> Unit,
    onClearDob: () -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }

    RegistrationSectionCard(
        title = "Personal Information",
        subtitle = "Tell us a little about yourself.",
    ) {
        // A1. Full Name
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Full Name *",
                style = MaterialTheme.typography.labelLarge,
                color = BookAmigoBrandColors.PrimaryText,
            )
            OutlinedTextField(
                value = state.fullName,
                onValueChange = onNameChange,
                placeholder = { Text("Enter your full name") },
                leadingIcon = {
                    Icon(
                        imageVector = AuthIcons.Customer,
                        contentDescription = null,
                        tint = BookAmigoBrandColors.PrimaryNavy,
                    )
                },
                isError = errors.fullName != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(14.dp),
                colors = registrationFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            RegistrationFieldError(errors.fullName)
        }

        // A2. Profile Photograph
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Upload your profile photo *",
                style = MaterialTheme.typography.labelLarge,
                color = BookAmigoBrandColors.PrimaryText,
            )
            Text(
                text = "Customers use this clear photo to recognize you. Accepted: JPG, PNG, WEBP (max 5 MB).",
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
            )

            AttachmentPreviewCard(
                attachment = state.profilePhoto,
                emptyLabel = "No profile photo selected",
                emptyIcon = AuthIcons.Customer,
                isCirclePreview = true,
                captureLabel = if (state.profilePhoto == null) "Camera" else "Retake",
                galleryLabel = if (state.profilePhoto == null) "Gallery" else "Replace",
                onCapture = onCaptureProfilePhoto,
                onPickGallery = onPickProfilePhotoGallery,
                onPickDocument = null,
                onRemove = onRemoveProfilePhoto,
                onRetry = null,
            )
            RegistrationFieldError(errors.profilePhoto)
        }

        // A3. Date of Birth (Optional / Proposed field)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Date of Birth",
                    style = MaterialTheme.typography.labelLarge,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Surface(
                    color = BookAmigoBrandColors.LightBackground,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = "Optional (Proposed)",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BookAmigoBrandColors.White,
                border = BorderStroke(
                    1.dp,
                    if (errors.dateOfBirth != null) BookAmigoBrandColors.Error else BookAmigoBrandColors.BorderSubtle,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { showDatePicker = true },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = BookAmigoBrandColors.PrimaryNavy,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = state.dateOfBirthDisplay.ifBlank { "Select date of birth (optional)" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state.dateOfBirthDisplay.isBlank()) {
                                BookAmigoBrandColors.SecondaryText
                            } else {
                                BookAmigoBrandColors.PrimaryText
                            },
                        )
                    }
                    if (state.dateOfBirthUtcMillis != null) {
                        IconButton(
                            onClick = onClearDob,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear date of birth",
                                tint = BookAmigoBrandColors.SecondaryText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            RegistrationFieldError(errors.dateOfBirth)
        }
    }

    if (showDatePicker) {
        val maxMillis = remember { currentUtcMillis() }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.dateOfBirthUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= maxMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = pickerState.selectedDateMillis
                        if (selected != null && selected <= maxMillis) {
                            onDobSelected(selected, formatEpochMillisToDisplayDate(selected))
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Select", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = BookAmigoBrandColors.SecondaryText)
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ContactDetailsSection(
    state: AgentRegistrationFormState,
    errors: AgentRegistrationFieldErrors,
    onCountryCodeChange: (CountryDialCode) -> Unit,
    onCustomCountryCodeInput: (String) -> Unit,
    onMobileChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
) {
    var dialMenuOpen by remember { mutableStateOf(false) }
    var customCodeMode by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }

    RegistrationSectionCard(
        title = "Contact Information",
        subtitle = "Provide your mobile number (email is optional).",
    ) {
        // B1. Mobile Number
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Mobile Number *",
                    style = MaterialTheme.typography.labelLarge,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                VerificationStatusBadge(label = state.mobileVerificationStatus.label)
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackFields = maxWidth < 310.dp
                if (stackFields) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CountryCodePickerBox(
                            countryCode = state.countryCode,
                            customCodeMode = customCodeMode,
                            menuOpen = dialMenuOpen,
                            onMenuOpenChange = { dialMenuOpen = it },
                            onSelectPreset = {
                                customCodeMode = false
                                onCountryCodeChange(it)
                            },
                            onEnableCustom = { customCodeMode = true },
                            onCustomCodeChange = onCustomCountryCodeInput,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MobileNumberField(
                            value = state.mobileDigits,
                            onValueChange = onMobileChange,
                            isError = errors.mobileNumber != null,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        CountryCodePickerBox(
                            countryCode = state.countryCode,
                            customCodeMode = customCodeMode,
                            menuOpen = dialMenuOpen,
                            onMenuOpenChange = { dialMenuOpen = it },
                            onSelectPreset = {
                                customCodeMode = false
                                onCountryCodeChange(it)
                            },
                            onEnableCustom = { customCodeMode = true },
                            onCustomCodeChange = onCustomCountryCodeInput,
                            modifier = Modifier.width(120.dp),
                        )
                        MobileNumberField(
                            value = state.mobileDigits,
                            onValueChange = onMobileChange,
                            isError = errors.mobileNumber != null,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            RegistrationFieldError(errors.mobileNumber)
        }

        // B2. Email Address
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Email Address (Optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                VerificationStatusBadge(
                    label = if (state.email.isBlank()) "Optional" else state.emailVerificationStatus.label,
                )
            }
            OutlinedTextField(
                value = state.email,
                onValueChange = onEmailChange,
                placeholder = { Text("Enter your email address (optional)") },
                leadingIcon = {
                    Icon(
                        imageVector = AuthIcons.Email,
                        contentDescription = null,
                        tint = BookAmigoBrandColors.PrimaryNavy,
                    )
                },
                isError = errors.email != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                colors = registrationFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            RegistrationFieldError(errors.email)
        }

        // B2.5 Strong Password & Confirm Password
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Create Strong Password *",
                style = MaterialTheme.typography.labelLarge,
                color = BookAmigoBrandColors.PrimaryText,
            )
            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                placeholder = { Text("Min 8 chars, upper, lower, digit & special") },
                leadingIcon = {
                    Icon(
                        imageVector = AuthIcons.Password,
                        contentDescription = null,
                        tint = BookAmigoBrandColors.PrimaryNavy,
                    )
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = errors.password != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(14.dp),
                colors = registrationFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Used for direct password sign-in after first-time mobile OTP verification.",
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
            )
            RegistrationFieldError(errors.password)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Confirm Password *",
                style = MaterialTheme.typography.labelLarge,
                color = BookAmigoBrandColors.PrimaryText,
            )
            OutlinedTextField(
                value = state.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                placeholder = { Text("Re-enter your password") },
                leadingIcon = {
                    Icon(
                        imageVector = AuthIcons.Password,
                        contentDescription = null,
                        tint = BookAmigoBrandColors.PrimaryNavy,
                    )
                },
                trailingIcon = {
                    IconButton(onClick = { confirmVisible = !confirmVisible }) {
                        Icon(
                            imageVector = if (confirmVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (confirmVisible) "Hide password" else "Show password",
                            tint = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                },
                visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = errors.confirmPassword != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(14.dp),
                colors = registrationFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            RegistrationFieldError(errors.confirmPassword)
        }

        // B3. First-time OTP verification boundary notice
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BookAmigoBrandColors.GoldTintSurface,
            border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "First-time mobile OTP + Password sign-in",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                )
                Text(
                    text = "After registration, you will verify your mobile number once via SMS OTP. Every sign-in after that uses your mobile number and password directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }
        }
    }
}

@Composable
private fun CountryCodePickerBox(
    countryCode: CountryDialCode,
    customCodeMode: Boolean,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onSelectPreset: (CountryDialCode) -> Unit,
    onEnableCustom: () -> Unit,
    onCustomCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (customCodeMode) {
        OutlinedTextField(
            value = countryCode.code,
            onValueChange = onCustomCodeChange,
            singleLine = true,
            label = { Text("Code") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(14.dp),
            colors = registrationFieldColors(),
            trailingIcon = {
                IconButton(onClick = { onMenuOpenChange(true) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Choose preset code", modifier = Modifier.size(16.dp))
                }
            },
            modifier = modifier,
        )
    } else {
        Box(modifier = modifier) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BookAmigoBrandColors.LightBackground,
                border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.DropdownList) { onMenuOpenChange(true) }
                    .defaultMinSize(minHeight = 56.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = "${countryCode.iso} ${countryCode.code}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                }
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { onMenuOpenChange(false) },
            ) {
                AgentAuthConfig.supportedCountryCodes.forEach { preset ->
                    DropdownMenuItem(
                        text = { Text(preset.label) },
                        onClick = {
                            onMenuOpenChange(false)
                            onSelectPreset(preset)
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Other country code…", fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        onMenuOpenChange(false)
                        onEnableCustom()
                    },
                )
            }
        }
    }
}

@Composable
private fun MobileNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text("Enter your mobile number") },
        leadingIcon = {
            Icon(
                imageVector = AuthIcons.Mobile,
                contentDescription = null,
                tint = BookAmigoBrandColors.PrimaryNavy,
            )
        },
        isError = isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(14.dp),
        colors = registrationFieldColors(),
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfessionalDetailsSection(
    state: AgentRegistrationFormState,
    config: AgentRegistrationConfig,
    errors: AgentRegistrationFieldErrors,
    onBioChange: (String) -> Unit,
    onBioAudioLanguageChange: (String) -> Unit = {},
    onVoiceTranscriptCaptured: (transcript: String, audioFile: SelectedFile?) -> Unit = { _, _ -> },
    onVoiceAudioRecorded: (SelectedFile) -> Unit = {},
    onRemoveBioAudio: () -> Unit = {},
    onSelectExperience: (String) -> Unit,
    onToggleLanguage: (String) -> Unit,
    onSelectWorkType: (AgentWorkTypeOption) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    RegistrationSectionCard(
        title = "Professional Information",
        subtitle = "Help customers understand your experience and skills.",
    ) {
        // C1. About You (Multiline + Voice Message & Telugu Transcription + Character counter)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (config.isBioMandatory) "About You *" else "About You",
                    style = MaterialTheme.typography.labelLarge,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = "${state.bio.trim().length} / ${config.maxBioLength}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.bio.trim().length > config.maxBioLength) {
                        BookAmigoBrandColors.Error
                    } else {
                        BookAmigoBrandColors.SecondaryText
                    },
                )
            }
            VoiceBioAssistantCard(
                languageTag = state.bioAudioLanguage,
                onLanguageChange = onBioAudioLanguageChange,
                hasAudioAttached = state.bioAudio != null,
                audioBytes = state.bioAudio?.file?.bytes,
                onTranscriptCaptured = onVoiceTranscriptCaptured,
                onAudioRecorded = onVoiceAudioRecorded,
                onRemoveAudio = onRemoveBioAudio,
            )
            OutlinedTextField(
                value = state.bio,
                onValueChange = { raw ->
                    if (raw.length <= config.maxBioLength + 20) onBioChange(raw)
                },
                placeholder = { Text("Describe your experience or tap the mic above to speak in Telugu / English.") },
                minLines = 4,
                maxLines = 6,
                isError = errors.bio != null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(14.dp),
                colors = registrationFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            RegistrationFieldError(errors.bio)
        }

        // C2. Experience
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Years of Experience *",
                    style = MaterialTheme.typography.labelLarge,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Surface(
                    color = BookAmigoBrandColors.LightBackground,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = "Proposed brackets",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                config.experienceOptions.forEach { option ->
                    SelectableOptionChip(
                        label = option.label,
                        selected = state.selectedExperienceId == option.id,
                        onClick = { onSelectExperience(option.id) },
                    )
                }
            }
            RegistrationFieldError(errors.experience)
        }

        // C3. Languages
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Languages You Speak *",
                style = MaterialTheme.typography.labelLarge,
                color = BookAmigoBrandColors.PrimaryText,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                config.languageOptions.forEach { language ->
                    SelectableOptionChip(
                        label = language,
                        selected = language in state.selectedLanguages,
                        onClick = { onToggleLanguage(language) },
                    )
                }
            }
            RegistrationFieldError(errors.languages)
        }
    }

    RegistrationSectionCard(
        title = "How would you like to work with BookAmigo?",
        subtitle = "Select the work arrangement you want for your BookAmigo account. You can request a change later for Super Admin review.",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AgentWorkTypeOption.entries.forEach { option ->
                val selected = state.selectedWorkType == option
                Surface(
                    onClick = { onSelectWorkType(option) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.LightBackground,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) BookAmigoBrandColors.White else BookAmigoBrandColors.PrimaryText,
                            )
                            Text(
                                text = option.shortDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) {
                                    BookAmigoBrandColors.White.copy(alpha = 0.85f)
                                } else {
                                    BookAmigoBrandColors.SecondaryText
                                },
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (selected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.White,
                            border = BorderStroke(
                                1.dp,
                                if (selected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
                            ),
                            modifier = Modifier.size(22.dp),
                        ) {
                            if (selected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(BookAmigoBrandColors.PrimaryNavy),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        RegistrationFieldError(errors.workType)
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServicesAndPreferencesSection(
    state: AgentRegistrationFormState,
    config: AgentRegistrationConfig,
    categories: List<ServiceCategoryItem>,
    categoriesLoading: Boolean,
    errors: AgentRegistrationFieldErrors,
    onToggleCategory: (String) -> Unit,
    onHourlyRateChange: (String) -> Unit,
    onSelectRadiusPreset: (Int) -> Unit,
    onRadiusInputChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Section D: Service Category Selection (All 18 exact categories)
        RegistrationSectionCard(
            title = "Select Your Services",
            subtitle = "Choose the services you are qualified to provide.",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Selected: ${state.selectedCategorySlugs.size} of ${categories.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                )
                if (categoriesLoading) {
                    Text(
                        text = "Syncing catalogue…",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val twoColumns = maxWidth >= 560.dp
                if (twoColumns) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        categories.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { cat ->
                                    CategorySelectableCard(
                                        category = cat,
                                        selected = cat.slug in state.selectedCategorySlugs,
                                        onClick = { onToggleCategory(cat.slug) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    )
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        categories.forEach { cat ->
                            CategorySelectableCard(
                                category = cat,
                                selected = cat.slug in state.selectedCategorySlugs,
                                onClick = { onToggleCategory(cat.slug) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            RegistrationFieldError(errors.categories)
        }

        // Section E: Service Preferences
        RegistrationSectionCard(
            title = "Service Preferences",
            subtitle = "Set your initial service preferences.",
        ) {
            // E1. Hourly Rate (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Hourly Rate (Optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                OutlinedTextField(
                    value = state.defaultHourlyRateInput,
                    onValueChange = onHourlyRateChange,
                    placeholder = { Text("Optional — leave blank for standard catalog rates") },
                    prefix = {
                        Text(
                            text = "₹ INR ",
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                    },
                    suffix = {
                        Text(
                            text = "/ hr",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    },
                    isError = errors.hourlyRate != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = registrationFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Optional — if left blank, BookAmigo uses standard catalog rates. Category-specific rates can also be adjusted later.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
                RegistrationFieldError(errors.hourlyRate)
            }

            // E2. Service Area Radius
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Service Area Radius *",
                    style = MaterialTheme.typography.labelLarge,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    config.radiusOptionsKm.forEach { km ->
                        SelectableOptionChip(
                            label = "$km km",
                            selected = state.serviceRadiusKmInput == km.toString(),
                            onClick = { onSelectRadiusPreset(km) },
                        )
                    }
                }
                OutlinedTextField(
                    value = state.serviceRadiusKmInput,
                    onValueChange = onRadiusInputChange,
                    placeholder = { Text("Enter service radius") },
                    suffix = {
                        Text(
                            text = "km",
                            fontWeight = FontWeight.SemiBold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                    },
                    isError = errors.serviceRadius != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = registrationFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Radius limits remain configurable and subject to server-side platform rules. Continuous location access is not requested during registration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
                RegistrationFieldError(errors.serviceRadius)
            }
        }
    }
}

@Composable
internal fun IdentityAndLegalSection(
    state: AgentRegistrationFormState,
    errors: AgentRegistrationFieldErrors,
    onCaptureAadhaar: () -> Unit,
    onPickAadhaarGallery: () -> Unit,
    onPickAadhaarDocument: () -> Unit,
    onRemoveAadhaar: () -> Unit,
    onRetryAadhaar: () -> Unit,
    onScrolledTermsToEnd: () -> Unit,
    onScrolledPrivacyToEnd: () -> Unit,
    onToggleTermsAccepted: (Boolean) -> Unit,
    onTogglePrivacyAccepted: (Boolean) -> Unit,
    onPayoutTypeChange: (String) -> Unit = {},
    onPayoutUpiChange: (String) -> Unit = {},
    onPayoutBankNameChange: (String) -> Unit = {},
    onPayoutAccountNumberChange: (String) -> Unit = {},
    onPayoutIfscChange: (String) -> Unit = {},
) {
    var activeLegalDoc by remember { mutableStateOf<BookAmigoLegalDocument?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Section F: Identity Verification
        RegistrationSectionCard(
            title = "Identity Verification",
            subtitle = "Submit your identity-verification material for secure review.",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Aadhaar Verification Material *",
                    style = MaterialTheme.typography.labelLarge,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                VerificationStatusBadge(
                    label = state.verificationStatus.label,
                    isPositive = state.verificationStatus == AgentVerificationStatus.APPROVED,
                    isWarning = state.verificationStatus == AgentVerificationStatus.REJECTED,
                )
            }

            if (!state.rejectionReason.isNullOrBlank() && state.verificationStatus == AgentVerificationStatus.REJECTED) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BookAmigoBrandColors.Error.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Rejection reason: ${state.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.Error,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Text(
                text = "Upload a masked/redacted Aadhaar copy (JPG, PNG, WEBP, or PDF up to 5 MB). Never expose full Aadhaar details in public profiles.",
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
            )

            AttachmentPreviewCard(
                attachment = state.aadhaarDocument,
                emptyLabel = "No verification document selected",
                emptyIcon = Icons.Filled.Shield,
                isCirclePreview = false,
                captureLabel = if (state.aadhaarDocument == null) "Camera" else "Retake",
                galleryLabel = "Gallery",
                onCapture = onCaptureAadhaar,
                onPickGallery = onPickAadhaarGallery,
                onPickDocument = onPickAadhaarDocument,
                onRemove = onRemoveAadhaar,
                onRetry = if (state.aadhaarDocument?.uploadStatus == DocumentUploadStatus.FAILED) onRetryAadhaar else null,
                maskedDisplayName = AgentRegistrationValidator.maskAadhaarDocumentLabel(state.aadhaarDocument?.file?.fileName),
            )
            RegistrationFieldError(errors.aadhaarDocument)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BookAmigoBrandColors.LightBackground,
                border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = BookAmigoBrandColors.PrimaryNavy,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Privacy protection: Documents are stored in private backend storage accessible only to authorised administrators via the Admin Panel. Uploading a file never auto-approves your account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
            }
        }

        // Section F2: Accounting & Payout Details (Bank / UPI for weekly Saturday settlements)
        RegistrationSectionCard(
            title = "Accounting & Payout Details",
            subtitle = "Add your UPI ID or Bank Account for weekly Saturday payouts (0% provider commission). Stored masked after verification.",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("UPI" to "UPI ID", "BANK" to "Bank Account").forEach { (code, label) ->
                    val selected = state.payoutType == code
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPayoutTypeChange(if (selected) "" else code) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.LightBackground,
                        border = BorderStroke(
                            1.dp,
                            if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.BorderSubtle,
                        ),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) BookAmigoBrandColors.White else BookAmigoBrandColors.PrimaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
            }
            if (state.payoutType == "UPI") {
                OutlinedTextField(
                    value = state.payoutUpiId,
                    onValueChange = onPayoutUpiChange,
                    label = { Text("UPI ID (e.g., name@upi)") },
                    singleLine = true,
                    colors = registrationFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (state.payoutType == "BANK") {
                OutlinedTextField(
                    value = state.payoutBankName,
                    onValueChange = onPayoutBankNameChange,
                    label = { Text("Bank Name") },
                    singleLine = true,
                    colors = registrationFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.payoutAccountNumber,
                    onValueChange = onPayoutAccountNumberChange,
                    label = { Text("Account Number (9–18 digits)") },
                    singleLine = true,
                    colors = registrationFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.payoutIfsc,
                    onValueChange = onPayoutIfscChange,
                    label = { Text("IFSC Code (11 characters)") },
                    singleLine = true,
                    colors = registrationFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text = "Security: Only masked account details (e.g., ****1234) are stored on your profile for admin approval and weekly Saturday payouts.",
                style = MaterialTheme.typography.labelSmall,
                color = BookAmigoBrandColors.SecondaryText,
            )
            RegistrationFieldError(errors.payoutDetails)
        }

        // Section G: Scroll-to-end Terms and Privacy
        RegistrationSectionCard(
            title = "Terms & Privacy Acceptance",
            subtitle = "Read each policy to the end before checking the acceptance boxes.",
        ) {
            LegalAcceptanceRow(
                title = "Terms & Conditions",
                readToEnd = state.hasScrolledTermsToEnd,
                checked = state.termsAccepted,
                onReadClick = { activeLegalDoc = BookAmigoLegalDocument.TERMS },
                onCheckedChange = onToggleTermsAccepted,
            )
            LegalAcceptanceRow(
                title = "Privacy Policy",
                readToEnd = state.hasScrolledPrivacyToEnd,
                checked = state.privacyAccepted,
                onReadClick = { activeLegalDoc = BookAmigoLegalDocument.PRIVACY },
                onCheckedChange = onTogglePrivacyAccepted,
            )
            RegistrationFieldError(errors.legalAcceptance)
        }
    }

    activeLegalDoc?.let { doc ->
        BookAmigoLegalDialog(
            doc = doc,
            requireScrollToEnd = true,
            onScrolledToEnd = {
                when (doc) {
                    BookAmigoLegalDocument.TERMS -> onScrolledTermsToEnd()
                    BookAmigoLegalDocument.PRIVACY -> onScrolledPrivacyToEnd()
                }
            },
            onDismiss = { activeLegalDoc = null },
        )
    }
}

@Composable
internal fun ReviewBeforeSubmissionSection(
    state: AgentRegistrationFormState,
    config: AgentRegistrationConfig,
    categories: List<ServiceCategoryItem>,
    onEditStep: (AgentRegistrationStep) -> Unit,
) {
    val expLabel = config.experienceOptions.firstOrNull { it.id == state.selectedExperienceId }?.label ?: "Not selected"
    val selectedCategoryNames = categories
        .filter { it.slug in state.selectedCategorySlugs }
        .map { it.name }

    RegistrationSectionCard(
        title = "Review Before Submission",
        subtitle = "Check every section carefully. Sensitive identity details remain masked.",
    ) {
        ReviewSummaryBlock(
            heading = "Personal Information",
            onEdit = { onEditStep(AgentRegistrationStep.PERSONAL) },
        ) {
            ReviewLine("Full Name", state.fullName.trim().ifBlank { "Missing" })
            ReviewLine("Profile Photo", state.profilePhoto?.file?.fileName ?: "Missing")
            ReviewLine("Date of Birth", state.dateOfBirthDisplay.ifBlank { "Not provided (Optional)" })
        }

        ReviewSummaryBlock(
            heading = "Contact Information",
            onEdit = { onEditStep(AgentRegistrationStep.CONTACT) },
        ) {
            ReviewLine(
                "Mobile",
                if (state.mobileDigits.isBlank()) "Missing"
                else "${state.countryCode.code} ${state.mobileDigits} (${state.mobileVerificationStatus.label})",
            )
            ReviewLine(
                "Email",
                if (state.email.isBlank()) "Not provided (Optional)"
                else state.email.trim(),
            )
            ReviewLine(
                "Password",
                if (state.password.isNotBlank()) "Strong password set (••••••••)" else "Missing",
            )
        }

        ReviewSummaryBlock(
            heading = "Professional Information",
            onEdit = { onEditStep(AgentRegistrationStep.PROFESSIONAL) },
        ) {
            ReviewLine(
                "About You",
                buildString {
                    val b = state.bio.trim()
                    append(if (b.isNotBlank()) b else if (state.bioAudio != null) "Voice introduction attached" else "Not provided")
                    if (state.bioAudio != null && b.isNotBlank()) append(" + Voice audio (${state.bioAudioLanguage})")
                },
            )
            ReviewLine("Experience", expLabel)
            ReviewLine(
                "Languages",
                if (state.selectedLanguages.isEmpty()) "None selected"
                else state.selectedLanguages.joinToString(", "),
            )
            ReviewLine(
                "Work Type",
                state.selectedWorkType?.label ?: "Not selected",
            )
        }

        ReviewSummaryBlock(
            heading = "Services & Preferences",
            onEdit = { onEditStep(AgentRegistrationStep.SERVICES) },
        ) {
            ReviewLine(
                "Services (${selectedCategoryNames.size})",
                if (selectedCategoryNames.isEmpty()) "None selected"
                else selectedCategoryNames.joinToString(", "),
            )
            ReviewLine(
                "Hourly Rate",
                state.defaultHourlyRateInput.toIntOrNull()?.takeIf { it > 0 }?.let { "₹$it / hr" } ?: "Standard rate (Optional)",
            )
            ReviewLine(
                "Service Radius",
                state.serviceRadiusKmInput.toIntOrNull()?.let { "$it km" } ?: "Missing",
            )
        }

        ReviewSummaryBlock(
            heading = "Identity & Legal",
            onEdit = { onEditStep(AgentRegistrationStep.IDENTITY) },
        ) {
            ReviewLine(
                "Aadhaar Evidence",
                AgentRegistrationValidator.maskAadhaarDocumentLabel(state.aadhaarDocument?.file?.fileName),
            )
            ReviewLine(
                "Payout Account",
                when (state.payoutType) {
                    "UPI" -> state.payoutUpiId.ifBlank { "Missing UPI ID" }
                    "BANK" -> {
                        val last4 = state.payoutAccountNumber.takeLast(4).ifBlank { "••••" }
                        "${state.payoutBankName.ifBlank { "Bank" }} • ****$last4"
                    }
                    else -> "Not added yet (can add in Earnings)"
                },
            )
            ReviewLine("Verification Status", state.verificationStatus.label)
            ReviewLine(
                "Terms & Privacy",
                if (state.termsAccepted && state.privacyAccepted) "Accepted" else "Not accepted",
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttachmentPreviewCard(
    attachment: RegistrationAttachment?,
    emptyLabel: String,
    emptyIcon: ImageVector,
    isCirclePreview: Boolean,
    captureLabel: String,
    galleryLabel: String,
    onCapture: () -> Unit,
    onPickGallery: () -> Unit,
    onPickDocument: (() -> Unit)?,
    onRemove: () -> Unit,
    onRetry: (() -> Unit)?,
    maskedDisplayName: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.LightBackground,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (attachment == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(if (isCirclePreview) CircleShape else RoundedCornerShape(12.dp))
                            .background(BookAmigoBrandColors.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = emptyIcon,
                            contentDescription = null,
                            tint = BookAmigoBrandColors.SecondaryText,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Text(
                        text = emptyLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
            } else {
                val previewBitmap = remember(attachment.file.bytes) {
                    if (attachment.file.mimeType.startsWith("image/")) {
                        decodeImageBitmap(attachment.file.bytes)
                    } else null
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(if (isCirclePreview) CircleShape else RoundedCornerShape(12.dp))
                            .background(BookAmigoBrandColors.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Selected preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = BookAmigoBrandColors.PrimaryNavy,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = maskedDisplayName ?: attachment.file.fileName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = BookAmigoBrandColors.PrimaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${attachment.file.mimeType} • ${(attachment.file.bytes.size / 1024).coerceAtLeast(1)} KB",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                        VerificationStatusBadge(
                            label = attachment.uploadStatus.label,
                            isPositive = attachment.uploadStatus == DocumentUploadStatus.UPLOADED,
                            isWarning = attachment.uploadStatus == DocumentUploadStatus.FAILED,
                        )
                    }
                }
                if (attachment.uploadStatus == DocumentUploadStatus.UPLOADING) {
                    LinearProgressIndicator(
                        color = BookAmigoBrandColors.PrimaryNavy,
                        trackColor = BookAmigoBrandColors.BorderSubtle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onCapture,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoBrandColors.PrimaryNavy),
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(captureLabel, style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onPickGallery,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoBrandColors.PrimaryNavy),
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(galleryLabel, style = MaterialTheme.typography.labelMedium)
                }

                if (onPickDocument != null) {
                    OutlinedButton(
                        onClick = onPickDocument,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoBrandColors.PrimaryNavy),
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF / File", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (onRetry != null) {
                    TextButton(onClick = onRetry) {
                        Text("Retry", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                    }
                }

                if (attachment != null) {
                    TextButton(onClick = onRemove) {
                        Text("Remove", color = BookAmigoBrandColors.Error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySelectableCard(
    category: ServiceCategoryItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.06f) else BookAmigoBrandColors.White,
        border = BorderStroke(
            width = if (selected) 1.75.dp else 1.dp,
            color = if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.BorderSubtle,
        ),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ServiceVisualThumbnail(
                drawable = serviceCategoryDrawable(category.slug.ifBlank { category.name }),
                contentDescription = category.name,
                size = 48.dp,
                cornerRadius = 12.dp,
                highlighted = selected,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = category.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.LightBackground,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = BookAmigoBrandColors.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

private fun categoryIconFor(slug: String): ImageVector = when (slug.lowercase()) {
    "house-cleaning" -> Icons.Filled.CleaningServices
    "home-cooks" -> Icons.Filled.Restaurant
    "elder-care", "babysitters" -> Icons.Filled.Face
    "plumbers" -> Icons.Filled.Plumbing
    "electricians" -> Icons.Filled.ElectricalServices
    "handymen" -> Icons.Filled.Build
    "gardening" -> Icons.Filled.Park
    "tech-support" -> Icons.Filled.Computer
    "drivers", "rent-a-car" -> Icons.Filled.DirectionsCar
    "packers-movers" -> Icons.Filled.LocalShipping
    "tutors" -> Icons.Filled.MenuBook
    "personal-trainers" -> Icons.Filled.FitnessCenter
    "laundry" -> Icons.Filled.LocalLaundryService
    "saree-draping", "bridal-makeup" -> Icons.Filled.Spa
    "flower-decorations" -> Icons.Filled.Event
    else -> Icons.Filled.WorkOutline
}

@Composable
private fun SelectableOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.LightBackground,
        border = BorderStroke(
            1.dp,
            if (selected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
        ),
        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = BookAmigoBrandColors.PrimaryNavy,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = BookAmigoBrandColors.PrimaryText,
            )
        }
    }
}

@Composable
internal fun VerificationStatusBadge(
    label: String,
    isPositive: Boolean = false,
    isWarning: Boolean = false,
) {
    val bg = when {
        isPositive -> BookAmigoBrandColors.Success.copy(alpha = 0.14f)
        isWarning -> BookAmigoBrandColors.Error.copy(alpha = 0.14f)
        else -> BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.09f)
    }
    val fg = when {
        isPositive -> BookAmigoBrandColors.Success
        isWarning -> BookAmigoBrandColors.Error
        else -> BookAmigoBrandColors.PrimaryNavy
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun LegalAcceptanceRow(
    title: String,
    readToEnd: Boolean,
    checked: Boolean,
    onReadClick: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BookAmigoBrandColors.LightBackground,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                TextButton(onClick = onReadClick) {
                    Text(
                        text = if (readToEnd) "Read Again" else "Read & Scroll to End",
                        color = BookAmigoBrandColors.PrimaryNavy,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    enabled = readToEnd,
                    colors = CheckboxDefaults.colors(
                        checkedColor = BookAmigoBrandColors.SecondaryGold,
                        checkmarkColor = BookAmigoBrandColors.PrimaryNavy,
                        uncheckedColor = BookAmigoBrandColors.SecondaryText,
                    ),
                )
                Text(
                    text = if (readToEnd) {
                        "I have read and agree to the $title."
                    } else {
                        "Read $title to the end first to enable acceptance."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (readToEnd) BookAmigoBrandColors.PrimaryText else BookAmigoBrandColors.SecondaryText,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ReviewSummaryBlock(
    heading: String,
    onEdit: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BookAmigoBrandColors.LightBackground,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryNavy,
                )
                TextButton(onClick = onEdit) {
                    Text("Edit", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                }
            }
            content()
        }
    }
}

@Composable
private fun ReviewLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = BookAmigoBrandColors.SecondaryText,
            modifier = Modifier.widthIn(min = 100.dp, max = 130.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = BookAmigoBrandColors.PrimaryText,
            modifier = Modifier.weight(1f),
        )
    }
}
