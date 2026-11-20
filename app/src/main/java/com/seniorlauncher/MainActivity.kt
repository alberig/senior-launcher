package com.seniorlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.seniorlauncher.ui.components.SeniorConfirmDialog
import com.seniorlauncher.ui.components.SeniorTileButton
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorLauncherTheme
import com.seniorlauncher.ui.theme.SeniorPalette

/**
 * Actividad principal de Inicio Fácil (declarada como HOME / LAUNCHER en el Manifest).
 * En esta Fase 1 presenta el sistema de diseño accesible y los componentes base.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SeniorLauncherTheme(darkTheme = false) {
                // Bloqueamos el botón atrás en la pantalla principal del launcher
                BackHandler(enabled = true) { }

                Phase1DesignSystemPreview()
            }
        }
    }
}

@Composable
private fun Phase1DesignSystemPreview() {
    var showConfirmSample by remember { mutableStateOf(false) }
    val extraColors = LocalSeniorColors.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Cabecera de prueba (Fase 1)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "12:15",
                    style = MaterialTheme.typography.displayLarge,
                    color = extraColors.accentText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Viernes, 20 de noviembre",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Cuadrícula de 2 columnas con botones base accesibles
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SeniorTileButton(
                        text = "Llamar",
                        icon = Icons.Default.Call,
                        containerColor = SeniorPalette.CallGreen,
                        onClick = { showConfirmSample = true },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                    SeniorTileButton(
                        text = "WhatsApp",
                        icon = Icons.AutoMirrored.Filled.Message,
                        containerColor = SeniorPalette.MessagesBlue,
                        onClick = {},
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SeniorTileButton(
                        text = "Cámara",
                        icon = Icons.Default.CameraAlt,
                        containerColor = SeniorPalette.CameraPurple,
                        onClick = {},
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                    SeniorTileButton(
                        text = "Fotos",
                        icon = Icons.Default.PhotoLibrary,
                        containerColor = SeniorPalette.PhotosBrown,
                        onClick = {},
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SeniorTileButton(
                        text = "Instagram",
                        icon = Icons.Default.PhotoCamera,
                        containerColor = SeniorPalette.InstagramMagenta,
                        contentColor = Color.White,
                        onClick = {},
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                    SeniorTileButton(
                        text = "Mis Apps",
                        icon = Icons.Default.Apps,
                        containerColor = SeniorPalette.AppsTeal,
                        onClick = {},
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Barra inferior: 64% Emergencia, 36% Ayuda
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SeniorWideButton(
                    text = "EMERGENCIA",
                    icon = Icons.Default.Warning,
                    containerColor = SeniorPalette.EmergencyRed,
                    contentColor = Color.White,
                    onClick = {},
                    modifier = Modifier.weight(0.64f),
                    minHeight = 76.dp
                )
                SeniorWideButton(
                    text = "Ayuda",
                    icon = Icons.AutoMirrored.Filled.Help,
                    containerColor = SeniorPalette.HelpBlue,
                    contentColor = Color.White,
                    onClick = {},
                    modifier = Modifier.weight(0.36f),
                    minHeight = 76.dp
                )
            }
        }

        if (showConfirmSample) {
            SeniorConfirmDialog(
                title = "¿Quieres llamar a Ana?",
                message = "Se realizará una llamada telefónica.",
                confirmText = "Sí, llamar",
                confirmIcon = Icons.Default.Call,
                onConfirm = { showConfirmSample = false },
                onDismiss = { showConfirmSample = false }
            )
        }
    }
}
