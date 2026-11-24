package com.seniorlauncher.ui.whatsapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.items as lazyColumnItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.data.model.StoredWhatsAppMessage
import com.seniorlauncher.data.model.WhatsAppMessageMediaKind
import com.seniorlauncher.domain.CallManager
import com.seniorlauncher.domain.SpeechState
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.contacts.ContactAvatar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Pantalla simplificada de WhatsApp:
 * - Diseñada para personas mayores (fuentes >= 24sp, botones grandes de >= 64dp).
 * - Muestra últimos mensajes recibidos.
 * - Tarjetas claras para multimedia ("Ana te ha enviado una foto" + "Abrir en WhatsApp").
 * - Grupos señalados con icono y aviso.
 * - Botón de lectura por voz TTS manual.
 * - Botón de respuesta por voz con pantalla de confirmación gigante.
 * - Botón "Nuevo mensaje a familiar" para iniciar chats mediante enlaces wa.me/numero.
 */
@Composable
fun WhatsAppSimpleScreen(
    viewModel: WhatsAppViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current
    val uiState by viewModel.uiState.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()

    // Manejar el botón 'Atrás' del sistema y de la barra superior:
    // 1. Si está viendo el detalle de un chat archivado -> vuelve a la lista de personas archivadas.
    // 2. Si está en la lista de conversaciones anteriores -> vuelve a los mensajes recientes.
    // 3. Si está en mensajes recientes -> vuelve a la pantalla de inicio del launcher (onBack).
    val handleNavigationBack = {
        viewModel.stopSpeaking()
        when {
            uiState.showOlderConversations && uiState.selectedArchivedMessageId != null -> {
                viewModel.selectArchivedMessage(null)
            }
            uiState.showOlderConversations -> {
                viewModel.toggleShowOlderConversations()
            }
            else -> {
                onBack()
            }
        }
    }

    BackHandler(enabled = true) {
        handleNavigationBack()
    }

    // Permiso de micrófono RECORD_AUDIO para dictado de voz
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startVoiceDictation()
        } else {
            viewModel.setMicPermissionRationale(true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(16.dp)
    ) {
        val backBarTitle = when {
            uiState.showOlderConversations && uiState.selectedArchivedMessageId != null -> "Atrás / Personas"
            uiState.showOlderConversations -> "Atrás / Mensajes"
            else -> "Atrás / Inicio"
        }

        TopBackBar(
            label = backBarTitle,
            onBackClick = handleNavigationBack
        )

        // Título de la sección actual para máxima claridad
        val sectionTitle = when {
            uiState.showOlderConversations && uiState.selectedArchivedMessageId != null -> "Conversación anterior"
            uiState.showOlderConversations -> "Conversaciones anteriores"
            else -> "Mensajes recientes"
        }

        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.headlineLarge,
            color = extraColors.accentText,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Botón superior: Iniciar nuevo mensaje a un familiar (wa.me)
        SeniorWideButton(
            text = "Nuevo mensaje",
            icon = Icons.Default.AddComment,
            containerColor = SeniorPalette.WhatsAppGreen,
            contentColor = Color.White,
            onClick = {
                viewModel.stopSpeaking()
                viewModel.setNewMessageContactsDialog(true)
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        val activeMessages = remember(uiState.messages) { uiState.messages.filter { !it.isDismissed } }
        val archivedMessages = remember(uiState.messages) { uiState.messages.filter { it.isDismissed } }

        // Botón para ver conversaciones anteriores cuando estamos en mensajes recientes
        if (archivedMessages.isNotEmpty() && !uiState.showOlderConversations) {
            SeniorWideButton(
                text = "Ver conversaciones anteriores",
                icon = Icons.Default.History,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = {
                    viewModel.stopSpeaking()
                    viewModel.toggleShowOlderConversations()
                },
                modifier = Modifier.fillMaxWidth(),
                minHeight = 48.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        val displayedMessages = if (uiState.showOlderConversations) archivedMessages else activeMessages

        if (uiState.showOlderConversations && uiState.selectedArchivedMessageId != null) {
            val selectedMsg = archivedMessages.find { it.id == uiState.selectedArchivedMessageId }
            if (selectedMsg != null) {
                // Barra superior para volver al listado compacto de personas
                SeniorWideButton(
                    text = "← Volver a la lista de personas",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = {
                        viewModel.stopSpeaking()
                        viewModel.selectArchivedMessage(null)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 52.dp
                )

                Spacer(modifier = Modifier.height(12.dp))

                val matchingContact = (uiState.favoriteContacts + uiState.otherContacts).firstOrNull { contact ->
                    contact.name.equals(selectedMsg.senderName, ignoreCase = true) ||
                    (selectedMsg.jid != null && contact.phone.replace("+", "").trim() in selectedMsg.jid.replace("+", "").trim())
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp, top = 4.dp)
                ) {
                    item(key = selectedMsg.id) {
                        WhatsAppMessageCard(
                            message = selectedMsg,
                            contactPhotoPath = matchingContact?.photoPath,
                            isSpeaking = isSpeaking,
                            allowGroupReplyVoice = uiState.allowGroupReplyVoice,
                            isArchivedView = true,
                            onSpeak = { viewModel.speakMessage(selectedMsg) },
                            onStopSpeak = { viewModel.stopSpeaking() },
                            onReply = {
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED

                                if (hasPermission) {
                                    viewModel.openReplyDialog(selectedMsg)
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onOpenInWhatsApp = {
                                viewModel.openMessageInWhatsApp(context, selectedMsg)
                            },
                            onDelete = {
                                viewModel.deleteMessage(selectedMsg.id)
                            }
                        )
                    }
                }
            } else {
                // Si por alguna razón el mensaje ya no existe
                viewModel.selectArchivedMessage(null)
            }
        } else if (displayedMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (uiState.showOlderConversations) "No hay conversaciones anteriores" else "No tienes mensajes nuevos",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (uiState.showOlderConversations) {
                            "Los avisos que quites aparecerán aquí para que puedas volver a leerlos cuando quieras."
                        } else {
                            "Cuando alguien te escriba por WhatsApp, aparecerá aquí en letra grande."
                        },
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (uiState.showOlderConversations) {
            // Mostrar lista compacta de personas / grupos
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp, top = 8.dp)
            ) {
                items(archivedMessages, key = { it.id }) { msg ->
                    val matchingContact = (uiState.favoriteContacts + uiState.otherContacts).firstOrNull { contact ->
                        contact.name.equals(msg.senderName, ignoreCase = true) ||
                        (msg.jid != null && contact.phone.replace("+", "").trim() in msg.jid.replace("+", "").trim())
                    }

                    ArchivedChatListItem(
                        message = msg,
                        contactPhotoPath = matchingContact?.photoPath,
                        onClick = {
                            viewModel.selectArchivedMessage(msg.id)
                        }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 32.dp, top = 8.dp)
            ) {
                items(displayedMessages, key = { it.id }) { msg ->
                    val matchingContact = (uiState.favoriteContacts + uiState.otherContacts).firstOrNull { contact ->
                        contact.name.equals(msg.senderName, ignoreCase = true) ||
                        (msg.jid != null && contact.phone.replace("+", "").trim() in msg.jid.replace("+", "").trim())
                    }

                    WhatsAppMessageCard(
                        message = msg,
                        contactPhotoPath = matchingContact?.photoPath,
                        isSpeaking = isSpeaking,
                        allowGroupReplyVoice = uiState.allowGroupReplyVoice,
                        isArchivedView = false,
                        onSpeak = { viewModel.speakMessage(msg) },
                        onStopSpeak = { viewModel.stopSpeaking() },
                        onReply = {
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED

                            if (hasPermission) {
                                viewModel.openReplyDialog(msg)
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onOpenInWhatsApp = {
                            viewModel.openMessageInWhatsApp(context, msg)
                        },
                        onDelete = {
                            viewModel.dismissMessage(msg.id)
                        }
                    )
                }
            }
        }
    }

    // Diálogo de confirmación y respuesta por voz
    uiState.activeReplyDialogMessage?.let { replyMessage ->
        WhatsAppReplyDialog(
            recipientName = replyMessage.senderName,
            isGroup = replyMessage.isGroup,
            groupTitle = replyMessage.groupTitle,
            speechState = viewModel.speechState.collectAsState().value,
            feedbackMessage = uiState.speechFeedbackMessage,
            onStartListening = { viewModel.startVoiceDictation() },
            onStopListening = { viewModel.stopVoiceDictation() },
            onConfirmSend = { textToSend ->
                viewModel.sendConfirmedReply(context, replyMessage, textToSend)
            },
            onDismiss = { viewModel.closeReplyDialog() }
        )
    }

    // Selector de contactos y grupos para nuevo chat
    if (uiState.showNewMessageContactsDialog) {
        val groupConversations = uiState.messages.filter { it.isGroup }
        NewWhatsAppChatDialog(
            favoriteContacts = uiState.favoriteContacts,
            otherContacts = uiState.otherContacts,
            groupConversations = groupConversations,
            onSelectContact = { contact ->
                viewModel.startComposeForContact(contact)
            },
            onSelectGroup = { groupMsg ->
                viewModel.setNewMessageContactsDialog(false)
                viewModel.openReplyDialog(groupMsg)
            },
            onDismiss = { viewModel.setNewMessageContactsDialog(false) }
        )
    }

    // Diálogo de composición por voz para nuevo mensaje
    uiState.activeComposeContact?.let { composeContact ->
        WhatsAppReplyDialog(
            recipientName = composeContact.name,
            isGroup = false,
            groupTitle = null,
            speechState = viewModel.speechState.collectAsState().value,
            feedbackMessage = uiState.speechFeedbackMessage,
            onStartListening = { viewModel.startVoiceDictation() },
            onStopListening = { viewModel.stopVoiceDictation() },
            onConfirmSend = { textToSend ->
                viewModel.sendComposedMessage(context, composeContact, textToSend)
            },
            onDismiss = { viewModel.closeComposeDialog() }
        )
    }

    // Diálogo de explicación de permiso de micrófono
    if (uiState.showMicPermissionRationale) {
        AlertDialog(
            onDismissRequest = { viewModel.setMicPermissionRationale(false) },
            title = {
                Text(
                    text = "Permiso de Micrófono",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Para poder dictar y responder mensajes usando tu voz sin necesidad de teclear, la aplicación necesita permiso para usar el micrófono.",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setMicPermissionRationale(false)
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) {
                    Text("Conceder permiso", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setMicPermissionRationale(false) }) {
                    Text("Ahora no", fontSize = 18.sp)
                }
            }
        )
    }
}

/**
 * Elemento de lista compacto para una persona o grupo en "Conversaciones anteriores".
 * Diseñado específicamente para no saturar la pantalla con textos largos o botones.
 */
@Composable
fun ArchivedChatListItem(
    message: StoredWhatsAppMessage,
    contactPhotoPath: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = if (message.isGroup && !message.groupTitle.isNullOrBlank()) message.groupTitle else message.senderName

    val formattedTimestamp = remember(message.timestampMillis) {
        if (message.timestampMillis <= 0L) "" else {
            val msgCal = Calendar.getInstance().apply { timeInMillis = message.timestampMillis }
            val nowCal = Calendar.getInstance()
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            val timeStr = timeFormat.format(Date(message.timestampMillis))

            val isToday = msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                    msgCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

            val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            val isYesterday = msgCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
                    msgCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)

            when {
                isToday -> "Hoy, $timeStr"
                isYesterday -> "Ayer, $timeStr"
                else -> {
                    val dateFormat = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())
                    dateFormat.format(Date(message.timestampMillis))
                }
            }
        }
    }

    val lastLinePreview = remember(message.text, message.mediaKind) {
        when (message.mediaKind) {
            WhatsAppMessageMediaKind.PHOTO -> "📷 Foto"
            WhatsAppMessageMediaKind.AUDIO -> "🎤 Mensaje de voz"
            WhatsAppMessageMediaKind.VIDEO -> "🎥 Vídeo"
            WhatsAppMessageMediaKind.STICKER -> "🎨 Pegatina"
            WhatsAppMessageMediaKind.GIF -> "🎬 Animación"
            WhatsAppMessageMediaKind.NONE -> {
                val lines = message.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                lines.lastOrNull() ?: ""
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Conversación con $title. Toca para ver la conversación."
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar
            if (message.isGroup) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = "Grupo",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            } else {
                ContactAvatar(
                    name = message.senderName,
                    photoPath = contactPhotoPath,
                    sizeDp = 52
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Nombre y preview
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (formattedTimestamp.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formattedTimestamp,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (lastLinePreview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = lastLinePreview,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Flecha indicadora de apertura
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Tarjeta individual para un mensaje recibido de WhatsApp.
 */
@Composable
fun WhatsAppMessageCard(
    message: StoredWhatsAppMessage,
    contactPhotoPath: String? = null,
    isSpeaking: Boolean,
    allowGroupReplyVoice: Boolean,
    onSpeak: () -> Unit,
    onStopSpeak: () -> Unit,
    onReply: () -> Unit,
    onOpenInWhatsApp: () -> Unit,
    onDelete: () -> Unit,
    isArchivedView: Boolean = false,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }

    val formattedTimestamp = remember(message.timestampMillis) {
        if (message.timestampMillis <= 0L) "" else {
            val msgCal = Calendar.getInstance().apply { timeInMillis = message.timestampMillis }
            val nowCal = Calendar.getInstance()
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            val timeStr = timeFormat.format(Date(message.timestampMillis))

            val isToday = msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                    msgCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

            val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            val isYesterday = msgCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
                    msgCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)

            when {
                isToday -> "Hoy a las $timeStr"
                isYesterday -> "Ayer a las $timeStr"
                else -> {
                    val dateFormat = SimpleDateFormat("d 'de' MMMM, HH:mm", Locale("es", "ES"))
                    dateFormat.format(Date(message.timestampMillis))
                }
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Cabecera: Remitente / Grupo con Foto de perfil o icono
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (message.isGroup) {
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = SeniorPalette.TorchOffSlate,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = "Grupo",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    } else {
                        ContactAvatar(
                            name = message.senderName,
                            photoPath = contactPhotoPath,
                            sizeDp = 46
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (message.isGroup && !message.groupTitle.isNullOrBlank()) {
                            Text(
                                text = "Grupo: ${message.groupTitle}",
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Último de ${message.senderName}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 17.sp),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (formattedTimestamp.isNotBlank()) {
                            Text(
                                text = "🕒 $formattedTimestamp",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Contenido o aviso multimedia
            when (message.mediaKind) {
                WhatsAppMessageMediaKind.PHOTO -> {
                    MediaAlertBox(
                        title = "${message.senderName} te ha enviado una foto 📷",
                        buttonText = "Ver foto en WhatsApp",
                        onOpen = onOpenInWhatsApp
                    )
                }
                WhatsAppMessageMediaKind.AUDIO -> {
                    MediaAlertBox(
                        title = "${message.senderName} te ha enviado un audio 🎤",
                        buttonText = "Escuchar audio en WhatsApp",
                        onOpen = onOpenInWhatsApp
                    )
                }
                WhatsAppMessageMediaKind.VIDEO -> {
                    MediaAlertBox(
                        title = "${message.senderName} te ha enviado un vídeo 🎥",
                        buttonText = "Ver vídeo en WhatsApp",
                        onOpen = onOpenInWhatsApp
                    )
                }
                WhatsAppMessageMediaKind.STICKER -> {
                    MediaAlertBox(
                        title = "${message.senderName} te ha enviado un dibujo / pegatina 🎨",
                        buttonText = "Ver pegatina en WhatsApp",
                        onOpen = onOpenInWhatsApp
                    )
                }
                WhatsAppMessageMediaKind.GIF -> {
                    MediaAlertBox(
                        title = "${message.senderName} te ha enviado una animación / GIF 🎬",
                        buttonText = "Ver animación en WhatsApp",
                        onOpen = onOpenInWhatsApp
                    )
                }
                WhatsAppMessageMediaKind.NONE -> {
                    val allLines = message.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val readCount = message.readTextCount
                    val maxInitialLines = 5
                    val hasOlderLines = allLines.size > maxInitialLines
                    val displayedLines = if (isExpanded || !hasOlderLines) {
                        allLines
                    } else {
                        allLines.takeLast(maxInitialLines)
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (hasOlderLines) {
                            TextButton(
                                onClick = { isExpanded = !isExpanded },
                                modifier = Modifier.align(Alignment.Start)
                            ) {
                                Text(
                                    text = if (isExpanded) "▲ Ocultar mensajes anteriores" else "📜 Ver mensajes anteriores (${allLines.size - maxInitialLines} más)",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        displayedLines.forEachIndexed { relativeIndex, line ->
                            val absoluteIndex = if (isExpanded || !hasOlderLines) {
                                relativeIndex
                            } else {
                                allLines.size - maxInitialLines + relativeIndex
                            }
                            val isUnread = absoluteIndex >= readCount && readCount > 0

                            // Comprobar si la línea es una respuesta propia "Tú: ..."
                            val isMyReply = line.startsWith("Tú:", ignoreCase = true) || line.startsWith("You:", ignoreCase = true)

                            // En grupos, resaltar si la línea indica quién escribió (ej: "Robert: Hola")
                            val isAuthorLine = !isMyReply && message.isGroup && line.contains(":")

                            if (isMyReply) {
                                val replyText = line.substringAfter(":").trim()
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "✉️ Tú respondiste:",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = replyText,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 21.sp,
                                            lineHeight = 27.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            } else if (isUnread) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            SeniorPalette.WhatsAppGreen.copy(alpha = 0.15f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "🟢 ",
                                        fontSize = 16.sp
                                    )
                                    if (isAuthorLine) {
                                        val author = line.substringBefore(":").trim()
                                        val textPart = line.substringAfter(":").trim()
                                        Column {
                                            Text(
                                                text = "👤 $author:",
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = textPart,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontSize = 22.sp,
                                                    lineHeight = 28.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontSize = 22.sp,
                                                lineHeight = 28.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            } else {
                                if (isAuthorLine) {
                                    val author = line.substringBefore(":").trim()
                                    val textPart = line.substringAfter(":").trim()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "👤 $author:",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = textPart,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontSize = 22.sp,
                                                lineHeight = 28.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                } else {
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 22.sp,
                                            lineHeight = 28.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Acciones: Escuchar (TTS) y Responder
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SeniorWideButton(
                    text = if (isSpeaking) "Detener" else "Escuchar",
                    icon = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                    containerColor = SeniorPalette.MessagesBlue,
                    contentColor = Color.White,
                    onClick = { if (isSpeaking) onStopSpeak() else onSpeak() },
                    modifier = Modifier.weight(1f)
                )

                val canReply = !message.isGroup || allowGroupReplyVoice
                if (canReply) {
                    SeniorWideButton(
                        text = "Responder",
                        icon = Icons.Default.Mic,
                        containerColor = SeniorPalette.WhatsAppGreen,
                        contentColor = Color.White,
                        onClick = onReply,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    // En grupos con respuesta deshabilitada, avisar
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Respuestas en grupo desactivadas",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isArchivedView) {
                // En la vista de conversaciones archivadas, permitir eliminar definitivamente la conversación
                SeniorWideButton(
                    text = "Eliminar conversación",
                    icon = Icons.Default.DeleteForever,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 52.dp
                )
            } else {
                // Botón claro para archivar / quitar la conversación de la pantalla
                SeniorWideButton(
                    text = "Ya lo he visto / Quitar aviso",
                    icon = Icons.Default.Delete,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 52.dp
                )
            }
        }
    }
}

@Composable
private fun MediaAlertBox(
    title: String,
    buttonText: String = "Ver en WhatsApp",
    onOpen: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 22.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        SeniorWideButton(
            text = buttonText,
            icon = Icons.Default.OpenInNew,
            containerColor = SeniorPalette.WhatsAppGreen,
            contentColor = Color.White,
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Pantalla / Diálogo de confirmación de respuesta con letra gigante.
 */
@Composable
fun WhatsAppReplyDialog(
    recipientName: String,
    isGroup: Boolean,
    groupTitle: String?,
    speechState: SpeechState,
    feedbackMessage: String?,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onConfirmSend: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var dictatedText by remember { mutableStateOf("") }

    // Actualizar texto si el reconocedor finaliza
    if (speechState is SpeechState.Success && dictatedText.isBlank()) {
        dictatedText = speechState.recognizedText
    }

    Dialog(
        onDismissRequest = {
            onStopListening()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Cabecera clara
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Responder a:",
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isGroup && !groupTitle.isNullOrBlank()) {
                            "$recipientName ($groupTitle)"
                        } else {
                            recipientName
                        },
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                }

                // Zona central: Dictado o texto capturado en FUENTE GIGANTE
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 16.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(16.dp)
                        )
                        .border(
                            2.dp,
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(16.dp)
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        speechState is SpeechState.Listening -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Escuchando",
                                    tint = SeniorPalette.EmergencyRed,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Te estoy escuchando...\nHabla ahora.",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        dictatedText.isNotBlank() -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Enviarás este mensaje:",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "\"$dictatedText\"",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontSize = 32.sp,
                                        lineHeight = 38.sp
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        speechState is SpeechState.Error -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = speechState.message,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 24.sp),
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                SeniorWideButton(
                                    text = "Volver a hablar",
                                    icon = Icons.Default.Mic,
                                    containerColor = SeniorPalette.TorchOffSlate,
                                    contentColor = Color.White,
                                    onClick = onStartListening
                                )
                            }
                        }
                        else -> {
                            SeniorWideButton(
                                text = "PULSA Y HABLA",
                                icon = Icons.Default.Mic,
                                containerColor = SeniorPalette.WhatsAppGreen,
                                contentColor = Color.White,
                                onClick = onStartListening,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Text(
                        text = feedbackMessage,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                // Botones de acción inferiores
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (dictatedText.isNotBlank()) {
                        SeniorWideButton(
                            text = "ENVIAR RESPUESTA",
                            icon = Icons.Default.Send,
                            containerColor = SeniorPalette.WhatsAppGreen,
                            contentColor = Color.White,
                            onClick = { onConfirmSend(dictatedText) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        SeniorWideButton(
                            text = "Borrar y hablar otra vez",
                            icon = Icons.Default.Mic,
                            containerColor = SeniorPalette.TorchOffSlate,
                            contentColor = Color.White,
                            onClick = {
                                dictatedText = ""
                                onStartListening()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SeniorWideButton(
                        text = "CANCELAR / VOLVER",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            onStopListening()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Diálogo para elegir a qué persona o grupo enviar un mensaje.
 */
@Composable
fun NewWhatsAppChatDialog(
    favoriteContacts: List<SeniorContact>,
    otherContacts: List<SeniorContact>,
    groupConversations: List<StoredWhatsAppMessage>,
    onSelectContact: (SeniorContact) -> Unit,
    onSelectGroup: (StoredWhatsAppMessage) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Escribir un mensaje",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 26.sp),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            val allContactsEmpty = favoriteContacts.isEmpty() && otherContacts.isEmpty()
            val allEmpty = allContactsEmpty && groupConversations.isEmpty()

            if (allEmpty) {
                Text(
                    text = "No tienes contactos ni grupos recientes disponibles.",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Grupos frecuentes / recientes
                    if (groupConversations.isNotEmpty()) {
                        item {
                            Text(
                                text = "👥 Grupos recientes",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                            )
                        }
                        lazyColumnItems(groupConversations, key = { "grp_${it.id}" }) { grp ->
                            SeniorWideButton(
                                text = grp.groupTitle ?: grp.senderName,
                                icon = Icons.Default.Group,
                                containerColor = SeniorPalette.WhatsAppGreen.copy(alpha = 0.9f),
                                contentColor = Color.White,
                                onClick = { onSelectGroup(grp) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // 2. Contactos favoritos
                    if (favoriteContacts.isNotEmpty()) {
                        item {
                            Text(
                                text = "⭐ Contactos frecuentes",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        lazyColumnItems(favoriteContacts, key = { "fav_${it.id}" }) { contact ->
                            SeniorWideButton(
                                text = contact.name,
                                containerColor = SeniorPalette.WhatsAppGreen,
                                contentColor = Color.White,
                                onClick = { onSelectContact(contact) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // 3. Otros contactos
                    if (otherContacts.isNotEmpty()) {
                        item {
                            Text(
                                text = "👤 Más contactos",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        lazyColumnItems(otherContacts, key = { "oth_${it.id}" }) { contact ->
                            SeniorWideButton(
                                text = contact.name,
                                containerColor = SeniorPalette.AppsTeal,
                                contentColor = Color.White,
                                onClick = { onSelectContact(contact) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", fontSize = 20.sp)
            }
        }
    )
}
