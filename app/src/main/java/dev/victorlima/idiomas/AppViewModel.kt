package dev.victorlima.idiomas

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.victorlima.idiomas.audio.Speaker
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.Card
import dev.victorlima.idiomas.data.CustomCard
import dev.victorlima.idiomas.data.Deck
import dev.victorlima.idiomas.data.Rating
import dev.victorlima.idiomas.data.Srs
import dev.victorlima.idiomas.data.GradeEntry
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Library
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.ProgressStore
import dev.victorlima.idiomas.data.Score
import dev.victorlima.idiomas.data.Settings
import dev.victorlima.idiomas.data.AppJson
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val library: Library = Library.load(app)
    private val store = ProgressStore(app)
    val speaker = Speaker(app)
    val deck = Deck(library, Deck.loadFiles(app))

    val progress: StateFlow<Progress> =
        store.progress.stateIn(viewModelScope, SharingStarted.Eagerly, Progress())

    init {
        // A voz e a velocidade escolhidas nas configurações valem para todo o app.
        viewModelScope.launch {
            progress.collect { p ->
                speaker.preferredVoices = p.settings.voices
                speaker.baseRate = p.settings.speechRate
            }
        }
    }

    private fun update(t: (Progress) -> Progress) {
        viewModelScope.launch { store.update(t) }
    }

    fun updateSettings(t: (Settings) -> Settings) = update { it.copy(settings = t(it.settings)) }

    /** Todo o progresso e as configurações, em JSON, para backup. */
    fun exportJson(): String = progress.value.let { p ->
        AppJson.encodeToString(Progress.serializer(), p.copy(settings = p.settings.copy(apiKey = "")))
    }

    /** Restaura um backup. Devolve false se o arquivo não for um backup válido. */
    suspend fun importJson(json: String): Boolean {
        val p = runCatching { AppJson.decodeFromString(Progress.serializer(), json) }.getOrNull() ?: return false
        store.replace(p.copy(settings = p.settings.copy(apiKey = progress.value.settings.apiKey)))
        return true
    }

    /** Apaga o progresso, mas mantém as configurações. */
    fun resetProgress() {
        val keep = progress.value.settings
        viewModelScope.launch { store.replace(Progress(settings = keep)) }
    }

    fun setDone(ref: BlockRef, done: Boolean) {
        val today = LocalDate.now().toString()
        val minutes = library.block(ref)?.minutes ?: 0
        update { p ->
            val was = ref.key in p.done
            if (was == done) return@update p
            val m = (p.minutes[today] ?: 0) + if (done) minutes else -minutes
            p.copy(
                done = if (done) p.done + (ref.key to today) else p.done - ref.key,
                minutes = p.minutes + (today to m.coerceAtLeast(0)),
            )
        }
    }

    fun setAnswer(key: String, value: String) = update { it.copy(answers = it.answers + (key to value)) }

    fun setText(id: String, value: String) = update { it.copy(texts = it.texts + (id to value)) }

    fun setScore(id: String, score: Score) = update { it.copy(scores = it.scores + (id to score)) }

    fun resetExercise(id: String, itemCount: Int) = update { p ->
        p.copy(
            scores = p.scores - id,
            answers = p.answers - (0 until itemCount).map { "$id-$it" }.toSet(),
        )
    }

    fun saveGrades(entries: List<GradeEntry>) = update { p ->
        val keys = entries.map { Triple(it.data, it.idioma, it.habilidade) }.toSet()
        p.copy(grades = p.grades.filterNot { Triple(it.data, it.idioma, it.habilidade) in keys } + entries)
    }

    /** Registra a resposta a um cartão e agenda a próxima revisão. */
    fun rate(card: Card, rating: Rating) {
        val now = System.currentTimeMillis()
        val today = LocalDate.now().toString()
        update { p ->
            val old = p.cards[card.id]
            val next = Srs.schedule(old, rating, now, today)
            val key = "$today|${card.lang.code}"
            p.copy(
                cards = p.cards + (card.id to next),
                newIntroduced = if (old == null) p.newIntroduced + (key to ((p.newIntroduced[key] ?: 0) + 1)) else p.newIntroduced,
            )
        }
    }

    fun unlock(blockKey: String) = update { p -> if (blockKey in p.unlocked) p else p.copy(unlocked = p.unlocked + blockKey) }

    fun addCard(lang: Lang, front: String, back: String) = update { p ->
        val id = "${lang.code}|custom|${System.currentTimeMillis()}"
        p.copy(customCards = p.customCards + CustomCard(id, lang.code, front.trim(), back.trim(), LocalDate.now().toString()))
    }

    fun deleteCard(id: String) = update { p ->
        p.copy(customCards = p.customCards.filterNot { it.id == id }, cards = p.cards - id)
    }

    fun setNewPerDay(lang: Lang, n: Int) = update { it.copy(newPerDay = it.newPerDay + (lang.code to n.coerceIn(0, 100))) }

    fun addShadowing(seconds: Int) {
        val today = LocalDate.now().toString()
        val m = (seconds + 30) / 60
        if (m <= 0) return
        update { it.copy(shadowing = it.shadowing + (today to ((it.shadowing[today] ?: 0) + m)), minutes = it.minutes + (today to ((it.minutes[today] ?: 0) + m))) }
    }

    fun ttsTag(lang: Lang): String = library.weeksOf(lang).firstOrNull()?.tts ?: if (lang == Lang.DE) "de-DE" else "en-GB"

    override fun onCleared() {
        speaker.shutdown()
    }
}
