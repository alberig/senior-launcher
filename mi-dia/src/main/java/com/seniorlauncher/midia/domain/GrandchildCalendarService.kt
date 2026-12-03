package com.seniorlauncher.midia.domain

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.seniorlauncher.midia.data.model.GrandchildLocationType
import com.seniorlauncher.midia.data.model.GrandchildStatus
import com.seniorlauncher.midia.data.model.MiDiaConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Lee el calendario aparte donde se registra dónde está el nieto (en casa de Mamá o de Papá).
 * Soporta:
 * 1) Enlace privado iCal (.ics) de Google Calendar (sin necesidad de iniciar sesión ni permisos).
 * 2) Calendario local sincronizado en Android filtrado por nombre.
 */
object GrandchildCalendarService {

    private const val TAG = "GrandchildCalendar"
    private val spanishLocale = Locale("es", "ES")

    data class SimpleCalEvent(
        val title: String,
        val description: String,
        val startDate: LocalDate,
        val endDateInclusive: LocalDate
    )

    suspend fun loadGrandchildStatus(
        context: Context,
        config: MiDiaConfig,
        today: LocalDate = LocalDate.now()
    ): GrandchildStatus = withContext(Dispatchers.IO) {
        val childName = config.grandchildName.trim().ifEmpty { "Bruno" }

        // 1. Prioridad máxima: API nativa de Bruno-Sync (https://bruno.patunet.eu/api/v1/status/now)
        val brunoUrl = config.brunoSyncBaseUrl.trim().trimEnd('/')
        val brunoKey = config.brunoSyncApiKey.trim()
        if (brunoUrl.isNotEmpty() && brunoKey.isNotEmpty()) {
            return@withContext loadFromBrunoSyncApi(
                baseUrl = brunoUrl,
                apiKey = brunoKey,
                childName = childName,
                today = today
            )
        }

        val icsUrl = config.grandchildIcsUrl.trim()
        val localCalName = config.grandchildLocalCalendarName.trim()

        if (icsUrl.isEmpty() && localCalName.isEmpty()) {
            return@withContext GrandchildStatus(
                todayType = GrandchildLocationType.NOT_CONFIGURED,
                todayTitle = "¿Dónde está $childName hoy?",
                todaySubtitle = "El cuidador puede conectar Bruno-Sync o el calendario desde Ajustes (manteniendo pulsada la fecha de arriba).",
                tomorrowHint = null
            )
        }

        val events = mutableListOf<SimpleCalEvent>()
        var fetchError: String? = null

        if (icsUrl.isNotEmpty()) {
            runCatching { fetchIcsEvents(icsUrl, today.minusDays(2), today.plusDays(3)) }
                .onSuccess { events.addAll(it) }
                .onFailure {
                    Log.e(TAG, "Error leyendo ICS", it)
                    fetchError = it.message
                }
        }

        if (events.isEmpty() && localCalName.isNotEmpty()) {
            runCatching { readLocalCalendarEvents(context, localCalName, today.minusDays(1), today.plusDays(3)) }
                .onSuccess { events.addAll(it) }
                .onFailure { Log.e(TAG, "Error leyendo calendario local", it) }
        }

        val todayEvents = events.filter { !today.isBefore(it.startDate) && !today.isAfter(it.endDateInclusive) }
        val tomorrow = today.plusDays(1)
        val tomorrowEvents = events.filter { !tomorrow.isBefore(it.startDate) && !tomorrow.isAfter(it.endDateInclusive) }

        val (todayType, todayTitle, todaySubtitle) = classifyEvents(
            events = todayEvents,
            childName = childName,
            config = config,
            fetchError = fetchError
        )

        val tomorrowHint = if (tomorrowEvents.isNotEmpty()) {
            val (tType, _, _) = classifyEvents(tomorrowEvents, childName, config, null)
            when (tType) {
                GrandchildLocationType.WITH_MOM -> "Mañana estará ${config.momLabel}"
                GrandchildLocationType.WITH_DAD -> "Mañana estará ${config.dadLabel}"
                GrandchildLocationType.SPECIAL_EVENT -> "Mañana: ${tomorrowEvents.first().title}"
                else -> null
            }
        } else {
            null
        }

        GrandchildStatus(
            todayType = todayType,
            todayTitle = todayTitle,
            todaySubtitle = todaySubtitle,
            tomorrowHint = tomorrowHint
        )
    }

    suspend fun testCalendar(context: Context, config: MiDiaConfig): String {
        val status = loadGrandchildStatus(context, config)
        return buildString {
            append(status.todayTitle)
            if (status.todaySubtitle.isNotBlank()) {
                append("\n")
                append(status.todaySubtitle)
            }
            if (!status.tomorrowHint.isNullOrBlank()) {
                append("\n")
                append(status.tomorrowHint)
            }
        }
    }

    private fun loadFromBrunoSyncApi(
        baseUrl: String,
        apiKey: String,
        childName: String,
        today: LocalDate
    ): GrandchildStatus {
        return try {
            val todayJson = httpGetBrunoSync("$baseUrl/api/v1/status/now", apiKey)
            val tomorrowTs = URLEncoder.encode("${today.plusDays(1)}T12:00:00+01:00", "UTF-8")
            val tomorrowJson = runCatching {
                httpGetBrunoSync("$baseUrl/api/v1/status/now?timestamp=$tomorrowTs", apiKey)
            }.getOrNull()

            parseBrunoSyncResponses(
                todayJsonStr = todayJson,
                tomorrowJsonStr = tomorrowJson,
                childName = childName
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando Bruno-Sync API", e)
            GrandchildStatus(
                todayType = GrandchildLocationType.UNKNOWN,
                todayTitle = "No se pudo consultar Bruno-Sync",
                todaySubtitle = "Comprueba la conexión o la API Key (${e.message ?: "error de red"}).",
                tomorrowHint = null
            )
        }
    }

    private fun httpGetBrunoSync(urlStr: String, apiKey: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-API-Key", apiKey)
            setRequestProperty("User-Agent", "MiDia-SeniorApp")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseBrunoSyncResponses(
        todayJsonStr: String,
        tomorrowJsonStr: String?,
        childName: String = "Bruno"
    ): GrandchildStatus {
        val root = Json.parseToJsonElement(todayJsonStr).jsonObject
        val status = root.optClean("status").lowercase(Locale.ROOT)
        val location = root.optClean("location")
        val activityName = root.optClean("activity_name")
        val caregiverObj = root.optObj("current_caregiver")
        val caregiverCode = caregiverObj?.optClean("code").orEmpty()
        val caregiverName = resolveCaregiverDisplay(caregiverCode, caregiverObj?.optClean("name").orEmpty())

        val slotsObj = root.optObj("slots_today")
        val morningCode = slotsObj?.optObj("morning")?.optClean("caregiver").orEmpty()
        val afternoonCode = slotsObj?.optObj("afternoon")?.optClean("caregiver").orEmpty()
        val nightCode = slotsObj?.optObj("night")?.optClean("caregiver").orEmpty()

        val locationType = when (caregiverCode) {
            "J", "Ab", "D" -> GrandchildLocationType.WITH_MOM
            "L" -> GrandchildLocationType.WITH_DAD
            "R" -> GrandchildLocationType.SPECIAL_EVENT
            else -> GrandchildLocationType.UNKNOWN
        }

        val todayTitle = when {
            status == "school" -> "Ahora $childName está en el ${location.ifEmpty { "colegio" }.lowercase(Locale.ROOT)}"
            (status == "activity" || status == "event") && activityName.isNotEmpty() ->
                "Ahora $childName está en $activityName"
            caregiverName.isNotEmpty() -> "Ahora $childName está con $caregiverName"
            else -> "Horario de $childName hoy"
        }

        val detailParts = mutableListOf<String>()
        val placeLine = when {
            status == "school" -> "" // Ya se indica en el título
            activityName.isNotEmpty() && location.isNotEmpty() -> "📍 $location"
            status == "home" -> "🏠 En casa"
            location.isNotEmpty() && status != "activity" && status != "event" -> "📍 $location"
            else -> ""
        }
        if (placeLine.isNotEmpty()) detailParts.add(placeLine)

        val afternoonName = resolveCaregiverDisplay(afternoonCode, "")
        val nightName = resolveCaregiverDisplay(nightCode, "")
        if (afternoonName.isNotEmpty()) {
            detailParts.add("☀️ Le recoge $afternoonName")
        }
        if (nightName.isNotEmpty()) {
            detailParts.add("🌙 $childName duerme en casa de $nightName")
        }

        val tomorrowHint = tomorrowJsonStr?.let { raw ->
            runCatching {
                val tRoot = Json.parseToJsonElement(raw).jsonObject
                val tSlots = tRoot.optObj("slots_today")
                val tM = resolveCaregiverDisplay(tSlots?.optObj("morning")?.optClean("caregiver").orEmpty(), "")
                val tA = resolveCaregiverDisplay(tSlots?.optObj("afternoon")?.optClean("caregiver").orEmpty(), "")
                val tN = resolveCaregiverDisplay(tSlots?.optObj("night")?.optClean("caregiver").orEmpty(), "")
                val distinct = listOf(tM, tA, tN).filter { it.isNotEmpty() }.distinct()
                when {
                    distinct.size == 1 -> "Mañana estará con ${distinct.first()}"
                    distinct.size > 1 -> "Mañana: ${listOfNotNull(
                        tM.takeIf { it.isNotEmpty() }?.let { "Mañana $it" },
                        tA.takeIf { it.isNotEmpty() }?.let { "Tarde $it" },
                        tN.takeIf { it.isNotEmpty() }?.let { "Noche $it" }
                    ).joinToString(" · ")}"
                    else -> {
                        val fallbackName = resolveCaregiverDisplay(
                            tRoot.optObj("current_caregiver")?.optClean("code").orEmpty(),
                            tRoot.optObj("current_caregiver")?.optClean("name").orEmpty()
                        )
                        if (fallbackName.isNotEmpty()) "Mañana estará con $fallbackName" else null
                    }
                }
            }.getOrNull()
        }

        return GrandchildStatus(
            todayType = locationType,
            todayTitle = todayTitle,
            todaySubtitle = detailParts.joinToString("\n"),
            tomorrowHint = tomorrowHint
        )
    }

    private fun resolveCaregiverDisplay(code: String, apiName: String): String {
        return when (code.trim()) {
            "J" -> "Javi"
            "L" -> "Luis"
            "Ab" -> "los Abuelos"
            "R" -> "Rober"
            "D" -> "Javi y Luis"
            else -> apiName.trim()
        }
    }

    private fun JsonObject.optObj(key: String): JsonObject? {
        val el = this[key] ?: return null
        return el as? JsonObject
    }

    private fun JsonObject.optClean(key: String): String {
        val el = this[key] ?: return ""
        if (el is JsonNull) return ""
        val v = (el as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        return if (v.equals("null", ignoreCase = true)) "" else v
    }

    private fun classifyEvents(
        events: List<SimpleCalEvent>,
        childName: String,
        config: MiDiaConfig,
        fetchError: String?
    ): Triple<GrandchildLocationType, String, String> {
        if (events.isEmpty()) {
            return if (fetchError != null) {
                Triple(
                    GrandchildLocationType.UNKNOWN,
                    "No se pudo consultar el calendario de $childName",
                    "Comprueba la conexión o el enlace .ics ($fetchError)"
                )
            } else {
                Triple(
                    GrandchildLocationType.UNKNOWN,
                    "Sin evento hoy para $childName",
                    "No hay ninguna anotación puesta para el día de hoy en su calendario."
                )
            }
        }

        val momKeywords = splitKeywords(config.momHomeKeywords)
        val dadKeywords = splitKeywords(config.dadHomeKeywords)

        val combinedText = events.joinToString(" ") { "${it.title} ${it.description}" }
            .lowercase(spanishLocale)

        val isMom = momKeywords.any { combinedText.contains(it) }
        val isDad = dadKeywords.any { combinedText.contains(it) }
        val rawTitles = events.joinToString(" · ") { it.title }

        return when {
            isMom && !isDad -> Triple(
                GrandchildLocationType.WITH_MOM,
                "Hoy $childName está ${config.momLabel}",
                rawTitles
            )
            isDad && !isMom -> Triple(
                GrandchildLocationType.WITH_DAD,
                "Hoy $childName está ${config.dadLabel}",
                rawTitles
            )
            else -> Triple(
                GrandchildLocationType.SPECIAL_EVENT,
                "Hoy $childName: ${events.first().title}",
                events.first().description.ifBlank { rawTitles }
            )
        }
    }

    private fun splitKeywords(raw: String): List<String> {
        return raw.split(",", ";", "\n")
            .map { it.trim().lowercase(spanishLocale) }
            .filter { it.isNotEmpty() }
    }

    private fun fetchIcsEvents(
        icsUrl: String,
        windowStart: LocalDate,
        windowEnd: LocalDate
    ): List<SimpleCalEvent> {
        val conn = (URL(icsUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 15000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MiDia-SeniorApp")
        }
        val rawText = try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
        return parseIcs(rawText, windowStart, windowEnd)
    }

    /**
     * Parser ligero de iCalendar (.ics) compatible con Google Calendar,
     * eventos de todo el día, eventos multi-día y recurrencias básicas (RRULE).
     */
    internal fun parseIcs(
        icsContent: String,
        windowStart: LocalDate,
        windowEnd: LocalDate
    ): List<SimpleCalEvent> {
        // Desplegar líneas continuadas RFC 5545 (CRLF + espacio/tab)
        val unfoldedLines = mutableListOf<String>()
        icsContent.replace("\r\n", "\n").split("\n").forEach { line ->
            if ((line.startsWith(" ") || line.startsWith("\t")) && unfoldedLines.isNotEmpty()) {
                unfoldedLines[unfoldedLines.lastIndex] = unfoldedLines.last() + line.substring(1)
            } else {
                unfoldedLines.add(line)
            }
        }

        val results = mutableListOf<SimpleCalEvent>()
        var inEvent = false
        var summary = ""
        var description = ""
        var dtStartRaw = ""
        var dtEndRaw = ""
        var isAllDay = false
        var rrule = ""

        for (line in unfoldedLines) {
            when {
                line == "BEGIN:VEVENT" -> {
                    inEvent = true
                    summary = ""
                    description = ""
                    dtStartRaw = ""
                    dtEndRaw = ""
                    isAllDay = false
                    rrule = ""
                }
                line == "END:VEVENT" && inEvent -> {
                    inEvent = false
                    val startDate = parseIcsDate(dtStartRaw)
                    if (startDate != null && summary.isNotBlank()) {
                        val rawEnd = parseIcsDate(dtEndRaw)
                        val endInclusive = when {
                            rawEnd == null -> startDate
                            isAllDay && rawEnd.isAfter(startDate) -> rawEnd.minusDays(1)
                            rawEnd.isBefore(startDate) -> startDate
                            else -> rawEnd
                        }
                        val spanDays = java.time.temporal.ChronoUnit.DAYS.between(startDate, endInclusive).coerceAtLeast(0L)

                        if (rrule.isBlank()) {
                            if (!endInclusive.isBefore(windowStart) && !startDate.isAfter(windowEnd)) {
                                results.add(
                                    SimpleCalEvent(
                                        title = unescapeIcsText(summary),
                                        description = unescapeIcsText(description),
                                        startDate = startDate,
                                        endDateInclusive = endInclusive
                                    )
                                )
                            }
                        } else {
                            expandSimpleRrule(
                                startDate = startDate,
                                spanDays = spanDays,
                                rrule = rrule,
                                windowStart = windowStart,
                                windowEnd = windowEnd
                            ).forEach { (s, e) ->
                                results.add(
                                    SimpleCalEvent(
                                        title = unescapeIcsText(summary),
                                        description = unescapeIcsText(description),
                                        startDate = s,
                                        endDateInclusive = e
                                    )
                                )
                            }
                        }
                    }
                }
                inEvent -> {
                    val colonIndex = line.indexOf(':')
                    if (colonIndex > 0) {
                        val keyPart = line.substring(0, colonIndex)
                        val valuePart = line.substring(colonIndex + 1).trim()
                        val propName = keyPart.substringBefore(';').uppercase(Locale.ROOT)
                        when (propName) {
                            "SUMMARY" -> summary = valuePart
                            "DESCRIPTION" -> description = valuePart
                            "DTSTART" -> {
                                dtStartRaw = valuePart
                                if (keyPart.contains("VALUE=DATE", ignoreCase = true) || valuePart.length == 8) {
                                    isAllDay = true
                                }
                            }
                            "DTEND" -> dtEndRaw = valuePart
                            "RRULE" -> rrule = valuePart
                        }
                    }
                }
            }
        }
        return results
    }

    private fun expandSimpleRrule(
        startDate: LocalDate,
        spanDays: Long,
        rrule: String,
        windowStart: LocalDate,
        windowEnd: LocalDate
    ): List<Pair<LocalDate, LocalDate>> {
        val parts = rrule.split(";").mapNotNull {
            val kv = it.split("=", limit = 2)
            if (kv.size == 2) kv[0].uppercase(Locale.ROOT) to kv[1].uppercase(Locale.ROOT) else null
        }.toMap()

        val freq = parts["FREQ"] ?: return emptyList()
        val interval = parts["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val until = parts["UNTIL"]?.let { parseIcsDate(it) }
        val byDay = parts["BYDAY"]?.split(",")?.mapNotNull { mapIcsDay(it) }.orEmpty()

        val effectiveEnd = if (until != null && until.isBefore(windowEnd)) until else windowEnd
        if (startDate.isAfter(effectiveEnd)) return emptyList()

        val matches = mutableListOf<Pair<LocalDate, LocalDate>>()
        when (freq) {
            "DAILY" -> {
                var cur = startDate
                if (cur.isBefore(windowStart.minusDays(spanDays))) {
                    val diff = java.time.temporal.ChronoUnit.DAYS.between(cur, windowStart.minusDays(spanDays))
                    val steps = diff / interval
                    cur = cur.plusDays(steps * interval)
                }
                while (!cur.isAfter(effectiveEnd)) {
                    val end = cur.plusDays(spanDays)
                    if (!end.isBefore(windowStart) && !cur.isAfter(windowEnd)) {
                        matches.add(cur to end)
                    }
                    cur = cur.plusDays(interval.toLong())
                }
            }
            "WEEKLY" -> {
                val targetDays = if (byDay.isNotEmpty()) byDay else listOf(startDate.dayOfWeek)
                var weekAnchor = startDate.with(DayOfWeek.MONDAY)
                val limitAnchor = effectiveEnd.with(DayOfWeek.MONDAY)
                if (weekAnchor.isBefore(windowStart.minusWeeks(2))) {
                    val weeksDiff = java.time.temporal.ChronoUnit.WEEKS.between(weekAnchor, windowStart.minusWeeks(2))
                    val steps = weeksDiff / interval
                    weekAnchor = weekAnchor.plusWeeks(steps * interval)
                }
                while (!weekAnchor.isAfter(limitAnchor)) {
                    for (dow in targetDays) {
                        val candidate = weekAnchor.with(dow)
                        if (!candidate.isBefore(startDate) && !candidate.isAfter(effectiveEnd)) {
                            val end = candidate.plusDays(spanDays)
                            if (!end.isBefore(windowStart) && !candidate.isAfter(windowEnd)) {
                                matches.add(candidate to end)
                            }
                        }
                    }
                    weekAnchor = weekAnchor.plusWeeks(interval.toLong())
                }
            }
            "YEARLY" -> {
                val candidate = runCatching {
                    LocalDate.of(windowStart.year, startDate.month, startDate.dayOfMonth)
                }.getOrNull()
                if (candidate != null && !candidate.isBefore(startDate) && !candidate.isAfter(effectiveEnd)) {
                    val end = candidate.plusDays(spanDays)
                    if (!end.isBefore(windowStart) && !candidate.isAfter(windowEnd)) {
                        matches.add(candidate to end)
                    }
                }
            }
        }
        return matches
    }

    private fun mapIcsDay(code: String): DayOfWeek? = when (code.takeLast(2)) {
        "MO" -> DayOfWeek.MONDAY
        "TU" -> DayOfWeek.TUESDAY
        "WE" -> DayOfWeek.WEDNESDAY
        "TH" -> DayOfWeek.THURSDAY
        "FR" -> DayOfWeek.FRIDAY
        "SA" -> DayOfWeek.SATURDAY
        "SU" -> DayOfWeek.SUNDAY
        else -> null
    }

    private fun parseIcsDate(raw: String): LocalDate? {
        if (raw.isBlank()) return null
        val clean = raw.trim()
        return try {
            when {
                clean.length == 8 -> LocalDate.parse(clean, DateTimeFormatter.BASIC_ISO_DATE)
                clean.endsWith("Z") && clean.length >= 15 -> {
                    val dt = LocalDateTime.parse(clean.take(15), DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
                    dt.atZone(ZoneId.of("UTC")).withZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
                }
                clean.length >= 15 && clean.contains("T") -> {
                    LocalDateTime.parse(clean.take(15), DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")).toLocalDate()
                }
                else -> LocalDate.parse(clean.take(8), DateTimeFormatter.BASIC_ISO_DATE)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun unescapeIcsText(text: String): String {
        return text
            .replace("\\n", " ")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")
            .trim()
    }

    private fun readLocalCalendarEvents(
        context: Context,
        calendarNameFilter: String,
        windowStart: LocalDate,
        windowEnd: LocalDate
    ): List<SimpleCalEvent> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val zone = ZoneId.systemDefault()
        val startMillis = windowStart.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = windowEnd.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            android.content.ContentUris.appendId(this, startMillis)
            android.content.ContentUris.appendId(this, endMillis)
        }.build()

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME
        )

        val filterLower = calendarNameFilter.lowercase(spanishLocale)
        val result = mutableListOf<SimpleCalEvent>()

        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val calName = cursor.getString(5).orEmpty().lowercase(spanishLocale)
                if (!calName.contains(filterLower)) continue
                val title = cursor.getString(0).orEmpty().trim()
                if (title.isEmpty()) continue
                val desc = cursor.getString(1).orEmpty().trim()
                val begin = cursor.getLong(2)
                val end = cursor.getLong(3)
                val allDay = cursor.getInt(4) == 1

                val sDate = Instant.ofEpochMilli(begin).atZone(zone).toLocalDate()
                val eDateRaw = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
                val eDate = if (allDay && eDateRaw.isAfter(sDate)) eDateRaw.minusDays(1) else eDateRaw

                result.add(SimpleCalEvent(title, desc, sDate, eDate))
            }
        }
        return result
    }
}
