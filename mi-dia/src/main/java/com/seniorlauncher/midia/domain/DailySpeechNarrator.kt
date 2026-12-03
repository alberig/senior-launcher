package com.seniorlauncher.midia.domain

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.seniorlauncher.midia.data.model.CaregiverNote
import com.seniorlauncher.midia.data.model.DailyProverb
import com.seniorlauncher.midia.data.model.GrandchildLocationType
import com.seniorlauncher.midia.data.model.GrandchildStatus
import com.seniorlauncher.midia.data.model.NewsHeadline
import com.seniorlauncher.midia.data.model.PeriodContext
import com.seniorlauncher.midia.data.model.UpcomingBirthday
import com.seniorlauncher.midia.data.model.WeatherSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Narrador por voz en español pausado y cálido para "Cuéntame el día",
 * lectura de titulares y notas de la familia.
 */
class DailySpeechNarrator(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var pendingText: String? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = tts?.setLanguage(Locale("es", "ES"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.getDefault())
                }
                tts?.setSpeechRate(0.88f)
                tts?.setPitch(1.0f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }
                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
                ready = true
                pendingText?.let {
                    pendingText = null
                    speak(it)
                }
            }
        }
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        if (!ready) {
            pendingText = text
            return
        }
        _isSpeaking.value = true
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mi_dia_${System.currentTimeMillis()}")
    }

    fun stop() {
        pendingText = null
        tts?.stop()
        _isSpeaking.value = false
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    fun buildFullDayBriefing(
        period: PeriodContext,
        weather: WeatherSummary?,
        grandchild: GrandchildStatus?,
        note: CaregiverNote?,
        pendingMedications: List<TodayMedicationStatus>,
        birthdays: List<UpcomingBirthday>,
        headlines: List<NewsHeadline>,
        proverb: DailyProverb
    ): String = buildString {
        append(period.greeting).append(" ")
        append("Hoy es ").append(period.fullDateLabel).append(". ")
        append(period.specialPeriodTitle).append(". ").append(period.specialPeriodDetail).append(" ")

        if (pendingMedications.isNotEmpty()) {
            val names = pendingMedications.joinToString(", ") { it.item.name }
            append("Recuerda tus pastillas de hoy: ").append(names).append(". ")
        }

        if (weather != null) {
            append("En ").append(weather.cityName)
                .append(" hace ahora ").append(weather.temperatureC).append(" grados, ")
                .append(weather.conditionLabel.lowercase()).append(". ")
                .append(weather.adviceText).append(" ")
        }

        if (grandchild != null && grandchild.todayType != GrandchildLocationType.NOT_CONFIGURED) {
            append(grandchild.todayTitle).append(". ")
            if (!grandchild.tomorrowHint.isNullOrBlank()) {
                append(grandchild.tomorrowHint).append(". ")
            }
        }

        if (note != null) {
            append("Tienes un mensaje de ").append(note.author).append(" que dice: ")
                .append(note.text).append(". ")
        }

        val todayBirthdays = birthdays.filter { it.daysUntil == 0 }
        if (todayBirthdays.isNotEmpty()) {
            todayBirthdays.forEach { b ->
                append("¡Hoy es el cumpleaños de ").append(b.birthday.name).append("! ")
            }
        } else if (birthdays.isNotEmpty()) {
            val next = birthdays.first()
            append("Recuerda que dentro de ").append(next.daysUntil)
                .append(if (next.daysUntil == 1) " día" else " días")
                .append(" es el cumpleaños de ").append(next.birthday.name).append(". ")
        }

        if (headlines.isNotEmpty()) {
            append("Estas son las principales noticias de hoy. ")
            headlines.take(3).forEachIndexed { idx, news ->
                append("Noticia ").append(idx + 1).append(": ").append(news.title).append(". ")
            }
        }

        append("Y el refrán de hoy dice: ")
            .append(proverb.firstHalf).append(" ").append(proverb.secondHalf)
    }
}
