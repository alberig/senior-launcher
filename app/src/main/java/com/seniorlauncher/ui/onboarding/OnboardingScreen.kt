package com.seniorlauncher.ui.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.local.PinSecurityHelper
import com.seniorlauncher.domain.DefaultLauncherHelper
import com.seniorlauncher.ui.caregiver.PermissionDefinitions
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
    onOpenPermissionsSetup: () -> Unit = {},
    onOpenContactsSetup: () -> Unit,
    onOpenAppsSetup: () -> Unit,
    onCompleted: () -> Unit,
    currentStep: Int,
    onStepChange: (Int) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as SeniorLauncherApp
    val scope = rememberCoroutineScope()
    val extraColors = LocalSeniorColors.current

    val config by app.dataStore.configFlow.collectAsState(initial = null)
    val hasPinConfigured = config?.hasPinConfigured == true
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var permissionsStatus by remember { mutableStateOf("") }

    // Si el usuario pulsa el botón Atrás del teléfono dentro del asistente, retrocede un paso
    BackHandler(enabled = currentStep > 1) {
        onStepChange(currentStep - 1)
    }

    val requiredPermissions = remember {
        arrayOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.CAMERA,
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.RECORD_AUDIO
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
    ) {
        if (DefaultLauncherHelper.isDefaultLauncher(context)) {
            scope.launch {
                app.dataStore.setOnboardingCompleted(true)
                onCompleted()
            }
        }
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
                        if (hasPinConfigured) {
                            Text(
                                text = "Ya hay un PIN guardado. Déjalo en blanco para mantenerlo o escribe uno nuevo.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = SeniorPalette.CallGreen
                            )
                        }
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = {
                                if (it.length <= 4 && it.all(Char::isDigit)) {
                                    pinInput = it
                                    pinError = null
                                }
                            },
                            label = {
                                Text(
                                    if (hasPinConfigured) "PIN actual guardado (opcional cambiar)"
                                    else "PIN de 4 dígitos"
                                )
                            },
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
                        val missingPermCount = PermissionDefinitions.getMissingCount(context)
                        Text(
                            text = "Permisos y Accesos",
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText
                        )
                        OnboardingCard(
                            text = "Para que la persona mayor disfrute de una experiencia fluida sin ventanas emergentes del sistema, activa los permisos esenciales ahora como cuidador."
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (missingPermCount == 0) SeniorPalette.CallGreen.copy(alpha = 0.15f) else SeniorPalette.EmergencyRed.copy(alpha = 0.15f),
                            border = BorderStroke(2.dp, if (missingPermCount == 0) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (missingPermCount == 0) "✓ Todos los permisos concedidos correctamente."
                                    else "Quedan $missingPermCount permisos o accesos pendientes.",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Pulsa el botón de abajo para revisar y activar cada acceso.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                )
                            }
                        }

                        SeniorWideButton(
                            text = if (missingPermCount == 0) "Revisar Permisos (Completos ✓)" else "Configurar Permisos ($missingPermCount pendientes)",
                            icon = Icons.Default.Security,
                            containerColor = if (missingPermCount == 0) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed,
                            contentColor = Color.White,
                            onClick = onOpenPermissionsSetup,
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 72.dp
                        )

                        // Consejo clave para evitar salidas involuntarias a WhatsApp nativo
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SeniorPalette.WhatsAppGreen.copy(alpha = 0.12f),
                            border = BorderStroke(1.5.dp, SeniorPalette.WhatsAppGreen),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(text = "💡", fontSize = 20.sp)
                                    Text(
                                        text = "Recomendación para WhatsApp",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Text(
                                    text = "Para que tu familiar use siempre la pantalla adaptada y no se pierda al tocar ventanas emergentes, desactiva «Mostrar como ventana emergente» en las notificaciones de WhatsApp.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                                )
                                Button(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, "com.whatsapp")
                                            }
                                            context.startActivity(intent)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SeniorPalette.WhatsAppGreen,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Ajustes de Notificaciones de WhatsApp", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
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
                                // Guardamos onboardingCompleted = true antes de abrir el selector del sistema,
                                // porque al elegir nuevo Launcher Android lanza inmediatamente la actividad HOME.
                                scope.launch {
                                    app.dataStore.setOnboardingCompleted(true)
                                    val intent = DefaultLauncherHelper.createSetDefaultLauncherIntent(context)
                                    defaultLauncherLauncher.launch(intent)
                                }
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
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        containerColor = SeniorPalette.TorchOffSlate,
                        contentColor = Color.White,
                        onClick = { onStepChange(currentStep - 1) },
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
                                if (pinInput.isEmpty() && hasPinConfigured) {
                                    onStepChange(3)
                                } else if (!PinSecurityHelper.isValidPinFormat(pinInput)) {
                                    pinError = "El PIN debe tener exactamente 4 números."
                                } else {
                                    scope.launch {
                                        app.dataStore.setPin(pinInput)
                                        pinInput = ""
                                        onStepChange(3)
                                    }
                                }
                            }
                            5 -> {
                                scope.launch {
                                    app.dataStore.setOnboardingCompleted(true)
                                    onCompleted()
                                }
                            }
                            else -> onStepChange(currentStep + 1)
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
