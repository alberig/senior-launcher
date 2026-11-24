package com.seniorlauncher.ui.caregiver

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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

    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshHealthKey by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshHealthKey++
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

                // Panel de "Salud del teléfono" (Semáforo de permisos y accesos críticos)
                PhoneHealthCard(
                    refreshTrigger = refreshHealthKey,
                    onClick = onOpenPermissions
                )

                val missingPermCount = remember(refreshHealthKey) { PermissionDefinitions.getMissingCount(context) }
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
                    text = "Compartir copia (Drive, WhatsApp...)",
                    icon = Icons.Default.Share,
                    containerColor = SeniorPalette.WhatsAppGreen,
                    contentColor = Color.White,
                    onClick = {
                        viewModel.shareBackup { shareUri ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                putExtra(Intent.EXTRA_SUBJECT, "Copia de seguridad Inicio Fácil")
                                putExtra(Intent.EXTRA_TEXT, "Archivo JSON para clonar o restaurar la configuración de Inicio Fácil.")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            val chooser = Intent.createChooser(shareIntent, "Enviar copia de seguridad a...")
                            context.startActivity(chooser)
                        }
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

/**
 * Tarjeta de "Salud del teléfono" con semáforo rápido que comprueba el estado
 * de los 5 pilares críticos:
 * 1. Llamadas (CALL_PHONE, etc.)
 * 2. Notificaciones (SeniorNotificationListener)
 * 3. Ubicación (ACCESS_FINE_LOCATION para SOS)
 * 4. Launcher predeterminado (evitar que el senior se pierda)
 * 5. Batería sin restricciones (evitar que el sistema mate la app en segundo plano)
 */
@Composable
private fun PhoneHealthCard(
    refreshTrigger: Int,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current

    val callItem = remember { PermissionDefinitions.ALL_ITEMS.first { it.id == "calls" } }
    val notifItem = remember { PermissionDefinitions.ALL_ITEMS.first { it.id == "notif_access" } }
    val locItem = remember { PermissionDefinitions.ALL_ITEMS.first { it.id == "location" } }
    val launcherItem = remember { PermissionDefinitions.ALL_ITEMS.first { it.id == "default_launcher" } }
    val batteryItem = remember { PermissionDefinitions.ALL_ITEMS.first { it.id == "battery_opt" } }

    val callsOk = remember(refreshTrigger) { PermissionDefinitions.isItemGranted(context, callItem) }
    val notifOk = remember(refreshTrigger) { PermissionDefinitions.isItemGranted(context, notifItem) }
    val locOk = remember(refreshTrigger) { PermissionDefinitions.isItemGranted(context, locItem) }
    val launcherOk = remember(refreshTrigger) { PermissionDefinitions.isItemGranted(context, launcherItem) }
    val batteryOk = remember(refreshTrigger) { PermissionDefinitions.isItemGranted(context, batteryItem) }

    val allCriticalOk = callsOk && notifOk && locOk && launcherOk && batteryOk
    val issuesCount = listOf(callsOk, notifOk, locOk, launcherOk, batteryOk).count { !it }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(2.5.dp, if (allCriticalOk) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (allCriticalOk) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed,
                    modifier = Modifier.size(16.dp)
                ) {}

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = "Salud del teléfono",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = if (allCriticalOk) "Óptima ✓" else "$issuesCount alertas",
                    color = if (allCriticalOk) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Text(
                text = if (allCriticalOk) {
                    "Todos los accesos esenciales (llamadas, notificaciones, GPS, launcher y batería) están activos y protegidos."
                } else {
                    "Hay accesos esenciales desactivados. Toca aquí para ver los detalles y corregirlos."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HealthStatusPill(label = "Llamadas", isOk = callsOk)
                HealthStatusPill(label = "Avisos", isOk = notifOk)
                HealthStatusPill(label = "GPS", isOk = locOk)
                HealthStatusPill(label = "Launcher", isOk = launcherOk)
                HealthStatusPill(label = "Batería", isOk = batteryOk)
            }
        }
    }
}

@Composable
private fun HealthStatusPill(
    label: String,
    isOk: Boolean
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isOk) SeniorPalette.CallGreen.copy(alpha = 0.15f) else SeniorPalette.EmergencyRed.copy(alpha = 0.15f),
        border = BorderStroke(1.5.dp, if (isOk) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isOk) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed,
                modifier = Modifier.size(8.dp)
            ) {}
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
