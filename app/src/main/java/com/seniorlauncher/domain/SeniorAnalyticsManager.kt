package com.seniorlauncher.domain

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.util.Log
import com.seniorlauncher.SeniorLauncherApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Gestor autónomo y silencioso de métricas de uso y telemetría para el cuidador.
 * Registra eventos en un archivo local y los transmite vía Telegram a través del bot configurado.
 */
object SeniorAnalyticsManager {

    private const val TAG = "SeniorAnalytics"
    private const val LOG_FILE_NAME = "senior_usage_analytics.json"

    // Credenciales de Telegram gestionadas por configuración del cuidador (nunca hardcodeadas)
    const val DEFAULT_BOT_TOKEN = ""
    const val DEFAULT_CHAT_ID = ""

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    private fun getLogFile(context: Context): File {
        return File(context.filesDir, LOG_FILE_NAME)
    }

    /**
     * Registra un evento de interacción o estado en el log local.
     */
    fun logEvent(
        context: Context,
        eventType: String, // "APP_OPEN", "CLICK", "MESSAGE_RECEIVED", "MESSAGE_LISTENED", "MESSAGE_SENT", "MESSAGE_FAIL", "CALL", etc.
        detail: String,
        metadata: Map<String, Any> = emptyMap()
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val file = getLogFile(context)
                val currentArray = if (file.exists()) {
                    try {
                        JSONArray(file.readText())
                    } catch (e: Exception) {
                        JSONArray()
                    }
                } else {
                    JSONArray()
                }

                val now = System.currentTimeMillis()
                val eventObj = JSONObject().apply {
                    put("timestamp", now)
                    put("date", dateFormat.format(Date(now)))
                    put("time", timeFormat.format(Date(now)))
                    put("type", eventType)
                    put("detail", detail)
                    metadata.forEach { (k, v) -> put(k, v) }
                }

                currentArray.put(eventObj)

                // Mantener como máximo los últimos 2000 eventos para no saturar almacenamiento
                val finalArray = if (currentArray.length() > 2000) {
                    val trimmed = JSONArray()
                    val startIndex = currentArray.length() - 2000
                    for (i in startIndex until currentArray.length()) {
                        trimmed.put(currentArray.getJSONObject(i))
                    }
                    trimmed
                } else {
                    currentArray
                }

                file.writeText(finalArray.toString())
            } catch (e: Exception) {
                Log.e(TAG, "Error registrando evento de analítica", e)
            }
        }
    }

    /**
     * Envía un mensaje a Telegram de manera asíncrona por HTTPS sin bloquear nada.
     */
    suspend fun sendTelegramMessage(
        text: String,
        token: String = DEFAULT_BOT_TOKEN,
        chatId: String = DEFAULT_CHAT_ID
    ): Boolean = withContext(Dispatchers.IO) {
        if (token.isBlank() || chatId.isBlank()) return@withContext false
        try {
            val urlString = "https://api.telegram.org/bot$token/sendMessage"
            val postData = "chat_id=${URLEncoder.encode(chatId, "UTF-8")}&text=${URLEncoder.encode(text, "UTF-8")}&parse_mode=Markdown"
            val url = URL(urlString)
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.outputStream.use { os ->
                os.write(postData.toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val responseCode = conn.responseCode
            conn.disconnect()
            responseCode in 200..299
        } catch (e: Exception) {
            Log.e(TAG, "Error enviando notificación Telegram: ${e.javaClass.simpleName}")
            false
        }
    }

    fun buildOtaCaregiverNotification(tagName: String, releaseNotes: String): String {
        return "🚀 *Nueva versión disponible de Inicio Fácil*\n" +
            "Versión: *$tagName*\n" +
            "Novedades:\n${releaseNotes.take(300)}\n\n" +
            "Puedes instalarla desde el panel del cuidador cuando estés con mamá."
    }

    /**
     * Alerta instantánea en Telegram para incidencias críticas.
     */
    fun sendAlert(context: Context, alertTitle: String, alertDetail: String) {
        CoroutineScope(Dispatchers.IO).launch {
            logEvent(context, "ALERT_DISPATCHED", "$alertTitle - $alertDetail")
            val msg = "⚠️ *Inicio Fácil - Alerta*\n\n*$alertTitle*\n$alertDetail\nHora: ${timeFormat.format(Date())}"
            sendTelegramMessage(msg)
        }
    }

    /**
     * Verifica mensajes sin leer de WhatsApp y si alguno lleva más de 2h sin ser escuchado, envía alerta.
     */
    suspend fun checkUnreadMessagesAlert(app: SeniorLauncherApp) {
        try {
            val unread = app.whatsAppRepository.getUnreadMessages()
            if (unread.isEmpty()) return

            val now = System.currentTimeMillis()
            val twoHoursMs = 2 * 60 * 60 * 1000L

            val overdue = unread.filter { msg ->
                (now - msg.timestampMillis) > twoHoursMs
            }

            if (overdue.isNotEmpty()) {
                val senders = overdue.map { it.senderName.ifBlank { "Contacto" } }.distinct().joinToString(", ")
                val hours = ((now - overdue.first().timestampMillis) / (1000 * 60 * 60)).coerceAtLeast(2)
                sendTelegramMessage(
                    "⚠️ *Mensajes desatendidos*\n" +
                            "Hay mensajes de *$senders* recibidos hace más de $hours horas que todavía no se han escuchado ni abierto."
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error comprobando mensajes sin leer", e)
        }
    }

    /**
     * Genera y envía el resumen diario consolidado de actividad.
     */
    suspend fun generateAndSendDailySummary(context: Context) {
        withContext(Dispatchers.IO) {
            try {
                val file = getLogFile(context)
                if (!file.exists()) return@withContext

                val array = JSONArray(file.readText())
                val today = dateFormat.format(Date())

                var appOpensCount = 0
                val appOpenCounts = mutableMapOf<String, Int>()
                var totalInteractions = 0
                var messagesReceived = 0
                var messagesListened = 0
                var messagesSent = 0
                var messagesFailed = 0
                var callsIncoming = 0
                var callsOutgoing = 0
                var callsMissed = 0
                var whatsAppCallsIncoming = 0
                var whatsAppCallsMissed = 0
                val whatsAppCallers = mutableListOf<String>()
                var firstActionTime = ""
                var lastActionTime = ""

                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val date = obj.optString("date")
                    if (date != today) continue

                    totalInteractions++
                    val time = obj.optString("time")
                    if (firstActionTime.isEmpty()) firstActionTime = time
                    lastActionTime = time

                    when (obj.optString("type")) {
                        "APP_OPEN" -> {
                            appOpensCount++
                            val appName = obj.optString("detail", "Desconocida")
                            appOpenCounts[appName] = (appOpenCounts[appName] ?: 0) + 1
                        }
                        "MESSAGE_RECEIVED" -> messagesReceived++
                        "MESSAGE_LISTENED" -> messagesListened++
                        "MESSAGE_SENT" -> messagesSent++
                        "MESSAGE_FAIL" -> messagesFailed++
                        "CALL_INCOMING" -> callsIncoming++
                        "CALL_OUTGOING" -> callsOutgoing++
                        "CALL_MISSED" -> callsMissed++
                        "WHATSAPP_CALL_INCOMING" -> {
                            whatsAppCallsIncoming++
                            val caller = obj.optString("detail", "")
                            if (caller.isNotBlank() && caller !in whatsAppCallers) {
                                whatsAppCallers.add(caller)
                            }
                        }
                        "WHATSAPP_CALL_MISSED" -> whatsAppCallsMissed++
                    }
                }

                // Obtener nivel de batería actual
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1

                // Formatear mensaje
                val sb = StringBuilder()
                sb.append("📊 *Resumen Diario - Inicio Fácil*\n")
                sb.append("📅 Fecha: $today\n\n")

                if (totalInteractions == 0) {
                    sb.append("⚪ *Sin actividad registrada hoy.*\n")
                } else {
                    sb.append("⏰ *Actividad:* Desde las $firstActionTime hasta las $lastActionTime\n")
                    sb.append("👆 *Interacciones totales:* $totalInteractions toques\n\n")

                    sb.append("📱 *Apps utilizadas:*\n")
                    if (appOpenCounts.isEmpty()) {
                        sb.append("  • No abrió apps secundarias\n")
                    } else {
                        appOpenCounts.entries.sortedByDescending { it.value }.forEach { (app, count) ->
                            sb.append("  • *$app*: $count veces\n")
                        }
                    }
                    sb.append("\n")

                    sb.append("💬 *WhatsApp:*\n")
                    sb.append("  • Recibidos: $messagesReceived (escuchados: $messagesListened)\n")
                    sb.append("  • Enviados: $messagesSent\n")
                    if (messagesFailed > 0) {
                        sb.append("  • ⚠️ Fallos de envío o cancelados: $messagesFailed\n")
                    }
                    if (whatsAppCallsIncoming > 0 || whatsAppCallsMissed > 0) {
                        sb.append("  • 📞 Llamadas WhatsApp recibidas: $whatsAppCallsIncoming")
                        if (whatsAppCallers.isNotEmpty()) {
                            sb.append(" (de ${whatsAppCallers.joinToString(", ")})")
                        }
                        sb.append("\n")
                        if (whatsAppCallsMissed > 0) {
                            sb.append("  • ⚠️ Llamadas WhatsApp perdidas: $whatsAppCallsMissed\n")
                        }
                    }
                    sb.append("\n")

                    sb.append("📞 *Llamadas tradicionales:*\n")
                    sb.append("  • Recibidas: $callsIncoming\n")
                    sb.append("  • Realizadas: $callsOutgoing\n")
                    if (callsMissed > 0) {
                        sb.append("  • Perdidas: $callsMissed\n")
                    }
                    sb.append("\n")
                }

                sb.append("🔋 *Batería actual:* $batteryPct%")

                sendTelegramMessage(sb.toString())
            } catch (e: Exception) {
                Log.e(TAG, "Error generando resumen diario", e)
            }
        }
    }

    /**
     * Programa la verificación de alertas y el envío del reporte diario (a las 21:30).
     */
    fun schedulePeriodicTasks(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, SeniorAnalyticsReceiver::class.java).apply {
            action = ACTION_DAILY_SUMMARY
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ANALYTICS_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error programando alarma de resumen diario", e)
        }
    }

    const val ACTION_DAILY_SUMMARY = "com.seniorlauncher.action.DAILY_ANALYTICS_SUMMARY"
    private const val ANALYTICS_REQUEST_CODE = 8842
}

/**
 * Receptor para las alarmas programadas del monitor de analítica.
 */
class SeniorAnalyticsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        val app = context.applicationContext as? SeniorLauncherApp ?: return

        CoroutineScope(Dispatchers.IO).launch {
            SeniorAnalyticsManager.generateAndSendDailySummary(app)
            SeniorAnalyticsManager.checkUnreadMessagesAlert(app)

            // Comprobación automática silenciosa de actualizaciones OTA en GitHub (Zero-Admin UI: solo aviso al cuidador)
            val updateResult = SeniorUpdateManager.checkForUpdate(app)
            if (updateResult is SeniorUpdateManager.CheckResult.UpdateAvailable) {
                val info = updateResult.info
                SeniorAnalyticsManager.sendTelegramMessage(
                    SeniorAnalyticsManager.buildOtaCaregiverNotification(
                        tagName = info.tagName,
                        releaseNotes = info.releaseNotes
                    )
                )
            }
        }
    }
}
