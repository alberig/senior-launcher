package com.seniorlauncher.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.local.PinSecurityHelper
import com.seniorlauncher.domain.DefaultLauncherHelper
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette
import kotlinx.coroutines.launch

/**
 * Asistente guiado paso a paso (5 pasos) para la primera ejecución.
 * Pensado para que un familiar configure el móvil antes de entregárselo a la persona mayor.
 */
@Composable
fun OnboardingScreen(
    onOpenContactsSetup: () -> Unit,
    onOpenAppsSetup: () -> Unit,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as SeniorLauncherApp
    val scope = rememberCoroutineScope()
    val extraColors = LocalSeniorColors.current

    var currentStep by remember { mutableIntStateOf(1) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var permissionsStatus by remember { mutableStateOf("") }

    val requiredPermissions = remember {
        arrayOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.CAMERA
        )
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val grantedCount = results.values.count { it }
        permissionsStatus = "Permisos concedidos: $grantedCount de ${results.size}. Puedes continuar sin problema."
    }

    val defaultLauncherLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Paso $currentStep de 5",
                    style = MaterialTheme.typography.titleLarge,
                    color = SeniorPalette.MessagesBlue
                )

                when (currentStep) {
                    1 -> {
                        Text(
                            text = "Bienvenido a Inicio Fácil",
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText
                        )
                        OnboardingCard(
                            text = "Este asistente está pensado para que un familiar prepare el teléfono en menos de 2 minutos.\n\nLa persona mayor tendrá una pantalla sin distracciones, botones muy grandes y un botón de emergencia SOS."
                        )
                    }

                    2 -> {
                        Text(
                            text = "Crea un PIN de Cuidador",
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText
                        )
                        OnboardingCard(
                            text = "Este código de 4 números evitará que la persona mayor entre por error en los ajustes."
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = {
                                if (it.length <= 4 && it.all(Char::isDigit)) {
                                    pinInput = it
                                    pinError = null
                                }
                            },
                            label = { Text("PIN de 4 dígitos") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        pinError?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = SeniorPalette.EmergencyRed
                            )
                        }
                    }

                    3 -> {
                        Text(
                            text = "Permisos necesarios",
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText
                        )
                        OnboardingCard(
                            text = "• Teléfono: para llamar directamente a familiares y al 112.\n• SMS y Ubicación: para enviar tu posición si se pulsa EMERGENCIA.\n• Cámara: para hacer fotos."
                        )
                        val allGranted = requiredPermissions.all {
                            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                        }
                        SeniorWideButton(
                            text = if (allGranted) "Permisos concedidos ✓" else "Conceder permisos",
                            icon = Icons.Default.Security,
                            containerColor = SeniorPalette.MessagesBlue,
                            contentColor = Color.White,
                            onClick = { permissionsLauncher.launch(requiredPermissions) },
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 72.dp
                        )
                        if (permissionsStatus.isNotEmpty()) {
                            Text(
                                text = permissionsStatus,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SeniorPalette.CallGreen
                            )
                        }
                    }

                    4 -> {
                        Text(
                            text = "Contactos y Apps iniciales",
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText
                        )
                        OnboardingCard(
                            text = "Puedes añadir ahora los contactos favoritos (y marcar quién recibe SMS de emergencia) y elegir las apps que aparecerán en «Mis Apps»."
                        )
                        SeniorWideButton(
                            text = "Añadir contactos favoritos",
                            icon = Icons.Default.Contacts,
                            containerColor = SeniorPalette.CallGreen,
                            contentColor = Color.White,
                            onClick = onOpenContactsSetup,
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 72.dp
                        )
                        SeniorWideButton(
                            text = "Elegir apps permitidas",
                            icon = Icons.Default.Apps,
                            containerColor = SeniorPalette.AppsTeal,
                            contentColor = Color.White,
                            onClick = onOpenAppsSetup,
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 72.dp
                        )
                    }

                    5 -> {
                        Text(
                            text = "Fijar como pantalla de inicio",
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText
                        )
                        OnboardingCard(
                            text = "Por último, selecciona «Inicio Fácil» como aplicación de inicio predeterminada para que al pulsar el botón Home siempre vuelva aquí."
                        )
                        val isDefault = DefaultLauncherHelper.isDefaultLauncher(context)
                        SeniorWideButton(
                            text = if (isDefault) "Ya es el Launcher predeterminado ✓" else "Establecer como Launcher",
                            icon = Icons.Default.Home,
                            containerColor = SeniorPalette.CameraPurple,
                            contentColor = Color.White,
                            onClick = {
                                val intent = DefaultLauncherHelper.createSetDefaultLauncherIntent(context)
                                defaultLauncherLauncher.launch(intent)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 72.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentStep > 1) {
                    SeniorWideButton(
                        text = "Atrás",
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        containerColor = SeniorPalette.TorchOffSlate,
                        contentColor = Color.White,
                        onClick = { currentStep-- },
                        modifier = Modifier.weight(0.42f),
                        minHeight = 72.dp
                    )
                }

                SeniorWideButton(
                    text = if (currentStep == 5) "¡Empezar!" else "Siguiente",
                    icon = if (currentStep == 5) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                    containerColor = SeniorPalette.CallGreen,
                    contentColor = Color.White,
                    onClick = {
                        when (currentStep) {
                            2 -> {
                                if (!PinSecurityHelper.isValidPinFormat(pinInput)) {
                                    pinError = "El PIN debe tener exactamente 4 números."
                                } else {
                                    scope.launch {
                                        app.dataStore.setPin(pinInput)
                                        currentStep = 3
                                    }
                                }
                            }
                            5 -> {
                                scope.launch {
                                    app.dataStore.setOnboardingCompleted(true)
                                    onCompleted()
                                }
                            }
                            else -> currentStep++
                        }
                    },
                    modifier = Modifier.weight(if (currentStep > 1) 0.58f else 1f),
                    minHeight = 72.dp
                )
            }
        }
    }
}

@Composable
private fun OnboardingCard(text: String) {
    val extraColors = LocalSeniorColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, extraColors.border)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(18.dp)
        )
    }
}
