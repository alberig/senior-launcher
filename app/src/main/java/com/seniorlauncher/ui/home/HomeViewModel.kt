package com.seniorlauncher.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.LauncherConfig
import com.seniorlauncher.domain.BatteryMonitor
import com.seniorlauncher.domain.BatteryStatus
import com.seniorlauncher.domain.FlashlightController
import com.seniorlauncher.domain.SystemAppLauncher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel de la pantalla principal del launcher.
 * Gestiona el estado de configuración, batería, linterna y lanzamiento de apps básicas.
 */
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SeniorLauncherApp
    private val batteryMonitor = BatteryMonitor(application)
    private val flashlightController = FlashlightController(application)

    val config: StateFlow<LauncherConfig> = app.dataStore.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LauncherConfig()
    )

    val batteryStatus: StateFlow<BatteryStatus> = batteryMonitor.status
    val isTorchOn: StateFlow<Boolean> = flashlightController.isTorchOn

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        batteryMonitor.start()
        flashlightController.start()
    }

    fun toggleTorch() {
        val error = flashlightController.toggle()
        if (error != null) {
            _feedbackMessage.value = error
        }
    }

    fun openMessages() {
        val error = SystemAppLauncher.openMessagesOrWhatsApp(getApplication())
        if (error != null) _feedbackMessage.value = error
    }

    fun openCamera() {
        val error = SystemAppLauncher.openCamera(getApplication())
        if (error != null) _feedbackMessage.value = error
    }

    fun openPhotos() {
        val error = SystemAppLauncher.openPhotos(getApplication())
        if (error != null) _feedbackMessage.value = error
    }

    fun openInstagram() {
        val error = SystemAppLauncher.openInstagram(getApplication())
        if (error != null) _feedbackMessage.value = error
    }

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        batteryMonitor.stop()
        flashlightController.stop()
    }
}
