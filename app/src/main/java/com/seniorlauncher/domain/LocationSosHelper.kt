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
    val timestampMillis: Long = System.currentTimeMillis(),
    val sosSessionId: String = ""
)

/**
 * Resultado global del envío de SMS de emergencia SOS.
 */
data class SosSmsResult(
    val sentCount: Int,
    val failedCount: Int,
    val includedLocation: Boolean,
    val statusMessage: String,
    val recipientStatuses: List<RecipientSmsStatus> = emptyList(),
    val sosSessionId: String = ""
)

/**
 * Receptor global independiente para recibir confirmaciones de envío (sentIntent)
 * y entrega (deliveryIntent) aunque la app pase a segundo plano.
 */
class SosSmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val action = intent?.action ?: return
        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID).orEmpty()
        val phone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val isDelivery = intent.getBooleanExtra(EXTRA_IS_DELIVERY, false)
        val partIndex = intent.getIntExtra(EXTRA_PART_INDEX, 0)
        val totalParts = intent.getIntExtra(EXTRA_TOTAL_PARTS, 1)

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
            SmsDeliveryStatus.DELIVERED -> "SMS entregado"
            SmsDeliveryStatus.ERROR -> if (isDelivery) "Fallo de entrega por el operador" else "Error al enviar a la red"
            SmsDeliveryStatus.PENDING -> "Pendiente de envío..."
            SmsDeliveryStatus.UNKNOWN -> "Estado desconocido"
        }

        LocationSosHelper.updateRecipientStatus(
            sessionId = sessionId,
            name = name,
            phone = phone,
            status = newStatus,
            text = text,
            isDelivery = isDelivery,
            partIndex = partIndex,
            totalParts = totalParts
        )
    }

    companion object {
        const val ACTION_SMS_STATUS = "com.seniorlauncher.SMS_STATUS_NOTIFICATION"
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_PHONE = "extra_phone"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_IS_DELIVERY = "extra_is_delivery"
        const val EXTRA_PART_INDEX = "extra_part_index"
        const val EXTRA_TOTAL_PARTS = "extra_total_parts"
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
    // Estructuras para tracking multipart: Key = "sessionId_phone" -> Set de partes confirmadas
    private val sentPartsMap = ConcurrentHashMap<String, MutableSet<Int>>()
    private val deliveredPartsMap = ConcurrentHashMap<String, MutableSet<Int>>()

    @Volatile
    var activeSessionId: String = ""
        internal set

    internal fun resetStatus() {
        statusMap.clear()
        sentPartsMap.clear()
        deliveredPartsMap.clear()
        _liveRecipientStatuses.value = emptyList()
    }

    internal fun updateRecipientStatus(
        sessionId: String,
        name: String,
        phone: String,
        status: SmsDeliveryStatus,
        text: String,
        isDelivery: Boolean = false,
        partIndex: Int = 0,
        totalParts: Int = 1
    ) {
        // Ignorar callbacks pertenecientes a una sesión SOS anterior
        if (sessionId.isNotEmpty() && activeSessionId.isNotEmpty() && sessionId != activeSessionId) {
            return
        }

        val partKey = "${sessionId}_$phone"

        val resolvedStatus: SmsDeliveryStatus
        val resolvedText: String

        if (status == SmsDeliveryStatus.PENDING) {
            resolvedStatus = SmsDeliveryStatus.PENDING
            resolvedText = text
        } else if (status == SmsDeliveryStatus.ERROR) {
            resolvedStatus = SmsDeliveryStatus.ERROR
            resolvedText = text
        } else if (isDelivery) {
            val parts = deliveredPartsMap.computeIfAbsent(partKey) { ConcurrentHashMap.newKeySet() }
            parts.add(partIndex)
            if (parts.size >= totalParts) {
                resolvedStatus = SmsDeliveryStatus.DELIVERED
                resolvedText = "SMS entregado en el móvil"
            } else {
                // Sigue en SENT hasta que todas las partes sean entregadas
                val current = statusMap[phone]
                resolvedStatus = current?.status ?: SmsDeliveryStatus.SENT
                resolvedText = current?.statusText ?: "Enviado a la red (entregando partes ${parts.size}/$totalParts)..."
            }
        } else {
            // Callback de SENT
            val parts = sentPartsMap.computeIfAbsent(partKey) { ConcurrentHashMap.newKeySet() }
            parts.add(partIndex)
            val current = statusMap[phone]
            // Si ya estaba DELIVERED, no lo degradamos a SENT
            if (current?.status == SmsDeliveryStatus.DELIVERED) {
                resolvedStatus = SmsDeliveryStatus.DELIVERED
                resolvedText = current.statusText
            } else if (parts.size >= totalParts) {
                resolvedStatus = SmsDeliveryStatus.SENT
                resolvedText = "SMS enviado a la red"
            } else {
                resolvedStatus = SmsDeliveryStatus.PENDING
                resolvedText = "Enviando partes ${parts.size}/$totalParts a la red..."
            }
        }

        val entry = RecipientSmsStatus(
            recipientName = name,
            phoneNumber = phone,
            status = resolvedStatus,
            statusText = resolvedText,
            sosSessionId = sessionId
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

        val sessionId = UUID.randomUUID().toString()
        activeSessionId = sessionId

        statusMap.clear()
        sentPartsMap.clear()
        deliveredPartsMap.clear()

        recipients.forEach { contact ->
            val entry = RecipientSmsStatus(
                recipientName = contact.name,
                phoneNumber = contact.phone,
                status = SmsDeliveryStatus.PENDING,
                statusText = "Pendiente de envío...",
                sosSessionId = sessionId
            )
            statusMap[contact.phone] = entry
        }
        _liveRecipientStatuses.value = statusMap.values.toList()

        // Disparamos el envío a cada destinatario en paralelo mediante corrutinas de IO
        withContext(Dispatchers.IO) {
            val smsManager = getSmsManager(context)

            val deferredJobs = recipients.map { contact ->
                async {
                    sendSingleSmsWithStatus(context, smsManager, contact, messageBody, sessionId)
                }
            }
            deferredJobs.awaitAll()
        }

        val names = recipients.joinToString(", ") { it.name }
        val statusMessage = "Enviando aviso de ayuda a $names..."

        return SosSmsResult(
            sentCount = recipients.size,
            failedCount = 0,
            includedLocation = isLocationValid(location),
            statusMessage = statusMessage,
            recipientStatuses = statusMap.values.toList(),
            sosSessionId = sessionId
        )
    }

    private fun sendSingleSmsWithStatus(
        context: Context,
        smsManager: SmsManager,
        contact: SeniorContact,
        messageBody: String,
        sessionId: String
    ) {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        runCatching {
            val parts = smsManager.divideMessage(messageBody)
            val totalParts = parts.size

            if (totalParts > 1) {
                val sentIntents = ArrayList<PendingIntent>(totalParts)
                val delivIntents = ArrayList<PendingIntent>(totalParts)

                for (i in 0 until totalParts) {
                    val sentIntent = PendingIntent.getBroadcast(
                        context,
                        (contact.phone.hashCode() * 31 + i) and 0x7FFFFFFF,
                        Intent(context, SosSmsStatusReceiver::class.java).apply {
                            action = SosSmsStatusReceiver.ACTION_SMS_STATUS
                            putExtra(SosSmsStatusReceiver.EXTRA_SESSION_ID, sessionId)
                            putExtra(SosSmsStatusReceiver.EXTRA_PHONE, contact.phone)
                            putExtra(SosSmsStatusReceiver.EXTRA_NAME, contact.name)
                            putExtra(SosSmsStatusReceiver.EXTRA_IS_DELIVERY, false)
                            putExtra(SosSmsStatusReceiver.EXTRA_PART_INDEX, i)
                            putExtra(SosSmsStatusReceiver.EXTRA_TOTAL_PARTS, totalParts)
                        },
                        flags
                    )
                    val delivIntent = PendingIntent.getBroadcast(
                        context,
                        (contact.phone.hashCode() * 31 + i + 1000) and 0x7FFFFFFF,
                        Intent(context, SosSmsStatusReceiver::class.java).apply {
                            action = SosSmsStatusReceiver.ACTION_SMS_STATUS
                            putExtra(SosSmsStatusReceiver.EXTRA_SESSION_ID, sessionId)
                            putExtra(SosSmsStatusReceiver.EXTRA_PHONE, contact.phone)
                            putExtra(SosSmsStatusReceiver.EXTRA_NAME, contact.name)
                            putExtra(SosSmsStatusReceiver.EXTRA_IS_DELIVERY, true)
                            putExtra(SosSmsStatusReceiver.EXTRA_PART_INDEX, i)
                            putExtra(SosSmsStatusReceiver.EXTRA_TOTAL_PARTS, totalParts)
                        },
                        flags
                    )
                    sentIntents.add(sentIntent)
                    delivIntents.add(delivIntent)
                }

                smsManager.sendMultipartTextMessage(contact.phone, null, parts, sentIntents, delivIntents)
            } else {
                val sentIntent = PendingIntent.getBroadcast(
                    context,
                    contact.phone.hashCode() and 0x7FFFFFFF,
                    Intent(context, SosSmsStatusReceiver::class.java).apply {
                        action = SosSmsStatusReceiver.ACTION_SMS_STATUS
                        putExtra(SosSmsStatusReceiver.EXTRA_SESSION_ID, sessionId)
                        putExtra(SosSmsStatusReceiver.EXTRA_PHONE, contact.phone)
                        putExtra(SosSmsStatusReceiver.EXTRA_NAME, contact.name)
                        putExtra(SosSmsStatusReceiver.EXTRA_IS_DELIVERY, false)
                        putExtra(SosSmsStatusReceiver.EXTRA_PART_INDEX, 0)
                        putExtra(SosSmsStatusReceiver.EXTRA_TOTAL_PARTS, 1)
                    },
                    flags
                )

                val deliveryIntent = PendingIntent.getBroadcast(
                    context,
                    (contact.phone.hashCode() + 1) and 0x7FFFFFFF,
                    Intent(context, SosSmsStatusReceiver::class.java).apply {
                        action = SosSmsStatusReceiver.ACTION_SMS_STATUS
                        putExtra(SosSmsStatusReceiver.EXTRA_SESSION_ID, sessionId)
                        putExtra(SosSmsStatusReceiver.EXTRA_PHONE, contact.phone)
                        putExtra(SosSmsStatusReceiver.EXTRA_NAME, contact.name)
                        putExtra(SosSmsStatusReceiver.EXTRA_IS_DELIVERY, true)
                        putExtra(SosSmsStatusReceiver.EXTRA_PART_INDEX, 0)
                        putExtra(SosSmsStatusReceiver.EXTRA_TOTAL_PARTS, 1)
                    },
                    flags
                )

                smsManager.sendTextMessage(contact.phone, null, messageBody, sentIntent, deliveryIntent)
            }
        }.onFailure { error ->
            updateRecipientStatus(
                sessionId = sessionId,
                name = contact.name,
                phone = contact.phone,
                status = SmsDeliveryStatus.ERROR,
                text = "Error al enviar: ${error.message ?: "Fallo de red"}"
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
