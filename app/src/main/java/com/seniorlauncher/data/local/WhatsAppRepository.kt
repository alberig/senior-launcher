package com.seniorlauncher.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.seniorlauncher.data.model.StoredWhatsAppMessage
import com.seniorlauncher.data.model.WhatsAppMessageMediaKind
import com.seniorlauncher.domain.WhatsAppReplyAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Repositorio local de mensajes simplificados de WhatsApp.
 *
 * Requisitos estrictos de diseño y privacidad:
 * 1. Máximo 20 mensajes persistidos.
 * 2. Purga automática de mensajes con antigüedad superior a 7 días.
 * 3. Cero registros en Logcat (prohibido loggear remitentes, textos o audios).
 * 4. Métodos para insertar desde notificaciones, marcar y eliminar tras respuesta.
 */
class WhatsAppRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private object Keys {
        val STORED_MESSAGES_JSON = stringPreferencesKey("stored_whatsapp_messages_json")
    }

    /**
     * Flujo reactivo con la lista de mensajes ordenados del más reciente al más antiguo.
     * Filtra automáticamente mensajes caducados (> 7 días) al ser leídos.
     */
    val messagesFlow: Flow<List<StoredWhatsAppMessage>> = context.launcherDataStore.data.map { prefs ->
        val rawJson = prefs[Keys.STORED_MESSAGES_JSON] ?: return@map emptyList()
        val parsed = runCatching {
            json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
        }.getOrElse { emptyList() }

        val now = System.currentTimeMillis()
        parsed.filter { (now - it.timestampMillis) <= StoredWhatsAppMessage.MAX_AGE_MILLIS }
            .sortedByDescending { it.timestampMillis }
            .take(StoredWhatsAppMessage.MAX_MESSAGES)
    }

    /**
     * Inserta un nuevo mensaje capturado de una notificación activa de WhatsApp.
     * Evita duplicados idénticos en ventanas de tiempo cortas y mantiene el tope de 20 mensajes.
     */
    suspend fun insertFromReplyAction(action: WhatsAppReplyAction) {
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON]
            val currentList = if (!rawJson.isNullOrEmpty()) {
                runCatching {
                    json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
                }.getOrElse { emptyList() }
            } else {
                emptyList()
            }

            val now = System.currentTimeMillis()
            // Purgar caducados
            val nonExpired = currentList.filter { (now - it.timestampMillis) <= StoredWhatsAppMessage.MAX_AGE_MILLIS }

            // Evitar duplicar exactamente el mismo mensaje recibido por la misma notificación
            val exists = nonExpired.any {
                it.notificationKey == action.notificationKey &&
                        it.senderName == action.senderName &&
                        it.text == action.messageText
            }
            if (exists) return@edit

            // Si el remitente es "Tú" o "You", es una confirmación de respuesta enviada, no un mensaje entrante
            if (action.senderName.equals("Tú", ignoreCase = true) || action.senderName.equals("You", ignoreCase = true)) {
                return@edit
            }

            // Ignorar mensajes técnicos temporales del cifrado de WhatsApp ("Esperando el mensaje. Esto puede tomar tiempo.")
            val lowerIncoming = action.messageText.lowercase()
            if (lowerIncoming.contains("esperando el mensaje") || lowerIncoming.contains("waiting for this message")) {
                return@edit
            }

            val mediaKind = detectMediaKind(action.messageText)

            // Si ya existe un hilo previo para este remitente (o grupo), actualizamos la conversación
            // unificándola en una sola tarjeta con el texto más reciente acumulado
            val cleanActionGroup = action.groupTitle?.replace("\u200E", "")?.replace("\u200F", "")?.trim()
            val existingIndex = nonExpired.indexOfFirst {
                if (action.isGroup) {
                    val prevGroup = it.groupTitle?.replace("\u200E", "")?.replace("\u200F", "")?.trim()
                    it.isGroup && prevGroup.equals(cleanActionGroup, ignoreCase = true)
                } else {
                    !it.isGroup && (
                        (action.jid != null && it.jid == action.jid) ||
                        (it.senderName.equals(action.senderName, ignoreCase = true))
                    )
                }
            }

            // Para grupos, prefijar el nombre del remitente si la línea no lo incluye ya
            // Ej: "Robert: Pero Vd quien es"
            val formattedIncomingText = if (action.isGroup && action.senderName.isNotBlank() && !action.messageText.startsWith("${action.senderName}:")) {
                "${action.senderName}: ${action.messageText.trim()}"
            } else {
                action.messageText.trim()
            }

            val newMessage = if (existingIndex >= 0) {
                val previous = nonExpired[existingIndex]
                val previousLines = previous.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                val newIncoming = formattedIncomingText
                
                // Si la línea entrante ya es la última o ya está en las líneas existentes, no repetirla
                val combinedText = when {
                    previous.text == newIncoming -> previous.text
                    previousLines.contains(newIncoming) -> previous.text
                    previousLines.any { it.endsWith(action.messageText.trim()) } -> previous.text
                    else -> "${previous.text}\n$newIncoming"
                }
                previous.copy(
                    senderName = action.senderName,
                    text = combinedText,
                    mediaKind = mediaKind,
                    timestampMillis = action.postTime.takeIf { it > 0 } ?: now,
                    notificationKey = action.notificationKey,
                    canReplyDirectly = true,
                    jid = action.jid ?: previous.jid,
                    groupTitle = cleanActionGroup ?: previous.groupTitle,
                    isDismissed = false
                )
            } else {
                StoredWhatsAppMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = action.senderName,
                    text = formattedIncomingText,
                    isGroup = action.isGroup,
                    groupTitle = cleanActionGroup,
                    mediaKind = mediaKind,
                    timestampMillis = action.postTime.takeIf { it > 0 } ?: now,
                    notificationKey = action.notificationKey,
                    canReplyDirectly = true,
                    jid = action.jid,
                    isDismissed = false
                )
            }

            val filteredList = if (existingIndex >= 0) {
                nonExpired.toMutableList().apply { removeAt(existingIndex) }
            } else {
                nonExpired
            }

            val updated = (listOf(newMessage) + filteredList)
                .sortedByDescending { it.timestampMillis }
                .take(StoredWhatsAppMessage.MAX_MESSAGES)

            prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(updated)
        }
    }

    /**
     * Registra una respuesta enviada por el usuario en la conversación correspondiente,
     * conservando la tarjeta e intercalando la respuesta en el texto de la conversación
     * como "Tú: [texto enviado]".
     */
    suspend fun recordSentReply(messageId: String, sentText: String) {
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON] ?: return@edit
            val currentList = runCatching {
                json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
            }.getOrElse { emptyList() }

            val replyLine = "Tú: ${sentText.trim()}"

            val updated = currentList.map { msg ->
                if (msg.id == messageId) {
                    val combinedText = if (msg.text.isBlank()) {
                        replyLine
                    } else {
                        "${msg.text.trim()}\n$replyLine"
                    }
                    msg.copy(
                        text = combinedText,
                        lastSentReply = sentText,
                        timestampMillis = System.currentTimeMillis()
                    )
                } else {
                    msg
                }
            }
            prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(updated)
        }
    }

    /**
     * Registra un mensaje saliente creado directamente desde "+ Nuevo mensaje" para un contacto.
     */
    suspend fun recordOutgoingMessage(recipientName: String, phone: String, sentText: String) {
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON]
            val currentList = if (!rawJson.isNullOrEmpty()) {
                runCatching {
                    json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
                }.getOrElse { emptyList() }
            } else {
                emptyList()
            }

            val digits = phone.filter { it.isDigit() }
            val normalizedPhone = if (digits.length == 9 && !digits.startsWith("34")) "34$digits" else digits
            val jid = "$normalizedPhone@s.whatsapp.net"

            val existingIndex = currentList.indexOfFirst {
                !it.isGroup && ((it.jid != null && it.jid == jid) || it.senderName == recipientName)
            }

            val now = System.currentTimeMillis()
            val updatedItem = if (existingIndex >= 0) {
                currentList[existingIndex].copy(
                    lastSentReply = sentText,
                    timestampMillis = now,
                    jid = jid,
                    isDismissed = false
                )
            } else {
                StoredWhatsAppMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = recipientName,
                    text = "Conversación iniciada",
                    isGroup = false,
                    timestampMillis = now,
                    jid = jid,
                    lastSentReply = sentText,
                    isDismissed = false
                )
            }

            val filtered = if (existingIndex >= 0) {
                currentList.toMutableList().apply { removeAt(existingIndex) }
            } else {
                currentList
            }

            val result = (listOf(updatedItem) + filtered).take(StoredWhatsAppMessage.MAX_MESSAGES)
            prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(result)
        }
    }

    /**
     * Limpia y unifica grupos duplicados causados por contadores variables en el título.
     */
    suspend fun cleanTechnicalWaitingLines() {
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON] ?: return@edit
            val currentList = runCatching {
                json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
            }.getOrElse { emptyList() }

            // Primero limpiamos líneas técnicas y normalizamos títulos de grupos
            val cleanedList = currentList.mapNotNull { msg ->
                val filteredLines = msg.text.lines()
                    .map { it.trim() }
                    .filter { line ->
                        val lower = line.lowercase()
                        !lower.contains("esperando el mensaje") && !lower.contains("waiting for this message")
                    }
                if (filteredLines.isEmpty()) {
                    null
                } else {
                    val normalizedGroup = if (msg.isGroup) {
                        msg.groupTitle?.replace(Regex("""\s*\(\d+\s+mensajes?\)\s*""", RegexOption.IGNORE_CASE), "")?.trim()
                    } else msg.groupTitle
                    msg.copy(
                        text = filteredLines.joinToString("\n"),
                        groupTitle = normalizedGroup
                    )
                }
            }

            // Segundo unificamos tarjetas que pertenezcan al mismo grupo
            val mergedList = mutableListOf<StoredWhatsAppMessage>()
            for (msg in cleanedList) {
                val existingIndex = mergedList.indexOfFirst {
                    if (msg.isGroup) {
                        it.isGroup && it.groupTitle == msg.groupTitle
                    } else {
                        !it.isGroup && ((msg.jid != null && it.jid == msg.jid) || it.senderName == msg.senderName)
                    }
                }
                if (existingIndex >= 0) {
                    val existing = mergedList[existingIndex]
                    val existingLines = existing.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val newLines = msg.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val combinedLines = (existingLines + newLines).distinct()
                    mergedList[existingIndex] = existing.copy(
                        text = combinedLines.joinToString("\n"),
                        timestampMillis = maxOf(existing.timestampMillis, msg.timestampMillis)
                    )
                } else {
                    mergedList.add(msg)
                }
            }

            prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(mergedList)
        }
    }

    /**
     * Marca un mensaje como leído (registrando cuántas líneas o caracteres ya escuchó/leyó el usuario).
     */
    suspend fun markAsRead(id: String) {
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON] ?: return@edit
            val currentList = runCatching {
                json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
            }.getOrElse { emptyList() }

            val index = currentList.indexOfFirst { it.id == id }
            if (index >= 0) {
                val target = currentList[index]
                val lineCount = target.text.lines().filter { it.isNotBlank() }.size
                val updated = currentList.toMutableList()
                updated[index] = target.copy(readTextCount = lineCount)
                prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(updated)
            }
        }
    }

    /**
     * Marca un mensaje como quitado/archivado por el usuario (oculto de la lista de activos pero consultable en anteriores).
     */
    suspend fun dismissMessage(id: String) {
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON] ?: return@edit
            val currentList = runCatching {
                json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
            }.getOrElse { emptyList() }

            val index = currentList.indexOfFirst { it.id == id }
            if (index >= 0) {
                val target = currentList[index]
                val lineCount = target.text.lines().filter { it.isNotBlank() }.size
                val updated = currentList.toMutableList()
                updated[index] = target.copy(
                    isDismissed = true,
                    readTextCount = lineCount
                )
                prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(updated)
            }
        }
    }

    /**
     * Restaura una conversación archivada para que vuelva a mostrarse en la pantalla principal.
     */
    suspend fun unarchiveMessage(id: String) {
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON] ?: return@edit
            val currentList = runCatching {
                json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
            }.getOrElse { emptyList() }

            val index = currentList.indexOfFirst { it.id == id }
            if (index >= 0) {
                val target = currentList[index]
                val updated = currentList.toMutableList()
                updated[index] = target.copy(isDismissed = false)
                prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(updated)
            }
        }
    }

    /**
     * Elimina un mensaje por su ID definitivamente.
     */
    suspend fun deleteMessage(id: String) {
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON] ?: return@edit
            val currentList = runCatching {
                json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
            }.getOrElse { emptyList() }

            val updated = currentList.filterNot { it.id == id }
            prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(updated)
        }
    }

    /**
     * Reemplaza la lista completa de mensajes almacenados (utilizado para restaurar backup).
     */
    suspend fun restoreMessages(messages: List<StoredWhatsAppMessage>) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(messages)
        }
    }

    /**
     * Vacía todos los mensajes almacenados.
     */
    suspend fun clearAll() {
        context.launcherDataStore.edit { prefs ->
            prefs.remove(Keys.STORED_MESSAGES_JSON)
        }
    }

    companion object {
        /**
         * Detecta si el texto del mensaje indica contenido multimedia según los patrones habituales
         * de notificación de WhatsApp en español e inglés.
         */
        fun detectMediaKind(text: String): WhatsAppMessageMediaKind {
            val lower = text.lowercase().trim()
            return when {
                lower.contains("📷") || lower.contains("foto") || lower.contains("photo") || lower.contains("imagen") ->
                    WhatsAppMessageMediaKind.PHOTO
                lower.contains("🎤") || lower.contains("audio") || lower.contains("mensaje de voz") || lower.contains("voice message") ->
                    WhatsAppMessageMediaKind.AUDIO
                lower.contains("🎥") || lower.contains("video") || lower.contains("vídeo") ->
                    WhatsAppMessageMediaKind.VIDEO
                lower.contains("sticker") || lower.contains("pegatina") || lower.contains("figurita") ->
                    WhatsAppMessageMediaKind.STICKER
                lower.contains("gif") || lower.contains("animación") || lower.contains("animacion") ->
                    WhatsAppMessageMediaKind.GIF
                else -> WhatsAppMessageMediaKind.NONE
            }
        }
    }
}
