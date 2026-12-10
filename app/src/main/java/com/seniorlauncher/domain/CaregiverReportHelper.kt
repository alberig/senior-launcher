package com.seniorlauncher.domain

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.telephony.SmsManager
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.DeviceStorageInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Receptor y generador del informe periódico de estado y salud del teléfono para el cuidador.
 * Se programa los jueves por la mañana (~10:00 AM) o se ejecuta bajo demanda.
 */
class CaregiverReportReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        val appContext = context.applicationContext as? SeniorLauncherApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                CaregiverReportHelper.checkAndSendScheduledReport(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object CaregiverReportHelper {

    private const val ACTION_CHECK_REPORT = "com.seniorlauncher.ACTION_CAREGIVER_WEEKLY_REPORT"
    private const val REPORT_REQUEST_CODE = 9981

    /**
     * Comprueba si hoy es jueves y no se ha enviado aún el informe de hoy.
     */
    suspend fun checkAndSendScheduledReport(app: SeniorLauncherApp): Boolean {
        val config = app.dataStore.configFlow.first()
        if (!config.caregiverSmsReportEnabled) return false

        val targetPhone = getTargetPhoneNumber(app)
        if (targetPhone.isBlank()) return false

        val cal = Calendar.getInstance()
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        // Calendar.THURSDAY = 5
        if (dayOfWeek != Calendar.THURSDAY) {
            scheduleNextWeeklyCheck(app)
            return false
        }

        val todayEpochDay = System.currentTimeMillis() / (24 * 60 * 60 * 1000L)
        if (config.lastCaregiverReportEpochDay == todayEpochDay) {
            // Ya se envió hoy
            scheduleNextWeeklyCheck(app)
            return false
        }

        val reportText = buildReportSummary(app)
        val sent = sendDirectSms(app, targetPhone, reportText)
        if (sent) {
            app.dataStore.setLastCaregiverReportEpochDay(todayEpochDay)
        }
        scheduleNextWeeklyCheck(app)
        return sent
    }

    /**
     * Envía manualmente el informe de estado al número del cuidador por SMS.
     */
    suspend fun sendManualReport(app: SeniorLauncherApp): Result<String> {
        val targetPhone = getTargetPhoneNumber(app)
        if (targetPhone.isBlank()) {
            return Result.failure(IllegalStateException("No hay un número de cuidador o contacto SOS configurado."))
        }
        val reportText = buildReportSummary(app)
        val sent = sendDirectSms(app, targetPhone, reportText)
        return if (sent) {
            Result.success("Informe enviado por SMS a $targetPhone")
        } else {
            Result.failure(Exception("No se pudo enviar el SMS (comprueba señal o permisos de SMS)."))
        }
    }

    /**
     * Construye el mensaje conciso y completo del estado del teléfono.
     */
    suspend fun buildReportSummary(context: Context): String {
        // 1. Batería
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val isCharging = bm?.isCharging == true

        // 2. Almacenamiento
        val storage = DeviceStorageInfo.query()

        // 3. Notificaciones / Avisos del sistema pendientes
        val systemNotifs = SeniorNotificationListener.systemNotifications.value
        val updatesCount = systemNotifs.count { it.isSystemOrUpdate }
        val otherNotifsCount = systemNotifs.size

        return buildString {
            append("📱 [Inicio Fácil - Estado del Teléfono]\n")
            if (batteryPct >= 0) {
                append("• Batería: $batteryPct%")
                if (isCharging) append(" (Cargando)")
                append("\n")
            }
            append("• Espacio libre: ${storage.freeGbFormatted} de ${storage.totalGbFormatted} (${storage.freePercent}% libre)")
            if (storage.isLowSpace) append(" ⚠️ ESPACIO BAJO")
            append("\n")

            if (updatesCount > 0) {
                append("• Avisos/Actualizaciones pendientes: $updatesCount\n")
            } else if (otherNotifsCount > 0) {
                append("• Avisos del sistema: $otherNotifsCount\n")
            } else {
                append("• Avisos del sistema: Ninguno pendiente ✓\n")
            }
        }.trim()
    }

    /**
     * Obtiene el número de destino: el configurado específicamente para reportes o el primer contacto SOS/favorito.
     */
    suspend fun getTargetPhoneNumber(app: SeniorLauncherApp): String {
        val config = app.dataStore.configFlow.first()
        if (config.caregiverSmsTargetPhone.isNotBlank()) {
            return config.caregiverSmsTargetPhone
        }
        // Fallback: primer contacto SOS favorito
        val sosContacts = app.contactRepository.sosRecipientsFlow.first()
        val firstSos = sosContacts.firstOrNull { it.phone.isNotBlank() }
        if (firstSos != null) return firstSos.phone

        // Fallback 2: primer contacto favorito
        val favs = app.contactRepository.contactsFlow.first()
        return favs.firstOrNull { it.phone.isNotBlank() }?.phone.orEmpty()
    }

    /**
     * Programa el AlarmManager para el siguiente jueves a las 10:00 AM.
     */
    fun scheduleNextWeeklyCheck(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, CaregiverReportReceiver::class.java).apply {
            action = ACTION_CHECK_REPORT
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REPORT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Si hoy ya es jueves pasadas las 10:00 AM (o un día posterior), programar para el próximo jueves
        while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.THURSDAY || cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    private fun sendDirectSms(context: Context, phone: String, message: String): Boolean {
        val cleanedPhone = phone.filter { it.isDigit() || it == '+' }
        if (cleanedPhone.length < 5) return false

        return runCatching {
            val smsManager: SmsManager = context.getSystemService(SmsManager::class.java)
                ?: SmsManager.getDefault()
            val parts = smsManager.divideMessage(message)
            smsManager.sendMultipartTextMessage(cleanedPhone, null, parts, null, null)
            true
        }.getOrDefault(false)
    }
}
