package dev.victorlima.idiomas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SrsTest {
    private val now = 1_000_000_000_000L
    private val day = 86_400_000L

    @Test fun newCardGoodGoesToSecondLearningStep() {
        val s = Srs.schedule(null, Rating.GOOD, now, "2027-01-04")
        assertEquals(CardPhase.LEARNING, s.phase)
        assertEquals(1, s.step)
        assertEquals(now + 10 * 60_000L, s.due)
    }

    @Test fun graduatesToReviewAfterLastStep() {
        val a = Srs.schedule(null, Rating.GOOD, now, "2027-01-04")
        val b = Srs.schedule(a, Rating.GOOD, now, "2027-01-04")
        assertEquals(CardPhase.REVIEW, b.phase)
        assertEquals(1.0, b.interval, 0.0)
    }

    @Test fun easyOnNewCardJumpsFourDays() {
        val s = Srs.schedule(null, Rating.EASY, now, "2027-01-04")
        assertEquals(CardPhase.REVIEW, s.phase)
        assertEquals(4.0, s.interval, 0.0)
        assertTrue(s.due >= now + 3 * day)
    }

    @Test fun lapseLowersEaseAndRelearns() {
        val review = CardState(phase = CardPhase.REVIEW, interval = 10.0, ease = 2.5)
        val s = Srs.schedule(review, Rating.AGAIN, now, "2027-01-20")
        assertEquals(CardPhase.RELEARNING, s.phase)
        assertEquals(2.3, s.ease, 1e-9)
        assertEquals(1, s.lapses)
    }

    @Test fun easeNeverBelowMinimum() {
        var s = CardState(phase = CardPhase.REVIEW, interval = 5.0, ease = 1.35)
        repeat(5) { s = Srs.schedule(s.copy(phase = CardPhase.REVIEW), Rating.AGAIN, now, "2027-01-20") }
        assertTrue(s.ease >= 1.3)
    }

    @Test fun goodReviewGrowsInterval() {
        val review = CardState(phase = CardPhase.REVIEW, interval = 10.0, ease = 2.5)
        val s = Srs.schedule(review, Rating.GOOD, now, "2027-01-20")
        assertEquals(25.0, s.interval, 1e-9)
    }
}
