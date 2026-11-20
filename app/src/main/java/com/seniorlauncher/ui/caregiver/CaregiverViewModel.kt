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
    val phone: String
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
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    )
                    app.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                            val phone = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                            PickedContactData(name = name, phone = phone)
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
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = app.contactRepository.upsertContact(
                id = id,
                name = name,
                rawPhone = phone,
                isSosRecipient = isSosRecipient,
                photoUri = photoUri,
                existingPhotoPath = existingPhotoPath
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
}
