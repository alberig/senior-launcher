package com.seniorlauncher.ui.contacts

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.SeniorPalette

/**
 * Pantalla de Marcador Senior: teclado con botones grandes y claros
 * para personas mayores que necesitan marcar un número no guardado en la agenda.
 */
@Composable
fun SeniorDialpadScreen(
    onBack: () -> Unit,
    onCallNumber: (String) -> Unit,
    onSaveContact: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var dialedNumber by rememberSaveable { mutableStateOf("") }
    val view = LocalView.current

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TopBackBar(
                label = "Volver",
                onBackClick = onBack
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Visor del número con botón de borrar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (dialedNumber.isEmpty()) "Toca los números" else dialedNumber,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = if (dialedNumber.length > 9) 24.sp else 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (dialedNumber.isEmpty()) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )

                if (dialedNumber.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            dialedNumber = dialedNumber.dropLast(1)
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .semantics {
                                contentDescription = "Borrar último número"
                            }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = null,
                            tint = SeniorPalette.EmergencyRed,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Teclado numérico 3x4
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("*", "0", "#")
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                keys.forEach { rowKeys ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowKeys.forEach { key ->
                            DialKeyButton(
                                label = key,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    dialedNumber += key
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Botón para guardar como nuevo contacto si hay un número escrito
            if (dialedNumber.isNotBlank() && onSaveContact != null) {
                SeniorWideButton(
                    text = "Guardar número en la agenda",
                    icon = Icons.Default.PersonAdd,
                    containerColor = SeniorPalette.MessagesBlue,
                    contentColor = Color.White,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onSaveContact(dialedNumber.trim())
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 64.dp
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Botón de llamada grande
            SeniorWideButton(
                text = if (dialedNumber.isBlank()) "Escribe un número para llamar" else "LLAMAR A $dialedNumber",
                icon = Icons.Default.Phone,
                containerColor = if (dialedNumber.isNotBlank()) SeniorPalette.CallGreen else Color.Gray,
                contentColor = Color.White,
                onClick = {
                    if (dialedNumber.isNotBlank()) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onCallNumber(dialedNumber.trim())
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                minHeight = 76.dp
            )
        }
    }
}

@Composable
private fun DialKeyButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = "Número $label"
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
