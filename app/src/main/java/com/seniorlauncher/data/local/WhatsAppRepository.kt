package com.seniorlauncher.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.data.model.StoredWhatsAppMessage
import com.seniorlauncher.data.model.WhatsAppMessageMediaKind
import com.seniorlauncher.domain.MissedCallsReader
import com.seniorlauncher.domain.WhatsAppReplyAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
class WhatsAppRepository(val context: Context) {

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

    suspend fun getUnreadMessages(): List<StoredWhatsAppMessage> {
        val list = messagesFlow.first()
        return list.filter { !it.isDismissed && it.readTextCount == 0 }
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
            val actionKey = MissedCallsReader.phoneMatchKey(action.senderName)
            val actionJidKey = action.jid?.let { MissedCallsReader.phoneMatchKey(it) } ?: ""

            // Intentar resolver el nombre del contacto si el remitente viene como número o si coincide por teléfono
            val allContacts = runCatching {
                val rawContacts = prefs[stringPreferencesKey("contacts_json")]
                val rawOthers = prefs[stringPreferencesKey("other_contacts_json")]
                val list1 = rawContacts?.let { json.decodeFromString<List<SeniorContact>>(it) }.orEmpty()
                val list2 = rawOthers?.let { json.decodeFromString<List<SeniorContact>>(it) }.orEmpty()
                list1 + list2
            }.getOrElse { emptyList() }

            val matchedContact = if (!action.isGroup) {
                allContacts.firstOrNull { contact ->
                    contact.name.equals(action.senderName, ignoreCase = true) ||
                    (actionKey.isNotEmpty() && MissedCallsReader.phoneMatchKey(contact.phone) == actionKey) ||
                    (actionJidKey.isNotEmpty() && MissedCallsReader.phoneMatchKey(contact.phone) == actionJidKey)
                }
            } else null

            val effectiveSenderName = if (matchedContact != null) {
                matchedContact.name
            } else {
                action.senderName
            }

            val existingIndex = nonExpired.indexOfFirst {
                if (action.isGroup) {
                    val prevGroup = it.groupTitle?.replace("\u200E", "")?.replace("\u200F", "")?.trim()
                    it.isGroup && prevGroup.equals(cleanActionGroup, ignoreCase = true)
                } else {
                    val prevKey = MissedCallsReader.phoneMatchKey(it.senderName)
                    val prevJidKey = it.jid?.let { jid -> MissedCallsReader.phoneMatchKey(jid) } ?: ""
                    !it.isGroup && (
                        (action.jid != null && it.jid == action.jid) ||
                        (it.senderName.equals(action.senderName, ignoreCase = true)) ||
                        (matchedContact != null && it.senderName.equals(matchedContact.name, ignoreCase = true)) ||
                        (actionKey.isNotEmpty() && prevKey.isNotEmpty() && prevKey == actionKey) ||
                        (actionJidKey.isNotEmpty() && prevJidKey.isNotEmpty() && prevJidKey == actionJidKey)
                    )
                }
            }

            // Para grupos o mensajes múltiples de MessagingStyle:
            // Si la acción trae la lista completa de mensajes (allMessages), incorporamos los mensajes nuevos
            val incomingItems = if (action.allMessages.isNotEmpty()) {
                action.allMessages
            } else {
                listOf(
                    com.seniorlauncher.domain.WhatsAppChatMessageItem(
                        senderName = action.senderName,
                        text = action.messageText,
                        timestampMillis = action.postTime.takeIf { it > 0 } ?: now
                    )
                )
            }

            fun formatLine(sender: String, msgTxt: String): String {
                return if (action.isGroup && sender.isNotBlank() && !msgTxt.startsWith("$sender:")) {
                    "$sender: ${msgTxt.trim()}"
                } else {
                    msgTxt.trim()
                }
            }

            val postTime = action.postTime.takeIf { it > 0 } ?: now

            val newMessage = if (existingIndex >= 0) {
                val previous = nonExpired[existingIndex]
                val previousLines = previous.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                
                var runningText = previous.text
                var runningStamps = if (previous.lineTimestamps.size == previousLines.size) {
                    previous.lineTimestamps
                } else {
                    List(previousLines.size) { previous.timestampMillis }
                }

                for (item in incomingItems) {
                    val line = formatLine(item.senderName, item.text)
                    val currentLines = runningText.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val isDuplicate = runningText == line ||
                            currentLines.contains(line) ||
                            currentLines.any { it.endsWith(item.text.trim()) }

                    if (!isDuplicate) {
                        runningText = if (runningText.isBlank()) line else "$runningText\n$line"
                        runningStamps = runningStamps + (item.timestampMillis.takeIf { it > 0 } ?: postTime)
                    }
                }

                previous.copy(
                    senderName = effectiveSenderName,
                    text = runningText,
                    mediaKind = mediaKind,
                    timestampMillis = maxOf(previous.timestampMillis, postTime),
                    notificationKey = action.notificationKey,
                    canReplyDirectly = true,
                    jid = action.jid ?: previous.jid,
                    groupTitle = cleanActionGroup ?: previous.groupTitle,
                    isDismissed = false,
                    lineTimestamps = runningStamps,
                    groupPhotoPath = action.groupPhotoPath ?: previous.groupPhotoPath
                )
            } else {
                val linesList = mutableListOf<String>()
                val stampsList = mutableListOf<Long>()
                for (item in incomingItems) {
                    val line = formatLine(item.senderName, item.text)
                    if (!linesList.contains(line)) {
                        linesList.add(line)
                        stampsList.add(item.timestampMillis.takeIf { it > 0 } ?: postTime)
                    }
                }
                val combined = linesList.joinToString("\n")

                StoredWhatsAppMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = effectiveSenderName,
                    text = combined,
                    isGroup = action.isGroup,
                    groupTitle = cleanActionGroup,
                    mediaKind = mediaKind,
                    timestampMillis = postTime,
                    notificationKey = action.notificationKey,
                    canReplyDirectly = true,
                    jid = action.jid,
                    isDismissed = false,
                    lineTimestamps = stampsList,
                    groupPhotoPath = action.groupPhotoPath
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
            com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(
                context,
                "MESSAGE_RECEIVED",
                newMessage.senderName.ifBlank { "WhatsApp" }
            )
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
            val replyNow = System.currentTimeMillis()

            val updated = currentList.map { msg ->
                if (msg.id == messageId) {
                    val prevLines = msg.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val baseStamps = if (msg.lineTimestamps.size == prevLines.size) {
                        msg.lineTimestamps
                    } else {
                        List(prevLines.size) { msg.timestampMillis }
                    }
                    val combinedText = if (msg.text.isBlank()) {
                        replyLine
                    } else {
                        "${msg.text.trim()}\n$replyLine"
                    }
                    val updatedStamps = if (msg.text.isBlank()) {
                        listOf(replyNow)
                    } else {
                        baseStamps + replyNow
                    }
                    msg.copy(
                        text = combinedText,
                        lastSentReply = sentText,
                        timestampMillis = replyNow,
                        lineTimestamps = updatedStamps,
                        mediaKind = WhatsAppMessageMediaKind.NONE,
                        isDismissed = false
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
            val replyLine = "Tú: ${sentText.trim()}"

            val updatedItem = if (existingIndex >= 0) {
                val prev = currentList[existingIndex]
                val prevLines = prev.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                val prevText = prev.text.trim()
                val isBlankOrStarting = prevText.isBlank() || prevText == "Conversación iniciada"
                val newText = when {
                    isBlankOrStarting -> replyLine
                    else -> "$prevText\n$replyLine"
                }
                val baseStamps = if (prev.lineTimestamps.size == prevLines.size) {
                    prev.lineTimestamps
                } else {
                    List(prevLines.size) { prev.timestampMillis }
                }
                val newStamps = if (isBlankOrStarting) {
                    listOf(now)
                } else {
                    baseStamps + now
                }
                prev.copy(
                    text = newText,
                    lastSentReply = sentText,
                    timestampMillis = now,
                    jid = jid,
                    isDismissed = false,
                    lineTimestamps = newStamps
                )
            } else {
                StoredWhatsAppMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = recipientName,
                    text = replyLine,
                    isGroup = false,
                    timestampMillis = now,
                    jid = jid,
                    lastSentReply = sentText,
                    isDismissed = false,
                    lineTimestamps = listOf(now)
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

            val allContacts = runCatching {
                val rawContacts = prefs[stringPreferencesKey("contacts_json")]
                val rawOthers = prefs[stringPreferencesKey("other_contacts_json")]
                val list1 = rawContacts?.let { json.decodeFromString<List<SeniorContact>>(it) }.orEmpty()
                val list2 = rawOthers?.let { json.decodeFromString<List<SeniorContact>>(it) }.orEmpty()
                list1 + list2
            }.getOrElse { emptyList() }

            // Primero limpiamos líneas técnicas y normalizamos títulos de grupos
            val cleanedList = currentList.mapNotNull { msg ->
                val matchingContact = if (!msg.isGroup) {
                    val sKey = MissedCallsReader.phoneMatchKey(msg.senderName)
                    val jKey = msg.jid?.let { MissedCallsReader.phoneMatchKey(it) } ?: ""
                    allContacts.firstOrNull { contact ->
                        contact.name.equals(msg.senderName, ignoreCase = true) ||
                        (sKey.isNotEmpty() && MissedCallsReader.phoneMatchKey(contact.phone) == sKey) ||
                        (jKey.isNotEmpty() && MissedCallsReader.phoneMatchKey(contact.phone) == jKey)
                    }
                } else null

                val resolvedSenderName = matchingContact?.name ?: msg.senderName
                val filteredLines = msg.text.lines()
                    .map { it.trim() }
                    .filter { line ->
                        val lower = line.lowercase()
                        !lower.contains("esperando el mensaje") &&
                            !lower.contains("waiting for this message") &&
                            line != "Conversación iniciada"
                    }
                val resolvedText = if (filteredLines.isEmpty()) {
                    if (!msg.lastSentReply.isNullOrBlank()) {
                        "Tú: ${msg.lastSentReply.trim()}"
                    } else {
                        null
                    }
                } else {
                    filteredLines.joinToString("\n")
                }

                if (resolvedText == null) {
                    null
                } else {
                    val normalizedGroup = if (msg.isGroup) {
                        msg.groupTitle?.replace(Regex("""\s*\(\d+\s+mensajes?\)\s*""", RegexOption.IGNORE_CASE), "")?.trim()
                    } else msg.groupTitle
                    msg.copy(
                        senderName = resolvedSenderName,
                        text = resolvedText,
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
     * Archiva todas las conversaciones que ya fueron leídas o respondidas (readTextCount >= lineCount)
     * únicamente al salir de la pantalla de WhatsApp (pulsar Volver / Atrás).
     * Esto evita que una tarjeta desaparezca de la pantalla mientras la persona mayor aún la está mirando.
     */
    suspend fun archiveReadMessagesOnExit() {
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON] ?: return@edit
            val currentList = runCatching {
                json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
            }.getOrElse { emptyList() }

            var modified = false
            val updated = currentList.map { msg ->
                val lines = msg.text.lines().filter { it.isNotBlank() }
                val lineCount = lines.size
                val lastLineIsOutgoing = lines.lastOrNull()?.let {
                    it.startsWith("Tú:", ignoreCase = true) || it.startsWith("You:", ignoreCase = true)
                } ?: false

                // Si el último mensaje fue enviado por el usuario, queremos que permanezca en recientes
                // visible para que el mayor vea que su mensaje se envió y está en curso la conversación.
                // Solo se archiva automáticamente al salir si el último mensaje fue entrante y ya se leyó por completo.
                val isFullyRead = !lastLineIsOutgoing && msg.readTextCount >= lineCount && lineCount > 0
                if (isFullyRead && !msg.isDismissed) {
                    modified = true
                    msg.copy(isDismissed = true)
                } else {
                    msg
                }
            }

            if (modified) {
                prefs[Keys.STORED_MESSAGES_JSON] = json.encodeToString(updated)
            }
        }
    }

    /**
     * Marca como quitada/archivada una conversación a partir de la clave de notificación o nombre del grupo/remitente.
     * Se usa para sincronizar automáticamente el estado cuando la notificación desaparece del sistema o se lee.
     */
    suspend fun dismissByNotificationKeyOrSender(key: String?, senderOrGroupName: String?) {
        if (key.isNullOrBlank() && senderOrGroupName.isNullOrBlank()) return
        context.launcherDataStore.edit { prefs ->
            val rawJson = prefs[Keys.STORED_MESSAGES_JSON] ?: return@edit
            val currentList = runCatching {
                json.decodeFromString<List<StoredWhatsAppMessage>>(rawJson)
            }.getOrElse { emptyList() }

            val cleanTarget = senderOrGroupName?.replace("\u200E", "")?.replace("\u200F", "")?.trim()
            var modified = false
            val updated = currentList.map { msg ->
                val matchesKey = key != null && msg.notificationKey == key
                val matchesGroup = msg.isGroup && cleanTarget != null &&
                        msg.groupTitle?.replace("\u200E", "")?.replace("\u200F", "")?.trim().equals(cleanTarget, ignoreCase = true)
                val matchesSender = !msg.isGroup && cleanTarget != null &&
                        msg.senderName.equals(cleanTarget, ignoreCase = true)

                if ((matchesKey || matchesGroup || matchesSender) && !msg.isDismissed) {
                    modified = true
                    val lineCount = msg.text.lines().filter { it.isNotBlank() }.size
                    msg.copy(isDismissed = true, readTextCount = lineCount)
                } else {
                    msg
                }
            }

            if (modified) {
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
