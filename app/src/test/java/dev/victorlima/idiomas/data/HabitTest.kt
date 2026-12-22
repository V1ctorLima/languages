package dev.victorlima.idiomas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitTest {
    private val noAudio: (String) -> Boolean = { false }
    private val audio: (String) -> Boolean = { it.endsWith("desloc") }

    private fun minimum(vararg dates: String) = Progress(
        reviewSeconds = dates.associateWith { 600 },
        done = dates.associate { "de/$it/desloc" to it },
    )

    @Test fun minimumDayNeedsCardsAndAudio() {
        val p = Progress(reviewSeconds = mapOf("2027-01-04" to 600))
        assertFalse(Habit.day(p, "2027-01-04", audio).done)
        val p2 = p.copy(shadowing = mapOf("2027-01-04" to 3))
        assertTrue(Habit.day(p2, "2027-01-04", audio).minimum)
    }

    @Test fun fullDayByGoal() {
        val p = Progress(minutes = mapOf("2027-01-04" to 60))
        assertTrue(Habit.day(p, "2027-01-04", noAudio).full)
    }

    @Test fun streakCountsConsecutiveDays() {
        val p = minimum("2027-01-04", "2027-01-05", "2027-01-06")
        assertEquals(3, Habit.streak(p, LocalDate.parse("2027-01-06"), audio).days)
        // Hoje ainda não feito: a sequência de ontem continua valendo.
        assertEquals(3, Habit.streak(p, LocalDate.parse("2027-01-07"), audio).days)
    }

    @Test fun missedDayUsesFreeze() {
        val p = minimum("2027-01-04", "2027-01-06")
        val s = Habit.streak(p, LocalDate.parse("2027-01-06"), audio)
        assertEquals(2, s.days)
        assertEquals(1, s.freezesLeft)
        assertEquals(listOf("2027-01-05"), s.frozen)
    }

    @Test fun threeMissesInMonthBreak() {
        val p = minimum("2027-01-02", "2027-01-06", "2027-01-07")
        val s = Habit.streak(p, LocalDate.parse("2027-01-07"), audio)
        assertEquals(2, s.days)
        assertEquals(2, s.freezesLeft)
    }
}
