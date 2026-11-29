package com.seniorlauncher.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.LauncherRoute
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.LauncherConfig
import com.seniorlauncher.domain.AppNotificationCounts
import com.seniorlauncher.domain.BatteryMonitor
import com.seniorlauncher.domain.BatteryStatus
import com.seniorlauncher.domain.MissedCallsReader
import com.seniorlauncher.domain.SeniorNotificationListener
import com.seniorlauncher.domain.SystemAppLauncher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel de la pantalla principal y estado de navegación del launcher.
 * Gestiona el estado de configuración, batería, avisos de notificaciones (WhatsApp, Instagram)
 * y recuento de llamadas perdidas.
 */
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SeniorLauncherApp
    private val batteryMonitor = BatteryMonitor(application)

    val config: StateFlow<LauncherConfig?> = app.dataStore.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    val batteryStatus: StateFlow<BatteryStatus> = batteryMonitor.status
    val notificationCounts: StateFlow<AppNotificationCounts> = SeniorNotificationListener.counts

    private val _missedCallsCount = MutableStateFlow(0)
    val missedCallsCount: StateFlow<Int> = _missedCallsCount.asStateFlow()

    private val _currentRoute = MutableStateFlow(LauncherRoute.HOME)
    val currentRoute: StateFlow<LauncherRoute> = _currentRoute.asStateFlow()

    private val _onboardingStep = MutableStateFlow(1)
    val onboardingStep: StateFlow<Int> = _onboardingStep.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        batteryMonitor.start()
        refreshBadges()
    }

    fun refreshBadges() {
        SeniorNotificationListener.refreshNow()
        viewModelScope.launch {
            val contacts = app.contactRepository.contactsFlow.first()
            val clearedBefore = app.dataStore.lastMissedCallsClearedFlow.first()
            val missedList = MissedCallsReader.getRecentMissedCalls(
                context = app,
                favoriteContacts = contacts,
                clearedBeforeMillis = clearedBefore
            )
            _missedCallsCount.value = missedList.sumOf { it.count }
        }
    }

    fun navigateTo(route: LauncherRoute) {
        _currentRoute.value = route
        if (route == LauncherRoute.HOME) {
            refreshBadges()
        }
    }

    fun setOnboardingStep(step: Int) {
        val coerced = step.coerceIn(1, 5)
        _onboardingStep.value = coerced
        viewModelScope.launch {
            app.dataStore.setOnboardingStep(coerced)
        }
    }

    fun openMessages() {
        com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(getApplication(), "APP_OPEN", "WhatsApp")
        val error = SystemAppLauncher.openMessagesOrWhatsApp(getApplication())
        if (error != null) _feedbackMessage.value = error
    }

    fun openCamera() {
        com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(getApplication(), "APP_OPEN", "Cámara")
        val error = SystemAppLauncher.openCamera(getApplication())
        if (error != null) _feedbackMessage.value = error
    }

    fun openPhotos() {
        com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(getApplication(), "APP_OPEN", "Fotos")
        val error = SystemAppLauncher.openPhotos(getApplication())
        if (error != null) _feedbackMessage.value = error
    }

    fun openInstagram() {
        com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(getApplication(), "APP_OPEN", "Instagram")
        val error = SystemAppLauncher.openInstagram(getApplication())
        if (error != null) _feedbackMessage.value = error
    }

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        batteryMonitor.stop()
    }
}
