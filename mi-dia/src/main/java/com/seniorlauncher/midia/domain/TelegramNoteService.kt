package com.seniorlauncher.midia.domain

import android.util.Log
import com.seniorlauncher.midia.data.local.MiDiaConfigStore
import com.seniorlauncher.midia.data.model.CaregiverNote
import com.seniorlauncher.midia.data.model.MiDiaConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Conecta con Telegram para:
 * 1) Recibir la "Nota del día" enviada por el cuidador (texto normal o comando /nota ...).
 * 2) Enviar confirmación cuando la madre pulsa "¡Leído!" o marca "❤️ Me encanta" en un recuerdo.
 */
object TelegramNoteService {

    private const val TAG = "TelegramNoteService"

    fun isConfigured(config: MiDiaConfig): Boolean {
        return config.telegramBotToken.isNotBlank() && config.telegramChatId.isNotBlank()
    }

    /**
     * Comprueba si el cuidador ha enviado una nota reciente al bot de Telegram.
     */
    suspend fun fetchLatestCaregiverNote(
        config: MiDiaConfig,
        store: MiDiaConfigStore
    ): CaregiverNote? = withContext(Dispatchers.IO) {
        if (!isConfigured(config)) return@withContext null

        val token = config.telegramBotToken.trim()
        val allowedChatId = config.telegramChatId.trim()
        val lastOffset = store.getLastTelegramUpdateId()

        try {
            val urlStr = if (lastOffset > 0L) {
                "https://api.telegram.org/bot$token/getUpdates?offset=${lastOffset + 1}&limit=20&timeout=0"
            } else {
                "https://api.telegram.org/bot$token/getUpdates?limit=20&timeout=0"
            }
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
            }
            val body = try {
                if (conn.responseCode !in 200..299) return@withContext null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }

            val root = JSONObject(body)
            if (!root.optBoolean("ok", false)) return@withContext null
            val updates = root.optJSONArray("result") ?: return@withContext null

            var maxUpdateId = lastOffset
            var newestNote: CaregiverNote? = null

            for (i in 0 until updates.length()) {
                val upd = updates.optJSONObject(i) ?: continue
                val updateId = upd.optLong("update_id", 0L)
                if (updateId > maxUpdateId) maxUpdateId = updateId

                val msg = upd.optJSONObject("message") ?: continue
                val chatId = msg.optJSONObject("chat")?.optString("id", "").orEmpty()
                if (chatId != allowedChatId) continue

                val rawText = msg.optString("text", "").trim()
                if (rawText.isEmpty()) continue
                // Ignorar comandos de sistema que no sean /nota
                if (rawText.startsWith("/") && !rawText.startsWith("/nota", ignoreCase = true)) continue

                val cleanText = rawText
                    .removePrefix("/nota")
                    .removePrefix("/NOTA")
                    .trim()
                if (cleanText.isEmpty()) continue

                val fromName = msg.optJSONObject("from")?.optString("first_name", "").orEmpty()
                    .ifBlank { config.caregiverDisplayName.ifBlank { "Tu familia" } }
                val tsMillis = msg.optLong("date", System.currentTimeMillis() / 1000L) * 1000L

                newestNote = CaregiverNote(
                    text = cleanText,
                    author = fromName,
                    timestampMillis = tsMillis,
                    updateId = updateId,
                    acknowledged = false
                )
            }

            if (newestNote != null) {
                store.saveCaregiverNote(newestNote)
            } else if (maxUpdateId > lastOffset) {
                store.setLastTelegramUpdateId(maxUpdateId)
            }
            newestNote
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando notas de Telegram: ${e.javaClass.simpleName}")
            null
        }
    }

    internal fun buildSendMessagePostBody(chatId: String, text: String): String {
        val encodedChatId = URLEncoder.encode(chatId, "UTF-8")
        val encodedText = URLEncoder.encode(text, "UTF-8")
        return "chat_id=$encodedChatId&text=$encodedText"
    }

    /**
     * Envía un aviso breve al chat del cuidador en Telegram por POST (sin exponer chat_id/text en URL).
     */
    suspend fun sendCaregiverMessage(config: MiDiaConfig, text: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured(config)) return@withContext false
        try {
            val token = config.telegramBotToken.trim()
            val chatId = config.telegramChatId.trim()
            val postBody = buildSendMessagePostBody(chatId, text)
            val url = "https://api.telegram.org/bot$token/sendMessage"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            }
            try {
                conn.outputStream.use { os ->
                    os.write(postBody.toByteArray(Charsets.UTF_8))
                    os.flush()
                }
                conn.responseCode in 200..299
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error enviando aviso a Telegram: ${e.javaClass.simpleName}")
            false
        }
    }
}
