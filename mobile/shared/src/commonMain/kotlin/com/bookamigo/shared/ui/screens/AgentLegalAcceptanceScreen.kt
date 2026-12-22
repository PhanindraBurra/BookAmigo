package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AcceptAgentLegalRequest
import com.bookamigo.shared.model.AgentLegalDocumentsResponse
import com.bookamigo.shared.model.AgentOnboardingStateDto
import com.bookamigo.shared.model.LegalDocumentContentDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.platformName
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLegalDocument
import kotlinx.coroutines.launch

/**
 * Pure helper evaluating whether both approved legal documents have valid content and
 * were genuinely scrolled to the bottom before enabling consent acceptance.
 */
internal fun isLegalAcceptanceCheckboxEnabled(
    docs: AgentLegalDocumentsResponse?,
    termsScrolledToEnd: Boolean,
    privacyScrolledToEnd: Boolean,
): Boolean {
    if (docs == null) return false
    if (docs.terms.paragraphs.isEmpty() || docs.privacy.paragraphs.isEmpty()) return false
    return docs.acceptance.accepted || (termsScrolledToEnd && privacyScrolledToEnd)
}

/**
 * Screen 05: Terms & Conditions and Privacy Policy Acceptance.
 */
@Composable
fun AgentLegalAcceptanceScreen(
    apiClient: BookAmigoApiClient,
    onboarding: AgentOnboardingStateDto?,
    onAccepted: (AgentOnboardingStateDto?) -> Unit,
    onContinueAlreadyAccepted: () -> Unit,
    onSessionExpired: () -> Unit,
    onLogout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val outerScrollState = rememberScrollState()
    val docScrollState = rememberScrollState()

    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var docsResponse by remember { mutableStateOf<AgentLegalDocumentsResponse?>(null) }

    var activeTab by rememberSaveable { mutableStateOf(BookAmigoLegalDocument.TERMS) }
    var termsScrolledToEnd by rememberSaveable { mutableStateOf(false) }
    var privacyScrolledToEnd by rememberSaveable { mutableStateOf(false) }
    var checkboxSelected by rememberSaveable { mutableStateOf(false) }

    var docAreaMeasured by remember(activeTab, docsResponse) { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    suspend fun loadLegalDocs() {
        loading = true
        loadError = null
        when (val res = apiClient.getAgentLegalDocuments()) {
            is ApiResult.Success -> {
                val payload = res.data
                docsResponse = payload
                if (payload.terms.paragraphs.isEmpty() || payload.privacy.paragraphs.isEmpty()) {
                    loadError = "Approved legal document content is currently unavailable. Please contact support or retry."
                } else if (payload.acceptance.accepted) {
                    termsScrolledToEnd = true
                    privacyScrolledToEnd = true
                    checkboxSelected = true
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
        loadLegalDocs()
    }

    LaunchedEffect(activeTab) {
        docScrollState.scrollTo(0)
    }

    // Track genuine scroll progress to the end of the currently displayed document
    LaunchedEffect(docScrollState.value, docScrollState.maxValue, docAreaMeasured, activeTab, docsResponse) {
        val currentDocs = docsResponse ?: return@LaunchedEffect
        if (!docAreaMeasured) return@LaunchedEffect
        val paragraphs = when (activeTab) {
            BookAmigoLegalDocument.TERMS -> currentDocs.terms.paragraphs
            BookAmigoLegalDocument.PRIVACY -> currentDocs.privacy.paragraphs
        }
        if (paragraphs.isEmpty()) return@LaunchedEffect
        val reachedBottom = docScrollState.maxValue == 0 || docScrollState.value >= (docScrollState.maxValue - 16)
        if (reachedBottom) {
            if (activeTab == BookAmigoLegalDocument.TERMS) {
                termsScrolledToEnd = true
            } else {
                privacyScrolledToEnd = true
            }
        }
    }

    val docs = docsResponse
    val alreadyAcceptedOnServer = docs?.acceptance?.accepted == true
    val canToggleCheckbox = isLegalAcceptanceCheckboxEnabled(
        docs = docs,
        termsScrolledToEnd = termsScrolledToEnd,
        privacyScrolledToEnd = privacyScrolledToEnd,
    )

    val activeDoc: LegalDocumentContentDto? = when (activeTab) {
        BookAmigoLegalDocument.TERMS -> docs?.terms
        BookAmigoLegalDocument.PRIVACY -> docs?.privacy
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(outerScrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AgentOnboardingTopHeader(
                activeStage = AgentOnboardingUiStage.LEGAL,
                onboarding = onboarding,
                canNavigateBack = false,
                onBack = {},
                onLogout = onLogout,
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Gavel,
                        contentDescription = null,
                        tint = BookAmigoBrandColors.PrimaryNavy,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = "Terms & Conditions",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                }
                Text(
                    text = "Please review our terms and privacy policy before continuing.",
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
                        Text(
                            text = "Loading Terms & Conditions and Privacy Policy…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                }
            } else if (loadError != null || docs == null) {
                OnboardingErrorRetryBanner(
                    message = loadError ?: "Unable to load approved legal documents right now.",
                    onRetry = { scope.launch { loadLegalDocs() } },
                )
            } else {
                // Switcher tabs between Terms & Conditions and Privacy Policy
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BookAmigoBrandColors.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LegalDocTab(
                            title = "Terms & Conditions",
                            reviewed = termsScrolledToEnd,
                            selected = activeTab == BookAmigoLegalDocument.TERMS,
                            onClick = { activeTab = BookAmigoLegalDocument.TERMS },
                            modifier = Modifier.weight(1f),
                        )
                        LegalDocTab(
                            title = "Privacy Policy",
                            reviewed = privacyScrolledToEnd,
                            selected = activeTab == BookAmigoLegalDocument.PRIVACY,
                            onClick = { activeTab = BookAmigoLegalDocument.PRIVACY },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Document version header + scrollable body
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BookAmigoBrandColors.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (activeDoc != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = activeDoc.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryText,
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "Version ${activeDoc.version}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Text(
                                text = "Last updated: ${activeDoc.lastUpdated}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                            HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 220.dp, max = 340.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BookAmigoBrandColors.LightBackground)
                                    .border(1.dp, BookAmigoBrandColors.BorderSubtle, RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(docScrollState)
                                        .onGloballyPositioned { docAreaMeasured = true },
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    activeDoc.paragraphs.forEach { paragraph ->
                                        Text(
                                            text = paragraph,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = BookAmigoBrandColors.PrimaryText,
                                        )
                                    }
                                    Text(
                                        text = "— End of ${activeDoc.title} —",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookAmigoBrandColors.SecondaryText,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                    )
                                }
                            }
                        }

                        val remainingNote = when {
                            alreadyAcceptedOnServer -> "Your acceptance of v${docs.acceptance.termsVersion} is recorded on the server."
                            !termsScrolledToEnd && !privacyScrolledToEnd -> "Scroll to the bottom of Terms & Conditions, then switch to Privacy Policy and scroll to its bottom."
                            !termsScrolledToEnd -> "Scroll to the bottom of Terms & Conditions to complete review."
                            !privacyScrolledToEnd -> "Switch to Privacy Policy above and scroll to the bottom to enable acceptance."
                            else -> "Both documents reviewed. Select the checkbox below to continue."
                        }
                        Text(
                            text = remainingNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (canToggleCheckbox) BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryText,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                // Consent checkbox card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = BookAmigoBrandColors.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    enabled = canToggleCheckbox && !alreadyAcceptedOnServer && !submitting,
                                    role = Role.Checkbox,
                                ) {
                                    checkboxSelected = !checkboxSelected
                                    submitError = null
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checkboxSelected,
                                onCheckedChange = { checked ->
                                    if (canToggleCheckbox && !alreadyAcceptedOnServer && !submitting) {
                                        checkboxSelected = checked
                                        submitError = null
                                    }
                                },
                                enabled = canToggleCheckbox && !alreadyAcceptedOnServer && !submitting,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = BookAmigoBrandColors.SecondaryGold,
                                    checkmarkColor = BookAmigoBrandColors.PrimaryNavy,
                                    uncheckedColor = BookAmigoBrandColors.SecondaryText,
                                ),
                                modifier = Modifier.semantics {
                                    contentDescription = "I have read and agree to the Terms and Conditions and Privacy Policy"
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "I have read and agree to the Terms & Conditions and Privacy Policy.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (canToggleCheckbox) BookAmigoBrandColors.PrimaryText else BookAmigoBrandColors.SecondaryText,
                            )
                        }

                        if (!canToggleCheckbox) {
                            Text(
                                text = "Continue remains disabled until you finish scrolling through both policies.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }

                        submitError?.let { err ->
                            OnboardingErrorRetryBanner(message = err)
                        }
                        successMessage?.let { msg ->
                            OnboardingSuccessBanner(message = msg)
                        }

                        Button(
                            onClick = {
                                if (alreadyAcceptedOnServer) {
                                    onContinueAlreadyAccepted()
                                    return@Button
                                }
                                if (submitting || !canToggleCheckbox || !checkboxSelected) return@Button
                                scope.launch {
                                    submitting = true
                                    submitError = null
                                    successMessage = null
                                    val req = AcceptAgentLegalRequest(
                                        termsVersion = docs.terms.version,
                                        privacyVersion = docs.privacy.version,
                                        accepted = true,
                                        platform = platformName(),
                                    )
                                    when (val res = apiClient.acceptAgentLegal(req)) {
                                        is ApiResult.Success -> {
                                            successMessage = "Terms & Privacy acceptance saved (v${res.data.acceptance.termsVersion})."
                                            submitting = false
                                            onAccepted(res.data.onboarding)
                                        }
                                        is ApiResult.Error -> {
                                            submitting = false
                                            if (isSessionFailureCode(res.code)) {
                                                onSessionExpired()
                                            } else {
                                                submitError = res.message
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = !submitting && canToggleCheckbox && checkboxSelected,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BookAmigoBrandColors.SecondaryGold,
                                contentColor = BookAmigoBrandColors.PrimaryNavy,
                                disabledContainerColor = BookAmigoBrandColors.BorderSubtle,
                                disabledContentColor = BookAmigoBrandColors.SecondaryText,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) {
                            if (submitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Recording Acceptance…", fontWeight = FontWeight.Bold)
                            } else {
                                Text(
                                    text = "Continue",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalDocTab(
    title: String,
    reviewed: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Tab, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.LightBackground,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (reviewed) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Reviewed",
                    tint = if (selected) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.Success,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = BookAmigoBrandColors.PrimaryText,
            )
        }
    }
}
