package com.seniorlauncher.domain

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

/**
 * Representa un evento próximo de la agenda del teléfono (hoy o mañana).
 */
data class UpcomingCalendarEvent(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val allDay: Boolean,
    val isTomorrow: Boolean,
    val formattedText: String,
    val timeLabel: String = "",
    val description: String = "",
    val location: String = ""
)

/**
 * Consulta la agenda del dispositivo (CalendarContract.Instances) para obtener
 * las citas de hoy y de mañana.
 * Corrige el desfase UTC de los eventos de "todo el día" para que un evento de ayer
 * no aparezca hoy por culpa del huso horario (ej. CET = UTC+1).
 */
object CalendarReader {

    private const val MAX_EVENTS_TO_SHOW = 2

    fun hasCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Solicita a Android sincronizar inmediatamente los calendarios configurados.
     */
    fun requestImmediateCalendarSync() {
        runCatching {
            val extras = Bundle().apply {
                putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
                putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
            }
            ContentResolver.requestSync(null, CalendarContract.AUTHORITY, extras)
        }
    }

    /**
     * Abre la aplicación de Calendario del teléfono en el día de hoy.
     */
    fun openSystemCalendar(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val uri = CalendarContract.CONTENT_URI.buildUpon()
            .appendPath("time")
            .appendPath(nowMillis.toString())
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * Obtiene los próximos eventos para lo que queda de hoy y todo el día de mañana.
     * Prioriza las citas con hora concreta sobre los eventos de día completo.
     */
    suspend fun getTodayAndTomorrowEvents(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        limit: Int = MAX_EVENTS_TO_SHOW
    ): List<UpcomingCalendarEvent> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission(context)) return@withContext emptyList()

        val startOfToday = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val startOfTomorrow = (startOfToday.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val endOfTomorrow = (startOfTomorrow.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            add(Calendar.MILLISECOND, -1)
        }

        val todayYear = startOfToday.get(Calendar.YEAR)
        val todayMonth = startOfToday.get(Calendar.MONTH)
        val todayDay = startOfToday.get(Calendar.DAY_OF_MONTH)

        val tomorrowYear = startOfTomorrow.get(Calendar.YEAR)
        val tomorrowMonth = startOfTomorrow.get(Calendar.MONTH)
        val tomorrowDay = startOfTomorrow.get(Calendar.DAY_OF_MONTH)

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startOfToday.timeInMillis)
        ContentUris.appendId(builder, endOfTomorrow.timeInMillis)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.STATUS,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.EVENT_LOCATION
        )

        val sortOrder = "${CalendarContract.Instances.BEGIN} ASC"
        val candidates = mutableListOf<UpcomingCalendarEvent>()

        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                val statusIdx = cursor.getColumnIndex(CalendarContract.Instances.STATUS)
                val descIdx = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)
                val locIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)

                while (cursor.moveToNext()) {
                    val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else 0
                    if (status == CalendarContract.Events.STATUS_CANCELED) continue

                    val eventId = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                    val rawTitle = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty().trim() else ""
                    val title = rawTitle.ifEmpty { "Cita" }
                    val begin = if (beginIdx >= 0) cursor.getLong(beginIdx) else 0L
                    val end = if (endIdx >= 0) cursor.getLong(endIdx) else begin
                    val allDay = if (allDayIdx >= 0) cursor.getInt(allDayIdx) == 1 else false
                    val description = if (descIdx >= 0) cursor.getString(descIdx).orEmpty().trim() else ""
                    val location = if (locIdx >= 0) cursor.getString(locIdx).orEmpty().trim() else ""

                    val isTomorrow: Boolean
                    val hour: Int
                    val minute: Int

                    if (allDay) {
                        // Android almacena los eventos allDay a las 00:00 UTC del día correspondiente.
                        // Comparamos año/mes/día en UTC con la fecha local de Hoy y Mañana
                        // para que un evento de ayer no se cuele entre las 00:00 y las 01:00/02:00 locales.
                        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = begin
                        }
                        val evYear = utcCal.get(Calendar.YEAR)
                        val evMonth = utcCal.get(Calendar.MONTH)
                        val evDay = utcCal.get(Calendar.DAY_OF_MONTH)

                        val isTodayUtc = (evYear == todayYear && evMonth == todayMonth && evDay == todayDay)
                        val isTomorrowUtc = (evYear == tomorrowYear && evMonth == tomorrowMonth && evDay == tomorrowDay)

                        if (!isTodayUtc && !isTomorrowUtc) continue
                        isTomorrow = isTomorrowUtc
                        hour = 0
                        minute = 0
                    } else {
                        // Eventos con hora específica: descartar los que ya han terminado o caen fuera de hoy/mañana
                        if (end < nowMillis) continue
                        if (begin < startOfToday.timeInMillis || begin > endOfTomorrow.timeInMillis) continue

                        isTomorrow = begin >= startOfTomorrow.timeInMillis
                        val localCal = Calendar.getInstance().apply { timeInMillis = begin }
                        hour = localCal.get(Calendar.HOUR_OF_DAY)
                        minute = localCal.get(Calendar.MINUTE)
                    }

                    val formatted = formatEventLine(
                        title = title,
                        isTomorrow = isTomorrow,
                        allDay = allDay,
                        hour = hour,
                        minute = minute
                    )
                    val timeLabel = formatEventTimeLabel(
                        isTomorrow = isTomorrow,
                        allDay = allDay,
                        hour = hour,
                        minute = minute
                    )

                    candidates.add(
                        UpcomingCalendarEvent(
                            id = eventId,
                            title = title,
                            startMillis = begin,
                            allDay = allDay,
                            isTomorrow = isTomorrow,
                            formattedText = formatted,
                            timeLabel = timeLabel,
                            description = description,
                            location = location
                        )
                    )
                }
            }
        }

        // Priorizamos citas de Hoy sobre Mañana, y citas con hora concreta sobre eventos "todo el día"
        val sorted = candidates.sortedWith(
            compareBy<UpcomingCalendarEvent> { it.isTomorrow }
                .thenBy { it.allDay }
                .thenBy { it.startMillis }
        )
        if (limit > 0) sorted.take(limit) else sorted
    }

    /**
     * Formatea una cita en lenguaje natural muy claro para personas mayores.
     * Ejemplos:
     * - "Dentista Hoy a las 18h"
     * - "Neurocirujano Mañana a las 9h"
     * - "Médico Hoy a las 10:30h"
     */
    fun formatEventLine(
        title: String,
        isTomorrow: Boolean,
        allDay: Boolean,
        hour: Int,
        minute: Int
    ): String {
        val cleanTitle = title.trim().ifEmpty { "Cita" }
        val timeLabel = formatEventTimeLabel(isTomorrow, allDay, hour, minute)
        return "$cleanTitle $timeLabel"
    }

    /**
     * Formatea solo el momento/hora de la cita para tarjetas donde el título ya se muestra por separado.
     * Ejemplos: "Hoy a las 18h", "Mañana a las 9h", "Mañana (todo el día)".
     */
    fun formatEventTimeLabel(
        isTomorrow: Boolean,
        allDay: Boolean,
        hour: Int,
        minute: Int
    ): String {
        val dayWord = if (isTomorrow) "Mañana" else "Hoy"
        if (allDay) {
            return "$dayWord (todo el día)"
        }
        val timePart = if (minute == 0) {
            "${hour}h"
        } else {
            "%d:%02dh".format(hour, minute)
        }
        return "$dayWord a las $timePart"
    }
}
