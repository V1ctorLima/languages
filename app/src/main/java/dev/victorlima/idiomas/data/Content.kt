package dev.victorlima.idiomas.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Formato das lições em /content/<idioma>-weekNN.json.
 * Cada semana tem dias, cada dia tem blocos (as tarefas que aparecem em "Hoje"),
 * e cada bloco tem partes: conteúdo para entender e exercícios para praticar.
 */
@Serializable
data class Week(
    val language: String,
    val week: Int,
    val title: String,
    val theme: String,
    val hours: String = "",
    val tts: String,
    val start: String,
    val materials: List<Material> = emptyList(),
    val genericWords: List<String> = emptyList(),
    val targetWords: List<String> = emptyList(),
    val days: List<Day>,
)

@Serializable
data class Material(val title: String, val url: String? = null)

@Serializable
data class Day(
    val date: String,
    val label: String,
    val title: String,
    val focus: String,
    val evaluation: Boolean = false,
    val blocks: List<Block>,
) {
    val minutes: Int get() = blocks.sumOf { it.minutes }
}

@Serializable
data class Block(
    val id: String,
    val `when`: String,
    val minutes: Int,
    val title: String,
    val parts: List<Part>,
)

@Serializable
sealed interface Part {
    /** Partes de prática começam a fase "Praticar" da lição. */
    val isPractice: Boolean get() = false
}

@Serializable @SerialName("text")
data class TextPart(val html: String) : Part

@Serializable @SerialName("heading")
data class HeadingPart(val text: String) : Part

@Serializable @SerialName("table")
data class TablePart(val rows: List<List<String>>) : Part

@Serializable @SerialName("audio")
data class AudioPart(val text: String, val translation: String? = null) : Part

@Serializable
data class VocabItem(val term: String, val meaning: String)

@Serializable @SerialName("vocab")
data class VocabPart(val items: List<VocabItem>) : Part

@Serializable @SerialName("chips")
data class ChipsPart(val items: List<String>) : Part

@Serializable @SerialName("copy")
data class CopyPart(val label: String, val text: String, val message: String = "Copiado") : Part

@Serializable @SerialName("prompt")
data class PromptPart(val title: String, val text: String) : Part

@Serializable
data class LinkItem(val title: String, val url: String? = null)

@Serializable @SerialName("links")
data class LinksPart(val items: List<LinkItem>) : Part

@Serializable
data class FillItem(val prompt: String, val answers: List<String>)

@Serializable @SerialName("fill")
data class FillPart(val id: String, val items: List<FillItem>) : Part {
    override val isPractice get() = true
}

@Serializable
data class ChoiceItem(val prompt: String, val options: List<String>, val answer: Int, val audio: String? = null)

@Serializable @SerialName("choice")
data class ChoicePart(val id: String, val items: List<ChoiceItem>) : Part {
    override val isPractice get() = true
}

@Serializable
data class DictationItem(val audio: String, val answers: List<String>)

@Serializable @SerialName("dictation")
data class DictationPart(val id: String, val items: List<DictationItem>) : Part {
    override val isPractice get() = true
}

@Serializable @SerialName("write")
data class WritePart(val id: String, val minWords: Int, val placeholder: String = "", val detect: Boolean = false) : Part {
    override val isPractice get() = true
}

@Serializable @SerialName("form")
data class FormPart(val id: String, val fields: List<String>) : Part {
    override val isPractice get() = true
}

@Serializable @SerialName("numbers")
data class NumbersPart(val id: String, val fields: List<String>) : Part {
    override val isPractice get() = true
}

@Serializable @SerialName("timer")
data class TimerPart(val id: String, val seconds: List<Int>) : Part {
    override val isPractice get() = true
}

@Serializable
data class SummaryGroup(val label: String, val ids: List<String>)

@Serializable @SerialName("summary")
data class SummaryPart(val groups: List<SummaryGroup>) : Part {
    override val isPractice get() = true
}

@Serializable @SerialName("wordstats")
data class WordStatsPart(val source: String) : Part {
    override val isPractice get() = true
}

/** Botão que abre a revisão de cartões no app. Com newCards, libera as palavras desta lição. */
@Serializable @SerialName("review")
data class ReviewPart(val newCards: Boolean = false) : Part

/** Formulário para criar cartões próprios (frente e verso). */
/** Abre a leitura real (post do Reddit etc.): ler, palpite, traduzir, nota de 0 a 3 e palavras com a frase. */
@Serializable @SerialName("reading")
data class RealReadingPart(val hint: String = "") : Part

/** Média da nota dos palpites de leitura real nos últimos [days] dias (para o check semanal). */
@Serializable @SerialName("readingstats")
data class ReadingStatsPart(val days: Int = 7) : Part

@Serializable @SerialName("addcards")
data class AddCardsPart(val hint: String = "") : Part

/** Divide um bloco em "Entender" (antes do primeiro exercício) e "Praticar" (do primeiro exercício em diante). */
fun Block.phases(): Pair<List<Part>, List<Part>> {
    val first = parts.indexOfFirst { it.isPractice }
    return if (first < 0) parts to emptyList() else parts.take(first) to parts.drop(first)
}

enum class Lang(val code: String, val label: String, val native: String, val badge: String) {
    DE("de", "Alemão", "Deutsch", "DE"),
    EN("en", "Inglês", "English", "EN");

    companion object {
        fun of(code: String) = entries.first { it.code == code }
    }
}

/** Tarefa que é só "revise os cartões" (texto curto + revisão de cartões já vistos): abre direto a revisão. */
fun Block.isReviewOnly(): Boolean =
    parts.any { it is ReviewPart && !it.newCards } && parts.all { it is TextPart || it is HeadingPart || (it is ReviewPart && !it.newCards) }
