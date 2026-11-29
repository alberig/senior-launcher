package com.seniorlauncher.data.model

import kotlinx.serialization.Serializable

/**
 * Tipo de contenido del mensaje de WhatsApp.
 */
@Serializable
enum class WhatsAppMessageMediaKind {
    NONE,
    PHOTO,
    AUDIO,
    VIDEO,
    STICKER,
    GIF
}

/**
 * Modelo inmutable para almacenar localmente los mensajes recibidos de WhatsApp.
 * - Máximo 20 mensajes persistidos.
 * - Caducan a los 7 días.
 * - Sin exposición en Logcat.
 */
@Serializable
data class StoredWhatsAppMessage(
    val id: String,
    val senderName: String,
    val text: String,
    val isGroup: Boolean,
    val groupTitle: String? = null,
    val mediaKind: WhatsAppMessageMediaKind = WhatsAppMessageMediaKind.NONE,
    val timestampMillis: Long,
    val notificationKey: String? = null,
    val canReplyDirectly: Boolean = false,
    val jid: String? = null,
    val lastSentReply: String? = null,
    val readTextCount: Int = 0,
    val isDismissed: Boolean = false,
    val lineTimestamps: List<Long> = emptyList(),
    val groupPhotoPath: String? = null
) {
    val isExpired: Boolean
        get() = (System.currentTimeMillis() - timestampMillis) > MAX_AGE_MILLIS

    companion object {
        const val MAX_MESSAGES = 20
        const val MAX_AGE_DAYS = 7L
        val MAX_AGE_MILLIS = MAX_AGE_DAYS * 24L * 60L * 60L * 1000L
    }
}
