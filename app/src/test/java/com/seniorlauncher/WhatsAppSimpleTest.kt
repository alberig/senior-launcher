package com.seniorlauncher

import com.seniorlauncher.data.local.WhatsAppRepository
import com.seniorlauncher.data.model.StoredWhatsAppMessage
import com.seniorlauncher.data.model.WhatsAppMessageMediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppSimpleTest {

    @Test
    fun detectMediaKind_identifiesPhoto() {
        val kind1 = WhatsAppRepository.detectMediaKind("📷 Foto")
        val kind2 = WhatsAppRepository.detectMediaKind("Te mando una imagen de las flores")
        assertEquals(WhatsAppMessageMediaKind.PHOTO, kind1)
        assertEquals(WhatsAppMessageMediaKind.PHOTO, kind2)
    }

    @Test
    fun detectMediaKind_identifiesAudio() {
        val kind1 = WhatsAppRepository.detectMediaKind("🎤 Mensaje de voz (0:15)")
        val kind2 = WhatsAppRepository.detectMediaKind("Escucha este audio por favor")
        assertEquals(WhatsAppMessageMediaKind.AUDIO, kind1)
        assertEquals(WhatsAppMessageMediaKind.AUDIO, kind2)
    }

    @Test
    fun detectMediaKind_identifiesVideo() {
        val kind = WhatsAppRepository.detectMediaKind("🎥 Vídeo familiar")
        assertEquals(WhatsAppMessageMediaKind.VIDEO, kind)
    }

    @Test
    fun detectMediaKind_plainText() {
        val kind = WhatsAppRepository.detectMediaKind("Hola mamá, ¿cómo estás hoy?")
        assertEquals(WhatsAppMessageMediaKind.NONE, kind)
    }

    @Test
    fun messageExpiration_after7Days() {
        val now = System.currentTimeMillis()
        val recentMessage = StoredWhatsAppMessage(
            id = "1",
            senderName = "Hija",
            text = "Hola",
            isGroup = false,
            timestampMillis = now - 1000L
        )
        assertFalse(recentMessage.isExpired)

        val oldMessage = StoredWhatsAppMessage(
            id = "2",
            senderName = "Hijo",
            text = "Mensaje antiguo",
            isGroup = false,
            timestampMillis = now - (8L * 24L * 60L * 60L * 1000L)
        )
        assertTrue(oldMessage.isExpired)
    }
}
