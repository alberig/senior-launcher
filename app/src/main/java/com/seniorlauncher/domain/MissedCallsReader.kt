package com.seniorlauncher.domain

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import com.seniorlauncher.data.model.SeniorContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Representa una llamada perdida agrupada por número para que la persona mayor
 * pueda ver claramente quién llamó y devolver la llamada con un solo toque.
 */
data class MissedCallItem(
    val number: String,
    val displayName: String,
    val photoPath: String?,
    val timestampMillis: Long,
    val count: Int,
    val formattedTime: String
)

/**
 *Tipo de llamada en la lista de llamadas recientes.
 */
enum class RecentCallKind(val labelEs: String) {
    INCOMING("Te llamó"),
    OUTGOING("Llamaste"),
    MISSED("Llamada perdida")
}

/**
 * Representa una de las últimas 5 llamadas del historial.
 */
data class RecentCallItem(
    val id: String,
    val number: String,
    val displayName: String,
    val photoPath: String?,
    val kind: RecentCallKind,
    val formattedTime: String
)

/**
 * Lee el registro de llamadas (CallLog.Calls) para detectar llamadas perdidas recientes
 * que aún no hayan sido devueltas ni descartadas.
 */
object MissedCallsReader {

    // Mostrar llamadas perdidas de las últimas 72 horas
    private const val LOOKBACK_WINDOW_MS = 72L * 60L * 60L * 1000L
    private const val MATCH_SUFFIX_DIGITS = 9

    fun hasCallLogPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Obtiene las llamadas perdidas pendientes de devolver.
     * Si después de una llamada perdida ya hubo una llamada saliente o contestada con ese mismo
     * número, se considera ya atendida y no se muestra como pendiente.
     */
    suspend fun getRecentMissedCalls(
        context: Context,
        favoriteContacts: List<SeniorContact>,
        clearedBeforeMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MissedCallItem> = withContext(Dispatchers.IO) {
        if (!hasCallLogPermission(context)) return@withContext emptyList()

        val minTimestamp = maxOf(nowMillis - LOOKBACK_WINDOW_MS, clearedBeforeMillis)
        val projection = arrayOf(
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )
        val selection = "${CallLog.Calls.DATE} > ?"
        val selectionArgs = arrayOf(minTimestamp.toString())
        val sortOrder = "${CallLog.Calls.DATE} DESC"

        // Guardamos el último evento de llamada contestada/saliente por cada número normalizado
        val latestHandledByKey = mutableMapOf<String, Long>()
        // Guardamos las llamadas perdidas posteriores a cualquier llamada atendida
        val missedByKey = linkedMapOf<String, MutableList<RawCallEntry>>()

        runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)

                while (cursor.moveToNext()) {
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    if (rawNumber.isEmpty()) continue
                    val cachedName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else 0
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L

                    val key = phoneMatchKey(rawNumber)
                    if (key.isEmpty()) continue

                    when (type) {
                        CallLog.Calls.MISSED_TYPE -> {
                            val handledAt = latestHandledByKey[key] ?: 0L
                            // Solo cuenta como perdida pendiente si ocurrió DESPUÉS de la última llamada hablada o saliente con esa persona
                            if (date > handledAt) {
                                missedByKey.getOrPut(key) { mutableListOf() }.add(
                                    RawCallEntry(rawNumber, cachedName, date)
                                )
                            }
                        }
                        CallLog.Calls.REJECTED_TYPE -> {
                            // En dispositivos como Samsung, las llamadas salientes no descolgadas o colgadas
                            // a veces se registran como REJECTED_TYPE (tipo 5). Si la persona mayor llamó y no le
                            // descolgaron, esto cuenta como llamada saliente realizada por ella, NUNCA como llamada perdida suya.
                            val prev = latestHandledByKey[key] ?: 0L
                            if (date > prev) latestHandledByKey[key] = date
                        }
                        CallLog.Calls.OUTGOING_TYPE -> {
                            // Una llamada saliente significa que ella llamó (descuelguen o no)
                            val prev = latestHandledByKey[key] ?: 0L
                            if (date > prev) latestHandledByKey[key] = date
                        }
                        CallLog.Calls.INCOMING_TYPE -> {
                            if (duration > 0L) {
                                val prev = latestHandledByKey[key] ?: 0L
                                if (date > prev) latestHandledByKey[key] = date
                            }
                        }
                    }
                }
            }
        }

        missedByKey.map { (key, entries) ->
            val latest = entries.first()
            val matchingFavorite = favoriteContacts.firstOrNull {
                phoneMatchKey(it.phone) == key
            }
            val agendaInfo = if (matchingFavorite == null) {
                SeniorInCallService.lookupAgendaContact(context, latest.rawNumber)
            } else null

            val displayName = when {
                matchingFavorite != null -> matchingFavorite.name
                agendaInfo != null -> agendaInfo.name
                latest.cachedName.isNotEmpty() -> latest.cachedName
                else -> latest.rawNumber
            }
            val dialNumber = matchingFavorite?.phone ?: latest.rawNumber
            val photoPathOrUri = matchingFavorite?.photoPath ?: agendaInfo?.photoUri

            MissedCallItem(
                number = dialNumber,
                displayName = displayName,
                photoPath = photoPathOrUri,
                timestampMillis = latest.dateMillis,
                count = entries.size,
                formattedTime = formatCallTimestamp(latest.dateMillis, nowMillis)
            )
        }
    }

    /**
     * Obtiene las últimas 5 llamadas (recibidas, hechas o perdidas), buscando primero
     * el nombre y foto en familiares favoritos y, si no están, en la agenda del teléfono.
     */
    suspend fun getLastFiveCalls(
        context: Context,
        favoriteContacts: List<SeniorContact>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<RecentCallItem> = withContext(Dispatchers.IO) {
        if (!hasCallLogPermission(context)) return@withContext emptyList()

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE
        )
        val sortOrder = "${CallLog.Calls.DATE} DESC"
        val recentList = mutableListOf<RecentCallItem>()

        runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)

                while (cursor.moveToNext() && recentList.size < 5) {
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    if (rawNumber.isEmpty()) continue
                    val callId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else "${recentList.size}"
                    val cachedName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else 0
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L

                    val key = phoneMatchKey(rawNumber)
                    val matchingFavorite = if (key.isNotEmpty()) {
                        favoriteContacts.firstOrNull { phoneMatchKey(it.phone) == key }
                    } else null

                    val agendaInfo = if (matchingFavorite == null) {
                        SeniorInCallService.lookupAgendaContact(context, rawNumber)
                    } else null

                    val displayName = when {
                        matchingFavorite != null -> matchingFavorite.name
                        agendaInfo != null -> agendaInfo.name
                        cachedName.isNotEmpty() -> cachedName
                        else -> rawNumber
                    }
                    val dialNumber = matchingFavorite?.phone ?: rawNumber
                    val photoPathOrUri = matchingFavorite?.photoPath ?: agendaInfo?.photoUri

                    val kind = when (type) {
                        CallLog.Calls.OUTGOING_TYPE, CallLog.Calls.REJECTED_TYPE -> RecentCallKind.OUTGOING
                        CallLog.Calls.MISSED_TYPE -> RecentCallKind.MISSED
                        else -> RecentCallKind.INCOMING
                    }

                    recentList.add(
                        RecentCallItem(
                            id = "$callId-$date",
                            number = dialNumber,
                            displayName = displayName,
                            photoPath = photoPathOrUri,
                            kind = kind,
                            formattedTime = formatCallTimestamp(date, nowMillis)
                        )
                    )
                }
            }
        }

        recentList
    }

    /**
     * Extrae los últimos 9 dígitos del teléfono para emparejar números con o sin prefijo (+34).
     */
    fun phoneMatchKey(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return if (digits.length > MATCH_SUFFIX_DIGITS) {
            digits.takeLast(MATCH_SUFFIX_DIGITS)
        } else {
            digits
        }
    }

    fun formatCallTimestamp(callMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val spanishLocale = Locale.forLanguageTag("es-ES")
        val timeFmt = SimpleDateFormat("HH:mm", spanishLocale)
        val timeStr = timeFmt.format(Date(callMillis))

        val todayStart = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val yesterdayStart = (todayStart.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -1)
        }

        return when {
            callMillis >= todayStart.timeInMillis -> "Hoy a las $timeStr"
            callMillis >= yesterdayStart.timeInMillis -> "Ayer a las $timeStr"
            else -> {
                val dayFmt = SimpleDateFormat("EEEE HH:mm", spanishLocale)
                dayFmt.format(Date(callMillis)).replaceFirstChar { it.titlecase(spanishLocale) }
            }
        }
    }

    private data class RawCallEntry(
        val rawNumber: String,
        val cachedName: String,
        val dateMillis: Long
    )
}
