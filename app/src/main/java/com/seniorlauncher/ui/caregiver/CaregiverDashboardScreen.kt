package com.seniorlauncher.ui.caregiver

import kotlinx.coroutines.flow.first

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Send
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.seniorlauncher.domain.DefaultLauncherHelper
import com.seniorlauncher.domain.SeniorInCallService
import com.seniorlauncher.domain.SeniorNotificationListener
import com.seniorlauncher.domain.SeniorUpdateManager
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette
import com.seniorlauncher.util.vibrateSoftly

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
    onOpenSystemNotifications: () -> Unit,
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
                    minHeight = 56.dp
                )

                SeniorWideButton(
                    text = "Contactos favoritos y SOS",
                    icon = Icons.Default.Contacts,
                    containerColor = SeniorPalette.CallGreen,
                    contentColor = Color.White,
                    onClick = onEditContacts,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp
                )

                SeniorWideButton(
                    text = "Aplicaciones permitidas",
                    icon = Icons.Default.Apps,
                    containerColor = SeniorPalette.AppsTeal,
                    contentColor = Color.White,
                    onClick = onSelectApps,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp
                )

                SeniorWideButton(
                    text = "Botones de Inicio, PIN y SOS",
                    icon = Icons.Default.Settings,
                    containerColor = SeniorPalette.MessagesBlue,
                    contentColor = Color.White,
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp
                )

                val systemNotifs by SeniorNotificationListener.systemNotifications.collectAsState()
                SeniorWideButton(
                    text = if (systemNotifs.isNotEmpty()) {
                        "Avisos y Salud del Sistema (${systemNotifs.size} pendientes)"
                    } else {
                        "Avisos y Salud del Sistema (Espacio y SMS)"
                    },
                    icon = Icons.Default.Warning,
                    containerColor = if (systemNotifs.isNotEmpty()) Color(0xFFD32F2F) else SeniorPalette.CameraPurple,
                    contentColor = Color.White,
                    onClick = onOpenSystemNotifications,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp
                )

                // Acceso rápido a Ajustes, Actualizaciones de Sistema y Actualizar Apps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaregiverQuickButton(
                        text = "Ajustes",
                        icon = Icons.Default.Settings,
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                })
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    CaregiverQuickButton(
                        text = "Sistema",
                        icon = Icons.Default.SystemUpdate,
                        onClick = {
                            val updateIntent = Intent("android.settings.SYSTEM_UPDATE_SETTINGS").apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            val fallbackIntent = Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(updateIntent) }
                                .onFailure { runCatching { context.startActivity(fallbackIntent) } }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    CaregiverQuickButton(
                        text = "Apps",
                        icon = Icons.Default.Apps,
                        onClick = {
                            val playIntent = Intent("com.google.android.finsky.VIEW_MY_DOWNLOADS").apply {
                                setPackage("com.android.vending")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            val fallbackIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps")).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(playIntent) }
                                .onFailure { runCatching { context.startActivity(fallbackIntent) } }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                val notifEnabled = SeniorNotificationListener.isNotificationAccessEnabled(context)
                SeniorWideButton(
                    text = if (notifEnabled) "Avisos WhatsApp/Instagram activos ✓" else "Activar avisos de WhatsApp/Instagram",
                    icon = Icons.Default.NotificationsActive,
                    containerColor = SeniorPalette.InstagramMagenta,
                    contentColor = Color.White,
                    onClick = { SeniorNotificationListener.openNotificationAccessSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp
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
                    minHeight = 56.dp
                )

                SeniorWideButton(
                    text = "Enviar informe a Telegram ahora",
                    icon = Icons.Default.Send,
                    containerColor = Color(0xFF0088CC),
                    contentColor = Color.White,
                    onClick = {
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            com.seniorlauncher.domain.SeniorAnalyticsManager.generateAndSendDailySummary(context)
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                android.widget.Toast.makeText(context, "Informe enviado a Telegram", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp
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
                    minHeight = 56.dp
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

                // Portal Remoto del Cuidador y Puente WhatsApp (Homelab)
                Text(
                    text = "Portal Remoto y Puente WhatsApp (Homelab)",
                    style = MaterialTheme.typography.titleLarge,
                    color = extraColors.accentText,
                    modifier = Modifier.padding(top = 8.dp)
                )

                val portalScope = rememberCoroutineScope()
                val appInstance = remember { context.applicationContext as com.seniorlauncher.SeniorLauncherApp }
                val launcherCfg by appInstance.dataStore.configFlow.collectAsStateWithLifecycle(
                    initialValue = com.seniorlauncher.data.model.LauncherConfig()
                )
                var portalKeyInput by remember(launcherCfg.portalApiKey) { mutableStateOf(launcherCfg.portalApiKey) }
                var portalDeviceIdInput by remember(launcherCfg.portalDeviceId) { mutableStateOf(launcherCfg.portalDeviceId) }
                var useWaBridge by remember(launcherCfg.useHomelabWhatsAppBridge) { mutableStateOf(launcherCfg.useHomelabWhatsAppBridge) }
                val isDeviceOwner = remember { com.seniorlauncher.domain.DeviceOwnerPolicyManager.isDeviceOwner(context) }
                var portalFeedback by remember { mutableStateOf<String?>(null) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isDeviceOwner) "🛡️ Modo Device Owner (MDM): ACTIVO (OTA silencioso disponible)" else "⚠️ Modo Usuario Normal (sin Device Owner)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isDeviceOwner) SeniorPalette.CallGreen else extraColors.accentText
                        )
                        Text(
                            text = "Portal: https://cuidador.patunet.eu",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extraColors.accentText
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = portalDeviceIdInput,
                            onValueChange = { portalDeviceIdInput = it },
                            label = { Text("ID de este teléfono (ej: mama, pruebas)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = portalKeyInput,
                            onValueChange = { portalKeyInput = it },
                            label = { Text("API Key del Portal (X-API-Key)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Usar Puente WhatsApp del Homelab (WhatsApp oficial sigue recibiendo videollamadas)",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            androidx.compose.material3.Switch(
                                checked = useWaBridge,
                                onCheckedChange = { useWaBridge = it }
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                portalScope.launch {
                                    appInstance.dataStore.savePortalSettings(
                                        baseUrl = "https://cuidador.patunet.eu",
                                        apiKey = portalKeyInput,
                                        useBridge = useWaBridge,
                                        deviceId = portalDeviceIdInput
                                    )
                                    val devId = portalDeviceIdInput.ifBlank { "mama" }
                                    val ok = com.seniorlauncher.domain.RemotePortalClient.sendDeviceHeartbeat(
                                        context = context,
                                        baseUrl = "https://cuidador.patunet.eu",
                                        apiKey = portalKeyInput,
                                        deviceId = devId
                                    )
                                    if (ok) {
                                        val cfgJson = org.json.JSONObject().apply {
                                            put("darkTheme", launcherCfg.darkTheme)
                                            put("emergencyNumber", launcherCfg.emergencyNumber)
                                            put("simpleWhatsAppEnabled", launcherCfg.simpleWhatsAppEnabled)
                                            put("allowGroupReplyByVoice", launcherCfg.allowGroupReplyByVoice)
                                            put("customInCallUiEnabled", launcherCfg.customInCallUiEnabled)
                                            put("caregiverSmsReportEnabled", launcherCfg.caregiverSmsReportEnabled)
                                            put("caregiverSmsTargetPhone", launcherCfg.caregiverSmsTargetPhone)
                                            put("useHomelabWhatsAppBridge", useWaBridge)
                                            put("visibleButtons", org.json.JSONArray(launcherCfg.visibleButtons.map { it.name }))
                                            val favContacts = com.seniorlauncher.data.local.LauncherDataStore(context).contactsFlow.first()
                                            val contactsArr = org.json.JSONArray().apply {
                                                favContacts.forEach { c ->
                                                    put(org.json.JSONObject().apply {
                                                        put("id", c.id)
                                                        put("name", c.name)
                                                        put("phone", c.phone)
                                                        put("phoneNumber", c.phone)
                                                        put("isSosRecipient", c.isSosRecipient)
                                                    })
                                                }
                                            }
                                            put("contacts", contactsArr)
                                        }.toString()
                                        com.seniorlauncher.domain.RemotePortalClient.reportCurrentAppConfig(
                                            baseUrl = "https://cuidador.patunet.eu",
                                            apiKey = portalKeyInput,
                                            configJson = cfgJson,
                                            deviceId = devId
                                        )
                                    }
                                    portalFeedback = if (ok) {
                                        "✅ Guardado y conectado con el Portal (${portalDeviceIdInput.ifBlank { "mama" }}). Batería y estado enviados."
                                    } else {
                                        "⚠️ Guardado, pero no se pudo conectar con el Portal. Revisa la API Key."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Guardar y probar conexión con el Portal")
                        }
                        portalFeedback?.let { fb ->
                            Text(text = fb, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                // Actualizaciones OTA remotas
                Text(
                    text = "Actualizaciones Remotas (OTA)",
                    style = MaterialTheme.typography.titleLarge,
                    color = extraColors.accentText,
                    modifier = Modifier.padding(top = 8.dp)
                )

                val coroutineScope = rememberCoroutineScope()
                val installedVersion = remember { SeniorUpdateManager.getAppVersionName(context) }
                var otaState by remember {
                    mutableStateOf(
                        SeniorUpdateManager.OtaUiState(currentVersion = installedVersion)
                    )
                }
                val hasInstallPermission = SeniorUpdateManager.canInstallPackages(context)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Versión instalada: v${otaState.currentVersion}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "Versión más nueva: ${otaState.latestVersion ?: "Sin comprobar"}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = extraColors.accentText
                        )

                        if (!hasInstallPermission) {
                            Text(
                                text = "⚠️ Falta activar el permiso de instalar aplicaciones desconocidas.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SeniorPalette.EmergencyRed
                            )
                            OutlinedButton(
                                onClick = { SeniorUpdateManager.openInstallPermissionSettings(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Activar permiso de instalación OTA")
                            }
                        }

                        if (otaState.isBusy) {
                            val progressValue = otaState.progress
                            if (progressValue != null) {
                                LinearProgressIndicator(
                                    progress = { progressValue },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }

                        if (otaState.stepLabel.isNotBlank()) {
                            Text(
                                text = otaState.stepLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    otaState.isError -> SeniorPalette.EmergencyRed
                                    otaState.isSuccess -> SeniorPalette.CallGreen
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }

                        SeniorWideButton(
                            text = if (otaState.isBusy) "Instalando / Comprobando..." else "Buscar e instalar actualización",
                            icon = Icons.Default.SystemUpdate,
                            containerColor = SeniorPalette.MessagesBlue,
                            contentColor = Color.White,
                            onClick = {
                                if (otaState.isBusy) return@SeniorWideButton
                                if (!isDeviceOwner && !SeniorUpdateManager.canInstallPackages(context)) {
                                    otaState = otaState.copy(
                                        stepLabel = "❌ Activa primero el permiso de instalar aplicaciones desconocidas.",
                                        isBusy = false,
                                        isError = true,
                                        isSuccess = false
                                    )
                                    SeniorUpdateManager.openInstallPermissionSettings(context)
                                    return@SeniorWideButton
                                }
                                otaState = otaState.copy(
                                    stepLabel = "Buscando nueva versión en GitHub...",
                                    progress = null,
                                    isBusy = true,
                                    isError = false,
                                    isSuccess = false
                                )
                                coroutineScope.launch {
                                    when (val res = SeniorUpdateManager.checkForUpdate(context)) {
                                        is SeniorUpdateManager.CheckResult.UpdateAvailable -> {
                                            val tag = res.info.tagName
                                            otaState = otaState.copy(
                                                latestVersion = tag,
                                                stepLabel = "Descargando $tag (0%)...",
                                                progress = 0f,
                                                isBusy = true
                                            )
                                            val apk = SeniorUpdateManager.downloadApk(
                                                context = context,
                                                downloadUrl = res.info.downloadUrl,
                                                onProgress = { pct ->
                                                    otaState = otaState.copy(
                                                        stepLabel = "Descargando $tag ($pct%)...",
                                                        progress = pct / 100f
                                                    )
                                                }
                                            )
                                            if (apk != null) {
                                                otaState = otaState.copy(
                                                    stepLabel = "Abriendo instalador de Android...",
                                                    progress = 1f
                                                )
                                                val launched = SeniorUpdateManager.installApk(context, apk)
                                                otaState = if (launched) {
                                                    otaState.copy(
                                                        stepLabel = "✅ Instalador abierto para $tag. Confirma 'Actualizar' en pantalla.",
                                                        isBusy = false,
                                                        isSuccess = true,
                                                        isError = false
                                                    )
                                                } else {
                                                    otaState.copy(
                                                        stepLabel = "❌ No se pudo abrir el instalador de Android.",
                                                        isBusy = false,
                                                        isError = true,
                                                        isSuccess = false
                                                    )
                                                }
                                            } else {
                                                otaState = otaState.copy(
                                                    stepLabel = "❌ Error al descargar el APK desde GitHub.",
                                                    isBusy = false,
                                                    isError = true,
                                                    isSuccess = false
                                                )
                                            }
                                        }
                                        is SeniorUpdateManager.CheckResult.UpToDate -> {
                                            otaState = otaState.copy(
                                                latestVersion = "v${otaState.currentVersion}",
                                                stepLabel = "✅ Ya tienes la última versión instalada (v${otaState.currentVersion}).",
                                                progress = null,
                                                isBusy = false,
                                                isSuccess = true,
                                                isError = false
                                            )
                                        }
                                        is SeniorUpdateManager.CheckResult.Error -> {
                                            otaState = otaState.copy(
                                                stepLabel = "❌ Error al comprobar actualización: ${res.message}",
                                                progress = null,
                                                isBusy = false,
                                                isError = true,
                                                isSuccess = false
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 72.dp
                        )
                    }
                }

                SeniorWideButton(
                    text = "Restaurar launcher de Samsung por defecto",
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    containerColor = SeniorPalette.EmergencyRed,
                    contentColor = Color.White,
                    onClick = {
                        android.widget.Toast.makeText(
                            context,
                            "Toca 'Inicio de One UI' para volver al launcher de Samsung",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                        DefaultLauncherHelper.openHomeSettings(context)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 72.dp
                )

                Text(
                    text = "Nota: Al pulsar el botón rojo se abrirá la lista del sistema. Solo debes tocar 'Inicio de One UI' (1 clic) para dejar el teléfono exactamente como venía de fábrica.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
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

            // Fila 1: 3 chips con distribución equilibrada
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HealthStatusPill(label = "Llamadas", isOk = callsOk, modifier = Modifier.weight(1f))
                HealthStatusPill(label = "Avisos", isOk = notifOk, modifier = Modifier.weight(1f))
                HealthStatusPill(label = "GPS", isOk = locOk, modifier = Modifier.weight(1f))
            }

            // Fila 2: 2 chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HealthStatusPill(label = "Launcher", isOk = launcherOk, modifier = Modifier.weight(1f))
                HealthStatusPill(label = "Batería protegida", isOk = batteryOk, modifier = Modifier.weight(1.3f))
            }
        }
    }
}

@Composable
private fun HealthStatusPill(
    label: String,
    isOk: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isOk) SeniorPalette.CallGreen.copy(alpha = 0.15f) else SeniorPalette.EmergencyRed.copy(alpha = 0.15f),
        border = BorderStroke(1.5.dp, if (isOk) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = if (isOk) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed,
                modifier = Modifier.size(9.dp)
            ) {}
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/**
 * Botón compacto con icono superior y texto centrado en una sola línea,
 * diseñado específicamente para barras de 3 accesos rápidos sin saltos de línea antiestéticos.
 */
@Composable
private fun CaregiverQuickButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Surface(
        onClick = {
            context.vibrateSoftly()
            onClick()
        },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = modifier.defaultMinSize(minHeight = 60.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
