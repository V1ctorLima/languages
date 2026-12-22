package dev.victorlima.idiomas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradingTest {
    @Test fun ignoresCaseAndPunctuation() = assertTrue(Grading.isCorrect("Wohne.", listOf("wohne")))

    @Test fun umlautSpellingsAreEqual() = assertTrue(Grading.isCorrect("heisst", listOf("heißt")))

    @Test fun emptyIsWrong() = assertFalse(Grading.isCorrect("  ", listOf("wohne")))

    @Test fun numbersAcceptCommaOrDot() = assertTrue(Grading.isCorrectNumber("3.90", listOf("3,90")))

    @Test fun wordCount() = assertEquals(4, Grading.wordCount(" Ich lerne heute Deutsch "))

    @Test fun blockRefRoundTrip() {
        val r = BlockRef(Lang.DE, "2027-01-04", "cafe")
        assertEquals(r, BlockRef.parse(r.key))
        assertNull(BlockRef.parse(""))
        assertNull(BlockRef.parse("xx/2027-01-04/cafe"))
    }

    @Test fun reviewOnlyBlock() {
        val review = Block(id = "cafe", `when` = "Café", minutes = 5, title = "Revisão", parts = listOf(TextPart("x"), ReviewPart()))
        val newWords = Block(id = "series", `when` = "Séries", minutes = 10, title = "Novas", parts = listOf(TextPart("x"), ReviewPart(newCards = true)))
        assertTrue(review.isReviewOnly())
        assertFalse(newWords.isReviewOnly())
    }
}
