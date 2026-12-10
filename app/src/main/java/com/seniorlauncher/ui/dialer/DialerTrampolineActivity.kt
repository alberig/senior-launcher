package com.seniorlauncher.ui.dialer

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.seniorlauncher.domain.CallManager

/**
 * Actividad trampolín que satisface los requisitos de RoleManager.ROLE_DIALER
 * (acciones DIAL y VIEW tel:).
 *
 * Cuando el sistema o una app externa invoca DIAL o VIEW con un número, esta actividad
 * extrae el número y lo redirige al marcador nativo real del sistema (o llama si es contacto),
 * garantizando que NUNCA deje al usuario desamparado en la pantalla de inicio del launcher
 * sin el número preparado.
 */
class DialerTrampolineActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uri = intent.data
        val schemeSpecificPart = uri?.schemeSpecificPart?.trim().orEmpty()
        val rawNumber = if (schemeSpecificPart.isNotEmpty()) {
            schemeSpecificPart
        } else {
            intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER).orEmpty()
        }

        if (rawNumber.isNotEmpty()) {
            // Intentamos abrir el marcador real del sistema excluyendo nuestro propio paquete (sin bucle implícito)
            val forwarded = forwardToSystemDialer(this, rawNumber)
            if (!forwarded) {
                val err = CallManager.dialPhone(this, rawNumber, allowImplicitFallback = false)
                if (err != null) {
                    android.util.Log.w("DialerTrampoline", err)
                }
            }
        } else {
            val opened = forwardToSystemDialer(this, null)
            if (!opened) {
                android.util.Log.w("DialerTrampoline", "No se encontró otra aplicación de teléfono")
            }
        }

        finish()
    }

    companion object {
        /**
         * Busca un marcador en el sistema distinto de Inicio Fácil para transferir el intent.
         */
        fun forwardToSystemDialer(context: Context, number: String?): Boolean {
            val baseIntent = if (!number.isNullOrBlank()) {
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}"))
            } else {
                Intent(Intent.ACTION_DIAL)
            }
            val targetIntent = CallManager.resolveSystemDialerIntent(context, baseIntent) ?: return false
            return runCatching {
                context.startActivity(targetIntent)
                true
            }.getOrDefault(false)
        }
    }
}
