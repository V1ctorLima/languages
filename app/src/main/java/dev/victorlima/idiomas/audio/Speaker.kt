package dev.victorlima.idiomas.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/** O que está sendo falado agora, e o trecho (para destacar a palavra atual). */
data class Speaking(val id: String, val start: Int = 0, val end: Int = 0)

/**
 * Voz sintética do próprio Android (alemão e inglês), com destaque palavra a palavra.
 * Se o celular não tiver a voz instalada, [missingVoice] fica true.
 */
class Speaker(context: Context) {
    private val _speaking = MutableStateFlow<Speaking?>(null)
    val speaking: StateFlow<Speaking?> = _speaking

    private val _missingVoice = MutableStateFlow(false)
    val missingVoice: StateFlow<Boolean> = _missingVoice

    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) {
                _speaking.value = Speaking(utteranceId)
            }

            override fun onRangeStart(utteranceId: String, start: Int, end: Int, frame: Int) {
                _speaking.value = Speaking(utteranceId, start, end)
            }

            override fun onDone(utteranceId: String) {
                if (_speaking.value?.id == utteranceId) _speaking.value = null
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) {
                _speaking.value = null
            }

            override fun onStop(utteranceId: String, interrupted: Boolean) {
                if (_speaking.value?.id == utteranceId) _speaking.value = null
            }
        })
    }

    fun speak(text: String, tag: String, id: String = text, rate: Float = 1f) {
        if (!ready) return
        val locale = Locale.forLanguageTag(tag)
        val result = tts.setLanguage(locale)
        _missingVoice.value = result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED
        tts.setSpeechRate(rate)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    fun stop() {
        tts.stop()
        _speaking.value = null
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
