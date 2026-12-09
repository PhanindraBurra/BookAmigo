package com.bookamigo.shared.network

import com.bookamigo.shared.model.ChatMessageDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow

sealed interface RealtimeState {
    data object Connecting : RealtimeState
    data class Connected(val channel: String, val messages: List<ChatMessageDto>) : RealtimeState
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

        while (true) {
            try {
                when (val msgRes = apiClient.getBookingMessages(bookingId)) {
                    is ApiResult.Success -> {
                        backoffMs = pollIntervalMs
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
                        if (changed || seenSet.isEmpty()) {
                            emit(RealtimeState.Connected(channel = channel, messages = ordered.toList()))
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
                                var changed = false
                                sync.data.messages.forEach { msg ->
                                    if (seenSet.add(msg.id)) { ordered.add(msg); changed = true }
                                }
                                if (changed) emit(RealtimeState.Connected(channel, ordered.toList()))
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
     * Emits periodic sync ticks for booking/job lists, cancelling cleanly on disposal or logout.
     */
    fun observeSyncTicks(intervalMs: Long = 15_000L): Flow<Unit> = flow {
        while (true) {
            delay(intervalMs)
            emit(Unit)
        }
    }
}
