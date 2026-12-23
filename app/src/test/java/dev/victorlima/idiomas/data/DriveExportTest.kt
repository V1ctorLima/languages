package dev.victorlima.idiomas.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DriveExportTest {
    private val today = LocalDate.parse("2027-01-06")
    private val audio: (String) -> Boolean = { it.endsWith("desloc") }
    private val minutesOf: (String) -> Int = { 20 }

    @Test fun sixtyDaysEndingToday() {
        val s = DriveExport.build(Progress(), today, "x", audio, minutesOf)
        assertEquals(60, s.dias.size)
        assertEquals("2027-01-06", s.dias.last().date)
        assertEquals(listOf("alemao", "ingles"), s.dias.last().idiomas.map { it.idioma })
    }

    @Test fun splitsByLanguage() {
        val p = Progress(
            done = mapOf("de/2027-01-06/desloc" to "2027-01-06", "en/2027-01-06/alm" to "2027-01-06"),
            reviewSeconds = mapOf("2027-01-06" to 660),
            minutes = mapOf("2027-01-06" to 51),
            byLang = mapOf(
                "2027-01-06|de" to LangDay(minutes = 31, reviewSeconds = 660),
                "2027-01-06|en" to LangDay(minutes = 20),
            ),
        )
        val d = DriveExport.build(p, today, "x", audio, minutesOf).dias.last()
        assertTrue(d.minimo)
        assertFalse(d.cheio)
        val (de, en) = d.idiomas
        assertEquals(31, de.minutos); assertEquals(11, de.minutos_cartoes); assertTrue(de.audio); assertEquals(1, de.licoes)
        assertEquals(20, en.minutos); assertEquals(0, en.minutos_cartoes); assertFalse(en.audio); assertEquals(1, en.licoes)
    }

    @Test fun oldDaysUseLessonMinutes() {
        val p = Progress(done = mapOf("en/2027-01-05/alm" to "2027-01-05"))
        val d = DriveExport.build(p, today, "x", audio, minutesOf).dias.first { it.date == "2027-01-05" }
        assertEquals(20, d.idiomas[1].minutos)
        assertEquals(0, d.idiomas[0].minutos)
    }

    @Test fun jsonHasAgreedKeys() {
        val json = DriveExport.json(DriveExport.build(Progress(), today, "2027-01-06T08:00Z", audio, minutesOf))
        val o = Json.parseToJsonElement(json).jsonObject
        assertEquals(setOf("streak", "folgas", "atualizado_em", "dias"), o.keys)
        val day = o["dias"]!!.jsonArray.first().jsonObject
        assertEquals(setOf("date", "minimo", "cheio", "idiomas"), day.keys)
        assertEquals(setOf("idioma", "minutos", "minutos_cartoes", "audio", "licoes"), day["idiomas"]!!.jsonArray.first().jsonObject.keys)
    }

    @Test fun fingerprintIgnoresTimestamp() {
        val a = DriveExport.build(Progress(), today, "a", audio, minutesOf)
        assertEquals(DriveExport.fingerprint(a), DriveExport.fingerprint(a.copy(atualizado_em = "b")))
    }
}
