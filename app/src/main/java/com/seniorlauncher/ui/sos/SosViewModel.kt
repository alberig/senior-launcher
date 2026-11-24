package com.seniorlauncher.ui.sos

import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.domain.CallManager
import com.seniorlauncher.domain.LocationSosHelper
import com.seniorlauncher.domain.RecipientSmsStatus
import com.seniorlauncher.domain.SmsDeliveryStatus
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
        val emergencyNumber: String = "112",
        val recipientStatuses: List<RecipientSmsStatus> = emptyList()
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
    private var statusObservationJob: Job? = null

    init {
        // Observar en tiempo real los cambios de estado emitidos por LocationSosHelper.liveRecipientStatuses
        statusObservationJob = viewModelScope.launch {
            LocationSosHelper.liveRecipientStatuses.collect { statuses ->
                val current = _uiState.value
                if (current is SosUiState.Triggered) {
                    _uiState.value = current.copy(
                        recipientStatuses = statuses
                    )
                }
            }
        }
    }

    fun startCountdown() {
        countdownJob?.cancel()
        locationJob?.cancel()

        // 1. Obtener ubicación en paralelo mientras la app está en primer plano durante la cuenta atrás
        locationJob = viewModelScope.async {
            LocationSosHelper.fetchLocation(getApplication())
        }

        // 2. Gestionar la cuenta atrás (20 segundos) y ejecutar la acción al llegar a 0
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

            // Al llegar a 0, obtener la ubicación sin bloquear ante excepciones
            val prefetchedLocation = runCatching { locationJob?.await() }.getOrNull()
            executeSos(emergencyNumber, prefetchedLocation)
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        locationJob?.cancel()
        locationJob = null
    }

    private fun executeSos(emergencyNumber: String, location: Location?) {
        // Abrir inmediatamente el marcador telefónico sin esperar a la red ni a los SMS
        val dialError = CallManager.dialPhone(getApplication(), emergencyNumber)
        val initialCallStatus = if (dialError == null) {
            "PULSA EL BOTÓN VERDE PARA LLAMAR AL $emergencyNumber"
        } else {
            "Abre el teléfono para llamar al $emergencyNumber"
        }

        _uiState.value = SosUiState.Triggered(
            callStatus = initialCallStatus,
            smsStatus = "Enviando aviso de ayuda a tus familiares...",
            emergencyNumber = emergencyNumber,
            recipientStatuses = LocationSosHelper.liveRecipientStatuses.value
        )

        // Lanzar el envío de SMS en paralelo y en segundo plano sin retrasar el 112
        viewModelScope.launch {
            val recipients = app.contactRepository.sosRecipientsFlow.first()
            val smsResult = LocationSosHelper.sendSosSmsToRecipients(
                context = getApplication(),
                recipients = recipients,
                prefetchedLocation = location
            )

            val current = _uiState.value
            if (current is SosUiState.Triggered) {
                _uiState.value = current.copy(
                    smsStatus = smsResult.statusMessage,
                    recipientStatuses = smsResult.recipientStatuses.ifEmpty { current.recipientStatuses }
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelCountdown()
    }

    companion object {
        const val COUNTDOWN_SECONDS = 20
    }
}
