package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.BookingLocationDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.AuthorizedMap
import com.bookamigo.shared.platform.openNavigation
import com.bookamigo.shared.ui.components.BookAmigoCard
import com.bookamigo.shared.ui.components.BookAmigoEmptyState
import com.bookamigo.shared.ui.components.BookAmigoErrorBanner
import com.bookamigo.shared.ui.components.BookAmigoPrimaryButton
import com.bookamigo.shared.ui.components.BookAmigoSecondaryButton
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

@Composable
fun CustomerTrackingScreen(bookingId: String, apiClient: BookAmigoApiClient) {
    val scope = rememberCoroutineScope()
    var connected by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var lastSignal by remember { mutableStateOf<String?>(null) }
    var location by remember { mutableStateOf<BookingLocationDto?>(null) }

    fun connect() {
        scope.launch {
            error = null
            unavailable = false
            when (val auth = apiClient.authorizeBookingRealtime(bookingId)) {
                is ApiResult.Error -> error = "Live tracking is not available for this booking."
                is ApiResult.Success -> {
                    connected = true
                    try {
                        apiClient.observeRealtime(auth.data["channel"].orEmpty()).collect {
                            lastSignal = "Booking activity updated just now"
                            when (val update = apiClient.getBookingLocation(bookingId)) {
                                is ApiResult.Success -> location = update.data.location
                                is ApiResult.Error -> Unit
                            }
                        }
                    } catch (_: Exception) {
                        connected = false
                        unavailable = true
                    }
                }
            }
        }
    }

    LaunchedEffect(bookingId) { connect() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Live tracking", style = MaterialTheme.typography.headlineSmall)
        Text("Booking #${bookingId.takeLast(6)}", style = MaterialTheme.typography.bodySmall)
        BookAmigoCard {
            Text("Professional location", style = MaterialTheme.typography.titleMedium)
            when {
                error != null -> {
                    BookAmigoErrorBanner(error!!)
                    BookAmigoSecondaryButton(text = "Try again", onClick = { connect() })
                }
                unavailable -> {
                    BookAmigoEmptyState("Location unavailable", "The professional has not shared a current location. Try again when the job is active.")
                    BookAmigoSecondaryButton(text = "Reconnect", onClick = { connect() })
                }
                connected -> {
                    Text("Secure booking channel connected.")
                    if (location != null) {
                        Text("Location updated ${location?.recordedAt}")
                        AuthorizedMap(location!!.latitude, location!!.longitude, "Professional")
                    }
                    Text(lastSignal ?: "Waiting for the professional's next location update…", style = MaterialTheme.typography.bodySmall)
                    if (location == null) Text("Waiting for a real authorized location update…", style = MaterialTheme.typography.labelSmall)
                }
                else -> Text("Connecting securely…")
            }
        }
        BookAmigoPrimaryButton(
            text = "Open navigation",
            enabled = location != null,
            onClick = { location?.let { openNavigation(it.latitude, it.longitude) } },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Navigation becomes available when a verified location update is received.", style = MaterialTheme.typography.bodySmall)
    }
}
