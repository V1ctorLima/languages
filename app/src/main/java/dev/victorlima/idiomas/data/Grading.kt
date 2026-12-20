package dev.victorlima.idiomas.data

import java.text.Normalizer

object Grading {
    /** Normaliza para comparar sem punição por maiúsculas, pontuação ou ä/ae. */
    fun norm(s: String): String = s.lowercase()
        .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
        .replace(Regex("[.,!?;:\"'’]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    /** Para ditado de números, preços e horas: 3.90 = 3,90; 7h30 = 7:30. */
    fun normNumber(s: String): String = s.replace(Regex("\\s"), "")
        .replace(Regex("[./]"), ",")
        .replaceFirst("h", ":")

    fun isCorrect(answer: String, accepted: List<String>): Boolean {
        val a = norm(answer)
        if (a.isEmpty()) return false
        return accepted.any { norm(it) == a }
    }

    fun isCorrectNumber(answer: String, accepted: List<String>): Boolean {
        val a = normNumber(answer)
        if (a.isEmpty()) return false
        return accepted.any { normNumber(it) == a }
    }

    /** Diferenças só de acento/trema contam como "quase". */
    fun isAlmost(answer: String, accepted: List<String>): Boolean {
        fun strip(x: String) = Normalizer.normalize(norm(x), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        val a = strip(answer)
        return a.isNotEmpty() && accepted.any { strip(it) == a }
    }

    private fun phrase(w: String) = w.trim().split(" ").joinToString("\\s+") { Regex.escape(it) }

    fun wordCount(t: String): Int = Regex("\\S+").findAll(t.trim()).count()

    /** Palavras-alvo usadas no texto. */
    fun hits(text: String, words: List<String>): List<String> = words.filter { w ->
        Regex("\\b" + phrase(w) + "\\w*\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)
    }

    /** Palavras genéricas e quantas vezes aparecem. */
    fun genericHits(text: String, words: List<String>): List<Pair<String, Int>> = words.mapNotNull { g ->
        val n = Regex("\\b" + phrase(g) + "\\b", RegexOption.IGNORE_CASE).findAll(text).count()
        if (n > 0) g to n else null
    }
}
