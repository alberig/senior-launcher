package com.seniorlauncher.ui.contacts

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items as lazyColumnItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.domain.MissedCallItem
import com.seniorlauncher.domain.MissedCallsReader
import com.seniorlauncher.domain.RecentCallItem
import com.seniorlauncher.domain.RecentCallKind
import com.seniorlauncher.ui.components.SeniorConfirmDialog
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette
import com.seniorlauncher.util.vibrateSoftly
import java.io.File

/**
 * Pantalla de llamadas:
 * 1. Arriba muestra claramente si hay llamadas perdidas para devolver la llamada con un toque.
 * 2. Debajo muestra la cuadrícula de contactos favoritos con foto grande y nombre claro.
 */
@Composable
fun ContactsScreen(
    viewModel: ContactsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val otherContacts by viewModel.otherContacts.collectAsStateWithLifecycle()
    val missedCalls by viewModel.missedCalls.collectAsStateWithLifecycle()
    val recentCalls by viewModel.recentCalls.collectAsStateWithLifecycle()
    val selectedContact by viewModel.selectedContact.collectAsStateWithLifecycle()
    val selectedMissedCall by viewModel.selectedMissedCall.collectAsStateWithLifecycle()
    val selectedRecentCall by viewModel.selectedRecentCall.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val extraColors = LocalSeniorColors.current

    var showRecentCalls by remember { mutableStateOf(false) }
    var showOtherContactsDialog by remember { mutableStateOf(false) }
    var showDialpad by remember { mutableStateOf(false) }
    var contactToSavePhone by remember { mutableStateOf<String?>(null) }
    var showAddContactDirectDialog by remember { mutableStateOf(false) }

    var hasCallLogPerm by remember {
        mutableStateOf(MissedCallsReader.hasCallLogPermission(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCallLogPerm = MissedCallsReader.hasCallLogPermission(context)
                viewModel.refreshMissedCalls()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                // Si aún no tiene permiso para leer el registro de llamadas perdidas, no mostramos botón invasivo al senior;
                // simplemente no se muestra la sección de llamadas perdidas o se gestiona en Modo Cuidador.

                // Sección destacada de Llamadas Perdidas si existe alguna pendiente
                if (missedCalls.isNotEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Llamadas perdidas",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = SeniorPalette.EmergencyRed
                                )
                            }

                            missedCalls.forEach { missed ->
                                MissedCallCard(
                                    item = missed,
                                    onClick = { viewModel.selectMissedCall(missed) }
                                )
                            }

                            SeniorWideButton(
                                text = "Borrar avisos de llamadas perdidas",
                                icon = Icons.Default.Check,
                                containerColor = SeniorPalette.TorchOffSlate,
                                contentColor = Color.White,
                                onClick = viewModel::clearAllMissedCalls,
                                modifier = Modifier.fillMaxWidth(),
                                minHeight = 64.dp
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                // Botón para ver u ocultar las últimas 5 llamadas recientes
                if (hasCallLogPerm) {
                    item(span = { GridItemSpan(2) }) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SeniorWideButton(
                                text = if (showRecentCalls) "Ocultar llamadas recientes" else "Llamadas recientes (últimas 5)",
                                icon = Icons.Default.History,
                                containerColor = SeniorPalette.MessagesBlue,
                                contentColor = Color.White,
                                onClick = {
                                    viewModel.refreshMissedCalls()
                                    showRecentCalls = !showRecentCalls
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minHeight = 72.dp
                            )

                            if (showRecentCalls) {
                                if (recentCalls.isEmpty()) {
                                    Text(
                                        text = "No hay llamadas recientes registradas.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp)
                                    )
                                } else {
                                    recentCalls.forEach { recent ->
                                        RecentCallCard(
                                            item = recent,
                                            onClick = { viewModel.selectRecentCall(recent) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(2) }) {
                    Text(
                        text = "Llamar a un familiar",
                        style = MaterialTheme.typography.headlineLarge,
                        color = extraColors.accentText
                    )
                }

                if (contacts.isEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Todavía no hay contactos favoritos guardados.\n\nUn familiar puede añadirlos desde Ayuda > Modo Cuidador.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(contacts, key = { it.id }) { contact ->
                        ContactCard(
                            contact = contact,
                            onClick = { viewModel.selectContact(contact) }
                        )
                    }
                }

                // Botón para marcar un número directamente (Teclado Senior)
                item(span = { GridItemSpan(2) }) {
                    SeniorWideButton(
                        text = "Marcar un número",
                        icon = Icons.Default.Dialpad,
                        containerColor = SeniorPalette.CallGreen,
                        contentColor = Color.White,
                        onClick = { showDialpad = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        minHeight = 72.dp
                    )
                }

                // Botón para acceder a "Otros contactos"
                item(span = { GridItemSpan(2) }) {
                    SeniorWideButton(
                        text = "Otros contactos (${otherContacts.size})",
                        icon = Icons.Default.Group,
                        containerColor = SeniorPalette.MessagesBlue,
                        contentColor = Color.White,
                        onClick = { showOtherContactsDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        minHeight = 72.dp
                    )
                }
            }
        }
    }

    if (showDialpad) {
        SeniorDialpadScreen(
            onBack = { showDialpad = false },
            onCallNumber = { number ->
                showDialpad = false
                viewModel.callDirect(number)
            },
            onSaveContact = { number ->
                contactToSavePhone = number
            }
        )
        contactToSavePhone?.let { phoneNum ->
            AddContactSimpleDialog(
                initialPhone = phoneNum,
                onSave = { name, phone ->
                    viewModel.saveNewOtherContact(name, phone) { success ->
                        if (success) {
                            contactToSavePhone = null
                            showDialpad = false
                        }
                    }
                },
                onDismiss = { contactToSavePhone = null }
            )
        }
        return
    }

    if (showAddContactDirectDialog) {
        AddContactSimpleDialog(
            initialPhone = "",
            onSave = { name, phone ->
                viewModel.saveNewOtherContact(name, phone) { success ->
                    if (success) {
                        showAddContactDirectDialog = false
                    }
                }
            },
            onDismiss = { showAddContactDirectDialog = false }
        )
    }

    if (showOtherContactsDialog) {
        OtherContactsDialog(
            contacts = otherContacts,
            onContactClick = { contact ->
                showOtherContactsDialog = false
                viewModel.selectContact(contact)
            },
            onAddNewContact = {
                showOtherContactsDialog = false
                showAddContactDirectDialog = true
            },
            onSortAlphabetically = {
                viewModel.sortOtherContactsAlphabetically()
            },
            onDismiss = { showOtherContactsDialog = false }
        )
    }

    selectedContact?.let { contact ->
        ContactActionDialog(
            contact = contact,
            showWhatsAppVideo = viewModel.isWhatsAppInstalled,
            onCallPhone = viewModel::callSelectedContact,
            onWhatsAppVideo = viewModel::videoCallSelectedContact,
            onDismiss = viewModel::clearSelection
        )
    }

    selectedMissedCall?.let { missed ->
        SeniorConfirmDialog(
            title = "¿Devolver llamada a ${missed.displayName}?",
            message = "Te llamó (${missed.formattedTime}). Pulsa el botón verde para llamarle ahora.",
            confirmText = "Sí, devolver llamada",
            cancelText = "No, cancelar",
            confirmIcon = Icons.Default.Call,
            confirmColor = SeniorPalette.CallGreen,
            onConfirm = viewModel::returnSelectedMissedCall,
            onDismiss = viewModel::clearSelection
        )
    }

    selectedRecentCall?.let { recent ->
        SeniorConfirmDialog(
            title = "¿Quieres llamar a ${recent.displayName}?",
            message = "${recent.kind.labelEs} (${recent.formattedTime}). Pulsa el botón verde para llamar ahora.",
            confirmText = "Sí, llamar",
            cancelText = "No, cancelar",
            confirmIcon = Icons.Default.Call,
            confirmColor = SeniorPalette.CallGreen,
            onConfirm = viewModel::callSelectedRecentCall,
            onDismiss = viewModel::clearSelection
        )
    }

    feedbackMessage?.let { msg ->
        SeniorConfirmDialog(
            title = "Aviso",
            message = msg,
            confirmText = "Entendido",
            cancelText = "Cerrar",
            confirmIcon = Icons.Default.Info,
            onConfirm = viewModel::dismissFeedback,
            onDismiss = viewModel::dismissFeedback
        )
    }
}

@Composable
private fun MissedCallCard(
    item: MissedCallItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current
    val countSuffix = if (item.count > 1) " (${item.count} veces)" else ""

    Button(
        onClick = {
            context.vibrateSoftly()
            onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Llamada perdida de ${item.displayName}, ${item.formattedTime}. Toca para devolver la llamada."
            },
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFFFFEBEE),
            contentColor = Color(0xFF0A0A0A)
        ),
        border = BorderStroke(3.dp, SeniorPalette.EmergencyRed),
        contentPadding = PaddingValues(14.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactAvatar(
                name = item.displayName,
                photoPath = item.photoPath,
                sizeDp = 64
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.displayName}$countSuffix",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color(0xFF0A0A0A)
                )
                Text(
                    text = "${item.formattedTime} • Toca para llamar",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SeniorPalette.EmergencyRed
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = SeniorPalette.CallGreen,
                shape = CircleShape,
                border = BorderStroke(2.dp, extraColors.border),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentCallCard(
    item: RecentCallItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current
    val kindColor = when (item.kind) {
        RecentCallKind.MISSED -> SeniorPalette.EmergencyRed
        RecentCallKind.INCOMING -> SeniorPalette.CallGreen
        RecentCallKind.OUTGOING -> SeniorPalette.MessagesBlue
    }

    Button(
        onClick = {
            context.vibrateSoftly()
            onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "${item.kind.labelEs}, ${item.displayName}, ${item.formattedTime}. Toca para llamar."
            },
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(2.5.dp, extraColors.border),
        contentPadding = PaddingValues(14.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactAvatar(
                name = item.displayName,
                photoPath = item.photoPath,
                sizeDp = 60
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${item.kind.labelEs} • ${item.formattedTime}",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = kindColor
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = SeniorPalette.CallGreen,
                shape = CircleShape,
                border = BorderStroke(2.dp, extraColors.border),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactCard(
    contact: SeniorContact,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current

    Button(
        onClick = {
            context.vibrateSoftly()
            onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .semantics {
                contentDescription = "Llamar a ${contact.name}"
            },
        shape = RoundedCornerShape(22.dp),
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
            modifier = Modifier.fillMaxSize()
        ) {
            ContactAvatar(
                name = contact.name,
                photoPath = contact.photoPath,
                sizeDp = 90
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ContactAvatar(
    name: String,
    photoPath: String?,
    sizeDp: Int
) {
    val imageModel: Any? = remember(photoPath) {
        when {
            photoPath.isNullOrBlank() -> null
            photoPath.startsWith("content://") -> android.net.Uri.parse(photoPath)
            else -> File(photoPath).takeIf { it.exists() }
        }
    }
    if (imageModel != null) {
        AsyncImage(
            model = imageModel,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
        )
    } else {
        val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: ""
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(SeniorPalette.CallGreen),
            contentAlignment = Alignment.Center
        ) {
            if (initial.isNotEmpty()) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = (sizeDp * 0.45f).sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size((sizeDp * 0.6f).dp)
                )
            }
        }
    }
}

@Composable
private fun ContactActionDialog(
    contact: SeniorContact,
    showWhatsAppVideo: Boolean,
    onCallPhone: () -> Unit,
    onWhatsAppVideo: () -> Unit,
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
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ContactAvatar(
                    name = contact.name,
                    photoPath = contact.photoPath,
                    sizeDp = 104
                )

                Text(
                    text = "¿Quieres llamar a ${contact.name}?",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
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

                if (showWhatsAppVideo) {
                    SeniorWideButton(
                        text = "Videollamada WhatsApp",
                        icon = Icons.Default.Videocam,
                        containerColor = SeniorPalette.MessagesBlue,
                        contentColor = Color.White,
                        onClick = onWhatsAppVideo,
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

@Composable
private fun OtherContactsDialog(
    contacts: List<SeniorContact>,
    onContactClick: (SeniorContact) -> Unit,
    onAddNewContact: () -> Unit,
    onSortAlphabetically: () -> Unit,
    onDismiss: () -> Unit
) {
    val extraColors = LocalSeniorColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.5.dp, extraColors.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Otros contactos",
                    style = MaterialTheme.typography.headlineLarge,
                    color = extraColors.accentText
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SeniorWideButton(
                        text = "Añadir contacto",
                        icon = Icons.Default.PersonAdd,
                        containerColor = SeniorPalette.CallGreen,
                        contentColor = Color.White,
                        onClick = onAddNewContact,
                        modifier = Modifier.weight(1f),
                        minHeight = 58.dp
                    )

                    if (contacts.size > 1) {
                        SeniorWideButton(
                            text = "Ordenar A-Z",
                            icon = Icons.Default.SortByAlpha,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            onClick = onSortAlphabetically,
                            modifier = Modifier.weight(1f),
                            minHeight = 58.dp
                        )
                    }
                }

                if (contacts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No hay otros contactos añadidos.\n\nPuedes pulsar 'Añadir nuevo contacto' arriba para guardar un número en la agenda.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        lazyColumnItems(contacts, key = { it.id }) { contact ->
                            OtherContactCard(
                                contact = contact,
                                onClick = { onContactClick(contact) }
                            )
                        }
                    }
                }

                SeniorWideButton(
                    text = "Volver",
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

@Composable
private fun OtherContactCard(
    contact: SeniorContact,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current

    Button(
        onClick = {
            context.vibrateSoftly()
            onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Llamar a ${contact.name}"
            },
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(2.5.dp, extraColors.border),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactAvatar(
                name = contact.name,
                photoPath = contact.photoPath,
                sizeDp = 58
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 28.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = contact.phone,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
