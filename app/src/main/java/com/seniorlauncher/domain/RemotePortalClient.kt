package com.seniorlauncher.domain

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class HomelabWhatsAppChat(
    val id: String,
    val name: String,
    val unreadCount: Int,
    val lastMessagePreview: String,
    val lastTimestamp: Long
)

enum class HomelabMediaType { TEXT, IMAGE, VIDEO, AUDIO }

data class HomelabWhatsAppMessage(
    val id: String,
    val fromMe: Boolean,
    val senderName: String,
    val type: HomelabMediaType,
    val text: String,
    val mediaUrl: String?,
    val timestamp: Long
)

data class RemoteAppConfigEnvelope(
    val revision: Long,
    val configJson: String
)

/**
 * Cliente HTTP nativo (HttpURLConnection) + kotlinx.serialization para el Portal Remoto
 * del Cuidador y el Puente WhatsApp (WAHA) en el Homelab.
 * Cumple Zero-Admin UI: degrada silenciosamente si no hay red.
 */
object RemotePortalClient {

    private const val TAG = "RemotePortalClient"
    private val json = Json { ignoreUnknownKeys = true }

    internal fun parseConfigEnvelopeIfNewer(
        body: String,
        localRevision: Long
    ): RemoteAppConfigEnvelope? {
        return runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val rev = root["revision"]?.jsonPrimitive?.longOrNull ?: 0L
            if (rev <= localRevision) return null
            val cfgObj = root["config"] as? JsonObject ?: return null
            RemoteAppConfigEnvelope(revision = rev, configJson = cfgObj.toString())
        }.getOrNull()
    }

    internal fun parseWhatsAppChats(body: String): List<HomelabWhatsAppChat> {
        return runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val arr = root["chats"]?.jsonArray ?: return emptyList()
            arr.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val id = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (id.isEmpty()) return@mapNotNull null
                HomelabWhatsAppChat(
                    id = id,
                    name = obj["name"]?.jsonPrimitive?.content?.ifBlank { id } ?: id,
                    unreadCount = obj["unreadCount"]?.jsonPrimitive?.intOrNull ?: 0,
                    lastMessagePreview = obj["lastMessagePreview"]?.jsonPrimitive?.content.orEmpty(),
                    lastTimestamp = obj["lastTimestamp"]?.jsonPrimitive?.longOrNull ?: 0L
                )
            }
        }.getOrDefault(emptyList())
    }

    internal fun parseWhatsAppMessages(body: String, baseUrl: String): List<HomelabWhatsAppMessage> {
        val cleanBase = baseUrl.trim().trimEnd('/')
        return runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val arr = root["messages"]?.jsonArray ?: return emptyList()
            arr.mapIndexedNotNull { idx, elem ->
                val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
                val id = obj["id"]?.jsonPrimitive?.content?.ifBlank { "msg_$idx" } ?: "msg_$idx"
                val rawType = obj["type"]?.jsonPrimitive?.content?.lowercase().orEmpty()
                val type = when (rawType) {
                    "image" -> HomelabMediaType.IMAGE
                    "video" -> HomelabMediaType.VIDEO
                    "audio" -> HomelabMediaType.AUDIO
                    else -> HomelabMediaType.TEXT
                }
                val rawMedia = (obj["mediaUrl"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                    ?.takeIf { it.isNotBlank() && it != "null" }
                val fullMediaUrl = rawMedia?.let { if (it.startsWith("http")) it else "$cleanBase$it" }
                HomelabWhatsAppMessage(
                    id = id,
                    fromMe = obj["fromMe"]?.jsonPrimitive?.booleanOrNull ?: false,
                    senderName = obj["senderName"]?.jsonPrimitive?.content.orEmpty(),
                    type = type,
                    text = obj["text"]?.jsonPrimitive?.content.orEmpty(),
                    mediaUrl = fullMediaUrl,
                    timestamp = obj["timestamp"]?.jsonPrimitive?.longOrNull ?: 0L
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchRemoteAppConfigIfNewer(
        baseUrl: String,
        apiKey: String,
        localRevision: Long
    ): RemoteAppConfigEnvelope? = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanKey = apiKey.trim()
        if (!cleanBase.startsWith("https://") || cleanKey.isEmpty()) return@withContext null
        val body = httpGet("$cleanBase/api/v1/config/app", cleanKey) ?: return@withContext null
        parseConfigEnvelopeIfNewer(body, localRevision)
    }

    suspend fun reportCurrentAppConfig(
        baseUrl: String,
        apiKey: String,
        configJson: String,
        deviceId: String = "mama"
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanKey = apiKey.trim()
        val cleanDev = deviceId.trim().ifBlank { "mama" }
        if (!cleanBase.startsWith("https://") || cleanKey.isEmpty()) return@withContext false
        httpPostJson("$cleanBase/api/v1/config/app/report", cleanKey, """{"config":$configJson}""", cleanDev)
    }

    suspend fun fetchWhatsAppChats(baseUrl: String, apiKey: String): List<HomelabWhatsAppChat> =
        withContext(Dispatchers.IO) {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val cleanKey = apiKey.trim()
            if (!cleanBase.startsWith("https://") || cleanKey.isEmpty()) return@withContext emptyList()
            val body = httpGet("$cleanBase/api/v1/whatsapp/chats", cleanKey) ?: return@withContext emptyList()
            parseWhatsAppChats(body)
        }

    suspend fun fetchChatMessages(
        baseUrl: String,
        apiKey: String,
        chatId: String
    ): List<HomelabWhatsAppMessage> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanKey = apiKey.trim()
        if (cleanBase.isEmpty() || cleanKey.isEmpty()) return@withContext emptyList()
        val encodedId = URLEncoder.encode(chatId, "UTF-8")
        val body = httpGet("$cleanBase/api/v1/whatsapp/chats/$encodedId/messages", cleanKey)
            ?: return@withContext emptyList()
        parseWhatsAppMessages(body, cleanBase)
    }

    suspend fun sendWhatsAppText(
        baseUrl: String,
        apiKey: String,
        chatId: String,
        text: String
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanKey = apiKey.trim()
        if (cleanBase.isEmpty() || cleanKey.isEmpty() || text.isBlank()) return@withContext false
        val encodedId = URLEncoder.encode(chatId, "UTF-8")
        val payload = buildJsonObject { put("text", text) }.toString()
        httpPostJson("$cleanBase/api/v1/whatsapp/chats/$encodedId/send", cleanKey, payload)
    }

    internal fun buildHeartbeatPayload(
        appVersion: String,
        appVersionCode: Int,
        batteryPercent: Int,
        isCharging: Boolean,
        networkType: String,
        deviceModel: String,
        androidVersion: String,
        isDeviceOwner: Boolean
    ): String {
        return buildJsonObject {
            put("appVersion", appVersion)
            put("appVersionCode", appVersionCode)
            put("batteryPercent", batteryPercent.coerceIn(0, 100))
            put("isCharging", isCharging)
            put("networkType", networkType)
            put("deviceModel", deviceModel)
            put("androidVersion", androidVersion)
            put("isDeviceOwner", isDeviceOwner)
        }.toString()
    }

    suspend fun sendDeviceHeartbeat(
        context: android.content.Context,
        baseUrl: String,
        apiKey: String,
        deviceId: String
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanKey = apiKey.trim()
        val cleanDev = deviceId.trim().ifBlank { "mama" }
        if (!cleanBase.startsWith("https://") || cleanKey.isEmpty()) return@withContext false

        val bm = context.getSystemService(android.content.Context.BATTERY_SERVICE) as? android.os.BatteryManager
        val batteryPct = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 0
        val charging = bm?.isCharging ?: false

        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val netType = when {
            caps == null -> "Sin red"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "Datos móviles"
            else -> "Conectado"
        }

        val payload = buildHeartbeatPayload(
            appVersion = SeniorUpdateManager.getAppVersionName(context),
            appVersionCode = SeniorUpdateManager.getAppVersionCode(context).toInt(),
            batteryPercent = batteryPct,
            isCharging = charging,
            networkType = netType,
            deviceModel = android.os.Build.MODEL.orEmpty().ifBlank { "Android" },
            androidVersion = "Android ${android.os.Build.VERSION.RELEASE.orEmpty()}",
            isDeviceOwner = DeviceOwnerPolicyManager.isDeviceOwner(context)
        )

        httpPostJson(
            urlStr = "$cleanBase/api/v1/device/heartbeat",
            apiKey = cleanKey,
            jsonBody = payload,
            deviceId = cleanDev
        )
    }

    private fun httpGet(urlStr: String, apiKey: String, deviceId: String = "mama"): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("X-API-Key", apiKey)
                setRequestProperty("X-Device-Id", deviceId)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            Log.w(TAG, "Portal Homelab no accesible: ${e.javaClass.simpleName}")
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpPostJson(urlStr: String, apiKey: String, jsonBody: String, deviceId: String = "mama"): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("X-API-Key", apiKey)
                setRequestProperty("X-Device-Id", deviceId)
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { os ->
                os.write(jsonBody.toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                Log.w(TAG, "HTTP $code en POST $urlStr")
            }
            code in 200..299
        } catch (e: Exception) {
            Log.w(TAG, "Error POST Portal Homelab: ${e.javaClass.simpleName}")
            false
        } finally {
            conn?.disconnect()
        }
    }
}
