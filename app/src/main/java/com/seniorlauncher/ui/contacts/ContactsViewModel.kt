package com.seniorlauncher.ui.contacts

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.domain.CallManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel de la pantalla de contactos favoritos.
 */
class ContactsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SeniorLauncherApp

    val contacts: StateFlow<List<SeniorContact>> = app.contactRepository.contactsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val isWhatsAppInstalled: Boolean
        get() = CallManager.isWhatsAppInstalled(getApplication())

    private val _selectedContact = MutableStateFlow<SeniorContact?>(null)
    val selectedContact: StateFlow<SeniorContact?> = _selectedContact.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun selectContact(contact: SeniorContact) {
        _selectedContact.value = contact
    }

    fun clearSelection() {
        _selectedContact.value = null
    }

    fun callSelectedContact() {
        val contact = _selectedContact.value ?: return
        _selectedContact.value = null
        val error = CallManager.callPhone(getApplication(), contact.phone)
        if (error != null) {
            _feedbackMessage.value = error
        }
    }

    fun videoCallSelectedContact() {
        val contact = _selectedContact.value ?: return
        _selectedContact.value = null
        val message = CallManager.startWhatsAppVideoCall(getApplication(), contact.phone)
        if (message != null) {
            _feedbackMessage.value = message
        }
    }

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }
}
