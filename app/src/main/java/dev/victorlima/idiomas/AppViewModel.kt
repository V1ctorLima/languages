package dev.victorlima.idiomas

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.victorlima.idiomas.audio.Speaker
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.Card
import dev.victorlima.idiomas.data.CustomCard
import dev.victorlima.idiomas.data.Deck
import dev.victorlima.idiomas.data.Rating
import dev.victorlima.idiomas.data.Srs
import dev.victorlima.idiomas.data.GradeEntry
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Library
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.ProgressStore
import dev.victorlima.idiomas.data.Score
import dev.victorlima.idiomas.data.Settings
import dev.victorlima.idiomas.data.AppJson
import dev.victorlima.idiomas.data.AudioPart
import dev.victorlima.idiomas.data.VocabPart
import dev.victorlima.idiomas.data.Habit
import dev.victorlima.idiomas.data.SecretStore
import dev.victorlima.idiomas.data.addLang
import dev.victorlima.idiomas.sync.DriveSync
import dev.victorlima.idiomas.sync.SiteSync
import dev.victorlima.idiomas.reminders.Reminders
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val library: Library = Library.load(app)
    private val store = ProgressStore(app)
    val speaker = Speaker(app)
    val deck = Deck(library, Deck.loadFiles(app))

    val progress: StateFlow<Progress> =
        store.progress.stateIn(viewModelScope, SharingStarted.Eagerly, Progress())

    /** Posição e acertos de cada bloco de exercícios enquanto o app está aberto. */
    val practiceState = mutableMapOf<String, Pair<Int, List<Boolean>>>()

    private val secrets = SecretStore(app)
    private val _apiKey = MutableStateFlow(runCatching { secrets.get("anthropic") }.getOrDefault(""))
    /** Chave da API do Claude, guardada cifrada só neste aparelho. */
    val apiKey: StateFlow<String> = _apiKey

    fun setApiKey(value: String) {
        _apiKey.value = value.trim()
        runCatching { secrets.set("anthropic", value.trim()) }
    }

    init {
        // A voz e a velocidade escolhidas nas configurações valem para todo o app.
        viewModelScope.launch {
            progress.collect { p ->
                speaker.preferredVoices = p.settings.voices
                speaker.baseRate = p.settings.speechRate
            }
        }
        // Lembretes: reagenda quando liga, desliga ou muda horário.
        viewModelScope.launch {
            progress.drop(1).map { it.settings.reminders to it.settings.reminderTimes }.distinctUntilChanged().collect { (on, times) ->
                Reminders.schedule(app, on, times)
            }
        }
        // Drive: depois de estudar, envia o resumo alguns minutos depois da última mudança.
        viewModelScope.launch {
            progress.drop(1).map { listOf(it.done, it.minutes, it.byLang, it.reviewSeconds, it.shadowing, it.settings.dailyGoal) }
                .distinctUntilChanged().collect { DriveSync.scheduleSoon(app) }
        }
        if (DriveSync.isEnabled(app)) DriveSync.scheduleDaily(app)
        // Site: cada mudança no progresso vai para o servidor de casa pouco depois.
        viewModelScope.launch { progress.drop(1).collect { SiteSync.scheduleSoon(app) } }
        // Migra a chave antiga (que ficava no progresso) para o cofre.
        viewModelScope.launch {
            val old = store.snapshot().settings.apiKey
            if (old.isNotBlank()) {
                if (_apiKey.value.isBlank()) setApiKey(old)
                store.update { it.copy(settings = it.settings.copy(apiKey = "")) }
            }
        }
    }

    /** Tema e palavras-alvo da conversa: vêm da semana atual do idioma. */
    fun conversationSetup(lang: Lang): Pair<String, List<String>> {
        val date = library.focusDate()
        val week = library.weekOf(lang, date) ?: library.weeksOf(lang).firstOrNull()
        val theme = week?.theme?.removePrefix("Tema: ")?.substringBefore(". ")?.trim()?.ifBlank { null } ?: week?.title ?: ""
        val fromWeek = week?.targetWords.orEmpty().ifEmpty {
            week?.days.orEmpty().flatMap { d -> d.blocks.flatMap { b -> b.parts.filterIsInstance<VocabPart>().flatMap { v -> v.items.map { it.term } } } }
        }
        val seed = LocalDate.now().toEpochDay()
        return theme to fromWeek.distinct().shuffled(java.util.Random(seed)).take(8)
    }

    /** Guarda o resultado da conversa (fica no app, não vai para o notas.json) e transforma as correções em cartões. */
    fun saveConversation(lang: Lang, percent: Int, minutes: Int, corrections: List<Pair<String, String>>) {
        val today = LocalDate.now().toString()
        update { p ->
            val cards = corrections.mapIndexed { i, (front, back) ->
                CustomCard("${lang.code}|custom|${System.currentTimeMillis()}-$i", lang.code, front.trim(), back.trim(), today)
            }
            val entry = GradeEntry(
                data = today, idioma = if (lang == Lang.DE) "alemao" else "ingles", tipo = "conversa", habilidade = "fala",
                nota = percent, obs = "Conversa com o Claude",
            )
            p.copy(
                customCards = p.customCards + cards,
                grades = p.grades + entry,
                minutes = if (minutes > 0) p.minutes + (today to ((p.minutes[today] ?: 0) + minutes)) else p.minutes,
            ).addLang(today, lang) { it.copy(minutes = it.minutes + minutes.coerceAtLeast(0)) }
        }
    }

    /** Tarefa de áudio: bloco com uma parte de áudio (escuta, shadowing). */
    fun isAudioBlock(key: String): Boolean =
        BlockRef.parse(key)?.let { library.block(it) }?.parts?.any { it is AudioPart } == true

    fun habitDay(date: String = LocalDate.now().toString()): Habit.Day = Habit.day(progress.value, date, ::isAudioBlock)

    fun streak(): Habit.Streak = Habit.streak(progress.value, LocalDate.now(), ::isAudioBlock)

    /** Soma o tempo passado revisando cartões (conta para o dia mínimo e para os minutos do dia). */
    fun addReviewTime(seconds: Int, lang: Lang) {
        if (seconds <= 0) return
        val today = LocalDate.now().toString()
        update { p ->
            val before = p.reviewSeconds[today] ?: 0
            val after = before + seconds
            val addMin = after / 60 - before / 60
            p.copy(
                reviewSeconds = p.reviewSeconds + (today to after),
                minutes = if (addMin > 0) p.minutes + (today to ((p.minutes[today] ?: 0) + addMin)) else p.minutes,
            ).addLang(today, lang) {
                val s = it.reviewSeconds + seconds
                it.copy(reviewSeconds = s, minutes = it.minutes + (s / 60 - it.reviewSeconds / 60))
            }
        }
    }

    private fun update(t: (Progress) -> Progress) {
        viewModelScope.launch { store.update(t) }
    }

    fun updateSettings(t: (Settings) -> Settings) = update { it.copy(settings = t(it.settings)) }

    /** Todo o progresso e as configurações, em JSON, para backup. */
    fun exportJson(): String = progress.value.let { p ->
        AppJson.encodeToString(Progress.serializer(), p.copy(settings = p.settings.copy(apiKey = "")))
    }

    /** Restaura um backup. Devolve false se o arquivo não for um backup válido. */
    suspend fun importJson(json: String): Boolean {
        val p = runCatching { AppJson.decodeFromString(Progress.serializer(), json) }.getOrNull() ?: return false
        store.replace(p.copy(settings = p.settings.copy(apiKey = progress.value.settings.apiKey)))
        return true
    }

    /** Apaga o progresso, mas mantém as configurações. */
    fun resetProgress() {
        val keep = progress.value.settings
        viewModelScope.launch { store.replace(Progress(settings = keep)) }
    }

    fun setDone(ref: BlockRef, done: Boolean) {
        val today = LocalDate.now().toString()
        val minutes = library.block(ref)?.minutes ?: 0
        update { p ->
            val was = ref.key in p.done
            if (was == done) return@update p
            val m = (p.minutes[today] ?: 0) + if (done) minutes else -minutes
            p.copy(
                done = if (done) p.done + (ref.key to today) else p.done - ref.key,
                minutes = p.minutes + (today to m.coerceAtLeast(0)),
            ).addLang(today, ref.lang) { it.copy(minutes = (it.minutes + if (done) minutes else -minutes).coerceAtLeast(0)) }
        }
    }

    fun setAnswer(key: String, value: String) = update { it.copy(answers = it.answers + (key to value)) }

    fun setText(id: String, value: String) = update { it.copy(texts = it.texts + (id to value)) }

    fun setScore(id: String, score: Score) = update { it.copy(scores = it.scores + (id to score)) }

    fun resetExercise(id: String, itemCount: Int) = update { p ->
        p.copy(
            scores = p.scores - id,
            answers = p.answers - (0 until itemCount).map { "$id-$it" }.toSet(),
        )
    }

    fun saveGrades(entries: List<GradeEntry>) = update { p ->
        val keys = entries.map { Triple(it.data, it.idioma, it.habilidade) }.toSet()
        p.copy(grades = p.grades.filterNot { Triple(it.data, it.idioma, it.habilidade) in keys } + entries)
    }

    /** Registra a resposta a um cartão e agenda a próxima revisão. */
    fun rate(card: Card, rating: Rating) {
        val now = System.currentTimeMillis()
        val today = LocalDate.now().toString()
        update { p ->
            val old = p.cards[card.id]
            val next = Srs.schedule(old, rating, now, today)
            val key = "$today|${card.lang.code}"
            p.copy(
                cards = p.cards + (card.id to next),
                newIntroduced = if (old == null) p.newIntroduced + (key to ((p.newIntroduced[key] ?: 0) + 1)) else p.newIntroduced,
            )
        }
    }

    fun unlock(blockKey: String) = update { p -> if (blockKey in p.unlocked) p else p.copy(unlocked = p.unlocked + blockKey) }

    fun addCard(lang: Lang, front: String, back: String) = update { p ->
        val id = "${lang.code}|custom|${System.currentTimeMillis()}"
        p.copy(customCards = p.customCards + CustomCard(id, lang.code, front.trim(), back.trim(), LocalDate.now().toString()))
    }

    /** Leitura real: cartões das palavras escolhidas e o registro do palpite. */
    fun saveReading(r: dev.victorlima.idiomas.data.ReadingCapture.Result) = update { p ->
        dev.victorlima.idiomas.data.ReadingCapture.save(p, r, LocalDate.now().toString(), System.currentTimeMillis())
    }

    /** Grava o significado conferido de um cartão da leitura (mantém o seu palpite guardado). */
    fun setMeaning(id: String, meaning: String, note: String = "") = update { p ->
        p.copy(customCards = p.customCards.map { if (it.id == id) it.copy(back = meaning.trim(), note = note.trim(), checked = true) else it })
    }

    /** Pergunta ao Claude o sentido da palavra na frase. Lança CoachException com uma mensagem pronta. */
    suspend fun lookUpMeaning(card: Card): dev.victorlima.idiomas.ai.Meaning {
        val key = apiKey.value
        if (key.isBlank()) throw dev.victorlima.idiomas.ai.CoachException("Sem chave da API do Claude em Configurações.")
        val coach = dev.victorlima.idiomas.ai.ClaudeCoach(key, dev.victorlima.idiomas.ai.CoachModel.of(progress.value.settings.coachModel))
        val m = coach.meaning(card.lang, card.front, card.context.orEmpty(), card.guess.orEmpty())
        val back = if (m.lemma.isNotBlank() && !m.lemma.equals(card.front, ignoreCase = true)) "${m.lemma} · ${m.meaning}" else m.meaning
        setMeaning(card.id, back, m.note)
        return m
    }

    fun deleteCard(id: String) = update { p ->
        p.copy(customCards = p.customCards.filterNot { it.id == id }, cards = p.cards - id)
    }

    fun setNewPerDay(lang: Lang, n: Int) = update { it.copy(newPerDay = it.newPerDay + (lang.code to n.coerceIn(0, 100))) }

    fun addShadowing(seconds: Int, lang: Lang) {
        val today = LocalDate.now().toString()
        val m = (seconds + 30) / 60
        if (m <= 0) return
        update {
            it.copy(shadowing = it.shadowing + (today to ((it.shadowing[today] ?: 0) + m)), minutes = it.minutes + (today to ((it.minutes[today] ?: 0) + m)))
                .addLang(today, lang) { d -> d.copy(minutes = d.minutes + m, shadowMinutes = d.shadowMinutes + m) }
        }
    }

    fun ttsTag(lang: Lang): String = library.weeksOf(lang).firstOrNull()?.tts ?: if (lang == Lang.DE) "de-DE" else "en-GB"

    override fun onCleared() {
        speaker.shutdown()
    }
}
