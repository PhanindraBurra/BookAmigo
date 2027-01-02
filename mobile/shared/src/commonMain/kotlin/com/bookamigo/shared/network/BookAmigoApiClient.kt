package com.bookamigo.shared.network

import com.bookamigo.shared.model.*
import com.bookamigo.shared.platform.AppConfig
import com.bookamigo.shared.platform.SecureTokenStorage
import com.bookamigo.shared.platform.percentEncodeQueryValue
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.HttpTimeout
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
        install(HttpTimeout) {
            requestTimeoutMillis = 15_000
            connectTimeoutMillis = 8_000
            socketTimeoutMillis = 15_000
        }
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                    encodeDefaults = true
                    explicitNulls = false
                }
            )
        }
    }

    suspend fun login(identifier: String, password: String, role: UserRole? = null): ApiResult<AuthResponse> =
        postAuth("/login", LoginRequest(email = identifier, identifier = identifier, password = password, role = role))

    suspend fun checkRegistrationAvailable(
        email: String,
        phone: String,
        password: String,
        name: String,
        role: UserRole = UserRole.CUSTOMER,
        termsAccepted: Boolean = true,
    ): ApiResult<RegisterCheckResponse> =
        postAuth(
            "/register/check",
            RegisterRequest(
                email = email,
                password = password,
                name = name,
                phone = phone,
                role = role,
                termsAccepted = termsAccepted,
            ),
        )

    suspend fun register(
        email: String,
        password: String,
        name: String,
        phone: String? = null,
        firebaseIdToken: String? = null,
        role: UserRole = UserRole.CUSTOMER,
        termsAccepted: Boolean = true,
        termsVersion: String = "2027-01-01",
        marketingConsent: Boolean = false,
    ): ApiResult<AuthResponse> =
        postAuth(
            "/register",
            RegisterRequest(email, password, name, phone, firebaseIdToken, role, termsAccepted, termsVersion, marketingConsent),
        )

    suspend fun getMe(): ApiResult<UserMeResponse> =
        getFrom(config.apiBaseUrl, "/me")

    suspend fun switchRole(role: UserRole): ApiResult<RoleSwitchResponse> =
        post("/api/v1/auth/switch-role", RoleSwitchRequest(role))

    suspend fun logout(): ApiResult<Unit> {
        val currentSession = tokenStorage.getSession()
        if (currentSession?.user?.role == UserRole.AGENT) {
            runCatching { updateAgentOnlineStatus(false) }
        }
        runCatching { postAuthWithToken<Map<String, String>, Map<String, Boolean>>("/logout", emptyMap(), currentSession?.refreshToken ?: currentSession?.token.orEmpty()) }
        tokenStorage.clearSession()
        return ApiResult.Success(Unit)
    }

    suspend fun restoreSession(): ApiResult<AuthResponse> = refreshMutex.withLock {
        val stored = tokenStorage.getSession() ?: return@withLock ApiResult.Error("NO_SESSION", "No saved session.")
        when (val result = postAuthWithToken<Map<String, String>, AuthResponse>("/refresh", emptyMap(), stored.refreshToken ?: stored.token)) {
            is ApiResult.Success -> {
                val refreshedUser = result.data.user ?: stored.user
                if (result.data.token.isNotBlank()) {
                    tokenStorage.saveSession(result.data.token, refreshedUser, result.data.refreshToken ?: stored.refreshToken)
                    ApiResult.Success(result.data.copy(user = refreshedUser))
                } else {
                    ApiResult.Error("SESSION_EXPIRED", "Your session has expired. Please sign in again.")
                }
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
        val user = response.user ?: return
        if (response.token.isBlank()) return
        tokenStorage.saveSession(response.token, user, response.refreshToken)
    }

    suspend fun updateStoredUser(user: AuthUser) {
        val existing = tokenStorage.getSession() ?: return
        tokenStorage.saveSession(existing.token, user, existing.refreshToken)
    }

    suspend fun deleteAccount(): ApiResult<Map<String, Boolean>> =
        deleteMarketplace("/account/delete")

    suspend fun getCategories(): ApiResult<CategoriesResponse> =
        getMarketplace("/categories")

    suspend fun getServices(categoryId: String? = null): ApiResult<ServicesResponse> =
        getMarketplace(if (categoryId != null) "/services?categoryId=$categoryId&limit=100" else "/services?limit=200")

    suspend fun searchPlaces(query: String): ApiResult<PlaceSearchResponse> =
        getMarketplace("/customer/places/search?q=${percentEncodeQueryValue(query.trim())}")

    suspend fun reversePlaceLookup(latitude: Double, longitude: Double): ApiResult<PlaceSuggestionDto> =
        getMarketplace("/customer/places/reverse?lat=$latitude&lng=$longitude")

    suspend fun getAddresses(): ApiResult<AddressesResponse> =
        getMarketplace("/customer/addresses")

    suspend fun createAddress(
        label: String,
        line1: String,
        city: String,
        pincode: String,
        landmark: String? = null,
        lat: Double? = null,
        lng: Double? = null,
        isDefault: Boolean = true,
    ): ApiResult<CreateAddressResponse> =
        postMarketplace(
            "/customer/addresses",
            CreateAddressRequest(label, line1, city, pincode, landmark, lat, lng, isDefault),
        )

    suspend fun setDefaultAddress(addressId: String): ApiResult<Map<String, Boolean>> =
        postMarketplace("/customer/addresses/$addressId/default", emptyMap<String, String>())

    suspend fun createBooking(
        serviceId: String,
        addressId: String,
        scheduledAt: String,
        durationMins: Int = 60,
        agentId: String? = null,
        notes: String? = null,
        couponCode: String? = null,
        idempotencyKey: String = "bk_${kotlin.random.Random.nextLong(100_000_000L, 999_999_999L)}_${durationMins}",
        spec: BookingServiceSpec = BookingServiceSpec(),
    ): ApiResult<CreateBookingResponse> =
        postMarketplace(
            "/customer/bookings",
            CreateBookingRequest(
                serviceId = serviceId,
                addressId = addressId,
                scheduledAt = scheduledAt,
                durationMins = durationMins,
                agentId = agentId,
                notes = notes,
                couponCode = couponCode,
                quantity = spec.quantity,
                extraUnits = spec.extraUnits,
                switchCount = spec.switchCount,
                socketCount = spec.socketCount,
                boardCount = spec.boardCount,
                switchVariant = spec.switchVariant,
            ),
            extraHeaders = mapOf("Idempotency-Key" to idempotencyKey),
        )

    suspend fun cancelBooking(bookingId: String): ApiResult<JobActionResponse> =
        postMarketplace("/customer/bookings/$bookingId/cancel", emptyMap<String, String>())

    suspend fun getCustomerBookings(): ApiResult<BookingsResponse> =
        getMarketplace("/customer/bookings")

    suspend fun getBookingDetail(bookingId: String): ApiResult<BookingDetailResponse> =
        getMarketplace("/customer/bookings/$bookingId")

    suspend fun getBookingPaymentStatus(bookingId: String): ApiResult<PaymentStatusResponse> =
        getMarketplace("/customer/bookings/$bookingId/payment")

    suspend fun createRazorpayOrder(bookingId: String): ApiResult<RazorpayOrderResponse> =
        postMarketplace("/customer/bookings/$bookingId/payment", emptyMap<String, String>())

    suspend fun verifyRazorpayPayment(
        bookingId: String,
        orderId: String,
        paymentId: String,
        signature: String,
    ): ApiResult<VerifyRazorpayPaymentResponse> =
        postMarketplace(
            "/customer/bookings/$bookingId/payment/verify",
            VerifyRazorpayPaymentRequest(orderId, paymentId, signature),
        )

    suspend fun markRazorpayPaymentFailed(bookingId: String, orderId: String): ApiResult<Map<String, Boolean>> =
        postMarketplace("/customer/bookings/$bookingId/payment/fail", mapOf("orderId" to orderId))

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
        getMarketplace("/customer/wallet")

    suspend fun getNotifications(
        category: String = "ALL",
        page: Int = 1,
        limit: Int = 40,
    ): ApiResult<NotificationsResponse> =
        getMarketplace("/notifications?category=${category.trim()}&page=$page&limit=$limit")

    suspend fun markNotificationRead(notificationId: String): ApiResult<Map<String, Boolean>> =
        postMarketplace("/notifications/$notificationId/read", emptyMap<String, String>())

    suspend fun markAllNotificationsRead(): ApiResult<MarkAllNotificationsReadResponse> =
        postMarketplace("/notifications/read-all", emptyMap<String, String>())

    suspend fun getNotificationPreferences(): ApiResult<NotificationPreferencesResponse> =
        getMarketplace("/notifications/preferences")

    suspend fun updateNotificationPreferences(
        bookingUpdates: Boolean,
        chatMessages: Boolean,
        marketing: Boolean,
        rewardUpdates: Boolean = true,
        preferredLanguage: String = "en",
    ): ApiResult<NotificationPreferencesResponse> = patchMarketplace(
        "/notifications/preferences",
        UpdateNotificationPreferencesRequest(
            bookingUpdates = bookingUpdates,
            chatMessages = chatMessages,
            rewardUpdates = rewardUpdates,
            marketing = marketing,
            preferredLanguage = preferredLanguage,
        ),
    )

    suspend fun getSupportTickets(): ApiResult<SupportTicketsResponse> = getMarketplace("/support/tickets")

    suspend fun createSupportTicket(subject: String, message: String, bookingId: String? = null): ApiResult<SupportTicketResponse> = postMarketplace(
        "/support/tickets",
        CreatePaymentSupportRequest(
            category = "OTHER_PAYMENT_ISSUE",
            subject = subject,
            message = message,
            bookingId = bookingId,
        ),
    )

    suspend fun getAgentPaymentSupport(category: String? = null): ApiResult<PaymentSupportOverviewResponse> {
        val query = if (category.isNullOrBlank()) "" else "?category=${category.trim()}"
        return getMarketplace("/agent/payment-support$query")
    }

    suspend fun createSupportEvidenceUploadUrl(
        fileName: String,
        mimeType: String,
        sizeBytes: Int,
    ): ApiResult<SignedUploadUrlResponse> = postMarketplace(
        "/agent/payment-support/evidence-upload-url",
        PaymentSupportEvidenceUploadRequest(fileName = fileName, mimeType = mimeType, sizeBytes = sizeBytes),
    )

    suspend fun createAgentPaymentSupportCase(
        request: CreatePaymentSupportRequest,
    ): ApiResult<SupportTicketResponse> = postMarketplace("/agent/payment-support", request)

    suspend fun getAgentSettings(): ApiResult<AgentSettingsResponse> =
        getMarketplace("/agent/settings")

    suspend fun updateAgentSettings(request: UpdateAgentSettingsRequest): ApiResult<AgentSettingsResponse> =
        patchMarketplace("/agent/settings", request)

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

    suspend fun sendBookingMessage(
        bookingId: String,
        body: String,
        clientMessageId: String? = null,
    ): ApiResult<SendMessageResponse> =
        postMarketplace(
            "/customer/bookings/$bookingId/messages",
            SendMessageRequest(body = body, clientMessageId = clientMessageId),
        )

    suspend fun rescheduleBooking(bookingId: String, scheduledAt: String): ApiResult<JobActionResponse> =
        postMarketplace("/customer/bookings/$bookingId/reschedule", mapOf("scheduledAt" to scheduledAt))

    suspend fun submitReview(bookingId: String, rating: Int, comment: String): ApiResult<ReviewResponse> =
        postMarketplace("/customer/bookings/$bookingId/review", mapOf("rating" to rating, "comment" to comment))

    suspend fun reportExtraWorkDone(
        bookingId: String,
        workDescription: String,
        extraPaidPaise: Int,
    ): ApiResult<ExtraWorkReportResponse> =
        postMarketplace(
            "/customer/bookings/$bookingId/extra-work-report",
            mapOf(
                "workDescription" to workDescription,
                "extraPaidPaise" to extraPaidPaise,
            ),
        )

    suspend fun getFavorites(): ApiResult<FavoritesResponse> =
        getMarketplace("/customer/favorites")

    suspend fun addFavorite(agentId: String): ApiResult<FavoriteToggleResponse> =
        postMarketplace("/customer/favorites/$agentId", emptyMap<String, String>())

    suspend fun removeFavorite(agentId: String): ApiResult<FavoriteToggleResponse> =
        deleteMarketplace("/customer/favorites/$agentId")

    suspend fun validateCoupon(code: String, amountPaise: Int): ApiResult<CouponValidationResponse> =
        postMarketplace("/customer/coupons/validate", mapOf("code" to code, "amountPaise" to amountPaise.toString()))

    suspend fun updateProfile(name: String, phone: String): ApiResult<UpdateProfileResponse> =
        patchMarketplace("/customer/profile", mapOf("name" to name, "phone" to phone))

    suspend fun deleteAddress(addressId: String): ApiResult<Map<String, Boolean>> =
        deleteMarketplace("/customer/addresses/$addressId")

    suspend fun updateAddress(
        addressId: String,
        label: String,
        line1: String,
        city: String,
        pincode: String,
    ): ApiResult<Map<String, Boolean>> =
        patchMarketplace(
            "/customer/addresses/$addressId",
            mapOf("label" to label, "line1" to line1, "city" to city, "pincode" to pincode),
        )

    suspend fun getProviders(): ApiResult<ProvidersResponse> =
        getMarketplace("/providers")

    suspend fun getProvidersForService(serviceId: String): ApiResult<ProvidersResponse> =
        getMarketplace("/providers?serviceId=$serviceId")

    suspend fun getAvailableSlots(
        agentId: String,
        serviceId: String,
        date: String,
        durationMins: Int = 60,
        excludeBookingId: String? = null,
        spec: BookingServiceSpec = BookingServiceSpec(),
    ): ApiResult<AvailabilityResponse> {
        val excludeParam = if (excludeBookingId != null) "&excludeBookingId=$excludeBookingId" else ""
        val specParams = buildString {
            if (spec.quantity > 1) append("&quantity=${spec.quantity}")
            if (spec.extraUnits > 0) append("&extraUnits=${spec.extraUnits}")
            if (spec.switchCount > 0) append("&switchCount=${spec.switchCount}")
            if (spec.socketCount > 0) append("&socketCount=${spec.socketCount}")
            if (spec.boardCount > 1) append("&boardCount=${spec.boardCount}")
            if (spec.switchVariant != "NORMAL") append("&switchVariant=${spec.switchVariant}")
        }
        return getMarketplace("/slots?agentId=$agentId&serviceId=$serviceId&date=$date&durationMins=$durationMins$excludeParam$specParams")
    }

    suspend fun getAgentJobs(): ApiResult<JobsResponse> =
        getMarketplace("/agent/jobs")

    suspend fun getAgentJobDetail(bookingId: String): ApiResult<AgentJobDetailResponse> =
        getMarketplace("/agent/jobs/$bookingId")

    suspend fun getAgentDashboard(): ApiResult<AgentDashboardResponse> =
        getMarketplace("/agent/dashboard")

    suspend fun updateAgentOnlineStatus(isOnline: Boolean): ApiResult<AgentOnlineStatusResponse> =
        putMarketplace("/agent/online-status", AgentOnlineStatusRequest(isOnline = isOnline))

    suspend fun getAgentRequests(
        tab: String = "NEW",
        page: Int = 1,
        limit: Int = 20,
    ): ApiResult<AgentRequestsResponse> =
        getMarketplace("/agent/requests?tab=$tab&page=$page&limit=$limit")

    suspend fun acceptJob(jobId: String): ApiResult<JobActionResponse> =
        postMarketplace("/agent/jobs/$jobId/accept", emptyMap<String, String>())

    suspend fun rejectJob(jobId: String, reason: String? = null): ApiResult<JobActionResponse> =
        postMarketplace(
            "/agent/jobs/$jobId/reject",
            if (reason.isNullOrBlank()) emptyMap<String, String>() else mapOf("reason" to reason),
        )

    suspend fun updateJobStatus(jobId: String, status: String): ApiResult<JobActionResponse> =
        postMarketplace("/agent/jobs/$jobId/status", JobStatusRequest(status))

    suspend fun transitionAgentJob(
        jobId: String,
        status: String,
        note: String? = null,
    ): ApiResult<JobActionResponse> =
        postMarketplace("/agent/jobs/$jobId/status", JobStatusRequest(status = status, note = note))

    suspend fun getAgentEarnings(
        page: Int = 1,
        limit: Int = 20,
        period: String = "ALL",
        from: String? = null,
        to: String? = null,
    ): ApiResult<EarningsResponse> {
        val params = buildList {
            add("page=$page")
            add("limit=$limit")
            add("period=$period")
            if (!from.isNullOrBlank()) add("from=${from.trim()}")
            if (!to.isNullOrBlank()) add("to=${to.trim()}")
        }.joinToString("&")
        return getMarketplace("/agent/earnings?$params")
    }

    suspend fun updateAgentUpiPayoutMethod(upiId: String): ApiResult<PayoutMethodMutationResponse> =
        putMarketplace("/agent/payout-method", mapOf("type" to "UPI", "upiId" to upiId.trim()))

    suspend fun updateAgentBankPayoutMethod(request: UpdatePayoutMethodBankRequest): ApiResult<PayoutMethodMutationResponse> =
        putMarketplace("/agent/payout-method", request)

    suspend fun getAgentRewards(page: Int = 1, limit: Int = 20): ApiResult<AgentRewardsResponse> =
        getMarketplace("/agent/rewards?page=$page&limit=$limit")

    suspend fun getAgentAdditionalWork(
        bookingId: String? = null,
        status: String? = null,
    ): ApiResult<AgentAdditionalWorkListResponse> {
        val params = buildList {
            if (!bookingId.isNullOrBlank()) add("bookingId=${bookingId.trim()}")
            if (!status.isNullOrBlank()) add("status=${status.trim()}")
        }
        val query = if (params.isEmpty()) "" else "?${params.joinToString("&")}"
        return getMarketplace("/agent/additional-work$query")
    }

    suspend fun createAdditionalWorkEvidenceUploadUrl(
        bookingId: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Int,
    ): ApiResult<SignedUploadUrlResponse> =
        postMarketplace(
            "/agent/additional-work/evidence-upload-url",
            EvidenceUploadUrlRequest(bookingId = bookingId, fileName = fileName, mimeType = mimeType, sizeBytes = sizeBytes),
        )

    suspend fun createAgentAdditionalWorkProposal(
        request: CreateAgentAdditionalWorkRequest,
    ): ApiResult<AdditionalWorkItemResponse> =
        postMarketplace("/agent/additional-work", request)

    suspend fun quoteCustomerAdditionalWorkRequest(
        itemId: String,
        request: QuoteAdditionalWorkRequest,
    ): ApiResult<AdditionalWorkItemResponse> =
        postMarketplace("/agent/additional-work/$itemId/quote", request)

    suspend fun getCustomerBookingAdditionalWork(
        bookingId: String,
    ): ApiResult<CustomerAdditionalWorkListResponse> =
        getMarketplace("/customer/bookings/$bookingId/additional-work")

    suspend fun createCustomerAdditionalWorkRequest(
        bookingId: String,
        request: CreateCustomerAdditionalWorkRequest,
    ): ApiResult<AdditionalWorkItemResponse> =
        postMarketplace("/customer/bookings/$bookingId/additional-work", request)

    suspend fun decideAdditionalWorkProposal(
        itemId: String,
        decision: String,
        note: String? = null,
    ): ApiResult<AdditionalWorkItemResponse> =
        postMarketplace(
            "/customer/additional-work/$itemId/decision",
            DecideAdditionalWorkRequest(decision = decision, note = note),
        )

    suspend fun createAdditionalWorkPaymentOrder(itemId: String): ApiResult<RazorpayOrderResponse> =
        postMarketplace("/customer/additional-work/$itemId/payment", emptyMap<String, String>())

    suspend fun verifyAdditionalWorkPayment(
        itemId: String,
        orderId: String,
        paymentId: String,
        signature: String,
    ): ApiResult<VerifyAdditionalWorkPaymentResponse> =
        postMarketplace(
            "/customer/additional-work/$itemId/payment/verify",
            VerifyRazorpayPaymentRequest(
                razorpay_order_id = orderId,
                razorpay_payment_id = paymentId,
                razorpay_signature = signature,
            ),
        )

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

    suspend fun getReview(bookingId: String): ApiResult<ReviewResponse> =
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

    suspend fun fetchMediaBytes(url: String): ByteArray? = runCatching {
        val response = client.get(url)
        if (response.status.value in 200..299) response.body<ByteArray>() else null
    }.getOrNull()

    private suspend inline fun <reified Res> get(path: String): ApiResult<Res> {
        return getFrom(config.apiBaseUrl, path)
    }

    private suspend inline fun <reified Res> getMarketplace(
        path: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResult<Res> {
        return getFrom(config.marketplaceBaseUrl ?: config.apiBaseUrl, path, extraHeaders = extraHeaders)
    }

    private suspend inline fun <reified Res> getFrom(
        baseUrl: String,
        path: String,
        allowAuthRecovery: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResult<Res> {
        var result = getFromOnce<Res>(baseUrl, path, extraHeaders)
        if (result is ApiResult.Error && result.code in setOf("NETWORK_ERROR", "HTTP_502", "HTTP_503", "HTTP_504")) {
            delay(350)
            result = getFromOnce<Res>(baseUrl, path, extraHeaders)
        }
        if (!allowAuthRecovery || result !is ApiResult.Error || result.code !in setOf("HTTP_401", "UNAUTHORIZED", "SESSION_REVOKED")) return result
        return when (refreshSession()) {
            is ApiResult.Success -> getFromOnce(baseUrl, path, extraHeaders)
            is ApiResult.Error -> ApiResult.Error("SESSION_EXPIRED", "Your session has expired. Please sign in again.")
        }
    }

    private suspend inline fun <reified Res> getFromOnce(
        baseUrl: String,
        path: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResult<Res> {
        return try {
            val token = tokenStorage.getToken()
            val response = client.get("$baseUrl$path") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                extraHeaders.forEach { (k, v) -> header(k, v) }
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

    private suspend inline fun <reified Req, reified Res> patchMarketplace(
        path: String,
        body: Req,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResult<Res> {
        return sendTo(HttpMethod.Patch, config.marketplaceBaseUrl ?: config.apiBaseUrl, path, body, extraHeaders = extraHeaders)
    }

    private suspend inline fun <reified Req, reified Res> postMarketplace(
        path: String,
        body: Req,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResult<Res> {
        return postTo(config.marketplaceBaseUrl ?: config.apiBaseUrl, path, body, extraHeaders = extraHeaders)
    }

    private suspend inline fun <reified Res> deleteMarketplace(path: String, allowAuthRecovery: Boolean = true): ApiResult<Res> {
        val result = deleteMarketplaceOnce<Res>(path)
        if (!allowAuthRecovery || result !is ApiResult.Error || result.code !in setOf("HTTP_401", "UNAUTHORIZED", "SESSION_REVOKED")) return result
        return when (refreshSession()) {
            is ApiResult.Success -> deleteMarketplaceOnce(path)
            is ApiResult.Error -> ApiResult.Error("SESSION_EXPIRED", "Your session has expired. Please sign in again.")
        }
    }

    private suspend inline fun <reified Res> deleteMarketplaceOnce(path: String): ApiResult<Res> {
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

    private suspend inline fun <reified Req, reified Res> sendTo(
        httpMethod: HttpMethod,
        baseUrl: String,
        path: String,
        body: Req,
        overrideToken: String? = null,
        allowAuthRecovery: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResult<Res> {
        val first = sendOnce<Req, Res>(httpMethod, baseUrl, path, body, overrideToken, extraHeaders)
        if (!allowAuthRecovery || overrideToken != null || first !is ApiResult.Error || first.code !in setOf("HTTP_401", "UNAUTHORIZED", "SESSION_REVOKED")) {
            return first
        }
        return when (refreshSession()) {
            is ApiResult.Success -> sendOnce(httpMethod, baseUrl, path, body, null, extraHeaders)
            is ApiResult.Error -> ApiResult.Error("SESSION_EXPIRED", "Your session has expired. Please sign in again.")
        }
    }

    private suspend inline fun <reified Req, reified Res> sendOnce(
        httpMethod: HttpMethod,
        baseUrl: String,
        path: String,
        body: Req,
        overrideToken: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResult<Res> {
        return try {
            val token = overrideToken ?: tokenStorage.getToken()
            val response = client.request("$baseUrl$path") {
                method = httpMethod
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                extraHeaders.forEach { (k, v) -> header(k, v) }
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

    private suspend inline fun <reified Req, reified Res> postTo(
        baseUrl: String,
        path: String,
        body: Req,
        overrideToken: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResult<Res> = sendTo(HttpMethod.Post, baseUrl, path, body, overrideToken, allowAuthRecovery = overrideToken == null, extraHeaders = extraHeaders)

    suspend fun verifyOtp(
        idToken: String,
        role: String = "CUSTOMER",
        termsAccepted: Boolean = false,
        termsVersion: String = "2027-01-01",
        marketingConsent: Boolean = false,
    ): ApiResult<AuthResponse> {
        val payload = buildMap {
            put("idToken", idToken)
            put("role", role)
            if (termsAccepted) {
                put("termsAccepted", "true")
                put("termsVersion", termsVersion)
                put("marketingConsent", marketingConsent.toString())
            }
        }
        val result = postAuth<Map<String, String>, AuthResponse>(
            "/otp",
            payload,
        )
        if (result is ApiResult.Success && result.data.user != null && result.data.token.isNotBlank()) {
            tokenStorage.saveSession(result.data.token, result.data.user, result.data.refreshToken)
        }
        return result
    }

    suspend fun checkAgentMobileRegistered(phone: String): ApiResult<AgentMobileCheckResponse> =
        postAuth("/agent/mobile/check-registered", mapOf("phone" to phone))

    suspend fun verifyAgentFirebaseMobile(
        request: AgentMobileVerifyRequest,
    ): ApiResult<AgentVerificationStatusResponse> {
        val result = postAuth<AgentMobileVerifyRequest, AgentVerificationStatusResponse>(
            "/agent/mobile/verify-firebase",
            request,
        )
        if (result is ApiResult.Success && !result.data.token.isNullOrBlank() && result.data.user != null) {
            tokenStorage.saveSession(result.data.token, result.data.user, result.data.refreshToken)
        }
        return result
    }

    suspend fun agentPasswordLogin(
        phone: String,
        password: String,
    ): ApiResult<AgentVerificationStatusResponse> {
        val result = postAuth<AgentPasswordLoginRequest, AgentVerificationStatusResponse>(
            "/agent/auth/password-login",
            AgentPasswordLoginRequest(phone = phone, password = password),
        )
        if (result is ApiResult.Success && !result.data.token.isNullOrBlank() && result.data.user != null) {
            tokenStorage.saveSession(result.data.token, result.data.user, result.data.refreshToken)
        }
        return result
    }

    suspend fun resetAgentForgotPassword(
        request: AgentForgotPasswordResetRequest,
    ): ApiResult<AgentVerificationStatusResponse> {
        val result = postAuth<AgentForgotPasswordResetRequest, AgentVerificationStatusResponse>(
            "/agent/auth/forgot-password/reset",
            request,
        )
        if (result is ApiResult.Success && !result.data.token.isNullOrBlank() && result.data.user != null) {
            tokenStorage.saveSession(result.data.token, result.data.user, result.data.refreshToken)
        }
        return result
    }

    suspend fun getAgentVerificationStatus(): ApiResult<AgentVerificationStatusResponse> =
        getFrom(config.apiBaseUrl, "/agent/verification-status")

    suspend fun getAgentOnboardingStatus(): ApiResult<AgentOnboardingStateDto> =
        getMarketplace("/agent/onboarding/status")

    suspend fun getAgentLegalDocuments(): ApiResult<AgentLegalDocumentsResponse> =
        getMarketplace("/agent/legal/documents")

    suspend fun acceptAgentLegal(request: AcceptAgentLegalRequest): ApiResult<AcceptAgentLegalResponse> =
        postMarketplace("/agent/legal/acceptance", request)

    suspend fun getAgentOnboardingProfile(): ApiResult<AgentProfileOnboardingResponse> =
        getMarketplace("/agent/profile")

    suspend fun updateAgentOnboardingProfile(
        request: UpdateAgentProfileRequest,
    ): ApiResult<AgentProfileOnboardingResponse> =
        patchMarketplace("/agent/profile", request)

    suspend fun requestAgentProfilePhotoUploadUrl(
        fileName: String,
        mimeType: String,
        sizeBytes: Int,
    ): ApiResult<SignedUploadUrlResponse> =
        postMarketplace(
            "/agent/profile/photo-upload-url",
            SignedPhotoUploadRequest(fileName = fileName, mimeType = mimeType, sizeBytes = sizeBytes),
        )

    suspend fun requestAgentVerificationDocUploadUrl(
        fileName: String,
        mimeType: String,
        sizeBytes: Int,
    ): ApiResult<SignedUploadUrlResponse> =
        postMarketplace(
            "/agent/profile/verification-doc-upload-url",
            SignedPhotoUploadRequest(fileName = fileName, mimeType = mimeType, sizeBytes = sizeBytes),
        )

    suspend fun requestAgentBioAudioUploadUrl(
        fileName: String,
        mimeType: String,
        sizeBytes: Int,
    ): ApiResult<SignedUploadUrlResponse> =
        postMarketplace(
            "/agent/profile/bio-audio-upload-url",
            SignedPhotoUploadRequest(fileName = fileName, mimeType = mimeType, sizeBytes = sizeBytes),
        )

    suspend fun getAgentServicesConfig(): ApiResult<AgentServicesConfigResponse> =
        getMarketplace("/agent/services")

    suspend fun saveAgentServicesConfig(
        request: SaveAgentServicesRequest,
    ): ApiResult<AgentServicesConfigResponse> =
        putMarketplace("/agent/services", request)

    suspend fun updateAgentWeeklySchedule(
        days: List<UpdateWeeklyHourItemRequest>,
    ): ApiResult<AgentScheduleResponse> =
        putMarketplace("/agent/schedule/weekly", UpdateWeeklyScheduleRequest(days))

    suspend fun addScheduleBreak(
        dayOfWeek: Int,
        startTime: String,
        endTime: String,
    ): ApiResult<AgentScheduleResponse> =
        postMarketplace(
            "/agent/schedule/breaks",
            mapOf("dayOfWeek" to dayOfWeek.toString(), "startTime" to startTime, "endTime" to endTime),
        )

    suspend fun createAgentTimeOffSchedule(
        request: CreateTimeOffRequest,
    ): ApiResult<AgentScheduleResponse> =
        postMarketplace("/agent/schedule/time-off", request)

    suspend fun deleteAgentTimeOff(
        timeOffId: String,
    ): ApiResult<AgentScheduleResponse> =
        deleteMarketplace("/agent/schedule/time-off/$timeOffId")

    suspend fun registerDeviceToken(token: String, platform: String): ApiResult<Map<String, Boolean>> {
        return postMarketplace(
            "/device-tokens",
            mapOf("token" to token, "platform" to platform),
        )
    }

    suspend fun authorizeBookingRealtime(bookingId: String): ApiResult<Map<String, String>> =
        postMarketplace("/realtime/auth", mapOf("bookingId" to bookingId))

    suspend fun authorizeAgentRealtime(): ApiResult<Map<String, String>> =
        postMarketplace("/realtime/auth", emptyMap<String, String>())

    suspend fun getRealtimeConfig(): ApiResult<RealtimeConfigResponse> =
        getMarketplace("/realtime/config")

    // Feature 1 & 2 — Agent Work Type State & Change Requests
    suspend fun getAgentWorkType(): ApiResult<AgentWorkTypeStateDto> =
        getMarketplace("/agent/work-type")

    suspend fun requestAgentWorkTypeChange(
        requestedWorkType: String,
        reason: String? = null,
    ): ApiResult<AgentWorkTypeSubmitResponse> =
        postMarketplace(
            "/agent/work-type/change-requests",
            AgentWorkTypeChangeRequestBody(requestedWorkType = requestedWorkType, reason = reason),
        )

    suspend fun cancelAgentWorkTypeRequest(
        requestId: String,
    ): ApiResult<AgentWorkTypeSubmitResponse> =
        postMarketplace("/agent/work-type/change-requests/$requestId/cancel", emptyMap<String, String>())

    // Feature 3 — Customer Choose Best Agent (authoritative rating-sorted online query)
    suspend fun chooseBestAgents(
        categoryId: String? = null,
        serviceId: String? = null,
        addressId: String? = null,
        lat: Double? = null,
        lng: Double? = null,
        scheduledAt: String? = null,
        durationMins: Int? = null,
    ): ApiResult<ChooseBestAgentsResponse> {
        val params = buildList {
            if (!categoryId.isNullOrBlank()) add("categoryId=${categoryId.encodeURLParameter()}")
            if (!serviceId.isNullOrBlank()) add("serviceId=${serviceId.encodeURLParameter()}")
            if (!addressId.isNullOrBlank()) add("addressId=${addressId.encodeURLParameter()}")
            if (lat != null) add("lat=$lat")
            if (lng != null) add("lng=$lng")
            if (!scheduledAt.isNullOrBlank()) add("scheduledAt=${scheduledAt.encodeURLParameter()}")
            if (durationMins != null) add("durationMins=$durationMins")
        }
        val qs = if (params.isEmpty()) "" else "?${params.joinToString("&")}"
        return getMarketplace("/customer/choose-best-agents$qs")
    }

    // Feature 4 — Agent Customer Reviews (read-only)
    suspend fun getAgentReviews(
        page: Int = 1,
        limit: Int = 25,
    ): ApiResult<AgentReviewsResponse> =
        getMarketplace("/agent/reviews?page=$page&limit=$limit")

    // Global Shopping Bucket (Blinkit/Flipkart style)
    suspend fun getCustomerBucket(guestBucketId: String? = null): ApiResult<BucketStateDto> {
        val headers = if (!guestBucketId.isNullOrBlank()) mapOf("X-Guest-Bucket-Id" to guestBucketId) else emptyMap()
        return getMarketplace("/customer/bucket", extraHeaders = headers)
    }

    suspend fun addToCustomerBucket(
        request: AddBucketItemRequest,
        guestBucketId: String? = null,
    ): ApiResult<BucketStateDto> {
        val headers = if (!guestBucketId.isNullOrBlank()) mapOf("X-Guest-Bucket-Id" to guestBucketId) else emptyMap()
        return postMarketplace("/customer/bucket", request, extraHeaders = headers)
    }

    suspend fun updateBucketItemQuantity(
        itemId: String,
        quantity: Int,
        guestBucketId: String? = null,
    ): ApiResult<BucketStateDto> {
        val headers = if (!guestBucketId.isNullOrBlank()) mapOf("X-Guest-Bucket-Id" to guestBucketId) else emptyMap()
        return patchMarketplace("/customer/bucket/$itemId", UpdateBucketItemRequest(quantity), extraHeaders = headers)
    }

    suspend fun removeBucketItem(itemId: String, guestBucketId: String? = null): ApiResult<BucketStateDto> {
        val urlBase = config.marketplaceBaseUrl ?: config.apiBaseUrl
        return try {
            val token = tokenStorage.getToken()
            val response = client.delete("$urlBase/customer/bucket/$itemId") {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                if (!guestBucketId.isNullOrBlank()) header("X-Guest-Bucket-Id", guestBucketId)
            }
            val envelope = response.body<ApiEnvelope<BucketStateDto>>()
            if (envelope.ok && envelope.data != null) ApiResult.Success(envelope.data)
            else ApiResult.Error(envelope.error?.code ?: "HTTP_${response.status.value}", envelope.error?.message ?: "Failed to remove item.")
        } catch (e: Exception) {
            ApiResult.Error("NETWORK_ERROR", e.message ?: "Network error.")
        }
    }

    suspend fun clearCustomerBucket(guestBucketId: String? = null): ApiResult<BucketStateDto> {
        val urlBase = config.marketplaceBaseUrl ?: config.apiBaseUrl
        return try {
            val token = tokenStorage.getToken()
            val response = client.delete("$urlBase/customer/bucket") {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                if (!guestBucketId.isNullOrBlank()) header("X-Guest-Bucket-Id", guestBucketId)
            }
            val envelope = response.body<ApiEnvelope<BucketStateDto>>()
            if (envelope.ok && envelope.data != null) ApiResult.Success(envelope.data)
            else ApiResult.Error(envelope.error?.code ?: "HTTP_${response.status.value}", envelope.error?.message ?: "Failed to clear bucket.")
        } catch (e: Exception) {
            ApiResult.Error("NETWORK_ERROR", e.message ?: "Network error.")
        }
    }

    suspend fun createBucketCheckout(
        addressId: String,
        scheduledAt: String,
        durationMins: Int = 60,
        agentId: String? = null,
        notes: String? = null,
        idempotencyKey: String = "bkt_${kotlin.random.Random.nextLong(100_000_000L, 999_999_999L)}",
        guestBucketId: String? = null,
    ): ApiResult<BucketCheckoutResponse> {
        val headers = buildMap {
            put("Idempotency-Key", idempotencyKey)
            if (!guestBucketId.isNullOrBlank()) put("X-Guest-Bucket-Id", guestBucketId)
        }
        return postMarketplace(
            "/customer/bucket/checkout",
            BucketCheckoutRequest(
                addressId = addressId,
                scheduledAt = scheduledAt,
                durationMins = durationMins,
                agentId = agentId,
                notes = notes,
                idempotencyKey = idempotencyKey,
            ),
            extraHeaders = headers,
        )
    }

    suspend fun verifyBucketCheckout(
        bookingIds: List<String>,
        orderId: String,
        paymentId: String,
        signature: String,
        guestBucketId: String? = null,
    ): ApiResult<BucketCheckoutVerifyResponse> {
        val headers = if (!guestBucketId.isNullOrBlank()) mapOf("X-Guest-Bucket-Id" to guestBucketId) else emptyMap()
        return postMarketplace(
            "/customer/bucket/checkout/verify",
            BucketCheckoutVerifyRequest(bookingIds, orderId, paymentId, signature),
            extraHeaders = headers,
        )
    }

    suspend fun getBookingCustomerReview(
        bookingId: String,
    ): ApiResult<AgentBookingReviewResponse> =
        getMarketplace("/agent/bookings/$bookingId/review")

    fun observeRealtime(channel: String): Flow<Unit> = flow {
        val config = getRealtimeConfig()
        if (config !is ApiResult.Success) throw IllegalStateException("Realtime configuration unavailable")
        val wsBase = config.data.url.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        val wsUrl = "$wsBase/realtime/v1/websocket?apikey=${config.data.anonKey}&vsn=1.0.0"
        val wireTopic = if (channel.startsWith("realtime:")) channel else "realtime:$channel"
        client.webSocket(urlString = wsUrl) {
            coroutineScope {
                val heartbeat = launch {
                    while (true) {
                        delay(25_000)
                        send(Frame.Text("{\"topic\":\"phoenix\",\"event\":\"heartbeat\",\"payload\":{},\"ref\":\"hb\"}"))
                    }
                }
                try {
                    send(
                        Frame.Text(
                            "{\"topic\":\"$wireTopic\",\"event\":\"phx_join\",\"payload\":{\"config\":{\"broadcast\":{\"self\":true}},\"access_token\":\"${config.data.realtimeToken}\"},\"ref\":\"1\"}"
                        )
                    )
                    var joined = false
                    withTimeout(240_000) {
                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                val text = frame.readText()
                                if (text.contains("\"event\":\"phx_reply\"") && text.contains("\"status\":\"ok\"")) joined = true
                                if (text.contains("phx_error") || (text.contains("phx_reply") && text.contains("\"status\":\"error\""))) {
                                    throw IllegalStateException("Realtime channel rejected")
                                }
                                if (
                                    text.contains("broadcast") ||
                                    text.contains("chat.message") ||
                                    text.contains("booking.status_changed") ||
                                    text.contains("booking.offer_created") ||
                                    text.contains("booking.offer_superseded") ||
                                    text.contains("booking.cancelled")
                                ) {
                                    emit(Unit)
                                }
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
