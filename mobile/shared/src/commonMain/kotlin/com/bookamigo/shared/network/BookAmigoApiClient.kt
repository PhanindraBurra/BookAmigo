package com.bookamigo.shared.network

import com.bookamigo.shared.model.*
import com.bookamigo.shared.platform.AppConfig
import com.bookamigo.shared.platform.SecureTokenStorage
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.client.plugins.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val code: String, val message: String) : ApiResult<Nothing>()
}

class BookAmigoApiClient(
    private val config: AppConfig,
    private val tokenStorage: SecureTokenStorage,
) {
    private val refreshMutex = Mutex()
    private val client = HttpClient {
        install(WebSockets)
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                }
            )
        }
    }

    suspend fun login(email: String, password: String): ApiResult<AuthResponse> =
        postAuth("/login", LoginRequest(email, password))

    suspend fun register(
        email: String,
        password: String,
        name: String,
        role: UserRole = UserRole.CUSTOMER,
    ): ApiResult<AuthResponse> =
        post("/api/v1/auth/register", RegisterRequest(email, password, name, role))

    suspend fun switchRole(role: UserRole): ApiResult<RoleSwitchResponse> =
        post("/api/v1/auth/switch-role", RoleSwitchRequest(role))

    suspend fun logout(): ApiResult<Unit> {
        runCatching { postAuthWithToken<Map<String, String>, Map<String, Boolean>>("/logout", emptyMap(), tokenStorage.getRefreshToken() ?: tokenStorage.getToken().orEmpty()) }
        tokenStorage.clearSession()
        return ApiResult.Success(Unit)
    }

    suspend fun restoreSession(): ApiResult<AuthResponse> = refreshMutex.withLock {
        val stored = tokenStorage.getSession() ?: return@withLock ApiResult.Error("NO_SESSION", "No saved session.")
        when (val result = postAuthWithToken<Map<String, String>, AuthResponse>("/refresh", emptyMap(), stored.refreshToken ?: stored.token)) {
            is ApiResult.Success -> {
                tokenStorage.saveSession(result.data.token, result.data.user, result.data.refreshToken)
                result
            }
            is ApiResult.Error -> if (result.code in setOf("HTTP_401", "UNAUTHORIZED", "SESSION_REVOKED")) {
                tokenStorage.clearSession()
                result
            } else {
                // Keep the encrypted session for temporary offline/network failures.
                ApiResult.Success(AuthResponse(stored.token, stored.user, stored.refreshToken))
            }
        }
    }

    suspend fun refreshSession(): ApiResult<AuthResponse> = restoreSession()

    suspend fun persistAuth(response: AuthResponse) {
        tokenStorage.saveSession(response.token, response.user, response.refreshToken)
    }

    suspend fun deleteAccount(): ApiResult<Map<String, Boolean>> =
        deleteMarketplace("/account/delete")

    suspend fun getCategories(): ApiResult<CategoriesResponse> =
        getMarketplace("/categories")

    suspend fun getServices(categoryId: String? = null): ApiResult<ServicesResponse> =
        getMarketplace(if (categoryId != null) "/services?categoryId=$categoryId" else "/services")

    suspend fun getAddresses(): ApiResult<AddressesResponse> =
        getMarketplace("/customer/addresses")

    suspend fun createAddress(label: String, line1: String, city: String, pincode: String): ApiResult<CreateAddressResponse> =
        postMarketplace("/customer/addresses", CreateAddressRequest(label, line1, city, pincode))

    suspend fun createBooking(serviceId: String, addressId: String, scheduledAt: String, durationMins: Int = 60): ApiResult<CreateBookingResponse> =
        postMarketplace("/customer/bookings", CreateBookingRequest(serviceId, addressId, scheduledAt, durationMins))

    suspend fun cancelBooking(bookingId: String): ApiResult<JobActionResponse> =
        postMarketplace("/customer/bookings/$bookingId/cancel", emptyMap<String, String>())

    suspend fun getCustomerBookings(): ApiResult<BookingsResponse> =
        getMarketplace("/customer/bookings")

    suspend fun getBookingPaymentStatus(bookingId: String): ApiResult<PaymentStatusResponse> =
        getMarketplace("/customer/bookings/$bookingId/payment")

    suspend fun getBookingLocation(bookingId: String): ApiResult<BookingLocationResponse> =
        getMarketplace("/customer/bookings/$bookingId/location")

    suspend fun publishAgentLocation(
        bookingId: String,
        latitude: Double,
        longitude: Double,
        recordedAt: String,
    ): ApiResult<Map<String, String>> = postMarketplace(
        "/agent/bookings/$bookingId/location",
        PublishLocationRequest(latitude, longitude, recordedAt),
    )

    suspend fun getWallet(): ApiResult<WalletResponse> =
        get("/api/v1/customer/wallet")

    suspend fun getNotifications(): ApiResult<NotificationsResponse> =
        getMarketplace("/notifications")

    suspend fun markNotificationRead(notificationId: String): ApiResult<Map<String, Boolean>> =
        postMarketplace("/notifications/$notificationId/read", emptyMap<String, String>())

    suspend fun getNotificationPreferences(): ApiResult<NotificationPreferencesResponse> =
        getMarketplace("/notifications/preferences")

    suspend fun updateNotificationPreferences(
        bookingUpdates: Boolean,
        chatMessages: Boolean,
        marketing: Boolean,
    ): ApiResult<NotificationPreferencesResponse> = patchMarketplace(
        "/notifications/preferences",
        mapOf("bookingUpdates" to bookingUpdates, "chatMessages" to chatMessages, "marketing" to marketing),
    )

    suspend fun getSupportTickets(): ApiResult<SupportTicketsResponse> = getMarketplace("/support/tickets")

    suspend fun createSupportTicket(subject: String, message: String, bookingId: String? = null): ApiResult<SupportTicketResponse> = postMarketplace(
        "/support/tickets",
        mapOf("subject" to subject, "message" to message, "bookingId" to bookingId),
    )

    suspend fun getPayoutMethod(): ApiResult<Map<String, String?>> = getMarketplace("/agent/payout-method")

    suspend fun updatePayoutMethod(type: String, value: String, ifsc: String? = null): ApiResult<Map<String, String?>> = putMarketplace(
        "/agent/payout-method",
        if (type == "UPI") mapOf("type" to type, "upiId" to value) else mapOf("type" to type, "accountNumber" to value, "ifsc" to (ifsc ?: "")),
    )

    private suspend inline fun <reified Req, reified Res> patchMarketplace(path: String, body: Req): ApiResult<Res> = patchTo(config.marketplaceBaseUrl ?: config.apiBaseUrl, path, body)

    private suspend inline fun <reified Req, reified Res> putMarketplace(path: String, body: Req): ApiResult<Res> = putTo(config.marketplaceBaseUrl ?: config.apiBaseUrl, path, body)

    private suspend inline fun <reified Req, reified Res> put(path: String, body: Req): ApiResult<Res> = putTo(config.apiBaseUrl, path, body)

    private suspend inline fun <reified Req, reified Res> putTo(baseUrl: String, path: String, body: Req): ApiResult<Res> {
        return try {
            val token = tokenStorage.getToken()
            val response = client.put("$baseUrl$path") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                setBody(body)
            }
            val envelope = response.body<ApiEnvelope<Res>>()
            if (envelope.ok && envelope.data != null) ApiResult.Success(envelope.data)
            else ApiResult.Error(envelope.error?.code ?: "HTTP_${response.status.value}", envelope.error?.message ?: "Request failed.")
        } catch (e: Exception) { ApiResult.Error("NETWORK_ERROR", e.message ?: "Request failed.") }
    }

    private suspend inline fun <reified Req, reified Res> patchTo(baseUrl: String, path: String, body: Req): ApiResult<Res> {
        return try {
            val token = tokenStorage.getToken()
            val response = client.patch("$baseUrl$path") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                setBody(body)
            }
            val envelope = response.body<ApiEnvelope<Res>>()
            if (envelope.ok && envelope.data != null) ApiResult.Success(envelope.data)
            else ApiResult.Error(envelope.error?.code ?: "HTTP_${response.status.value}", envelope.error?.message ?: "Request failed.")
        } catch (e: Exception) { ApiResult.Error("NETWORK_ERROR", e.message ?: "Request failed.") }
    }

    suspend fun getBookingMessages(bookingId: String): ApiResult<MessagesResponse> =
        getMarketplace("/customer/bookings/$bookingId/messages")

    suspend fun sendBookingMessage(bookingId: String, body: String): ApiResult<Unit> =
        postMarketplace("/customer/bookings/$bookingId/messages", SendMessageRequest(body))

    suspend fun rescheduleBooking(bookingId: String, scheduledAt: String): ApiResult<JobActionResponse> =
        postMarketplace("/customer/bookings/$bookingId/reschedule", mapOf("scheduledAt" to scheduledAt))

    suspend fun submitReview(bookingId: String, rating: Int, comment: String): ApiResult<Map<String, Boolean>> =
        postMarketplace("/customer/bookings/$bookingId/review", mapOf("rating" to rating, "comment" to comment))

    suspend fun getFavorites(): ApiResult<FavoritesResponse> =
        getMarketplace("/customer/favorites")

    suspend fun addFavorite(agentId: String): ApiResult<Map<String, Boolean>> =
        postMarketplace("/customer/favorites/$agentId", emptyMap<String, String>())

    suspend fun removeFavorite(agentId: String): ApiResult<Map<String, Boolean>> =
        deleteMarketplace("/customer/favorites/$agentId")

    suspend fun validateCoupon(code: String, amountPaise: Int): ApiResult<Map<String, String>> =
        postMarketplace("/customer/coupons/validate", mapOf("code" to code, "amountPaise" to amountPaise.toString()))

    suspend fun updateProfile(name: String, phone: String): ApiResult<Map<String, Boolean>> =
        post("/api/v1/customer/profile", mapOf("name" to name, "phone" to phone))

    suspend fun deleteAddress(addressId: String): ApiResult<Map<String, Boolean>> =
        post("/api/v1/customer/addresses/$addressId", mapOf("_method" to "DELETE"))

    suspend fun updateAddress(
        addressId: String,
        label: String,
        line1: String,
        city: String,
        pincode: String,
    ): ApiResult<Map<String, Boolean>> =
        post(
            "/api/v1/customer/addresses/$addressId",
            mapOf("_method" to "PATCH", "label" to label, "line1" to line1, "city" to city, "pincode" to pincode),
        )

    suspend fun getProviders(): ApiResult<Map<String, List<Map<String, String>>>> =
        getMarketplace("/providers")

    suspend fun getAvailableSlots(
        agentId: String,
        serviceId: String,
        date: String,
        durationMins: Int = 60,
        excludeBookingId: String? = null,
    ): ApiResult<AvailabilityResponse> {
        val excludeParam = if (excludeBookingId != null) "&excludeBookingId=$excludeBookingId" else ""
        return getMarketplace("/slots?agentId=$agentId&serviceId=$serviceId&date=$date&durationMins=$durationMins$excludeParam")
    }

    suspend fun getAgentJobs(): ApiResult<JobsResponse> =
        get("/api/v1/agent/jobs")

    suspend fun acceptJob(jobId: String): ApiResult<JobActionResponse> =
        postMarketplace("/agent/jobs/$jobId/accept", emptyMap<String, String>())

    suspend fun rejectJob(jobId: String): ApiResult<JobActionResponse> =
        postMarketplace("/agent/jobs/$jobId/reject", emptyMap<String, String>())

    suspend fun updateJobStatus(jobId: String, status: String): ApiResult<JobActionResponse> =
        post("/api/v1/agent/jobs/$jobId/status", JobStatusRequest(status))

    suspend fun getAgentEarnings(page: Int = 1, limit: Int = 10): ApiResult<EarningsResponse> =
        getMarketplace("/agent/earnings?page=$page&limit=$limit")

    suspend fun getAgentPayoutDetail(payoutId: String): ApiResult<com.bookamigo.shared.model.PayoutDetailResponse> =
        getMarketplace("/agent/earnings/$payoutId")

    suspend fun getAgentProfile(): ApiResult<Map<String, String>> =
        get("/api/v1/agent/profile")

    suspend fun updateAgentProfile(displayName: String, bio: String): ApiResult<Map<String, Boolean>> =
        post("/api/v1/agent/profile", mapOf("displayName" to displayName, "bio" to bio))

    suspend fun getAgentAvailability(): ApiResult<Map<String, String>> =
        getMarketplace("/agent/availability")

    suspend fun getAgentSchedule(): ApiResult<com.bookamigo.shared.model.AgentScheduleResponse> =
        getMarketplace("/agent/schedule")

    suspend fun createAgentBreak(dayOfWeek: Int, startTime: String, endTime: String): ApiResult<Map<String, String>> =
        postMarketplace("/agent/schedule/breaks", mapOf("dayOfWeek" to dayOfWeek.toString(), "startTime" to startTime, "endTime" to endTime))

    suspend fun deleteAgentBreak(breakId: String): ApiResult<Map<String, Boolean>> =
        deleteMarketplace("/agent/schedule/breaks/$breakId")

    suspend fun copyAgentSchedule(sourceDay: Int, targetDays: List<Int>): ApiResult<Map<String, List<Int>>> =
        postMarketplace("/agent/schedule/copy", com.bookamigo.shared.model.CopyScheduleRequest(sourceDay, targetDays))

    suspend fun updateAgentAvailability(startTime: String, endTime: String): ApiResult<Map<String, Boolean>> =
        post("/api/v1/agent/availability", mapOf("startTime" to startTime, "endTime" to endTime))

    suspend fun createAgentAvailability(date: String, startTime: String, endTime: String): ApiResult<Map<String, String>> =
        post("/api/v1/agent/availability", mapOf("date" to "${date}T00:00:00+05:30", "startTime" to startTime, "endTime" to endTime))

    suspend fun addAgentTimeOff(startAt: String, endAt: String, reason: String): ApiResult<Map<String, Boolean>> =
        post("/api/v1/agent/time-off", mapOf("startAt" to startAt, "endAt" to endAt, "reason" to reason))

    suspend fun getAgentServices(): ApiResult<ServicesResponse> =
        get("/api/v1/agent/services")

    suspend fun assignAgentService(serviceId: String, customPricePaise: Int): ApiResult<Map<String, Boolean>> =
        post("/api/v1/agent/services", mapOf("serviceId" to serviceId, "customPrice" to customPricePaise.toString()))

    suspend fun getReview(bookingId: String): ApiResult<Map<String, String>> =
        getMarketplace("/customer/bookings/$bookingId/review")

    suspend fun requestSignedUploadUrl(
        bucket: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Int,
    ): ApiResult<Map<String, String>> =
        post(
            "/api/v1/storage/signed-url",
            mapOf("bucket" to bucket, "fileName" to fileName, "mimeType" to mimeType, "sizeBytes" to sizeBytes.toString()),
        )

    suspend fun uploadBytesToSignedUrl(
        signedUrl: String,
        mimeType: String,
        bytes: ByteArray,
    ): ApiResult<Unit> {
        return try {
            val response = client.put(signedUrl) {
                header(HttpHeaders.ContentType, mimeType)
                setBody(bytes)
            }
            if (response.status.value in 200..299) {
                ApiResult.Success(Unit)
            } else {
                ApiResult.Error("UPLOAD_FAILED", "Upload failed with HTTP ${response.status.value}.")
            }
        } catch (e: Exception) {
            ApiResult.Error("NETWORK_ERROR", e.message ?: "Upload failed.")
        }
    }

    private suspend inline fun <reified Res> get(path: String): ApiResult<Res> {
        return getFrom(config.apiBaseUrl, path)
    }

    private suspend inline fun <reified Res> getMarketplace(path: String): ApiResult<Res> {
        return getFrom(config.marketplaceBaseUrl ?: config.apiBaseUrl, path)
    }

    private suspend inline fun <reified Res> getFrom(baseUrl: String, path: String, allowAuthRecovery: Boolean = true): ApiResult<Res> {
        val result = getFromOnce<Res>(baseUrl, path)
        if (!allowAuthRecovery || result !is ApiResult.Error || result.code !in setOf("HTTP_401", "UNAUTHORIZED", "SESSION_REVOKED")) return result
        return when (refreshSession()) {
            is ApiResult.Success -> getFromOnce(baseUrl, path)
            is ApiResult.Error -> ApiResult.Error("SESSION_EXPIRED", "Your session has expired. Please sign in again.")
        }
    }

    private suspend inline fun <reified Res> getFromOnce(baseUrl: String, path: String): ApiResult<Res> {
        return try {
            val token = tokenStorage.getToken()
            val response = client.get("$baseUrl$path") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
            val envelope = response.body<ApiEnvelope<Res>>()
            if (envelope.ok && envelope.data != null) {
                ApiResult.Success(envelope.data)
            } else {
                val code = envelope.error?.code ?: "HTTP_${response.status.value}"
                ApiResult.Error(code, envelope.error?.message ?: "Request failed.")
            }
        } catch (e: io.ktor.client.plugins.ResponseException) {
            ApiResult.Error("HTTP_${e.response.status.value}", "BookAmigo returned HTTP ${e.response.status.value}.")
        } catch (e: Exception) {
            ApiResult.Error("NETWORK_ERROR", e.message ?: "Network error.")
        }
    }

    private suspend inline fun <reified Req, reified Res> post(
        path: String,
        body: Req,
    ): ApiResult<Res> {
        return postTo(config.apiBaseUrl, path, body)
    }

    private suspend inline fun <reified Req, reified Res> postAuth(
        path: String,
        body: Req,
    ): ApiResult<Res> = postTo(config.apiBaseUrl, path, body)

    private suspend inline fun <reified Req, reified Res> postAuthWithToken(
        path: String,
        body: Req,
        token: String,
    ): ApiResult<Res> = postTo(config.apiBaseUrl, path, body, token)

    private suspend inline fun <reified Res> delete(path: String): ApiResult<Res> {
        return try {
            val token = tokenStorage.getToken()
            val response = client.delete("${config.apiBaseUrl}$path") {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
            val envelope = response.body<ApiEnvelope<Res>>()
            if (envelope.ok && envelope.data != null) ApiResult.Success(envelope.data)
            else ApiResult.Error(envelope.error?.code ?: "HTTP_${response.status.value}", envelope.error?.message ?: "Request failed.")
        } catch (e: Exception) { ApiResult.Error("NETWORK_ERROR", e.message ?: "Network error.") }
    }

    private suspend inline fun <reified Req, reified Res> postMarketplace(
        path: String,
        body: Req,
    ): ApiResult<Res> {
        return postTo(config.marketplaceBaseUrl ?: config.apiBaseUrl, path, body)
    }

    private suspend inline fun <reified Res> deleteMarketplace(path: String): ApiResult<Res> {
        return try {
            val token = tokenStorage.getToken()
            val response = client.delete("${config.marketplaceBaseUrl ?: config.apiBaseUrl}$path") {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
            val envelope = response.body<ApiEnvelope<Res>>()
            if (envelope.ok && envelope.data != null) ApiResult.Success(envelope.data)
            else ApiResult.Error(envelope.error?.code ?: "HTTP_${response.status.value}", envelope.error?.message ?: "Request failed.")
        } catch (e: Exception) { ApiResult.Error("NETWORK_ERROR", e.message ?: "Network error.") }
    }

    private suspend inline fun <reified Req, reified Res> postTo(
        baseUrl: String,
        path: String,
        body: Req,
        overrideToken: String? = null,
    ): ApiResult<Res> {
        return try {
            val token = overrideToken ?: tokenStorage.getToken()
            val response = client.post("$baseUrl$path") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(body)
            }
            val envelope = response.body<ApiEnvelope<Res>>()
            if (envelope.ok && envelope.data != null) {
                ApiResult.Success(envelope.data)
            } else {
                ApiResult.Error(
                    envelope.error?.code ?: "HTTP_${response.status.value}",
                    envelope.error?.message ?: "Request failed.",
                )
            }
        } catch (e: kotlinx.serialization.SerializationException) {
            ApiResult.Error("RESPONSE_PARSE_ERROR", e.message ?: "The server returned an unexpected response.")
        } catch (e: io.ktor.client.plugins.ResponseException) {
            ApiResult.Error("HTTP_${e.response.status.value}", "BookAmigo returned HTTP ${e.response.status.value}.")
        } catch (e: Exception) {
            ApiResult.Error("NETWORK_ERROR", e.message ?: "Network error.")
        }
    }

    suspend fun verifyOtp(idToken: String, role: String = "CUSTOMER"): ApiResult<AuthResponse> {
        val result = postAuth<Map<String, String>, AuthResponse>(
            "/otp",
            mapOf("idToken" to idToken, "role" to role),
        )
        if (result is ApiResult.Success) {
            tokenStorage.saveSession(result.data.token, result.data.user)
        }
        return result
    }

    suspend fun registerDeviceToken(token: String, platform: String): ApiResult<Map<String, Boolean>> {
        return post(
            "/api/v1/device-tokens",
            mapOf("token" to token, "platform" to platform),
        )
    }

    suspend fun authorizeBookingRealtime(bookingId: String): ApiResult<Map<String, String>> =
        post("/api/v1/realtime/auth", mapOf("bookingId" to bookingId))

    suspend fun getRealtimeConfig(): ApiResult<RealtimeConfigResponse> =
        get("/api/v1/realtime/config")

    fun observeRealtime(channel: String): Flow<Unit> = flow {
        val config = getRealtimeConfig()
        if (config !is ApiResult.Success) throw IllegalStateException("Realtime configuration unavailable")
        val wsBase = config.data.url.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        val wsUrl = "$wsBase/realtime/v1/websocket?apikey=${config.data.anonKey}&vsn=1.0.0"
        client.webSocket(urlString = wsUrl) {
            coroutineScope {
                val heartbeat = launch {
                    while (true) {
                        delay(25_000)
                        send(Frame.Text("{\"topic\":\"phoenix\",\"event\":\"heartbeat\",\"payload\":{},\"ref\":\"hb\"}"))
                    }
                }
                try {
                    send(Frame.Text("{\"topic\":\"$channel\",\"event\":\"phx_join\",\"payload\":{\"access_token\":\"${config.data.realtimeToken}\"},\"ref\":\"1\"}"))
                    var joined = false
                    withTimeout(240_000) {
                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                val text = frame.readText()
                                if (text.contains("\"event\":\"phx_reply\"") && text.contains("\"status\":\"ok\"")) joined = true
                                if (text.contains("phx_error") || (text.contains("phx_reply") && text.contains("\"status\":\"error\""))) {
                                    throw IllegalStateException("Realtime channel rejected")
                                }
                                if (text.contains("broadcast") || text.contains("chat.message") || text.contains("booking.status_changed")) emit(Unit)
                            }
                        }
                    }
                    if (!joined) throw IllegalStateException("Realtime channel join was not acknowledged")
                } finally {
                    heartbeat.cancel()
                }
            }
        }
    }
}
