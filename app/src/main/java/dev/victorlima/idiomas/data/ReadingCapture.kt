package dev.victorlima.idiomas.data

/**
 * Palavras guardadas durante uma leitura real (Reddit, notícias, um livro):
 * você seleciona o texto em qualquer app, escolhe a palavra e escreve o seu palpite.
 * O cartão leva a frase onde ela apareceu; o significado é conferido depois, na revisão.
 */
object ReadingCapture {
    private val deWords = setOf(
        "der", "die", "das", "und", "ist", "nicht", "ich", "ein", "eine", "zu", "mit", "auf", "für", "sich", "auch",
        "es", "wir", "sie", "aber", "noch", "wie", "dass", "oder", "bei", "von", "nach", "mir", "mich", "habe", "hat", "sind", "wird", "kann",
    )
    private val enWords = setOf(
        "the", "and", "is", "not", "to", "of", "a", "an", "in", "that", "it", "for", "on", "with", "you", "this", "but", "are", "was",
        "have", "be", "they", "what", "just", "my", "i", "do", "if", "so", "can", "would", "there",
    )

    /** Palpite do idioma pelo texto: trema e ß, ou as palavras mais comuns de cada um. */
    fun guessLang(text: String, fallback: Lang = Lang.DE): Lang {
        if (text.any { it in "äöüßÄÖÜ" }) return Lang.DE
        val words = tokens(text).map { it.lowercase() }
        val de = words.count { it in deWords }
        val en = words.count { it in enWords }
        return when {
            de > en -> Lang.DE
            en > de -> Lang.EN
            else -> fallback
        }
    }

    /** Palavras do texto, sem pontuação nas pontas. Mantém hífens e apóstrofos de dentro. */
    fun tokens(text: String): List<String> =
        text.split(Regex("\\s+"))
            .map { it.trim { c -> !c.isLetterOrDigit() } }
            .filter { it.any(Char::isLetter) }

    /** Um trecho curto (até 3 palavras) já é a palavra que você quer guardar. */
    fun isWord(text: String) = tokens(text).size in 1..3

    /** A frase do texto que contém [word]; o texto inteiro se não der para separar. Limita a 300 caracteres. */
    fun sentenceAround(text: String, word: String): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        val sentences = clean.split(Regex("(?<=[.!?…])\\s+"))
        val hit = sentences.firstOrNull { s -> tokens(s).any { it.equals(word, ignoreCase = true) } }
            ?: sentences.firstOrNull { it.contains(word, ignoreCase = true) }
            ?: clean
        return if (hit.length <= 300) hit else {
            val i = hit.indexOf(word, ignoreCase = true).coerceAtLeast(0)
            val start = (i - 140).coerceAtLeast(0)
            val end = (i + word.length + 140).coerceAtMost(hit.length)
            (if (start > 0) "…" else "") + hit.substring(start, end).trim() + (if (end < hit.length) "…" else "")
        }
    }

    fun card(lang: Lang, word: String, context: String, guess: String, today: String, now: Long): CustomCard =
        CustomCard(
            id = "${lang.code}|read|$now",
            lang = lang.code,
            front = word.trim(),
            back = guess.trim(),
            added = today,
            context = context.trim(),
            guess = guess.trim(),
            source = CustomCard.READING,
            checked = false,
        )

    /** Já existe um cartão com essa palavra (frente igual, sem diferenciar maiúsculas)? */
    fun exists(p: Progress, lang: Lang, word: String): Boolean =
        p.customCards.any { it.lang == lang.code && it.front.equals(word.trim(), ignoreCase = true) }

    /** Palavras por leitura: 5 em janeiro de 2027 (começo), 8 depois. */
    fun maxWords(date: String): Int = if (date < "2027-02-01") 5 else 8

    /** O texto separado em frases e, em cada frase, as palavras (para tocar e escolher). */
    fun sentences(text: String): List<String> =
        text.replace(Regex("[ \\t]+"), " ")
            .split(Regex("(?<=[.!?…])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    /** Resultado de uma leitura: o que guardar. [score] é null quando foi só uma palavra solta. */
    data class Result(
        val lang: Lang,
        val text: String,
        val url: String,
        val guess: String,
        val score: Int?,
        /** Palavra, frase onde apareceu e o seu palpite para ela. */
        val words: List<Triple<String, String, String>>,
        val block: String = "",
    )

    /** Junta os cartões novos (sem repetir palavra já guardada) e o registro da leitura. */
    fun save(p: Progress, r: Result, today: String, now: Long): Progress {
        var added = 0
        val cards = r.words.mapNotNull { (w, ctx, g) ->
            if (exists(p, r.lang, w)) null else card(r.lang, w, ctx, g, today, now + added++)
        }.distinctBy { it.front.lowercase() }
        val log = r.score?.let {
            ReadingLog(
                date = today, lang = r.lang.code, excerpt = r.text.replace(Regex("\\s+"), " ").take(160),
                url = r.url, guess = r.guess.trim(), score = it.coerceIn(0, 3), words = r.words.map { w -> w.first }, block = r.block,
            )
        }
        return p.copy(customCards = p.customCards + cards, readings = if (log != null) p.readings + log else p.readings)
    }

    /** Média das notas dos palpites entre [from] e [to] (inclusive), e quantas leituras. */
    fun average(p: Progress, lang: Lang, from: String, to: String): Pair<Double, Int>? {
        val list = p.readings.filter { it.lang == lang.code && it.date >= from && it.date <= to }
        if (list.isEmpty()) return null
        return list.map { it.score }.average() to list.size
    }
}
