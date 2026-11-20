package com.seniorlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seniorlauncher.ui.apps.AllowedAppsScreen
import com.seniorlauncher.ui.apps.AllowedAppsViewModel
import com.seniorlauncher.ui.caregiver.CaregiverDashboardScreen
import com.seniorlauncher.ui.caregiver.CaregiverViewModel
import com.seniorlauncher.ui.caregiver.EditContactsScreen
import com.seniorlauncher.ui.caregiver.SelectAppsScreen
import com.seniorlauncher.ui.caregiver.SettingsScreen
import com.seniorlauncher.ui.contacts.ContactsScreen
import com.seniorlauncher.ui.contacts.ContactsViewModel
import com.seniorlauncher.ui.help.HelpScreen
import com.seniorlauncher.ui.home.HomeScreen
import com.seniorlauncher.ui.home.HomeViewModel
import com.seniorlauncher.ui.onboarding.OnboardingScreen
import com.seniorlauncher.ui.sos.SosCountdownScreen
import com.seniorlauncher.ui.sos.SosViewModel
import com.seniorlauncher.ui.theme.SeniorLauncherTheme

private enum class LauncherRoute {
    HOME,
    CONTACTS,
    ALLOWED_APPS,
    SOS,
    HELP,
    CAREGIVER_DASHBOARD,
    CAREGIVER_CONTACTS,
    CAREGIVER_APPS,
    CAREGIVER_SETTINGS,
    ONBOARDING_CONTACTS,
    ONBOARDING_APPS
}

/**
 * Actividad principal de Inicio Fácil (declarada como HOME / LAUNCHER en el Manifest).
 * Orquesta la navegación entre la pantalla principal, pantallas del usuario senior,
 * el Modo Cuidador y el asistente de primera ejecución.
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
                if (!config.onboardingCompleted &&
                    currentRoute != LauncherRoute.ONBOARDING_CONTACTS &&
                    currentRoute != LauncherRoute.ONBOARDING_APPS
                ) {
                    OnboardingScreen(
                        onOpenContactsSetup = { currentRoute = LauncherRoute.ONBOARDING_CONTACTS },
                        onOpenAppsSetup = { currentRoute = LauncherRoute.ONBOARDING_APPS },
                        onCompleted = { currentRoute = LauncherRoute.HOME }
                    )
                } else {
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

                        LauncherRoute.CONTACTS -> {
                            val contactsViewModel: ContactsViewModel = viewModel()
                            ContactsScreen(
                                viewModel = contactsViewModel,
                                onBack = { currentRoute = LauncherRoute.HOME }
                            )
                        }

                        LauncherRoute.ALLOWED_APPS -> {
                            val appsViewModel: AllowedAppsViewModel = viewModel()
                            AllowedAppsScreen(
                                viewModel = appsViewModel,
                                onBack = { currentRoute = LauncherRoute.HOME }
                            )
                        }

                        LauncherRoute.SOS -> {
                            val sosViewModel: SosViewModel = viewModel()
                            SosCountdownScreen(
                                viewModel = sosViewModel,
                                onCancelAndExit = { currentRoute = LauncherRoute.HOME }
                            )
                        }

                        LauncherRoute.HELP -> {
                            HelpScreen(
                                onBack = { currentRoute = LauncherRoute.HOME },
                                onOpenCaregiverMode = { currentRoute = LauncherRoute.CAREGIVER_DASHBOARD }
                            )
                        }

                        LauncherRoute.CAREGIVER_DASHBOARD -> {
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            CaregiverDashboardScreen(
                                onBack = { currentRoute = LauncherRoute.HOME },
                                onEditContacts = { currentRoute = LauncherRoute.CAREGIVER_CONTACTS },
                                onSelectApps = { currentRoute = LauncherRoute.CAREGIVER_APPS },
                                onOpenSettings = { currentRoute = LauncherRoute.CAREGIVER_SETTINGS },
                                onRestartOnboarding = {
                                    caregiverViewModel.resetOnboarding()
                                    currentRoute = LauncherRoute.HOME
                                }
                            )
                        }

                        LauncherRoute.CAREGIVER_CONTACTS -> {
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            EditContactsScreen(
                                viewModel = caregiverViewModel,
                                onBack = { currentRoute = LauncherRoute.CAREGIVER_DASHBOARD }
                            )
                        }

                        LauncherRoute.CAREGIVER_APPS -> {
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            SelectAppsScreen(
                                viewModel = caregiverViewModel,
                                onBack = { currentRoute = LauncherRoute.CAREGIVER_DASHBOARD }
                            )
                        }

                        LauncherRoute.CAREGIVER_SETTINGS -> {
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            SettingsScreen(
                                viewModel = caregiverViewModel,
                                onBack = { currentRoute = LauncherRoute.CAREGIVER_DASHBOARD }
                            )
                        }

                        LauncherRoute.ONBOARDING_CONTACTS -> {
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            EditContactsScreen(
                                viewModel = caregiverViewModel,
                                onBack = { currentRoute = LauncherRoute.HOME }
                            )
                        }

                        LauncherRoute.ONBOARDING_APPS -> {
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            SelectAppsScreen(
                                viewModel = caregiverViewModel,
                                onBack = { currentRoute = LauncherRoute.HOME }
                            )
                        }
                    }
                }
            }
        }
    }
}
