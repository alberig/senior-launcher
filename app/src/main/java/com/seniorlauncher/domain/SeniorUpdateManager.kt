package com.seniorlauncher.domain

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Gestor de actualizaciones remotas OTA (Over-The-Air) para Inicio Fácil.
 * Consulta la última versión publicada en GitHub Releases (alberig/senior-launcher),
 * descarga el APK y procede a la instalación de forma desatendida o guiada.
 */
object SeniorUpdateManager {

    private const val TAG = "SeniorUpdateManager"
    private const val GITHUB_REPO = "alberig/senior-launcher"
    private const val API_URL = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"

    data class UpdateInfo(
        val tagName: String,
        val versionName: String,
        val versionCode: Int,
        val releaseNotes: String,
        val downloadUrl: String,
        val apkFileName: String
    )

    sealed class CheckResult {
        data class UpdateAvailable(val info: UpdateInfo) : CheckResult()
        object UpToDate : CheckResult()
        data class Error(val message: String) : CheckResult()
    }

    /**
     * Comprueba en GitHub Releases si hay una versión más reciente.
     */
    suspend fun checkForUpdate(context: Context): CheckResult = withContext(Dispatchers.IO) {
        try {
            val url = URL(API_URL)
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
            conn.setRequestProperty("User-Agent", "SeniorLauncher-Android")

            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext CheckResult.Error("HTTP ${conn.responseCode}: ${conn.responseMessage}")
            }

            val response = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(response)
            val tagName = json.optString("tag_name", "").trim()
            val releaseNotes = json.optString("body", "")

            // Buscar el asset .apk correspondiente a Inicio Fácil (ignorando el APK de Mi Día si comparten release)
            val assets = json.optJSONArray("assets") ?: return@withContext CheckResult.Error("No hay archivos adjuntos en el release.")
            var downloadUrl = ""
            var apkName = ""
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name", "")
                val lower = name.lowercase()
                if (lower.endsWith(".apk") && !lower.contains("mi-dia") && !lower.contains("midia")) {
                    downloadUrl = asset.optString("browser_download_url", "")
                    apkName = name
                    break
                }
            }

            if (downloadUrl.isEmpty()) {
                return@withContext CheckResult.Error("No se encontró ningún archivo APK en la última versión de GitHub.")
            }

            // Extraer versión del tag (ej: "v1.2" o "1.2")
            val cleanVer = tagName.removePrefix("v").removePrefix("V")
            val currentVersionCode = getAppVersionCode(context)
            val currentVersionName = getAppVersionName(context)

            // Intentar extraer versionCode numérico si está en el tag o nombre (o comparar semver)
            val isNewer = isRemoteNewer(cleanVer, currentVersionName)

            if (isNewer) {
                CheckResult.UpdateAvailable(
                    UpdateInfo(
                        tagName = tagName,
                        versionName = cleanVer,
                        versionCode = 0,
                        releaseNotes = releaseNotes,
                        downloadUrl = downloadUrl,
                        apkFileName = apkName.ifEmpty { "senior_launcher_update.apk" }
                    )
                )
            } else {
                CheckResult.UpToDate
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error comprobando actualizaciones", e)
            CheckResult.Error(e.message ?: "Error de conexión con GitHub")
        }
    }

    /**
     * Descarga el APK en el directorio de caché privado para actualizaciones.
     */
    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Int) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        try {
            val updateDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outputFile = File(updateDir, "senior_launcher_latest.apk")
            if (outputFile.exists()) {
                outputFile.delete()
            }

            var currentUrl = downloadUrl
            var redirectCount = 0
            val maxRedirects = 5
            var conn: HttpURLConnection

            while (true) {
                val url = URL(currentUrl)
                conn = url.openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 20000
                conn.readTimeout = 30000
                conn.setRequestProperty("User-Agent", "SeniorLauncher-Android")

                val status = conn.responseCode
                if (status == HttpURLConnection.HTTP_MOVED_TEMP ||
                    status == HttpURLConnection.HTTP_MOVED_PERM ||
                    status == 307 || status == 308
                ) {
                    currentUrl = conn.getHeaderField("Location")
                    redirectCount++
                    if (redirectCount > maxRedirects) return@withContext null
                    continue
                }
                break
            }

            val totalLength = conn.contentLength
            var downloaded = 0L

            conn.inputStream.use { input ->
                FileOutputStream(outputFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloaded += bytesRead
                        if (totalLength > 0) {
                            val progress = ((downloaded * 100) / totalLength).toInt()
                            onProgress(progress)
                        }
                    }
                }
            }

            if (outputFile.length() > 0) {
                outputFile
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error descargando APK", e)
            null
        }
    }

    data class OtaUiState(
        val currentVersion: String,
        val latestVersion: String? = null,
        val stepLabel: String = "",
        val progress: Float? = null,
        val isBusy: Boolean = false,
        val isSuccess: Boolean = false,
        val isError: Boolean = false
    )

    fun computeDownloadProgress(downloaded: Long, total: Long): Int {
        if (total <= 0L) return 0
        return ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
    }

    /**
     * Comprueba si es seguro iniciar una actualización OTA ahora mismo (3.5b):
     * - Jamás durante una llamada activa (ni manual ni automática).
     * - Las instalaciones automáticas solo en ventana nocturna (22:00 a 08:00).
     */
    fun canInstallUpdateNow(
        isInActiveCall: Boolean,
        currentHourOfDay: Int,
        isManualByCaregiver: Boolean
    ): Boolean {
        if (isInActiveCall) return false
        if (isManualByCaregiver) return true
        val h = currentHourOfDay.coerceIn(0, 23)
        return h >= 22 || h < 8
    }

    /**
     * Calcula el SHA-256 hexadecimal en minúsculas de un archivo descargado (3.5a).
     */
    fun computeSha256(file: File): String? {
        if (!file.exists()) return null
        return runCatching {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    fun verifySha256IfProvided(file: File, expectedSha256: String?): Boolean {
        val expected = expectedSha256?.trim()?.lowercase().orEmpty()
        if (expected.isEmpty()) return true
        val actual = computeSha256(file) ?: return false
        return actual.equals(expected, ignoreCase = true)
    }

    /**
     * Inicia la instalación del APK descargado.
     * Prioriza instalación silenciosa en modo Device Owner, luego ACTION_VIEW + FileProvider.
     * Nunca instala si hay una llamada en curso.
     */
    fun installApk(
        context: Context,
        apkFile: File,
        expectedSha256: String? = null,
        isManualByCaregiver: Boolean = true
    ): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        val inCall = SeniorInCallService.activeCallState.value != null
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        if (!canInstallUpdateNow(inCall, hour, isManualByCaregiver)) return false
        if (!verifySha256IfProvided(apkFile, expectedSha256)) return false
        // Si Inicio Fácil es Device Owner, instalación 100% silenciosa sin ningún prompt a la usuaria
        if (DeviceOwnerPolicyManager.installApkSilentlyIfDeviceOwner(context, apkFile)) {
            return true
        }
        return try {
            installViaIntent(context, apkFile)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error lanzando instalador ACTION_VIEW, probando PackageInstaller", e)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && canInstallPackages(context)) {
                    installViaPackageInstaller(context, apkFile)
                    true
                } else {
                    false
                }
            } catch (ex: Exception) {
                Log.e(TAG, "Error instalando APK con PackageInstaller", ex)
                false
            }
        }
    }

    /**
     * Comprueba si la aplicación tiene permiso para instalar paquetes.
     */
    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    /**
     * Abre los ajustes del sistema para permitir la instalación de aplicaciones desconocidas a Inicio Fácil.
     */
    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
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

        session.openWrite("package", 0, apkFile.length()).use { out ->
            apkFile.inputStream().use { input ->
                input.copyTo(out)
            }
            session.fsync(out)
        }

        val intent = Intent(context, SeniorUpdateReceiver::class.java).apply {
            action = SeniorUpdateReceiver.ACTION_INSTALL_STATUS
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            sessionId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        session.commit(pendingIntent.intentSender)
        session.close()
    }

    private fun installViaIntent(context: Context, apkFile: File) {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun getAppVersionName(context: Context): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
    }

    fun getAppVersionCode(context: Context): Long {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
        } catch (e: Exception) {
            1L
        }
    }

    /**
     * Compara números de versión en formato semver (ej: "1.1" vs "1.0" o "1.2.3" vs "1.2.0")
     */
    private fun isRemoteNewer(remote: String, local: String): Boolean {
        try {
            val rParts = remote.split(".").map { it.filter { char -> char.isDigit() }.toIntOrNull() ?: 0 }
            val lParts = local.split(".").map { it.filter { char -> char.isDigit() }.toIntOrNull() ?: 0 }
            val maxLen = maxOf(rParts.size, lParts.size)
            for (i in 0 until maxLen) {
                val r = rParts.getOrElse(i) { 0 }
                val l = lParts.getOrElse(i) { 0 }
                if (r > l) return true
                if (r < l) return false
            }
            return false
        } catch (e: Exception) {
            return remote != local
        }
    }
}
