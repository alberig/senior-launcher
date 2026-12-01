package com.seniorlauncher.midia.domain

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import com.seniorlauncher.midia.data.local.MiDiaConfigStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receptor para el resultado de las instalaciones OTA de Mi Día.
 */
class MiDiaUpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_STATUS) return

        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirmIntent) }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Log.i(TAG, "Mi Día actualizado con éxito por OTA.")
                notifyCaregiver(context, "✅ Mi Día se ha actualizado con éxito a la nueva versión.")
            }
            else -> {
                Log.e(TAG, "Error en instalación OTA de Mi Día: status=$status, msg=$message")
                notifyCaregiver(context, "⚠️ Fallo al actualizar Mi Día: $message")
            }
        }
    }

    private fun notifyCaregiver(context: Context, text: String) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val cfg = MiDiaConfigStore(context.applicationContext).getConfig()
                TelegramNoteService.sendCaregiverMessage(cfg, text)
            }
        }
    }

    companion object {
        private const val TAG = "MiDiaUpdateReceiver"
        const val ACTION_INSTALL_STATUS = "com.seniorlauncher.midia.action.INSTALL_STATUS"
    }
}
