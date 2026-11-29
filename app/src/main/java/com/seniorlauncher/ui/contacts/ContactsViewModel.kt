package com.seniorlauncher.ui.contacts

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.domain.CallManager
import com.seniorlauncher.domain.MissedCallItem
import com.seniorlauncher.domain.MissedCallsReader
import com.seniorlauncher.domain.RecentCallItem
import com.seniorlauncher.domain.SeniorNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel de la pantalla de contactos favoritos y llamadas perdidas.
 */
class ContactsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SeniorLauncherApp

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

    private val _missedCalls = MutableStateFlow<List<MissedCallItem>>(emptyList())
    val missedCalls: StateFlow<List<MissedCallItem>> = _missedCalls.asStateFlow()

    private val _recentCalls = MutableStateFlow<List<RecentCallItem>>(emptyList())
    val recentCalls: StateFlow<List<RecentCallItem>> = _recentCalls.asStateFlow()

    val isWhatsAppInstalled: Boolean
        get() = CallManager.isWhatsAppInstalled(getApplication())

    private val _selectedContact = MutableStateFlow<SeniorContact?>(null)
    val selectedContact: StateFlow<SeniorContact?> = _selectedContact.asStateFlow()

    private val _selectedMissedCall = MutableStateFlow<MissedCallItem?>(null)
    val selectedMissedCall: StateFlow<MissedCallItem?> = _selectedMissedCall.asStateFlow()

    private val _selectedRecentCall = MutableStateFlow<RecentCallItem?>(null)
    val selectedRecentCall: StateFlow<RecentCallItem?> = _selectedRecentCall.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        refreshMissedCalls()
    }

    fun refreshMissedCalls() {
        viewModelScope.launch {
            val favs = app.contactRepository.contactsFlow.first()
            val others = app.contactRepository.otherContactsFlow.first()
            val combinedContacts = (favs + others).distinctBy { it.phone }
            val clearedBefore = app.dataStore.lastMissedCallsClearedFlow.first()
            val missed = MissedCallsReader.getRecentMissedCalls(
                context = app,
                favoriteContacts = combinedContacts,
                clearedBeforeMillis = clearedBefore
            )
            _missedCalls.value = missed
            _recentCalls.value = MissedCallsReader.getLastFiveCalls(
                context = app,
                favoriteContacts = combinedContacts
            )
            if (missed.isEmpty()) {
                SeniorNotificationListener.dismissMissedCallNotifications()
            }
        }
    }

    fun clearAllMissedCalls() {
        viewModelScope.launch {
            app.dataStore.setLastMissedCallsCleared(System.currentTimeMillis())
            _missedCalls.value = emptyList()
            SeniorNotificationListener.dismissMissedCallNotifications()
        }
    }

    fun selectContact(contact: SeniorContact) {
        _selectedContact.value = contact
    }

    fun sortOtherContactsAlphabetically() {
        viewModelScope.launch {
            app.contactRepository.sortOtherContactsAlphabetically()
            _feedbackMessage.value = "Contactos ordenados alfabéticamente (A-Z)."
        }
    }

    fun selectMissedCall(missed: MissedCallItem) {
        _selectedMissedCall.value = missed
    }

    fun selectRecentCall(recent: RecentCallItem) {
        _selectedRecentCall.value = recent
    }

    fun clearSelection() {
        _selectedContact.value = null
        _selectedMissedCall.value = null
        _selectedRecentCall.value = null
    }

    fun callDirect(number: String) {
        val error = CallManager.callPhone(getApplication(), number)
        if (error != null) {
            _feedbackMessage.value = error
        }
    }

    fun callSelectedContact() {
        val contact = _selectedContact.value ?: return
        _selectedContact.value = null
        com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(
            getApplication(),
            "CALL_OUTGOING",
            "A: ${contact.name}"
        )
        val error = CallManager.callPhone(getApplication(), contact.phone)
        if (error != null) {
            _feedbackMessage.value = error
        }
    }

    fun returnSelectedMissedCall() {
        val missed = _selectedMissedCall.value ?: return
        _selectedMissedCall.value = null
        SeniorNotificationListener.dismissMissedCallNotifications()
        com.seniorlauncher.domain.SeniorAnalyticsManager.logEvent(
            getApplication(),
            "CALL_OUTGOING",
            "Devolver llamada perdida a: ${missed.displayName.ifBlank { missed.number }}"
        )
        val error = CallManager.callPhone(getApplication(), missed.number)
        if (error != null) {
            _feedbackMessage.value = error
        } else {
            refreshMissedCalls()
        }
    }

    fun callSelectedRecentCall() {
        val recent = _selectedRecentCall.value ?: return
        _selectedRecentCall.value = null
        SeniorNotificationListener.dismissMissedCallNotifications()
        val error = CallManager.callPhone(getApplication(), recent.number)
        if (error != null) {
            _feedbackMessage.value = error
        } else {
            refreshMissedCalls()
        }
    }

    fun videoCallSelectedContact() {
        val contact = _selectedContact.value ?: return
        _selectedContact.value = null
        val message = CallManager.startWhatsAppVideoCall(getApplication(), contact.phone, contact.name)
        if (message != null) {
            _feedbackMessage.value = message
        }
        refreshMissedCalls()
    }

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }

    /**
     * Guarda un nuevo contacto directamente en "Otros contactos" de forma sencilla.
     */
    fun saveNewOtherContact(name: String, phone: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = app.contactRepository.upsertOtherContact(
                name = name,
                rawPhone = phone
            )
            if (result.isSuccess) {
                _feedbackMessage.value = "Contacto guardado correctamente en Otros contactos."
                onComplete(true)
            } else {
                _feedbackMessage.value = result.exceptionOrNull()?.message ?: "Error al guardar el contacto."
                onComplete(false)
            }
        }
    }
}
