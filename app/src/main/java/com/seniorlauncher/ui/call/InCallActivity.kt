package com.seniorlauncher.ui.call

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.domain.ActiveCallUiState
import com.seniorlauncher.domain.AgendaContactInfo
import com.seniorlauncher.domain.MissedCallsReader
import com.seniorlauncher.domain.SeniorInCallService
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.contacts.ContactAvatar
import com.seniorlauncher.ui.theme.SeniorLauncherTheme
import com.seniorlauncher.ui.theme.SeniorPalette
import kotlinx.coroutines.delay

/**
 * Pantalla de llamada entrante y en curso ultra-sencilla para personas mayores.
 * Sustituye los gestos de deslizar de Samsung por botones gigantes que se accionan con un solo toque.
 */
class InCallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        turnScreenOnAndShowOverLockscreen()
        enableEdgeToEdge()

        val app = application as SeniorLauncherApp

        setContent {
            val callState by SeniorInCallService.activeCallState.collectAsStateWithLifecycle()
            val contacts by app.contactRepository.contactsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
            val config by app.dataStore.configFlow.collectAsStateWithLifecycle(initialValue = null)

            // Si la llamada termina, cerramos automáticamente esta pantalla
            LaunchedEffect(callState) {
                if (callState == null) {
                    delay(400L)
                    if (SeniorInCallService.activeCallState.value == null) {
                        finish()
                    }
                }
            }

            SeniorLauncherTheme(darkTheme = config?.darkTheme ?: false) {
                BackHandler(enabled = true) { }
                val active = callState
                if (active != null) {
                    InCallScreenContent(
                        state = active,
                        contacts = contacts,
                        onAnswer = { SeniorInCallService.answerCall() },
                        onHangUp = { SeniorInCallService.hangUpCall() },
                        onToggleSpeaker = { SeniorInCallService.toggleSpeaker() }
                    )
                }
            }
        }
    }

    private fun turnScreenOnAndShowOverLockscreen() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KeyguardManager::class.java)
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }
}

@Composable
private fun InCallScreenContent(
    state: ActiveCallUiState,
    contacts: List<SeniorContact>,
    onAnswer: () -> Unit,
    onHangUp: () -> Unit,
    onToggleSpeaker: () -> Unit
) {
    val context = LocalContext.current
    val matchKey = remember(state.phoneNumber) {
        MissedCallsReader.phoneMatchKey(state.phoneNumber)
    }
    val matchedContact = remember(contacts, matchKey) {
        if (matchKey.isEmpty()) null
        else contacts.firstOrNull { MissedCallsReader.phoneMatchKey(it.phone) == matchKey }
    }

    var agendaContact by remember(state.phoneNumber) {
        mutableStateOf<AgendaContactInfo?>(null)
    }
    LaunchedEffect(state.phoneNumber, matchedContact) {
        if (matchedContact == null) {
            agendaContact = SeniorInCallService.lookupAgendaContact(context, state.phoneNumber)
        }
    }

    val displayName = matchedContact?.name
        ?: agendaContact?.name
        ?: state.telecomDisplayName
        ?: state.phoneNumber
    val photoPathOrUri = matchedContact?.photoPath ?: agendaContact?.photoUri
    val subtitleNumber = if (displayName != state.phoneNumber) state.phoneNumber else null

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.isActive, state.connectTimeMillis) {
        while (state.isActive) {
            val base = if (state.connectTimeMillis > 0L) state.connectTimeMillis else System.currentTimeMillis()
            elapsedSeconds = ((System.currentTimeMillis() - base) / 1000L).coerceAtLeast(0L)
            delay(1_000L)
        }
    }

    val statusBannerText = when {
        state.isRinging -> "TE ESTÁN LLAMANDO"
        state.isDialingOrConnecting -> "LLAMANDO..."
        state.isActive -> {
            val mins = elapsedSeconds / 60
            val secs = elapsedSeconds % 60
            "EN LLAMADA • %02d:%02d".format(mins, secs)
        }
        else -> "LLAMADA"
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Cabecera de estado de la llamada
            Surface(
                color = if (state.isRinging) SeniorPalette.CallGreen else SeniorPalette.HelpBlue,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(2.5.dp, Color.Black),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusBannerText,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp)
                )
            }

            // Foto grande y nombre de quien llama
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ContactAvatar(
                    name = displayName,
                    photoPath = photoPathOrUri,
                    sizeDp = 136
                )
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 38.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                if (subtitleNumber != null) {
                    Text(
                        text = subtitleNumber,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 24.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Botones gigantes de un solo toque (sin deslizar)
            if (state.isRinging) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SeniorWideButton(
                        text = "CONTESTAR LLAMADA",
                        icon = Icons.Default.Call,
                        containerColor = SeniorPalette.CallGreen,
                        contentColor = Color.White,
                        onClick = onAnswer,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 104.dp
                    )

                    SeniorWideButton(
                        text = "RECHAZAR / COLGAR",
                        icon = Icons.Default.CallEnd,
                        containerColor = SeniorPalette.EmergencyRed,
                        contentColor = Color.White,
                        onClick = onHangUp,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 84.dp
                    )

                    // Escape de seguridad discreto: si falla o prefiere el marcador de Samsung
                    Text(
                        text = "Abrir pantalla estándar del teléfono",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = SeniorPalette.HelpBlue
                        ),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(vertical = 4.dp)
                            .clickable {
                                SeniorInCallService.passControlToSystem(context)
                                (context as? ComponentActivity)?.finish()
                            }
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SeniorWideButton(
                        text = if (state.isSpeakerOn) "ALTAVOZ ACTIVADO (Quitar)" else "PONER ALTAVOZ (Manos libres)",
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        containerColor = if (state.isSpeakerOn) Color(0xFFFFEA00) else SeniorPalette.MessagesBlue,
                        contentColor = if (state.isSpeakerOn) Color.Black else Color.White,
                        onClick = onToggleSpeaker,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 88.dp
                    )

                    SeniorWideButton(
                        text = "COLGAR LLAMADA",
                        icon = Icons.Default.CallEnd,
                        containerColor = SeniorPalette.EmergencyRed,
                        contentColor = Color.White,
                        onClick = onHangUp,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 104.dp
                    )
                }
            }
        }
    }
}
