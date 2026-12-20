package dev.victorlima.idiomas.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.time.LocalDate

val AppJson = Json {
    ignoreUnknownKeys = true
    classDiscriminator = "type"
    encodeDefaults = true
}

/** Uma referência estável para um bloco: idioma, data e id do bloco. */
data class BlockRef(val lang: Lang, val date: String, val blockId: String) {
    val key: String get() = "${lang.code}/$date/$blockId"
}

class Library(val weeks: List<Week>) {

    fun weeksOf(lang: Lang): List<Week> = weeks.filter { it.language == lang.code }.sortedBy { it.week }

    fun day(lang: Lang, date: String): Day? =
        weeksOf(lang).firstNotNullOfOrNull { w -> w.days.firstOrNull { it.date == date } }

    fun weekOf(lang: Lang, date: String): Week? =
        weeksOf(lang).firstOrNull { w -> w.days.any { it.date == date } }

    fun block(ref: BlockRef): Block? = day(ref.lang, ref.date)?.blocks?.firstOrNull { it.id == ref.blockId }

    /** Todas as datas com conteúdo, dos dois idiomas, em ordem. */
    val dates: List<String> by lazy {
        weeks.flatMap { w -> w.days.map { it.date } }.distinct().sorted()
    }

    /**
     * A data que "Hoje" deve abrir: hoje, se houver lição; senão a próxima data com lição
     * (prévia antes do início); senão a última.
     */
    fun focusDate(today: LocalDate = LocalDate.now()): String {
        val t = today.toString()
        if (t in dates) return t
        return dates.firstOrNull { it > t } ?: dates.lastOrNull() ?: t
    }

    companion object {
        fun load(context: Context): Library {
            val files = context.assets.list("")?.filter { it.endsWith(".json") && it.contains("week") } ?: emptyList()
            val weeks = files.mapNotNull { name ->
                runCatching {
                    val text = context.assets.open(name).bufferedReader().use { it.readText() }
                    AppJson.decodeFromString(Week.serializer(), text)
                }.getOrNull()
            }
            return Library(weeks)
        }
    }
}
