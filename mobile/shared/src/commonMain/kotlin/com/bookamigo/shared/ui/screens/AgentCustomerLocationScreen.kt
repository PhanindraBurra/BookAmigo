package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AgentJobDetailDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.network.BookingRealtimeManager
import com.bookamigo.shared.platform.AuthorizedMap
import com.bookamigo.shared.platform.isValidCoordinatePair
import com.bookamigo.shared.platform.openExternalDirections
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

/**
 * Pure helper computing usable address destination text + coordinate readiness for Screen 14.
 */
internal fun formatFullNavigationAddress(job: AgentJobDetailDto): String? {
    val primary = job.areaSummary.trim()
    val landmark = job.landmark?.trim().orEmpty()
    return when {
        primary.isBlank() || primary.startsWith("Service area", ignoreCase = true) -> null
        landmark.isNotBlank() -> "$primary ($landmark)"
        else -> primary
    }
}

/**
 * Screen 14 — Customer Location & Get Directions.
 *
 * Retrieves the authoritative snapshotted service address for an assigned booking, displays
 * address metadata + optional map preview, validates destination coordinates with text fallback,
 * and launches external Maps directions without collecting background Agent GPS.
 */
@Composable
fun AgentCustomerLocationScreen(
    bookingId: String,
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val realtimeManager = remember(apiClient) { BookingRealtimeManager(apiClient) }

    var job by remember(bookingId) { mutableStateOf<AgentJobDetailDto?>(null) }
    var isLoading by remember(bookingId) { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var navFeedback by remember { mutableStateOf<String?>(null) }
    var navFeedbackIsError by remember { mutableStateOf(false) }

    suspend fun loadLocation(silent: Boolean) {
        if (!silent && job == null) isLoading = true else isRefreshing = true
        when (val res = apiClient.getAgentJobDetail(bookingId)) {
            is ApiResult.Success -> {
                job = res.data.job
                loadError = null
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else loadError = res.message
            }
        }
        isLoading = false
        isRefreshing = false
    }

    LaunchedEffect(bookingId) { loadLocation(silent = false) }
    LaunchedEffect(bookingId, realtimeManager) {
        realtimeManager.observeBookingLiveEvents(bookingId = bookingId, fallbackSyncMs = 12_000L).collect {
            loadLocation(silent = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
            Surface(modifier = Modifier.fillMaxWidth(), color = BookAmigoBrandColors.White, shadowElevation = 2.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                        BookAmigoLogo(size = 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Customer Location",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = "${job?.reference ?: "BA-${bookingId.takeLast(6).uppercase()}"} • ${bookingStatusBadgeLabel(job?.status ?: "ACCEPTED")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { loadLocation(silent = false) } }, enabled = !isRefreshing && !isLoading) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh location", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                    }
                }
            }

            if (isLoading && job == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                        Text("Loading saved booking address...", style = MaterialTheme.typography.bodyMedium, color = BookAmigoBrandColors.SecondaryText)
                    }
                }
                return@Column
            }

            val current = job
            if (current == null) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    SectionCard(title = "Address Unavailable") {
                        Text(loadError ?: "Customer service address is not available.", style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { scope.launch { loadLocation(silent = false) } },
                            colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                        ) { Text("Retry") }
                    }
                }
                return@Column
            }

            val isCancelled = current.status.equals("CANCELLED", ignoreCase = true)
            val fullAddress = formatFullNavigationAddress(current)
            val hasValidCoords = isValidCoordinatePair(current.latitude, current.longitude)
            val canNavigate = current.assignedToMe && !isCancelled && (hasValidCoords || fullAddress != null)

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (isCancelled) {
                    item {
                        StatusAlertCard(
                            message = "This booking was cancelled. Active job navigation is disabled.",
                            isError = true,
                        )
                    }
                } else if (!current.assignedToMe) {
                    item {
                        StatusAlertCard(
                            message = "Full service address is available only after you are assigned to this booking.",
                            isError = true,
                        )
                    }
                }
                if (!navFeedback.isNullOrBlank()) {
                    item { StatusAlertCard(message = navFeedback.orEmpty(), isError = navFeedbackIsError) }
                }
                if (!loadError.isNullOrBlank()) {
                    item { StatusAlertCard(message = loadError.orEmpty(), isError = true) }
                }

                item {
                    SectionCard(title = "Booking Destination") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!current.addressLabel.isNullOrBlank()) {
                                Surface(shape = RoundedCornerShape(6.dp), color = BookAmigoBrandColors.PrimaryNavy) {
                                    Text(
                                        text = current.addressLabel,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.SecondaryGold,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (hasValidCoords) BookAmigoBrandColors.Success.copy(alpha = 0.12f) else BookAmigoBrandColors.GoldTintSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (hasValidCoords) BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryGold,
                                ),
                            ) {
                                Text(
                                    text = when {
                                        hasValidCoords -> "Coordinates Verified"
                                        fullAddress != null -> "Address Text Ready"
                                        else -> "Address Unavailable"
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasValidCoords) BookAmigoBrandColors.Success else BookAmigoBrandColors.PrimaryNavy,
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.LocationOn, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(22.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = fullAddress ?: "Customer service address is not available.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (fullAddress != null) BookAmigoBrandColors.PrimaryText else BookAmigoBrandColors.Error,
                                )
                                if (!current.landmark.isNullOrBlank()) {
                                    Text("Landmark: ${current.landmark}", style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
                                }
                                DetailField("Customer", current.customerDisplayName)
                                DetailField("Booking Ref", current.reference)
                                current.city?.takeIf { it.isNotBlank() }?.let { DetailField("City", it) }
                                current.pincode?.takeIf { it.isNotBlank() }?.let { DetailField("Postal Code", it) }
                            }
                        }

                        if (current.assignedToMe && hasValidCoords) {
                            Spacer(Modifier.height(4.dp))
                            AuthorizedMap(
                                latitude = current.latitude!!,
                                longitude = current.longitude!!,
                                label = current.customerDisplayName,
                            )
                        }

                        HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.7f))
                        Text(
                            text = "BookAmigo opens your device's external Maps app only when you tap Get Directions. No continuous or background GPS tracking is performed.",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                }
            }

            Surface(modifier = Modifier.fillMaxWidth(), color = BookAmigoBrandColors.White, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (fullAddress != null) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(fullAddress))
                                navFeedback = "Booking address copied to clipboard."
                                navFeedbackIsError = false
                            },
                            modifier = Modifier.weight(0.9f).height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                        ) {
                            Icon(Icons.Default.ContentCopy, null, tint = BookAmigoBrandColors.PrimaryNavy, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Button(
                        onClick = {
                            val opened = openExternalDirections(
                                latitude = current.latitude,
                                longitude = current.longitude,
                                formattedAddress = fullAddress,
                                label = "${current.customerDisplayName} • ${current.reference}",
                            )
                            if (!opened) {
                                navFeedback = "Unable to open a supported maps or browser application on this device."
                                navFeedbackIsError = true
                            } else {
                                navFeedback = null
                            }
                        },
                        enabled = canNavigate,
                        modifier = Modifier.weight(1.4f).height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoBrandColors.PrimaryNavy,
                            contentColor = BookAmigoBrandColors.White,
                        ),
                    ) {
                        Icon(Icons.Default.Directions, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Get Directions", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
