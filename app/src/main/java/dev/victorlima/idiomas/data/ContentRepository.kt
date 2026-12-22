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

    companion object {
        /** Lê uma chave "idioma/data/bloco"; null se vier vazia ou malformada. */
        fun parse(key: String): BlockRef? {
            val p = key.split('/')
            if (p.size != 3) return null
            val lang = Lang.entries.firstOrNull { it.code == p[0] } ?: return null
            return BlockRef(lang, p[1], p[2])
        }
    }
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

    /** Começo do texto, para dar um nome único a cada áudio. */
    private fun opening(text: String): String {
        val words = text.trimStart('—', ' ').split(Regex("\\s+"))
        return if (words.size <= 6) words.joinToString(" ") else words.take(6).joinToString(" ") + "…"
    }

    /** Textos para shadowing: todos os áudios das lições, com o título da tarefa de onde vêm. */
    fun shadowTexts(lang: Lang): List<ShadowText> = weeksOf(lang).flatMap { w ->
        w.days.flatMap { d ->
            d.blocks.flatMap { b ->
                b.parts.filterIsInstance<AudioPart>().map { a ->
                    ShadowText(
                        id = "${lang.code}-" + Integer.toHexString(a.text.hashCode()),
                        lang = lang,
                        title = opening(a.text),
                        subtitle = "Semana ${w.week} · ${d.label} ${d.date.takeLast(2).trimStart('0')}/${d.date.substring(5, 7).trimStart('0')} · " +
                            b.title.substringAfter(": ").ifBlank { b.title },
                        text = a.text,
                        translation = a.translation,
                    )
                }
            }
        }
    }.distinctBy { it.id }

    fun shadowText(id: String): ShadowText? = Lang.entries.flatMap { shadowTexts(it) }.firstOrNull { it.id == id }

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

data class ShadowText(
    val id: String,
    val lang: Lang,
    val title: String,
    val subtitle: String,
    val text: String,
    val translation: String?,
) {
    /** Frases do texto, para praticar uma de cada vez. */
    val sentences: List<String> by lazy {
        Regex("(?<=[.!?])\\s+(?=[A-ZÄÖÜ—\"„])").split(text.trim()).map { it.trim().removePrefix("—").trim() }.filter { it.isNotEmpty() }
    }
}
