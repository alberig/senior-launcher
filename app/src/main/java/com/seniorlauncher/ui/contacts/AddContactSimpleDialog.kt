package com.seniorlauncher.ui.contacts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.seniorlauncher.data.model.ContactValidator
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette

/**
 * Diálogo accesible y simple para que la persona mayor (o alguien con ella)
 * guarde rápidamente un nuevo contacto (nombre y teléfono) en "Otros contactos".
 */
@Composable
fun AddContactSimpleDialog(
    initialPhone: String = "",
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val extraColors = LocalSeniorColors.current
    var nameText by remember { mutableStateOf("") }
    var phoneText by remember { mutableStateOf(initialPhone) }
    var validationError by remember { mutableStateOf<String?>(null) }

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
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Añadir a la agenda",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Escribe el nombre y el número de teléfono para guardarlo en la agenda.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = {
                            nameText = it
                            validationError = null
                        },
                        label = { Text("Nombre de la persona") },
                        placeholder = { Text("Ej: Carmen, Vecina...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words
                        ),
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SeniorPalette.CallGreen,
                            unfocusedBorderColor = extraColors.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = phoneText,
                        onValueChange = {
                            phoneText = it
                            validationError = null
                        },
                        label = { Text("Teléfono") },
                        placeholder = { Text("Ej: 612345678") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone
                        ),
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SeniorPalette.CallGreen,
                            unfocusedBorderColor = extraColors.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = SeniorPalette.EmergencyRed,
                        textAlign = TextAlign.Center
                    )
                }

                // Botón verde para Guardar
                SeniorWideButton(
                    text = "Guardar contacto",
                    icon = Icons.Default.Check,
                    containerColor = SeniorPalette.CallGreen,
                    contentColor = Color.White,
                    onClick = {
                        val trimmedName = nameText.trim()
                        val trimmedPhone = phoneText.trim()
                        val err = ContactValidator.validate(trimmedName, trimmedPhone)
                        if (err != null) {
                            validationError = err
                        } else {
                            onSave(trimmedName, trimmedPhone)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 72.dp
                )

                // Botón cancelar
                SeniorWideButton(
                    text = "Cancelar",
                    icon = Icons.Default.Close,
                    containerColor = SeniorPalette.TorchOffSlate,
                    contentColor = Color.White,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 64.dp
                )
            }
        }
    }
}
