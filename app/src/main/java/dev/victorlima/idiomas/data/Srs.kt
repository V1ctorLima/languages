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
    /** Data da lição que apresenta o cartão; null para cartões criados por você. */
    val date: String?,
    /** Chave do bloco da lição (BlockRef.key) que apresenta o cartão. */
    val blockKey: String?,
    val custom: Boolean = false,
)

@Serializable
data class CustomCard(val id: String, val lang: String, val front: String, val back: String, val added: String)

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

/** Monta o baralho e as filas de revisão a partir das lições e do progresso. */
class Deck(private val library: Library) {

    private val contentCards: List<Card> by lazy {
        library.weeks.flatMap { w ->
            val lang = Lang.of(w.language)
            w.days.flatMap { d ->
                d.blocks.flatMap { b ->
                    b.parts.filterIsInstance<VocabPart>().flatMap { v ->
                        v.items.map { item ->
                            Card(
                                id = "${lang.code}|${item.term}",
                                lang = lang,
                                front = item.term,
                                back = item.meaning,
                                date = d.date,
                                blockKey = BlockRef(lang, d.date, b.id).key,
                            )
                        }
                    }
                }
            }
        }.distinctBy { it.id }
    }

    fun cards(lang: Lang, p: Progress): List<Card> =
        contentCards.filter { it.lang == lang } + p.customCards.filter { it.lang == lang.code }.map {
            Card(it.id, lang, it.front, it.back, null, null, custom = true)
        }

    /** Um cartão novo fica disponível quando chega o dia da lição ou quando você abre a revisão a partir dela. */
    private fun available(c: Card, p: Progress, today: String, extraBlock: String? = null): Boolean =
        c.custom || (c.date != null && c.date <= today) ||
            (c.blockKey != null && (c.blockKey in p.unlocked || c.blockKey == extraBlock))

    data class Counts(val due: Int, val newAvailable: Int, val learned: Int, val mature: Int, val total: Int)

    fun counts(lang: Lang, p: Progress, now: Long = System.currentTimeMillis(), today: String = LocalDate.now().toString()): Counts {
        val all = cards(lang, p)
        val states = all.mapNotNull { c -> p.cards[c.id] }
        val due = states.count { it.due <= now }
        val newLeft = (Srs.NEW_PER_DAY - (p.newIntroduced["$today|${lang.code}"] ?: 0)).coerceAtLeast(0)
        val fresh = all.count { it.id !in p.cards && available(it, p, today) }
        return Counts(due, minOf(fresh, newLeft), states.size, states.count { Srs.isMature(it) }, all.size)
    }

    /**
     * Fila da sessão: primeiro os cartões vencidos (mais atrasados antes), depois os novos do dia.
     * [preferBlock] coloca na frente os cartões novos de uma lição específica.
     */
    fun queue(lang: Lang, p: Progress, preferBlock: String? = null, now: Long = System.currentTimeMillis(), today: String = LocalDate.now().toString()): List<Card> {
        val all = cards(lang, p)
        val due = all.filter { c -> p.cards[c.id]?.let { it.due <= now } == true }.sortedBy { p.cards[it.id]!!.due }
        val newLeft = (Srs.NEW_PER_DAY - (p.newIntroduced["$today|${lang.code}"] ?: 0)).coerceAtLeast(0)
        val fresh = all.filter { it.id !in p.cards && available(it, p, today, preferBlock) }
            .sortedWith(compareBy<Card> { if (preferBlock != null && it.blockKey == preferBlock) 0 else 1 }.thenBy { it.date ?: "0" })
            .take(newLeft)
        return due + fresh
    }
}
