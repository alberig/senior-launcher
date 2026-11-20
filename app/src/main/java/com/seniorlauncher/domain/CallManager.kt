package com.seniorlauncher.domain

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat

/**
 * Resultado de intentar iniciar una llamada o videollamada.
 */
sealed interface CallLaunchResult {
    data object Launched : CallLaunchResult
    data class FallbackOpened(val message: String) : CallLaunchResult
    data class Failed(val message: String) : CallLaunchResult
}

/**
 * Gestiona llamadas telefónicas tradicionales y videollamadas por WhatsApp
 * con alternativas seguras si faltan permisos o aplicaciones.
 */
object CallManager {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    /**
     * Comprueba si WhatsApp o WhatsApp Business está instalado en el dispositivo.
     */
    fun isWhatsAppInstalled(context: Context): Boolean {
        val pm = context.packageManager
        return WHATSAPP_PACKAGES.any { pkg ->
            pm.getLaunchIntentForPackage(pkg) != null
        }
    }

    /**
     * Inicia una llamada telefónica al número indicado.
     * Usa ACTION_CALL si el permiso CALL_PHONE está concedido; si no, abre el marcador (ACTION_DIAL).
     */
    fun placePhoneCall(context: Context, phone: String): CallLaunchResult {
        val cleanPhone = phone.trim()
        if (cleanPhone.isEmpty()) {
            return CallLaunchResult.Failed("Este contacto no tiene un número de teléfono guardado.")
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val action = if (hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(cleanPhone)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return if (startSafely(context, intent)) {
            if (hasCallPermission) {
                CallLaunchResult.Launched
            } else {
                CallLaunchResult.FallbackOpened(
                    "Se ha abierto el marcador porque no hay permiso de llamada directa. Pulsa el botón verde para llamar."
                )
            }
        } else {
            // Último intento con ACTION_DIAL si ACTION_CALL falló por restricción del sistema
            if (action == Intent.ACTION_CALL) {
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleanPhone)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (startSafely(context, dialIntent)) {
                    return CallLaunchResult.FallbackOpened(
                        "No se pudo llamar directamente; se ha abierto el marcador."
                    )
                }
            }
            CallLaunchResult.Failed("No se pudo iniciar la llamada en este dispositivo.")
        }
    }

    /**
     * Intenta iniciar una videollamada por WhatsApp.
     * Si el intent directo de videollamada falla o no es compatible, hace fallback
     * al enlace de chat wa.me mostrando un mensaje claro al usuario.
     */
    fun startWhatsAppVideoCall(context: Context, phone: String): CallLaunchResult {
        val digitsOnly = phone.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) {
            return CallLaunchResult.Failed("Este contacto no tiene un número válido para WhatsApp.")
        }

        val installedPkg = WHATSAPP_PACKAGES.firstOrNull { pkg ->
            context.packageManager.getLaunchIntentForPackage(pkg) != null
        }

        // 1. Intent directo de videollamada usando paquete de WhatsApp si está instalado
        if (installedPkg != null) {
            val videoIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://api.whatsapp.com/send?phone=$digitsOnly&video=true")
            ).apply {
                setPackage(installedPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafely(context, videoIntent)) {
                return CallLaunchResult.FallbackOpened(
                    "Se ha abierto WhatsApp con este contacto. Pulsa el icono de cámara arriba para iniciar la videollamada."
                )
            }
        }

        // 2. Fallback explícito a chat wa.me (navegador o WhatsApp)
        val waMeIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://wa.me/$digitsOnly")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startSafely(context, waMeIntent)) {
            CallLaunchResult.FallbackOpened(
                "No se pudo iniciar la videollamada directa. Se ha abierto el chat en wa.me; pulsa el icono de cámara arriba para videollamar."
            )
        } else {
            CallLaunchResult.Failed(
                "No se encontró WhatsApp ni un navegador para abrir el chat de este contacto."
            )
        }
    }

    private fun startSafely(context: Context, intent: Intent): Boolean =
        runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
}
