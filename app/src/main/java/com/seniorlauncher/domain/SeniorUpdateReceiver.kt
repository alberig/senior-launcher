package com.seniorlauncher.domain

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receptor para registrar el resultado de las instalaciones de actualización OTA.
 */
class SeniorUpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_INSTALL_STATUS) {
            val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

            when (status) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirmIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                    if (confirmIntent != null) {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(confirmIntent) }
                    }
                }
                PackageInstaller.STATUS_SUCCESS -> {
                    Log.i("SeniorUpdateReceiver", "Actualización instalada con éxito.")
                    CoroutineScope(Dispatchers.IO).launch {
                        SeniorAnalyticsManager.sendTelegramMessage("✅ *Inicio Fácil actualizado con éxito a la nueva versión.*")
                    }
                }
                else -> {
                    Log.e("SeniorUpdateReceiver", "Error en instalación OTA: status=$status, msg=$message")
                    CoroutineScope(Dispatchers.IO).launch {
                        SeniorAnalyticsManager.sendTelegramMessage("⚠️ *Fallo al instalar actualización de Inicio Fácil:* $message")
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_STATUS = "com.seniorlauncher.action.INSTALL_STATUS"
    }
}

