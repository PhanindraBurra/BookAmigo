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
    val phone: String? = null,
    val name: String? = null,
    val role: UserRole,
    val agentStatus: String? = null,
)

@Serializable
data class LoginRequest(
    val email: String,
    val identifier: String? = null,
    val password: String,
    val role: UserRole? = null,
)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val name: String,
    val phone: String? = null,
    val firebaseIdToken: String? = null,
    val role: UserRole = UserRole.CUSTOMER,
    val termsAccepted: Boolean = true,
    val termsVersion: String = "2027-01-01",
    val marketingConsent: Boolean = false,
)

@Serializable
data class RegisterCheckResponse(
    val available: Boolean = false,
    val normalizedPhone: String? = null,
)

@Serializable
data class AuthResponse(
    val token: String = "",
    val user: AuthUser? = null,
    val refreshToken: String? = null,
    val requiresTermsConsent: Boolean = false,
    val pendingApproval: Boolean = false,
    val phone: String? = null,
    val message: String? = null,
)

@Serializable
data class UserMeResponse(
    val user: AuthUser,
)

@Serializable
data class UpdateProfileResponse(
    val updated: Boolean = false,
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
    val slug: String = "",
    val basePrice: Int,
    val description: String? = null,
    val categoryId: String? = null,
    val cluster: String? = null,
    val pricingMode: String = "FIXED",
    val isPricePending: Boolean = false,
)

@Serializable
data class ServicesResponse(
    val services: List<ServiceDto> = emptyList(),
)

@Serializable
data class AvailableSlotDto(
    val startIso: String,
    val endIso: String,
    val available: Boolean = true,
    val availableAgentsCount: Int = 1,
    val unavailableReason: String? = null,
)

@Serializable
data class QuotationDto(
    val hourlyRate: Int = 0,
    val serviceAmount: Int = 0,
    val platformFeeRate: Double = 0.15,
    val platformFeeAmount: Int = 0,
    val totalAmount: Int = 0,
)

@Serializable
data class AvailabilityResponse(
    val date: String = "",
    val timezone: String = "Asia/Kolkata",
    val durationMins: Int = 60,
    val leadTimeMins: Int = 60,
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
    val id: String = "",
    val status: String = "",
    val totalAmount: Int = 0,
    val scheduledAt: String = "",
    val agentId: String? = null,
    val serviceId: String? = null,
    val addressId: String? = null,
    val durationMins: Int? = null,
    val notes: String? = null,
    val createdAt: String? = null,
    val service: ServiceDto? = null,
    val agent: BookingAgentSummaryDto? = null,
    val address: AddressDto? = null,
    val payments: List<PaymentStatusDto> = emptyList(),
    val review: ReviewDto? = null,
)

@Serializable
data class BookingAgentSummaryDto(
    val id: String,
    val name: String? = null,
    val bio: String? = null,
    val experienceYears: Int? = null,
)

@Serializable
data class BookingStatusEventDto(
    val id: String,
    val status: String,
    val note: String? = null,
    val createdAt: String? = null,
    val actorId: String? = null,
)

@Serializable
data class ReviewDto(
    val id: String? = null,
    val bookingId: String? = null,
    val userId: String? = null,
    val agentId: String? = null,
    val rating: Int = 0,
    val comment: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class ReviewResponse(
    val review: ReviewDto? = null,
)

@Serializable
data class ProviderDto(
    val id: String,
    val userId: String? = null,
    val name: String? = null,
    val bio: String? = null,
    val experienceYears: Int? = null,
    val verificationStatus: String? = null,
    val rating: Double? = null,
    val reviewCount: Int = 0,
)

@Serializable
data class ProvidersResponse(
    val providers: List<ProviderDto> = emptyList(),
)

@Serializable
data class CouponValidationResponse(
    val valid: Boolean = false,
    val code: String? = null,
    val discountPaise: Int = 0,
    val finalAmountPaise: Int = 0,
)

@Serializable
data class FavoriteToggleResponse(
    val saved: Boolean = false,
    val favorite: Boolean = false,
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
    val currency: String = "INR",
    val provider: String? = null,
    val providerOrderId: String? = null,
    val providerPaymentId: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class PaymentStatusResponse(
    val payment: PaymentStatusDto? = null,
    val retryable: Boolean = false,
    val providerConfigured: Boolean = false,
)

@Serializable
data class EscrowSplitDto(
    val id: String? = null,
    val status: String = "NOT_PAID",
    val totalPaidPaise: Int = 0,
    val serviceFeePaise: Int = 0,
    val platformFeePaise: Int = 0,
    val currency: String = "INR",
    val paymentMethod: String = "RAZORPAY_ONLINE",
    val heldAt: String? = null,
    val splitAt: String? = null,
    val refundedAt: String? = null,
    val adminWalletNote: String? = null,
)

@Serializable
data class ExtraWorkReportDto(
    val id: String = "",
    val bookingId: String = "",
    val workDescription: String = "",
    val extraPaidPaise: Int = 0,
    val status: String = "PENDING_ADMIN_REVIEW",
    val adminNote: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class ExtraWorkReportResponse(
    val report: ExtraWorkReportDto? = null,
)

@Serializable
data class BookingDetailResponse(
    val booking: BookingSummaryDto,
    val statusHistory: List<BookingStatusEventDto> = emptyList(),
    val payment: PaymentStatusDto? = null,
    val review: ReviewDto? = null,
    val location: BookingLocationDto? = null,
    val escrow: EscrowSplitDto? = null,
    val extraWorkReport: ExtraWorkReportDto? = null,
)

@Serializable
data class RazorpayOrderResponse(
    val alreadyPaid: Boolean = false,
    val keyId: String = "",
    val orderId: String = "",
    val amount: Int = 0,
    val currency: String = "INR",
    val bookingId: String = "",
    val additionalWorkId: String? = null,
    val payment: PaymentStatusDto? = null,
)

@Serializable
data class VerifyRazorpayPaymentRequest(
    val razorpay_order_id: String,
    val razorpay_payment_id: String,
    val razorpay_signature: String,
)

@Serializable
data class VerifyAdditionalWorkPaymentResponse(
    val verified: Boolean = false,
    val paymentStatus: String = "PAID",
    val paymentId: String? = null,
)

@Serializable
data class VerifyRazorpayPaymentResponse(
    val verified: Boolean = false,
    val bookingStatus: String? = null,
    val payment: PaymentStatusDto? = null,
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
    val method: String? = null,
    val maskedDestination: String? = null,
    val failureReason: String? = null,
    val initiatedAt: String? = null,
    val completedAt: String? = null,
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
data class AgentEarningsSummaryDto(
    val totalEarningsPaise: Int = 0,
    val todayEarningsPaise: Int = 0,
    val weekEarningsPaise: Int = 0,
    val monthEarningsPaise: Int = 0,
    val periodEarningsPaise: Int = 0,
    val periodCompletedJobsCount: Int = 0,
    val completedJobsCount: Int = 0,
    val pendingReviewPaise: Int = 0,
    val processingPayoutPaise: Int = 0,
    val paidOutPaise: Int = 0,
    val currency: String = "INR",
    val commissionConfigured: Boolean = false,
    val settlementMode: String = "MANAGER_REVIEW_TENURE_BANK",
    val policyNote: String = "Your manager is reviewing your work and payment will be distributed to your bank account within your payout tenure.",
)

@Serializable
data class EarningsFilterDto(
    val period: String = "ALL",
    val label: String = "All Time",
    val startIso: String? = null,
    val endExclusiveIso: String? = null,
)

@Serializable
data class AgentEarningTransactionDto(
    val id: String,
    val bookingId: String? = null,
    val additionalWorkId: String? = null,
    val entryType: String = "BOOKING_EARNING",
    val referenceCode: String = "",
    val serviceName: String = "Home Service",
    val customerDisplayName: String = "Customer",
    val grossAmountPaise: Int = 0,
    val platformFeePaise: Int? = null,
    val netEarningPaise: Int = 0,
    val currency: String = "INR",
    val status: String = "PENDING_REVIEW",
    val note: String? = null,
    val earnedAt: String = "",
)

@Serializable
data class AgentPayoutDetailsInfoDto(
    val configured: Boolean = false,
    val type: String? = null,
    val maskedDisplay: String? = null,
    val verificationStatus: String = "UNCONFIGURED",
    val providerNote: String? = null,
)

@Serializable
data class UpdatePayoutMethodBankRequest(
    val type: String = "BANK",
    val accountHolderName: String,
    val bankName: String,
    val accountNumber: String,
    val ifsc: String,
)

@Serializable
data class PayoutMethodMutationResponse(
    val updated: Boolean = false,
    val payoutMethod: String? = null,
    val type: String? = null,
    val verificationStatus: String = "PENDING_VERIFICATION",
    val providerNote: String? = null,
)

@Serializable
data class EarningsResponse(
    val summary: AgentEarningsSummaryDto = AgentEarningsSummaryDto(),
    val filter: EarningsFilterDto = EarningsFilterDto(),
    val totals: PayoutTotalsDto = PayoutTotalsDto(),
    val transactions: List<AgentEarningTransactionDto> = emptyList(),
    val payouts: List<PayoutDto> = emptyList(),
    val payoutDetails: AgentPayoutDetailsInfoDto = AgentPayoutDetailsInfoDto(),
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
data class AgentTimeOffDto(
    val id: String,
    val startAt: String,
    val endAt: String,
    val reason: String? = null,
    val kind: String = "TIME_OFF",
)

@Serializable
data class UpdateWeeklyHourItemRequest(
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val isClosed: Boolean = false,
)

@Serializable
data class UpdateWeeklyScheduleRequest(
    val days: List<UpdateWeeklyHourItemRequest>,
)

@Serializable
data class CreateTimeOffRequest(
    val kind: String = "TIME_OFF",
    val startDate: String? = null,
    val endDate: String? = null,
    val startAt: String? = null,
    val endAt: String? = null,
    val reason: String? = null,
)

@Serializable
data class AgentScheduleDto(
    val id: String,
    val timezone: String = "Asia/Kolkata",
    val isOnline: Boolean = false,
    val availabilityUpdatedAt: String? = null,
    val verificationStatus: String = "PENDING",
    val weeklyHours: List<WeeklyHourDto> = emptyList(),
    val breaks: List<ScheduleBreakDto> = emptyList(),
    val timeOffs: List<AgentTimeOffDto> = emptyList(),
    val upcomingBookingsCount: Int = 0,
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
    val landmark: String? = null,
    val city: String,
    val pincode: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val isDefault: Boolean = false,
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
    val landmark: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val isDefault: Boolean = false,
)

@Serializable
data class CreateAddressResponse(
    val address: AddressDto,
)

@Serializable
data class PlaceSuggestionDto(
    val placeId: String,
    val title: String,
    val subtitle: String = "",
    val fullAddress: String = "",
    val line1: String = "",
    val landmark: String = "",
    val city: String = "",
    val pincode: String = "",
    val lat: Double,
    val lng: Double,
)

@Serializable
data class PlaceSearchResponse(
    val suggestions: List<PlaceSuggestionDto> = emptyList(),
)

@Serializable
data class BookingServiceSpec(
    val quantity: Int = 1,
    val houseSizeBhk: Int? = null,
    val extraUnits: Int = 0,
    val switchCount: Int = 0,
    val socketCount: Int = 0,
    val boardCount: Int = 1,
    val switchVariant: String = "NORMAL",
    val summaryNote: String? = null,
)

@Serializable
data class CreateBookingRequest(
    val serviceId: String,
    val addressId: String,
    val scheduledAt: String,
    val durationMins: Int = 60,
    val agentId: String? = null,
    val notes: String? = null,
    val couponCode: String? = null,
    val quantity: Int = 1,
    val extraUnits: Int = 0,
    val switchCount: Int = 0,
    val socketCount: Int = 0,
    val boardCount: Int = 1,
    val switchVariant: String = "NORMAL",
)

@Serializable
data class CreateBookingResponse(
    val booking: BookingSummaryDto,
    val paymentRequired: Boolean = false,
    val paymentMode: String = "PREPAID_ONLINE",
    val escrow: EscrowSplitDto? = null,
)

@Serializable
data class JobStatusRequest(
    val status: String,
    val note: String? = null,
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
    val bookingId: String? = null,
    val senderId: String,
    val body: String,
    val createdAt: String,
)

@Serializable
data class BookingChatConversationDto(
    val bookingId: String = "",
    val reference: String = "",
    val categoryName: String = "Home Services",
    val serviceName: String = "BookAmigo Service",
    val scheduledAt: String = "",
    val status: String = "ACCEPTED",
    val counterpartName: String = "Partner",
    val currentUserId: String = "",
    val canSend: Boolean = true,
    val disabledReason: String? = null,
)

@Serializable
data class MessagesResponse(
    val messages: List<ChatMessageDto> = emptyList(),
    val conversation: BookingChatConversationDto? = null,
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
    val clientMessageId: String? = null,
)

@Serializable
data class SendMessageResponse(
    val message: ChatMessageDto? = null,
    val notificationDispatched: Boolean = false,
    val duplicatePrevented: Boolean = false,
)

@Serializable
data class NotificationDto(
    val id: String,
    val title: String,
    val body: String,
    val category: String = "BOOKING",
    val deepLinkScreen: String? = null,
    val bookingId: String? = null,
    val referenceCode: String? = null,
    val isRead: Boolean = false,
    val createdAt: String = "",
)

@Serializable
data class NotificationsResponse(
    val notifications: List<NotificationDto> = emptyList(),
    val unreadCount: Int = 0,
    val totalCount: Int = 0,
    val pagination: PaginationDto = PaginationDto(),
)

@Serializable
data class NotificationPreferencesDto(
    val bookingUpdates: Boolean = true,
    val chatMessages: Boolean = true,
    val rewardUpdates: Boolean = true,
    val marketing: Boolean = false,
    val preferredLanguage: String = "en",
)

@Serializable
data class UpdateNotificationPreferencesRequest(
    val bookingUpdates: Boolean,
    val chatMessages: Boolean,
    val rewardUpdates: Boolean = true,
    val marketing: Boolean = false,
    val preferredLanguage: String = "en",
)

@Serializable
data class MarkAllNotificationsReadResponse(
    val updated: Boolean = true,
    val unreadCount: Int = 0,
)

@Serializable
data class NotificationPreferencesResponse(
    val preferences: NotificationPreferencesDto = NotificationPreferencesDto(),
)

@Serializable
data class SupportEvidenceDto(
    val path: String,
    val url: String? = null,
)

@Serializable
data class SupportTicketDto(
    val id: String,
    val caseReference: String? = null,
    val userRole: String = "AGENT",
    val category: String = "OTHER_PAYMENT_ISSUE",
    val paymentReference: String? = null,
    val transactionReference: String? = null,
    val subject: String,
    val message: String,
    val adminNote: String? = null,
    val whatsappEscalationStatus: String = "NOT_CONFIGURED",
    val whatsappError: String? = null,
    val whatsappAttemptedAt: String? = null,
    val status: String = "OPEN",
    val bookingId: String? = null,
    val bookingReference: String? = null,
    val evidence: List<SupportEvidenceDto> = emptyList(),
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class SupportTicketsResponse(val tickets: List<SupportTicketDto> = emptyList())

@Serializable
data class SupportTicketResponse(val ticket: SupportTicketDto)

@Serializable
data class AgentRegistrationPayloadDto(
    val fullName: String,
    val email: String? = null,
    val password: String? = null,
    val bio: String = "",
    val bioAudioLanguage: String? = null,
    val experienceYearsApprox: Int = 0,
    val experienceLabel: String? = null,
    val languages: List<String> = emptyList(),
    val workType: String? = null,
    val serviceRadiusKm: Int = 10,
    val hourlyRateInr: Int? = null,
    val categorySlugs: List<String> = emptyList(),
    val termsAccepted: Boolean = false,
    val privacyAccepted: Boolean = false,
    val payoutType: String? = null,
    val upiId: String? = null,
    val bankName: String? = null,
    val accountNumber: String? = null,
    val ifsc: String? = null,
)

@Serializable
data class AgentPasswordLoginRequest(
    val phone: String,
    val password: String,
)

@Serializable
data class AgentForgotPasswordResetRequest(
    val idToken: String,
    val expectedPhone: String,
    val newPassword: String,
)

@Serializable
data class AgentMobileVerifyRequest(
    val idToken: String,
    val expectedPhone: String? = null,
    val registration: AgentRegistrationPayloadDto? = null,
)

@Serializable
data class ProfileCompletionSummaryDto(
    val percent: Int = 0,
    val status: String = "INCOMPLETE",
    val missingFields: List<String> = emptyList(),
    val completedCount: Int = 0,
    val totalRequired: Int = 5,
)

@Serializable
data class AgentOnboardingStateDto(
    val userId: String = "",
    val agentId: String = "",
    val role: String = "AGENT",
    val mobileVerified: Boolean = false,
    val emailVerified: Boolean = false,
    val legalAccepted: Boolean = false,
    val acceptedTermsVersion: String? = null,
    val acceptedPrivacyVersion: String? = null,
    val acceptedAt: String? = null,
    val requiredTermsVersion: String = "2027-01-01",
    val requiredPrivacyVersion: String = "2027-01-01",
    val profileCompleted: Boolean = false,
    val profileCompletion: ProfileCompletionSummaryDto = ProfileCompletionSummaryDto(),
    val servicesConfigured: Boolean = false,
    val activeServicesCount: Int = 0,
    val verificationStatus: String = "PENDING",
    val currentStage: String = "LEGAL_ACCEPTANCE",
    val canAccessDashboard: Boolean = false,
)

@Serializable
data class AgentVerificationStatusResponse(
    val agentId: String,
    val mobileVerified: Boolean = false,
    val emailVerified: Boolean = false,
    val registrationStatus: String,
    val verificationStatus: String,
    val nextAllowedAction: String,
    val rejectionReason: String? = null,
    val onboarding: AgentOnboardingStateDto? = null,
    val token: String? = null,
    val refreshToken: String? = null,
    val user: AuthUser? = null,
)

@Serializable
data class AgentMobileCheckResponse(
    val registered: Boolean = false,
    val verificationStatus: String = "PENDING",
    val agentId: String? = null,
    val hasPassword: Boolean = false,
    val mobileVerified: Boolean = false,
)

@Serializable
data class LegalDocumentContentDto(
    val id: String,
    val version: String,
    val title: String,
    val lastUpdated: String,
    val paragraphs: List<String> = emptyList(),
)

@Serializable
data class LegalAcceptanceRecordDto(
    val accepted: Boolean = false,
    val userId: String? = null,
    val role: String? = null,
    val termsVersion: String? = null,
    val privacyVersion: String? = null,
    val acceptedAt: String? = null,
)

@Serializable
data class AgentLegalDocumentsResponse(
    val terms: LegalDocumentContentDto,
    val privacy: LegalDocumentContentDto,
    val acceptance: LegalAcceptanceRecordDto = LegalAcceptanceRecordDto(),
)

@Serializable
data class AcceptAgentLegalRequest(
    val termsVersion: String,
    val privacyVersion: String,
    val accepted: Boolean = true,
    val platform: String? = null,
)

@Serializable
data class AcceptAgentLegalResponse(
    val acceptance: LegalAcceptanceRecordDto,
    val onboarding: AgentOnboardingStateDto? = null,
)

@Serializable
data class ExperienceOptionDto(
    val id: String,
    val label: String,
    val approxYears: Int = 0,
)

@Serializable
data class AgentProfileDetailDto(
    val id: String,
    val userId: String,
    val fullName: String = "",
    val email: String? = null,
    val phone: String? = null,
    val mobileVerified: Boolean = false,
    val emailVerified: Boolean = false,
    val bio: String = "",
    val bioAudioPath: String? = null,
    val bioAudioUrl: String? = null,
    val bioAudioLanguage: String? = null,
    val experienceYears: Int? = null,
    val experienceLabel: String? = null,
    val languages: List<String> = emptyList(),
    val profilePhotoPath: String? = null,
    val profilePhotoUrl: String? = null,
    val verificationDocPath: String? = null,
    val coverageRadius: Int = 10,
    val hourlyRateInr: Int? = null,
    val verificationStatus: String = "PENDING",
)

@Serializable
data class AgentProfileConfigDto(
    val maxBioLength: Int = 500,
    val isBioMandatory: Boolean = true,
    val languageOptions: List<String> = listOf("English", "Telugu"),
    val experienceOptions: List<ExperienceOptionDto> = emptyList(),
)

@Serializable
data class AgentProfileOnboardingResponse(
    val profile: AgentProfileDetailDto,
    val completion: ProfileCompletionSummaryDto = ProfileCompletionSummaryDto(),
    val onboarding: AgentOnboardingStateDto? = null,
    val config: AgentProfileConfigDto = AgentProfileConfigDto(),
)

@Serializable
data class UpdateAgentProfileRequest(
    val fullName: String,
    val bio: String,
    val experienceYears: Int? = null,
    val experienceLabel: String? = null,
    val languages: List<String> = emptyList(),
    val profilePhotoPath: String? = null,
    val removeProfilePhoto: Boolean = false,
    val verificationDocPath: String? = null,
    val bioAudioPath: String? = null,
    val bioAudioLanguage: String? = null,
    val removeBioAudio: Boolean = false,
)

@Serializable
data class SignedPhotoUploadRequest(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Int,
)

@Serializable
data class SignedUploadUrlResponse(
    val signedUrl: String,
    val path: String,
)

@Serializable
data class CatalogServiceDto(
    val id: String,
    val categoryId: String,
    val name: String,
    val slug: String,
    val description: String? = null,
    val cluster: String? = null,
    val basePrice: Int = 0,
    val isActive: Boolean = true,
)

@Serializable
data class CatalogCategoryWithServicesDto(
    val id: String,
    val name: String,
    val slug: String,
    val icon: String? = null,
    val isActive: Boolean = true,
    val services: List<CatalogServiceDto> = emptyList(),
)

@Serializable
data class AgentSelectedServiceDto(
    val id: String,
    val serviceId: String,
    val categoryId: String = "",
    val serviceName: String = "",
    val pricePaise: Int = 0,
    val rateInr: Int = 0,
    val isActive: Boolean = true,
    val activeBookingsCount: Int = 0,
)

@Serializable
data class AgentServiceConfigSettingsDto(
    val coverageRadiusKm: Int = 10,
    val hourlyRateInr: Int? = null,
    val verificationStatus: String = "PENDING",
    val isBookableByCustomers: Boolean = false,
    val servicesConfigured: Boolean = false,
    val radiusOptionsKm: List<Int> = listOf(5, 10, 15, 25, 50),
    val minRadiusKm: Int = 1,
    val maxRadiusKm: Int = 200,
    val activeBookingsTotal: Int = 0,
)

@Serializable
data class AgentServicesConfigResponse(
    val categories: List<CatalogCategoryWithServicesDto> = emptyList(),
    val selectedServices: List<AgentSelectedServiceDto> = emptyList(),
    val configuration: AgentServiceConfigSettingsDto = AgentServiceConfigSettingsDto(),
    val onboarding: AgentOnboardingStateDto? = null,
)

@Serializable
data class AgentServiceItemRequest(
    val serviceId: String,
    val rateInr: Int,
    val isActive: Boolean = true,
)

@Serializable
data class SaveAgentServicesRequest(
    val coverageRadiusKm: Int,
    val hourlyRateInr: Int? = null,
    val items: List<AgentServiceItemRequest>,
)

@Serializable
data class AgentDashboardAgentDto(
    val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val firstName: String = "Partner",
    val profilePhotoUrl: String? = null,
    val verificationStatus: String = "PENDING",
    val accountStatus: String = "PENDING",
    val isOnline: Boolean = false,
    val availabilityUpdatedAt: String? = null,
    val coverageRadiusKm: Int = 10,
    val hourlyRateInr: Int? = null,
    val activeServicesCount: Int = 0,
    val workType: String = "SERVICE_TO_SERVICE",
    val workTypeLabel: String = "Service-to-Service",
)

@Serializable
data class AgentDashboardEarningsDto(
    val todayPaise: Int = 0,
    val totalPaidPaise: Int = 0,
    val pendingPayoutPaise: Int = 0,
    val currency: String = "INR",
    val dateLabel: String = "",
    val note: String = "",
)

@Serializable
data class AgentDashboardCountsDto(
    val todaysBookings: Int = 0,
    val newRequests: Int = 0,
    val acceptedJobs: Int = 0,
    val activeJobs: Int = 0,
    val completedJobs: Int = 0,
    val unreadNotifications: Int = 0,
)

@Serializable
data class AgentJobRequestCardDto(
    val bookingId: String,
    val offerId: String? = null,
    val reference: String = "",
    val categoryName: String = "Home Services",
    val serviceName: String = "Service",
    val customerDisplayName: String = "Customer",
    val areaSummary: String = "",
    val distanceKm: Double? = null,
    val scheduledAt: String = "",
    val durationMins: Int = 60,
    val totalAmountPaise: Int = 0,
    val estimatedEarningPaise: Int = 0,
    val status: String = "AWAITING_AGENT",
    val offerStatus: String? = null,
    val expiresAt: String? = null,
    val notes: String? = null,
    val hasCustomerReview: Boolean = false,
    val customerReviewRating: Int? = null,
)

@Serializable
data class AgentDashboardResponse(
    val agent: AgentDashboardAgentDto = AgentDashboardAgentDto(),
    val workType: AgentWorkTypeStateDto? = null,
    val reviewsSummary: AgentReviewsSummaryDto? = null,
    val earnings: AgentDashboardEarningsDto = AgentDashboardEarningsDto(),
    val counts: AgentDashboardCountsDto = AgentDashboardCountsDto(),
    val latestRequests: List<AgentJobRequestCardDto> = emptyList(),
    val activeJob: AgentJobRequestCardDto? = null,
    val realtimeChannel: String = "",
)

@Serializable
data class AgentOnlineStatusRequest(
    val isOnline: Boolean,
)

@Serializable
data class AgentOnlineStatusResponse(
    val isOnline: Boolean = false,
    val availabilityUpdatedAt: String? = null,
)

@Serializable
data class AgentRequestsResponse(
    val tab: String = "NEW",
    val requests: List<AgentJobRequestCardDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto(),
)

@Serializable
data class BookingTimelineEventDto(
    val id: String,
    val status: String,
    val note: String? = null,
    val createdAt: String,
)

@Serializable
data class AgentJobDetailDto(
    val bookingId: String,
    val offerId: String? = null,
    val reference: String = "",
    val categoryName: String = "Home Services",
    val categoryDescription: String? = null,
    val serviceName: String = "BookAmigo Service",
    val serviceDescription: String? = null,
    val customerDisplayName: String = "Customer",
    val areaSummary: String = "",
    val addressLabel: String? = null,
    val city: String? = null,
    val pincode: String? = null,
    val landmark: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceKm: Double? = null,
    val scheduledAt: String = "",
    val durationMins: Int = 60,
    val createdAt: String = "",
    val updatedAt: String = "",
    val totalAmountPaise: Int = 0,
    val serviceRatePaise: Int = 0,
    val estimatedEarningPaise: Int = 0,
    val paymentStatus: String = "NOT_STARTED",
    val paymentMethod: String? = null,
    val status: String = "AWAITING_AGENT",
    val offerStatus: String? = null,
    val expiresAt: String? = null,
    val notes: String? = null,
    val assignedToMe: Boolean = false,
    val canAccept: Boolean = false,
    val canDecline: Boolean = false,
    val canStartLifecycle: Boolean = false,
    val nextAllowedTransition: String? = null,
    val unavailableReason: String? = null,
    val timeline: List<BookingTimelineEventDto> = emptyList(),
    val customerReview: AgentCustomerReviewDto? = null,
)

@Serializable
data class AgentJobDetailResponse(
    val job: AgentJobDetailDto,
)

// Screen 19 — Professional Rewards DTOs
@Serializable
data class AgentRewardsSummaryDto(
    val totalEarnedPoints: Int = 0,
    val availablePoints: Int = 0,
    val redeemedPoints: Int = 0,
    val expiredPoints: Int = 0,
    val reversedPoints: Int = 0,
    val activeProgramsCount: Int = 0,
    val completedProgramsCount: Int = 0,
    val tier: String? = null,
    val redemptionAvailable: Boolean = false,
    val policyNote: String = "Reward formulas & point redemption conversions await final client policy approval.",
)

@Serializable
data class RewardProgramDto(
    val id: String,
    val code: String = "",
    val title: String,
    val description: String = "",
    val category: String = "PERFORMANCE",
    val pointsValue: Int = 0,
    val eligibilityCriteria: String = "",
    val targetCount: Int? = null,
    val currentCount: Int? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val status: String = "ACTIVE",
    val isRedemptionEnabled: Boolean = false,
)

@Serializable
data class AgentRewardEntryDto(
    val id: String,
    val programId: String? = null,
    val bookingId: String? = null,
    val referenceCode: String = "",
    val title: String = "",
    val rewardType: String = "EARNED",
    val pointsDelta: Int = 0,
    val status: String = "CREDITED",
    val reason: String? = null,
    val expiresAt: String? = null,
    val createdByAdminId: String? = null,
    val createdAt: String = "",
)

@Serializable
data class AgentRewardsResponse(
    val summary: AgentRewardsSummaryDto = AgentRewardsSummaryDto(),
    val programs: List<RewardProgramDto> = emptyList(),
    val ledger: List<AgentRewardEntryDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto(),
)

// Screen 20 — Additional Work Proposals DTOs
@Serializable
data class AdditionalWorkEvidenceDto(
    val path: String,
    val url: String? = null,
)

@Serializable
data class AdditionalWorkItemDto(
    val id: String,
    val bookingId: String,
    val bookingReference: String = "",
    val bookingStatus: String = "",
    val serviceName: String = "Home Service",
    val customerDisplayName: String = "Customer",
    val initiatedBy: String = "AGENT",
    val title: String = "Additional Service Work",
    val description: String = "",
    val reason: String? = null,
    val preferredTiming: String? = null,
    val originalBookingAmountPaise: Int = 0,
    val proposedPricePaise: Int? = null,
    val proposedDurationMins: Int? = null,
    val revisedTotalPaise: Int = 0,
    val evidence: List<AdditionalWorkEvidenceDto> = emptyList(),
    val status: String = "SUBMITTED",
    val customerDecisionNote: String? = null,
    val decidedAt: String? = null,
    val paymentStatus: String = "NOT_REQUIRED",
    val paymentOrderId: String? = null,
    val paymentId: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class AdditionalWorkEligibleBookingDto(
    val bookingId: String,
    val reference: String = "",
    val status: String = "",
    val serviceName: String = "Home Service",
    val customerDisplayName: String = "Customer",
    val originalAmountPaise: Int = 0,
    val scheduledAt: String = "",
)

@Serializable
data class AgentAdditionalWorkListResponse(
    val customerRequests: List<AdditionalWorkItemDto> = emptyList(),
    val agentProposals: List<AdditionalWorkItemDto> = emptyList(),
    val items: List<AdditionalWorkItemDto> = emptyList(),
    val eligibleBookings: List<AdditionalWorkEligibleBookingDto> = emptyList(),
)

@Serializable
data class CustomerAdditionalWorkListResponse(
    val items: List<AdditionalWorkItemDto> = emptyList(),
)

@Serializable
data class AdditionalWorkItemResponse(
    val item: AdditionalWorkItemDto,
)

@Serializable
data class CreateCustomerAdditionalWorkRequest(
    val title: String,
    val description: String,
    val preferredTiming: String? = null,
    val idempotencyKey: String? = null,
)

@Serializable
data class CreateAgentAdditionalWorkRequest(
    val bookingId: String,
    val title: String,
    val description: String,
    val reason: String,
    val proposedPricePaise: Int,
    val proposedDurationMins: Int? = null,
    val evidencePaths: List<String> = emptyList(),
    val idempotencyKey: String? = null,
)

@Serializable
data class QuoteAdditionalWorkRequest(
    val proposedPricePaise: Int,
    val proposedDurationMins: Int? = null,
    val reason: String? = null,
)

@Serializable
data class DecideAdditionalWorkRequest(
    val decision: String,
    val note: String? = null,
)

@Serializable
data class EvidenceUploadUrlRequest(
    val bookingId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Int,
)

// Screen 21 — Payment Support Assistant DTOs
@Serializable
data class PaymentSupportCategoryDto(
    val id: String,
    val title: String,
    val description: String = "",
)

@Serializable
data class PaymentSupportBookingRefDto(
    val bookingId: String,
    val reference: String = "",
    val serviceName: String = "Home Service",
    val status: String = "",
    val totalAmountPaise: Int = 0,
    val scheduledAt: String = "",
)

@Serializable
data class PaymentSupportOverviewResponse(
    val userRole: String = "AGENT",
    val agentReference: String = "",
    val categories: List<PaymentSupportCategoryDto> = emptyList(),
    val eligibleBookings: List<PaymentSupportBookingRefDto> = emptyList(),
    val tickets: List<SupportTicketDto> = emptyList(),
    val whatsappConfigured: Boolean = false,
)

@Serializable
data class PaymentSupportEvidenceUploadRequest(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Int,
)

@Serializable
data class CreatePaymentSupportRequest(
    val category: String,
    val subject: String? = null,
    val message: String,
    val bookingId: String? = null,
    val paymentReference: String? = null,
    val transactionReference: String? = null,
    val evidencePaths: List<String> = emptyList(),
    val idempotencyKey: String? = null,
)

// Screen 23 — Agent Profile & Settings DTOs
@Serializable
data class AgentLanguageOptionDto(
    val code: String,
    val label: String,
)

@Serializable
data class AgentSettingsProfileDto(
    val agentId: String = "",
    val userId: String = "",
    val agentReference: String = "",
    val role: String = "AGENT",
    val fullName: String = "",
    val maskedPhone: String? = null,
    val maskedEmail: String? = null,
    val mobileVerified: Boolean = false,
    val emailVerified: Boolean = false,
    val bio: String = "",
    val bioAudioPath: String? = null,
    val bioAudioUrl: String? = null,
    val bioAudioLanguage: String? = null,
    val experienceYears: Int? = null,
    val experienceLabel: String? = null,
    val languages: List<String> = emptyList(),
    val profilePhotoUrl: String? = null,
    val coverageRadiusKm: Int = 10,
    val activeServicesCount: Int = 0,
    val verificationStatus: String = "PENDING",
    val accountStatus: String = "PENDING",
    val verificationReason: String? = null,
    val payoutVerificationStatus: String = "UNCONFIGURED",
)

@Serializable
data class AgentSettingsPreferencesDto(
    val preferredLanguage: String = "en",
    val supportedLanguages: List<AgentLanguageOptionDto> = emptyList(),
    val bookingUpdates: Boolean = true,
    val chatMessages: Boolean = true,
    val rewardUpdates: Boolean = true,
    val marketing: Boolean = false,
)

@Serializable
data class AgentSettingsSecurityDto(
    val phoneOtpEnabled: Boolean = true,
    val passwordConfigured: Boolean = false,
    val roleLockNote: String = "Role changes and mobile/email identity updates require server verification.",
)

@Serializable
data class AgentSettingsLegalDto(
    val termsVersion: String? = null,
    val privacyVersion: String? = null,
    val acceptedAt: String? = null,
)

@Serializable
data class AgentAccountDeletionInfoDto(
    val available: Boolean = true,
    val note: String = "",
)

@Serializable
data class AgentSettingsResponse(
    val profile: AgentSettingsProfileDto = AgentSettingsProfileDto(),
    val preferences: AgentSettingsPreferencesDto = AgentSettingsPreferencesDto(),
    val security: AgentSettingsSecurityDto = AgentSettingsSecurityDto(),
    val legal: AgentSettingsLegalDto = AgentSettingsLegalDto(),
    val accountDeletion: AgentAccountDeletionInfoDto = AgentAccountDeletionInfoDto(),
)

@Serializable
data class UpdateAgentSettingsRequest(
    val fullName: String? = null,
    val bio: String? = null,
    val languages: List<String>? = null,
    val preferredLanguage: String? = null,
)

// Feature 1, 2, 3, 4 Shared DTOs
@Serializable
data class AgentWorkTypeOptionDto(
    val code: String = "SERVICE_TO_SERVICE",
    val label: String = "Service-to-Service",
    val description: String = "",
    val commissionConfigured: Boolean = false,
)

@Serializable
data class AgentWorkTypeChangeRequestDto(
    val id: String = "",
    val referenceCode: String = "",
    val agentId: String = "",
    val currentWorkType: String = "SERVICE_TO_SERVICE",
    val currentWorkTypeLabel: String = "Service-to-Service",
    val requestedWorkType: String = "SERVICE_TO_SERVICE",
    val requestedWorkTypeLabel: String = "Service-to-Service",
    val reason: String? = null,
    val status: String = "PENDING",
    val rejectionReason: String? = null,
    val decidedAt: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class AgentWorkTypeHistoryDto(
    val id: String = "",
    val previousWorkType: String? = null,
    val previousWorkTypeLabel: String? = null,
    val newWorkType: String = "SERVICE_TO_SERVICE",
    val newWorkTypeLabel: String = "Service-to-Service",
    val source: String = "REGISTRATION",
    val note: String? = null,
    val createdAt: String = "",
)

@Serializable
data class AgentWorkTypeStateDto(
    val activeWorkType: String = "SERVICE_TO_SERVICE",
    val activeWorkTypeLabel: String = "Service-to-Service",
    val workTypeUpdatedAt: String? = null,
    val pendingRequest: AgentWorkTypeChangeRequestDto? = null,
    val latestDecision: AgentWorkTypeChangeRequestDto? = null,
    val requests: List<AgentWorkTypeChangeRequestDto> = emptyList(),
    val history: List<AgentWorkTypeHistoryDto> = emptyList(),
    val options: List<AgentWorkTypeOptionDto> = emptyList(),
)

@Serializable
data class AgentWorkTypeChangeRequestBody(
    val requestedWorkType: String,
    val reason: String? = null,
)

@Serializable
data class AgentWorkTypeSubmitResponse(
    val request: AgentWorkTypeChangeRequestDto,
    val activeWorkType: String = "SERVICE_TO_SERVICE",
    val activeWorkTypeLabel: String = "Service-to-Service",
    val acknowledgement: String = "",
)

@Serializable
data class AgentReviewsBreakdownDto(
    val fiveStar: Int = 0,
    val fourStar: Int = 0,
    val threeStar: Int = 0,
    val twoStar: Int = 0,
    val oneStar: Int = 0,
)

@Serializable
data class AgentReviewsSummaryDto(
    val averageRating: Double? = null,
    val totalReviews: Int = 0,
    val breakdown: AgentReviewsBreakdownDto = AgentReviewsBreakdownDto(),
)

@Serializable
data class AgentCustomerReviewDto(
    val id: String = "",
    val bookingId: String = "",
    val referenceCode: String = "",
    val serviceName: String = "BookAmigo Service",
    val customerDisplayName: String = "Verified Customer",
    val rating: Int = 0,
    val comment: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class AgentReviewsResponse(
    val summary: AgentReviewsSummaryDto = AgentReviewsSummaryDto(),
    val reviews: List<AgentCustomerReviewDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto(),
)

@Serializable
data class AgentBookingReviewResponse(
    val bookingId: String = "",
    val referenceCode: String = "",
    val serviceName: String = "",
    val bookingStatus: String = "COMPLETED",
    val customerDisplayName: String = "Verified Customer",
    val review: AgentCustomerReviewDto? = null,
)

@Serializable
data class BestAgentServiceDto(
    val serviceId: String = "",
    val serviceName: String = "",
    val categoryId: String? = null,
    val pricePaise: Int = 0,
)

@Serializable
data class BestAgentCandidateDto(
    val id: String = "",
    val name: String = "BookAmigo Professional",
    val bio: String? = null,
    val experienceYears: Int? = null,
    val experienceLabel: String? = null,
    val languages: List<String> = emptyList(),
    val profilePhotoUrl: String? = null,
    val workType: String = "SERVICE_TO_SERVICE",
    val workTypeLabel: String = "Service-to-Service",
    val coverageRadiusKm: Int = 10,
    val isOnline: Boolean = true,
    val services: List<BestAgentServiceDto> = emptyList(),
    val startingPricePaise: Int? = null,
    val averageRating: Double? = null,
    val reviewCount: Int = 0,
    val distanceKm: Double? = null,
)

@Serializable
data class ChooseBestAgentsResponse(
    val agents: List<BestAgentCandidateDto> = emptyList(),
    val sortingPolicy: String = "VERIFIED_CUSTOMER_RATING_DESC",
    val noOnlineAgentsMessage: String? = null,
    val fallbackHint: String? = null,
)

@Serializable
data class BucketItemDto(
    val id: String = "",
    val serviceId: String = "",
    val subcategoryKey: String = "",
    val subcategoryLabel: String? = null,
    val quantity: Int = 1,
    val unitPricePaise: Int = 0,
    val lineSubtotalPaise: Int = 0,
    val spec: BookingServiceSpec = BookingServiceSpec(),
    val serviceName: String = "",
    val serviceSlug: String = "",
    val cluster: String? = null,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val categorySlug: String? = null,
)

@Serializable
data class BucketStateDto(
    val items: List<BucketItemDto> = emptyList(),
    val itemCount: Int = 0,
    val totalQuantity: Int = 0,
    val serviceSubtotalPaise: Int = 0,
    val platformFeePaise: Int = 0,
    val totalPayablePaise: Int = 0,
)

@Serializable
data class AddBucketItemRequest(
    val serviceId: String,
    val subcategoryKey: String = "",
    val subcategoryLabel: String? = null,
    val quantity: Int = 1,
    val replaceQuantity: Boolean = false,
    val spec: BookingServiceSpec = BookingServiceSpec(),
)

@Serializable
data class UpdateBucketItemRequest(
    val quantity: Int,
)

@Serializable
data class BucketCheckoutRequest(
    val addressId: String,
    val scheduledAt: String,
    val durationMins: Int = 60,
    val agentId: String? = null,
    val notes: String? = null,
    val idempotencyKey: String? = null,
)

@Serializable
data class BucketCheckoutResponse(
    val bookingIds: List<String> = emptyList(),
    val primaryBookingId: String = "",
    val keyId: String = "",
    val orderId: String = "",
    val amount: Int = 0,
    val currency: String = "INR",
    val serviceSubtotalPaise: Int = 0,
    val platformFeePaise: Int = 0,
    val totalPayablePaise: Int = 0,
)

@Serializable
data class BucketCheckoutVerifyRequest(
    val bookingIds: List<String>,
    val orderId: String,
    val paymentId: String,
    val signature: String,
)

@Serializable
data class BucketCheckoutVerifyResponse(
    val verified: Boolean = false,
    val bookingIds: List<String> = emptyList(),
    val clearedBucket: Boolean = false,
)
