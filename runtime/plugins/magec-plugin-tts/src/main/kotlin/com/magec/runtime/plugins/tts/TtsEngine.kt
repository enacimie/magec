package com.magec.runtime.plugins.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/** Estado observable del motor de voz. */
sealed class TtsStatus {
    object Initializing : TtsStatus()
    object Idle : TtsStatus()
    data class Speaking(val text: String) : TtsStatus()
    data class Error(val message: String) : TtsStatus()
}

/**
 * Envoltorio del TextToSpeech nativo con estado observable.
 *
 * `speak` devuelve un mensaje de error legible (o null si arrancó), para que
 * las acciones del plugin puedan informar sin excepciones.
 */
class TtsEngine(context: Context) {

    private val _status = MutableStateFlow<TtsStatus>(TtsStatus.Initializing)
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    /**
     * Textos cuya locución terminó de verdad (`onDone` nativo). `stop()`
     * manual no emite: interrumpir no es terminar.
     */
    private val _completed = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val completed: SharedFlow<String> = _completed.asSharedFlow()

    /**
     * Texts whose utterance actually started (`onStart` native) — the App
     * Inventor `BeforeSpeaking` equivalent. Emitted right before audio begins.
     */
    private val _started = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val started: SharedFlow<String> = _started.asSharedFlow()

    private var engine: TextToSpeech? = null

    /** Último texto aceptado por [speak]; usado por los callbacks del motor. */
    private var requestedText: String? = null

    init {
        engine = TextToSpeech(context.applicationContext) { result ->
            if (result == TextToSpeech.SUCCESS) {
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val text = requestedText
                        _status.value = TtsStatus.Speaking(text.orEmpty())
                        if (!text.isNullOrBlank()) {
                            _started.tryEmit(text)
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        val text = requestedText
                        requestedText = null
                        _status.value = TtsStatus.Idle
                        if (!text.isNullOrBlank()) {
                            _completed.tryEmit(text)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _status.value = TtsStatus.Error("Error de síntesis de voz")
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _status.value = TtsStatus.Error("Error de síntesis de voz (código $errorCode)")
                    }
                })
                _status.value = TtsStatus.Idle
            } else {
                _status.value = TtsStatus.Error("No se pudo inicializar el motor de voz del dispositivo")
            }
        }
    }

    /** true cuando el motor está listo para hablar. */
    val isReady: Boolean get() = engine != null && _status.value !is TtsStatus.Error

    /**
     * Pronuncia [text]. Devuelve null si arrancó, o un mensaje de error.
     */
    fun speak(text: String, voice: TtsVoice): String? {
        if (text.isBlank()) return "El texto a pronunciar está vacío"
        val tts = engine ?: return "El motor de voz no está disponible"
        if (_status.value is TtsStatus.Error) {
            return (_status.value as TtsStatus.Error).message
        }

        if (voice.languageTag.isNotBlank()) {
            val locale = Locale.forLanguageTag(voice.languageTag)
            if (locale.language.isBlank()) {
                return "Idioma de voz inválido: '${voice.languageTag}'"
            }
            val availability = tts.isLanguageAvailable(locale)
            if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
                return "Idioma de voz no disponible en el dispositivo: '${voice.languageTag}'"
            }
            tts.language = locale
        }
        tts.setSpeechRate(voice.rate)
        tts.setPitch(voice.pitch)

        val utteranceId = UUID.randomUUID().toString()
        val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        return if (result == TextToSpeech.ERROR) {
            "No se pudo iniciar la síntesis de voz"
        } else {
            requestedText = text
            _status.value = TtsStatus.Speaking(text)
            null
        }
    }

    fun stop() {
        engine?.stop()
        requestedText = null
        if (_status.value !is TtsStatus.Error) {
            _status.value = TtsStatus.Idle
        }
    }

    fun shutdown() {
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}
