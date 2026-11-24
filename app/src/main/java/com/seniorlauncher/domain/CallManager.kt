package com.seniorlauncher.domain

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
     * Abre el marcador de llamadas con el número indicado preparado (ACTION_DIAL).
     * Requiere que el usuario confirme la llamada pulsando el botón de llamada de Android.
     * Obligatorio para servicios de emergencia (112) según la sección 3.1.
     */
    fun dialPhone(context: Context, phone: String): String? {
        val sanitized = phone.trim().ifEmpty { "112" }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(sanitized)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
     * Intenta iniciar una videollamada de WhatsApp con el contacto.
     * Si el intent directo de videollamada falla, aplica fallback al chat wa.me
     * y devuelve un mensaje claro para informar al usuario.
     */
    fun startWhatsAppVideoCall(context: Context, rawPhone: String): String? {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.isEmpty()) {
            return "El número de teléfono no es válido para WhatsApp."
        }

        // 1. Intento directo mediante esquema whatsapp://call
        val whatsappPkg = WHATSAPP_PACKAGES.firstOrNull {
            context.packageManager.getLaunchIntentForPackage(it) != null
        }

        if (whatsappPkg != null) {
            val videoCallIntent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("whatsapp://call?number=$digits&video=true")
                setPackage(whatsappPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val directSuccess = runCatching {
                context.startActivity(videoCallIntent)
                true
            }.getOrDefault(false)

            if (directSuccess) {
                return null
            }
        }

        // 2. Fallback a chat web wa.me si el intent directo de videollamada falla
        val fallbackIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://wa.me/$digits")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(fallbackIntent)
            "No se pudo iniciar la videollamada directa. Se ha abierto el chat de WhatsApp; pulsa el icono de cámara arriba para llamar."
        } catch (_: Exception) {
            "No se pudo abrir WhatsApp en este teléfono."
        }
    }
}
