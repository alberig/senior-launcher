package com.seniorlauncher.domain

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.seniorlauncher.data.model.SeniorContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Resultado del envío de SMS de emergencia SOS.
 */
data class SosSmsResult(
    val sentCount: Int,
    val includedLocation: Boolean,
    val statusMessage: String
)

/**
 * Helper para obtener la ubicación GPS (con timeout de 10 segundos y alternativa a última
 * ubicación conocida) y enviar SMS de auxilio a los contactos SOS configurados.
 */
object LocationSosHelper {

    private const val LOCATION_TIMEOUT_MS = 10_000L

    /**
     * Envía SMS de emergencia a [recipients]. Si no hay GPS tras 10 segundos o falta permiso
     * de ubicación, envía el SMS igualmente sin coordenadas.
     */
    suspend fun sendSosSmsToRecipients(
        context: Context,
        recipients: List<SeniorContact>
    ): SosSmsResult {
        if (recipients.isEmpty()) {
            return SosSmsResult(
                sentCount = 0,
                includedLocation = false,
                statusMessage = "No hay contactos SOS configurados para enviar SMS."
            )
        }

        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasSmsPermission) {
            return SosSmsResult(
                sentCount = 0,
                includedLocation = false,
                statusMessage = "Sin permiso de SMS: solo se realizó la llamada de emergencia."
            )
        }

        val location = fetchLocationWithTimeout(context)
        val messageBody = buildSosMessage(location)

        val sentCount = withContext(Dispatchers.IO) {
            var count = 0
            val smsManager = getSmsManager(context)
            recipients.forEach { contact ->
                runCatching {
                    val parts = smsManager.divideMessage(messageBody)
                    if (parts.size > 1) {
                        smsManager.sendMultipartTextMessage(contact.phone, null, parts, null, null)
                    } else {
                        smsManager.sendTextMessage(contact.phone, null, messageBody, null, null)
                    }
                    count++
                }
            }
            count
        }

        val status = when {
            sentCount == 0 -> "No se pudo enviar el SMS de emergencia."
            location != null -> "SMS con ubicación enviado a $sentCount contacto(s)."
            else -> "SMS de aviso enviado a $sentCount contacto(s) (sin ubicación GPS)."
        }

        return SosSmsResult(
            sentCount = sentCount,
            includedLocation = location != null,
            statusMessage = status
        )
    }

    private fun buildSosMessage(location: Location?): String {
        return if (location != null) {
            val lat = location.latitude
            val lon = location.longitude
            "EMERGENCIA: Necesito ayuda urgente. Mi ubicación aproximada: https://maps.google.com/?q=$lat,$lon"
        } else {
            "EMERGENCIA: He pulsado el botón de emergencia y necesito ayuda urgente. (Ubicación GPS no disponible)"
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchLocationWithTimeout(context: Context): Location? {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) return null

        val client = LocationServices.getFusedLocationProviderClient(context)

        // 1. Intento de ubicación actual con timeout de 10 segundos
        val currentLocation = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
            suspendCancellableCoroutine<Location?> { continuation ->
                val tokenSource = CancellationTokenSource()
                continuation.invokeOnCancellation { tokenSource.cancel() }

                val priority = if (hasFine) {
                    Priority.PRIORITY_HIGH_ACCURACY
                } else {
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY
                }

                client.getCurrentLocation(priority, tokenSource.token)
                    .addOnSuccessListener { loc ->
                        if (continuation.isActive) continuation.resume(loc)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
            }
        }

        if (currentLocation != null) return currentLocation

        // 2. Alternativa: última ubicación conocida si el GPS actual agotó el tiempo
        return withTimeoutOrNull(2_000L) {
            suspendCancellableCoroutine<Location?> { continuation ->
                client.lastLocation
                    .addOnSuccessListener { loc ->
                        if (continuation.isActive) continuation.resume(loc)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getSmsManager(context: Context): SmsManager {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }
    }
}
