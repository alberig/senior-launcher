package com.seniorlauncher.domain

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.service.notification.StatusBarNotification
import android.util.Log
import java.io.File
import java.io.FileOutputStream

/**
 * Mensaje individual extraído de una notificación de chat (compatible con MessagingStyle).
 */
data class WhatsAppChatMessageItem(
    val senderName: String,
    val text: String,
    val timestampMillis: Long
)

/**
 * Datos extraídos de una acción de respuesta directa de WhatsApp.
 */
data class WhatsAppReplyAction(
    val notificationKey: String,
    val senderName: String,
    val messageText: String,
    val isGroup: Boolean,
    val groupTitle: String?,
    val pendingIntent: PendingIntent,
    val remoteInput: RemoteInput,
    val postTime: Long,
    val jid: String? = null,
    val contentIntent: PendingIntent? = null,
    val markAsReadPendingIntent: PendingIntent? = null,
    val allMessages: List<WhatsAppChatMessageItem> = emptyList(),
    val groupPhotoPath: String? = null
)

/**
 * Helper para inspeccionar, extraer y ejecutar respuestas a notificaciones de WhatsApp
 * mediante la API oficial de Android RemoteInput.
 */
object WhatsAppNotificationHelper {

    private const val TAG = "WhatsAppReplyHelper"
    val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")

    /**
     * Canales de sistema y servicios de WhatsApp que NO representan mensajes de chat.
     * IMPORTANTE: No incluir "silent_notifications" genérico ni canales dinámicos como "silent_notifications_42"
     * porque WhatsApp los usa para chats y grupos silenciados por el usuario.
     */
    private val IGNORED_CHANNEL_IDS = setOf(
        "chat_history_backup@1",
        "failure_notifications@1",
        "media_playback@1",
        "other_notifications@1",
        "sending_media@1",
        "critical_app_alerts@1",
        "silent_notifications@1"
    )

    /**
     * Identifica si una notificación de WhatsApp corresponde a una llamada entrante (VOIP / Call)
     * en curso (está sonando el teléfono).
     */
    fun isIncomingCallNotification(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName ?: return false
        if (pkg !in WHATSAPP_PACKAGES) return false
        val notification = sbn.notification ?: return false

        // En Android, las llamadas entrantes usan categoría CATEGORY_CALL o fullScreenIntent
        val category = notification.category
        if (category == Notification.CATEGORY_CALL) return true

        // O usan un canal específico de llamadas
        val channelId = notification.channelId.orEmpty().lowercase()
        if (channelId.contains("call") || channelId.contains("voip")) return true

        // O tienen un fullScreenIntent (pantalla de timbrado)
        if (notification.fullScreenIntent != null) return true

        // O en las acciones tienen contestar / rechazar llamadas (excluyendo RemoteInput "Responder" de mensajes de chat)
        val actions = notification.actions
        if (actions != null && actions.isNotEmpty()) {
            val hasCallAction = actions.any { action ->
                val title = action.title?.toString().orEmpty()
                val hasRemoteInput = !action.remoteInputs.isNullOrEmpty()
                isCallActionTitle(title, hasRemoteInput)
            }
            if (hasCallAction) return true
        }

        return false
    }

    internal fun isCallActionTitle(rawTitle: String, hasRemoteInput: Boolean): Boolean {
        if (hasRemoteInput) return false
        val title = rawTitle.lowercase().trim()
        return title.contains("contestar") ||
            title.contains("rechazar") ||
            title.contains("colgar") ||
            title.contains("answer") ||
            title.contains("decline")
    }

    /**
     * Identifica si una notificación de WhatsApp corresponde a una llamada perdida (Missed Call).
     */
    fun isMissedCallNotification(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName ?: return false
        if (pkg !in WHATSAPP_PACKAGES) return false
        val notification = sbn.notification ?: return false

        if (notification.category == Notification.CATEGORY_MISSED_CALL) return true

        val extras = notification.extras ?: return false
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val combined = "$title $text".lowercase()

        return combined.contains("llamada perdida") ||
                combined.contains("llamadas perdidas") ||
                combined.contains("videollamada perdida") ||
                combined.contains("missed call") ||
                combined.contains("missed group call")
    }

    /**
     * Determina si una notificación de WhatsApp corresponde realmente a un mensaje de chat entrante.
     * Descarta notificaciones técnicas/de servicio (ej: copias de seguridad de Google Drive,
     * reproducción de audio, enviando multimedia, etc.).
     */
    fun isChatMessageNotification(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName ?: return false
        if (pkg !in WHATSAPP_PACKAGES) return false

        val notification = sbn.notification ?: return false
        val flags = notification.flags

        // Ignorar servicios en primer plano y resúmenes de grupo
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return false
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false

        // Ignorar canales del sistema/servicio conocidos
        val channelId = notification.channelId.orEmpty()
        if (channelId in IGNORED_CHANNEL_IDS) return false

        // Si la categoría de Android viene definida y no es de mensaje/llamada (ej: servicio)
        val category = notification.category
        if (category != null && category == Notification.CATEGORY_SERVICE) return false

        // Comprobar si tiene acción de respuesta directa (RemoteInput)
        // En Android, los mensajes reales de chat de WhatsApp siempre exponen una acción con RemoteInput
        val actions = notification.actions ?: return false
        val hasRemoteInput = actions.any { action ->
            action.remoteInputs?.any { it.resultKey.isNotBlank() } == true
        }
        if (!hasRemoteInput) return false

        // Extraer texto o mensajes de MessagingStyle
        val extras = notification.extras ?: return false
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (title.isEmpty() && text.isEmpty() && (messages == null || messages.isEmpty())) return false

        return true
    }

    /**
     * Extrae todos los mensajes de chat contenidos en una notificación de WhatsApp.
     * Si la notificación usa NotificationCompat.MessagingStyle (android.messages),
     * devuelve la lista completa de mensajes recibidos (remitente, texto y marca de tiempo).
     */
    fun extractAllChatMessages(sbn: StatusBarNotification): List<WhatsAppChatMessageItem> {
        val notification = sbn.notification ?: return emptyList()
        val extras = notification.extras ?: return emptyList()

        val rawConvTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val isGroup = !rawConvTitle.isNullOrBlank() || extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
        val cleanGroupTitle = rawConvTitle
            ?.replace("\u200E", "")
            ?.replace("\u200F", "")
            ?.replace(Regex("""\s*\(\d+\s+mensajes?\)\s*""", RegexOption.IGNORE_CASE), "")
            ?.trim()

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val cleanTitle = if (isGroup && rawTitle.contains(":")) {
            rawTitle.substringAfter(":").trim()
        } else {
            rawTitle
        }.replace("\u200E", "").replace("\u200F", "").trim()

        val items = mutableListOf<WhatsAppChatMessageItem>()

        // 1. Intentar extraer los mensajes estructurados de android.messages (MessagingStyle)
        val rawMessages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (rawMessages != null && rawMessages.isNotEmpty()) {
            for (p in rawMessages) {
                if (p is Bundle) {
                    val msgText = p.getCharSequence("text")?.toString()?.trim().orEmpty()
                    val sender = p.getCharSequence("sender")?.toString()?.trim()
                        ?: cleanTitle.ifEmpty { "WhatsApp" }
                    val cleanSender = sender.replace("\u200E", "").replace("\u200F", "").replace("~", "").trim()
                    val time = p.getLong("time", sbn.postTime)
                    if (msgText.isNotBlank()) {
                        items.add(
                            WhatsAppChatMessageItem(
                                senderName = cleanSender,
                                text = msgText,
                                timestampMillis = if (time > 0) time else sbn.postTime
                            )
                        )
                    }
                }
            }
        }

        // 2. Si no había bundles estructurados o estaba vacío, usar EXTRA_TEXT / EXTRA_BIG_TEXT
        if (items.isEmpty()) {
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
                ?: ""
            if (text.isNotBlank()) {
                items.add(
                    WhatsAppChatMessageItem(
                        senderName = cleanTitle.ifEmpty { "WhatsApp" },
                        text = text,
                        timestampMillis = sbn.postTime
                    )
                )
            }
        }

        return items
    }

    /**
     * Guarda el icono grande (largeIcon) de la notificación en el almacenamiento interno de la app
     * para usarlo como foto de perfil del grupo o contacto.
     */
    fun saveNotificationIcon(context: Context, notification: Notification, filenamePrefix: String): String? {
        return runCatching {
            val icon = notification.getLargeIcon() ?: return@runCatching null
            val drawable: Drawable = icon.loadDrawable(context) ?: return@runCatching null
            val bitmap = when (drawable) {
                is BitmapDrawable -> drawable.bitmap
                else -> {
                    val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 128
                    val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 128
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bmp
                }
            } ?: return@runCatching null

            val dir = File(context.filesDir, "whatsapp_avatars").apply { if (!exists()) mkdirs() }
            val cleanPrefix = filenamePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val targetFile = File(dir, "avatar_${cleanPrefix}.jpg")

            FileOutputStream(targetFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            targetFile.absolutePath
        }.getOrNull()
    }

    /**
     * Inspecciona una notificación de WhatsApp y extrae su acción de respuesta directa (RemoteInput)
     * si está presente.
     */
    fun extractReplyAction(sbn: StatusBarNotification, context: Context? = null): WhatsAppReplyAction? {
        val pkg = sbn.packageName ?: return null
        if (pkg !in WHATSAPP_PACKAGES) return null

        val notification = sbn.notification ?: return null
        val flags = notification.flags

        // Ignorar servicios en primer plano y resúmenes genéricos
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return null
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null

        val extras = notification.extras ?: return null
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawConvTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val isGroup = !rawConvTitle.isNullOrBlank() || extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)

        // Limpiar caracteres invisibles (como LTR mark \u200E) y el contador de mensajes que WhatsApp añade al título del grupo (ej: "Pruebas (6 mensajes)" -> "Pruebas")
        val cleanGroupTitle = rawConvTitle
            ?.replace("\u200E", "")
            ?.replace("\u200F", "")
            ?.replace(Regex("""\s*\(\d+\s+mensajes?\)\s*""", RegexOption.IGNORE_CASE), "")
            ?.trim()

        val cleanTitle = if (isGroup && rawTitle.contains(":")) {
            rawTitle.substringAfter(":").trim()
        } else {
            rawTitle
        }.replace("\u200E", "").replace("\u200F", "").trim()

        // Extraer texto del último mensaje si viene en MessagingStyle o EXTRA_TEXT
        val allMessages = extractAllChatMessages(sbn)
        val lastMessage = allMessages.lastOrNull()
        val text = lastMessage?.text
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()

        val effectiveSender = lastMessage?.senderName
            ?: cleanTitle.ifEmpty { "WhatsApp" }

        // Extraer JID si viene en el canal o en extras de WhatsApp (ej: 34667173043@s.whatsapp.net_39)
        val channelId = notification.channelId.orEmpty()
        val jidFromChannel = if (channelId.contains("@s.whatsapp.net") || channelId.contains("@g.us")) {
            channelId.substringBefore("_")
        } else null

        // Buscar entre las acciones de la notificación aquella que contenga RemoteInputs
        // y opcionalmente la acción de "Marcar como leído"
        val actions = notification.actions ?: return null
        var markAsReadIntent: PendingIntent? = null
        for (action in actions) {
            val titleStr = action.title?.toString()?.lowercase().orEmpty()
            if (titleStr.contains("leído") || titleStr.contains("leido") || titleStr.contains("read")) {
                markAsReadIntent = action.actionIntent
                break
            }
        }

        val photoPath = if (context != null) {
            val keyForFile = if (isGroup) {
                cleanGroupTitle ?: jidFromChannel ?: "group"
            } else {
                jidFromChannel ?: effectiveSender
            }
            saveNotificationIcon(context, notification, keyForFile)
        } else null

        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            for (remoteInput in remoteInputs) {
                // Verificar si es un input de texto que permite entrada libre
                if (remoteInput.resultKey.isNotBlank()) {
                    val pendingIntent = action.actionIntent ?: continue
                    return WhatsAppReplyAction(
                        notificationKey = sbn.key,
                        senderName = effectiveSender,
                        messageText = text,
                        isGroup = isGroup,
                        groupTitle = cleanGroupTitle,
                        pendingIntent = pendingIntent,
                        remoteInput = remoteInput,
                        postTime = sbn.postTime,
                        jid = jidFromChannel,
                        contentIntent = notification.contentIntent,
                        markAsReadPendingIntent = markAsReadIntent,
                        allMessages = allMessages,
                        groupPhotoPath = photoPath
                    )
                }
            }
        }
        return null
    }

    /**
     * Envía una respuesta de texto a través del PendingIntent y RemoteInput de la notificación.
     */
    fun sendReply(
        context: Context,
        replyAction: WhatsAppReplyAction,
        replyText: String
    ): Boolean {
        return runCatching {
            val intent = Intent()
            val bundle = Bundle()
            bundle.putCharSequence(replyAction.remoteInput.resultKey, replyText)
            RemoteInput.addResultsToIntent(arrayOf(replyAction.remoteInput), intent, bundle)

            replyAction.pendingIntent.send(context, 0, intent)
            true
        }.getOrElse { error ->
            Log.e(TAG, "Error enviando respuesta RemoteInput: ${error.message}", error)
            false
        }
    }
}
