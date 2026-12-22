package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.BookingChatConversationDto
import com.bookamigo.shared.model.ChatMessageDto
import com.bookamigo.shared.model.NotificationDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.network.BookingRealtimeManager
import com.bookamigo.shared.network.RealtimeState
import com.bookamigo.shared.platform.currentUtcMillis
import com.bookamigo.shared.theme.BookAmigoBrandColors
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
    currentUserId: String? = null,
    onBack: () -> Unit = {},
    onOpenBookingDetails: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val realtimeManager = remember(apiClient) { BookingRealtimeManager(apiClient) }

    var messages by remember(bookingId) { mutableStateOf<List<ChatMessageDto>>(emptyList()) }
    var conversation by remember(bookingId) { mutableStateOf<BookingChatConversationDto?>(null) }
    var draft by remember { mutableStateOf("") }
    var pendingClientMessageId by remember(bookingId) { mutableStateOf<String?>(null) }
    var failedDraftText by remember { mutableStateOf<String?>(null) }

    var loading by remember(bookingId) { mutableStateOf(true) }
    var liveConnected by remember(bookingId) { mutableStateOf(false) }
    var error by remember(bookingId) { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    fun nextClientMessageId(): String = "msg_${currentUtcMillis()}_${(1000..9999).random()}"

    fun refresh() {
        scope.launch {
            if (messages.isEmpty()) loading = true
            error = null
            when (val res = apiClient.getBookingMessages(bookingId)) {
                is ApiResult.Success -> {
                    messages = res.data.messages
                    if (res.data.conversation != null) conversation = res.data.conversation
                }
                is ApiResult.Error -> error = communicationError(res.message)
            }
            loading = false
        }
    }

    LaunchedEffect(bookingId) {
        realtimeManager
            .observeBookingChat(bookingId)
            .collect { state ->
                when (state) {
                    is RealtimeState.Connecting -> {
                        if (messages.isEmpty()) loading = true
                        liveConnected = false
                        error = null
                    }
                    is RealtimeState.Connected -> {
                        loading = false
                        liveConnected = true
                        error = null
                        messages = state.messages
                        if (state.conversation != null) conversation = state.conversation
                    }
                    is RealtimeState.Error -> {
                        loading = false
                        liveConnected = false
                        error = communicationError(state.message)
                    }
                }
            }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    fun sendMessage(textToSend: String, clientMsgId: String) {
        val clean = textToSend.trim()
        if (clean.isEmpty() || clean.length > 1000 || sending) return
        sending = true
        error = null
        scope.launch {
            when (val res = apiClient.sendBookingMessage(bookingId, clean, clientMsgId)) {
                is ApiResult.Success -> {
                    draft = ""
                    failedDraftText = null
                    pendingClientMessageId = null
                    val stored = res.data.message
                    if (stored != null && messages.none { it.id == stored.id }) {
                        messages = messages + stored
                    }
                }
                is ApiResult.Error -> {
                    failedDraftText = clean
                    error = communicationError(res.message)
                }
            }
            sending = false
        }
    }

    val resolvedSelfId = conversation?.currentUserId?.takeIf { it.isNotBlank() } ?: currentUserId
    val canSend = conversation?.canSend ?: true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .statusBarsPadding(),
    ) {
        // A. Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = BookAmigoBrandColors.White,
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = BookAmigoBrandColors.PrimaryNavy,
                        )
                    }
                    BookAmigoLogo(size = 28.dp)
                    Column {
                        Text(
                            text = conversation?.counterpartName ?: "Booking Chat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (liveConnected) BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryGold),
                            )
                            Text(
                                text = "${conversation?.reference ?: "BA-${bookingId.takeLast(6).uppercase()}"} • ${if (liveConnected) "Live" else "Syncing"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                }
                IconButton(onClick = { refresh() }, enabled = !loading) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh chat",
                        tint = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            }
        }

        // B. Compact Booking Context Card
        val conv = conversation
        if (conv != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = BookAmigoBrandColors.White,
                border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "${conv.categoryName} • ${conv.serviceName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryNavy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${formatIsoToIstShort(conv.scheduledAt)} • ${bookingStatusBadgeLabel(conv.status)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                    if (onOpenBookingDetails != null) {
                        OutlinedButton(
                            onClick = onOpenBookingDetails,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Job Details",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                        }
                    }
                }
            }
        }

        if (error != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                color = BookAmigoBrandColors.Error.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoBrandColors.Error,
                        modifier = Modifier.weight(1f),
                    )
                    if (failedDraftText != null && pendingClientMessageId != null) {
                        TextButton(onClick = { sendMessage(failedDraftText!!, pendingClientMessageId!!) }) {
                            Text("Retry Send", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        TextButton(onClick = { refresh() }) {
                            Text("Retry", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // C. Message List & Empty State
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (loading && messages.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                    }
                }
            } else if (messages.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = BookAmigoBrandColors.White,
                        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubbleOutline,
                                contentDescription = null,
                                tint = BookAmigoBrandColors.SecondaryGold,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = "No Messages",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = "No messages yet. Start a conversation about this booking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                }
            } else {
                items(messages, key = { it.id }) { m ->
                    val isMine = resolvedSelfId != null && m.senderId == resolvedSelfId
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                    ) {
                        Surface(
                            modifier = Modifier.widthIn(max = 310.dp),
                            shape = RoundedCornerShape(
                                topStart = 14.dp,
                                topEnd = 14.dp,
                                bottomStart = if (isMine) 14.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 14.dp,
                            ),
                            color = if (isMine) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.White,
                            border = if (isMine) null else BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                            shadowElevation = 1.dp,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = m.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) BookAmigoBrandColors.White else BookAmigoBrandColors.PrimaryText,
                                )
                                Text(
                                    text = "${if (isMine) "You" else (conversation?.counterpartName ?: "Partner")} • ${formatIsoToIstShort(m.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMine) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.SecondaryText,
                                )
                            }
                        }
                    }
                }
            }
        }

        // D. Message Input Bar
        HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle)
        Surface(modifier = Modifier.fillMaxWidth(), color = BookAmigoBrandColors.White) {
            if (!canSend) {
                Text(
                    text = conversation?.disabledReason ?: "Messaging is currently closed for this booking.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { next ->
                            if (next.length <= 1000) draft = next
                        },
                        placeholder = { Text("Write a message...") },
                        singleLine = false,
                        maxLines = 3,
                        supportingText = {
                            Text("${draft.length}/1000", style = MaterialTheme.typography.labelSmall)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val clean = draft.trim()
                            if (clean.isNotEmpty() && !sending) {
                                val id = pendingClientMessageId ?: nextClientMessageId().also { pendingClientMessageId = it }
                                sendMessage(clean, id)
                            }
                        },
                        enabled = draft.trim().isNotEmpty() && !sending,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoBrandColors.PrimaryNavy,
                            contentColor = BookAmigoBrandColors.White,
                        ),
                        modifier = Modifier.height(50.dp),
                    ) {
                        if (sending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BookAmigoBrandColors.SecondaryGold,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                            )
                        }
                    }
                }
            }
        }
    }
}
