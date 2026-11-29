package com.seniorlauncher.ui.caregiver

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seniorlauncher.data.model.ContactValidator
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.contacts.ContactAvatar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette

/**
 * Pantalla del Modo Cuidador para añadir, importar desde agenda (ACTION_PICK),
 * editar foto y marcar destinatarios de SMS SOS.
 */
@Composable
fun EditContactsScreen(
    viewModel: CaregiverViewModel,
    onBack: () -> Unit
) {
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val otherContacts by viewModel.otherContacts.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val extraColors = LocalSeniorColors.current

    var selectedTabIndex by remember { mutableStateOf(0) } // 0: Favoritos, 1: Otros contactos
    var editingContact by remember { mutableStateOf<SeniorContact?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }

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
            TopBackBar(label = "Atrás (Cuidador)", onBackClick = onBack)

            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = extraColors.accentText,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = {
                        selectedTabIndex = 0
                        viewModel.clearStatusMessage()
                    },
                    text = {
                        Text(
                            text = "Favoritos (${contacts.size}/${ContactValidator.MAX_FAVORITE_CONTACTS})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = {
                        selectedTabIndex = 1
                        viewModel.clearStatusMessage()
                    },
                    text = {
                        Text(
                            text = "Otros contactos (${otherContacts.size}/${ContactValidator.MAX_SECONDARY_CONTACTS})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                )
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = SeniorPalette.CallGreen,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            val isFavoriteTab = selectedTabIndex == 0
            val currentList = if (isFavoriteTab) contacts else otherContacts
            val maxCount = if (isFavoriteTab) ContactValidator.MAX_FAVORITE_CONTACTS else ContactValidator.MAX_SECONDARY_CONTACTS

            if (currentList.size < maxCount) {
                SeniorWideButton(
                    text = if (isFavoriteTab) "Añadir contacto favorito" else "Añadir a otros contactos",
                    icon = Icons.Default.Add,
                    containerColor = if (isFavoriteTab) SeniorPalette.CallGreen else SeniorPalette.MessagesBlue,
                    contentColor = Color.White,
                    onClick = {
                        viewModel.clearStatusMessage()
                        editingContact = null
                        showFormDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (!isFavoriteTab && currentList.size > 1) 8.dp else 12.dp),
                    minHeight = 68.dp
                )
            }

            if (!isFavoriteTab && currentList.size > 1) {
                SeniorWideButton(
                    text = "Ordenar de la A a la Z",
                    icon = Icons.Default.SortByAlpha,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        viewModel.sortOtherContactsAlphabetically()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    minHeight = 56.dp
                )
            }

            if (currentList.isEmpty()) {
                Text(
                    text = if (isFavoriteTab) {
                        "No hay contactos favoritos configurados."
                    } else {
                        "No hay otros contactos configurados.\nAñade aquí familiares o conocidos menos frecuentes para que aparezcan en el botón 'Otros contactos'."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(currentList.size, key = { currentList[it].id }) { index ->
                    val contact = currentList[index]
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extraColors.border.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                IconButton(
                                    onClick = {
                                        if (isFavoriteTab) {
                                            viewModel.moveContact(contact.id, moveUp = true)
                                        } else {
                                            viewModel.moveOtherContact(contact.id, moveUp = true)
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ArrowUpward,
                                        contentDescription = "Mover ${contact.name} arriba",
                                        modifier = Modifier.size(18.dp),
                                        tint = if (index > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (isFavoriteTab) {
                                            viewModel.moveContact(contact.id, moveUp = false)
                                        } else {
                                            viewModel.moveOtherContact(contact.id, moveUp = false)
                                        }
                                    },
                                    enabled = index < currentList.size - 1,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ArrowDownward,
                                        contentDescription = "Mover ${contact.name} abajo",
                                        modifier = Modifier.size(18.dp),
                                        tint = if (index < currentList.size - 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            ContactAvatar(
                                name = contact.name,
                                photoPath = contact.photoPath,
                                sizeDp = 48
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = contact.phone,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (contact.isSosRecipient) {
                                    Text(
                                        text = "SOS",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = SeniorPalette.EmergencyRed
                                    )
                                }
                            }
                            IconButton(onClick = {
                                editingContact = contact
                                showFormDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Editar ${contact.name}")
                            }
                            IconButton(onClick = {
                                if (isFavoriteTab) {
                                    viewModel.deleteContact(contact.id)
                                } else {
                                    viewModel.deleteOtherContact(contact.id)
                                }
                            }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Eliminar ${contact.name}",
                                    tint = SeniorPalette.EmergencyRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        ContactEditorDialog(
            initial = editingContact,
            isOtherContact = selectedTabIndex == 1,
            viewModel = viewModel,
            onDismiss = { showFormDialog = false }
        )
    }
}

@Composable
private fun ContactEditorDialog(
    initial: SeniorContact?,
    isOtherContact: Boolean,
    viewModel: CaregiverViewModel,
    onDismiss: () -> Unit
) {
    val extraColors = LocalSeniorColors.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var isSos by remember { mutableStateOf(initial?.isSosRecipient ?: false) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var photoRotation by remember { mutableStateOf(0) }
    var localError by remember { mutableStateOf<String?>(null) }

    // Selector de contacto nativo mediante ACTION_PICK (sin requerir permiso READ_CONTACTS)
    val pickContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        viewModel.extractPickedContact(uri) { picked ->
            name = picked.name
            phone = picked.phone
            if (picked.photoUri != null) {
                pickedPhotoUri = picked.photoUri
                photoRotation = 0
            }
            localError = null
        }
    }

    // Selector de foto de galería
    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) pickedPhotoUri = uri
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.5.dp, extraColors.border)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = when {
                        initial == null && isOtherContact -> "Nuevo contacto secundario"
                        initial == null -> "Nuevo contacto favorito"
                        isOtherContact -> "Editar otro contacto"
                        else -> "Editar contacto favorito"
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    color = extraColors.accentText
                )

                SeniorWideButton(
                    text = "Elegir de la agenda",
                    icon = Icons.Default.Contacts,
                    containerColor = SeniorPalette.MessagesBlue,
                    contentColor = Color.White,
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_PICK,
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                        )
                        pickContactLauncher.launch(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 64.dp
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        localError = null
                    },
                    label = { Text("Nombre (ej. Ana)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        localError = null
                    },
                    label = { Text("Teléfono") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SeniorWideButton(
                    text = if (pickedPhotoUri != null) "Cambiar foto elegida ✓" else if (initial?.photoPath != null) "Cambiar foto actual" else "Elegir foto (opcional)",
                    icon = Icons.Default.PhotoLibrary,
                    containerColor = SeniorPalette.PhotosBrown,
                    contentColor = Color.White,
                    onClick = { pickPhotoLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 64.dp
                )

                val activePhotoModel: Any? = pickedPhotoUri ?: initial?.photoPath?.let { File(it).takeIf { f -> f.exists() } }
                if (activePhotoModel != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            modifier = Modifier.size(60.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(activePhotoModel)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Vista previa foto",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .rotate(photoRotation.toFloat()),
                                contentScale = ContentScale.Crop
                            )
                        }

                        Button(
                            onClick = { photoRotation = (photoRotation + 90) % 360 },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SeniorPalette.MessagesBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.RotateRight, contentDescription = "Girar 90°")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (photoRotation == 0) "Girar foto" else "Girar (+${photoRotation}°)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                if (!isOtherContact) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = isSos,
                            onCheckedChange = { isSos = it }
                        )
                        Text(
                            text = "Enviar SMS con ubicación si pulsa EMERGENCIA",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                localError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = SeniorPalette.EmergencyRed
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SeniorWideButton(
                        text = "Cancelar",
                        icon = Icons.Default.Delete,
                        containerColor = SeniorPalette.TorchOffSlate,
                        contentColor = Color.White,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        minHeight = 68.dp
                    )
                    SeniorWideButton(
                        text = "Guardar",
                        icon = Icons.Default.Save,
                        containerColor = SeniorPalette.CallGreen,
                        contentColor = Color.White,
                        onClick = {
                            val validation = ContactValidator.validate(name, phone)
                            if (validation != null) {
                                localError = validation
                            } else {
                                if (isOtherContact) {
                                    viewModel.saveOtherContact(
                                        id = initial?.id,
                                        name = name,
                                        phone = phone,
                                        photoUri = pickedPhotoUri,
                                        existingPhotoPath = initial?.photoPath,
                                        rotationDegrees = photoRotation,
                                        onSuccess = onDismiss
                                    )
                                } else {
                                    viewModel.saveContact(
                                        id = initial?.id,
                                        name = name,
                                        phone = phone,
                                        isSosRecipient = isSos,
                                        photoUri = pickedPhotoUri,
                                        existingPhotoPath = initial?.photoPath,
                                        rotationDegrees = photoRotation,
                                        onSuccess = onDismiss
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        minHeight = 68.dp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
