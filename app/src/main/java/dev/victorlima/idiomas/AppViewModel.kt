package dev.victorlima.idiomas

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.victorlima.idiomas.audio.Speaker
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.GradeEntry
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Library
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.ProgressStore
import dev.victorlima.idiomas.data.Score
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val library: Library = Library.load(app)
    private val store = ProgressStore(app)
    val speaker = Speaker(app)

    val progress: StateFlow<Progress> =
        store.progress.stateIn(viewModelScope, SharingStarted.Eagerly, Progress())

    private fun update(t: (Progress) -> Progress) {
        viewModelScope.launch { store.update(t) }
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

    fun ttsTag(lang: Lang): String = library.weeksOf(lang).firstOrNull()?.tts ?: if (lang == Lang.DE) "de-DE" else "en-GB"

    override fun onCleared() {
        speaker.shutdown()
    }
}
