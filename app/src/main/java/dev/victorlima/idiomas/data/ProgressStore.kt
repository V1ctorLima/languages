package dev.victorlima.idiomas.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.dataStore by preferencesDataStore(name = "progress")
private val KEY = stringPreferencesKey("state")
private val SYNC_KEY = stringPreferencesKey("sync")

/** Resultado de um conjunto de exercícios. */
@Serializable
data class Score(val correct: Int, val total: Int) {
    val percent: Int get() = if (total == 0) 0 else (100 * correct / total)
}

/** Uma linha no formato do notas.json do personal-stuff. */
@Serializable
data class GradeEntry(
    val data: String,
    val idioma: String,
    val tipo: String,
    val habilidade: String,
    val nota: Int,
    val nivel_estimado: String = "",
    val obs: String = "",
)

@Serializable
data class Progress(
    /** Chave do bloco (BlockRef.key) → data em que foi concluído (AAAA-MM-DD). */
    val done: Map<String, String> = emptyMap(),
    /** Respostas digitadas ou escolhidas, por id do item (ex.: "de1a-3"). */
    val answers: Map<String, String> = emptyMap(),
    /** Textos escritos, por id da parte de escrita. */
    val texts: Map<String, String> = emptyMap(),
    /** Resultado por id do conjunto de exercícios. */
    val scores: Map<String, Score> = emptyMap(),
    /** Minutos estudados por data. */
    val minutes: Map<String, Int> = emptyMap(),
    /** Notas salvas no histórico (para copiar para o notas.json). */
    val grades: List<GradeEntry> = emptyList(),
    /** Estado de cada cartão do baralho de revisão, por id do cartão. */
    val cards: Map<String, CardState> = emptyMap(),
    /** Cartões novos que entraram no baralho, por "data|idioma". */
    val newIntroduced: Map<String, Int> = emptyMap(),
    /** Blocos de lição cujas palavras já foram liberadas para a revisão. */
    val unlocked: Set<String> = emptySet(),
    /** Cartões criados por você. */
    val customCards: List<CustomCard> = emptyList(),
    /** Limite de cartões novos por dia, por idioma. */
    val newPerDay: Map<String, Int> = emptyMap(),
    /** Minutos de shadowing por data. */
    val shadowing: Map<String, Int> = emptyMap(),
    /** Segundos de revisão de cartões por data (para o dia mínimo). */
    val reviewSeconds: Map<String, Int> = emptyMap(),
    /** Leituras reais (posts do Reddit etc.): palpite e nota de 0 a 3. */
    val readings: List<ReadingLog> = emptyList(),
    /** Tempo por dia e idioma, chave "AAAA-MM-DD|de" (para o resumo no Drive). */
    val byLang: Map<String, LangDay> = emptyMap(),
    /** Suas preferências (tela de configurações). */
    val settings: Settings = Settings(),
)

/** Uma leitura real: o que você achou que o texto dizia e quanto acertou. */
@Serializable
data class ReadingLog(
    val date: String,
    val lang: String,
    /** Começo do texto, para reconhecer a leitura depois. */
    val excerpt: String,
    val url: String = "",
    val guess: String = "",
    /** 0 a 3: quanto o palpite acertou depois de traduzir. */
    val score: Int = 0,
    val words: List<String> = emptyList(),
    /** Bloco da lição em que foi feita, se foi. */
    val block: String = "",
)

/** O que foi feito num idioma num dia. */
@Serializable
data class LangDay(
    val minutes: Int = 0,
    val reviewSeconds: Int = 0,
    val shadowMinutes: Int = 0,
)

/** Soma ao dia e idioma de [date]. */
fun Progress.addLang(date: String, lang: Lang, t: (LangDay) -> LangDay): Progress {
    val key = "$date|${lang.code}"
    return copy(byLang = byLang + (key to t(byLang[key] ?: LangDay())))
}

/** Preferências do app. Ficam junto do progresso, então vão no backup. */
@Serializable
data class Settings(
    /** Como o app chama você. */
    val name: String = "",
    /** Meta de minutos por dia, mostrada no Hoje. */
    val dailyGoal: Int = 60,
    /** Voz escolhida por idioma (código do idioma → nome da voz do Android). */
    val voices: Map<String, String> = emptyMap(),
    /** Velocidade base da fala (multiplica as velocidades de cada tela). */
    val speechRate: Float = 1f,
    /** Vibração ao tocar e acertar. */
    val haptics: Boolean = true,
    /** Tocar o áudio sozinho ao virar um cartão. */
    val autoPlay: Boolean = true,
    /** Não é mais usado: a chave fica cifrada no SecretStore. Mantido para ler backups antigos. */
    val apiKey: String = "",
    /** Lembretes diários por momento do dia. */
    val reminders: Boolean = false,
    /** Modelo da conversa com o Claude (id da API). */
    val coachModel: String = "claude-opus-5-6",
    /** Horários dos lembretes, "HH:MM": café, almoço e noite. */
    val reminderTimes: List<String> = listOf("07:30", "12:30", "21:00"),
)

class ProgressStore(private val context: Context) {
    val progress: Flow<Progress> = context.dataStore.data.map { prefs ->
        prefs[KEY]?.let { runCatching { AppJson.decodeFromString(Progress.serializer(), it) }.getOrNull() } ?: Progress()
    }

    /** O progresso atual, uma vez (para lembretes, fora da tela). */
    suspend fun snapshot(): Progress = progress.first()

    suspend fun replace(p: Progress) {
        context.dataStore.edit { prefs -> prefs[KEY] = AppJson.encodeToString(Progress.serializer(), p) }
    }

    suspend fun update(transform: (Progress) -> Progress) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY]?.let { runCatching { AppJson.decodeFromString(Progress.serializer(), it) }.getOrNull() } ?: Progress()
            prefs[KEY] = AppJson.encodeToString(Progress.serializer(), transform(current))
        }
    }

    /** Muda o progresso e o estado da sincronização juntos, para nunca contar a mesma troca duas vezes. */
    suspend fun sync(transform: (SyncState) -> SyncState): SyncState {
        lateinit var result: SyncState
        context.dataStore.edit { prefs ->
            val before = SyncState(
                // Aqui um progresso ilegível é erro: seguir com um vazio apagaria o do servidor.
                prefs[KEY]?.let { AppJson.decodeFromString(Progress.serializer(), it) } ?: Progress(),
                prefs[SYNC_KEY]?.let { runCatching { AppJson.decodeFromString(SyncMeta.serializer(), it) }.getOrNull() } ?: SyncMeta(),
            )
            result = transform(before)
            if (result.progress != before.progress) prefs[KEY] = AppJson.encodeToString(Progress.serializer(), result.progress)
            if (result.meta != before.meta) prefs[SYNC_KEY] = AppJson.encodeToString(SyncMeta.serializer(), result.meta)
        }
        return result
    }
}
