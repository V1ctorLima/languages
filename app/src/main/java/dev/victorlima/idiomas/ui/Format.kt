package dev.victorlima.idiomas.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val PtBr: Locale = Locale.forLanguageTag("pt-BR")

fun fmtMinutes(m: Int): String = when {
    m >= 60 && m % 60 == 0 -> "${m / 60}h"
    m >= 60 -> "${m / 60}h${(m % 60).toString().padStart(2, '0')}"
    else -> "$m min"
}

fun String.cap(): String = replaceFirstChar { it.titlecase(PtBr) }

fun fmtLongDate(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PtBr)).cap()

fun fmtShortDate(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM", PtBr)).replace(".", "")

fun weekdayShort(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE", PtBr)).replace(".", "").cap()
