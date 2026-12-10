package com.seniorlauncher

import android.os.Bundle
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seniorlauncher.ui.alarm.AlarmScreen
import com.seniorlauncher.ui.calendar.CalendarEventsScreen
import com.seniorlauncher.ui.apps.AllowedAppsScreen
import com.seniorlauncher.ui.apps.AllowedAppsViewModel
import com.seniorlauncher.ui.caregiver.CaregiverDashboardScreen
import com.seniorlauncher.ui.caregiver.CaregiverPermissionsScreen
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

enum class LauncherRoute {
    HOME,
    ALARM,
    CALENDAR_EVENTS,
    CONTACTS,
    ALLOWED_APPS,
    WHATSAPP_SIMPLE,
    SOS,
    HELP,
    CAREGIVER_DASHBOARD,
    CAREGIVER_CONTACTS,
    CAREGIVER_APPS,
    CAREGIVER_SETTINGS,
    CAREGIVER_PERMISSIONS,
    CAREGIVER_SYSTEM_NOTIFS,
    ONBOARDING_PERMISSIONS,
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
            val configState by homeViewModel.config.collectAsStateWithLifecycle()
            val currentRouteState by homeViewModel.currentRoute.collectAsStateWithLifecycle()

            var currentRoute by rememberSaveable { mutableStateOf(LauncherRoute.HOME) }

            // Sincronizar navegación disparada desde ViewModel
            LaunchedEffect(currentRouteState) {
                if (currentRoute != currentRouteState) {
                    currentRoute = currentRouteState
                }
            }

            // Sincronizar cambios de vuelta al ViewModel
            fun navigateToRoute(route: LauncherRoute) {
                currentRoute = route
                homeViewModel.navigateTo(route)
            }

            // Esperamos a que DataStore emita la configuración real antes de decidir si mostrar el asistente
            val config = configState
            if (config == null) {
                Surface(modifier = Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize()) }
                return@setContent
            }
            val onboardingStep = config.onboardingStep

            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            val syncScope = androidx.compose.runtime.rememberCoroutineScope()
            DisposableEffect(lifecycleOwner, config.portalBaseUrl, config.portalApiKey, config.portalDeviceId) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME &&
                        config.portalBaseUrl.startsWith("https://") &&
                        config.portalApiKey.isNotBlank()
                    ) {
                        syncScope.launch {
                            val ds = com.seniorlauncher.data.local.LauncherDataStore(applicationContext)
                            val env = com.seniorlauncher.domain.RemotePortalClient.fetchRemoteAppConfigIfNewer(
                                baseUrl = config.portalBaseUrl,
                                apiKey = config.portalApiKey,
                                localRevision = config.portalConfigRevision,
                                deviceId = config.portalDeviceId
                            )
                            if (env != null) {
                                ds.applyRemoteConfig(env.configJson, env.revision)
                            }
                            com.seniorlauncher.domain.RemotePortalClient.sendDeviceHeartbeat(
                                context = applicationContext,
                                baseUrl = config.portalBaseUrl,
                                apiKey = config.portalApiKey,
                                deviceId = config.portalDeviceId
                            )
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            SeniorLauncherTheme(darkTheme = config.darkTheme) {
                if (!config.onboardingCompleted &&
                    currentRoute != LauncherRoute.ONBOARDING_CONTACTS &&
                    currentRoute != LauncherRoute.ONBOARDING_APPS &&
                    currentRoute != LauncherRoute.ONBOARDING_PERMISSIONS
                ) {
                    OnboardingScreen(
                        onOpenPermissionsSetup = {
                            homeViewModel.setOnboardingStep(3)
                            homeViewModel.navigateTo(LauncherRoute.ONBOARDING_PERMISSIONS)
                        },
                        onOpenContactsSetup = {
                            homeViewModel.setOnboardingStep(4)
                            homeViewModel.navigateTo(LauncherRoute.ONBOARDING_CONTACTS)
                        },
                        onOpenAppsSetup = {
                            homeViewModel.setOnboardingStep(4)
                            homeViewModel.navigateTo(LauncherRoute.ONBOARDING_APPS)
                        },
                        onCompleted = {
                            homeViewModel.setOnboardingStep(1)
                            homeViewModel.navigateTo(LauncherRoute.HOME)
                        },
                        currentStep = onboardingStep,
                        onStepChange = { homeViewModel.setOnboardingStep(it) }
                    )
                } else {
                    when (currentRoute) {
                        LauncherRoute.HOME -> {
                            HomeScreen(
                                viewModel = homeViewModel,
                                onOpenContacts = { navigateToRoute(LauncherRoute.CONTACTS) },
                                onOpenAllowedApps = { navigateToRoute(LauncherRoute.ALLOWED_APPS) },
                                onOpenSos = { navigateToRoute(LauncherRoute.SOS) },
                                onOpenHelp = { navigateToRoute(LauncherRoute.HELP) },
                                onOpenAlarm = { navigateToRoute(LauncherRoute.ALARM) },
                                onOpenCalendar = { navigateToRoute(LauncherRoute.CALENDAR_EVENTS) },
                                onOpenWhatsApp = {
                                    val isListenerActive = com.seniorlauncher.domain.SeniorNotificationListener.isNotificationAccessEnabled(this@MainActivity)
                                    val isSimpleEnabled = config.simpleWhatsAppEnabled
                                    if (isListenerActive && isSimpleEnabled) {
                                        navigateToRoute(LauncherRoute.WHATSAPP_SIMPLE)
                                    } else {
                                        homeViewModel.openMessages()
                                    }
                                }
                            )
                        }

                        LauncherRoute.ALARM -> {
                            BackHandler { navigateToRoute(LauncherRoute.HOME) }
                            AlarmScreen(
                                onBack = { navigateToRoute(LauncherRoute.HOME) }
                            )
                        }

                        LauncherRoute.CALENDAR_EVENTS -> {
                            BackHandler { navigateToRoute(LauncherRoute.HOME) }
                            CalendarEventsScreen(
                                onBack = { navigateToRoute(LauncherRoute.HOME) }
                            )
                        }

                        LauncherRoute.CONTACTS -> {
                            BackHandler { navigateToRoute(LauncherRoute.HOME) }
                            val contactsViewModel: ContactsViewModel = viewModel()
                            ContactsScreen(
                                viewModel = contactsViewModel,
                                onBack = { navigateToRoute(LauncherRoute.HOME) }
                            )
                        }

                        LauncherRoute.ALLOWED_APPS -> {
                            BackHandler { navigateToRoute(LauncherRoute.HOME) }
                            val appsViewModel: AllowedAppsViewModel = viewModel()
                            AllowedAppsScreen(
                                viewModel = appsViewModel,
                                onBack = { navigateToRoute(LauncherRoute.HOME) }
                            )
                        }

                        LauncherRoute.WHATSAPP_SIMPLE -> {
                            val app = application as SeniorLauncherApp
                            val ttsHelper = remember { com.seniorlauncher.domain.SeniorTtsHelper(app) }
                            val speechHelper = remember { com.seniorlauncher.domain.SpeechRecognitionHelper(app) }
                            DisposableEffect(Unit) {
                                onDispose {
                                    ttsHelper.shutdown()
                                }
                            }
                            if (config.useHomelabWhatsAppBridge && config.portalBaseUrl.isNotBlank()) {
                                com.seniorlauncher.ui.whatsapp.HomelabWhatsAppScreen(
                                    portalBaseUrl = config.portalBaseUrl,
                                    portalApiKey = config.portalApiKey,
                                    ttsHelper = ttsHelper,
                                    onBack = { navigateToRoute(LauncherRoute.HOME) }
                                )
                            } else {
                                val whatsAppViewModel: com.seniorlauncher.ui.whatsapp.WhatsAppViewModel = viewModel(
                                    factory = com.seniorlauncher.ui.whatsapp.WhatsAppViewModel.Factory(
                                        app.whatsAppRepository,
                                        app.contactRepository,
                                        app.dataStore,
                                        ttsHelper,
                                        speechHelper
                                    )
                                )
                                com.seniorlauncher.ui.whatsapp.WhatsAppSimpleScreen(
                                    viewModel = whatsAppViewModel,
                                    onBack = { navigateToRoute(LauncherRoute.HOME) }
                                )
                            }
                        }

                        LauncherRoute.SOS -> {
                            val sosViewModel: SosViewModel = viewModel()
                            SosCountdownScreen(
                                viewModel = sosViewModel,
                                onCancelAndExit = { navigateToRoute(LauncherRoute.HOME) }
                            )
                        }

                        LauncherRoute.HELP -> {
                            BackHandler { navigateToRoute(LauncherRoute.HOME) }
                            HelpScreen(
                                visibleButtons = config.visibleButtons,
                                onBack = { navigateToRoute(LauncherRoute.HOME) },
                                onOpenCaregiverMode = { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                            )
                        }

                        LauncherRoute.CAREGIVER_DASHBOARD -> {
                            BackHandler { navigateToRoute(LauncherRoute.HOME) }
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            com.seniorlauncher.ui.theme.CaregiverTheme(darkTheme = config.darkTheme) {
                                CaregiverDashboardScreen(
                                    viewModel = caregiverViewModel,
                                    onBack = { navigateToRoute(LauncherRoute.HOME) },
                                    onEditContacts = { navigateToRoute(LauncherRoute.CAREGIVER_CONTACTS) },
                                    onSelectApps = { navigateToRoute(LauncherRoute.CAREGIVER_APPS) },
                                    onOpenSettings = { navigateToRoute(LauncherRoute.CAREGIVER_SETTINGS) },
                                    onOpenPermissions = { navigateToRoute(LauncherRoute.CAREGIVER_PERMISSIONS) },
                                    onOpenSystemNotifications = { navigateToRoute(LauncherRoute.CAREGIVER_SYSTEM_NOTIFS) },
                                    onRestartOnboarding = {
                                        homeViewModel.setOnboardingStep(1)
                                        caregiverViewModel.resetOnboarding()
                                        navigateToRoute(LauncherRoute.HOME)
                                    }
                                )
                            }
                        }

                        LauncherRoute.CAREGIVER_PERMISSIONS -> {
                            BackHandler { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                            com.seniorlauncher.ui.theme.CaregiverTheme(darkTheme = config.darkTheme) {
                                CaregiverPermissionsScreen(
                                    onBack = { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                                )
                            }
                        }

                        LauncherRoute.CAREGIVER_SYSTEM_NOTIFS -> {
                            BackHandler { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                            com.seniorlauncher.ui.theme.CaregiverTheme(darkTheme = config.darkTheme) {
                                com.seniorlauncher.ui.caregiver.CaregiverSystemNotificationsScreen(
                                    onNavigateBack = { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                                )
                            }
                        }

                        LauncherRoute.ONBOARDING_PERMISSIONS -> {
                            val returnToStep3 = {
                                homeViewModel.setOnboardingStep(3)
                                navigateToRoute(LauncherRoute.HOME)
                            }
                            BackHandler(onBack = returnToStep3)
                            CaregiverPermissionsScreen(
                                onBack = returnToStep3
                            )
                        }

                        LauncherRoute.CAREGIVER_CONTACTS -> {
                            BackHandler { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            com.seniorlauncher.ui.theme.CaregiverTheme(darkTheme = config.darkTheme) {
                                EditContactsScreen(
                                    viewModel = caregiverViewModel,
                                    onBack = { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                                )
                            }
                        }

                        LauncherRoute.CAREGIVER_APPS -> {
                            BackHandler { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            com.seniorlauncher.ui.theme.CaregiverTheme(darkTheme = config.darkTheme) {
                                SelectAppsScreen(
                                    viewModel = caregiverViewModel,
                                    onBack = { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                                )
                            }
                        }

                        LauncherRoute.CAREGIVER_SETTINGS -> {
                            BackHandler { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            com.seniorlauncher.ui.theme.CaregiverTheme(darkTheme = config.darkTheme) {
                                SettingsScreen(
                                    viewModel = caregiverViewModel,
                                    onBack = { navigateToRoute(LauncherRoute.CAREGIVER_DASHBOARD) }
                                )
                            }
                        }

                        LauncherRoute.ONBOARDING_CONTACTS -> {
                            val returnToStep4 = {
                                homeViewModel.setOnboardingStep(4)
                                navigateToRoute(LauncherRoute.HOME)
                            }
                            BackHandler(onBack = returnToStep4)
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            EditContactsScreen(
                                viewModel = caregiverViewModel,
                                onBack = returnToStep4
                            )
                        }

                        LauncherRoute.ONBOARDING_APPS -> {
                            val returnToStep4 = {
                                homeViewModel.setOnboardingStep(4)
                                navigateToRoute(LauncherRoute.HOME)
                            }
                            BackHandler(onBack = returnToStep4)
                            val caregiverViewModel: CaregiverViewModel = viewModel()
                            SelectAppsScreen(
                                viewModel = caregiverViewModel,
                                onBack = returnToStep4
                            )
                        }
                    }
                }
            }
        }
    }
}
