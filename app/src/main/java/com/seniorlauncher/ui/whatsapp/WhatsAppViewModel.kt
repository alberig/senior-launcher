package com.seniorlauncher.ui.whatsapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.data.local.ContactRepository
import com.seniorlauncher.data.local.LauncherDataStore
import com.seniorlauncher.data.local.WhatsAppRepository
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.data.model.StoredWhatsAppMessage
import com.seniorlauncher.domain.MissedCallsReader
import com.seniorlauncher.domain.SeniorNotificationListener
import com.seniorlauncher.domain.SeniorTtsHelper
import com.seniorlauncher.domain.SpeechRecognitionHelper
import com.seniorlauncher.domain.SpeechState
import com.seniorlauncher.domain.WhatsAppNotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Estado UI de la pantalla simplificada de WhatsApp.
 */
data class WhatsAppUiState(
    val messages: List<StoredWhatsAppMessage> = emptyList(),
    val favoriteContacts: List<SeniorContact> = emptyList(),
    val otherContacts: List<SeniorContact> = emptyList(),
    val allowGroupReplyVoice: Boolean = false,
    val isNotificationServiceActive: Boolean = false,
    val activeReplyDialogMessage: StoredWhatsAppMessage? = null,
    val showNewMessageContactsDialog: Boolean = false,
    val showMicPermissionRationale: Boolean = false,
    val speechFeedbackMessage: String? = null,
    val activeComposeContact: SeniorContact? = null,
    val showOlderConversations: Boolean = false,
    val selectedArchivedMessageId: String? = null
)

class WhatsAppViewModel(
    private val whatsAppRepository: WhatsAppRepository,
    private val contactRepository: ContactRepository,
    private val dataStore: LauncherDataStore,
    private val ttsHelper: SeniorTtsHelper,
    val speechHelper: SpeechRecognitionHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(WhatsAppUiState())
    val uiState: StateFlow<WhatsAppUiState> = _uiState.asStateFlow()

    val speechState: StateFlow<SpeechState> = speechHelper.state
    val isSpeaking: StateFlow<Boolean> = ttsHelper.isSpeaking

    init {
        // Observar configuración para comprobar si se permiten respuestas en grupos
        viewModelScope.launch {
            dataStore.configFlow.collect { config ->
                _uiState.value = _uiState.value.copy(
                    allowGroupReplyVoice = config.allowGroupReplyByVoice
                )
            }
        }

        // Observar contactos favoritos
        viewModelScope.launch {
            contactRepository.contactsFlow.collect { contacts ->
                _uiState.value = _uiState.value.copy(favoriteContacts = contacts)
            }
        }

        // Observar otros contactos
        viewModelScope.launch {
            contactRepository.otherContactsFlow.collect { others ->
                _uiState.value = _uiState.value.copy(otherContacts = others)
            }
        }

        // Observar mensajes almacenados en repositorio local
        viewModelScope.launch {
            whatsAppRepository.messagesFlow.collect { msgs ->
                _uiState.value = _uiState.value.copy(messages = msgs)
            }
        }

        // Observar notificaciones entrantes de WhatsApp desde el servicio
        viewModelScope.launch {
            SeniorNotificationListener.latestWhatsAppActions.collect { actions ->
                for (action in actions) {
                    whatsAppRepository.insertFromReplyAction(action)
                }
            }
        }

        // Purgar mensajes o líneas técnicas residuales ("Esperando el mensaje...")
        viewModelScope.launch {
            whatsAppRepository.cleanTechnicalWaitingLines()
        }
    }

    /**
     * Lectura inteligente en voz alta (TTS) de un mensaje:
     * Si hay texto nuevo sin leer, lee únicamente lo nuevo. Si ya fue leído, lee todo.
     * Al terminar marca como leído.
     */
    fun speakMessage(message: StoredWhatsAppMessage) {
        val cleanSpeech = fun(raw: String): String {
            return raw
                .replace(Regex("""[💟❤️💖💕💌🎨🎬📷🎤🎥]"""), "")
                .replace("Envió un sticker", "te ha enviado una pegatina")
                .replace("Envió una foto", "te ha enviado una foto")
                .replace("Envió un audio", "te ha enviado un audio")
                .replace("Envió un vídeo", "te ha enviado un vídeo")
                .trim()
        }

        com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(
            whatsAppRepository.context,
            "MESSAGE_LISTENED",
            message.senderName.ifBlank { "WhatsApp" }
        )

        val allLines = message.text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val readCount = message.readTextCount
        val unreadLines = if (readCount in 1 until allLines.size) {
            allLines.drop(readCount)
        } else {
            emptyList()
        }

        // Formateador línea a línea para que el TTS lea con naturalidad
        // Si la línea es de ella ("Tú: hola"), lee "Tú dijiste: hola" o si toda la tarjeta es solo lo que ella envió
        val formatLinesForSpeech = { lines: List<String> ->
            lines.map { line ->
                if (line.startsWith("Tú:", ignoreCase = true) || line.startsWith("You:", ignoreCase = true)) {
                    val content = line.substringAfter(":").trim()
                    "Tú enviaste: ${cleanSpeech(content)}"
                } else if (message.isGroup && line.contains(":")) {
                    val author = line.substringBefore(":").trim()
                    val content = line.substringAfter(":").trim()
                    "$author dijo: ${cleanSpeech(content)}"
                } else {
                    cleanSpeech(line)
                }
            }.joinToString(". ")
        }

        val onlyOutgoingLines = allLines.isNotEmpty() && allLines.all {
            it.startsWith("Tú:", ignoreCase = true) || it.startsWith("You:", ignoreCase = true)
        }

        val senderKey = MissedCallsReader.phoneMatchKey(message.senderName)
        val jidKey = message.jid?.let { MissedCallsReader.phoneMatchKey(it) } ?: ""
        val matchedContact = (_uiState.value.favoriteContacts + _uiState.value.otherContacts).firstOrNull { contact ->
            contact.name.equals(message.senderName, ignoreCase = true) ||
            (senderKey.isNotEmpty() && MissedCallsReader.phoneMatchKey(contact.phone) == senderKey) ||
            (jidKey.isNotEmpty() && MissedCallsReader.phoneMatchKey(contact.phone) == jidKey)
        }
        val effectiveName = matchedContact?.name ?: message.senderName

        val speechText = if (unreadLines.isNotEmpty()) {
            val textToRead = formatLinesForSpeech(unreadLines)
            if (message.isGroup && !message.groupTitle.isNullOrBlank()) {
                "Nuevo mensaje en el grupo ${message.groupTitle}: $textToRead"
            } else {
                "Nuevo mensaje de $effectiveName: $textToRead"
            }
        } else if (onlyOutgoingLines) {
            val linesToRead = if (allLines.size > 3) allLines.takeLast(3) else allLines
            val textToRead = linesToRead.map {
                cleanSpeech(it.substringAfter(":").trim())
            }.joinToString(". ")
            "Tu último mensaje para $effectiveName: $textToRead"
        } else {
            // En conversaciones archivadas o ya leídas, para no abrumar a la persona mayor
            // leyendo semanas o decenas de mensajes acumulados, leemos únicamente los últimos 3 mensajes
            val maxLinesToRead = 3
            val linesToRead = if (allLines.size > maxLinesToRead) allLines.takeLast(maxLinesToRead) else allLines
            val textToRead = formatLinesForSpeech(linesToRead)
            val prefix = if (allLines.size > maxLinesToRead) "Últimos mensajes de la conversación" else "Conversación"
            if (message.isGroup && !message.groupTitle.isNullOrBlank()) {
                "$prefix en el grupo ${message.groupTitle}: $textToRead"
            } else {
                "$prefix con $effectiveName: $textToRead"
            }
        }

        ttsHelper.speak(speechText)
        viewModelScope.launch {
            whatsAppRepository.markAsRead(message.id)
        }
        // Descartar la notificación activa y marcar como leído en WhatsApp/Android
        SeniorNotificationListener.dismissWhatsAppNotification(
            key = message.notificationKey,
            senderName = if (message.isGroup) message.groupTitle else message.senderName
        )
    }

    fun stopSpeaking() {
        ttsHelper.stop()
    }

    /**
     * Inicia el diálogo de respuesta para un mensaje específico.
     */
    fun openReplyDialog(message: StoredWhatsAppMessage) {
        ttsHelper.stop()
        speechHelper.reset()
        _uiState.value = _uiState.value.copy(
            activeReplyDialogMessage = message,
            speechFeedbackMessage = null
        )
    }

    fun closeReplyDialog() {
        speechHelper.reset()
        _uiState.value = _uiState.value.copy(activeReplyDialogMessage = null)
    }

    /**
     * Inicia el dictado por voz.
     */
    fun startVoiceDictation() {
        speechHelper.startListening()
    }

    fun stopVoiceDictation() {
        speechHelper.stopListening()
    }

    /**
     * Muestra / oculta el diálogo explicativo del permiso de micrófono.
     */
    fun setMicPermissionRationale(show: Boolean) {
        _uiState.value = _uiState.value.copy(showMicPermissionRationale = show)
    }

    /**
     * Muestra / oculta el selector de contactos para iniciar un chat nuevo.
     */
    fun setNewMessageContactsDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showNewMessageContactsDialog = show)
    }

    /**
     * Inicia la composición de un mensaje nuevo hacia un contacto favorito directamente por voz
     * dentro de nuestra pantalla accesible, sin mandarlo bruscamente a WhatsApp.
     */
    fun startComposeForContact(contact: SeniorContact) {
        speechHelper.reset()
        _uiState.value = _uiState.value.copy(
            showNewMessageContactsDialog = false,
            activeComposeContact = contact,
            speechFeedbackMessage = null
        )
    }

    fun closeComposeDialog() {
        speechHelper.reset()
        _uiState.value = _uiState.value.copy(activeComposeContact = null)
    }

    /**
     * Envía un mensaje nuevo compuesto al contacto:
     * 1. Guarda el registro saliente localmente en la conversación.
     * 2. Lanza WhatsApp directamente en el chat del contacto con el texto precargado.
     */
    fun sendComposedMessage(
        context: android.content.Context,
        contact: SeniorContact,
        textToSend: String
    ) {
        viewModelScope.launch {
            whatsAppRepository.recordOutgoingMessage(contact.name, contact.phone, textToSend)
        }
        com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(
            context,
            "MESSAGE_SENT",
            "A: ${contact.name}"
        )
        closeComposeDialog()

        val digits = contact.phone.filter { it.isDigit() }
        val normalizedPhone = if (digits.length == 9 && !digits.startsWith("34")) "34$digits" else digits

        // Enviar con ACTION_VIEW y URL wa.me precargando el texto
        val encodedText = android.net.Uri.encode(textToSend)
        val uri = android.net.Uri.parse("https://api.whatsapp.com/send?phone=$normalizedPhone&text=$encodedText")
        val sendIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp")
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launched = runCatching {
            context.startActivity(sendIntent)
            true
        }.getOrDefault(false)

        if (!launched) {
            val fallbackUri = android.net.Uri.parse("https://wa.me/$normalizedPhone?text=$encodedText")
            val fallbackIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, fallbackUri).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallbackIntent) }
        }
    }

    /**
     * Envía la respuesta confirmada usando RemoteInput si la notificación está activa.
     * Si la notificación ya no está en la barra del sistema, se auto-corrige de forma seamless:
     * registra el mensaje y abre el chat del contacto directamente con el texto precargado,
     * sin mostrar nunca mensajes de error técnicos a la persona mayor.
     */
    fun sendConfirmedReply(
        context: android.content.Context,
        message: StoredWhatsAppMessage,
        replyText: String
    ): Boolean {
        val actions = SeniorNotificationListener.getActiveWhatsAppReplyActions()
        val msgSenderKey = MissedCallsReader.phoneMatchKey(message.senderName)
        val msgJidKey = message.jid?.let { MissedCallsReader.phoneMatchKey(it) } ?: ""

        val matchingAction = actions.find { it.notificationKey == message.notificationKey }
            ?: actions.find { action ->
                if (message.isGroup) {
                    val groupA = message.groupTitle?.replace("\u200E", "")?.replace("\u200F", "")?.trim()
                    val groupB = action.groupTitle?.replace("\u200E", "")?.replace("\u200F", "")?.trim()
                    action.isGroup && !groupA.isNullOrBlank() && groupA.equals(groupB, ignoreCase = true)
                } else {
                    if (action.isGroup) return@find false

                    val actionSenderKey = MissedCallsReader.phoneMatchKey(action.senderName)
                    val actionJidKey = action.jid?.let { MissedCallsReader.phoneMatchKey(it) } ?: ""

                    action.senderName.equals(message.senderName, ignoreCase = true) ||
                    (message.jid != null && action.jid == message.jid) ||
                    (msgSenderKey.isNotEmpty() && actionSenderKey.isNotEmpty() && msgSenderKey == actionSenderKey) ||
                    (msgJidKey.isNotEmpty() && actionJidKey.isNotEmpty() && msgJidKey == actionJidKey) ||
                    (msgSenderKey.isNotEmpty() && actionJidKey.isNotEmpty() && msgSenderKey == actionJidKey) ||
                    (msgJidKey.isNotEmpty() && actionSenderKey.isNotEmpty() && msgJidKey == actionSenderKey)
                }
            }

        if (matchingAction != null) {
            val sent = WhatsAppNotificationHelper.sendReply(context, matchingAction, replyText)
            if (sent) {
                // Cancelar la notificación después de confirmada y enviada y descartar avisos
                SeniorNotificationListener.dismissWhatsAppNotification(
                    key = matchingAction.notificationKey,
                    senderName = if (message.isGroup) message.groupTitle else message.senderName
                )
                // Conservar la conversación y registrar visualmente la respuesta enviada
                viewModelScope.launch {
                    whatsAppRepository.recordSentReply(message.id, replyText)
                }
                com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(
                    context,
                    "MESSAGE_SENT",
                    "A: ${message.senderName}"
                )
                closeReplyDialog()
                return true
            } else {
                com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(
                    context,
                    "MESSAGE_FAIL",
                    "Fallo reply directo a: ${message.senderName}"
                )
                com.seniorlauncher.domain.SeniorAnalyticsManager.sendAlert(
                    context,
                    "Fallo al enviar mensaje",
                    "No se pudo enviar la respuesta a ${message.senderName} desde Inicio Fácil."
                )
            }
        }

        // Si la notificación ya expiró o fue descartada del sistema Android:
        // Registramos la respuesta en el historial de Inicio Fácil
        viewModelScope.launch {
            whatsAppRepository.recordSentReply(message.id, replyText)
        }
        closeReplyDialog()

        // Si es un chat individual con teléfono/JID conocido, podemos abrir el chat con el texto precargado
        // Si es un grupo, NO abrimos la app de WhatsApp de golpe porque desorienta al mayor
        if (!message.isGroup) {
            val jid = message.jid
            val digits = if (jid != null && jid.contains("@s.whatsapp.net")) {
                jid.substringBefore("@")
            } else {
                message.senderName.filter { it.isDigit() }
            }
            val normalizedPhone = if (digits.length == 9 && !digits.startsWith("34")) "34$digits" else digits

            if (normalizedPhone.isNotBlank()) {
                val encodedText = android.net.Uri.encode(replyText)
                val uri = android.net.Uri.parse("https://api.whatsapp.com/send?phone=$normalizedPhone&text=$encodedText")
                val sendIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
                    setPackage("com.whatsapp")
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val launched = runCatching {
                    context.startActivity(sendIntent)
                    true
                }.getOrDefault(false)

                if (!launched) {
                    val fallbackUri = android.net.Uri.parse("https://wa.me/$normalizedPhone?text=$encodedText")
                    val fallbackIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, fallbackUri).apply {
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(fallbackIntent) }
                }
            }
        }
        return true
    }

    /**
     * Abre el chat o contenido multimedia específico (foto/sticker) lanzando el contentIntent
     * original de WhatsApp si la notificación aún está activa, o navegando directamente a la conversación.
     */
    fun openMessageInWhatsApp(context: android.content.Context, message: StoredWhatsAppMessage) {
        // 1. Intentar lanzar el contentIntent oficial de la notificación
        val actions = SeniorNotificationListener.getActiveWhatsAppReplyActions()
        val matchingAction = actions.find { it.notificationKey == message.notificationKey }
            ?: actions.find { it.senderName == message.senderName }

        if (matchingAction?.contentIntent != null) {
            val launched = runCatching {
                matchingAction.contentIntent.send()
                true
            }.getOrDefault(false)
            if (launched) {
                SeniorNotificationListener.dismissWhatsAppNotification(
                    key = message.notificationKey,
                    senderName = if (message.isGroup) message.groupTitle else message.senderName
                )
                viewModelScope.launch { whatsAppRepository.markAsRead(message.id) }
                return
            }
        }

        // 2. Si no hay contentIntent disponible, abrir la conversación directa por JID o número
        val jid = message.jid
        val targetPhone = if (jid != null && jid.contains("@s.whatsapp.net")) {
            jid.substringBefore("@")
        } else {
            val digits = message.senderName.filter { it.isDigit() }
            if (digits.length == 9 && !digits.startsWith("34")) "34$digits" else digits
        }

        if (targetPhone.isNotBlank()) {
            val directIntent = android.content.Intent().apply {
                setClassName("com.whatsapp", "com.whatsapp.Conversation")
                putExtra("jid", "$targetPhone@s.whatsapp.net")
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching {
                context.startActivity(directIntent)
                true
            }.getOrDefault(false)

            if (!launched) {
                com.seniorlauncher.domain.SystemAppLauncher.openMessagesOrWhatsApp(context)
            }
        } else {
            com.seniorlauncher.domain.SystemAppLauncher.openMessagesOrWhatsApp(context)
        }
    }

    /**
     * Alterna la visualización de conversaciones anteriores/archivadas.
     */
    fun toggleShowOlderConversations() {
        ttsHelper.stop()
        _uiState.value = _uiState.value.copy(
            showOlderConversations = !_uiState.value.showOlderConversations,
            selectedArchivedMessageId = null
        )
    }

    /**
     * Selecciona una conversación archivada específica para ver sus detalles o vuelve al listado compacto (id = null).
     */
    fun selectArchivedMessage(messageId: String?) {
        ttsHelper.stop()
        _uiState.value = _uiState.value.copy(selectedArchivedMessageId = messageId)
    }

    /**
     * Restaura una conversación quitada para volver a verla activa.
     */
    fun restoreConversation(messageId: String) {
        if (_uiState.value.selectedArchivedMessageId == messageId) {
            _uiState.value = _uiState.value.copy(selectedArchivedMessageId = null)
        }
        viewModelScope.launch {
            whatsAppRepository.unarchiveMessage(messageId)
        }
    }

    /**
     * Quita / archiva un mensaje de la vista activa y cancela la notificación activa en Android.
     * La conversación se mantiene en "Conversaciones anteriores".
     */
    fun dismissMessage(messageId: String) {
        val targetMessage = _uiState.value.messages.find { it.id == messageId }
        if (targetMessage != null) {
            SeniorNotificationListener.dismissWhatsAppNotification(
                key = targetMessage.notificationKey,
                senderName = if (targetMessage.isGroup) targetMessage.groupTitle else targetMessage.senderName
            )
        }
        viewModelScope.launch {
            whatsAppRepository.dismissMessage(messageId)
        }
    }

    /**
     * Elimina un mensaje definitivamente.
     */
    fun deleteMessage(messageId: String) {
        if (_uiState.value.selectedArchivedMessageId == messageId) {
            _uiState.value = _uiState.value.copy(selectedArchivedMessageId = null)
        }
        val targetMessage = _uiState.value.messages.find { it.id == messageId }
        if (targetMessage != null) {
            SeniorNotificationListener.dismissWhatsAppNotification(
                key = targetMessage.notificationKey,
                senderName = if (targetMessage.isGroup) targetMessage.groupTitle else targetMessage.senderName
            )
        }
        viewModelScope.launch {
            whatsAppRepository.deleteMessage(messageId)
        }
    }

    /**
     * Se llama al pulsar Atrás / Volver para salir de la pantalla de WhatsApp.
     * Archiva de forma limpia únicamente las conversaciones que el usuario ya leyó
     * para que no desaparezcan súbitamente delante de sus ojos mientras las estaba mirando.
     */
    fun onExitWhatsAppScreen() {
        ttsHelper.stop()
        viewModelScope.launch {
            whatsAppRepository.archiveReadMessagesOnExit()
        }
    }

    override fun onCleared() {
        super.onCleared()
        ttsHelper.shutdown()
        speechHelper.stopListening()
    }

    class Factory(
        private val whatsAppRepository: WhatsAppRepository,
        private val contactRepository: ContactRepository,
        private val dataStore: LauncherDataStore,
        private val ttsHelper: SeniorTtsHelper,
        private val speechHelper: SpeechRecognitionHelper
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WhatsAppViewModel(
                whatsAppRepository,
                contactRepository,
                dataStore,
                ttsHelper,
                speechHelper
            ) as T
        }
    }
}
