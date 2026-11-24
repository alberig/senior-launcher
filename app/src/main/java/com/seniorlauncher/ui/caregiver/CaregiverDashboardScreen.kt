package com.seniorlauncher.ui.caregiver

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seniorlauncher.domain.DefaultLauncherHelper
import com.seniorlauncher.domain.SeniorInCallService
import com.seniorlauncher.domain.SeniorNotificationListener
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette

/**
 * Panel principal del Modo Cuidador.
 * Permite al familiar gestionar contactos, aplicaciones permitidas, ajustes, launcher y copias de seguridad.
 */
@Composable
fun CaregiverDashboardScreen(
    viewModel: CaregiverViewModel,
    onBack: () -> Unit,
    onEditContacts: () -> Unit,
    onSelectApps: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onRestartOnboarding: () -> Unit
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val statusMessage by viewModel.statusMessage.collectAsState()

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportBackup(it) }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importBackup(it) }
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
                .padding(16.dp)
        ) {
            TopBackBar(label = "Volver al Launcher", onBackClick = onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Modo Cuidador",
                    style = MaterialTheme.typography.headlineLarge,
                    color = extraColors.accentText
                )

                Text(
                    text = "Configura aquí qué contactos, aplicaciones y opciones verá la persona mayor.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                val missingPermCount = PermissionDefinitions.getMissingCount(context)
                SeniorWideButton(
                    text = if (missingPermCount == 0) "Permisos y Accesos (Completos ✓)" else "Permisos y Accesos ($missingPermCount pendientes)",
                    icon = Icons.Default.Security,
                    containerColor = if (missingPermCount == 0) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed,
                    contentColor = Color.White,
                    onClick = onOpenPermissions,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 76.dp
                )

                SeniorWideButton(
                    text = "Contactos favoritos y SOS",
                    icon = Icons.Default.Contacts,
                    containerColor = SeniorPalette.CallGreen,
                    contentColor = Color.White,
                    onClick = onEditContacts,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 76.dp
                )

                SeniorWideButton(
                    text = "Aplicaciones permitidas",
                    icon = Icons.Default.Apps,
                    containerColor = SeniorPalette.AppsTeal,
                    contentColor = Color.White,
                    onClick = onSelectApps,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 76.dp
                )

                SeniorWideButton(
                    text = "Botones de Inicio, PIN y SOS",
                    icon = Icons.Default.Settings,
                    containerColor = SeniorPalette.MessagesBlue,
                    contentColor = Color.White,
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 76.dp
                )

                val notifEnabled = SeniorNotificationListener.isNotificationAccessEnabled(context)
                SeniorWideButton(
                    text = if (notifEnabled) "Avisos WhatsApp/Instagram activos ✓" else "Activar avisos de WhatsApp/Instagram",
                    icon = Icons.Default.NotificationsActive,
                    containerColor = SeniorPalette.InstagramMagenta,
                    contentColor = Color.White,
                    onClick = { SeniorNotificationListener.openNotificationAccessSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 76.dp
                )

                val isDefaultDialer = SeniorInCallService.isDefaultDialer(context)
                SeniorWideButton(
                    text = if (isDefaultDialer) "Pantalla sencilla de llamadas activa ✓" else "Activar pantalla sencilla al recibir llamadas",
                    icon = Icons.Default.Call,
                    containerColor = SeniorPalette.CallGreen,
                    contentColor = Color.White,
                    onClick = {
                        val intent = SeniorInCallService.createSetDefaultDialerIntent(context)
                        defaultLauncherLauncher.launch(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 76.dp
                )

                Text(
                    text = "Consejo de respaldo Samsung: en Ajustes > Accesibilidad > Responder/finalizar llamadas, activa 'Pulsar para responder' para que tampoco tenga que deslizar si sale la pantalla del sistema.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                val isDefault = DefaultLauncherHelper.isDefaultLauncher(context)
                SeniorWideButton(
                    text = if (isDefault) "Launcher predeterminado activo" else "Fijar como Launcher inicial",
                    icon = Icons.Default.Home,
                    containerColor = SeniorPalette.CameraPurple,
                    contentColor = Color.White,
                    onClick = {
                        val intent = DefaultLauncherHelper.createSetDefaultLauncherIntent(context)
                        defaultLauncherLauncher.launch(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 76.dp
                )

                // Copia de seguridad y Restauración
                Text(
                    text = "Copia de Seguridad y Restauración",
                    style = MaterialTheme.typography.titleLarge,
                    color = extraColors.accentText,
                    modifier = Modifier.padding(top = 8.dp)
                )

                SeniorWideButton(
                    text = "Guardar copia de seguridad",
                    icon = Icons.Default.CloudUpload,
                    containerColor = SeniorPalette.MessagesBlue,
                    contentColor = Color.White,
                    onClick = {
                        val fileName = "senior_launcher_backup_${System.currentTimeMillis() / 1000}.json"
                        exportBackupLauncher.launch(fileName)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 72.dp
                )

                SeniorWideButton(
                    text = "Restaurar copia de seguridad",
                    icon = Icons.Default.CloudDownload,
                    containerColor = SeniorPalette.TorchOffSlate,
                    contentColor = Color.White,
                    onClick = {
                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 72.dp
                )

                SeniorWideButton(
                    text = "Salir / Cambiar de Launcher",
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    containerColor = SeniorPalette.TorchOffSlate,
                    contentColor = Color.White,
                    onClick = { DefaultLauncherHelper.openHomeSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 72.dp
                )

                SeniorWideButton(
                    text = "Repetir asistente inicial",
                    icon = Icons.Default.RestartAlt,
                    containerColor = SeniorPalette.PhotosBrown,
                    contentColor = Color.White,
                    onClick = onRestartOnboarding,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 72.dp
                )
            }

            SnackbarHost(hostState = snackbarHostState)
        }
    }
}
