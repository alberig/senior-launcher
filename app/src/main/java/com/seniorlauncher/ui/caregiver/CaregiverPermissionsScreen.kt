package com.seniorlauncher.ui.caregiver

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.seniorlauncher.domain.DefaultLauncherHelper
import com.seniorlauncher.domain.SeniorInCallService
import com.seniorlauncher.domain.SeniorNotificationListener
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette

enum class PermissionType {
    RUNTIME,
    NOTIFICATION_LISTENER,
    DEFAULT_DIALER,
    DEFAULT_LAUNCHER,
    BATTERY_OPTIMIZATION,
    FULL_SCREEN_INTENT
}

data class PermissionItem(
    val id: String,
    val title: String,
    val description: String,
    val permissionType: PermissionType,
    val runtimePermissions: List<String> = emptyList()
)

object PermissionDefinitions {
    val ALL_ITEMS = listOf(
        PermissionItem(
            id = "calls",
            title = "Llamadas de teléfono",
            description = "Permite llamar a familiares con un toque y contestar llamadas.",
            permissionType = PermissionType.RUNTIME,
            runtimePermissions = listOf(
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.ANSWER_PHONE_CALLS
            )
        ),
        PermissionItem(
            id = "sms",
            title = "Mensajes SMS de auxilio",
            description = "Permite enviar SMS automáticos a familiares al pulsar EMERGENCIA.",
            permissionType = PermissionType.RUNTIME,
            runtimePermissions = listOf(Manifest.permission.SEND_SMS)
        ),
        PermissionItem(
            id = "location",
            title = "Ubicación GPS",
            description = "Incluye la posición exacta en el SMS de auxilio en emergencias.",
            permissionType = PermissionType.RUNTIME,
            runtimePermissions = listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        ),
        PermissionItem(
            id = "contacts",
            title = "Acceso a contactos",
            description = "Permite al cuidador importar nombres y números de la libreta.",
            permissionType = PermissionType.RUNTIME,
            runtimePermissions = listOf(Manifest.permission.READ_CONTACTS)
        ),
        PermissionItem(
            id = "call_log",
            title = "Registro de llamadas",
            description = "Muestra el aviso de llamadas perdidas en la pantalla principal.",
            permissionType = PermissionType.RUNTIME,
            runtimePermissions = listOf(Manifest.permission.READ_CALL_LOG)
        ),
        PermissionItem(
            id = "calendar",
            title = "Calendario",
            description = "Muestra las citas médicas y eventos de hoy y mañana.",
            permissionType = PermissionType.RUNTIME,
            runtimePermissions = listOf(Manifest.permission.READ_CALENDAR)
        ),
        PermissionItem(
            id = "mic",
            title = "Micrófono",
            description = "Permite responder mensajes de WhatsApp usando la voz.",
            permissionType = PermissionType.RUNTIME,
            runtimePermissions = listOf(Manifest.permission.RECORD_AUDIO)
        ),
        PermissionItem(
            id = "notif_access",
            title = "Acceso a notificaciones",
            description = "Imprescindible para detectar mensajes de WhatsApp y avisos.",
            permissionType = PermissionType.NOTIFICATION_LISTENER
        ),
        PermissionItem(
            id = "default_dialer",
            title = "Teléfono predeterminado",
            description = "Permite sustituir el deslizador por botones gigantes al recibir llamadas.",
            permissionType = PermissionType.DEFAULT_DIALER
        ),
        PermissionItem(
            id = "default_launcher",
            title = "Inicio Fácil como Launcher",
            description = "Evita que la persona mayor se salga al escritorio estándar de Android.",
            permissionType = PermissionType.DEFAULT_LAUNCHER
        ),
        PermissionItem(
            id = "battery_opt",
            title = "Exclusión de ahorro de batería",
            description = "Evita que Samsung/Xiaomi cierre los avisos de WhatsApp en segundo plano.",
            permissionType = PermissionType.BATTERY_OPTIMIZATION
        )
    )

    fun isItemGranted(context: Context, item: PermissionItem): Boolean {
        return when (item.permissionType) {
            PermissionType.RUNTIME -> {
                item.runtimePermissions.all { perm ->
                    ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
                }
            }
            PermissionType.NOTIFICATION_LISTENER -> {
                SeniorNotificationListener.isNotificationAccessEnabled(context)
            }
            PermissionType.DEFAULT_DIALER -> {
                SeniorInCallService.isDefaultDialer(context)
            }
            PermissionType.DEFAULT_LAUNCHER -> {
                DefaultLauncherHelper.isDefaultLauncher(context)
            }
            PermissionType.BATTERY_OPTIMIZATION -> {
                val pm = context.getSystemService(PowerManager::class.java)
                pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
            }
            PermissionType.FULL_SCREEN_INTENT -> true
        }
    }

    fun getMissingCount(context: Context): Int {
        return ALL_ITEMS.count { !isItemGranted(context, it) }
    }
}

@Composable
fun CaregiverPermissionsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var refreshKey by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshKey++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launcherContract = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        refreshKey++
    }

    val multiplePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshKey++
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launcherContract.launch(intent)
    }

    fun activatePermission(item: PermissionItem) {
        when (item.permissionType) {
            PermissionType.RUNTIME -> {
                val activity = context as? Activity
                val shouldOpenSettings = activity != null && item.runtimePermissions.any { perm ->
                    !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm) &&
                            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
                }
                // Si el sistema no volverá a preguntar o falló antes, abrimos ajustes de la app
                if (shouldOpenSettings) {
                    multiplePermLauncher.launch(item.runtimePermissions.toTypedArray())
                } else {
                    multiplePermLauncher.launch(item.runtimePermissions.toTypedArray())
                }
            }
            PermissionType.NOTIFICATION_LISTENER -> {
                SeniorNotificationListener.openNotificationAccessSettings(context)
            }
            PermissionType.DEFAULT_DIALER -> {
                val intent = SeniorInCallService.createSetDefaultDialerIntent(context)
                launcherContract.launch(intent)
            }
            PermissionType.DEFAULT_LAUNCHER -> {
                val intent = DefaultLauncherHelper.createSetDefaultLauncherIntent(context)
                launcherContract.launch(intent)
            }
            PermissionType.BATTERY_OPTIMIZATION -> {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                runCatching { launcherContract.launch(intent) }.onFailure {
                    val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    runCatching { launcherContract.launch(fallback) }
                }
            }
            PermissionType.FULL_SCREEN_INTENT -> {}
        }
    }

    val items = PermissionDefinitions.ALL_ITEMS
    val missingCount = remember(refreshKey) { PermissionDefinitions.getMissingCount(context) }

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
            TopBackBar(label = "Volver a Cuidador", onBackClick = onBack)

            Text(
                text = "Permisos y Accesos",
                style = MaterialTheme.typography.headlineLarge,
                color = extraColors.accentText
            )

            Text(
                text = if (missingCount == 0) {
                    "Todos los permisos y accesos están activos. El teléfono está completamente configurado."
                } else {
                    "Faltan $missingCount accesos o permisos por activar. Actívalos aquí para evitar avisos a la persona mayor."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = if (missingCount == 0) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items) { item ->
                    val isGranted = remember(refreshKey) { PermissionDefinitions.isItemGranted(context, item) }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(2.dp, extraColors.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (isGranted) SeniorPalette.CallGreen else SeniorPalette.EmergencyRed,
                                modifier = Modifier.size(32.dp)
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )
                            }

                            if (!isGranted) {
                                Button(
                                    onClick = { activatePermission(item) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SeniorPalette.MessagesBlue,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(text = "Activar", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text(
                                    text = "Activo ✓",
                                    color = SeniorPalette.CallGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SeniorPalette.WhatsAppGreen.copy(alpha = 0.12f)),
                        border = BorderStroke(1.5.dp, SeniorPalette.WhatsAppGreen)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(text = "💡", fontSize = 20.sp)
                                Text(
                                    text = "Consejo para WhatsApp",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Para evitar que toquen avisos flotantes y se salgan a la app oficial de WhatsApp, desactiva «Mostrar como ventana emergente» en los ajustes de WhatsApp.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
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
                                Text("Ajustes de Notificaciones de WhatsApp", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
