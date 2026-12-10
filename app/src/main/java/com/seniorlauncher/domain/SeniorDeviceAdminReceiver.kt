package com.seniorlauncher.domain

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Receptor DeviceAdmin / Device Owner para control MDM ligero de Inicio Fácil:
 * - Actualizaciones OTA 100% silenciosas de :app y :mi-dia (cero prompts a la usuaria)
 * - Ocultación remota de com.whatsapp cuando el Puente Homelab está activo
 * - Ventana nocturna automática de actualizaciones del sistema operativo (02:00-05:00)
 *
 * Activación única por cable ADB (sin cuentas en el dispositivo):
 *   adb shell dpm set-device-owner com.seniorlauncher/.domain.SeniorDeviceAdminReceiver
 */
class SeniorDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Log.i(TAG, "SeniorDeviceAdminReceiver activado")
        DeviceOwnerPolicyManager.applyNightlySystemUpdatePolicy(context, 2, 5)
    }

    companion object {
        private const val TAG = "SeniorDeviceAdmin"

        fun componentName(context: Context): ComponentName {
            return ComponentName(context.applicationContext, SeniorDeviceAdminReceiver::class.java)
        }
    }
}
