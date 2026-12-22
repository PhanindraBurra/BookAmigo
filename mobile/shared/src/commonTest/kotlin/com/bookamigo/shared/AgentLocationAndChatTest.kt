package com.bookamigo.shared

import com.bookamigo.shared.model.AgentJobDetailDto
import com.bookamigo.shared.model.ApiEnvelope
import com.bookamigo.shared.model.MessagesResponse
import com.bookamigo.shared.model.SendMessageRequest
import com.bookamigo.shared.model.SendMessageResponse
import com.bookamigo.shared.platform.buildDirectionsDestinationLabel
import com.bookamigo.shared.platform.buildGoogleMapsDirectionsWebUrl
import com.bookamigo.shared.platform.isValidCoordinatePair
import com.bookamigo.shared.ui.screens.formatFullNavigationAddress
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentLocationAndChatTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun coordinateValidationRejectsInvalidAndNullIslandPairs() {
        assertTrue(isValidCoordinatePair(17.0005, 81.8040))
        assertFalse(isValidCoordinatePair(null, 81.8040))
        assertFalse(isValidCoordinatePair(0.0, 0.0))
        assertFalse(isValidCoordinatePair(95.0, 81.8040))
        assertFalse(isValidCoordinatePair(17.0, -185.0))
        assertFalse(isValidCoordinatePair(Double.NaN, 81.8040))
    }

    @Test
    fun mapsDirectionBuildersPreferCoordinatesAndFallbackToSavedAddressText() {
        val urlCoords = buildGoogleMapsDirectionsWebUrl(17.0005, 81.8040, "Danavaipeta, Rajahmundry")
        assertEquals("https://www.google.com/maps/dir/?api=1&destination=17.0005,81.804", urlCoords)

        val urlFallback = buildGoogleMapsDirectionsWebUrl(null, null, "Danavaipeta 4th Line, Rajahmundry")
        assertEquals("https://www.google.com/maps/dir/?api=1&destination=Danavaipeta+4th+Line%2C+Rajahmundry", urlFallback)

        val urlInvalid = buildGoogleMapsDirectionsWebUrl(0.0, 0.0, null)
        assertNull(urlInvalid)

        assertEquals(
            "Danavaipeta+4th+Line",
            buildDirectionsDestinationLabel(91.0, 200.0, "Danavaipeta 4th Line"),
        )
    }

    @Test
    fun navigationAddressFormatterHandlesMissingAndValidAddressesCleanly() {
        val valid = AgentJobDetailDto(
            bookingId = "bk-1",
            areaSummary = "Door 12-4, Rajahmundry, 533101",
            landmark = "Near Clock Tower",
        )
        assertEquals("Door 12-4, Rajahmundry, 533101 (Near Clock Tower)", formatFullNavigationAddress(valid))

        val masked = AgentJobDetailDto(
            bookingId = "bk-2",
            areaSummary = "Service area shared upon confirmation",
        )
        assertNull(formatFullNavigationAddress(masked))
    }

    @Test
    fun bookingChatConversationAndSendPayloadsSerializeAndDeserialize() {
        val listRaw = """
            {
              "ok": true,
              "data": {
                "messages": [
                  {
                    "id": "m-1",
                    "bookingId": "bk-1",
                    "senderId": "cust-1",
                    "body": "Please come by the main gate",
                    "createdAt": "2026-12-22T06:00:00.000Z"
                  }
                ],
                "conversation": {
                  "bookingId": "bk-1",
                  "reference": "BA-K1",
                  "categoryName": "House Cleaning",
                  "serviceName": "Complete Home Cleaning",
                  "scheduledAt": "2026-12-22T07:30:00.000Z",
                  "status": "ACCEPTED",
                  "counterpartName": "Ramesh",
                  "currentUserId": "agent-user-1",
                  "canSend": true
                }
              }
            }
        """.trimIndent()

        val decoded = json.decodeFromString<ApiEnvelope<MessagesResponse>>(listRaw)
        assertTrue(decoded.ok)
        assertEquals(1, decoded.data?.messages?.size)
        assertEquals("Ramesh", decoded.data?.conversation?.counterpartName)
        assertEquals("agent-user-1", decoded.data?.conversation?.currentUserId)
        assertTrue(decoded.data?.conversation?.canSend == true)

        val req = SendMessageRequest(body = "On my way!", clientMessageId = "msg_12345678")
        val encoded = json.encodeToString(req)
        assertTrue(encoded.contains("msg_12345678"))

        val sendResRaw = """
            {
              "ok": true,
              "data": {
                "message": {
                  "id": "m-2",
                  "bookingId": "bk-1",
                  "senderId": "agent-user-1",
                  "body": "On my way!",
                  "createdAt": "2026-12-22T06:05:00.000Z"
                },
                "notificationDispatched": true,
                "duplicatePrevented": false
              }
            }
        """.trimIndent()
        val sendDecoded = json.decodeFromString<ApiEnvelope<SendMessageResponse>>(sendResRaw)
        assertNotNull(sendDecoded.data?.message)
        assertEquals("m-2", sendDecoded.data?.message?.id)
    }
}
