package com.seniorlauncher.ui.contacts

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.domain.CallLaunchResult
import com.seniorlauncher.domain.CallManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel para la pantalla de Contactos Favoritos.
 * Gestiona la selección de contacto, confirmación y lanzamiento de llamadas o videollamadas WhatsApp.
 */
class ContactsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SeniorLauncherApp

    val contacts: StateFlow<List<SeniorContact>> = app.contactRepository.contactsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    private val _selectedContact = MutableStateFlow<SeniorContact?>(null)
    val selectedContact: StateFlow<SeniorContact?> = _selectedContact.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val isWhatsAppInstalled: Boolean
        get() = CallManager.isWhatsAppInstalled(getApplication())

    fun onContactClicked(contact: SeniorContact) {
        _selectedContact.value = contact
    }

    fun dismissSelection() {
        _selectedContact.value = null
    }

    fun callSelectedContact() {
        val contact = _selectedContact.value ?: return
        _selectedContact.value = null
        when (val result = CallManager.placePhoneCall(getApplication(), contact.phone)) {
            CallLaunchResult.Launched -> Unit
            is CallLaunchResult.FallbackOpened -> _feedbackMessage.value = result.message
            is CallLaunchResult.Failed -> _feedbackMessage.value = result.message
        }
    }

    fun videoCallSelectedContact() {
        val contact = _selectedContact.value ?: return
        _selectedContact.value = null
        when (val result = CallManager.startWhatsAppVideoCall(getApplication(), contact.phone)) {
            CallLaunchResult.Launched -> Unit
            is CallLaunchResult.FallbackOpened -> _feedbackMessage.value = result.message
            is CallLaunchResult.Failed -> _feedbackMessage.value = result.message
        }
    }

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }
}
