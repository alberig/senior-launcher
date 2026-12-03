package com.seniorlauncher.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeniorAnalyticsSecurityAndOtaTest {

    @Test
    fun defaultTelegramCredentialsMustNotBeHardcoded() {
        assertTrue(
            "DEFAULT_BOT_TOKEN debe estar vacío en el código fuente",
            SeniorAnalyticsManager.DEFAULT_BOT_TOKEN.isBlank()
        )
        assertTrue(
            "DEFAULT_CHAT_ID debe estar vacío en el código fuente",
            SeniorAnalyticsManager.DEFAULT_CHAT_ID.isBlank()
        )
    }

    @Test
    fun sendTelegramMessageReturnsFalseWhenCredentialsAreBlank() = runBlocking {
        val result = SeniorAnalyticsManager.sendTelegramMessage(
            text = "Prueba",
            token = "",
            chatId = ""
        )
        assertFalse(result)
    }

    @Test
    fun otaCaregiverNotificationDoesNotClaimAutoInstallInForeground() {
        val msg = SeniorAnalyticsManager.buildOtaCaregiverNotification(
            tagName = "v1.3",
            releaseNotes = "Mejoras de estabilidad"
        )
        assertTrue(msg.contains("v1.3"))
        assertFalse(msg.contains("Descargando en segundo plano", ignoreCase = true))
    }
}
