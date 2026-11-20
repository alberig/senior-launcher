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
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seniorlauncher.domain.DefaultLauncherHelper
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette

/**
 * Panel principal del Modo Cuidador.
 * Permite al familiar gestionar contactos, aplicaciones permitidas, ajustes y launcher.
 */
@Composable
fun CaregiverDashboardScreen(
    onBack: () -> Unit,
    onEditContacts: () -> Unit,
    onSelectApps: () -> Unit,
    onOpenSettings: () -> Unit,
    onRestartOnboarding: () -> Unit
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current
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
                    text = "Ajustes (PIN, SOS, Tema)",
                    icon = Icons.Default.Settings,
                    containerColor = SeniorPalette.MessagesBlue,
                    contentColor = Color.White,
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 76.dp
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
        }
    }
}
