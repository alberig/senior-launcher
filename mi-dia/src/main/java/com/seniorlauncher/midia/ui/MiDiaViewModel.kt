package com.seniorlauncher.midia.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.midia.MiDiaApp
import com.seniorlauncher.midia.data.model.CaregiverNote
import com.seniorlauncher.midia.data.model.DailyProverb
import com.seniorlauncher.midia.data.model.GrandchildStatus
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

    val isSpeaking: StateFlow<Boolean> = speechNarrator.isSpeaking
    val isRadioPlaying: StateFlow<Boolean> = radioPlayer.isPlaying
    val isRadioBuffering: StateFlow<Boolean> = radioPlayer.isBuffering
    val currentStation: StateFlow<RadioStation?> = radioPlayer.currentStation
    val radioError: StateFlow<String?> = radioPlayer.errorMessage

    private val _uiState = MutableStateFlow(MiDiaUiState())
    val uiState: StateFlow<MiDiaUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            configStore.configFlow.collect { cfg ->
                refreshLocalSections(cfg)
                refreshAllRemote(cfg)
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
        _uiState.value = _uiState.value.copy(isLoading = true, newsLoading = true)
        viewModelScope.launch {
            val memoriesDeferred = async { ImmichRepository.fetchDailyMemories(cfg) }
            val grandchildDeferred = async { GrandchildCalendarService.loadGrandchildStatus(app, cfg) }
            val weatherDeferred = async { WeatherService.fetchWeather(cfg.cityName, cfg.latitude, cfg.longitude) }
            val newsDeferred = async { NewsRssService.fetchHeadlines(cfg.newsRssUrl, cfg.maxHeadlines) }
            val noteDeferred = async { TelegramNoteService.fetchLatestCaregiverNote(cfg, configStore) }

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
        val script = speechNarrator.buildFullDayBriefing(
            period = state.period,
            weather = state.weather,
            grandchild = state.grandchildStatus,
            note = lastNote.value,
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
                val locationPart = if (memory.locationLabel.isNotBlank()) " (${memory.locationLabel})" else ""
                TelegramNoteService.sendCaregiverMessage(
                    cfg,
                    "❤️ A $name le ha encantado un recuerdo del ${memory.dateLabel}$locationPart en Mi Día."
                )
            }
        }
    }

    fun acknowledgeNote() {
        viewModelScope.launch {
            val note = lastNote.value ?: return@launch
            configStore.acknowledgeCaregiverNote()
            val cfg = configStore.getConfig()
            val name = cfg.seniorName.ifBlank { "Tu madre" }
            TelegramNoteService.sendCaregiverMessage(
                cfg,
                "👍 $name ha leído tu nota en Mi Día: \"${note.text}\""
            )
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
}
