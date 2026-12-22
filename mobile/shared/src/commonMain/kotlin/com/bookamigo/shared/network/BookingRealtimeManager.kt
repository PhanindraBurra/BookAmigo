package com.bookamigo.shared.network

import com.bookamigo.shared.model.BookingChatConversationDto
import com.bookamigo.shared.model.ChatMessageDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow

sealed interface RealtimeState {
    data object Connecting : RealtimeState
    data class Connected(
        val channel: String,
        val messages: List<ChatMessageDto>,
        val conversation: BookingChatConversationDto? = null,
    ) : RealtimeState
    data class Error(val message: String) : RealtimeState
}

/**
 * Manages authorized booking-channel state with deduplication, exponential backoff
 * on network loss, and clean coroutine cancellation on screen disposal or logout.
 */
class BookingRealtimeManager(
    private val apiClient: BookAmigoApiClient,
) {
    fun observeBookingChat(
        bookingId: String,
        pollIntervalMs: Long = 4_000L,
    ): Flow<RealtimeState> = flow {
        emit(RealtimeState.Connecting)
        val authRes = apiClient.authorizeBookingRealtime(bookingId)
        if (authRes is ApiResult.Error) {
            emit(RealtimeState.Error(authRes.message))
            return@flow
        }
        val channel = (authRes as ApiResult.Success).data["channel"] ?: "booking:$bookingId"
        val seenIds = ArrayDeque<String>()
        val seenSet = HashSet<String>()
        val ordered = mutableListOf<ChatMessageDto>()
        val maxSeen = 500
        var backoffMs = pollIntervalMs
        var latestConversation: BookingChatConversationDto? = null

        while (true) {
            try {
                when (val msgRes = apiClient.getBookingMessages(bookingId)) {
                    is ApiResult.Success -> {
                        backoffMs = pollIntervalMs
                        val convChanged = msgRes.data.conversation != null && msgRes.data.conversation != latestConversation
                        if (msgRes.data.conversation != null) latestConversation = msgRes.data.conversation
                        var changed = false
                        msgRes.data.messages.forEach { msg ->
                            if (seenSet.add(msg.id)) {
                                seenIds.addLast(msg.id)
                                if (seenIds.size > maxSeen) {
                                    seenSet.remove(seenIds.removeFirst())
                                }
                                ordered.add(msg)
                                changed = true
                            }
                        }
                        if (changed || convChanged || seenSet.isEmpty()) {
                            emit(
                                RealtimeState.Connected(
                                    channel = channel,
                                    messages = ordered.toList(),
                                    conversation = latestConversation,
                                ),
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        emit(RealtimeState.Error(msgRes.message))
                        backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                    }
                }
                if (backoffMs == pollIntervalMs) {
                    apiClient.observeRealtime(channel).collect {
                        when (val sync = apiClient.getBookingMessages(bookingId)) {
                            is ApiResult.Success -> {
                                val convChanged = sync.data.conversation != null && sync.data.conversation != latestConversation
                                if (sync.data.conversation != null) latestConversation = sync.data.conversation
                                var changed = false
                                sync.data.messages.forEach { msg ->
                                    if (seenSet.add(msg.id)) { ordered.add(msg); changed = true }
                                }
                                if (changed || convChanged) {
                                    emit(
                                        RealtimeState.Connected(
                                            channel = channel,
                                            messages = ordered.toList(),
                                            conversation = latestConversation,
                                        ),
                                    )
                                }
                            }
                            is ApiResult.Error -> emit(RealtimeState.Error(sync.messageForRealtime()))
                        }
                    }
                } else delay(backoffMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emit(RealtimeState.Error(e.message ?: "Realtime connection interrupted."))
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                delay(backoffMs)
            }
        }
    }

    private fun ApiResult.Error.messageForRealtime(): String = message

    /**
     * Observes real-time booking & offer events on the authenticated Agent's Supabase
     * Realtime channel, falling back cleanly to controlled backoff sync ticks if offline.
     */
    fun observeAgentLiveEvents(
        fallbackSyncMs: Long = 12_000L,
    ): Flow<Unit> = flow {
        var backoffMs = fallbackSyncMs
        while (true) {
            try {
                val authRes = apiClient.authorizeAgentRealtime()
                if (authRes is ApiResult.Success) {
                    val channel = authRes.data["channel"]
                    if (!channel.isNullOrBlank()) {
                        backoffMs = fallbackSyncMs
                        apiClient.observeRealtime(channel).collect {
                            emit(Unit)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            }
            delay(backoffMs)
            emit(Unit)
        }
    }

    /**
     * Observes booking-scoped or participant-scoped Supabase Realtime updates (`booking:<id>` or
     * `customer:<id>` / `agent:<id>`), falling back safely to backoff ticks if offline.
     */
    fun observeBookingLiveEvents(
        bookingId: String? = null,
        fallbackSyncMs: Long = 10_000L,
    ): Flow<Unit> = flow {
        var backoffMs = fallbackSyncMs
        while (true) {
            try {
                val authRes = if (!bookingId.isNullOrBlank()) {
                    apiClient.authorizeBookingRealtime(bookingId)
                } else {
                    apiClient.authorizeAgentRealtime()
                }
                if (authRes is ApiResult.Success) {
                    val channel = authRes.data["channel"]
                    if (!channel.isNullOrBlank()) {
                        backoffMs = fallbackSyncMs
                        apiClient.observeRealtime(channel).collect {
                            emit(Unit)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            }
            delay(backoffMs)
            emit(Unit)
        }
    }

    /**
     * Emits periodic sync ticks for booking/job lists, cancelling cleanly on disposal or logout.
     */
    fun observeSyncTicks(intervalMs: Long = 15_000L): Flow<Unit> = flow {
        while (true) {
            delay(intervalMs)
            emit(Unit)
        }
    }
}
