package com.seniorlauncher.domain

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Estado detallado individual de SMS por destinatario.
 */
enum class SmsDeliveryStatus {
    PENDING,
    SENT,
    DELIVERED,
    ERROR,
    UNKNOWN
}

/**
 * Registro de estado de entrega de SMS para un destinatario.
 */
data class RecipientSmsStatus(
    val recipientName: String,
    val phoneNumber: String,
    val status: SmsDeliveryStatus,
    val statusText: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Resultado global del envío de SMS de emergencia SOS.
 */
data class SosSmsResult(
    val sentCount: Int,
    val failedCount: Int,
    val includedLocation: Boolean,
    val statusMessage: String,
    val recipientStatuses: List<RecipientSmsStatus> = emptyList()
)

/**
 * Receptor global independiente para recibir confirmaciones de envío (sentIntent)
 * y entrega (deliveryIntent) aunque la app pase a segundo plano.
 */
class SosSmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val action = intent?.action ?: return
        val phone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val isDelivery = intent.getBooleanExtra(EXTRA_IS_DELIVERY, false)

        val newStatus = when {
            isDelivery -> {
                if (resultCode == Activity.RESULT_OK) SmsDeliveryStatus.DELIVERED else SmsDeliveryStatus.ERROR
            }
            else -> {
                if (resultCode == Activity.RESULT_OK) SmsDeliveryStatus.SENT else SmsDeliveryStatus.ERROR
            }
        }

        val text = when (newStatus) {
            SmsDeliveryStatus.SENT -> "SMS enviado a la red"
            SmsDeliveryStatus.DELIVERED -> "SMS entregado en el móvil de $name"
            SmsDeliveryStatus.ERROR -> "Error al enviar/entregar SMS a $name"
            else -> "Estado desconocido"
        }

        LocationSosHelper.updateRecipientStatus(name, phone, newStatus, text)
    }

    companion object {
        const val ACTION_SMS_STATUS = "com.seniorlauncher.SMS_STATUS_NOTIFICATION"
        const val EXTRA_PHONE = "extra_phone"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_IS_DELIVERY = "extra_is_delivery"
    }
}

/**
 * Helper para obtener la ubicación GPS (con validación estricta de antigüedad y precisión)
 * y enviar SMS de auxilio a los contactos SOS con confirmación real de envío y entrega.
 */
object LocationSosHelper {

    private const val LOCATION_TIMEOUT_MS = 6_000L
    private const val MAX_LOCATION_AGE_MS = 15 * 60 * 1000L // 15 minutos máximo
    private const val MAX_ACCURACY_METERS = 150f // 150 metros máximo de imprecisión
    private const val SMS_AWAIT_TIMEOUT_MS = 4_000L

    private val _liveRecipientStatuses = MutableStateFlow<List<RecipientSmsStatus>>(emptyList())
    val liveRecipientStatuses: StateFlow<List<RecipientSmsStatus>> = _liveRecipientStatuses.asStateFlow()

    private val statusMap = ConcurrentHashMap<String, RecipientSmsStatus>()

    internal fun updateRecipientStatus(name: String, phone: String, status: SmsDeliveryStatus, text: String) {
        val entry = RecipientSmsStatus(
            recipientName = name,
            phoneNumber = phone,
            status = status,
            statusText = text
        )
        statusMap[phone] = entry
        _liveRecipientStatuses.value = statusMap.values.toList()
    }

    /**
     * Obtiene la ubicación GPS con timeout de 6s o recurre a la última ubicación conocida
     * validando estrictamente su antigüedad (< 15 min) y precisión (< 150m).
     */
    @SuppressLint("MissingPermission")
    suspend fun fetchLocation(context: Context): Location? {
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

        // 1. Intento de ubicación actual en tiempo real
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

        if (isLocationValid(currentLocation)) return currentLocation

        // 2. Alternativa: última ubicación conocida validada
        val lastLoc = withTimeoutOrNull(1_500L) {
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

        return if (isLocationValid(lastLoc)) lastLoc else null
    }

    /**
     * Valida que la ubicación no sea nula, no sea más antigua de 15 minutos
     * y su precisión sea mejor que 150 metros.
     */
    fun isLocationValid(loc: Location?): Boolean {
        if (loc == null) return false
        val now = System.currentTimeMillis()
        val ageMs = (now - loc.time).coerceAtLeast(0L)
        if (ageMs > MAX_LOCATION_AGE_MS) return false
        if (loc.hasAccuracy() && loc.accuracy > MAX_ACCURACY_METERS) return false
        return true
    }

    /**
     * Envía SMS de emergencia a [recipients] usando la ubicación ya obtenida [prefetchedLocation]
     * y registra confirmación real de envío (sentIntent) y entrega (deliveryIntent).
     */
    suspend fun sendSosSmsToRecipients(
        context: Context,
        recipients: List<SeniorContact>,
        prefetchedLocation: Location? = null
    ): SosSmsResult {
        if (recipients.isEmpty()) {
            return SosSmsResult(
                sentCount = 0,
                failedCount = 0,
                includedLocation = false,
                statusMessage = "No hay familiares guardados para enviar el aviso SMS."
            )
        }

        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasSmsPermission) {
            return SosSmsResult(
                sentCount = 0,
                failedCount = 0,
                includedLocation = false,
                statusMessage = "Sin permiso de SMS: no se pudo enviar aviso a tus familiares."
            )
        }

        val location = prefetchedLocation ?: fetchLocation(context)
        val messageBody = buildSosMessage(location)

        statusMap.clear()
        recipients.forEach { contact ->
            updateRecipientStatus(
                contact.name,
                contact.phone,
                SmsDeliveryStatus.PENDING,
                "Enviando..."
            )
        }

        var confirmedSent = 0
        var failedSent = 0

        withContext(Dispatchers.IO) {
            val smsManager = getSmsManager(context)

            for (contact in recipients) {
                val isSent = sendSingleSmsWithStatus(context, smsManager, contact, messageBody)
                if (isSent) {
                    confirmedSent++
                } else {
                    failedSent++
                }
            }
        }

        val names = recipients.joinToString(", ") { it.name }
        val statusMessage = when {
            confirmedSent > 0 && failedSent == 0 ->
                "Aviso de emergencia enviado a $names."
            confirmedSent > 0 ->
                "Aviso enviado a $confirmedSent contacto(s), falló en $failedSent."
            else ->
                "Error: No se pudo enviar el aviso SMS a $names."
        }

        return SosSmsResult(
            sentCount = confirmedSent,
            failedCount = failedSent,
            includedLocation = isLocationValid(location),
            statusMessage = statusMessage,
            recipientStatuses = statusMap.values.toList()
        )
    }

    private suspend fun sendSingleSmsWithStatus(
        context: Context,
        smsManager: SmsManager,
        contact: SeniorContact,
        messageBody: String
    ): Boolean {
        val uniqueSentAction = "com.seniorlauncher.SMS_SENT_${UUID.randomUUID()}"
        val uniqueDeliveryAction = "com.seniorlauncher.SMS_DELIV_${UUID.randomUUID()}"
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val sentIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(uniqueSentAction).apply {
                putExtra(SosSmsStatusReceiver.EXTRA_PHONE, contact.phone)
                putExtra(SosSmsStatusReceiver.EXTRA_NAME, contact.name)
                putExtra(SosSmsStatusReceiver.EXTRA_IS_DELIVERY, false)
            },
            flags
        )

        val deliveryIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(uniqueDeliveryAction).apply {
                putExtra(SosSmsStatusReceiver.EXTRA_PHONE, contact.phone)
                putExtra(SosSmsStatusReceiver.EXTRA_NAME, contact.name)
                putExtra(SosSmsStatusReceiver.EXTRA_IS_DELIVERY, true)
            },
            flags
        )

        return runCatching {
            withTimeoutOrNull(SMS_AWAIT_TIMEOUT_MS) {
                suspendCancellableCoroutine<Boolean> { continuation ->
                    val sentReceiver = object : BroadcastReceiver() {
                        override fun onReceive(recvContext: Context?, intent: Intent?) {
                            runCatching { context.unregisterReceiver(this) }
                            val ok = (resultCode == Activity.RESULT_OK)
                            val st = if (ok) SmsDeliveryStatus.SENT else SmsDeliveryStatus.ERROR
                            val msg = if (ok) "SMS enviado a la red" else "Error en el envío (código $resultCode)"
                            updateRecipientStatus(contact.name, contact.phone, st, msg)
                            if (continuation.isActive) continuation.resume(ok)
                        }
                    }

                    val deliveryReceiver = object : BroadcastReceiver() {
                        override fun onReceive(recvContext: Context?, intent: Intent?) {
                            runCatching { context.unregisterReceiver(this) }
                            val ok = (resultCode == Activity.RESULT_OK)
                            if (ok) {
                                updateRecipientStatus(
                                    contact.name,
                                    contact.phone,
                                    SmsDeliveryStatus.DELIVERED,
                                    "SMS entregado a ${contact.name}"
                                )
                            }
                        }
                    }

                    val filterSent = IntentFilter(uniqueSentAction)
                    val filterDeliv = IntentFilter(uniqueDeliveryAction)

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        context.registerReceiver(sentReceiver, filterSent, Context.RECEIVER_NOT_EXPORTED)
                        context.registerReceiver(deliveryReceiver, filterDeliv, Context.RECEIVER_NOT_EXPORTED)
                    } else {
                        context.registerReceiver(sentReceiver, filterSent)
                        context.registerReceiver(deliveryReceiver, filterDeliv)
                    }

                    continuation.invokeOnCancellation {
                        runCatching { context.unregisterReceiver(sentReceiver) }
                        runCatching { context.unregisterReceiver(deliveryReceiver) }
                    }

                    val parts = smsManager.divideMessage(messageBody)
                    if (parts.size > 1) {
                        val sentIntents = ArrayList<PendingIntent>(parts.size).apply {
                            repeat(parts.size) { add(sentIntent) }
                        }
                        val delivIntents = ArrayList<PendingIntent>(parts.size).apply {
                            repeat(parts.size) { add(deliveryIntent) }
                        }
                        smsManager.sendMultipartTextMessage(contact.phone, null, parts, sentIntents, delivIntents)
                    } else {
                        smsManager.sendTextMessage(contact.phone, null, messageBody, sentIntent, deliveryIntent)
                    }
                }
            } ?: false
        }.getOrDefault(false)
    }

    /**
     * Construye el cuerpo del SMS de auxilio incluyendo coordenadas válidas y hora.
     */
    fun buildSosMessage(location: Location?): String {
        return if (isLocationValid(location) && location != null) {
            val lat = location.latitude
            val lon = location.longitude
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(location.time))
            "EMERGENCIA: Necesito ayuda urgente. Mi ubicación aproximada a las $timeStr: https://maps.google.com/?q=$lat,$lon"
        } else {
            "EMERGENCIA: He pulsado el botón de emergencia y necesito ayuda urgente. (Ubicación GPS no disponible)"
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
