package com.bookamigo.shared.auth

/**
 * Supported Agent sign-in identification methods for Screen 02.
 */
enum class AgentAuthMethod {
    MOBILE,
    EMAIL,
}

/**
 * Configurable dial code definition so country support is not hardcoded to a single UI literal.
 */
data class CountryDialCode(
    val code: String,
    val iso: String,
    val label: String,
    val minDigits: Int = 10,
    val maxDigits: Int = 10,
)

object AgentAuthConfig {
    val defaultCountryCode = CountryDialCode(
        code = "+91",
        iso = "IN",
        label = "India (+91)",
        minDigits = 10,
        maxDigits = 10,
    )

    val supportedCountryCodes: List<CountryDialCode> = listOf(
        defaultCountryCode,
        CountryDialCode(code = "+1", iso = "US", label = "United States (+1)", minDigits = 10, maxDigits = 10),
        CountryDialCode(code = "+44", iso = "GB", label = "United Kingdom (+44)", minDigits = 10, maxDigits = 10),
        CountryDialCode(code = "+971", iso = "AE", label = "UAE (+971)", minDigits = 9, maxDigits = 9),
        CountryDialCode(code = "+65", iso = "SG", label = "Singapore (+65)", minDigits = 8, maxDigits = 8),
    )
}

/**
 * Pure input validation & sanitization kept separate from Compose UI components.
 */
object AgentAuthValidator {
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun sanitizePhoneDigits(input: String, maxDigits: Int): String =
        input.filter { it.isDigit() }.take(maxDigits)

    fun validateMobileNumber(countryCode: CountryDialCode, rawDigits: String): String? {
        val digits = rawDigits.trim()
        if (digits.isEmpty()) {
            return "Please enter your registered mobile number."
        }
        if (digits.any { !it.isDigit() }) {
            return "Mobile number must contain digits only."
        }
        if (digits.length < countryCode.minDigits || digits.length > countryCode.maxDigits) {
            return if (countryCode.minDigits == countryCode.maxDigits) {
                "Enter a valid ${countryCode.minDigits}-digit mobile number for ${countryCode.code}."
            } else {
                "Enter a valid ${countryCode.minDigits}–${countryCode.maxDigits} digit mobile number for ${countryCode.code}."
            }
        }
        if (countryCode.code == "+91" && digits.first() !in '6'..'9') {
            return "Enter a valid 10-digit Indian mobile number starting with 6–9."
        }
        return null
    }

    fun validateEmailAddress(rawEmail: String): String? {
        val email = rawEmail.trim()
        if (email.isEmpty()) {
            return "Please enter your registered email address."
        }
        if (email.contains(' ') || !emailRegex.matches(email)) {
            return "Please enter a valid email address (e.g., name@example.com)."
        }
        return null
    }

    fun validateOptionalEmailAddress(rawEmail: String): String? {
        val email = rawEmail.trim()
        if (email.isEmpty()) return null
        if (email.contains(' ') || !emailRegex.matches(email)) {
            return "Please enter a valid email address (e.g., name@example.com) or leave blank."
        }
        return null
    }

    fun validateStrongPassword(rawPassword: String): String? {
        if (rawPassword.length < 8 || rawPassword.length > 128) {
            return "Password must be 8–128 characters long."
        }
        val hasUpper = rawPassword.any { it.isUpperCase() }
        val hasLower = rawPassword.any { it.isLowerCase() }
        val hasDigit = rawPassword.any { it.isDigit() }
        val hasSpecial = rawPassword.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
            return "Include uppercase, lowercase, number, and a special character (e.g., @, #, !)."
        }
        return null
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): String? {
        if (confirmPassword.isEmpty()) {
            return "Please re-enter your password to confirm."
        }
        if (password != confirmPassword) {
            return "Passwords do not match."
        }
        return null
    }
}

/**
 * Authentication request handed across the integration boundary.
 * Role authorization must always be enforced by the backend after verification.
 */
sealed interface AgentAuthRequest {
    data class MobileOtpStart(
        val countryCode: String,
        val nationalNumber: String,
        val e164Number: String,
    ) : AgentAuthRequest

    data class EmailOtpStart(
        val email: String,
    ) : AgentAuthRequest
}

sealed interface AgentLoginSubmissionResult {
    data class IntegrationPending(
        val method: AgentAuthMethod,
        val message: String,
    ) : AgentLoginSubmissionResult

    data class Error(
        val message: String,
    ) : AgentLoginSubmissionResult
}

/**
 * Separated authentication gateway boundary for Screen 02.
 *
 * Future tasks will swap [PendingAgentAuthGateway] with real Firebase Phone Auth
 * and backend 6-digit email OTP verification without changing the UI contract.
 */
interface AgentAuthGateway {
    suspend fun requestAgentSignIn(request: AgentAuthRequest): AgentLoginSubmissionResult
}

class PendingAgentAuthGateway : AgentAuthGateway {
    override suspend fun requestAgentSignIn(request: AgentAuthRequest): AgentLoginSubmissionResult {
        return when (request) {
            is AgentAuthRequest.MobileOtpStart -> AgentLoginSubmissionResult.IntegrationPending(
                method = AgentAuthMethod.MOBILE,
                message = "Mobile number validated (${request.countryCode}). Proceeding to Firebase SMS OTP verification.",
            )
            is AgentAuthRequest.EmailOtpStart -> AgentLoginSubmissionResult.IntegrationPending(
                method = AgentAuthMethod.EMAIL,
                message = "Email OTP is disabled for this release. Please use the Mobile Number tab to sign in with SMS OTP.",
            )
        }
    }
}
