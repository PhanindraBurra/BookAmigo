package com.bookamigo.shared

import com.bookamigo.shared.model.ApiEnvelope
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.model.UserRole
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
