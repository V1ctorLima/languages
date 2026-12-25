package dev.victorlima.idiomas.data

import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Revisão espaçada no estilo do Anki (algoritmo SM-2 com etapas de aprendizado).
 * Os cartões vêm das listas de vocabulário das lições e das palavras que você adiciona.
 */

/** Um cartão do baralho. */
data class Card(
    val id: String,
    val lang: Lang,
    val front: String,
    val back: String,
    /** Baralho de origem. */
    val deckId: String,
    /** Data da lição que apresenta o cartão; null nos baralhos prontos e nos seus. */
    val date: String? = null,
    /** Chave do bloco da lição (BlockRef.key) que apresenta o cartão. */
    val blockKey: String? = null,
    val example: String? = null,
    val exampleTranslation: String? = null,
    /** Qual lado está no idioma estudado (é o que a voz lê). */
    val speakFront: Boolean = true,
    val custom: Boolean = false,
    /** Frase onde a palavra apareceu (cartões guardados de uma leitura). */
    val context: String? = null,
    /** Seu palpite do significado, antes de conferir. */
    val guess: String? = null,
    /** O verso ainda é só o seu palpite: falta conferir o significado. */
    val unchecked: Boolean = false,
    val note: String? = null,
)

/** Um baralho pronto, em content/decks/<id>.json. */
@Serializable
data class DeckFile(
    val id: String,
    val language: String,
    val title: String,
    val description: String = "",
    /** "recognize": a frente está no idioma estudado; "produce": a frente é o sentido e você produz a palavra. */
    val direction: String = "recognize",
    val cards: List<DeckFileCard>,
)

@Serializable
data class DeckFileCard(val front: String, val back: String, val example: String? = null, val exampleTranslation: String? = null)

data class DeckInfo(val id: String, val lang: Lang, val title: String, val description: String, val cards: List<Card>)

@Serializable
data class CustomCard(
    val id: String,
    val lang: String,
    val front: String,
    val back: String,
    val added: String,
    /** Frase onde a palavra apareceu. */
    val context: String = "",
    /** Seu palpite, guardado mesmo depois de conferir. */
    val guess: String = "",
    /** De onde veio: "" (criado à mão) ou "leitura". */
    val source: String = "",
    /** false enquanto o verso for só o seu palpite. */
    val checked: Boolean = true,
    /** Dica curta sobre a palavra (vem da conferência com o Claude). */
    val note: String = "",
) {
    companion object {
        const val READING = "leitura"
    }
}

@Serializable
enum class CardPhase { LEARNING, REVIEW, RELEARNING }

@Serializable
data class CardState(
    val phase: CardPhase = CardPhase.LEARNING,
    /** Próxima revisão, em milissegundos desde 1970. */
    val due: Long = 0,
    /** Intervalo atual em dias (fase de revisão). */
    val interval: Double = 0.0,
    val ease: Double = 2.5,
    val step: Int = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    /** Dia em que o cartão entrou no baralho. */
    val introduced: String = "",
)

enum class Rating(val label: String) { AGAIN("Errei"), HARD("Difícil"), GOOD("Bom"), EASY("Fácil") }

object Srs {
    const val NEW_PER_DAY = 20
    private const val MIN = 60_000L
    private const val DAY = 86_400_000L
    private val learnSteps = listOf(1 * MIN, 10 * MIN)
    private val relearnSteps = listOf(10 * MIN)

    fun schedule(s: CardState?, r: Rating, now: Long, today: String): CardState {
        val st = s ?: CardState(introduced = today)
        val reps = st.reps + 1
        return when (st.phase) {
            CardPhase.LEARNING, CardPhase.RELEARNING -> {
                val steps = if (st.phase == CardPhase.LEARNING) learnSteps else relearnSteps
                when (r) {
                    Rating.AGAIN -> st.copy(step = 0, due = now + steps[0], reps = reps)
                    Rating.HARD -> st.copy(due = now + (steps[st.step.coerceAtMost(steps.lastIndex)] * 1.5).roundToLong(), reps = reps)
                    Rating.GOOD -> if (st.step + 1 < steps.size) {
                        st.copy(step = st.step + 1, due = now + steps[st.step + 1], reps = reps)
                    } else {
                        val iv = if (st.phase == CardPhase.LEARNING) 1.0 else max(1.0, st.interval)
                        st.copy(phase = CardPhase.REVIEW, step = 0, interval = iv, due = dueIn(iv, now), reps = reps)
                    }
                    Rating.EASY -> {
                        val iv = if (st.phase == CardPhase.LEARNING) 4.0 else max(2.0, st.interval * 1.5)
                        st.copy(phase = CardPhase.REVIEW, step = 0, interval = iv, due = dueIn(iv, now), reps = reps)
                    }
                }
            }
            CardPhase.REVIEW -> when (r) {
                Rating.AGAIN -> st.copy(
                    phase = CardPhase.RELEARNING, step = 0, lapses = st.lapses + 1,
                    ease = max(1.3, st.ease - 0.2), interval = max(1.0, st.interval * 0.5),
                    due = now + relearnSteps[0], reps = reps,
                )
                Rating.HARD -> {
                    val iv = max(st.interval + 1, st.interval * 1.2)
                    st.copy(ease = max(1.3, st.ease - 0.15), interval = iv, due = dueIn(iv, now), reps = reps)
                }
                Rating.GOOD -> {
                    val iv = max(st.interval + 1, st.interval * st.ease)
                    st.copy(interval = iv, due = dueIn(iv, now), reps = reps)
                }
                Rating.EASY -> {
                    val iv = max(st.interval + 2, st.interval * st.ease * 1.3)
                    st.copy(ease = st.ease + 0.15, interval = iv, due = dueIn(iv, now), reps = reps)
                }
            }
        }
    }

    private fun dueIn(days: Double, now: Long): Long = now + (days * DAY).roundToLong()

    /** Texto curto do próximo intervalo, para mostrar no botão. */
    fun preview(s: CardState?, r: Rating, now: Long, today: String): String {
        val next = schedule(s, r, now, today)
        val ms = (next.due - now).coerceAtLeast(0)
        return when {
            ms < 60 * MIN -> "${max(1, ms / MIN)} min"
            ms < DAY -> "${ms / (60 * MIN)} h"
            ms < 30 * DAY -> "${(ms.toDouble() / DAY).roundToLong()} d"
            ms < 365 * DAY -> "${(ms.toDouble() / (30 * DAY)).roundToLong()} m"
            else -> String.format("%.1f a", ms.toDouble() / (365 * DAY))
        }
    }

    fun isMature(s: CardState) = s.phase == CardPhase.REVIEW && s.interval >= 21
}

/** Monta os baralhos e as filas de revisão a partir das lições, dos baralhos prontos e do progresso. */
class Deck(private val library: Library, private val files: List<DeckFile>) {

    private val lessonDecks: List<DeckInfo> by lazy {
        library.weeks.sortedBy { it.week }.map { w ->
            val lang = Lang.of(w.language)
            val id = "lessons-${lang.code}-${w.week}"
            val cards = w.days.flatMap { d ->
                d.blocks.flatMap { b ->
                    b.parts.filterIsInstance<VocabPart>().flatMap { v ->
                        v.items.map { item ->
                            Card(
                                id = "${lang.code}|${item.term}",
                                lang = lang, front = item.term, back = item.meaning, deckId = id,
                                date = d.date, blockKey = BlockRef(lang, d.date, b.id).key,
                            )
                        }
                    }
                }
            }.distinctBy { it.id }
            DeckInfo(id, lang, "Lições · semana ${w.week}", "As palavras das lições da semana, na ordem dos dias.", cards)
        }
    }

    private val fileDecks: List<DeckInfo> by lazy {
        files.map { f ->
            val lang = Lang.of(f.language)
            val produce = f.direction == "produce"
            DeckInfo(
                f.id, lang, f.title, f.description,
                f.cards.map { c ->
                    Card(
                        id = "${lang.code}|${f.id}|${c.front}",
                        lang = lang, front = c.front, back = c.back, deckId = f.id,
                        example = c.example, exampleTranslation = c.exampleTranslation,
                        speakFront = !produce,
                    )
                },
            )
        }
    }

    fun decks(lang: Lang, p: Progress): List<DeckInfo> {
        val (reading, mine) = p.customCards.filter { it.lang == lang.code }.partition { it.source == CustomCard.READING }
        val mineCards = mine.map {
            Card(it.id, lang, it.front, it.back, "mine-${lang.code}", speakFront = lang != Lang.EN, custom = true)
        }
        // Da leitura: a frente é a palavra no idioma estudado, com a frase onde ela apareceu.
        val readCards = reading.map {
            Card(
                it.id, lang, it.front, it.back, "read-${lang.code}", speakFront = true, custom = true,
                context = it.context.ifBlank { null }, guess = it.guess.ifBlank { null }, unchecked = !it.checked,
                note = it.note.ifBlank { null },
            )
        }
        var all = (lessonDecks + fileDecks).filter { it.lang == lang }
        if (readCards.isNotEmpty()) all = all + DeckInfo("read-${lang.code}", lang, "Da leitura", "Palavras que você guardou lendo coisas reais.", readCards)
        if (mineCards.isNotEmpty()) all = all + DeckInfo("mine-${lang.code}", lang, "Meus cartões", "Os cartões que você criou.", mineCards)
        return all
    }

    fun cards(lang: Lang, p: Progress): List<Card> = decks(lang, p).flatMap { it.cards }.distinctBy { it.id }

    fun newPerDay(lang: Lang, p: Progress) = p.newPerDay[lang.code] ?: Srs.NEW_PER_DAY

    private fun newLeft(lang: Lang, p: Progress, today: String) =
        (newPerDay(lang, p) - (p.newIntroduced["$today|${lang.code}"] ?: 0)).coerceAtLeast(0)

    data class Counts(val due: Int, val newAvailable: Int, val learned: Int, val mature: Int, val total: Int)

    fun counts(lang: Lang, p: Progress, deckId: String? = null, now: Long = System.currentTimeMillis(), today: String = LocalDate.now().toString()): Counts {
        val all = if (deckId == null) cards(lang, p) else decks(lang, p).firstOrNull { it.id == deckId }?.cards.orEmpty()
        val states = all.mapNotNull { c -> p.cards[c.id] }
        val due = states.count { it.due <= now }
        val fresh = all.count { it.id !in p.cards }
        return Counts(due, minOf(fresh, newLeft(lang, p, today)), states.size, states.count { Srs.isMature(it) }, all.size)
    }

    /**
     * Fila da sessão: primeiro os cartões vencidos (mais atrasados antes), depois os novos do dia,
     * na ordem dos baralhos. [preferBlock] põe na frente os novos de uma lição; [deckId] limita a um baralho.
     */
    fun queue(lang: Lang, p: Progress, preferBlock: String? = null, deckId: String? = null, now: Long = System.currentTimeMillis(), today: String = LocalDate.now().toString()): List<Card> {
        val all = if (deckId == null) cards(lang, p) else decks(lang, p).firstOrNull { it.id == deckId }?.cards.orEmpty()
        val due = all.filter { c -> p.cards[c.id]?.let { it.due <= now } == true }.sortedBy { p.cards[it.id]!!.due }
        val fresh = all.withIndex()
            .filter { it.value.id !in p.cards }
            .sortedWith(compareBy<IndexedValue<Card>>({ if (preferBlock != null && it.value.blockKey == preferBlock) 0 else 1 }, { it.index }))
            .map { it.value }
            .take(newLeft(lang, p, today))
        return due + fresh
    }

    companion object {
        fun loadFiles(context: android.content.Context): List<DeckFile> {
            val names = context.assets.list("decks")?.filter { it.endsWith(".json") } ?: emptyList()
            return names.mapNotNull { n ->
                runCatching {
                    AppJson.decodeFromString(DeckFile.serializer(), context.assets.open("decks/$n").bufferedReader().use { it.readText() })
                }.getOrNull()
            }
        }
    }
}
