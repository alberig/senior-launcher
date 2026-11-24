package com.seniorlauncher.ui.sos

import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.domain.CallManager
import com.seniorlauncher.domain.LocationSosHelper
import com.seniorlauncher.util.vibrateSoftly
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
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
    data class Triggered(
        val callStatus: String,
        val smsStatus: String,
        val emergencyNumber: String = "112"
    ) : SosUiState
}

/**
 * ViewModel para gestionar la cuenta atrás de emergencia SOS:
 * 1. Obtiene la ubicación GPS en paralelo en segundo plano MIENTRAS corre la cuenta atrás
 *    (con la app en primer plano, evitando restricciones de background en Android 10+).
 * 2. Al llegar a 0: primero envía el SMS con la ubicación ya obtenida (o última conocida),
 *    y a continuación lanza el marcador con ACTION_DIAL hacia el 112 para confirmación del usuario.
 */
class SosViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SeniorLauncherApp

    private val _uiState = MutableStateFlow<SosUiState>(
        SosUiState.CountingDown(secondsLeft = COUNTDOWN_SECONDS, emergencyNumber = "112")
    )
    val uiState: StateFlow<SosUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null
    private var locationJob: kotlinx.coroutines.Deferred<Location?>? = null

    fun startCountdown() {
        countdownJob?.cancel()
        locationJob?.cancel()

        // 1. Obtener ubicación en paralelo mientras la app está en primer plano durante la cuenta atrás
        locationJob = viewModelScope.async {
            LocationSosHelper.fetchLocation(getApplication())
        }

        // 2. Gestionar la cuenta atrás (7 segundos) y ejecutar la acción al llegar a 0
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

            // Al llegar a 0, ejecutar SOS con la ubicación obtenida
            val prefetchedLocation = locationJob?.await()
            executeSos(emergencyNumber, prefetchedLocation)
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        locationJob?.cancel()
        locationJob = null
    }

    private suspend fun executeSos(emergencyNumber: String, location: Location?) {
        _uiState.value = SosUiState.Triggered(
            callStatus = "Abriendo teléfono de emergencias ($emergencyNumber)...",
            smsStatus = "Enviando aviso por SMS a tus familiares...",
            emergencyNumber = emergencyNumber
        )

        // 1. Enviar SMS con la ubicación válida obtenida (o aviso sin ubicación)
        val recipients = app.contactRepository.sosRecipientsFlow.first()
        val smsResult = LocationSosHelper.sendSosSmsToRecipients(
            context = getApplication(),
            recipients = recipients,
            prefetchedLocation = location
        )

        // 2. Abrir el marcador telefónico con ACTION_DIAL (nunca automatizar llamada al 112)
        val dialError = CallManager.dialPhone(getApplication(), emergencyNumber)
        val callStatus = if (dialError == null) {
            "PULSA EL BOTÓN VERDE PARA LLAMAR AL $emergencyNumber"
        } else {
            "Abre el teléfono para llamar al $emergencyNumber"
        }

        _uiState.value = SosUiState.Triggered(
            callStatus = callStatus,
            smsStatus = smsResult.statusMessage,
            emergencyNumber = emergencyNumber
        )
    }

    override fun onCleared() {
        super.onCleared()
        cancelCountdown()
    }

    companion object {
        const val COUNTDOWN_SECONDS = 20
    }
}
