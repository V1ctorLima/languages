package dev.victorlima.idiomas.data

import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * Resumo diário que vai para o Google Drive (idiomas.json), no formato combinado com o Goals for Life:
 * {streak, folgas, dias: [{date, minimo, cheio, idiomas: [{idioma, minutos, minutos_cartoes, audio, licoes}]}]}
 */
object DriveExport {
    const val FILE_NAME = "idiomas.json"
    const val DAYS = 60

    @Serializable
    data class Summary(
        val streak: Int,
        val folgas: Int,
        val atualizado_em: String,
        val dias: List<Dia>,
    )

    @Serializable
    data class Dia(
        val date: String,
        val minimo: Boolean,
        val cheio: Boolean,
        val idiomas: List<Idioma>,
    )

    @Serializable
    data class Idioma(
        val idioma: String,
        val minutos: Int,
        val minutos_cartoes: Int,
        val audio: Boolean,
        val licoes: Int,
    )

    fun idiomaName(lang: Lang) = if (lang == Lang.DE) "alemao" else "ingles"

    /**
     * [isAudioBlock] diz se a chave de um bloco é tarefa de áudio; [blockMinutes] dá os minutos de um bloco
     * (usado nos dias antigos, de antes de o app separar o tempo por idioma).
     */
    fun build(
        p: Progress,
        today: LocalDate,
        updatedAt: String,
        isAudioBlock: (String) -> Boolean,
        blockMinutes: (String) -> Int,
        days: Int = DAYS,
    ): Summary {
        val streak = Habit.streak(p, today, isAudioBlock)
        // Blocos concluídos por data e idioma.
        val doneByDay = p.done.entries.mapNotNull { (key, date) -> BlockRef.parse(key)?.let { Triple(date, it.lang, key) } }
            .groupBy { it.first to it.second }
        val dias = (days - 1 downTo 0).map { back ->
            val date = today.minusDays(back.toLong()).toString()
            val h = Habit.day(p, date, isAudioBlock)
            val tracked = Lang.entries.any { "$date|${it.code}" in p.byLang }
            Dia(
                date = date,
                minimo = h.minimum,
                cheio = h.full,
                idiomas = Lang.entries.map { lang ->
                    val keys = doneByDay[date to lang].orEmpty().map { it.third }
                    val ld = p.byLang["$date|${lang.code}"] ?: LangDay()
                    Idioma(
                        idioma = idiomaName(lang),
                        minutos = if (tracked) ld.minutes else keys.sumOf(blockMinutes),
                        minutos_cartoes = (ld.reviewSeconds + 30) / 60,
                        audio = ld.shadowMinutes > 0 || keys.any(isAudioBlock),
                        licoes = keys.size,
                    )
                },
            )
        }
        return Summary(streak.days, streak.freezesLeft, updatedAt, dias)
    }

    fun json(s: Summary): String = AppJson.encodeToString(Summary.serializer(), s)

    /** Conteúdo sem a hora de atualização, para saber se mudou algo desde o último envio. */
    fun fingerprint(s: Summary): String = json(s.copy(atualizado_em = ""))
}
