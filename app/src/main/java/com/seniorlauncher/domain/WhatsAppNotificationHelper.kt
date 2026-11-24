package com.seniorlauncher.domain

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.StatusBarNotification
import android.util.Log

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
    val markAsReadPendingIntent: PendingIntent? = null
)

/**
 * Helper para inspeccionar, extraer y ejecutar respuestas a notificaciones de WhatsApp
 * mediante la API oficial de Android RemoteInput.
 */
object WhatsAppNotificationHelper {

    private const val TAG = "WhatsAppReplyHelper"
    val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")

    /**
     * Inspecciona una notificación de WhatsApp y extrae su acción de respuesta directa (RemoteInput)
     * si está presente.
     */
    fun extractReplyAction(sbn: StatusBarNotification): WhatsAppReplyAction? {
        val pkg = sbn.packageName ?: return null
        if (pkg !in WHATSAPP_PACKAGES) return null

        val notification = sbn.notification ?: return null
        val flags = notification.flags

        // Ignorar servicios en primer plano y resúmenes genéricos
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return null
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null

        val extras = notification.extras ?: return null
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val rawConvTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val isGroup = !rawConvTitle.isNullOrBlank()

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

        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            for (remoteInput in remoteInputs) {
                // Verificar si es un input de texto que permite entrada libre
                if (remoteInput.resultKey.isNotBlank()) {
                    val pendingIntent = action.actionIntent ?: continue
                    return WhatsAppReplyAction(
                        notificationKey = sbn.key,
                        senderName = cleanTitle.ifEmpty { "WhatsApp" },
                        messageText = text,
                        isGroup = isGroup,
                        groupTitle = cleanGroupTitle,
                        pendingIntent = pendingIntent,
                        remoteInput = remoteInput,
                        postTime = sbn.postTime,
                        jid = jidFromChannel,
                        contentIntent = notification.contentIntent,
                        markAsReadPendingIntent = markAsReadIntent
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
