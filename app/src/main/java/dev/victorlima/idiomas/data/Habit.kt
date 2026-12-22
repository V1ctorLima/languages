package dev.victorlima.idiomas.data

import java.time.LocalDate

/**
 * Hábito diário. Um dia conta como feito de dois jeitos:
 *  - dia mínimo: pelo menos 10 minutos de cartões e um áudio (tarefa de áudio ou shadowing);
 *  - dia cheio: os minutos do dia chegam à meta diária.
 * Cada mês tem 2 folgas: um dia perdido gasta uma folga e a sequência continua.
 */
object Habit {
    const val MIN_CARD_MINUTES = 10
    const val FREEZES_PER_MONTH = 2

    data class Day(
        val date: String,
        val cardMinutes: Int,
        val audio: Boolean,
        val minutes: Int,
        val goal: Int,
    ) {
        val minimum: Boolean get() = cardMinutes >= MIN_CARD_MINUTES && audio
        val full: Boolean get() = minutes >= goal
        val done: Boolean get() = minimum || full
    }

    data class Streak(
        /** Dias seguidos contando hoje, se hoje já está feito. */
        val days: Int,
        /** Folgas que ainda restam no mês atual. */
        val freezesLeft: Int,
        /** Datas cobertas por folga dentro da sequência atual. */
        val frozen: List<String>,
    )

    /** [isAudioBlock] diz se a chave de um bloco concluído é uma tarefa de áudio. */
    fun day(p: Progress, date: String, isAudioBlock: (String) -> Boolean): Day {
        val audioDone = p.done.any { (key, d) -> d == date && isAudioBlock(key) } || (p.shadowing[date] ?: 0) > 0
        return Day(
            date = date,
            cardMinutes = ((p.reviewSeconds[date] ?: 0) + 30) / 60,
            audio = audioDone,
            minutes = p.minutes[date] ?: 0,
            goal = p.settings.dailyGoal.coerceAtLeast(1),
        )
    }

    fun streak(p: Progress, today: LocalDate, isAudioBlock: (String) -> Boolean): Streak {
        val firstActivity = (p.minutes.keys + p.reviewSeconds.keys + p.done.values).minOrNull()?.let(LocalDate::parse)
        val used = mutableMapOf<String, Int>() // "AAAA-MM" -> folgas usadas
        val frozen = mutableListOf<String>()
        val pending = mutableListOf<String>() // dias perdidos que só viram folga se houver dia feito antes deles
        var count = 0
        // Hoje ainda pode ser feito: se não foi, começa a contar de ontem.
        var d = if (day(p, today.toString(), isAudioBlock).done) today else today.minusDays(1)
        while (firstActivity != null && !d.isBefore(firstActivity)) {
            if (day(p, d.toString(), isAudioBlock).done) {
                pending.forEach { used[it.take(7)] = (used[it.take(7)] ?: 0) + 1 }
                frozen += pending
                pending.clear()
                count++
            } else {
                val month = d.toString().take(7)
                val n = (used[month] ?: 0) + pending.count { it.startsWith(month) }
                if (n >= FREEZES_PER_MONTH) break
                pending += d.toString()
            }
            d = d.minusDays(1)
        }
        val month = today.toString().take(7)
        return Streak(count, FREEZES_PER_MONTH - (used[month] ?: 0), frozen)
    }
}
