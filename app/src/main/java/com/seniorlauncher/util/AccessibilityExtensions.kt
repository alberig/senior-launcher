package com.seniorlauncher.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Emite una vibración suave y breve como confirmación táctil al pulsar un botón.
 * Maneja de forma segura dispositivos sin vibrador o distintas versiones de Android.
 */
fun Context.vibrateSoftly() {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        if (vibrator?.hasVibrator() == true) {
            vibrator.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    } catch (_: SecurityException) {
        // Ignorar si el permiso de vibración fue restringido por el sistema
    }
}
