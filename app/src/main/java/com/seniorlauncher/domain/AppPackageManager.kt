package com.seniorlauncher.domain

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.seniorlauncher.data.model.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Consulta y filtra las aplicaciones instaladas en el dispositivo usando PackageManager.
 * Funciona con el bloque <queries> del AndroidManifest sin requerir QUERY_ALL_PACKAGES.
 */
class AppPackageManager(private val context: Context) {

    /**
     * Obtiene la lista ordenada alfabéticamente de aplicaciones lanzables instaladas,
     * marcando cuáles están permitidas por el cuidador.
     */
    suspend fun getInstalledApps(allowedPackages: Set<String>): List<AppItem> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                    AppItem(
                        packageName = pkg,
                        label = label,
                        icon = icon,
                        isAllowed = pkg in allowedPackages
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }

    /**
     * Lanza una aplicación por su packageName. Devuelve true si pudo abrirse.
     */
    fun launchApp(packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    companion object {
        /**
         * Filtra una lista de aplicaciones para mostrar únicamente las permitidas por el cuidador.
         * Función pura para facilitar tests unitarios.
         */
        fun filterAllowedApps(apps: List<AppItem>, allowedPackages: Set<String>): List<AppItem> =
            apps.filter { it.packageName in allowedPackages }
                .map { it.copy(isAllowed = true) }
    }
}
