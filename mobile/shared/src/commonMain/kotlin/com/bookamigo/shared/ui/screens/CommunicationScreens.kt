package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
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

private fun communicationError(message: String): String = when {
    message.contains("timeout", ignoreCase = true) || message.contains("connect", ignoreCase = true) -> "We couldn't reach BookAmigo right now. Check your connection and try again."
    message.contains("forbidden", ignoreCase = true) || message.contains("unauthorized", ignoreCase = true) -> "This conversation is not available for your account."
    else -> "We couldn't complete that request. Please try again."
}

@Composable
fun NotificationsScreen(apiClient: BookAmigoApiClient) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<NotificationDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var preferences by remember { mutableStateOf(com.bookamigo.shared.model.NotificationPreferencesDto()) }
    var unreadOnly by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
        loading = true
        error = null
        when (val res = apiClient.getNotifications()) {
            is ApiResult.Success -> items = res.data.notifications
            is ApiResult.Error -> error = communicationError(res.message)
        }
        loading = false
        }
    }
    LaunchedEffect(Unit) {
        refresh()
        when (val result = apiClient.getNotificationPreferences()) {
            is ApiResult.Success -> preferences = result.data.preferences
            is ApiResult.Error -> Unit
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            BookAmigoSectionHeader("Alerts", "Booking, chat and account updates in one place", actionLabel = "Refresh", onAction = { refresh() })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !unreadOnly, onClick = { unreadOnly = false }, label = { Text("All") })
                FilterChip(selected = unreadOnly, onClick = { unreadOnly = true }, label = { Text("Unread") })
            }
        }
        item {
            BookAmigoCard {
                Text("Notification preferences", fontWeight = FontWeight.SemiBold)
                listOf(
                    "Booking updates" to preferences.bookingUpdates,
                    "Chat messages" to preferences.chatMessages,
                    "Marketing" to preferences.marketing,
                ).forEach { (label, enabled) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label)
                        Switch(checked = enabled, onCheckedChange = { checked ->
                            scope.launch {
                                val next = when (label) {
                                    "Booking updates" -> preferences.copy(bookingUpdates = checked)
                                    "Chat messages" -> preferences.copy(chatMessages = checked)
                                    else -> preferences.copy(marketing = checked)
                                }
                                when (val result = apiClient.updateNotificationPreferences(next.bookingUpdates, next.chatMessages, next.marketing)) {
                                    is ApiResult.Success -> preferences = result.data.preferences
                                    is ApiResult.Error -> error = communicationError(result.message)
                                }
                            }
                        })
                    }
                }
            }
        }
        if (loading) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item {
                BookAmigoErrorBanner(error!!)
                BookAmigoSecondaryButton(text = "Try again", onClick = {
                    refresh()
                })
            }
        } else {
            val visibleItems = if (unreadOnly) items.filter { !it.isRead } else items
            item {
                val unread = items.count { !it.isRead }
                Text(if (unread == 0) "You're all caught up" else "$unread unread update${if (unread == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall)
            }
            if (visibleItems.isEmpty()) {
                item { BookAmigoEmptyState("You're all caught up", "Your booking and account updates will appear here.") }
            } else items(visibleItems) { n ->
                BookAmigoCard(modifier = Modifier.clickable(enabled = !n.isRead) {
                    scope.launch {
                        when (apiClient.markNotificationRead(n.id)) {
                            is ApiResult.Success -> items = items.map { item -> if (item.id == n.id) item.copy(isRead = true) else item }
                            is ApiResult.Error -> error = communicationError("Unable to update notification")
                        }
                    }
                }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.Top) {
                        Icon(if (n.title.contains("chat", true) || n.body.contains("message", true)) Icons.Default.ChatBubbleOutline else if (n.title.contains("book", true)) Icons.Default.CalendarMonth else Icons.Default.NotificationsNone, contentDescription = null, tint = com.bookamigo.shared.theme.BookAmigoColors.GoldenYellowAccent)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                            Text(n.title, fontWeight = FontWeight.SemiBold)
                            Text(n.body)
                        }
                    }
                    if (!n.isRead) BookAmigoStatusBadge(label = "Unread", isPositive = true)
                }
            }
        }
    }
}

@Composable
fun WalletScreen(apiClient: BookAmigoApiClient) {
    val scope = rememberCoroutineScope()
    var balancePaise by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
        loading = true
        error = null
        when (val res = apiClient.getWallet()) {
            is ApiResult.Success -> balancePaise = res.data.balancePaise
            is ApiResult.Error -> error = communicationError(res.message)
        }
        loading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        BookAmigoSectionHeader("Wallet", "Your available BookAmigo credits", actionLabel = "Refresh", onAction = { refresh() })
        Text("Use available credits at checkout. Transaction history will appear when there is wallet activity.", style = MaterialTheme.typography.bodySmall)
        if (loading) {
            BookAmigoSkeletonCard()
        } else if (error != null) {
            BookAmigoErrorBanner(error!!)
            BookAmigoSecondaryButton(text = "Try again", onClick = { refresh() })
        } else {
            BookAmigoCard {
                Text("Available balance", style = MaterialTheme.typography.labelLarge)
                Text("₹${balancePaise / 100}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Credits are applied only when eligible at checkout.", style = MaterialTheme.typography.bodySmall)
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
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            when (val res = apiClient.getBookingMessages(bookingId)) {
                is ApiResult.Success -> messages = res.data.messages
                is ApiResult.Error -> error = communicationError(res.message)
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
                        error = communicationError(state.message)
                    }
                }
            }
        }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyColumn(state = listState, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loading) {
                item { BookAmigoSkeletonCard() }
            } else if (error != null) {
                item {
                    BookAmigoErrorBanner(error!!)
                    BookAmigoSecondaryButton(text = "Try again", onClick = { refresh() })
                }
            } else if (messages.isEmpty()) {
                item { BookAmigoEmptyState("No Messages", "Start a conversation for this booking.") }
            } else {
                items(messages) { m ->
                    BookAmigoCard {
                        Text(m.body, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text("${m.senderId.takeLast(6)} · ${m.createdAt}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        BookAmigoTextField(value = draft, onValueChange = { draft = it }, label = "Message")
        BookAmigoPrimaryButton(
            text = if (sending) "Sending…" else "Send",
            loading = sending,
            enabled = draft.isNotBlank() && !sending,
            onClick = {
                val text = draft.trim()
                scope.launch {
                    sending = true
                    when (val res = apiClient.sendBookingMessage(bookingId, text)) {
                        is ApiResult.Success -> {
                            draft = ""
                            refresh()
                        }
                        is ApiResult.Error -> error = communicationError(res.message)
                    }
                    sending = false
                }
            },
        )
    }
}
