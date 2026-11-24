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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class PinDialogMode {
    VERIFY,
    CREATE_STEP_1,
    CREATE_STEP_2,
    SHOW_RECOVERY_CODE,
    RECOVER_PIN
}

/**
 * Diálogo de seguridad para el Modo Cuidador:
 * - Nunca permite acceso fail-open si no hay PIN.
 * - Si no está configurado, guía en la creación de 4 dígitos con confirmación (2 pasos).
 * - Muestra un código de recuperación de 6 dígitos para apuntar en papel.
 * - Permite recuperar el PIN usando el código de recuperación en caso de olvido.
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

    var mode by remember { mutableStateOf(PinDialogMode.VERIFY) }
    var enteredPin by remember { mutableStateOf("") }
    var tempNewPin by remember { mutableStateOf("") }
    var generatedRecoveryCode by remember { mutableStateOf("") }
    var inputRecoveryCode by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isCheckingInitialPin by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val config = app.dataStore.configFlow.first()
        if (!config.hasPinConfigured) {
            mode = PinDialogMode.CREATE_STEP_1
        }
        isCheckingInitialPin = false
    }

    if (isCheckingInitialPin) return

    fun submitVerifyPin(pin: String) {
        scope.launch {
            when (val result = app.dataStore.verifyPin(pin)) {
                is PinVerificationResult.Success -> onPinVerified()
                is PinVerificationResult.NotConfigured -> {
                    // La ausencia de PIN NUNCA concede acceso (regla de oro de seguridad)
                    enteredPin = ""
                    mode = PinDialogMode.CREATE_STEP_1
                }
                is PinVerificationResult.Invalid -> {
                    enteredPin = ""
                    errorMessage = "PIN incorrecto. Quedan ${result.attemptsRemaining} intento(s)."
                }
                is PinVerificationResult.LockedOut -> {
                    enteredPin = ""
                    errorMessage = "Bloqueado por seguridad. Espera ${result.remainingSeconds} segundos."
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
            when (mode) {
                PinDialogMode.VERIFY -> submitVerifyPin(updated)
                PinDialogMode.CREATE_STEP_1 -> {
                    tempNewPin = updated
                    enteredPin = ""
                    mode = PinDialogMode.CREATE_STEP_2
                }
                PinDialogMode.CREATE_STEP_2 -> {
                    if (updated == tempNewPin) {
                        scope.launch {
                            val code = app.dataStore.setPin(updated)
                            generatedRecoveryCode = code
                            mode = PinDialogMode.SHOW_RECOVERY_CODE
                        }
                    } else {
                        enteredPin = ""
                        errorMessage = "Los dos PIN no coinciden. Inténtalo de nuevo."
                        mode = PinDialogMode.CREATE_STEP_1
                    }
                }
                else -> Unit
            }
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
                when (mode) {
                    PinDialogMode.SHOW_RECOVERY_CODE -> {
                        Text(
                            text = "Código de Recuperación",
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "¡IMPORTANTE! Apunta este código en papel por si olvidas el PIN:",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(2.dp, SeniorPalette.MessagesBlue),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = generatedRecoveryCode,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 6.sp
                                ),
                                color = SeniorPalette.MessagesBlue,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                            )
                        }
                        Text(
                            text = "Si en algún momento no recuerdas el PIN ni tienes este código, el último recurso es borrar datos de Inicio Fácil en los Ajustes de Android.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                        SeniorWideButton(
                            text = "He apuntado el código",
                            icon = Icons.Default.Check,
                            containerColor = SeniorPalette.CallGreen,
                            contentColor = Color.White,
                            onClick = onPinVerified,
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 68.dp
                        )
                    }

                    PinDialogMode.RECOVER_PIN -> {
                        Text(
                            text = "Recuperar PIN",
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Introduce el código de 6 dígitos que apuntaste:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        OutlinedTextField(
                            value = inputRecoveryCode,
                            onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) inputRecoveryCode = it },
                            textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        errorMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = SeniorPalette.EmergencyRed,
                                textAlign = TextAlign.Center
                            )
                        }

                        SeniorWideButton(
                            text = "Restablecer PIN a 1234",
                            icon = Icons.Default.Key,
                            containerColor = SeniorPalette.HelpBlue,
                            contentColor = Color.White,
                            onClick = {
                                scope.launch {
                                    val ok = app.dataStore.resetPinWithRecoveryCode(inputRecoveryCode, "1234")
                                    if (ok) {
                                        onPinVerified()
                                    } else {
                                        errorMessage = "Código de recuperación no válido."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 68.dp
                        )

                        SeniorWideButton(
                            text = "Volver",
                            icon = Icons.Default.Close,
                            containerColor = SeniorPalette.TorchOffSlate,
                            contentColor = Color.White,
                            onClick = {
                                errorMessage = null
                                mode = PinDialogMode.VERIFY
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 60.dp
                        )
                    }

                    PinDialogMode.VERIFY, PinDialogMode.CREATE_STEP_1, PinDialogMode.CREATE_STEP_2 -> {
                        val titleText = when (mode) {
                            PinDialogMode.CREATE_STEP_1 -> "Crear PIN de Cuidador"
                            PinDialogMode.CREATE_STEP_2 -> "Confirmar nuevo PIN"
                            else -> "PIN del Cuidador"
                        }
                        val subtitleText = when (mode) {
                            PinDialogMode.CREATE_STEP_1 -> "Elige 4 dígitos para proteger la configuración"
                            PinDialogMode.CREATE_STEP_2 -> "Vuelve a escribir los 4 dígitos"
                            else -> "Introduce el PIN de 4 dígitos"
                        }

                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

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

                        if (mode == PinDialogMode.VERIFY) {
                            Button(
                                onClick = {
                                    errorMessage = null
                                    mode = PinDialogMode.RECOVER_PIN
                                },
                                colors = ButtonDefaults.textButtonColors(),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = "¿Olvidaste el PIN? Pulsa aquí",
                                    color = SeniorPalette.HelpBlue,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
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
