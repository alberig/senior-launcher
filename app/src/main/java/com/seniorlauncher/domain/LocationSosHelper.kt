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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
    fun isLocationValid(
        loc: Location?,
        currentTimeMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (loc == null) return false
        val locTime = runCatching { loc.time }.getOrDefault(0L)
        val ageMs = (currentTimeMs - locTime).coerceAtLeast(0L)
        if (ageMs > MAX_LOCATION_AGE_MS) return false
        val hasAcc = runCatching { loc.hasAccuracy() }.getOrDefault(false)
        val acc = if (hasAcc) runCatching { loc.accuracy }.getOrDefault(0f) else 0f
        if (hasAcc && acc > MAX_ACCURACY_METERS) return false
        return true
    }

    /**
     * Valida coordenadas y timestamp numéricos directamente (testable en unit tests sin mock de framework).
     */
    fun isCoordinateValid(
        timeMs: Long,
        accuracyMeters: Float,
        hasAccuracy: Boolean = true,
        currentTimeMs: Long = System.currentTimeMillis()
    ): Boolean {
        val ageMs = (currentTimeMs - timeMs).coerceAtLeast(0L)
        if (ageMs > MAX_LOCATION_AGE_MS) return false
        if (hasAccuracy && accuracyMeters > MAX_ACCURACY_METERS) return false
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

        // Disparamos el envío a cada destinatario en paralelo mediante corrutinas de IO
        withContext(Dispatchers.IO) {
            val smsManager = getSmsManager(context)

            val deferredJobs = recipients.map { contact ->
                async {
                    sendSingleSmsWithStatus(context, smsManager, contact, messageBody)
                }
            }
            deferredJobs.awaitAll()
        }

        val names = recipients.joinToString(", ") { it.name }
        val statusMessage = "Aviso de ayuda enviado a $names."

        return SosSmsResult(
            sentCount = recipients.size,
            failedCount = 0,
            includedLocation = isLocationValid(location),
            statusMessage = statusMessage,
            recipientStatuses = statusMap.values.toList()
        )
    }

    private fun sendSingleSmsWithStatus(
        context: Context,
        smsManager: SmsManager,
        contact: SeniorContact,
        messageBody: String
    ) {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        // Intent explícito para SosSmsStatusReceiver declarado en AndroidManifest.xml
        val sentIntent = PendingIntent.getBroadcast(
            context,
            contact.phone.hashCode(),
            Intent(context, SosSmsStatusReceiver::class.java).apply {
                action = SosSmsStatusReceiver.ACTION_SMS_STATUS
                putExtra(SosSmsStatusReceiver.EXTRA_PHONE, contact.phone)
                putExtra(SosSmsStatusReceiver.EXTRA_NAME, contact.name)
                putExtra(SosSmsStatusReceiver.EXTRA_IS_DELIVERY, false)
            },
            flags
        )

        val deliveryIntent = PendingIntent.getBroadcast(
            context,
            contact.phone.hashCode() + 1,
            Intent(context, SosSmsStatusReceiver::class.java).apply {
                action = SosSmsStatusReceiver.ACTION_SMS_STATUS
                putExtra(SosSmsStatusReceiver.EXTRA_PHONE, contact.phone)
                putExtra(SosSmsStatusReceiver.EXTRA_NAME, contact.name)
                putExtra(SosSmsStatusReceiver.EXTRA_IS_DELIVERY, true)
            },
            flags
        )

        runCatching {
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
        }.onFailure { error ->
            updateRecipientStatus(
                contact.name,
                contact.phone,
                SmsDeliveryStatus.ERROR,
                "Error al enviar: ${error.message ?: "Fallo de módem"}"
            )
        }
    }

    /**
     * Construye el cuerpo del SMS de auxilio incluyendo coordenadas válidas y hora.
     */
    fun buildSosMessage(location: Location?): String {
        return if (isLocationValid(location) && location != null) {
            val lat = runCatching { location.latitude }.getOrDefault(0.0)
            val lon = runCatching { location.longitude }.getOrDefault(0.0)
            val locTime = runCatching { location.time }.getOrDefault(System.currentTimeMillis())
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(locTime))
            formatSosMessage(lat, lon, timeStr)
        } else {
            "EMERGENCIA: He pulsado el botón de emergencia y necesito ayuda urgente. (Ubicación GPS no disponible)"
        }
    }

    /**
     * Formatea el mensaje con coordenadas directas.
     */
    fun formatSosMessage(lat: Double, lon: Double, timeStr: String): String {
        return "EMERGENCIA: Necesito ayuda urgente. Mi ubicación aproximada a las $timeStr: https://maps.google.com/?q=$lat,$lon"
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
