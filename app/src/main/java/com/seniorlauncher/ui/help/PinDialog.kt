package com.seniorlauncher.ui.help

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.local.PinVerificationResult
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette
import com.seniorlauncher.util.vibrateSoftly
import kotlinx.coroutines.launch

/**
 * Teclado numérico grande para introducir el PIN de 4 dígitos del Modo Cuidador.
 * Valida contra el hash almacenado en DataStore y respeta el bloqueo temporal tras 3 fallos.
 */
@Composable
fun PinDialog(
    onPinVerified: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as SeniorLauncherApp
    val scope = rememberCoroutineScope()
    val extraColors = LocalSeniorColors.current

    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submitPin(pin: String) {
        scope.launch {
            when (val result = app.dataStore.verifyPin(pin)) {
                is PinVerificationResult.Success -> onPinVerified()
                is PinVerificationResult.NotConfigured -> onPinVerified()
                is PinVerificationResult.Invalid -> {
                    enteredPin = ""
                    errorMessage = "PIN incorrecto. Quedan ${result.attemptsRemaining} intento(s)."
                }
                is PinVerificationResult.LockedOut -> {
                    enteredPin = ""
                    errorMessage = "Demasiados intentos. Espera ${result.remainingSeconds} segundos."
                }
            }
        }
    }

    fun onDigitPressed(digit: String) {
        if (enteredPin.length >= 4) return
        context.vibrateSoftly()
        errorMessage = null
        val updated = enteredPin + digit
        enteredPin = updated
        if (updated.length == 4) {
            submitPin(updated)
        }
    }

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
            border = BorderStroke(3.dp, extraColors.border)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "PIN del Cuidador",
                    style = MaterialTheme.typography.headlineLarge,
                    color = extraColors.accentText,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Introduce el PIN de 4 dígitos",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                // Indicador visual de los 4 dígitos
                val dots = List(4) { index -> if (index < enteredPin.length) "●" else "○" }.joinToString("   ")
                Text(
                    text = dots,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 38.sp),
                    color = extraColors.accentText,
                    modifier = Modifier.semantics {
                        contentDescription = "${enteredPin.length} de 4 dígitos introducidos"
                    }
                )

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = SeniorPalette.EmergencyRed,
                        textAlign = TextAlign.Center
                    )
                }

                // Teclado numérico 3x4
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { digit ->
                            PinKeyButton(
                                label = digit,
                                onClick = { onDigitPressed(digit) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    PinKeyButton(
                        label = "0",
                        onClick = { onDigitPressed("0") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            context.vibrateSoftly()
                            if (enteredPin.isNotEmpty()) {
                                enteredPin = enteredPin.dropLast(1)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(68.dp)
                            .semantics { contentDescription = "Borrar último dígito" },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SeniorPalette.TorchOffSlate,
                            contentColor = Color.White
                        ),
                        border = BorderStroke(2.dp, extraColors.border)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = null
                        )
                    }
                }

                SeniorWideButton(
                    text = "Cancelar",
                    icon = Icons.Default.Close,
                    containerColor = SeniorPalette.TorchOffSlate,
                    contentColor = Color.White,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 68.dp
                )
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extraColors = LocalSeniorColors.current
    Button(
        onClick = onClick,
        modifier = modifier
            .height(68.dp)
            .semantics { contentDescription = "Número $label" },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ),
        border = BorderStroke(2.dp, extraColors.border)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold)
        )
    }
}
