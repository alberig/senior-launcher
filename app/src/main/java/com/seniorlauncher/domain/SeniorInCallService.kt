package com.seniorlauncher.domain

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.core.content.ContextCompat
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.ui.call.InCallActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Datos básicos de un contacto obtenidos de la agenda general del teléfono
 * cuando quien llama no está en la lista de familiares favoritos.
 */
data class AgendaContactInfo(
    val name: String,
    val photoUri: String?
)

/**
 * Estado reactivo de una llamada telefónica en curso (entrante, saliente o activa).
 */
data class ActiveCallUiState(
    val phoneNumber: String,
    val telecomDisplayName: String? = null,
    val callState: Int,
    val isSpeakerOn: Boolean,
    val connectTimeMillis: Long
) {
    val isRinging: Boolean
        get() = callState == Call.STATE_RINGING

    val isDialingOrConnecting: Boolean
        get() = callState == Call.STATE_DIALING || callState == Call.STATE_CONNECTING

    val isActive: Boolean
        get() = callState == Call.STATE_ACTIVE
}

/**
 * Servicio InCallService que reemplaza la compleja pantalla de llamadas por deslizamiento
 * de Samsung/Android por una pantalla ultra-sencilla con botones gigantes de un solo toque
 * ("CONTESTAR", "ALTAVOZ" y "COLGAR").
 */
class SeniorInCallService : InCallService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            updateUiState(call)
            handleRingingState(call, state)
        }

        override fun onDetailsChanged(call: Call, details: Call.Details?) {
            updateUiState(call)
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        instance = this
        currentCall?.unregisterCallback(callCallback)
        currentCall = call
        call.registerCallback(callCallback)
        updateUiState(call)

        @Suppress("DEPRECATION")
        val state = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details.state
        } else {
            call.state
        }
        handleRingingState(call, state)

        // Abrir nuestra pantalla accesible de llamada si está habilitada O si seguimos siendo el marcador predeterminado
        // (nunca dejar una llamada entrante sin pantalla para contestar)
        serviceScope.launch {
            val app = application as? SeniorLauncherApp
            val customUiEnabled = app?.dataStore?.configFlow?.first()?.customInCallUiEnabled ?: true
            val telecom = getSystemService(Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
            val isDefaultDialer = telecom?.defaultDialerPackage == packageName
            if (customUiEnabled || isDefaultDialer) {
                val intent = Intent(this@SeniorInCallService, InCallActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                runCatching { startActivity(intent) }
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        if (currentCall === call) {
            currentCall = calls.firstOrNull()
        }
        val remaining = currentCall
        if (remaining != null) {
            updateUiState(remaining)
            @Suppress("DEPRECATION")
            val remState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                remaining.details.state
            } else {
                remaining.state
            }
            handleRingingState(remaining, remState)
        } else {
            _activeCallState.value = null
            CallRingerManager.stopRinging(this)
        }
    }

    private var ringingJob: kotlinx.coroutines.Job? = null

    private fun handleRingingState(call: Call, state: Int) {
        ringingJob?.cancel()
        if (state == Call.STATE_RINGING) {
            val rawNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
            ringingJob = serviceScope.launch {
                val app = application as? SeniorLauncherApp
                val favorites = app?.contactRepository?.contactsFlow?.first() ?: emptyList()
                @Suppress("DEPRECATION")
                val latestState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    call.details.state
                } else {
                    call.state
                }
                if (latestState == Call.STATE_RINGING && currentCall === call) {
                    CallRingerManager.startRinging(
                        context = this@SeniorInCallService,
                        phoneNumber = rawNumber,
                        favoriteContacts = favorites
                    )
                }
            }
        } else {
            CallRingerManager.stopRinging(this)
        }
    }

    override fun onDestroy() {
        ringingJob?.cancel()
        CallRingerManager.stopRinging(this)
        super.onDestroy()
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        currentCall?.let { updateUiState(it) }
    }

    private fun updateUiState(call: Call) {
        @Suppress("DEPRECATION")
        val state = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details.state
        } else {
            call.state
        }

        if (state == Call.STATE_DISCONNECTED || state == Call.STATE_DISCONNECTING) {
            if (calls.none { it !== call }) {
                _activeCallState.value = null
                return
            }
        }

        val rawNumber = call.details?.handle?.schemeSpecificPart.orEmpty().ifEmpty { "Número privado" }
        val callerName = call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
            ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                call.details?.contactDisplayName?.takeIf { it.isNotBlank() }
            } else null
        val speakerOn = callAudioState?.route == CallAudioState.ROUTE_SPEAKER
        val connectTime = call.details?.connectTimeMillis ?: 0L

        _activeCallState.value = ActiveCallUiState(
            phoneNumber = rawNumber,
            telecomDisplayName = callerName,
            callState = state,
            isSpeakerOn = speakerOn,
            connectTimeMillis = connectTime
        )
    }

    private fun setSpeakerMode(enabled: Boolean) {
        val route = if (enabled) {
            CallAudioState.ROUTE_SPEAKER
        } else {
            CallAudioState.ROUTE_WIRED_OR_EARPIECE
        }
        setAudioRoute(route)
    }

    companion object {
        @Volatile
        private var instance: SeniorInCallService? = null

        @Volatile
        private var currentCall: Call? = null

        private val _activeCallState = MutableStateFlow<ActiveCallUiState?>(null)
        val activeCallState: StateFlow<ActiveCallUiState?> = _activeCallState.asStateFlow()

        /**
         * Pasa el control de la llamada activa al marcador del sistema (ej. Samsung).
         * No debe reabrir Inicio Fácil. Si no hay otro marcador, muestra un aviso claro.
         */
        fun passControlToSystem(context: Context) {
            val baseIntent = Intent(Intent.ACTION_DIAL)
            val pm = context.packageManager
            val systemDialer = pm.queryIntentActivities(baseIntent, 0).firstOrNull { ri ->
                ri.activityInfo.packageName != context.packageName
            }

            if (systemDialer != null) {
                val intent = Intent(baseIntent).apply {
                    setClassName(systemDialer.activityInfo.packageName, systemDialer.activityInfo.name)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }
            } else {
                android.util.Log.w("SeniorInCallService", "No se encontró otro marcador telefónico en el sistema")
            }
        }

        /**
         * Contesta la llamada entrante con un solo toque (sin deslizar).
         * Si falla a nivel de API del sistema, pasa el control al marcador de Samsung para no perder la llamada.
         */
        fun answerCall() {
            instance?.let { CallRingerManager.stopRinging(it) }
            val answered = runCatching {
                currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
                true
            }.getOrDefault(false)

            if (!answered) {
                instance?.let { passControlToSystem(it) }
            }
        }

        /**
         * Cuelga o rechaza la llamada actual con un solo toque.
         */
        fun hangUpCall() {
            instance?.let { CallRingerManager.stopRinging(it) }
            runCatching {
                val call = currentCall ?: return
                @Suppress("DEPRECATION")
                val state = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    call.details.state
                } else {
                    call.state
                }
                if (state == Call.STATE_RINGING) {
                    call.reject(false, null)
                } else {
                    call.disconnect()
                }
            }
        }

        /**
         * Activa o desactiva el altavoz (manos libres).
         */
        fun toggleSpeaker() {
            val current = _activeCallState.value?.isSpeakerOn ?: false
            instance?.setSpeakerMode(!current)
        }

        /**
         * Busca el nombre y foto de un número en la agenda del teléfono (PhoneLookup)
         * como alternativa cuando el número no está entre los familiares favoritos.
         */
        suspend fun lookupAgendaContact(context: Context, phoneNumber: String): AgendaContactInfo? =
            withContext(Dispatchers.IO) {
                if (phoneNumber.isBlank()) return@withContext null
                val hasPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_CONTACTS
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasPerm) return@withContext null

                runCatching {
                    val uri = Uri.withAppendedPath(
                        ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                        Uri.encode(phoneNumber)
                    )
                    val projection = arrayOf(
                        ContactsContract.PhoneLookup.DISPLAY_NAME,
                        ContactsContract.PhoneLookup.PHOTO_URI
                    )
                    context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                            val photoIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_URI)
                            val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                            val photo = if (photoIdx >= 0) cursor.getString(photoIdx)?.trim() else null
                            if (name.isNotEmpty()) AgendaContactInfo(name = name, photoUri = photo) else null
                        } else null
                    }
                }.getOrNull()
            }

        /**
         * Comprueba si Inicio Fácil está configurado como aplicación de Teléfono predeterminada.
         */
        fun isDefaultDialer(context: Context): Boolean {
            val telecomManager = context.getSystemService(TelecomManager::class.java)
            return telecomManager?.defaultDialerPackage == context.packageName
        }

        /**
         * Crea el Intent del sistema para establecer Inicio Fácil como app de Teléfono predeterminada.
         */
        fun createSetDefaultDialerIntent(context: Context): Intent {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null &&
                    roleManager.isRoleAvailable(RoleManager.ROLE_DIALER) &&
                    !roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
                ) {
                    return roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                }
            }
            return Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
            }
        }
    }
}
