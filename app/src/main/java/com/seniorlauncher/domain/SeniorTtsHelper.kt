package com.seniorlauncher.domain

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Gestor de lectura en voz alta (Text-To-Speech) exclusivamente manual.
 * - Solo se activa cuando la persona mayor pulsa expresamente el botón de "Escuchar".
 * - Idioma configurado en Español (es-ES).
 * - Permite detener la locución en cualquier momento.
 */
class SeniorTtsHelper(context: Context) {

    companion object {
        const val SENIOR_LOCALE_TAG = "es-ES"
        const val SENIOR_SPEECH_RATE = 0.88f
    }

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.forLanguageTag(SENIOR_LOCALE_TAG)
                tts?.setSpeechRate(SENIOR_SPEECH_RATE)
                isInitialized = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    /**
     * Lee en voz alta el texto suministrado.
     */
    fun speak(text: String) {
        if (!isInitialized || text.isBlank()) return
        stop()
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "senior_read_msg")
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "senior_read_msg")
    }

    /**
     * Detiene cualquier locución en curso.
     */
    fun stop() {
        tts?.stop()
        _isSpeaking.value = false
    }

    /**
     * Libera los recursos del motor TTS.
     */
    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isInitialized = false
        _isSpeaking.value = false
    }
}
