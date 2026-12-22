package dev.victorlima.idiomas.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import android.speech.tts.Voice
import java.util.Locale

/** Uma voz instalada no celular, para escolher nas configurações. */
data class VoiceOption(val name: String, val label: String, val network: Boolean)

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

    private val _ready = MutableStateFlow(false)
    /** true quando o motor de voz terminou de iniciar. */
    val ready: StateFlow<Boolean> = _ready
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        _ready.value = status == TextToSpeech.SUCCESS
    }

    /** Voz preferida por idioma ("de", "en") e velocidade base, vindas das configurações. */
    var preferredVoices: Map<String, String> = emptyMap()
    var baseRate: Float = 1f

    /** Vozes instaladas para um idioma (tag como "de-DE"), da melhor qualidade para a pior. */
    fun voices(tag: String): List<VoiceOption> {
        if (!_ready.value) return emptyList()
        val lang = Locale.forLanguageTag(tag).language
        val all: Set<Voice> = runCatching { tts.voices }.getOrNull().orEmpty()
        return all.filter { it.locale.language == lang && !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            .sortedWith(compareBy<Voice>({ it.isNetworkConnectionRequired }, { -it.quality }, { it.name }))
            .mapIndexed { i, v ->
                val country = v.locale.getDisplayCountry(Locale("pt", "BR")).ifBlank { v.locale.country }
                VoiceOption(v.name, "Voz ${i + 1} · $country", v.isNetworkConnectionRequired)
            }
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
        if (!_ready.value) return
        val locale = Locale.forLanguageTag(tag)
        val result = tts.setLanguage(locale)
        _missingVoice.value = result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED
        preferredVoices[locale.language]?.let { name ->
            runCatching { tts.voices?.firstOrNull { it.name == name }?.let { tts.voice = it } }
        }
        tts.setSpeechRate(rate * baseRate)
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
