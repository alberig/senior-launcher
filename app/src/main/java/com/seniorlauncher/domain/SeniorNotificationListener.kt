package com.seniorlauncher.domain

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.CaregiverSystemNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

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
        if (sbn != null) {
            handleIncomingNotificationEvent(sbn)
        }
        recomputeCounts()
    }

    private fun handleIncomingNotificationEvent(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return

        // 1. Detección y auxilio para llamadas de WhatsApp
        if (pkg in WHATSAPP_PACKAGES) {
            if (WhatsAppNotificationHelper.isIncomingCallNotification(sbn)) {
                val extras = sbn.notification?.extras
                val caller = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                SeniorAnalyticsManager.logEvent(
                    applicationContext,
                    "WHATSAPP_CALL_INCOMING",
                    caller.ifEmpty { "Llamada WhatsApp" },
                    mapOf("pkg" to pkg, "caller" to caller)
                )

                // Si la llamada está sonando pero el sistema no mostró la pantalla completa,
                // ayudamos abriendo el PendingIntent de la llamada para que la persona mayor
                // vea los botones de descolgar/colgar en pantalla y no solo el sonido.
                val fullScreenIntent = sbn.notification?.fullScreenIntent
                val contentIntent = sbn.notification?.contentIntent
                val intentToLaunch = fullScreenIntent ?: contentIntent
                if (intentToLaunch != null) {
                    runCatching {
                        intentToLaunch.send()
                    }
                }
            } else if (WhatsAppNotificationHelper.isMissedCallNotification(sbn)) {
                val extras = sbn.notification?.extras
                val caller = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                SeniorAnalyticsManager.logEvent(
                    applicationContext,
                    "WHATSAPP_CALL_MISSED",
                    caller.ifEmpty { "Llamada WhatsApp perdida" },
                    mapOf("pkg" to pkg, "caller" to caller)
                )
            }
        } else if (sbn.notification?.category == Notification.CATEGORY_MISSED_CALL || pkg in DIALER_PACKAGES) {
            if (sbn.notification?.category == Notification.CATEGORY_MISSED_CALL) {
                val extras = sbn.notification?.extras
                val caller = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                SeniorAnalyticsManager.logEvent(
                    applicationContext,
                    "CALL_MISSED",
                    caller.ifEmpty { "Llamada perdida tradicional" },
                    mapOf("pkg" to pkg)
                )
            }
        }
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
            val notifTime = sbn.notification?.`when`?.takeIf { it > 0 } ?: sbn.postTime
            val dismissedTime = dismissedKeysWithTimestamp[key] ?: dismissedKeysWithTimestamp[normalizedKey]
            if (dismissedTime != null) {
                if (notifTime <= dismissedTime) {
                    continue
                } else {
                    // Ha llegado un nuevo mensaje en la misma conversación/clave
                    dismissedKeysWithTimestamp.remove(key)
                    dismissedKeysWithTimestamp.remove(normalizedKey)
                    dismissedKeys.remove(key)
                    dismissedKeys.remove(normalizedKey)
                }
            } else if (dismissedKeys.contains(key) || dismissedKeys.contains(normalizedKey)) {
                continue
            }

            val pkg = sbn.packageName ?: continue
            val notification = sbn.notification ?: continue
            val flags = notification.flags

            // Ignorar notificaciones permanentes en segundo plano (ej. "Buscando mensajes nuevos")
            if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
            // Ignorar resúmenes de grupo para no contar doble (el mensaje + el resumen)
            if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue

            when {
                pkg in WHATSAPP_PACKAGES -> {
                    // Contar mensajes de chat para el badge de WhatsApp
                    if (WhatsAppNotificationHelper.isChatMessageNotification(sbn)) {
                        val count = notification.number.takeIf { it > 1 } ?: 1
                        whatsApp += count
                    } else if (WhatsAppNotificationHelper.isMissedCallNotification(sbn)) {
                        // Las llamadas perdidas de WhatsApp también suman al aviso de llamadas perdidas
                        val count = notification.number.takeIf { it > 1 } ?: 1
                        missedCalls += count
                    }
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

        val extractedActions = active
            .filter { sbn ->
                val k = sbn.key
                val notifTime = sbn.notification?.`when`?.takeIf { it > 0 } ?: sbn.postTime
                val dismissedTime = dismissedKeysWithTimestamp[k] ?: dismissedKeysWithTimestamp[k.trim()]
                if (dismissedTime != null) {
                    notifTime > dismissedTime
                } else {
                    !dismissedKeys.contains(k) && !dismissedKeys.contains(k.trim())
                }
            }
            .mapNotNull { WhatsAppNotificationHelper.extractReplyAction(it, this) }

        _latestWhatsAppActions.value = extractedActions

        // Extraer notificaciones del sistema y otras aplicaciones para el Modo Cuidador
        val pm = packageManager
        val systemNotifs = active.mapNotNull { sbn ->
            val pkg = sbn.packageName ?: return@mapNotNull null
            // Omitir nuestros propios mensajes ya gestionados en los botones principales
            if (pkg in WHATSAPP_PACKAGES || pkg == INSTAGRAM_PACKAGE) return@mapNotNull null
            val isMissedCall = sbn.notification?.category == Notification.CATEGORY_MISSED_CALL || pkg in DIALER_PACKAGES
            if (isMissedCall) return@mapNotNull null

            val notif = sbn.notification ?: return@mapNotNull null
            val extras = notif.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
                ?: ""
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                ?: ""

            // Si no tiene texto ni título, ignorar
            if (title.isBlank() && text.isBlank()) return@mapNotNull null

            val appName = runCatching {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg)

            val fullText = "$title $text $pkg".lowercase()
            val isUpdate = fullText.contains("actualiz") || fullText.contains("update") ||
                    fullText.contains("fota") || fullText.contains("software") ||
                    pkg.contains("soagent") || pkg.contains("wssyncmldm")
            val isStorage = fullText.contains("espacio") || fullText.contains("almacenamiento") ||
                    fullText.contains("storage") || fullText.contains("memoria") ||
                    notif.category == Notification.CATEGORY_SYSTEM

            val isSystem = pkg == "android" || pkg.startsWith("com.android.") ||
                    pkg.startsWith("com.google.android.gms") || pkg.startsWith("com.sec.android.") ||
                    pkg.startsWith("com.samsung.") || isUpdate || isStorage

            // Omitir notificaciones permanentes o de servicios en primer plano (USB conectado, podómetro, estado de carga, etc.)
            val isOngoing = (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                    (notif.flags and Notification.FLAG_NO_CLEAR) != 0 ||
                    (notif.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
            if (isOngoing || !sbn.isClearable) return@mapNotNull null

            // Omitir notificaciones comunes de sistema que son meramente informativas de estado de hardware
            if (pkg == "com.android.systemui" || pkg == "com.sec.android.app.shealth" || pkg == "com.samsung.android.app.smartcapture") {
                return@mapNotNull null
            }
            if (pkg == "android" && notif.category == Notification.CATEGORY_SYSTEM && notif.channelId == "USB") {
                return@mapNotNull null
            }

            CaregiverSystemNotification(
                key = sbn.key,
                packageName = pkg,
                appName = appName,
                title = title.ifBlank { appName },
                text = text,
                timestampMillis = sbn.postTime,
                isSystemOrUpdate = isSystem || isUpdate,
                isStorageWarning = isStorage,
                hasContentIntent = notif.contentIntent != null,
                isClearable = true
            )
        }

        _systemNotifications.value = systemNotifs

        // Persistir inmediatamente los mensajes en segundo plano en Inicio Fácil
        // para que no se pierdan si el usuario toca la notificación nativa de WhatsApp
        if (extractedActions.isNotEmpty()) {
            val app = applicationContext as? SeniorLauncherApp
            app?.let { launcherApp ->
                serviceScope.launch {
                    for (action in extractedActions) {
                        launcherApp.whatsAppRepository.insertFromReplyAction(action)
                    }
                }
            }
        }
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

        // Mapa de claves de notificaciones atendidas/descartadas con la marca de tiempo en que se atendieron.
        // Si WhatsApp vuelve a publicar un mensaje con un `when` o `postTime` posterior, se procesará automáticamente.
        private val dismissedKeysWithTimestamp = java.util.Collections.synchronizedMap(mutableMapOf<String, Long>())
        private val dismissedKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())

        private val _counts = MutableStateFlow(AppNotificationCounts())
        val counts: StateFlow<AppNotificationCounts> = _counts.asStateFlow()

        private val _latestWhatsAppActions = MutableStateFlow<List<WhatsAppReplyAction>>(emptyList())
        val latestWhatsAppActions: StateFlow<List<WhatsAppReplyAction>> = _latestWhatsAppActions.asStateFlow()

        private val _systemNotifications = MutableStateFlow<List<CaregiverSystemNotification>>(emptyList())
        val systemNotifications: StateFlow<List<CaregiverSystemNotification>> = _systemNotifications.asStateFlow()

        /**
         * Abre la acción / pantalla asociada a una notificación del sistema.
         */
        fun openNotification(key: String): Boolean {
            val svc = instance ?: return false
            val active = runCatching { svc.activeNotifications }.getOrNull() ?: return false
            val target = active.firstOrNull { it.key == key || it.key.trim() == key.trim() } ?: return false
            val intent = target.notification?.contentIntent ?: return false
            return runCatching {
                intent.send()
                true
            }.getOrDefault(false)
        }

        /**
         * Descarta una notificación del sistema por su clave.
         */
        fun dismissSystemNotification(key: String) {
            dismissedKeys.add(key)
            dismissedKeys.add(key.trim())
            // Actualizar inmediatamente la lista en memoria para feedback instantáneo en UI
            _systemNotifications.value = _systemNotifications.value.filterNot { it.key == key || it.key.trim() == key.trim() }
            cancelNotificationByKey(key)
        }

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
            val now = System.currentTimeMillis()
            if (key != null) {
                dismissedKeys.add(key)
                dismissedKeys.add(key.trim())
                dismissedKeysWithTimestamp[key] = now
                dismissedKeysWithTimestamp[key.trim()] = now
            }

            if (svc != null) {
                val active = runCatching { svc.activeNotifications }.getOrNull() ?: emptyArray()

                // Nunca cancelar notificaciones de llamadas/videollamadas entrantes o en curso (3.3c)
                fun isProtectedCallNotification(sbn: StatusBarNotification): Boolean {
                    val notif = sbn.notification ?: return false
                    if (notif.category == Notification.CATEGORY_CALL) return true
                    if ((notif.flags and Notification.FLAG_ONGOING_EVENT) != 0) return true
                    if (notif.fullScreenIntent != null) return true
                    return WhatsAppNotificationHelper.isIncomingCallNotification(sbn)
                }

                // Buscar notificación objetivo (excluyendo llamadas/videollamadas)
                val targetSbn = active.firstOrNull { sbn ->
                    if (sbn.packageName !in WHATSAPP_PACKAGES) return@firstOrNull false
                    if (isProtectedCallNotification(sbn)) return@firstOrNull false
                    val sbnKey = sbn.key
                    val matchesKey = key != null && (sbnKey == key || sbnKey.trim() == key.trim())
                    val matchesSender = if (!senderName.isNullOrBlank()) {
                        val title = sbn.notification?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                        title.isNotBlank() && (title.contains(senderName, ignoreCase = true) || senderName.contains(title, ignoreCase = true))
                    } else false

                    matchesKey || matchesSender
                }

                if (targetSbn != null) {
                    val actualKey = targetSbn.key
                    val notifTime = targetSbn.notification?.`when`?.takeIf { it > 0 } ?: targetSbn.postTime
                    val dismissalTime = maxOf(now, notifTime)
                    dismissedKeys.add(actualKey)
                    dismissedKeys.add(actualKey.trim())
                    dismissedKeysWithTimestamp[actualKey] = dismissalTime
                    dismissedKeysWithTimestamp[actualKey.trim()] = dismissalTime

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

                // Si ya no quedan notificaciones individuales, cancelar solo resúmenes reales (jamás llamadas)
                if (remainingIndividualWhatsApp.isEmpty()) {
                    for (sbn in remainingActive) {
                        if (sbn.packageName in WHATSAPP_PACKAGES && !isProtectedCallNotification(sbn)) {
                            val isSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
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
