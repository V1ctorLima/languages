package dev.victorlima.idiomas.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.dataStore by preferencesDataStore(name = "progress")
private val KEY = stringPreferencesKey("state")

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
)

class ProgressStore(private val context: Context) {
    val progress: Flow<Progress> = context.dataStore.data.map { prefs ->
        prefs[KEY]?.let { runCatching { AppJson.decodeFromString(Progress.serializer(), it) }.getOrNull() } ?: Progress()
    }

    suspend fun update(transform: (Progress) -> Progress) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY]?.let { runCatching { AppJson.decodeFromString(Progress.serializer(), it) }.getOrNull() } ?: Progress()
            prefs[KEY] = AppJson.encodeToString(Progress.serializer(), transform(current))
        }
    }
}
