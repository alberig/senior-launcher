package com.seniorlauncher.ui.caregiver

import android.app.Application
import android.net.Uri
import android.provider.ContactsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.local.PinSecurityHelper
import com.seniorlauncher.data.model.AppItem
import com.seniorlauncher.data.model.HomeActionId
import com.seniorlauncher.data.model.LauncherConfig
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.domain.AppPackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Datos leídos temporalmente tras elegir un contacto con ACTION_PICK (sin READ_CONTACTS).
 */
data class PickedContactData(
    val name: String,
    val phone: String,
    val photoUri: Uri? = null
)

/**
 * ViewModel compartido para todas las pantallas del Modo Cuidador.
 */
class CaregiverViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SeniorLauncherApp

    val config: StateFlow<LauncherConfig> = app.dataStore.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LauncherConfig()
    )

    val contacts: StateFlow<List<SeniorContact>> = app.contactRepository.contactsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val otherContacts: StateFlow<List<SeniorContact>> = app.contactRepository.otherContactsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val allowedApps: StateFlow<Set<String>> = app.dataStore.allowedAppsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptySet()
    )

    private val _installedApps = MutableStateFlow<List<AppItem>>(emptyList())
    val installedApps: StateFlow<List<AppItem>> = _installedApps.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = AppPackageManager(app).getInstalledApps(allowedApps.value)
            _installedApps.value = apps
        }
    }

    /**
     * Lee nombre y teléfono de una URI devuelta por Intent.ACTION_PICK
     * (el sistema otorga permiso temporal de lectura solo para esa URI).
     */
    fun extractPickedContact(uri: Uri, onExtracted: (PickedContactData) -> Unit) {
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) {
                runCatching {
                    val projection = arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ContactsContract.CommonDataKinds.Phone.PHOTO_URI
                    )
                    app.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                            val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                            val phone = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                            val photoUriStr = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                            val photoUri = photoUriStr?.let { Uri.parse(it) }
                            PickedContactData(name = name, phone = phone, photoUri = photoUri)
                        } else null
                    }
                }.getOrNull()
            }
            if (data != null) {
                onExtracted(data)
            } else {
                _statusMessage.value = "No se pudo leer el contacto seleccionado."
            }
        }
    }

    fun saveContact(
        id: String? = null,
        name: String,
        phone: String,
        isSosRecipient: Boolean,
        photoUri: Uri? = null,
        existingPhotoPath: String? = null,
        rotationDegrees: Int = 0,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = app.contactRepository.upsertContact(
                id = id,
                name = name,
                rawPhone = phone,
                isSosRecipient = isSosRecipient,
                photoUri = photoUri,
                existingPhotoPath = existingPhotoPath,
                rotationDegrees = rotationDegrees
            )
            result.onSuccess {
                _statusMessage.value = "Contacto guardado."
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Error al guardar el contacto."
            }
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            app.contactRepository.deleteContact(contactId)
            _statusMessage.value = "Contacto eliminado."
        }
    }

    fun moveContact(contactId: String, moveUp: Boolean) {
        viewModelScope.launch {
            app.contactRepository.moveContact(contactId, moveUp)
        }
    }

    fun moveOtherContact(contactId: String, moveUp: Boolean) {
        viewModelScope.launch {
            app.contactRepository.moveOtherContact(contactId, moveUp)
        }
    }

    fun sortOtherContactsAlphabetically() {
        viewModelScope.launch {
            app.contactRepository.sortOtherContactsAlphabetically()
            _statusMessage.value = "Contactos ordenados alfabéticamente (A-Z)."
        }
    }

    fun saveOtherContact(
        id: String? = null,
        name: String,
        phone: String,
        photoUri: Uri? = null,
        existingPhotoPath: String? = null,
        rotationDegrees: Int = 0,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = app.contactRepository.upsertOtherContact(
                id = id,
                name = name,
                rawPhone = phone,
                photoUri = photoUri,
                existingPhotoPath = existingPhotoPath,
                rotationDegrees = rotationDegrees
            )
            result.onSuccess {
                _statusMessage.value = "Contacto guardado en otros contactos."
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Error al guardar el contacto."
            }
        }
    }

    fun deleteOtherContact(contactId: String) {
        viewModelScope.launch {
            app.contactRepository.deleteOtherContact(contactId)
            _statusMessage.value = "Contacto eliminado de otros contactos."
        }
    }

    fun toggleAllowedApp(packageName: String) {
        viewModelScope.launch {
            val current = allowedApps.value.toMutableSet()
            if (packageName in current) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            app.dataStore.setAllowedApps(current)
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            app.dataStore.setDarkTheme(enabled)
        }
    }

    fun setEmergencyNumber(number: String) {
        viewModelScope.launch {
            app.dataStore.setEmergencyNumber(number)
            _statusMessage.value = "Número de emergencia actualizado."
        }
    }

    fun setSimpleWhatsAppEnabled(enabled: Boolean) {
        viewModelScope.launch {
            app.dataStore.setSimpleWhatsAppEnabled(enabled)
        }
    }

    fun setAllowGroupReplyByVoice(allowed: Boolean) {
        viewModelScope.launch {
            app.dataStore.setAllowGroupReplyByVoice(allowed)
        }
    }

    fun setCustomInCallUiEnabled(enabled: Boolean) {
        viewModelScope.launch {
            app.dataStore.setCustomInCallUiEnabled(enabled)
        }
    }

    fun toggleHomeButton(actionId: HomeActionId) {
        viewModelScope.launch {
            val current = config.value.visibleButtons.toMutableSet()
            if (actionId in current && current.size > 1) {
                current.remove(actionId)
            } else {
                current.add(actionId)
            }
            app.dataStore.setVisibleHomeButtons(current)
        }
    }

    fun moveHomeButtonUp(actionId: HomeActionId) {
        viewModelScope.launch {
            val order = config.value.buttonOrder.toMutableList()
            val index = order.indexOf(actionId)
            if (index > 0) {
                val temp = order[index - 1]
                order[index - 1] = order[index]
                order[index] = temp
                app.dataStore.setHomeButtonOrder(order)
            }
        }
    }

    fun moveHomeButtonDown(actionId: HomeActionId) {
        viewModelScope.launch {
            val order = config.value.buttonOrder.toMutableList()
            val index = order.indexOf(actionId)
            if (index in 0 until order.lastIndex) {
                val temp = order[index + 1]
                order[index + 1] = order[index]
                order[index] = temp
                app.dataStore.setHomeButtonOrder(order)
            }
        }
    }

    fun updatePin(newPin: String, onSuccess: () -> Unit = {}) {
        if (!PinSecurityHelper.isValidPinFormat(newPin)) {
            _statusMessage.value = "El PIN debe tener exactamente 4 dígitos."
            return
        }
        viewModelScope.launch {
            app.dataStore.setPin(newPin)
            _statusMessage.value = "PIN actualizado correctamente."
            onSuccess()
        }
    }

    fun resetOnboarding() {
        viewModelScope.launch {
            app.dataStore.setOnboardingCompleted(false)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    /**
     * Exporta la copia de seguridad al URI seleccionado.
     */
    fun exportBackup(targetUri: Uri) {
        viewModelScope.launch {
            app.backupRepository.exportBackup(targetUri)
                .onSuccess {
                    _statusMessage.value = "Copia de seguridad guardada correctamente."
                }
                .onFailure { error ->
                    _statusMessage.value = "Error al guardar la copia: ${error.message}"
                }
        }
    }

    /**
     * Genera un URI compartible seguro para enviar la copia de seguridad por WhatsApp, Drive, etc.
     */
    fun shareBackup(onUriReady: (Uri) -> Unit) {
        viewModelScope.launch {
            app.backupRepository.createShareableBackupUri()
                .onSuccess { uri ->
                    onUriReady(uri)
                }
                .onFailure { error ->
                    _statusMessage.value = "Error al preparar archivo para compartir: ${error.message}"
                }
        }
    }

    /**
     * Importa la copia de seguridad desde el URI seleccionado.
     */
    fun importBackup(sourceUri: Uri) {
        viewModelScope.launch {
            app.backupRepository.importBackup(sourceUri)
                .onSuccess { count ->
                    _statusMessage.value = "Copia de seguridad restaurada ($count contactos recuperados)."
                }
                .onFailure { error ->
                    _statusMessage.value = "Error al restaurar la copia: ${error.message}"
                }
        }
    }
}
