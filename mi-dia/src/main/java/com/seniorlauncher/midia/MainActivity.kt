package com.seniorlauncher.midia

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seniorlauncher.midia.domain.MedicationEngine
import com.seniorlauncher.midia.ui.MiDiaViewModel
import com.seniorlauncher.midia.ui.components.MiDiaTopBackBar
import com.seniorlauncher.midia.ui.screens.CaregiverPinScreen
import com.seniorlauncher.midia.ui.screens.CaregiverSettingsScreen
import com.seniorlauncher.midia.ui.screens.HoyScreen
import com.seniorlauncher.midia.ui.screens.JuegoMentalScreen
import com.seniorlauncher.midia.ui.screens.NoticiasScreen
import com.seniorlauncher.midia.ui.screens.PhotoFrameScreen
import com.seniorlauncher.midia.ui.screens.RadioScreen
import com.seniorlauncher.midia.ui.screens.RecuerdosScreen
import com.seniorlauncher.midia.ui.theme.MiDiaTheme

private enum class MiDiaTab(val label: String, val icon: ImageVector) {
    HOY("Hoy", Icons.Default.WbSunny),
    RECUERDOS("Fotos", Icons.Default.PhotoLibrary),
    JUEGO("Juego", Icons.Default.Psychology),
    NOTICIAS("Noticias", Icons.Default.Newspaper),
    RADIO("Radio", Icons.Default.Radio)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MiDiaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MiDiaRoot(
                viewModel = viewModel,
                onExitToLauncher = {
                    val launcherIntent = packageManager.getLaunchIntentForPackage("com.seniorlauncher")
                    if (launcherIntent != null) {
                        launcherIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { startActivity(launcherIntent) }
                    } else {
                        finish()
                    }
                }
            )
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            viewModel.stopRadio()
            (application as? MiDiaApp)?.speechNarrator?.stop()
        }
        super.onDestroy()
    }
}

@Composable
private fun MiDiaRoot(
    viewModel: MiDiaViewModel,
    onExitToLauncher: () -> Unit
) {
    val context = LocalContext.current
    val config by viewModel.config.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val lastNote by viewModel.lastNote.collectAsStateWithLifecycle()
    val brainDoneEpochDays by viewModel.brainDoneEpochDays.collectAsStateWithLifecycle()
    val medicationHistory by viewModel.medicationHistory.collectAsStateWithLifecycle()
    val currentDate by viewModel.currentDate.collectAsStateWithLifecycle()
    val isBrainDoneToday = brainDoneEpochDays.contains(currentDate.toEpochDay())

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDateIfChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(context) {
        val dateFilter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        val dateReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                viewModel.refreshDateIfChanged()
            }
        }
        context.registerReceiver(dateReceiver, dateFilter)
        onDispose {
            runCatching { context.unregisterReceiver(dateReceiver) }
        }
    }
    val todayMedications = MedicationEngine.getTodayMedications(
        medications = config.medications,
        history = medicationHistory
    )
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isRadioPlaying by viewModel.isRadioPlaying.collectAsStateWithLifecycle()
    val isRadioBuffering by viewModel.isRadioBuffering.collectAsStateWithLifecycle()
    val currentStation by viewModel.currentStation.collectAsStateWithLifecycle()
    val radioError by viewModel.radioError.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MiDiaTab.HOY) }
    var showPinPrompt by rememberSaveable { mutableStateOf(false) }
    var showCaregiverSettings by rememberSaveable { mutableStateOf(false) }
    var showPhotoFrame by rememberSaveable { mutableStateOf(false) }
    var wasCharging by rememberSaveable { mutableStateOf<Boolean?>(null) }

    val requestOpenCaregiverSettings = {
        showPinPrompt = true
    }

    // Detectar cuando se enchufa el cargador para activar automáticamente el Modo Marco de Fotos
    DisposableEffect(config.autoPhotoFrameOnCharge) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
                val isChargingNow = plugged != 0
                val prev = wasCharging
                wasCharging = isChargingNow
                if (config.autoPhotoFrameOnCharge && prev == false && isChargingNow && !showCaregiverSettings && !showPinPrompt) {
                    showPhotoFrame = true
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = context.registerReceiver(receiver, filter)
        if (wasCharging == null && sticky != null) {
            val plugged = sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            wasCharging = plugged != 0
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    MiDiaTheme(darkTheme = config.darkTheme) {
        when {
            showPhotoFrame -> {
                PhotoFrameScreen(
                    memories = uiState.memories,
                    config = config,
                    period = uiState.period,
                    weather = uiState.weather,
                    grandchildStatus = uiState.grandchildStatus,
                    onExit = { showPhotoFrame = false }
                )
            }
            showPinPrompt -> {
                Scaffold { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        CaregiverPinScreen(
                            expectedPin = config.caregiverPin,
                            onUnlocked = {
                                showPinPrompt = false
                                showCaregiverSettings = true
                            },
                            onCancel = { showPinPrompt = false }
                        )
                    }
                }
            }
            showCaregiverSettings -> {
                Scaffold { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        CaregiverSettingsScreen(
                            initialConfig = config,
                            configStore = viewModel.configStore,
                            medicationHistory = medicationHistory,
                            onSendMedHistoryTelegram = { cfg -> viewModel.sendMedicationHistoryToTelegram(cfg) },
                            onClearMedHistory = { viewModel.clearMedicationHistory() },
                            onSave = { viewModel.saveConfig(it) },
                            onBack = { showCaregiverSettings = false }
                        )
                    }
                }
            }
            else -> {
                Scaffold(
                    bottomBar = {
                        // Sin altura fija rígida para que respete los insets de la barra de navegación
                        // del sistema y nunca se recorten los iconos ni las etiquetas.
                        NavigationBar {
                            MiDiaTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        // Flecha grande fija de Volver estilo Inicio Fácil
                        val backLabel = if (currentTab == MiDiaTab.HOY) {
                            "Volver a Inicio Fácil"
                        } else {
                            "Atrás / Hoy"
                        }
                        MiDiaTopBackBar(
                            label = backLabel,
                            onBackClick = {
                                if (currentTab == MiDiaTab.HOY) {
                                    onExitToLauncher()
                                } else {
                                    currentTab = MiDiaTab.HOY
                                }
                            }
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        ) {
                            when (currentTab) {
                                MiDiaTab.HOY -> HoyScreen(
                                    uiState = uiState,
                                    config = config,
                                    lastNote = lastNote,
                                    todayMedications = todayMedications,
                                    isSpeaking = isSpeaking,
                                    isBrainDoneToday = isBrainDoneToday,
                                    onSpeakDay = { viewModel.speakFullDay() },
                                    onSpeakText = { viewModel.speakText(it) },
                                    onAcknowledgeNote = { viewModel.acknowledgeNote() },
                                    onClearNote = { viewModel.clearCaregiverNote() },
                                    onMarkMedicationTaken = { viewModel.markMedicationTaken(it) },
                                    onUndoMedicationTaken = { viewModel.undoMedicationTaken(it) },
                                    onRevealProverb = { viewModel.revealProverb() },
                                    onOpenBrainGame = { currentTab = MiDiaTab.JUEGO },
                                    onOpenMemories = { currentTab = MiDiaTab.RECUERDOS },
                                    onOpenPhotoFrame = { showPhotoFrame = true },
                                    onOpenCaregiverSettings = requestOpenCaregiverSettings,
                                    onRefresh = { viewModel.refreshAll() }
                                )
                                MiDiaTab.RECUERDOS -> RecuerdosScreen(
                                    memories = uiState.memories,
                                    favoriteIds = favoriteIds,
                                    config = config,
                                    errorMessage = uiState.memoriesError,
                                    onToggleFavorite = { viewModel.toggleMemoryFavorite(it) },
                                    onOpenPhotoFrame = { showPhotoFrame = true },
                                    onOpenSettings = requestOpenCaregiverSettings
                                )
                                MiDiaTab.JUEGO -> JuegoMentalScreen(
                                    seniorName = config.seniorName,
                                    brainDoneEpochDays = brainDoneEpochDays,
                                    personalQuestions = config.personalQuestions,
                                    birthdays = config.birthdays,
                                    onSpeakText = { viewModel.speakText(it) },
                                    onCompletedDailySession = { viewModel.markBrainExerciseCompletedToday() },
                                    onBackToToday = { currentTab = MiDiaTab.HOY }
                                )
                                MiDiaTab.NOTICIAS -> NoticiasScreen(
                                    headlines = uiState.headlines,
                                    isLoading = uiState.newsLoading,
                                    isSpeaking = isSpeaking,
                                    onSpeakText = { viewModel.speakText(it) },
                                    onStopSpeaking = { viewModel.stopSpeaking() },
                                    onRefresh = { viewModel.refreshAll() }
                                )
                                MiDiaTab.RADIO -> RadioScreen(
                                    stations = config.radioStations,
                                    currentStation = currentStation,
                                    isPlaying = isRadioPlaying,
                                    isBuffering = isRadioBuffering,
                                    errorMessage = radioError,
                                    onToggleStation = { viewModel.toggleRadioStation(it) },
                                    onStopRadio = { viewModel.stopRadio() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
