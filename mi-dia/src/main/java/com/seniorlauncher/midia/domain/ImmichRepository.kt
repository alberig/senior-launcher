package com.seniorlauncher.midia.domain

import android.util.Log
import com.seniorlauncher.midia.data.model.MemoryItem
import com.seniorlauncher.midia.data.model.MiDiaConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

/**
 * Cliente para servidor propio de Immich.
 * Permite obtener un pool de fotos y vídeos a partir de uno o varios tags (o un álbum)
 * y escoger cada día una selección variada y estable durante toda la jornada.
 */
object ImmichRepository {

    private const val TAG = "ImmichRepository"
    private val spanishLocale = Locale("es", "ES")
    private val spanishDateFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", spanishLocale)

    data class ImmichFetchResult(
        val dailyMemories: List<MemoryItem>,
        val totalPoolSize: Int,
        val errorMessage: String? = null
    )

    fun isConfigured(config: MiDiaConfig): Boolean {
        return config.immichBaseUrl.isNotBlank() && config.immichApiKey.isNotBlank()
    }

    private fun normalizeBaseUrl(raw: String): String {
        return raw.trim().trimEnd('/')
    }

    /**
     * Comprueba la conexión con Immich y devuelve un diagnóstico legible para el cuidador.
     */
    suspend fun testConnection(config: MiDiaConfig): String = withContext(Dispatchers.IO) {
        if (!isConfigured(config)) {
            return@withContext "Introduce la URL de tu servidor Immich y tu API Key."
        }
        try {
            val baseUrl = normalizeBaseUrl(config.immichBaseUrl)
            val pingCode = httpGetRaw("$baseUrl/api/server/ping", config.immichApiKey).first
            if (pingCode !in 200..299) {
                return@withContext "No se pudo conectar con Immich (HTTP $pingCode). Revisa la URL."
            }

            val pool = fetchAllPoolAssets(config)
            if (pool.isEmpty()) {
                val filterDesc = if (config.immichAlbumId.isNotBlank()) {
                    "el álbum indicado"
                } else {
                    "los tags '${config.immichTags}'"
                }
                "Conexión correcta con Immich, pero no se encontraron fotos ni vídeos en $filterDesc."
            } else {
                val videos = pool.count { it.isVideo }
                val photos = pool.size - videos
                "Conexión perfecta con Immich: $photos fotos y $videos vídeos listos para recuerdos."
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error probando conexión Immich", e)
            "Error conectando con Immich: ${e.message ?: "sin respuesta"}"
        }
    }

    /**
     * Obtiene la selección diaria de recuerdos (fotos + vídeos) desde Immich.
     */
    suspend fun fetchDailyMemories(
        config: MiDiaConfig,
        today: LocalDate = LocalDate.now()
    ): ImmichFetchResult = withContext(Dispatchers.IO) {
        if (!isConfigured(config)) {
            return@withContext ImmichFetchResult(
                dailyMemories = emptyList(),
                totalPoolSize = 0,
                errorMessage = null
            )
        }
        try {
            val pool = fetchAllPoolAssets(config)
            val selected = selectDailyBatch(
                pool = pool,
                today = today,
                count = config.dailyMemoriesCount.coerceIn(3, 25)
            )
            ImmichFetchResult(
                dailyMemories = selected,
                totalPoolSize = pool.size,
                errorMessage = null
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo recuerdos de Immich", e)
            ImmichFetchResult(
                dailyMemories = emptyList(),
                totalPoolSize = 0,
                errorMessage = "No se pudieron cargar los recuerdos de Immich (${e.message ?: "error de red"})"
            )
        }
    }

    private fun fetchAllPoolAssets(config: MiDiaConfig): List<MemoryItem> {
        val baseUrl = normalizeBaseUrl(config.immichBaseUrl)
        val apiKey = config.immichApiKey.trim()
        val combined = LinkedHashMap<String, MemoryItem>()

        // 1. Si hay álbum configurado, añadir assets del álbum
        val albumId = config.immichAlbumId.trim()
        if (albumId.isNotEmpty()) {
            val (code, body) = httpGetRaw("$baseUrl/api/albums/$albumId", apiKey)
            if (code in 200..299 && body != null) {
                val albumJson = JSONObject(body)
                val assets = albumJson.optJSONArray("assets") ?: JSONArray()
                parseAssetsArray(assets, baseUrl).forEach { combined[it.id] = it }
            }
        }

        // 2. Si hay tags configurados, resolver tagIds y buscar assets
        val wantedTags = config.immichTags
            .split(",", ";", "\n")
            .map { it.trim().lowercase(spanishLocale) }
            .filter { it.isNotEmpty() }

        if (wantedTags.isNotEmpty()) {
            val tagIds = resolveTagIds(baseUrl, apiKey, wantedTags)
            if (tagIds.isNotEmpty()) {
                val assetsFromTags = searchAssetsByTags(baseUrl, apiKey, tagIds)
                assetsFromTags.forEach { combined[it.id] = it }
            }
        }

        return combined.values.toList()
    }

    private fun resolveTagIds(baseUrl: String, apiKey: String, wantedTags: List<String>): List<String> {
        val (code, body) = httpGetRaw("$baseUrl/api/tags", apiKey)
        if (code !in 200..299 || body.isNullOrBlank()) return emptyList()

        val result = mutableListOf<String>()
        val arr = JSONArray(body)
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            val name = obj.optString("name", "").trim().lowercase(spanishLocale)
            val value = obj.optString("value", "").trim().lowercase(spanishLocale)
            if (id.isEmpty()) continue

            val matches = wantedTags.any { wanted ->
                name == wanted ||
                    value == wanted ||
                    value.endsWith("/$wanted")
            }
            if (matches) {
                result.add(id)
            }
        }
        return result
    }

    private fun searchAssetsByTags(baseUrl: String, apiKey: String, tagIds: List<String>): List<MemoryItem> {
        val result = LinkedHashMap<String, MemoryItem>()

        // Consultar por cada tag para hacer una unión (OR) si el cuidador puso varios tags
        for (tagId in tagIds) {
            val payload = JSONObject().apply {
                put("tagIds", JSONArray().put(tagId))
                put("withExif", true)
                put("withPeople", true)
                put("size", 250)
                put("page", 1)
            }
            val (code, body) = httpPostJson("$baseUrl/api/search/metadata", apiKey, payload.toString())
            if (code in 200..299 && !body.isNullOrBlank()) {
                val root = JSONObject(body)
                val assetsObj = root.optJSONObject("assets")
                val items = assetsObj?.optJSONArray("items") ?: root.optJSONArray("items") ?: JSONArray()
                parseAssetsArray(items, baseUrl).forEach { result[it.id] = it }
            }
        }
        return result.values.toList()
    }

    private fun parseAssetsArray(assets: JSONArray, baseUrl: String): List<MemoryItem> {
        val today = LocalDate.now()
        val list = mutableListOf<MemoryItem>()
        for (i in 0 until assets.length()) {
            val obj = assets.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            if (id.isEmpty()) continue
            val isTrashed = obj.optBoolean("isTrashed", false)
            if (isTrashed) continue

            val type = obj.optString("type", "IMAGE").uppercase(Locale.ROOT)
            val isVideo = type == "VIDEO"

            val exif = obj.optJSONObject("exifInfo")
            val rawDate = exif.optCleanString("dateTimeOriginal")
                .ifBlank { obj.optCleanString("localDateTime") }
                .ifBlank { obj.optCleanString("fileCreatedAt") }

            val parsedDate = parseIsoLocalDate(rawDate)
            val dateLabel = parsedDate?.format(spanishDateFormatter)
                ?.replaceFirstChar { it.titlecase(spanishLocale) }
                ?: "Recuerdo especial"

            val isOnThisDay = parsedDate != null &&
                parsedDate.month == today.month &&
                parsedDate.dayOfMonth == today.dayOfMonth &&
                parsedDate.year < today.year

            val yearsAgo = if (isOnThisDay) {
                (today.year - parsedDate!!.year).coerceAtLeast(1)
            } else {
                null
            }

            val city = exif.optCleanString("city")
            val country = exif.optCleanString("country")
            val locationLabel = listOf(city, country).filter { it.isNotEmpty() }.joinToString(", ")
            val description = exif.optCleanString("description")

            // Personas reconocidas en Immich (caras con nombre)
            val peopleNames = mutableListOf<String>()
            val peopleArray = obj.optJSONArray("people")
            if (peopleArray != null) {
                for (p in 0 until peopleArray.length()) {
                    val personObj = peopleArray.optJSONObject(p) ?: continue
                    val pName = personObj.optCleanString("name")
                    if (pName.isNotEmpty() && !peopleNames.any { it.equals(pName, ignoreCase = true) }) {
                        peopleNames.add(pName)
                    }
                }
            }

            val caption = buildNaturalCaption(
                peopleNames = peopleNames,
                city = city,
                date = parsedDate
            )

            val thumbUrl = "$baseUrl/api/assets/$id/thumbnail?size=preview"
            val mediaUrl = if (isVideo) {
                "$baseUrl/api/assets/$id/video/playback"
            } else {
                "$baseUrl/api/assets/$id/thumbnail?size=preview"
            }

            list.add(
                MemoryItem(
                    id = id,
                    isVideo = isVideo,
                    thumbnailUrl = thumbUrl,
                    mediaUrl = mediaUrl,
                    dateLabel = dateLabel,
                    caption = caption,
                    peopleNames = peopleNames,
                    yearsAgo = yearsAgo,
                    description = description,
                    locationLabel = locationLabel,
                    isOnThisDay = isOnThisDay
                )
            )
        }
        return list
    }

    private fun selectDailyBatch(
        pool: List<MemoryItem>,
        today: LocalDate,
        count: Int
    ): List<MemoryItem> {
        if (pool.isEmpty()) return emptyList()
        if (pool.size <= count) {
            return pool.sortedByDescending { it.isOnThisDay }
        }

        // Semilla determinista para el día de hoy -> misma selección todo el día, nueva mañana
        val rng = Random(today.toEpochDay() * 31337L + 17L)
        val onThisDay = pool.filter { it.isOnThisDay }.shuffled(rng)
        val others = pool.filterNot { it.isOnThisDay }.shuffled(rng)

        val picked = mutableListOf<MemoryItem>()
        picked.addAll(onThisDay.take((count / 2).coerceAtLeast(1)))
        for (item in others) {
            if (picked.size >= count) break
            picked.add(item)
        }
        return picked
    }

    /**
     * Genera una leyenda cálida y natural en español a partir de los metadatos de Immich.
     * Ejemplos:
     * - "Bruno y Javi en Blanes. Verano 2026"
     * - "Bruno e Isabel en Alcorcón. Otoño 2026"
     * - "Bruno. Primavera 2025"
     * - "En Cádiz. Verano 2026"
     */
    internal fun buildNaturalCaption(
        peopleNames: List<String>,
        city: String,
        date: LocalDate?
    ): String {
        val cleanNames = peopleNames
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        val cleanCity = city.trim().let { if (it.equals("null", ignoreCase = true)) "" else it }
        val seasonYear = date?.let { buildSeasonAndYear(it) }.orEmpty()

        val whoWhere = when {
            cleanNames.isNotEmpty() && cleanCity.isNotEmpty() ->
                "${joinSpanishNames(cleanNames)} en $cleanCity"
            cleanNames.isNotEmpty() ->
                joinSpanishNames(cleanNames)
            cleanCity.isNotEmpty() ->
                "En $cleanCity"
            else -> ""
        }

        return when {
            whoWhere.isNotEmpty() && seasonYear.isNotEmpty() -> "$whoWhere. $seasonYear"
            whoWhere.isNotEmpty() -> whoWhere
            seasonYear.isNotEmpty() -> seasonYear
            else -> "Recuerdo familiar"
        }
    }

    internal fun joinSpanishNames(names: List<String>): String {
        if (names.isEmpty()) return ""
        if (names.size == 1) return names.first()

        val display = if (names.size > 6) {
            val head = names.take(5).joinToString(", ")
            return "$head y ${names.size - 5} más"
        } else {
            names
        }

        val last = display.last()
        val lowerLast = last.lowercase(spanishLocale)
        val useE = (lowerLast.startsWith("i") || lowerLast.startsWith("í") ||
            lowerLast.startsWith("hi") || lowerLast.startsWith("hí")) &&
            !lowerLast.startsWith("hie") && !lowerLast.startsWith("hia")
        val conj = if (useE) " e " else " y "

        return if (display.size == 2) {
            "${display[0]}$conj${display[1]}"
        } else {
            "${display.dropLast(1).joinToString(", ")}$conj$last"
        }
    }

    internal fun buildSeasonAndYear(date: LocalDate): String {
        val m = date.monthValue
        val d = date.dayOfMonth
        val season = when {
            (m == 12 && d >= 21) || (m == 1 && d <= 6) -> "Navidad"
            (m == 3 && d >= 20) || m == 4 || m == 5 || (m == 6 && d < 21) -> "Primavera"
            (m == 6 && d >= 21) || m == 7 || m == 8 || (m == 9 && d < 22) -> "Verano"
            (m == 9 && d >= 22) || m == 10 || m == 11 || (m == 12 && d < 21) -> "Otoño"
            else -> "Invierno"
        }
        return "$season ${date.year}"
    }

    /**
     * Evita el bug clásico de org.json.JSONObject.optString donde un valor JSON null devuelve "null".
     */
    private fun JSONObject?.optCleanString(key: String): String {
        if (this == null || isNull(key)) return ""
        val value = optString(key, "").trim()
        return if (value.equals("null", ignoreCase = true)) "" else value
    }

    private fun parseIsoLocalDate(raw: String): LocalDate? {
        if (raw.isBlank()) return null
        return runCatching { OffsetDateTime.parse(raw).toLocalDate() }.getOrNull()
            ?: runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()
    }

    private fun httpGetRaw(urlStr: String, apiKey: String): Pair<Int, String?> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("x-api-key", apiKey)
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }
            code to body
        } finally {
            conn.disconnect()
        }
    }

    private fun httpPostJson(urlStr: String, apiKey: String, jsonBody: String): Pair<Int, String?> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 12000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-api-key", apiKey)
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }
            code to body
        } finally {
            conn.disconnect()
        }
    }
}
