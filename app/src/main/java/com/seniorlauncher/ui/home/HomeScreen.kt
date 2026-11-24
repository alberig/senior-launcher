package com.seniorlauncher.ui.home

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.ui.res.painterResource
import com.seniorlauncher.R
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seniorlauncher.data.model.HomeActionId
import com.seniorlauncher.domain.MissedCallsReader
import com.seniorlauncher.ui.components.HeaderBar
import com.seniorlauncher.ui.components.SeniorConfirmDialog
import com.seniorlauncher.ui.components.SeniorHoldEmergencyButton
import com.seniorlauncher.ui.components.SeniorTileButton
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.theme.SeniorPalette

private data class HomeTileSpec(
    val id: HomeActionId,
    val label: String,
    val icon: Any, // ImageVector or Painter
    val containerColor: Color,
    val contentColor: Color = Color.White,
    val badgeText: String? = null,
    val onClick: () -> Unit
)

/**
 * Pantalla principal de Inicio Fácil.
 * - Una sola pantalla sin scroll.
 * - Bloquea el botón atrás para no salir accidentalmente del launcher.
 * - Cuadrícula de 2 columnas con hasta 6 botones grandes y avisos estáticos de llamadas perdidas,
 *   mensajes de WhatsApp y avisos de Instagram.
 * - Barra inferior fija con EMERGENCIA y Ayuda.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenContacts: () -> Unit,
    onOpenAllowedApps: () -> Unit,
    onOpenSos: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAlarm: () -> Unit = {},
    onOpenWhatsApp: () -> Unit = { viewModel.openMessages() },
    onOpenCalendar: () -> Unit = {}
) {
    BackHandler(enabled = true) { }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val config by viewModel.config.collectAsStateWithLifecycle()
    val batteryStatus by viewModel.batteryStatus.collectAsStateWithLifecycle()
    val notificationCounts by viewModel.notificationCounts.collectAsStateWithLifecycle()
    val missedCallsFromLog by viewModel.missedCallsCount.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    // Actualizar contadores al volver a la pantalla principal (ON_RESUME)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshBadges()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Escuchar en tiempo real cambios en el registro de llamadas (CallLog)
    DisposableEffect(Unit) {
        if (!MissedCallsReader.hasCallLogPermission(context)) {
            return@DisposableEffect onDispose { }
        }
        val callLogObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                viewModel.refreshBadges()
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                CallLog.Calls.CONTENT_URI,
                true,
                callLogObserver
            )
        }
        onDispose {
            runCatching { context.contentResolver.unregisterContentObserver(callLogObserver) }
        }
    }

    val totalMissedCalls = maxOf(missedCallsFromLog, notificationCounts.missedCallNotificationCount)
    val callBadgeText = when {
        totalMissedCalls == 1 -> "1 perdida"
        totalMissedCalls > 1 -> "$totalMissedCalls perdidas"
        else -> null
    }

    val whatsAppBadgeText = when (val c = notificationCounts.whatsAppCount) {
        0 -> null
        1 -> "1 nuevo"
        else -> "$c nuevos"
    }

    val instagramBadgeText = when (val c = notificationCounts.instagramCount) {
        0 -> null
        1 -> "1 aviso"
        else -> "$c avisos"
    }

    val allTiles = listOf(
        HomeTileSpec(
            id = HomeActionId.CALL,
            label = "Llamar",
            icon = Icons.Default.Call,
            containerColor = SeniorPalette.CallGreen,
            badgeText = callBadgeText,
            onClick = onOpenContacts
        ),
        HomeTileSpec(
            id = HomeActionId.MESSAGES,
            label = "WhatsApp",
            icon = painterResource(id = R.drawable.ic_whatsapp),
            containerColor = SeniorPalette.WhatsAppGreen,
            badgeText = whatsAppBadgeText,
            onClick = onOpenWhatsApp
        ),
        HomeTileSpec(
            id = HomeActionId.CAMERA,
            label = "Cámara",
            icon = Icons.Default.CameraAlt,
            containerColor = SeniorPalette.CameraPurple,
            onClick = viewModel::openCamera
        ),
        HomeTileSpec(
            id = HomeActionId.PHOTOS,
            label = "Fotos",
            icon = Icons.Default.PhotoLibrary,
            containerColor = SeniorPalette.PhotosBrown,
            onClick = viewModel::openPhotos
        ),
        HomeTileSpec(
            id = HomeActionId.INSTAGRAM,
            label = "Instagram",
            icon = painterResource(id = R.drawable.ic_instagram),
            containerColor = SeniorPalette.InstagramMagenta,
            badgeText = instagramBadgeText,
            onClick = viewModel::openInstagram
        ),
        HomeTileSpec(
            id = HomeActionId.APPS,
            label = "Mis Apps",
            icon = Icons.Default.Apps,
            containerColor = SeniorPalette.AppsBlue,
            onClick = onOpenAllowedApps
        )
    )

    val tileById = allTiles.associateBy { it.id }
    val orderedIds = config?.buttonOrder ?: HomeActionId.entries
    val visibleButtons = config?.visibleButtons ?: HomeActionId.entries.toSet()
    val visibleTiles = orderedIds
        .filter { it in visibleButtons }
        .mapNotNull { tileById[it] }

    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val isLargeFontMode = fontScale >= 1.5f
    val rows = visibleTiles.chunked(2)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            HeaderBar(
                batteryStatus = batteryStatus,
                onOpenAlarm = onOpenAlarm,
                onOpenCalendar = onOpenCalendar
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Cuadrícula central:
            // - A escala normal (< 1.5): 2 columnas sin scroll para no desorientar.
            // - Con fontScale alto (>= 1.5): 1 columna con scroll cómodo, con EMERGENCIA y Ayuda siempre fijas abajo.
            if (isLargeFontMode) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 6.dp)
                ) {
                    items(visibleTiles, key = { it.id.name }) { tile ->
                        SeniorTileButton(
                            text = tile.label,
                            icon = tile.icon,
                            containerColor = tile.containerColor,
                            contentColor = tile.contentColor,
                            badgeText = tile.badgeText,
                            onClick = tile.onClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 82.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rows.forEach { rowTiles ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowTiles.forEach { tile ->
                                SeniorTileButton(
                                    text = tile.label,
                                    icon = tile.icon,
                                    containerColor = tile.containerColor,
                                    contentColor = tile.contentColor,
                                    badgeText = tile.badgeText,
                                    onClick = tile.onClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                )
                            }
                            if (rowTiles.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Barra inferior fija: EMERGENCIA (mantener pulsado 3s) + Ayuda
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SeniorHoldEmergencyButton(
                    onTriggerEmergency = onOpenSos,
                    holdSecondsRequired = 3,
                    icon = Icons.Default.Warning,
                    containerColor = SeniorPalette.EmergencyRed,
                    contentColor = Color.White,
                    modifier = Modifier.weight(0.66f),
                    minHeight = 76.dp
                )
                SeniorWideButton(
                    text = "Ayuda",
                    icon = Icons.AutoMirrored.Filled.Help,
                    containerColor = SeniorPalette.HelpBlue,
                    contentColor = Color.White,
                    onClick = onOpenHelp,
                    modifier = Modifier.weight(0.34f),
                    minHeight = 76.dp
                )
            }
        }
    }

    feedbackMessage?.let { message ->
        SeniorConfirmDialog(
            title = "Aviso",
            message = message,
            confirmText = "Entendido",
            cancelText = "Cerrar",
            confirmIcon = Icons.Default.Info,
            onConfirm = viewModel::dismissFeedback,
            onDismiss = viewModel::dismissFeedback
        )
    }
}
