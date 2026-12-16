package com.bookamigo.shared.model

import kotlinx.serialization.Serializable

@Serializable
enum class UserRole {
    CUSTOMER,
    AGENT,
}

@Serializable
data class ApiErrorDetail(
    val code: String,
    val message: String,
)

@Serializable
data class ApiEnvelope<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: ApiErrorDetail? = null,
)

@Serializable
data class AuthUser(
    val id: String,
    val email: String? = null,
    val name: String? = null,
    val role: UserRole,
    val agentStatus: String? = null,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val name: String,
    val role: UserRole = UserRole.CUSTOMER,
)

@Serializable
data class AuthResponse(
    val token: String,
    val user: AuthUser,
    val refreshToken: String? = null,
)

@Serializable
data class RoleSwitchRequest(
    val role: UserRole,
)

@Serializable
data class RoleSwitchResponse(
    val token: String,
    val role: UserRole,
)

@Serializable
data class ServiceCategoryDto(
    val id: String,
    val name: String,
    val slug: String,
    val icon: String? = null,
    val group: String? = null,
)

@Serializable
data class CategoriesResponse(
    val categories: List<ServiceCategoryDto> = emptyList(),
)

@Serializable
data class ServiceDto(
    val id: String,
    val name: String,
    val slug: String,
    val basePrice: Int,
)

@Serializable
data class ServicesResponse(
    val services: List<ServiceDto> = emptyList(),
)

@Serializable
data class AvailableSlotDto(
    val startIso: String,
    val endIso: String,
)

@Serializable
data class QuotationDto(
    val hourlyRate: Int = 0,
    val totalAmount: Int = 0,
)

@Serializable
data class AvailabilityResponse(
    val date: String = "",
    val timezone: String = "Asia/Kolkata",
    val durationMins: Int = 60,
    val slots: List<AvailableSlotDto> = emptyList(),
    val quotation: QuotationDto? = null,
)

@Serializable
data class FavoriteAgentDto(val id: String, val name: String? = null, val bio: String? = null, val experienceYears: Int? = null, val verificationStatus: String? = null)

@Serializable
data class FavoriteDto(val id: String, val agentId: String, val createdAt: String? = null, val agent: FavoriteAgentDto? = null)

@Serializable
data class FavoritesResponse(val favorites: List<FavoriteDto> = emptyList())

@Serializable
data class BookingSummaryDto(
    val id: String,
    val status: String,
    val totalAmount: Int,
    val scheduledAt: String,
    val agentId: String? = null,
    val serviceId: String? = null,
)

@Serializable
data class BookingsResponse(
    val bookings: List<BookingSummaryDto> = emptyList(),
)

@Serializable
data class PaymentStatusDto(
    val id: String? = null,
    val status: String? = null,
    val amount: Int = 0,
    val createdAt: String? = null,
)

@Serializable
data class PaymentStatusResponse(
    val payment: PaymentStatusDto? = null,
    val retryable: Boolean = false,
    val providerConfigured: Boolean = false,
)

@Serializable
data class BookingLocationDto(
    val latitude: Double,
    val longitude: Double,
    val recordedAt: String,
)

@Serializable
data class BookingLocationResponse(
    val location: BookingLocationDto? = null,
    val lastUpdated: String? = null,
    val available: Boolean = false,
    val active: Boolean = false,
)

@Serializable
data class PublishLocationRequest(
    val latitude: Double,
    val longitude: Double,
    val recordedAt: String,
)

@Serializable
data class JobsResponse(
    val jobs: List<BookingSummaryDto> = emptyList(),
)

@Serializable
data class PayoutTotalsDto(
    val totalPaise: Int = 0,
    val paidPaise: Int = 0,
    val pendingPaise: Int = 0,
)

@Serializable
data class PayoutDto(
    val id: String,
    val amount: Int = 0,
    val status: String = "PENDING",
    val reference: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class PayoutDetailResponse(
    val payout: PayoutDto? = null,
)

@Serializable
data class PaginationDto(
    val page: Int = 1,
    val limit: Int = 10,
    val total: Int = 0,
)

@Serializable
data class EarningsResponse(
    val totals: PayoutTotalsDto = PayoutTotalsDto(),
    val payouts: List<PayoutDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto(),
)

@Serializable
data class ScheduleBreakDto(
    val id: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
)

@Serializable
data class WeeklyHourDto(
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val isClosed: Boolean = false,
)

@Serializable
data class AgentScheduleDto(
    val id: String,
    val weeklyHours: List<WeeklyHourDto> = emptyList(),
    val breaks: List<ScheduleBreakDto> = emptyList(),
)

@Serializable
data class AgentScheduleResponse(
    val schedule: AgentScheduleDto? = null,
)

@Serializable
data class CopyScheduleRequest(
    val sourceDay: Int,
    val targetDays: List<Int>,
)

@Serializable
data class AddressDto(
    val id: String,
    val label: String,
    val line1: String,
    val city: String,
    val pincode: String,
)

@Serializable
data class AddressesResponse(
    val addresses: List<AddressDto> = emptyList(),
)

@Serializable
data class CreateAddressRequest(
    val label: String,
    val line1: String,
    val city: String,
    val pincode: String,
)

@Serializable
data class CreateAddressResponse(
    val address: AddressDto,
)

@Serializable
data class CreateBookingRequest(
    val serviceId: String,
    val addressId: String,
    val scheduledAt: String,
    val durationMins: Int = 60,
)

@Serializable
data class CreateBookingResponse(
    val booking: BookingSummaryDto,
)

@Serializable
data class JobStatusRequest(
    val status: String,
)

@Serializable
data class JobActionResponse(
    val job: BookingSummaryDto? = null,
    val booking: BookingSummaryDto? = null,
)

@Serializable
data class WalletResponse(
    val balancePaise: Int = 0,
)

@Serializable
data class ChatMessageDto(
    val id: String,
    val senderId: String,
    val body: String,
    val createdAt: String,
)

@Serializable
data class MessagesResponse(
    val messages: List<ChatMessageDto> = emptyList(),
)

@Serializable
data class RealtimeConfigResponse(
    val url: String,
    val anonKey: String,
    val realtimeToken: String,
)

@Serializable
data class SendMessageRequest(
    val body: String,
)

@Serializable
data class NotificationDto(
    val id: String,
    val title: String,
    val body: String,
    val isRead: Boolean = false,
)

@Serializable
data class NotificationsResponse(
    val notifications: List<NotificationDto> = emptyList(),
)

@Serializable
data class NotificationPreferencesDto(
    val bookingUpdates: Boolean = true,
    val chatMessages: Boolean = true,
    val marketing: Boolean = false,
)

@Serializable
data class NotificationPreferencesResponse(
    val preferences: NotificationPreferencesDto = NotificationPreferencesDto(),
)

@Serializable
data class SupportTicketDto(
    val id: String,
    val subject: String,
    val message: String,
    val status: String = "OPEN",
    val bookingId: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class SupportTicketsResponse(val tickets: List<SupportTicketDto> = emptyList())

@Serializable
data class SupportTicketResponse(val ticket: SupportTicketDto)
