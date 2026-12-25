package dev.victorlima.idiomas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingCaptureTest {
    private val post = "Wie findet ihr eure Wohnung? Ich habe gestern endlich eine Zusage bekommen! Die Miete ist aber ziemlich hoch."

    @Test fun guessesLanguage() {
        assertEquals(Lang.DE, ReadingCapture.guessLang(post))
        assertEquals(Lang.EN, ReadingCapture.guessLang("What do you think about the new rules? I just can't see the point."))
        assertEquals(Lang.DE, ReadingCapture.guessLang("Straße"))
    }

    @Test fun shortSelectionIsAWord() {
        assertTrue(ReadingCapture.isWord("Zusage,"))
        assertFalse(ReadingCapture.isWord(post))
        assertEquals(listOf("Zusage"), ReadingCapture.tokens("„Zusage“!"))
    }

    @Test fun findsSentenceOfWord() {
        assertEquals("Ich habe gestern endlich eine Zusage bekommen!", ReadingCapture.sentenceAround(post, "Zusage"))
        assertEquals(3, ReadingCapture.sentences(post).size)
    }

    @Test fun savesCardsAndLogWithoutDuplicates() {
        val r = ReadingCapture.Result(
            Lang.DE, post, "https://reddit.com/r/de/x", "Alguém conseguiu um apartamento caro", 2,
            listOf(Triple("Zusage", "Ich habe gestern endlich eine Zusage bekommen!", ""), Triple("ziemlich", "Die Miete ist aber ziemlich hoch.", "bem")),
        )
        val p = ReadingCapture.save(Progress(), r, "2027-01-09", 1000L)
        assertEquals(2, p.customCards.size)
        val c = p.customCards.first()
        assertEquals(CustomCard.READING, c.source)
        assertFalse(c.checked)
        assertEquals("Ich habe gestern endlich eine Zusage bekommen!", c.context)
        assertEquals(1, p.readings.size)
        assertEquals(2, p.readings.first().score)
        // De novo: não repete as palavras, mas registra a leitura.
        val again = ReadingCapture.save(p, r, "2027-01-09", 2000L)
        assertEquals(2, again.customCards.size)
        assertEquals(2, again.readings.size)
    }

    @Test fun singleWordHasNoLog() {
        val r = ReadingCapture.Result(Lang.DE, "", "", "", null, listOf(Triple("Miete", "", "aluguel")))
        val p = ReadingCapture.save(Progress(), r, "2027-01-09", 1L)
        assertEquals("aluguel", p.customCards.single().back)
        assertTrue(p.readings.isEmpty())
    }

    @Test fun averageAndLimits() {
        val p = Progress(readings = listOf(
            ReadingLog("2027-01-04", "de", "a", score = 1),
            ReadingLog("2027-01-09", "de", "b", score = 3),
            ReadingLog("2027-01-09", "en", "c", score = 0),
        ))
        assertEquals(2.0 to 2, ReadingCapture.average(p, Lang.DE, "2027-01-04", "2027-01-10"))
        assertNull(ReadingCapture.average(p, Lang.DE, "2027-01-11", "2027-01-17"))
        assertEquals(5, ReadingCapture.maxWords("2027-01-30"))
        assertEquals(8, ReadingCapture.maxWords("2027-02-01"))
    }

    @Test fun readingDeckIsSeparate() {
        val p = ReadingCapture.save(Progress(), ReadingCapture.Result(Lang.DE, "", "", "", null, listOf(Triple("Miete", "Die Miete ist hoch.", ""))), "2027-01-09", 1L)
        val deck = Deck(Library(emptyList()), emptyList())
        val d = deck.decks(Lang.DE, p).single { it.id == "read-de" }
        val card = d.cards.single()
        assertTrue(card.unchecked)
        assertEquals("Die Miete ist hoch.", card.context)
    }
}
