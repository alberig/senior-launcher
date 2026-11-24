package com.seniorlauncher.domain

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Estados del reconocimiento de voz para la persona mayor.
 */
sealed class SpeechState {
    object Idle : SpeechState()
    object Listening : SpeechState()
    data class Success(val recognizedText: String) : SpeechState()
    data class Error(val message: String) : SpeechState()
}

/**
 * Gestor simplificado del reconocimiento de voz (SpeechRecognizer de Android)
 * para dictar respuestas de WhatsApp sin escribir en un teclado virtual.
 */
class SpeechRecognitionHelper(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow<SpeechState>(SpeechState.Idle)
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    /**
     * Inicia la escucha de voz en español.
     */
    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = SpeechState.Error("El dictado por voz no está disponible en este dispositivo")
            return
        }

        stopListening()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = SpeechState.Listening
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "No te he entendido. Pulsa y habla de nuevo."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No se ha escuchado nada. Pulsa para hablar."
                        SpeechRecognizer.ERROR_AUDIO -> "Problema con el micrófono."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sin conexión para dictar voz."
                        else -> "No se pudo reconocer la voz."
                    }
                    _state.value = SpeechState.Error(msg)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotBlank()) {
                        _state.value = SpeechState.Success(text)
                    } else {
                        _state.value = SpeechState.Error("No se ha entendido el mensaje.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.forLanguageTag("es-ES"))
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Di tu mensaje en voz alta...")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        speechRecognizer = recognizer
        runCatching {
            recognizer.startListening(intent)
        }.onFailure {
            _state.value = SpeechState.Error("Error al iniciar el dictado por voz.")
        }
    }

    /**
     * Detiene la escucha activa.
     */
    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    /**
     * Resetea el estado a reposo (Idle).
     */
    fun reset() {
        stopListening()
        _state.value = SpeechState.Idle
    }
}
