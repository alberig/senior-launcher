package com.seniorlauncher.ui.sos

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.domain.CallManager
import com.seniorlauncher.domain.LocationSosHelper
import com.seniorlauncher.util.vibrateSoftly
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Estados de la pantalla de emergencia SOS.
 */
sealed interface SosUiState {
    data class CountingDown(val secondsLeft: Int, val emergencyNumber: String) : SosUiState
    data class Triggered(val callStatus: String, val smsStatus: String) : SosUiState
}

/**
 * ViewModel para gestionar la cuenta atrás de 5 segundos cancelable,
 * la llamada inmediata al número de emergencia y el envío paralelo de SMS con ubicación.
 */
class SosViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SeniorLauncherApp

    private val _uiState = MutableStateFlow<SosUiState>(
        SosUiState.CountingDown(secondsLeft = COUNTDOWN_SECONDS, emergencyNumber = "112")
    )
    val uiState: StateFlow<SosUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            val config = app.dataStore.configFlow.first()
            val emergencyNumber = config.emergencyNumber

            for (sec in COUNTDOWN_SECONDS downTo 1) {
                _uiState.value = SosUiState.CountingDown(
                    secondsLeft = sec,
                    emergencyNumber = emergencyNumber
                )
                getApplication<Application>().vibrateSoftly()
                delay(1_000L)
            }

            executeSos(emergencyNumber)
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
    }

    private fun executeSos(emergencyNumber: String) {
        // Lanzar la llamada de emergencia de inmediato sin esperar al timeout de GPS
        val callErrorOrFallback = CallManager.callPhone(getApplication(), emergencyNumber)
        val callStatus = callErrorOrFallback ?: "Llamando a $emergencyNumber..."

        _uiState.value = SosUiState.Triggered(
            callStatus = callStatus,
            smsStatus = "Buscando ubicación y enviando SMS a contactos SOS..."
        )

        viewModelScope.launch {
            val recipients = app.contactRepository.sosRecipientsFlow.first()
            val smsResult = LocationSosHelper.sendSosSmsToRecipients(getApplication(), recipients)
            _uiState.value = SosUiState.Triggered(
                callStatus = callStatus,
                smsStatus = smsResult.statusMessage
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
    }

    companion object {
        const val COUNTDOWN_SECONDS = 5
    }
}
