package com.seniorlauncher.ui.apps

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.AppItem
import com.seniorlauncher.domain.AppPackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * ViewModel para la pantalla "Mis aplicaciones" que muestra solo las apps permitidas por el cuidador.
 */
class AllowedAppsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SeniorLauncherApp

    private val _allowedApps = MutableStateFlow<List<AppItem>>(emptyList())
    val allowedApps: StateFlow<List<AppItem>> = _allowedApps.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        viewModelScope.launch {
            app.dataStore.allowedAppsFlow.collectLatest { allowedSet ->
                _isLoading.value = true
                val installed = app.appPackageManager.getInstalledApps(allowedSet)
                _allowedApps.value = AppPackageManager.filterAllowedApps(installed, allowedSet)
                _isLoading.value = false
            }
        }
    }

    fun launchApp(packageName: String) {
        val appItem = _allowedApps.value.find { it.packageName == packageName }
        val label = appItem?.label ?: packageName
        com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(app, "APP_OPEN", label)
        val opened = app.appPackageManager.launchApp(packageName)
        if (!opened) {
            _errorMessage.value = "No se pudo abrir esta aplicación."
        }
    }

    fun dismissError() {
        _errorMessage.value = null
    }
}
