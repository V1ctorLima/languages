package dev.victorlima.idiomas.data

import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** O app e o site têm que juntar o progresso e agendar os cartões do mesmo jeito: os casos são os mesmos. */
class ProgressMergeTest {
    @Serializable
    data class MergeCase(val name: String, val base: Progress?, val local: Progress, val remote: Progress?, val expected: Progress)

    @Serializable
    data class SrsCase(val state: CardState?, val rating: Rating, val next: CardState)

    @Serializable
    data class SrsCases(val now: Long, val today: String, val cases: List<SrsCase>)

    private inline fun <reified T> cases(name: String): T = AppJson.decodeFromString(File("../web/tests/$name").readText())

    @Test fun mergesLikeTheSite() {
        for (c in cases<List<MergeCase>>("merge-cases.json")) assertEquals(c.name, c.expected, ProgressMerge.merge(c.base, c.local, c.remote))
    }

    @Test fun schedulesLikeTheSite() {
        val all = cases<SrsCases>("srs-cases.json")
        for (c in all.cases) assertEquals(c.next, Srs.schedule(c.state, c.rating, all.now, all.today))
    }

    private fun minutes(n: Int) = Progress(minutes = mapOf("d" to n))

    @Test fun lostReplyIsNotCountedTwice() {
        // Enviou 10 min, o servidor gravou, a resposta se perdeu e você estudou mais 3.
        val state = SyncState(minutes(13), SyncMeta("s", null, PendingSync("id-1", minutes(10), minutes(10))))
        val settled = state.settle(RemoteState("s", 1, listOf("id-1"), minutes(10).sharedJson()))
        assertEquals(minutes(10), settled.meta.base)
        assertNull(settled.meta.pending)
        assertEquals(minutes(13), ProgressMerge.merge(settled.meta.base, settled.progress.shared(), minutes(10)))
    }

    @Test fun otherServerDropsTheBase() {
        val state = SyncState(minutes(10), SyncMeta("old", minutes(10), null))
        assertNull(state.settle(RemoteState("new", 0)).meta.base)
    }

    @Test fun deviceSettingsStayOnTheDevice() {
        val local = Progress(settings = Settings(name = "A", dailyGoal = 60, reminders = true, voices = mapOf("de" to "x")))
        val merged = Progress(settings = Settings(name = "B", dailyGoal = 90))
        val next = SyncState(local, SyncMeta()).adopt(local.shared(), merged, "s").progress.settings
        assertEquals(local.settings.copy(name = "B", dailyGoal = 90), next)
        assertEquals(setOf("name", "dailyGoal"), (local.sharedJson()["settings"] as Map<*, *>).keys)
    }

    @Test fun documentSurvivesTheRoundTrip() {
        val p = Progress(done = mapOf("k" to "d"), cards = mapOf("c" to CardState(interval = 1.0)), unlocked = setOf("k"), readings = listOf(ReadingLog("d", "de", "x")))
        assertEquals(p, RemoteState("s", 1, doc = p.sharedJson()).progress())
    }
}
