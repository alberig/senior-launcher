package com.seniorlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seniorlauncher.ui.apps.AllowedAppsScreen
import com.seniorlauncher.ui.apps.AllowedAppsViewModel
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.contacts.ContactsScreen
import com.seniorlauncher.ui.contacts.ContactsViewModel
import com.seniorlauncher.ui.home.HomeScreen
import com.seniorlauncher.ui.home.HomeViewModel
import com.seniorlauncher.ui.theme.SeniorLauncherTheme

private enum class LauncherRoute {
    HOME,
    CONTACTS,
    ALLOWED_APPS,
    SOS,
    HELP
}

/**
 * Actividad principal de Inicio Fácil (declarada como HOME / LAUNCHER en el Manifest).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val homeViewModel: HomeViewModel = viewModel()
            val config by homeViewModel.config.collectAsStateWithLifecycle()
            var currentRoute by remember { mutableStateOf(LauncherRoute.HOME) }

            SeniorLauncherTheme(darkTheme = config.darkTheme) {
                when (currentRoute) {
                    LauncherRoute.HOME -> {
                        HomeScreen(
                            viewModel = homeViewModel,
                            onOpenContacts = { currentRoute = LauncherRoute.CONTACTS },
                            onOpenAllowedApps = { currentRoute = LauncherRoute.ALLOWED_APPS },
                            onOpenSos = { currentRoute = LauncherRoute.SOS },
                            onOpenHelp = { currentRoute = LauncherRoute.HELP }
                        )
                    }
                    LauncherRoute.ALLOWED_APPS -> {
                        val appsViewModel: AllowedAppsViewModel = viewModel()
                        AllowedAppsScreen(
                            viewModel = appsViewModel,
                            onBack = { currentRoute = LauncherRoute.HOME }
                        )
                    }
                    LauncherRoute.CONTACTS -> {
                        val contactsViewModel: ContactsViewModel = viewModel()
                        ContactsScreen(
                            viewModel = contactsViewModel,
                            onBack = { currentRoute = LauncherRoute.HOME }
                        )
                    }
                    LauncherRoute.SOS -> {
                        PlaceholderSubScreen(
                            title = "Emergencia SOS",
                            description = "Disponible en la Fase 5: cuenta atrás de 5 segundos cancelable.",
                            onBack = { currentRoute = LauncherRoute.HOME }
                        )
                    }
                    LauncherRoute.HELP -> {
                        PlaceholderSubScreen(
                            title = "¿Necesitas ayuda?",
                            description = "Disponible en la Fase 6: instrucciones claras y acceso al Modo Cuidador.",
                            onBack = { currentRoute = LauncherRoute.HOME }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceholderSubScreen(
    title: String,
    description: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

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
            TopBackBar(onBackClick = onBack)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }
    }
}
