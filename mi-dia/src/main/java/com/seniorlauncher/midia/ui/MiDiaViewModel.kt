package com.seniorlauncher.midia.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.midia.MiDiaApp
import com.seniorlauncher.midia.data.model.CaregiverNote
import com.seniorlauncher.midia.data.model.DailyProverb
import com.seniorlauncher.midia.data.model.GrandchildStatus
import com.seniorlauncher.midia.data.model.MedicationIntakeRecord
import com.seniorlauncher.midia.data.model.MedicationItem
import com.seniorlauncher.midia.data.model.MemoryItem
import com.seniorlauncher.midia.data.model.MiDiaConfig
import com.seniorlauncher.midia.data.model.NewsHeadline
import com.seniorlauncher.midia.data.model.PeriodContext
import com.seniorlauncher.midia.data.model.RadioStation
import com.seniorlauncher.midia.data.model.UpcomingBirthday
import com.seniorlauncher.midia.data.model.WeatherSummary
import com.seniorlauncher.midia.domain.DailyProverbProvider
import com.seniorlauncher.midia.domain.GrandchildCalendarService
import com.seniorlauncher.midia.domain.ImmichRepository
import com.seniorlauncher.midia.domain.MedicationEngine
import com.seniorlauncher.midia.domain.MiDiaRemoteConfigClient
import com.seniorlauncher.midia.domain.MiDiaUpdateManager
import com.seniorlauncher.midia.domain.NewsRssService
import com.seniorlauncher.midia.domain.SeasonAndPeriodEngine
import com.seniorlauncher.midia.domain.TelegramNoteService
import com.seniorlauncher.midia.domain.WeatherService
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal fun hasCalendarDayChanged(previous: java.time.LocalDate, current: java.time.LocalDate): Boolean {
    return previous != current
}

data class MiDiaUiState(
    val isLoading: Boolean = true,
    val period: PeriodContext = SeasonAndPeriodEngine.buildPeriodContext("Isabel"),
    val upcomingBirthdays: List<UpcomingBirthday> = emptyList(),
    val proverb: DailyProverb = DailyProverbProvider.getTodayProverb(),
    val proverbRevealed: Boolean = false,
    val memories: List<MemoryItem> = emptyList(),
    val totalMemoriesPool: Int = 0,
    val memoriesError: String? = null,
    val grandchildStatus: GrandchildStatus? = null,
    val weather: WeatherSummary? = null,
    val headlines: List<NewsHeadline> = emptyList(),
    val newsLoading: Boolean = false
)

class MiDiaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MiDiaApp
    val configStore = app.configStore
    val speechNarrator = app.speechNarrator
    val radioPlayer = app.radioPlayer

    val config: StateFlow<MiDiaConfig> = configStore.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MiDiaConfig()
    )

    val favoriteIds: StateFlow<Set<String>> = configStore.favoriteIdsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet()
    )

    val lastNote: StateFlow<CaregiverNote?> = configStore.lastNoteFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    val brainDoneEpochDays: StateFlow<Set<Long>> = configStore.brainDoneEpochDaysFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet()
    )

    val medicationHistory: StateFlow<List<MedicationIntakeRecord>> = configStore.medicationHistoryFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val isSpeaking: StateFlow<Boolean> = speechNarrator.isSpeaking
    val isRadioPlaying: StateFlow<Boolean> = radioPlayer.isPlaying
    val isRadioBuffering: StateFlow<Boolean> = radioPlayer.isBuffering
    val currentStation: StateFlow<RadioStation?> = radioPlayer.currentStation
    val radioError: StateFlow<String?> = radioPlayer.errorMessage

    private val _uiState = MutableStateFlow(MiDiaUiState())
    val uiState: StateFlow<MiDiaUiState> = _uiState.asStateFlow()

    private var otaCheckedThisSession = false

    init {
        viewModelScope.launch {
            configStore.configFlow.collect { cfg ->
                refreshLocalSections(cfg)
                refreshAllRemote(cfg)
                if (!otaCheckedThisSession) {
                    otaCheckedThisSession = true
                    checkAutoOtaInBackground(cfg)
                }
            }
        }
    }

    private fun checkAutoOtaInBackground(cfg: MiDiaConfig) {
        viewModelScope.launch {
            when (val res = MiDiaUpdateManager.checkForUpdate(app)) {
                is MiDiaUpdateManager.CheckResult.UpdateAvailable -> {
                    // Solo avisamos al cuidador por Telegram; nunca lanzamos popups espontáneos a la usuaria.
                    TelegramNoteService.sendCaregiverMessage(
                        cfg,
                        "⬆️ Nueva versión de Mi Día (${res.info.tagName}) disponible. Puedes instalarla desde Ajustes del Cuidador."
                    )
                }
                else -> Unit
            }
        }
    }

    private fun refreshLocalSections(cfg: MiDiaConfig) {
        val period = SeasonAndPeriodEngine.buildPeriodContext(cfg.seniorName)
        val birthdays = SeasonAndPeriodEngine.computeUpcomingBirthdays(cfg.birthdays)
        val proverb = DailyProverbProvider.getTodayProverb()
        _uiState.value = _uiState.value.copy(
            period = period,
            upcomingBirthdays = birthdays,
            proverb = proverb
        )
    }

    fun refreshAll() {
        viewModelScope.launch {
            val cfg = configStore.getConfig()
            refreshLocalSections(cfg)
            refreshAllRemote(cfg)
        }
    }

    private suspend fun refreshAllRemote(cfg: MiDiaConfig) {
        // Sincronización silenciosa con el Portal Remoto del Cuidador (si está configurado)
        val syncedCfg = MiDiaRemoteConfigClient.fetchRemoteConfigIfNewer(cfg)
        val effectiveCfg = if (syncedCfg != null) {
            configStore.saveConfig(syncedCfg)
            syncedCfg
        } else {
            cfg
        }
        val activeCfg = effectiveCfg
        _uiState.value = _uiState.value.copy(isLoading = true, newsLoading = true)
        viewModelScope.launch {
            val memoriesDeferred = async { ImmichRepository.fetchDailyMemories(activeCfg) }
            val grandchildDeferred = async { GrandchildCalendarService.loadGrandchildStatus(app, activeCfg) }
            val weatherDeferred = async { WeatherService.fetchWeather(activeCfg.cityName, activeCfg.latitude, activeCfg.longitude) }
            val newsDeferred = async { NewsRssService.fetchHeadlines(activeCfg.newsRssUrl, activeCfg.maxHeadlines) }
            val noteDeferred = async { TelegramNoteService.fetchLatestCaregiverNote(activeCfg, configStore) }

            val memRes = memoriesDeferred.await()
            val grandchild = grandchildDeferred.await()
            val weather = weatherDeferred.await()
            val headlines = newsDeferred.await()
            noteDeferred.await()

            _uiState.value = _uiState.value.copy(
                isLoading = false,
                newsLoading = false,
                memories = memRes.dailyMemories,
                totalMemoriesPool = memRes.totalPoolSize,
                memoriesError = memRes.errorMessage,
                grandchildStatus = grandchild,
                weather = weather,
                headlines = headlines
            )
        }
    }

    fun revealProverb() {
        _uiState.value = _uiState.value.copy(proverbRevealed = true)
    }

    fun speakFullDay() {
        if (speechNarrator.isSpeaking.value) {
            speechNarrator.stop()
            return
        }
        if (radioPlayer.isPlaying.value) {
            radioPlayer.stop()
        }
        val state = _uiState.value
        val pendingMeds = MedicationEngine.getTodayMedications(
            medications = config.value.medications,
            history = medicationHistory.value
        ).filterNot { it.isTaken }
        val script = speechNarrator.buildFullDayBriefing(
            period = state.period,
            weather = state.weather,
            grandchild = state.grandchildStatus,
            note = lastNote.value,
            pendingMedications = pendingMeds,
            birthdays = state.upcomingBirthdays,
            headlines = state.headlines,
            proverb = state.proverb
        )
        speechNarrator.speak(script)
    }

    fun speakText(text: String) {
        if (radioPlayer.isPlaying.value) {
            radioPlayer.stop()
        }
        speechNarrator.speak(text)
    }

    fun stopSpeaking() {
        speechNarrator.stop()
    }

    fun toggleMemoryFavorite(memory: MemoryItem) {
        viewModelScope.launch {
            val nowFav = configStore.toggleFavorite(memory.id)
            if (nowFav) {
                val cfg = configStore.getConfig()
                val name = cfg.seniorName.ifBlank { "Tu madre" }
                val detail = memory.caption.ifBlank { memory.dateLabel }
                TelegramNoteService.sendCaregiverMessage(
                    cfg,
                    "❤️ A $name le ha encantado un recuerdo en Mi Día: $detail"
                )
            }
        }
    }

    private val criticalActionGuard = ActionDebounceGuard(cooldownMs = 1500L)

    private val _currentDate = MutableStateFlow(java.time.LocalDate.now())
    val currentDate: StateFlow<java.time.LocalDate> = _currentDate.asStateFlow()

    fun refreshDateIfChanged() {
        val today = java.time.LocalDate.now()
        if (hasCalendarDayChanged(_currentDate.value, today)) {
            _currentDate.value = today
            viewModelScope.launch {
                val cfg = configStore.getConfig()
                refreshLocalSections(cfg)
                refreshAllRemote(cfg)
            }
        }
    }

    fun acknowledgeNote() {
        val note = lastNote.value ?: return
        if (note.acknowledged) return
        if (!criticalActionGuard.tryAcquire("ack_note_${note.updateId}")) return
        viewModelScope.launch {
            configStore.acknowledgeCaregiverNote()
            val cfg = configStore.getConfig()
            val name = cfg.seniorName.ifBlank { "Tu madre" }
            TelegramNoteService.sendCaregiverMessage(
                cfg,
                "👍 $name ha leído tu nota en Mi Día: \"${note.text}\""
            )
        }
    }

    fun clearCaregiverNote() {
        if (!criticalActionGuard.tryAcquire("clear_note")) return
        viewModelScope.launch {
            configStore.clearCaregiverNote()
        }
    }

    fun toggleRadioStation(station: RadioStation) {
        if (speechNarrator.isSpeaking.value) {
            speechNarrator.stop()
        }
        radioPlayer.toggleStation(station)
    }

    fun stopRadio() {
        radioPlayer.stop()
    }

    fun saveConfig(newConfig: MiDiaConfig) {
        viewModelScope.launch {
            configStore.saveConfig(newConfig)
        }
    }

    fun markBrainExerciseCompletedToday() {
        viewModelScope.launch {
            val todayEpoch = java.time.LocalDate.now().toEpochDay()
            val firstTimeToday = configStore.markBrainExerciseDone(todayEpoch)
            val cfg = configStore.getConfig()
            val name = cfg.seniorName.ifBlank { "Tu madre" }
            if (firstTimeToday) {
                TelegramNoteService.sendCaregiverMessage(
                    cfg,
                    "🧠 ¡$name ha completado su ejercicio mental diario en Mi Día!"
                )
            }
        }
    }

    fun markMedicationTaken(item: MedicationItem) {
        if (!criticalActionGuard.tryAcquire("med_${item.id}")) return
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            val todayEpoch = java.time.LocalDate.now().toEpochDay()
            val record = MedicationIntakeRecord(
                medicationId = item.id,
                medicationName = item.name,
                timeSlotLabel = item.timeSlot.label,
                epochDay = todayEpoch,
                takenAtMillis = nowMillis
            )
            configStore.recordMedicationTaken(record)
            val cfg = configStore.getConfig()
            val name = cfg.seniorName.ifBlank { "Tu madre" }
            val hourStr = MedicationEngine.formatTakenTime(nowMillis)
            TelegramNoteService.sendCaregiverMessage(
                cfg,
                "💊 $name ha marcado como tomada: ${item.name} (${item.timeSlot.label}) a las $hourStr."
            )
        }
    }

    fun undoMedicationTaken(item: MedicationItem) {
        viewModelScope.launch {
            val todayEpoch = java.time.LocalDate.now().toEpochDay()
            configStore.undoMedicationTaken(item.id, todayEpoch)
        }
    }

    fun clearMedicationHistory() {
        viewModelScope.launch {
            configStore.clearMedicationHistory()
        }
    }

    suspend fun sendMedicationHistoryToTelegram(cfg: MiDiaConfig): Boolean {
        val summary = MedicationEngine.buildHistoryTelegramSummary(
            seniorName = cfg.seniorName,
            history = medicationHistory.value
        )
        return TelegramNoteService.sendCaregiverMessage(cfg, summary)
    }
}
