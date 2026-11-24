package com.seniorlauncher.domain

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.seniorlauncher.data.model.SeniorContact

/**
 * Gestor del tono de llamada y vibración para Senior Launcher.
 *
 * Reglas de negocio:
 * 1. Si la llamada proviene de uno de los contactos favoritos (principales), DEBE sonar
 *    incluso si el teléfono está en modo silencio, no molestar o modo descanso nocturno
 *    (utilizando canal de alarma o ringtone con bypass de silencio).
 * 2. Si la llamada NO proviene de un contacto favorito, solo suena si el teléfono no está
 *    en silencio ni vibración (RINGER_MODE_NORMAL). Si está en vibración, vibra. Si está en silencio, calla.
 */
object CallRingerManager {

    @Volatile
    private var currentRingtone: Ringtone? = null

    @Volatile
    private var isPlaying: Boolean = false

    /**
     * Determina si debe sonar o vibrar según el número que llama, los contactos favoritos,
     * el estado del audio y el filtro de No Molestar (Zen mode / interruption filter).
     */
    fun shouldRing(
        phoneNumber: String,
        favoriteContacts: List<SeniorContact>,
        ringerMode: Int,
        interruptionFilter: Int = NotificationManager.INTERRUPTION_FILTER_ALL
    ): RingDecision {
        val isFavorite = isFavoriteNumber(phoneNumber, favoriteContacts)
        if (isFavorite) {
            return RingDecision(ring = true, vibrate = true, bypassSilent = true)
        }

        // Si NO es favorito y el teléfono está en modo No Molestar (silencio prioritario/total/alarmas)
        val isDndActive = interruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                interruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        if (isDndActive) {
            return RingDecision(ring = false, vibrate = false, bypassSilent = false)
        }

        return when (ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> RingDecision(ring = true, vibrate = true, bypassSilent = false)
            AudioManager.RINGER_MODE_VIBRATE -> RingDecision(ring = false, vibrate = true, bypassSilent = false)
            else -> RingDecision(ring = false, vibrate = false, bypassSilent = false)
        }
    }

    /**
     * Compara el número entrante con la lista de contactos favoritos usando los últimos 9 dígitos
     * para ignorar diferencias de prefijo internacional (+34, etc.).
     */
    fun isFavoriteNumber(incomingNumber: String, favoriteContacts: List<SeniorContact>): Boolean {
        if (incomingNumber.isBlank()) return false
        val incomingKey = MissedCallsReader.phoneMatchKey(incomingNumber)
        if (incomingKey.isEmpty()) return false
        return favoriteContacts.any { contact ->
            MissedCallsReader.phoneMatchKey(contact.phone) == incomingKey
        }
    }

    /**
     * Inicia la reproducción del tono y vibración si corresponde.
     */
    @Synchronized
    fun startRinging(
        context: Context,
        phoneNumber: String,
        favoriteContacts: List<SeniorContact>
    ) {
        if (isPlaying) return

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val interruptionFilter = notificationManager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        val decision = shouldRing(phoneNumber, favoriteContacts, ringerMode, interruptionFilter)

        if (!decision.ring && !decision.vibrate) {
            return
        }

        isPlaying = true

        // 1. Reproducir sonido si decision.ring == true
        if (decision.ring) {
            runCatching {
                val ringtoneUri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

                val ringtone = RingtoneManager.getRingtone(context, ringtoneUri)
                if (ringtone != null) {
                    val usage = if (decision.bypassSilent) {
                        // USAGE_ALARM garantiza reproducción audible incluso durante silencio o modo descanso
                        AudioAttributes.USAGE_ALARM
                    } else {
                        AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                    }

                    ringtone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ringtone.isLooping = true
                    }
                    ringtone.play()
                    currentRingtone = ringtone
                }
            }
        }

        // 2. Iniciar vibración si decision.vibrate == true
        if (decision.vibrate) {
            startVibrating(context, decision.bypassSilent)
        }
    }

    /**
     * Detiene inmediatamente la reproducción del tono y la vibración.
     */
    @Synchronized
    fun stopRinging(context: Context) {
        isPlaying = false
        runCatching {
            currentRingtone?.let {
                if (it.isPlaying) {
                    it.stop()
                }
            }
        }
        currentRingtone = null
        stopVibrating(context)
    }

    private fun startVibrating(context: Context, bypassSilent: Boolean) {
        runCatching {
            val vibrator = getVibrator(context) ?: return
            val pattern = longArrayOf(0, 1000, 1000) // 1s vibra, 1s pausa, repetir en bucle
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(pattern, 0)
                val attributes = AudioAttributes.Builder()
                    .setUsage(if (bypassSilent) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                vibrator.vibrate(effect, attributes)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, 0)
            }
        }
    }

    private fun stopVibrating(context: Context) {
        runCatching {
            val vibrator = getVibrator(context) ?: return
            vibrator.cancel()
        }
    }

    @Suppress("DEPRECATION")
    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    data class RingDecision(
        val ring: Boolean,
        val vibrate: Boolean,
        val bypassSilent: Boolean
    )
}
