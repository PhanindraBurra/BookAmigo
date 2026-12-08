package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.ChatMessageDto
import com.bookamigo.shared.model.NotificationDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.launch

@Composable
fun NotificationsScreen(apiClient: BookAmigoApiClient) {
    var items by remember { mutableStateOf<List<NotificationDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        error = null
        when (val res = apiClient.getNotifications()) {
            is ApiResult.Success -> items = res.data.notifications
            is ApiResult.Error -> error = "${res.code}: ${res.message}"
        }
        loading = false
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (loading) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item { BookAmigoErrorBanner(error!!) }
        } else if (items.isEmpty()) {
            item { BookAmigoEmptyState("No Notifications", "You're all caught up.") }
        } else {
            items(items) { n ->
                BookAmigoCard {
                    Text(n.title, fontWeight = FontWeight.SemiBold)
                    Text(n.body)
                    if (!n.isRead) BookAmigoStatusBadge(label = "Unread", isPositive = true)
                }
            }
        }
    }
}

@Composable
fun WalletScreen(apiClient: BookAmigoApiClient) {
    var balancePaise by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        error = null
        when (val res = apiClient.getWallet()) {
            is ApiResult.Success -> balancePaise = res.data.balancePaise
            is ApiResult.Error -> error = "${res.code}: ${res.message}"
        }
        loading = false
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (loading) {
            BookAmigoSkeletonCard()
        } else if (error != null) {
            BookAmigoErrorBanner(error!!)
        } else {
            BookAmigoCard {
                Text("Wallet Balance", fontWeight = FontWeight.Bold)
                Text("₹${balancePaise / 100}")
            }
        }
    }
}

@Composable
fun BookingChatScreen(
    bookingId: String,
    apiClient: BookAmigoApiClient,
) {
    val scope = rememberCoroutineScope()
    var messages by remember(bookingId) { mutableStateOf<List<ChatMessageDto>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var loading by remember(bookingId) { mutableStateOf(true) }
    var error by remember(bookingId) { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            when (val res = apiClient.getBookingMessages(bookingId)) {
                is ApiResult.Success -> messages = res.data.messages
                is ApiResult.Error -> error = "${res.code}: ${res.message}"
            }
            loading = false
        }
    }

    LaunchedEffect(bookingId) {
        com.bookamigo.shared.network.BookingRealtimeManager(apiClient)
            .observeBookingChat(bookingId)
            .collect { state ->
                when (state) {
                    is com.bookamigo.shared.network.RealtimeState.Connecting -> {
                        loading = true
                        error = null
                    }
                    is com.bookamigo.shared.network.RealtimeState.Connected -> {
                        loading = false
                        error = null
                        messages = state.messages
                    }
                    is com.bookamigo.shared.network.RealtimeState.Error -> {
                        loading = false
                        error = state.message
                    }
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loading) {
                item { BookAmigoSkeletonCard() }
            } else if (error != null) {
                item { BookAmigoErrorBanner(error!!) }
            } else if (messages.isEmpty()) {
                item { BookAmigoEmptyState("No Messages", "Start a conversation for this booking.") }
            } else {
                items(messages) { m ->
                    BookAmigoCard {
                        Text(m.body)
                    }
                }
            }
        }
        BookAmigoTextField(value = draft, onValueChange = { draft = it }, label = "Message")
        BookAmigoPrimaryButton(
            text = "Send",
            enabled = draft.isNotBlank(),
            onClick = {
                val text = draft.trim()
                scope.launch {
                    when (val res = apiClient.sendBookingMessage(bookingId, text)) {
                        is ApiResult.Success -> {
                            draft = ""
                            refresh()
                        }
                        is ApiResult.Error -> error = "${res.code}: ${res.message}"
                    }
                }
            },
        )
    }
}
