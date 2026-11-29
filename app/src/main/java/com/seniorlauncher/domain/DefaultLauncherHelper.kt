package com.seniorlauncher.domain

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

/**
 * Utilidad para comprobar y solicitar establecer Inicio Fácil como lanzador predeterminado.
 * Usa RoleManager en Android 10+ (API 29+) y ajustes de inicio en API 26-28.
 */
object DefaultLauncherHelper {

    /**
     * Comprueba si esta aplicación es actualmente el launcher predeterminado del sistema.
     */
    fun isDefaultLauncher(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolveInfo?.activityInfo?.packageName == context.packageName
    }

    /**
     * Crea el Intent adecuado para pedir establecer como launcher predeterminado.
     * En API 29+ usa RoleManager.createRequestRoleIntent(ROLE_HOME).
     * En API 26-28 abre la pantalla de ajustes de aplicaciones de inicio.
     */
    fun createSetDefaultLauncherIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }

    /**
     * Abre directamente la pantalla de selección del launcher de inicio del sistema
     * para que con 1 solo toque el usuario pueda seleccionar 'Inicio de One UI' (Samsung).
     */
    fun openHomeSettings(context: Context) {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * Intenta abrir directamente la pantalla principal de Samsung One UI Home.
     */
    fun launchSamsungHomeDirectly(context: Context): Boolean {
        val samsungLauncherPkg = "com.sec.android.app.launcher"
        val launchIntent = context.packageManager.getLaunchIntentForPackage(samsungLauncherPkg)
        return if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        } else {
            false
        }
    }
}
