package dev.victorlima.idiomas.audio

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import dev.victorlima.idiomas.data.Grading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** Grava a sua voz (para comparar com o modelo) e toca de volta. */
class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording
    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing
    private var startedAt = 0L

    fun file(key: String) = File(context.cacheDir, "voz-${key.hashCode()}.m4a")
    fun has(key: String) = file(key).let { it.exists() && it.length() > 0 }

    fun start(key: String): Boolean {
        stopPlaying()
        return runCatching {
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(96000)
            r.setOutputFile(file(key).absolutePath)
            r.prepare()
            r.start()
            recorder = r
            startedAt = System.currentTimeMillis()
            _recording.value = true
        }.isSuccess
    }

    /** Para a gravação e devolve quantos segundos foram gravados. */
    fun stop(): Int {
        val r = recorder ?: return 0
        runCatching { r.stop() }
        r.release()
        recorder = null
        _recording.value = false
        return ((System.currentTimeMillis() - startedAt) / 1000).toInt()
    }

    fun play(key: String, onDone: () -> Unit = {}) {
        stopPlaying()
        if (!has(key)) { onDone(); return }
        runCatching {
            val p = MediaPlayer()
            p.setDataSource(file(key).absolutePath)
            p.setOnCompletionListener { _playing.value = false; it.release(); if (player === it) player = null; onDone() }
            p.prepare()
            p.start()
            player = p
            _playing.value = true
        }.onFailure { _playing.value = false; onDone() }
    }

    fun stopPlaying() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        _playing.value = false
    }

    fun release() {
        stop()
        stopPlaying()
    }
}

/** Resultado da checagem de pronúncia: o que o reconhecimento de voz entendeu e quais palavras bateram. */
data class SpeechCheck(val heard: String, val words: List<Pair<String, Boolean>>) {
    val score: Int get() = if (words.isEmpty()) 0 else 100 * words.count { it.second } / words.size
}

/** Usa o reconhecimento de voz do Android para ver se as palavras da frase foram entendidas. */
class PronunciationChecker(private val context: Context) {
    private var sr: SpeechRecognizer? = null
    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level

    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun check(target: String, languageTag: String, onResult: (SpeechCheck?) -> Unit) {
        cancel()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        sr = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _listening.value = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { _level.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { _listening.value = false }
            override fun onError(error: Int) { _listening.value = false; onResult(null); cancel() }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                _listening.value = false
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                onResult(compare(target, heard))
                cancel()
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        recognizer.startListening(intent)
    }

    /** Transcreve uma fala livre (conversa). [onPartial] mostra o texto enquanto você fala. */
    fun transcribe(languageTag: String, onPartial: (String) -> Unit, onResult: (String?) -> Unit) {
        cancel()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        sr = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _listening.value = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { _level.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { _listening.value = false }
            override fun onError(error: Int) { _listening.value = false; onResult(null); cancel() }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onPartial)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                _listening.value = false
                onResult(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
                cancel()
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Dá tempo para pensar no meio da frase antes de encerrar.
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
        recognizer.startListening(intent)
    }

    fun stopListening() { sr?.stopListening() }

    fun cancel() {
        sr?.let { runCatching { it.cancel() }; it.destroy() }
        sr = null
        _listening.value = false
    }

    companion object {
        /** Marca cada palavra da frase como dita (true) ou não, em ordem. */
        fun compare(target: String, heard: String): SpeechCheck {
            val tw = target.split(Regex("\\s+")).filter { it.isNotBlank() }
            val hw = Grading.norm(heard).split(" ").filter { it.isNotBlank() }.toMutableList()
            val marks = tw.map { w ->
                val n = Grading.norm(w)
                if (n.isEmpty()) return@map w to true
                val i = hw.indexOfFirst { it == n || (n.all { c -> c.isDigit() } && it == n) }
                if (i >= 0) { repeat(i + 1) { hw.removeAt(0) }; w to true } else w to false
            }
            return SpeechCheck(heard, marks)
        }
    }
}
