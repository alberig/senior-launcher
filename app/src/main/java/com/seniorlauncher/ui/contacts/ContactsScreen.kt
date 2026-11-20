package com.seniorlauncher.ui.contacts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.ui.components.SeniorConfirmDialog
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette
import com.seniorlauncher.util.vibrateSoftly
import java.io.File

/**
 * Pantalla de Contactos Favoritos con foto grande y nombre claro de cada persona.
 * Al pulsar un contacto muestra confirmación antes de llamar o iniciar videollamada por WhatsApp.
 */
@Composable
fun ContactsScreen(
    viewModel: ContactsViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val selectedContact by viewModel.selectedContact.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val extraColors = LocalSeniorColors.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp)
        ) {
            TopBackBar(onBackClick = onBack)

            Text(
                text = "Llamar a un familiar",
                style = MaterialTheme.typography.headlineLarge,
                color = extraColors.accentText,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (contacts.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Todavía no hay contactos favoritos.\nUn familiar puede añadirlos desde Ayuda > Modo Cuidador.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(contacts, key = { it.id }) { contact ->
                        FavoriteContactCard(
                            contact = contact,
                            onClick = { viewModel.onContactClicked(contact) }
                        )
                    }
                }
            }
        }

        selectedContact?.let { contact ->
            ContactActionConfirmDialog(
                contact = contact,
                showWhatsAppOption = viewModel.isWhatsAppInstalled,
                onCallPhone = viewModel::callSelectedContact,
                onVideoCallWhatsApp = viewModel::videoCallSelectedContact,
                onDismiss = viewModel::dismissSelection
            )
        }

        feedbackMessage?.let { msg ->
            SeniorConfirmDialog(
                title = "Aviso",
                message = msg,
                confirmText = "Entendido",
                cancelText = "Cerrar",
                confirmIcon = Icons.Default.Info,
                confirmColor = SeniorPalette.MessagesBlue,
                onConfirm = viewModel::dismissFeedback,
                onDismiss = viewModel::dismissFeedback
            )
        }
    }
}

@Composable
private fun FavoriteContactCard(
    contact: SeniorContact,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current
    val hasPhoto = !contact.photoPath.isNullOrBlank() && File(contact.photoPath).exists()

    Button(
        onClick = {
            context.vibrateSoftly()
            onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 160.dp)
            .semantics {
                role = Role.Button
                contentDescription = "Llamar a ${contact.name}"
            },
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(2.5.dp, extraColors.border),
        contentPadding = PaddingValues(12.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (hasPhoto) {
                AsyncImage(
                    model = File(contact.photoPath!!),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(SeniorPalette.CallGreen),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ContactActionConfirmDialog(
    contact: SeniorContact,
    showWhatsAppOption: Boolean,
    onCallPhone: () -> Unit,
    onVideoCallWhatsApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val extraColors = LocalSeniorColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(3.dp, extraColors.border),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "¿Quieres hablar con ${contact.name}?",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Elige cómo quieres comunicarte:",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                SeniorWideButton(
                    text = "Llamar por teléfono",
                    icon = Icons.Default.Call,
                    containerColor = SeniorPalette.CallGreen,
                    contentColor = Color.White,
                    onClick = onCallPhone,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 76.dp
                )

                if (showWhatsAppOption) {
                    SeniorWideButton(
                        text = "Videollamada WhatsApp",
                        icon = Icons.Default.Videocam,
                        containerColor = SeniorPalette.MessagesBlue,
                        contentColor = Color.White,
                        onClick = onVideoCallWhatsApp,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 76.dp
                    )
                }

                SeniorWideButton(
                    text = "No, cancelar",
                    icon = Icons.Default.Close,
                    containerColor = SeniorPalette.TorchOffSlate,
                    contentColor = Color.White,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 72.dp
                )
            }
        }
    }
}
