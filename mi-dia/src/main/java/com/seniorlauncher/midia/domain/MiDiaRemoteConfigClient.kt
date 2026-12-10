package com.seniorlauncher.midia.domain

import android.util.Log
import com.seniorlauncher.midia.data.model.MiDiaConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.HttpURLConnection
import java.net.URL

/**
 * Cliente HTTP nativo para sincronizar silenciosamente MiDiaConfig
 * con el Portal Remoto del Cuidador en el Homelab.
 */
object MiDiaRemoteConfigClient {

    private const val TAG = "MiDiaRemotePortal"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    internal fun parseRemoteConfigIfNewer(
        responseBody: String,
        localConfig: MiDiaConfig
    ): MiDiaConfig? {
        return runCatching {
            val root = json.parseToJsonElement(responseBody).jsonObject
            val remoteRevision = root["revision"]?.jsonPrimitive?.longOrNull ?: 0L
            if (remoteRevision <= localConfig.portalConfigRevision) return null
            val configElem = root["config"] as? JsonObject ?: return null
            val parsed = json.decodeFromString(MiDiaConfig.serializer(), configElem.toString())
            parsed.copy(
                portalBaseUrl = parsed.portalBaseUrl.ifBlank { localConfig.portalBaseUrl },
                portalApiKey = parsed.portalApiKey.ifBlank { localConfig.portalApiKey },
                portalDeviceId = parsed.portalDeviceId.ifBlank { localConfig.portalDeviceId },
                portalConfigRevision = remoteRevision
            )
        }.getOrNull()
    }

    suspend fun fetchRemoteConfigIfNewer(localConfig: MiDiaConfig): MiDiaConfig? = withContext(Dispatchers.IO) {
        val baseUrl = localConfig.portalBaseUrl.trim().trimEnd('/')
        val apiKey = localConfig.portalApiKey.trim()
        val deviceId = localConfig.portalDeviceId.trim().ifBlank { "mama" }
        if (!baseUrl.startsWith("https://") || apiKey.isEmpty()) return@withContext null

        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$baseUrl/api/v1/config/mi-dia").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("X-API-Key", apiKey)
                setRequestProperty("X-Device-Id", deviceId)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseRemoteConfigIfNewer(body, localConfig)
        } catch (e: Exception) {
            Log.w(TAG, "Portal remoto no disponible: ${e.javaClass.simpleName}")
            null
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun reportCurrentConfig(localConfig: MiDiaConfig): Boolean = withContext(Dispatchers.IO) {
        val baseUrl = localConfig.portalBaseUrl.trim().trimEnd('/')
        val apiKey = localConfig.portalApiKey.trim()
        val deviceId = localConfig.portalDeviceId.trim().ifBlank { "mama" }
        if (!baseUrl.startsWith("https://") || apiKey.isEmpty()) return@withContext false

        var conn: HttpURLConnection? = null
        try {
            val payload = """{"config":${json.encodeToString(localConfig)}}"""
            conn = (URL("$baseUrl/api/v1/config/mi-dia/report").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("X-API-Key", apiKey)
                setRequestProperty("X-Device-Id", deviceId)
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
                os.flush()
            }
            conn.responseCode in 200..299
        } catch (e: Exception) {
            Log.w(TAG, "Error subiendo configuración inicial al portal: ${e.javaClass.simpleName}")
            false
        } finally {
            conn?.disconnect()
        }
    }
}
