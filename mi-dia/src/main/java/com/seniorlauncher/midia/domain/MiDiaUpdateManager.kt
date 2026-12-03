package com.seniorlauncher.midia.domain

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Gestor de actualizaciones remotas OTA (Over-The-Air) para Mi Día.
 * Consulta los Releases de GitHub (alberig/senior-launcher) buscando el release más reciente
 * que incluya un APK de Mi Día (*mi-dia*.apk o *midia*.apk), permitiendo publicar tanto
 * releases dedicados (ej. midia-v1.1) como releases conjuntos con Inicio Fácil (ej. v1.2).
 */
object MiDiaUpdateManager {

    private const val TAG = "MiDiaUpdateManager"
    private const val GITHUB_REPO = "alberig/senior-launcher"
    private const val RELEASES_API_URL = "https://api.github.com/repos/$GITHUB_REPO/releases?per_page=15"

    data class UpdateInfo(
        val tagName: String,
        val versionName: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val apkFileName: String
    )

    sealed class CheckResult {
        data class UpdateAvailable(val info: UpdateInfo) : CheckResult()
        data class UpToDate(val currentVersion: String) : CheckResult()
        data class Error(val message: String) : CheckResult()
    }

    suspend fun checkForUpdate(context: Context): CheckResult = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "MiDia-Android")
            }

            val response = try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    return@withContext CheckResult.Error("HTTP ${conn.responseCode}: ${conn.responseMessage}")
                }
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }

            val releases = JSONArray(response)
            val currentVersionName = getAppVersionName(context)

            // Buscar el primer release no borrador que contenga un APK de Mi Día
            for (r in 0 until releases.length()) {
                val rel = releases.optJSONObject(r) ?: continue
                if (rel.optBoolean("draft", false)) continue

                val assets = rel.optJSONArray("assets") ?: continue
                var downloadUrl = ""
                var apkName = ""
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val lower = name.lowercase()
                    if (lower.endsWith(".apk") && (lower.contains("mi-dia") || lower.contains("midia"))) {
                        downloadUrl = asset.optString("browser_download_url", "")
                        apkName = name
                        break
                    }
                }
                if (downloadUrl.isEmpty()) continue

                val tagName = rel.optString("tag_name", "").trim()
                val releaseNotes = rel.optString("body", "").trim()
                val remoteVersion = extractVersionFromTag(tagName)

                return@withContext if (isRemoteNewer(remoteVersion, currentVersionName)) {
                    CheckResult.UpdateAvailable(
                        UpdateInfo(
                            tagName = tagName,
                            versionName = remoteVersion,
                            releaseNotes = releaseNotes,
                            downloadUrl = downloadUrl,
                            apkFileName = apkName.ifEmpty { "mi-dia-update.apk" }
                        )
                    )
                } else {
                    CheckResult.UpToDate(currentVersionName)
                }
            }

            CheckResult.UpToDate(currentVersionName)
        } catch (e: Exception) {
            Log.e(TAG, "Error comprobando actualizaciones de Mi Día", e)
            CheckResult.Error(e.message ?: "Error de conexión con GitHub")
        }
    }

    fun computeDownloadProgress(downloaded: Long, total: Long): Int {
        if (total <= 0L) return 0
        return ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Int) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        try {
            val updateDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outputFile = File(updateDir, "mi_dia_latest.apk")
            if (outputFile.exists()) outputFile.delete()

            var currentUrl = downloadUrl
            var redirectCount = 0
            val maxRedirects = 6
            var conn: HttpURLConnection

            while (true) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "MiDia-Android")
                }
                val status = conn.responseCode
                if (status == HttpURLConnection.HTTP_MOVED_TEMP ||
                    status == HttpURLConnection.HTTP_MOVED_PERM ||
                    status == HttpURLConnection.HTTP_SEE_OTHER ||
                    status == 307 || status == 308
                ) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || redirectCount >= maxRedirects) return@withContext null
                    currentUrl = location
                    redirectCount++
                } else {
                    break
                }
            }

            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    Log.e(TAG, "Descarga APK fallida: HTTP ${conn.responseCode}")
                    return@withContext null
                }
                val totalBytes = conn.contentLengthLong
                var downloadedBytes = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(outputFile).use { output ->
                        val buffer = ByteArray(8192)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0L) {
                                onProgress(computeDownloadProgress(downloadedBytes, totalBytes))
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }

            if (outputFile.exists() && outputFile.length() > 100_000L) outputFile else null
        } catch (e: Exception) {
            Log.e(TAG, "Error descargando APK de Mi Día", e)
            null
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        // En Samsung/Android 12+, ACTION_VIEW + FileProvider abre el instalador nativo en primer plano
        // de forma mucho más fiable que PackageInstaller.Session desde un BroadcastReceiver.
        if (installViaActionView(context, apkFile)) {
            return true
        }
        return try {
            installViaPackageInstaller(context, apkFile)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error en instalación OTA de Mi Día", e)
            false
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    private fun installViaPackageInstaller(context: Context, apkFile: File) {
        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }

        val sessionId = packageInstaller.createSession(params)
        val session = packageInstaller.openSession(sessionId)

        session.openWrite("mi_dia_package", 0, apkFile.length()).use { out ->
            apkFile.inputStream().use { input ->
                input.copyTo(out)
            }
            session.fsync(out)
        }

        val intent = Intent(context, MiDiaUpdateReceiver::class.java).apply {
            action = MiDiaUpdateReceiver.ACTION_INSTALL_STATUS
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(context, sessionId, intent, flags)
        session.commit(pendingIntent.intentSender)
        session.close()
    }

    private fun installViaActionView(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error lanzando instalador de APK", e)
            false
        }
    }

    fun getAppVersionName(context: Context): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    /**
     * Extrae la versión numérica de tags como "midia-v1.2", "mi-dia-1.1.3", "v1.2" o "1.2".
     */
    internal fun extractVersionFromTag(tag: String): String {
        val match = Regex("(\\d+(?:\\.\\d+)*)").find(tag)
        return match?.groupValues?.get(1) ?: "0.0"
    }

    internal fun isRemoteNewer(remote: String, current: String): Boolean {
        val rParts = remote.split(".").mapNotNull { it.toIntOrNull() }
        val cParts = current.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }
}
