package com.seniorlauncher.midia.domain

import org.junit.Assert.assertFalse
import org.junit.Test

class FriendlyMessagesTest {

    private val forbiddenTerms = listOf(
        "actualizar", "versión", "permiso", "configurar", "ajustes",
        "sincronizar", "red", "internet", "servidor", "cargar", "cargando",
        "caché", "error", "wi-fi", "wifi", "immich", "api key"
    )

    @Test
    fun friendlyMessagesContainNoTechnicalVocabulary() {
        val messages = listOf(
            FriendlyMessages.MEMORIES_UNAVAILABLE,
            FriendlyMessages.MEMORIES_EMPTY,
            FriendlyMessages.RADIO_UNAVAILABLE,
            FriendlyMessages.NEWS_LOADING,
            FriendlyMessages.NEWS_UNAVAILABLE,
            FriendlyMessages.REFRESH_TODAY_LABEL
        )
        for (msg in messages) {
            val lower = msg.lowercase()
            for (term in forbiddenTerms) {
                val regex = Regex("\\b${Regex.escape(term)}\\b")
                assertFalse(
                    "El mensaje '$msg' contiene el término técnico prohibido '$term'",
                    regex.containsMatchIn(lower)
                )
            }
        }
    }
}
