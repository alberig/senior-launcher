package com.seniorlauncher.domain

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Recuento de notificaciones activas para los botones principales.
 */
data class AppNotificationCounts(
    val whatsAppCount: Int = 0,
    val instagramCount: Int = 0,
    val missedCallNotificationCount: Int = 0
)

/**
 * Servicio lector de notificaciones activas para mostrar avisos sencillos y estáticos
 * en los botones de Llamar, WhatsApp e Instagram sin abrumar a la persona mayor.
 */
class SeniorNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        recomputeCounts()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance === this) {
            instance = null
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        recomputeCounts()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        recomputeCounts()
    }

    private fun recomputeCounts() {
        val active = runCatching { activeNotifications }.getOrNull() ?: emptyArray()
        var whatsApp = 0
        var instagram = 0
        var missedCalls = 0

        for (sbn in active) {
            val key = sbn.key
            val normalizedKey = key.trim()
            if (dismissedKeys.contains(key) || dismissedKeys.contains(normalizedKey)) continue

            val pkg = sbn.packageName ?: continue
            val notification = sbn.notification ?: continue
            val flags = notification.flags

            // Ignorar notificaciones permanentes en segundo plano (ej. "Buscando mensajes nuevos")
            if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
            // Ignorar resúmenes de grupo para no contar doble (el mensaje + el resumen)
            if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue

            when {
                pkg in WHATSAPP_PACKAGES -> {
                    val count = notification.number.takeIf { it > 1 } ?: 1
                    whatsApp += count
                }
                pkg == INSTAGRAM_PACKAGE -> {
                    val count = notification.number.takeIf { it > 1 } ?: 1
                    instagram += count
                }
                notification.category == Notification.CATEGORY_MISSED_CALL || pkg in DIALER_PACKAGES -> {
                    if (notification.category == Notification.CATEGORY_MISSED_CALL) {
                        val count = notification.number.takeIf { it > 1 } ?: 1
                        missedCalls += count
                    }
                }
            }
        }

        _counts.value = AppNotificationCounts(
            whatsAppCount = whatsApp,
            instagramCount = instagram,
            missedCallNotificationCount = missedCalls
        )

        _latestWhatsAppActions.value = active
            .filter { sbn ->
                val k = sbn.key
                !dismissedKeys.contains(k) && !dismissedKeys.contains(k.trim())
            }
            .mapNotNull { WhatsAppNotificationHelper.extractReplyAction(it) }
    }

    companion object {
        private val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")
        private const val INSTAGRAM_PACKAGE = "com.instagram.android"
        private val DIALER_PACKAGES = setOf(
            "com.android.server.telecom",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.google.android.dialer",
            "com.android.dialer",
            "com.android.phone"
        )

        @Volatile
        private var instance: SeniorNotificationListener? = null

        // Conjunto de claves de notificaciones descartadas/atendidas por el usuario
        private val dismissedKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())

        private val _counts = MutableStateFlow(AppNotificationCounts())
        val counts: StateFlow<AppNotificationCounts> = _counts.asStateFlow()

        private val _latestWhatsAppActions = MutableStateFlow<List<WhatsAppReplyAction>>(emptyList())
        val latestWhatsAppActions: StateFlow<List<WhatsAppReplyAction>> = _latestWhatsAppActions.asStateFlow()

        /**
         * Fuerza un recálculo si el servicio está conectado.
         */
        fun refreshNow() {
            instance?.recomputeCounts()
        }

        /**
         * Cancela una notificación específica por su clave.
         */
        fun cancelNotificationByKey(key: String) {
            dismissedKeys.add(key)
            dismissedKeys.add(key.trim())
            instance?.let { svc ->
                runCatching { svc.cancelNotification(key) }
                svc.recomputeCounts()
            }
        }

        /**
         * Descarta / procesa una notificación de WhatsApp atendida (escuchada, respondida o borrada).
         * 1. Llama a "Marcar como leído" oficial si está disponible en la notificación.
         * 2. Cancela la notificación individual en Android.
         * 3. Si no quedan más notificaciones individuales de WhatsApp, cancela también el resumen de grupo.
         * 4. Actualiza inmediatamente el recuento de nuevos mensajes.
         */
        fun dismissWhatsAppNotification(key: String?, senderName: String? = null) {
            val svc = instance
            if (key != null) {
                dismissedKeys.add(key)
                dismissedKeys.add(key.trim())
            }

            if (svc != null) {
                val active = runCatching { svc.activeNotifications }.getOrNull() ?: emptyArray()

                // Buscar notificación objetivo
                val targetSbn = active.firstOrNull { sbn ->
                    val sbnKey = sbn.key
                    val matchesKey = key != null && (sbnKey == key || sbnKey.trim() == key.trim())
                    val matchesSender = if (!senderName.isNullOrBlank()) {
                        val title = sbn.notification?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                        title.contains(senderName, ignoreCase = true) || senderName.contains(title, ignoreCase = true)
                    } else false

                    sbn.packageName in WHATSAPP_PACKAGES && (matchesKey || matchesSender)
                }

                if (targetSbn != null) {
                    val actualKey = targetSbn.key
                    dismissedKeys.add(actualKey)
                    dismissedKeys.add(actualKey.trim())

                    // Si tiene la acción "Marcar como leído", ejecutarla en WhatsApp
                    val actions = targetSbn.notification?.actions
                    if (actions != null) {
                        for (action in actions) {
                            val title = action.title?.toString()?.lowercase().orEmpty()
                            if (title.contains("leído") || title.contains("leido") || title.contains("read")) {
                                runCatching { action.actionIntent?.send() }
                                break
                            }
                        }
                    }

                    // Cancelar la notificación en la barra de Android
                    runCatching { svc.cancelNotification(actualKey) }
                } else if (key != null) {
                    runCatching { svc.cancelNotification(key) }
                }

                // Comprobar si quedan notificaciones individuales activas de WhatsApp
                val remainingActive = runCatching { svc.activeNotifications }.getOrNull() ?: emptyArray()
                val remainingIndividualWhatsApp = remainingActive.filter { sbn ->
                    val sbnKey = sbn.key
                    val isDismissed = dismissedKeys.contains(sbnKey) || dismissedKeys.contains(sbnKey.trim())
                    val isSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
                    val isOngoing = (sbn.notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
                    sbn.packageName in WHATSAPP_PACKAGES && !isSummary && !isOngoing && !isDismissed
                }

                // Si ya no quedan notificaciones individuales, cancelar cualquier notificación resumen (FLAG_GROUP_SUMMARY o tag=null)
                if (remainingIndividualWhatsApp.isEmpty()) {
                    for (sbn in remainingActive) {
                        if (sbn.packageName in WHATSAPP_PACKAGES) {
                            val isSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0 || sbn.tag == null
                            if (isSummary) {
                                dismissedKeys.add(sbn.key)
                                dismissedKeys.add(sbn.key.trim())
                                runCatching { svc.cancelNotification(sbn.key) }
                            }
                        }
                    }
                }

                svc.recomputeCounts()
            } else {
                _counts.value = _counts.value.copy(
                    whatsAppCount = maxOf(0, _counts.value.whatsAppCount - 1)
                )
            }
        }

        /**
         * Obtiene las acciones activas de respuesta de WhatsApp.
         */
        fun getActiveWhatsAppReplyActions(): List<WhatsAppReplyAction> {
            val svc = instance ?: return emptyList()
            val active = runCatching { svc.activeNotifications }.getOrNull() ?: return emptyList()
            return active.mapNotNull { WhatsAppNotificationHelper.extractReplyAction(it) }
        }

        /**
         * Elimina de la barra de notificaciones de Android los avisos de llamadas perdidas
         * cuando la persona mayor ya los ha visto, borrado o ha devuelto la llamada.
         */
        fun dismissMissedCallNotifications() {
            val svc = instance ?: return
            val active = runCatching { svc.activeNotifications }.getOrNull() ?: return
            for (sbn in active) {
                val pkg = sbn.packageName ?: continue
                val notification = sbn.notification ?: continue
                val flags = notification.flags
                if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) continue

                val isMissedCall = notification.category == Notification.CATEGORY_MISSED_CALL ||
                    pkg in DIALER_PACKAGES
                if (isMissedCall) {
                    runCatching { svc.cancelNotification(sbn.key) }
                }
            }
            svc.recomputeCounts()
        }

        /**
         * Comprueba si el usuario/cuidador ha concedido acceso a notificaciones a Inicio Fácil.
         */
        fun isNotificationAccessEnabled(context: Context): Boolean {
            val cn = ComponentName(context, SeniorNotificationListener::class.java)
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            return flat.contains(cn.flattenToString()) || flat.contains(cn.flattenToShortString())
        }

        /**
         * Abre la pantalla del sistema para activar el Acceso a Notificaciones.
         */
        fun openNotificationAccessSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
