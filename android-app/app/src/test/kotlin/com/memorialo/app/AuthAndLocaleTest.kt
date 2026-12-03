package com.memorialo.app

import com.memorialo.app.core.i18n.SupportedLocale
import com.memorialo.app.core.network.RegisterEmailRequestDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AuthAndLocaleTest {

    @Test
    fun `maps system locales cleanly to EN, ES, PT and serializes registration preferredLocale`() {
        assertEquals(SupportedLocale.ES, SupportedLocale.fromCode("es-MX"))
        assertEquals(SupportedLocale.PT, SupportedLocale.fromCode("pt_BR"))
        assertEquals(SupportedLocale.EN, SupportedLocale.fromCode("fr-FR"))
        assertEquals(SupportedLocale.PT, SupportedLocale.fromSystemLocale(Locale("pt", "BR")))

        val dto = RegisterEmailRequestDto(
            email = "dev@memorialo.app",
            password = "StrongPassword123",
            displayName = "Dev",
            preferredLocale = SupportedLocale.PT.code,
            timezone = "America/Sao_Paulo",
            deviceId = "dev-01",
            deviceName = "Pixel",
        )
        val json = Json.encodeToString(RegisterEmailRequestDto.serializer(), dto)
        assertTrue(json.contains("\"preferredLocale\":\"pt\""))
    }
}
