package com.seniorlauncher.domain

import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.app.admin.SystemUpdatePolicy
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import java.io.File

/**
 * Gestor de políticas MDM cuando Inicio Fácil opera en modo Device Owner.
 * Si la app no es Device Owner, todos los métodos degradan de forma segura retornando false.
 */
object DeviceOwnerPolicyManager {

    private const val TAG = "DeviceOwnerPolicy"
    private const val OFFICIAL_WHATSAPP_PACKAGE = "com.whatsapp"

    fun isDeviceOwner(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return dpm.isDeviceOwnerApp(context.packageName)
    }

    internal fun computeMaintenanceWindowMinutes(startHour: Int, endHour: Int): Pair<Int, Int> {
        val safeStart = startHour.coerceIn(0, 23) * 60
        val safeEnd = endHour.coerceIn(0, 23) * 60
        return if (safeStart == safeEnd) {
            120 to 300 // 02:00 - 05:00 por defecto
        } else {
            safeStart to safeEnd
        }
    }

    /**
     * Configura Android para instalar actualizaciones del sistema operativo automáticamente
     * dentro de una ventana nocturna (por defecto 02:00 a 05:00) sin molestar a la usuaria.
     */
    fun applyNightlySystemUpdatePolicy(
        context: Context,
        startHour: Int = 2,
        endHour: Int = 5
    ): Boolean {
        if (!isDeviceOwner(context)) return false
        return runCatching {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val admin = SeniorDeviceAdminReceiver.componentName(context)
            val (startMin, endMin) = computeMaintenanceWindowMinutes(startHour, endHour)
            val policy = SystemUpdatePolicy.createWindowedInstallPolicy(startMin, endMin)
            dpm.setSystemUpdatePolicy(admin, policy)
            true
        }.getOrElse { e ->
            Log.w(TAG, "No se pudo aplicar SystemUpdatePolicy: ${e.javaClass.simpleName}")
            false
        }
    }

    /**
     * Oculta o muestra el WhatsApp oficial en el teléfono cuando el cuidador activa el puente Homelab.
     */
    fun setOfficialWhatsAppHidden(context: Context, hidden: Boolean): Boolean {
        if (!isDeviceOwner(context)) return false
        return runCatching {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val admin = SeniorDeviceAdminReceiver.componentName(context)
            dpm.setApplicationHidden(admin, OFFICIAL_WHATSAPP_PACKAGE, hidden)
        }.getOrElse { e ->
            Log.w(TAG, "No se pudo cambiar visibilidad de WhatsApp: ${e.javaClass.simpleName}")
            false
        }
    }

    /**
     * Instala un APK (:app o :mi-dia) de forma 100% silenciosa sin ningún diálogo en pantalla
     * cuando Inicio Fácil es Device Owner.
     */
    fun installApkSilentlyIfDeviceOwner(context: Context, apkFile: File): Boolean {
        if (!isDeviceOwner(context) || !apkFile.exists() || apkFile.length() <= 0L) return false
        return runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            val sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)
            session.openWrite("silent_ota_package", 0, apkFile.length()).use { out ->
                apkFile.inputStream().use { input -> input.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, SeniorUpdateReceiver::class.java).apply {
                action = SeniorUpdateReceiver.ACTION_INSTALL_STATUS
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, intent, flags)
            session.commit(pendingIntent.intentSender)
            session.close()
            true
        }.getOrElse { e ->
            Log.e(TAG, "Error en instalación silenciosa Device Owner: ${e.javaClass.simpleName}")
            false
        }
    }
}
