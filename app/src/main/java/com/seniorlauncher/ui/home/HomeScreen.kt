package com.seniorlauncher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seniorlauncher.data.model.HomeActionId
import com.seniorlauncher.ui.components.HeaderBar
import com.seniorlauncher.ui.components.SeniorConfirmDialog
import com.seniorlauncher.ui.components.SeniorTileButton
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.theme.SeniorPalette

private data class HomeTileSpec(
    val id: HomeActionId,
    val label: String,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color = Color.White,
    val onClick: () -> Unit
)

/**
 * Pantalla principal de Inicio Fácil.
 * - Una sola pantalla sin scroll.
 * - Bloquea el botón atrás para no salir accidentalmente del launcher.
 * - Cuadrícula de 2 columnas con hasta 6 botones grandes y de colores diferenciados.
 * - Barra inferior fija con EMERGENCIA y Ayuda.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenContacts: () -> Unit,
    onOpenAllowedApps: () -> Unit,
    onOpenSos: () -> Unit,
    onOpenHelp: () -> Unit
) {
    // Impedir que el botón Atrás saque al usuario del launcher
    BackHandler(enabled = true) { }

    val config by viewModel.config.collectAsStateWithLifecycle()
    val batteryStatus by viewModel.batteryStatus.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val allTiles = listOf(
        HomeTileSpec(
            id = HomeActionId.CALL,
            label = "Llamar",
            icon = Icons.Default.Call,
            containerColor = SeniorPalette.CallGreen,
            onClick = onOpenContacts
        ),
        HomeTileSpec(
            id = HomeActionId.MESSAGES,
            label = "WhatsApp",
            icon = Icons.AutoMirrored.Filled.Message,
            containerColor = SeniorPalette.MessagesBlue,
            onClick = viewModel::openMessages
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
            icon = Icons.Default.PhotoCamera,
            containerColor = SeniorPalette.InstagramMagenta,
            onClick = viewModel::openInstagram
        ),
        HomeTileSpec(
            id = HomeActionId.APPS,
            label = "Mis Apps",
            icon = Icons.Default.Apps,
            containerColor = SeniorPalette.AppsTeal,
            onClick = onOpenAllowedApps
        )
    )

    val visibleTiles = allTiles.filter { it.id in config.visibleButtons }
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
            HeaderBar(batteryStatus = batteryStatus)

            Spacer(modifier = Modifier.height(10.dp))

            // Cuadrícula central de 2 columnas adaptativa sin scroll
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

            Spacer(modifier = Modifier.height(12.dp))

            // Barra inferior fija: EMERGENCIA (64%) + Ayuda (36%)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SeniorWideButton(
                    text = "EMERGENCIA",
                    icon = Icons.Default.Warning,
                    containerColor = SeniorPalette.EmergencyRed,
                    contentColor = Color.White,
                    onClick = onOpenSos,
                    modifier = Modifier.weight(0.64f),
                    minHeight = 76.dp,
                    accessibilityDescription = "Botón de emergencia SOS"
                )
                SeniorWideButton(
                    text = "Ayuda",
                    icon = Icons.AutoMirrored.Filled.Help,
                    containerColor = SeniorPalette.HelpBlue,
                    contentColor = Color.White,
                    onClick = onOpenHelp,
                    modifier = Modifier.weight(0.36f),
                    minHeight = 76.dp,
                    accessibilityDescription = "Necesitas ayuda"
                )
            }
        }

        feedbackMessage?.let { msg ->
            SeniorConfirmDialog(
                title = "Aviso",
                message = msg,
                confirmText = "Entendido",
                cancelText = "Cerrar",
                confirmIcon = Icons.Default.Info,
                confirmColor = SeniorPalette.MessagesBlue,
                onConfirm = viewModel::dismissFeedback,
                onDismiss = viewModel::dismissFeedback
            )
        }
    }
}
