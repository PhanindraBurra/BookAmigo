package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.NotificationDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.areNotificationsEnabled
import com.bookamigo.shared.platform.openNotificationSettings
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import kotlinx.coroutines.launch

internal data class NotificationFilterOption(val key: String, val label: String)

internal val AGENT_NOTIFICATION_FILTERS = listOf(
    NotificationFilterOption("ALL", "All"),
    NotificationFilterOption("UNREAD", "Unread"),
    NotificationFilterOption("BOOKINGS", "Bookings"),
    NotificationFilterOption("CHAT", "Chat"),
    NotificationFilterOption("PAYMENTS", "Payments"),
    NotificationFilterOption("ADDITIONAL_WORK", "Extra Work"),
    NotificationFilterOption("REWARDS", "Rewards"),
    NotificationFilterOption("ACCOUNT", "Account"),
)

internal fun resolveNotificationRouteTarget(
    item: NotificationDto,
): Pair<String, String?> {
    val screen = item.deepLinkScreen?.trim()?.takeIf { it.isNotBlank() }
        ?: when (item.category.uppercase()) {
            "CHAT" -> if (!item.bookingId.isNullOrBlank()) "BOOKING_CHAT" else "AGENT_JOB_REQUESTS"
            "PAYMENT" -> if (item.title.contains("support", ignoreCase = true)) "AGENT_PAYMENT_SUPPORT" else "AGENT_EARNINGS"
            "ADDITIONAL_WORK" -> "AGENT_ADDITIONAL_WORK"
            "REWARDS" -> "AGENT_REWARDS"
            "ACCOUNT" -> "AGENT_PROFILE_SETTINGS"
            else -> if (!item.bookingId.isNullOrBlank()) "AGENT_JOB_DETAILS" else "AGENT_JOB_REQUESTS"
        }
    return screen to item.bookingId
}

/**
 * Screen 22 — Centralized Agent Notifications Centre.
 */
@Composable
fun AgentNotificationsScreen(
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onOpenDeepLink: (screen: String, bookingId: String?) -> Unit,
    onUnreadCountUpdated: (Int) -> Unit = {},
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf("ALL") }
    var notifications by remember { mutableStateOf<List<NotificationDto>>(emptyList()) }
    var unreadCount by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var markingAll by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var pushEnabled by remember { mutableStateOf(areNotificationsEnabled()) }

    suspend fun loadInbox(category: String, silent: Boolean) {
        if (!silent && notifications.isEmpty()) isLoading = true else isRefreshing = true
        pushEnabled = areNotificationsEnabled()
        when (val res = apiClient.getNotifications(category = category, page = 1, limit = 60)) {
            is ApiResult.Success -> {
                notifications = res.data.notifications
                unreadCount = res.data.unreadCount
                onUnreadCountUpdated(res.data.unreadCount)
                errorMessage = null
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired() else errorMessage = res.message
            }
        }
        isLoading = false
        isRefreshing = false
    }

    LaunchedEffect(selectedCategory) {
        loadInbox(selectedCategory, silent = false)
    }

    fun markOneAndNavigate(item: NotificationDto) {
        scope.launch {
            if (!item.isRead) {
                when (apiClient.markNotificationRead(item.id)) {
                    is ApiResult.Success -> {
                        notifications = notifications.map { if (it.id == item.id) it.copy(isRead = true) else it }
                        unreadCount = (unreadCount - 1).coerceAtLeast(0)
                        onUnreadCountUpdated(unreadCount)
                    }
                    is ApiResult.Error -> Unit
                }
            }
            val (targetScreen, bookingId) = resolveNotificationRouteTarget(item)
            val needsBooking = targetScreen in setOf("AGENT_JOB_DETAILS", "AGENT_ACTIVE_JOB", "BOOKING_CHAT")
            if (needsBooking && bookingId.isNullOrBlank()) {
                statusFeedback = "This booking reference is no longer available."
            } else {
                onOpenDeepLink(targetScreen, bookingId)
            }
        }
    }

    fun markAllRead() {
        if (markingAll || unreadCount == 0) return
        markingAll = true
        scope.launch {
            when (val res = apiClient.markAllNotificationsRead()) {
                is ApiResult.Success -> {
                    notifications = notifications.map { it.copy(isRead = true) }
                    unreadCount = 0
                    onUnreadCountUpdated(0)
                    statusFeedback = "All notifications marked as read."
                }
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) onSessionExpired() else errorMessage = res.message
                }
            }
            markingAll = false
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
            Surface(color = BookAmigoBrandColors.White, shadowElevation = 1.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                        BookAmigoLogo(size = 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Notifications Centre",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = if (unreadCount > 0) "$unreadCount unread alert(s)" else "All caught up",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (unreadCount > 0) {
                            TextButton(onClick = { markAllRead() }, enabled = !markingAll) {
                                Icon(Icons.Default.MarkEmailRead, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (markingAll) "..." else "Mark all read")
                            }
                        }
                        IconButton(onClick = { scope.launch { loadInbox(selectedCategory, silent = true) } }, enabled = !isRefreshing) {
                            if (isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh notifications", tint = BookAmigoBrandColors.PrimaryNavy)
                            }
                        }
                    }
                }
            }

            // Category Filter Chips
            Surface(color = BookAmigoBrandColors.White) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(AGENT_NOTIFICATION_FILTERS, key = { it.key }) { filter ->
                        val selected = selectedCategory == filter.key
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = filter.key },
                            label = {
                                val text = if (filter.key == "UNREAD" && unreadCount > 0) {
                                    "Unread ($unreadCount)"
                                } else {
                                    filter.label
                                }
                                Text(text)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                selectedLabelColor = BookAmigoBrandColors.White,
                            ),
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!pushEnabled) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = BookAmigoBrandColors.GoldTintSurface,
                            border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = BookAmigoBrandColors.PrimaryNavy)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Push notifications are disabled",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                    Text(
                                        text = "Enable OS notifications so new job requests and customer chat alerts reach your device promptly.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BookAmigoBrandColors.SecondaryText,
                                    )
                                }
                                OutlinedButton(onClick = { openNotificationSettings() }) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Settings")
                                }
                            }
                        }
                    }
                }

                statusFeedback?.let { msg ->
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = BookAmigoBrandColors.GoldTintSurface,
                            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.PrimaryNavy,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                errorMessage?.let { err ->
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = BookAmigoBrandColors.Error.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, BookAmigoBrandColors.Error.copy(alpha = 0.4f)),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(err, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                                Button(
                                    onClick = { scope.launch { loadInbox(selectedCategory, silent = false) } },
                                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                                ) { Text("Retry") }
                            }
                        }
                    }
                }

                if (isLoading && notifications.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                            Text("Loading your notifications...", color = BookAmigoBrandColors.SecondaryText)
                        }
                    }
                } else if (notifications.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = BookAmigoBrandColors.White,
                            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = null, tint = BookAmigoBrandColors.SecondaryText, modifier = Modifier.size(36.dp))
                                Text(
                                    text = "No notifications in this view",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoBrandColors.PrimaryNavy,
                                )
                                Text(
                                    text = "Booking requests, customer chat messages, payouts, and verification updates will appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoBrandColors.SecondaryText,
                                )
                            }
                        }
                    }
                } else {
                    items(notifications, key = { it.id }) { item ->
                        AgentNotificationCard(item = item, onClick = { markOneAndNavigate(item) })
                    }
                }
            }
        }
    }
}

private fun iconForNotificationCategory(category: String): ImageVector = when (category.uppercase()) {
    "CHAT" -> Icons.Default.Chat
    "PAYMENT" -> Icons.Default.AccountBalanceWallet
    "ADDITIONAL_WORK" -> Icons.Default.AddCircle
    "REWARDS" -> Icons.Default.EmojiEvents
    "ACCOUNT" -> Icons.Default.Person
    else -> Icons.Default.WorkOutline
}

@Composable
private fun AgentNotificationCard(
    item: NotificationDto,
    onClick: () -> Unit,
) {
    val isUnread = !item.isRead
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isUnread) BookAmigoBrandColors.GoldTintSurface else BookAmigoBrandColors.White,
        border = BorderStroke(
            width = if (isUnread) 1.5.dp else 1.dp,
            color = if (isUnread) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isUnread) BookAmigoBrandColors.PrimaryNavy else BookAmigoBrandColors.LightBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = iconForNotificationCategory(item.category),
                    contentDescription = null,
                    tint = if (isUnread) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.PrimaryNavy,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.category.replace('_', ' '),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.referenceCode?.let { ref ->
                            Text(
                                text = ref,
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                        if (isUnread) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(BookAmigoBrandColors.SecondaryGold),
                            )
                        }
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoBrandColors.SecondaryText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
