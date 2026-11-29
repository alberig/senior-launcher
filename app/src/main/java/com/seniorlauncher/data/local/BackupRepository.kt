package com.seniorlauncher.data.local

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.seniorlauncher.data.model.HomeActionId
import com.seniorlauncher.data.model.LauncherBackupData
import com.seniorlauncher.data.model.SeniorContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/**
 * Gestor para exportar e importar copias de seguridad de Senior Launcher.
 */
class BackupRepository(
    private val context: Context,
    private val dataStore: LauncherDataStore,
    private val contactRepository: ContactRepository,
    private val whatsAppRepository: WhatsAppRepository
) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private suspend fun buildBackupData(): LauncherBackupData {
        val config = dataStore.configFlow.first()
        val favorites = contactRepository.contactsFlow.first()
        val others = contactRepository.otherContactsFlow.first()
        val allowedApps = dataStore.allowedAppsFlow.first()
        val alarms = dataStore.savedAlarmsFlow.first()
        val (pinHash, pinSalt) = dataStore.getPinSecurityData()

        // Recoger fotos de contactos existentes y codificarlas a Base64 para portabilidad completa
        val photosBase64 = mutableMapOf<String, String>()
        val allContacts = favorites + others
        allContacts.forEach { contact ->
            contact.photoPath?.let { path ->
                val file = File(path)
                if (file.exists() && file.isFile) {
                    runCatching {
                        val bytes = file.readBytes()
                        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        photosBase64[contact.id] = b64
                    }
                }
            }
        }

        return LauncherBackupData(
            version = 1,
            createdAt = System.currentTimeMillis(),
            darkTheme = config.darkTheme,
            onboardingCompleted = config.onboardingCompleted,
            emergencyNumber = config.emergencyNumber,
            pinHash = pinHash,
            pinSalt = pinSalt,
            visibleButtons = config.visibleButtons.map { it.name },
            buttonOrder = config.buttonOrder.map { it.name },
            allowedApps = allowedApps.toList(),
            simpleWhatsAppEnabled = config.simpleWhatsAppEnabled,
            allowGroupReplyByVoice = config.allowGroupReplyByVoice,
            favoriteContacts = favorites,
            otherContacts = others,
            whatsAppMessages = emptyList(), // Por privacidad, se excluyen los mensajes de la copia de seguridad JSON
            savedAlarms = alarms,
            contactPhotosBase64 = photosBase64
        )
    }

    /**
     * Genera y escribe el JSON de copia de seguridad en el URI seleccionado por el usuario.
     */
    suspend fun exportBackup(targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val backup = buildBackupData()
            val jsonString = json.encodeToString(backup)
            context.contentResolver.openOutputStream(targetUri)?.use { outputStream ->
                OutputStreamWriter(outputStream).use { writer ->
                    writer.write(jsonString)
                }
            } ?: throw IllegalStateException("No se pudo abrir el destino para escribir el archivo.")
        }
    }

    /**
     * Genera un archivo JSON temporal en la caché y devuelve un URI compartible seguro (content://)
     * para enviarlo mediante Intent.ACTION_SEND a Google Drive, WhatsApp, Telegram, correo, etc.
     */
    suspend fun createShareableBackupUri(): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val backup = buildBackupData()
            val jsonString = json.encodeToString(backup)

            val backupsDir = File(context.cacheDir, "backups").apply { mkdirs() }
            val backupFile = File(backupsDir, "copia_inicio_facil_${System.currentTimeMillis() / 1000}.json")

            FileOutputStream(backupFile).use { outputStream ->
                OutputStreamWriter(outputStream).use { writer ->
                    writer.write(jsonString)
                }
            }

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                backupFile
            )
        }
    }

    /**
     * Lee e importa los datos desde el URI seleccionado, restableciendo la configuración y contenidos.
     */
    suspend fun importBackup(sourceUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    reader.readText()
                }
            } ?: throw IllegalStateException("No se pudo leer el archivo de copia de seguridad.")

            val backup = json.decodeFromString<LauncherBackupData>(content)

            // 1. Restaurar configuración general
            dataStore.setDarkTheme(backup.darkTheme)
            dataStore.setOnboardingCompleted(backup.onboardingCompleted)
            dataStore.setEmergencyNumber(backup.emergencyNumber)
            dataStore.setSimpleWhatsAppEnabled(backup.simpleWhatsAppEnabled)
            dataStore.setAllowGroupReplyByVoice(backup.allowGroupReplyByVoice)

            // Restaurar botones
            if (backup.visibleButtons.isNotEmpty()) {
                val buttons = backup.visibleButtons.mapNotNull { name ->
                    runCatching { HomeActionId.valueOf(name) }.getOrNull()
                }.toSet()
                if (buttons.isNotEmpty()) dataStore.setVisibleHomeButtons(buttons)
            }
            if (backup.buttonOrder.isNotEmpty()) {
                val order = backup.buttonOrder.mapNotNull { name ->
                    runCatching { HomeActionId.valueOf(name) }.getOrNull()
                }
                if (order.isNotEmpty()) dataStore.setHomeButtonOrder(order)
            }

            // Restaurar apps permitidas
            dataStore.setAllowedApps(backup.allowedApps.toSet())

            // Restaurar PIN
            if (backup.pinHash.isNotEmpty() && backup.pinSalt.isNotEmpty()) {
                dataStore.restorePinSecurityData(backup.pinHash, backup.pinSalt)
            }

            // 2. Restaurar fotos en disco y reasignar rutas locales en los contactos
            val photosDir = File(context.filesDir, "contact_photos").apply { mkdirs() }
            val restoredFavorites = backup.favoriteContacts.map { contact ->
                val base64 = backup.contactPhotosBase64[contact.id]
                if (base64 != null) {
                    val destFile = File(photosDir, "${contact.id}.jpg")
                    runCatching {
                        val bytes = Base64.decode(base64, Base64.DEFAULT)
                        destFile.writeBytes(bytes)
                        contact.copy(photoPath = destFile.absolutePath)
                    }.getOrDefault(contact)
                } else {
                    contact
                }
            }

            val restoredOthers = backup.otherContacts.map { contact ->
                val base64 = backup.contactPhotosBase64[contact.id]
                if (base64 != null) {
                    val destFile = File(photosDir, "${contact.id}.jpg")
                    runCatching {
                        val bytes = Base64.decode(base64, Base64.DEFAULT)
                        destFile.writeBytes(bytes)
                        contact.copy(photoPath = destFile.absolutePath)
                    }.getOrDefault(contact)
                } else {
                    contact
                }
            }

            dataStore.saveContacts(restoredFavorites)
            dataStore.saveOtherContacts(restoredOthers)

            // 3. Restaurar mensajes de WhatsApp
            whatsAppRepository.restoreMessages(backup.whatsAppMessages)

            // 4. Restaurar alarmas
            if (backup.savedAlarms.isNotEmpty()) {
                dataStore.saveAlarms(backup.savedAlarms)
            }

            backup.favoriteContacts.size + backup.otherContacts.size
        }
    }
}
