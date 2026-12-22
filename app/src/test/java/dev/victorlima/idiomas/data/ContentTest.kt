package dev.victorlima.idiomas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Confere que todas as lições e baralhos em /content abrem no app e não têm ids repetidos. */
class ContentTest {
    private val dir = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "content") }.first { it.isDirectory }

    @Test fun everyWeekParses() {
        val files = dir.listFiles { f -> f.name.endsWith(".json") && "week" in f.name }.orEmpty()
        assertTrue("nenhuma semana encontrada", files.isNotEmpty())
        files.forEach { f ->
            val w = AppJson.decodeFromString(Week.serializer(), f.readText())
            val ids = w.days.flatMap { d -> d.blocks.map { "${d.date}/${it.id}" } }
            assertEquals("ids de bloco repetidos em ${f.name}", ids.size, ids.toSet().size)
            val exerciseIds = w.days.flatMap { d -> d.blocks.flatMap { b -> b.parts.mapNotNull { p -> exerciseId(p) } } }
            assertEquals("ids de exercício repetidos em ${f.name}", exerciseIds.size, exerciseIds.toSet().size)
        }
    }

    @Test fun everyDeckParses() {
        File(dir, "decks").listFiles { f -> f.name.endsWith(".json") }.orEmpty().forEach { f ->
            val d = AppJson.decodeFromString(DeckFile.serializer(), f.readText())
            assertTrue("${f.name} sem cartões", d.cards.isNotEmpty())
        }
    }

    private fun exerciseId(p: Part): String? = when (p) {
        is FillPart -> p.id
        is ChoicePart -> p.id
        is DictationPart -> p.id
        is WritePart -> p.id
        is FormPart -> p.id
        is NumbersPart -> p.id
        is TimerPart -> p.id
        else -> null
    }
}
