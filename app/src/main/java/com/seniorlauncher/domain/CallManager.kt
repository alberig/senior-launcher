package com.seniorlauncher.domain

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

/**
 * Gestiona las llamadas telefónicas y videollamadas por WhatsApp con alternativas seguras.
 */
object CallManager {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    /**
     * Comprueba si WhatsApp (normal o Business) está instalado en el dispositivo.
     */
    fun isWhatsAppInstalled(context: Context): Boolean {
        val pm = context.packageManager
        return WHATSAPP_PACKAGES.any { pkg ->
            pm.getLaunchIntentForPackage(pkg) != null
        }
    }

    /**
     * Resuelve un Intent explícito hacia el marcador del sistema (priorizando TelecomManager.systemDialerPackage)
     * distinto de nuestro propio paquete para evitar bucles infinitos.
     */
    fun resolveSystemDialerIntent(context: Context, baseIntent: Intent): Intent? {
        val pm = context.packageManager
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
        val systemPkg = telecom?.systemDialerPackage?.takeIf { it.isNotBlank() && it != context.packageName }

        if (systemPkg != null) {
            val targeted = Intent(baseIntent).apply { setPackage(systemPkg) }
            val resolved = pm.resolveActivity(targeted, 0)
            if (resolved != null) {
                return Intent(baseIntent).apply {
                    setClassName(resolved.activityInfo.packageName, resolved.activityInfo.name)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }

        val candidates = pm.queryIntentActivities(baseIntent, 0)
        val fallback = candidates.firstOrNull { ri -> ri.activityInfo.packageName != context.packageName }
        return fallback?.let {
            Intent(baseIntent).apply {
                setClassName(it.activityInfo.packageName, it.activityInfo.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    /**
     * Abre el marcador de llamadas con el número indicado preparado (ACTION_DIAL).
     * Obligatorio para servicios de emergencia (112).
     * Evita bucles hacia Inicio Fácil si no hay otro marcador cuando allowImplicitFallback = false.
     */
    fun dialPhone(context: Context, phone: String, allowImplicitFallback: Boolean = true): String? {
        val sanitized = phone.trim().ifEmpty { "112" }
        val telUri = Uri.parse("tel:${Uri.encode(sanitized)}")
        val baseIntent = Intent(Intent.ACTION_DIAL, telUri)

        val explicitIntent = resolveSystemDialerIntent(context, baseIntent)
        val intent = explicitIntent ?: if (allowImplicitFallback) {
            Intent(Intent.ACTION_DIAL, telUri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        } else {
            return "No se encontró otro marcador telefónico disponible."
        }

        return try {
            context.startActivity(intent)
            null
        } catch (_: Exception) {
            "No se pudo abrir el marcador telefónico."
        }
    }

    /**
     * Realiza una llamada telefónica directa al número indicado (para contactos familiares).
     * Si existe el permiso CALL_PHONE llama directamente; si no, abre el marcador con el número listo.
     */
    fun callPhone(context: Context, phone: String): String? {
        val sanitized = phone.trim()
        if (sanitized.isEmpty()) return "El contacto no tiene un número de teléfono válido."

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val action = if (hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(sanitized)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            null
        } catch (_: Exception) {
            // Si ACTION_CALL fallara por cualquier motivo, intentamos ACTION_DIAL
            try {
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(sanitized)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dialIntent)
                null
            } catch (_: Exception) {
                "No se pudo abrir el teléfono para realizar la llamada."
            }
        }
    }

    /**
     * Registra una videollamada saliente en el historial del teléfono (CallLog.Calls)
     * para que conste en Llamadas recientes (últimas 5).
     */
    private fun recordVideoCallInLog(context: Context, rawPhone: String, contactName: String?) {
        runCatching {
            val digits = rawPhone.filter { it.isDigit() || it == '+' }
            val values = ContentValues().apply {
                put(CallLog.Calls.NUMBER, digits)
                put(CallLog.Calls.TYPE, CallLog.Calls.OUTGOING_TYPE)
                put(CallLog.Calls.DATE, System.currentTimeMillis())
                put(CallLog.Calls.DURATION, 0)
                put(CallLog.Calls.FEATURES, CallLog.Calls.FEATURES_VIDEO)
                if (!contactName.isNullOrBlank()) {
                    put(CallLog.Calls.CACHED_NAME, contactName)
                }
            }
            context.contentResolver.insert(CallLog.Calls.CONTENT_URI, values)
        }
    }

    /**
     * Intenta iniciar una videollamada de WhatsApp con el contacto.
     * 1. Consulta en ContactsContract el identificador específico de videollamada de WhatsApp
     *    (mimetype = vnd.android.cursor.item/vnd.com.whatsapp.video.call).
     * 2. Si no se localiza la entrada directa o falla el intent, abre directamente el chat
     *    de WhatsApp con el contacto para que pueda pulsar el botón de videollamada (icono de cámara).
     * Nota: Nunca se debe invocar 'whatsapp://call?number=...' porque WhatsApp lo rechaza
     * con el error "Este enlace de llamada no funciona".
     */
    fun startWhatsAppVideoCall(context: Context, rawPhone: String, contactName: String? = null): String? {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.isEmpty()) {
            return "El número de teléfono no es válido para WhatsApp."
        }

        // Registrar la videollamada saliente en el historial de llamadas del sistema
        recordVideoCallInLog(context, rawPhone, contactName)

        val last9Digits = if (digits.length >= 9) digits.takeLast(9) else digits
        val normalizedWithCountry = if (digits.length == 9) "34$digits" else digits

        // Función auxiliar para abrir de forma garantizada el chat de WhatsApp con el contacto
        fun openWhatsAppChatDirectly(): String {
            val chatUri = Uri.parse("https://api.whatsapp.com/send?phone=$normalizedWithCountry")
            val chatIntent = Intent(Intent.ACTION_VIEW, chatUri).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chatLaunched = runCatching {
                context.startActivity(chatIntent)
                true
            }.getOrDefault(false)

            if (!chatLaunched) {
                val fallbackIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://wa.me/$normalizedWithCountry")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(fallbackIntent) }
            }
            return "Se ha abierto el chat de WhatsApp. Pulsa el icono de la cámara arriba para iniciar la videollamada."
        }

        // 1. Intentar iniciar videollamada directa usando la integración nativa de WhatsApp en ContactsContract
        val directDataId = runCatching {
            val projection = arrayOf(ContactsContract.Data._ID, ContactsContract.Data.DATA1)
            val selection = "${ContactsContract.Data.MIMETYPE} = ?"
            val selectionArgs = arrayOf("vnd.android.cursor.item/vnd.com.whatsapp.video.call")

            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.Data._ID)
                val data1Idx = cursor.getColumnIndex(ContactsContract.Data.DATA1)

                var foundId: Long? = null
                while (cursor.moveToNext()) {
                    val data1 = if (data1Idx >= 0) cursor.getString(data1Idx).orEmpty() else ""
                    val jidDigits = data1.substringBefore("@").filter { it.isDigit() }
                    if (jidDigits.endsWith(last9Digits)) {
                        foundId = if (idIdx >= 0) cursor.getLong(idIdx) else null
                        break
                    }
                }
                foundId
            }
        }.getOrNull()

        if (directDataId != null && directDataId > 0) {
            val videoCallIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    Uri.parse("content://com.android.contacts/data/$directDataId"),
                    "vnd.android.cursor.item/vnd.com.whatsapp.video.call"
                )
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching {
                context.startActivity(videoCallIntent)
                true
            }.getOrDefault(false)

            if (launched) {
                return null
            }
        }

        // 2. Si no hay fila de videollamada directa o falla el intent, abrir el chat del contacto directamente
        return openWhatsAppChatDirectly()
    }
}
