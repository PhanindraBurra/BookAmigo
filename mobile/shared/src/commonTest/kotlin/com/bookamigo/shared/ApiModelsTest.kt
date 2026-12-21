package com.bookamigo.shared

import com.bookamigo.shared.model.ApiEnvelope
import com.bookamigo.shared.model.AuthResponse
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.model.BookingDetailResponse
import com.bookamigo.shared.model.RegisterRequest
import com.bookamigo.shared.model.UserRole
import com.bookamigo.shared.util.formatDurationLabel
import com.bookamigo.shared.util.formatIstDateTime
import com.bookamigo.shared.util.formatIstTime
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApiModelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parsesAuthUserEnvelope() {
        val raw = """{"ok":true,"data":{"id":"u1","email":"c@bookamigo.dev","role":"CUSTOMER"}}"""
        val parsed = json.decodeFromString<ApiEnvelope<AuthUser>>(raw)
        assertTrue(parsed.ok)
        assertEquals(UserRole.CUSTOMER, parsed.data?.role)
    }

    @Test
    fun parsesOtpConsentAndSessionPayloads() {
        val consentRaw = """{"ok":true,"data":{"requiresTermsConsent":true,"phone":"+919876543210","message":"Please accept"},"buildId":"auth-route-v6"}"""
        val consent = json.decodeFromString<ApiEnvelope<AuthResponse>>(consentRaw)
        assertTrue(consent.ok)
        assertTrue(consent.data?.requiresTermsConsent == true)
        assertEquals("+919876543210", consent.data?.phone)

        val authRaw = """{"ok":true,"data":{"token":"acc","refreshToken":"ref","user":{"id":"u2","email":null,"phone":"+919876543210","name":null,"role":"CUSTOMER","agentStatus":null}}}"""
        val auth = json.decodeFromString<ApiEnvelope<AuthResponse>>(authRaw)
        assertTrue(auth.ok)
        assertFalse(auth.data?.requiresTermsConsent == true)
        assertEquals("acc", auth.data?.token)
        assertEquals("ref", auth.data?.refreshToken)
        assertEquals(UserRole.CUSTOMER, auth.data?.user?.role)
    }

    @Test
    fun encodesRegisterRequestDefaultFields() {
        val wireJson = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }
        val encoded = wireJson.encodeToString(
            RegisterRequest(
                email = "test@bookamigo.dev",
                password = "Password123",
                name = "Test User",
                phone = "+919876543210",
            )
        )
        assertTrue(encoded.contains(""""termsAccepted":true"""))
        assertTrue(encoded.contains(""""role":"CUSTOMER""""))
        assertTrue(encoded.contains(""""termsVersion":"2026-12-02""""))
    }

    @Test
    fun parsesBookingDetailWithoutServiceSlugForTracking() {
        val raw = """
            {
              "ok": true,
              "data": {
                "booking": {
                  "id": "bk_12345678",
                  "status": "AWAITING_AGENT",
                  "totalAmount": 49900,
                  "scheduledAt": "2026-12-20T03:30:00.000Z",
                  "durationMins": 60,
                  "service": {
                    "id": "svc_1",
                    "name": "Home Deep Cleaning",
                    "description": "Full cleaning",
                    "basePrice": 49900
                  }
                },
                "statusHistory": [
                  { "id": "ev_1", "status": "PENDING_PAYMENT", "note": "Order placed", "createdAt": "2026-12-20T03:00:00.000Z" },
                  { "id": "ev_2", "status": "AWAITING_AGENT", "note": "Requested", "createdAt": "2026-12-20T03:00:01.000Z" }
                ]
              }
            }
        """.trimIndent()
        val parsed = json.decodeFromString<ApiEnvelope<BookingDetailResponse>>(raw)
        assertTrue(parsed.ok)
        assertEquals("bk_12345678", parsed.data?.booking?.id)
        assertEquals("Home Deep Cleaning", parsed.data?.booking?.service?.name)
        assertEquals("", parsed.data?.booking?.service?.slug)
        assertEquals(2, parsed.data?.statusHistory?.size)
    }

    @Test
    fun formatsUtcIsoTimestampsAsIstAndDurationsCleanly() {
        assertEquals("09:00 AM", formatIstTime("2026-12-20T03:30:00.000Z"))
        assertEquals("02:30 PM", formatIstTime("2026-12-20T09:00:00.000Z"))
        assertEquals("Dec 20, 09:00 AM IST", formatIstDateTime("2026-12-20T03:30:00.000Z"))
        assertEquals("Dec 21, 01:00 AM IST", formatIstDateTime("2026-12-20T19:30:00.000Z"))
        assertEquals("1 hr", formatDurationLabel(60))
        assertEquals("2 hrs", formatDurationLabel(120))
        assertEquals("1 hr 30 mins", formatDurationLabel(90))
        assertEquals("45 mins", formatDurationLabel(45))
    }
}
