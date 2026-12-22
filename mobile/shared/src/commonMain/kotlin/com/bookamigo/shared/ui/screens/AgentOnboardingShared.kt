package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AgentOnboardingStateDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.AuthIcons
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

enum class AgentOnboardingUiStage(val stepNumber: Int, val label: String) {
    LEGAL(1, "Legal"),
    PROFILE(2, "Profile"),
    SERVICES(3, "Services"),
}

internal fun isSessionFailureCode(code: String): Boolean =
    code in setOf("UNAUTHORIZED", "HTTP_401", "SESSION_EXPIRED", "SESSION_REVOKED")

@Composable
internal fun AgentOnboardingTopHeader(
    activeStage: AgentOnboardingUiStage,
    onboarding: AgentOnboardingStateDto?,
    canNavigateBack: Boolean,
    onBack: () -> Unit,
    onLogout: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canNavigateBack) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = BookAmigoBrandColors.PrimaryNavy,
                        )
                    }
                    Text(
                        text = "Back",
                        style = MaterialTheme.typography.labelLarge,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                } else {
                    BookAmigoLogo(size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Agent Onboarding",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canNavigateBack) {
                    BookAmigoLogo(size = 32.dp)
                }
                TextButton(onClick = onLogout) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Sign out",
                        tint = BookAmigoBrandColors.SecondaryText,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Sign out",
                        style = MaterialTheme.typography.labelMedium,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
            }
        }

        val completedSteps = listOfNotNull(
            true.takeIf { onboarding?.legalAccepted == true },
            true.takeIf { onboarding?.profileCompleted == true },
            true.takeIf { onboarding?.servicesConfigured == true },
        ).size
        val fraction = completedSteps.toFloat() / 3f

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BookAmigoBrandColors.White,
            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Onboarding Steps (05–07)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoBrandColors.PrimaryText,
                    )
                    Text(
                        text = "$completedSteps of 3 completed",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    color = BookAmigoBrandColors.SecondaryGold,
                    trackColor = BookAmigoBrandColors.LightBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val stages = listOf(
                        Triple(AgentOnboardingUiStage.LEGAL, onboarding?.legalAccepted == true, "05"),
                        Triple(AgentOnboardingUiStage.PROFILE, onboarding?.profileCompleted == true, "06"),
                        Triple(AgentOnboardingUiStage.SERVICES, onboarding?.servicesConfigured == true, "07"),
                    )
                    stages.forEach { (stage, isCompleted, code) ->
                        val isCurrent = stage == activeStage
                        val statusLabel = when {
                            isCompleted -> "Completed"
                            isCurrent -> "In progress"
                            else -> "Pending"
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isCurrent -> BookAmigoBrandColors.GoldTintSurface
                                isCompleted -> BookAmigoBrandColors.Success.copy(alpha = 0.08f)
                                else -> BookAmigoBrandColors.LightBackground
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isCurrent -> BookAmigoBrandColors.SecondaryGold
                                    isCompleted -> BookAmigoBrandColors.Success.copy(alpha = 0.35f)
                                    else -> BookAmigoBrandColors.BorderSubtle
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isCompleted -> BookAmigoBrandColors.Success
                                                isCurrent -> BookAmigoBrandColors.SecondaryGold
                                                else -> BookAmigoBrandColors.BorderSubtle
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isCompleted) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = BookAmigoBrandColors.White,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    } else {
                                        Text(
                                            text = code,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BookAmigoBrandColors.PrimaryText,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = stage.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookAmigoBrandColors.SecondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OnboardingErrorRetryBanner(
    message: String,
    onRetry: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BookAmigoBrandColors.Error.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = AuthIcons.Warning,
                    contentDescription = null,
                    tint = BookAmigoBrandColors.Error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.Error,
                )
            }
            if (onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.5f)),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = BookAmigoBrandColors.Error,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Retry", color = BookAmigoBrandColors.Error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun OnboardingSuccessBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BookAmigoBrandColors.Success.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, BookAmigoBrandColors.Success.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = BookAmigoBrandColors.Success,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.Success,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}


@Composable
fun AgentVerificationPendingScreen(
    apiClient: BookAmigoApiClient,
    status: String,
    onboarding: AgentOnboardingStateDto?,
    onBackToServices: () -> Unit,
    onEnterDashboard: (AgentOnboardingStateDto) -> Unit,
    onSessionExpired: () -> Unit,
    onLogout: () -> Unit,
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var refreshing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var latestStatus by androidx.compose.runtime.remember(status, onboarding) {
        androidx.compose.runtime.mutableStateOf(onboarding?.verificationStatus ?: status)
    }
    var refreshError by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val isRejected = latestStatus == "REJECTED" || latestStatus == "SUSPENDED"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(BookAmigoBrandColors.LightBackground)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BookAmigoBrandColors.White,
            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BookAmigoLogo(size = 44.dp)
                Text(
                    text = if (isRejected) "Verification ${latestStatus.lowercase().replaceFirstChar { it.uppercase() }}" else "Onboarding Complete • Pending Verification",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = if (isRejected) {
                        "Your Agent account cannot enter the dashboard right now. Update your service details or contact support."
                    } else {
                        "Your Legal Acceptance (Screen 05), Professional Profile (Screen 06), and Services Configuration (Screen 07) are saved. Next step: Screen 08 Identity Verification & Admin approval before dashboard access unlocks."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = BookAmigoBrandColors.SecondaryText,
                )
                VerificationStatusBadge(
                    label = "Admin Status: $latestStatus",
                    isPositive = latestStatus == "APPROVED",
                    isWarning = isRejected,
                )
                refreshError?.let { err -> OnboardingErrorRetryBanner(message = err) }
                Button(
                    onClick = {
                        if (refreshing) return@Button
                        scope.launch {
                            refreshing = true
                            refreshError = null
                            when (val res = apiClient.getAgentOnboardingStatus()) {
                                is com.bookamigo.shared.network.ApiResult.Success -> {
                                    latestStatus = res.data.verificationStatus
                                    refreshing = false
                                    if (res.data.canAccessDashboard) {
                                        onEnterDashboard(res.data)
                                    }
                                }
                                is com.bookamigo.shared.network.ApiResult.Error -> {
                                    refreshing = false
                                    if (isSessionFailureCode(res.code)) {
                                        onSessionExpired()
                                    } else {
                                        refreshError = res.message
                                    }
                                }
                            }
                        }
                    },
                    enabled = !refreshing,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BookAmigoBrandColors.SecondaryGold,
                        contentColor = BookAmigoBrandColors.PrimaryNavy,
                    ),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Text(if (refreshing) "Checking Status…" else "Refresh Verification Status", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onBackToServices,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Review Profile & Services", fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onLogout) {
                    Text("Sign Out", color = BookAmigoBrandColors.SecondaryText)
                }
            }
        }
    }
}
