package dev.victorlima.idiomas.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.math.max

/**
 * Junta o progresso dos dois lados (app e site). A mesma regra existe em web/site/js/merge.js,
 * e as duas passam pelos mesmos casos: web/tests/merge-cases.json.
 *
 * base   = como estava na última sincronização (null na primeira vez)
 * local  = como está neste aparelho
 * remote = como está no servidor
 */
object ProgressMerge {
    fun merge(base: Progress?, local: Progress, remote: Progress?): Progress {
        if (remote == null) return local
        val first = base == null
        val b = base ?: Progress()
        fun counters(f: (Progress) -> Map<String, Int>) = counters(f(b), f(local), f(remote), first)
        fun <V : Any> map(f: (Progress) -> Map<String, V>, both: (V, V) -> V = { l, _ -> l }) = map(f(b), f(local), f(remote), both)
        fun <T : Any> list(f: (Progress) -> Collection<T>, id: (T) -> Any = { it }) = list(f(b), f(local), f(remote), id)
        return Progress(
            done = map({ it.done }),
            answers = map({ it.answers }),
            texts = map({ it.texts }) { l, r -> if (r.length > l.length) r else l },
            scores = map({ it.scores }),
            minutes = counters { it.minutes },
            grades = oneGradePerTest(list({ it.grades })),
            cards = map({ it.cards }) { l, r -> if (l.reps != r.reps) (if (l.reps > r.reps) l else r) else if (l.due >= r.due) l else r },
            newIntroduced = counters { it.newIntroduced },
            unlocked = list({ it.unlocked }).toSet(),
            customCards = list({ it.customCards }) { it.id },
            newPerDay = map({ it.newPerDay }),
            shadowing = counters { it.shadowing },
            reviewSeconds = counters { it.reviewSeconds },
            readings = list({ it.readings }),
            byLang = (remote.byLang.keys + local.byLang.keys).associateWith { k ->
                fun n(f: (LangDay) -> Int) = count(b.byLang[k]?.let(f) ?: 0, local.byLang[k]?.let(f) ?: 0, remote.byLang[k]?.let(f) ?: 0, first)
                LangDay(n { it.minutes }, n { it.reviewSeconds }, n { it.shadowMinutes })
            },
            settings = Settings(
                name = pick(b.settings.name, local.settings.name, remote.settings.name),
                dailyGoal = pick(b.settings.dailyGoal, local.settings.dailyGoal, remote.settings.dailyGoal),
            ),
        )
    }

    private fun <V> pick(b: V, l: V, r: V): V = if (l == b) r else l

    /** Vale quem mudou desde a base; se os dois mudaram, [both] decide. Apagar de um lado perde para mudar do outro. */
    private fun <K, V : Any> map(base: Map<K, V>, local: Map<K, V>, remote: Map<K, V>, both: (V, V) -> V): Map<K, V> {
        val out = LinkedHashMap<K, V>()
        for (k in remote.keys + local.keys) {
            val b = base[k]; val l = local[k]; val r = remote[k]
            val v = when {
                l == b -> r
                r == b -> l
                l == null -> r
                r == null -> l
                else -> both(l, r)
            }
            if (v != null) out[k] = v
        }
        return out
    }

    /**
     * Contadores somam o que cada lado andou desde a base. Sem base não dá para saber o que já foi contado
     * dos dois lados (um backup restaurado, por exemplo), então fica o maior.
     */
    private fun count(b: Int, l: Int, r: Int, first: Boolean) = if (first) max(l, r) else max(0, r + l - b)

    private fun counters(base: Map<String, Int>, local: Map<String, Int>, remote: Map<String, Int>, first: Boolean) =
        (remote.keys + local.keys).associateWith { count(base[it] ?: 0, local[it] ?: 0, remote[it] ?: 0, first) }

    /** Lista como mapa: a chave é o próprio valor ou o id, com um número para repetidos. Primeiro a ordem do servidor. */
    private fun <T : Any> list(base: Collection<T>, local: Collection<T>, remote: Collection<T>, id: (T) -> Any): List<T> {
        fun index(items: Collection<T>): Map<Pair<Any, Int>, T> {
            val seen = HashMap<Any, Int>()
            return items.associateBy { x -> id(x).let { k -> k to (seen.merge(k, 1, Int::plus) ?: 1) } }
        }
        return map(index(base), index(local), index(remote)) { l, _ -> l }.values.toList()
    }

    /** Notas de prova: uma por data, idioma e habilidade. Conversas podem repetir no mesmo dia. */
    private fun oneGradePerTest(grades: List<GradeEntry>): List<GradeEntry> {
        fun key(g: GradeEntry) = Triple(g.data, g.idioma, g.habilidade)
        return grades.filterIndexed { i, g ->
            g.tipo == "conversa" || grades.drop(i + 1).none { it.tipo != "conversa" && key(it) == key(g) }
        }
    }
}

/** O que o servidor guarda, em `GET app/state`. */
@Serializable
data class RemoteState(val store: String, val rev: Int, val acks: List<String> = emptyList(), val doc: JsonObject? = null) {
    fun progress(): Progress? = doc?.let { AppJson.decodeFromJsonElement(Progress.serializer(), it).shared() }
}

/** Um envio ainda sem confirmação: o que foi enviado ([merged]) e como o progresso estava aqui ([sent]). */
@Serializable
data class PendingSync(val id: String, val sent: Progress, val merged: Progress)

/** O que o app sabe do servidor. Fica gravado junto com o progresso, na mesma transação. */
@Serializable
data class SyncMeta(val store: String? = null, val base: Progress? = null, val pending: PendingSync? = null)

data class SyncState(val progress: Progress, val meta: SyncMeta) {
    /** Outro servidor: a base não vale. Envio sem resposta: confere se o servidor chegou a gravar. */
    fun settle(remote: RemoteState): SyncState {
        val meta = if (meta.store != null && meta.store != remote.store) SyncMeta() else meta
        val p = meta.pending ?: return copy(meta = meta)
        return if (p.id in remote.acks) copy(meta = meta).adopt(p.sent, p.merged, remote.store) else copy(meta = meta.copy(pending = null))
    }

    /** [merged] já inclui [sent]; o que mudou aqui depois de [sent] entra por cima. */
    fun adopt(sent: Progress, merged: Progress, store: String): SyncState {
        val now = progress.shared()
        val next = if (now == sent) merged else ProgressMerge.merge(sent, now, merged)
        val settings = progress.settings.copy(name = next.settings.name, dailyGoal = next.settings.dailyGoal)
        return SyncState(next.copy(settings = settings), SyncMeta(store, merged, null))
    }
}

/** A parte do progresso que vale nos dois lados: das configurações, só o nome e a meta diária. */
fun Progress.shared(): Progress = copy(settings = Settings(name = settings.name, dailyGoal = settings.dailyGoal))

fun Progress.sharedJson(): JsonObject {
    val all = AppJson.encodeToJsonElement(Progress.serializer(), shared()).jsonObject
    val settings = all.getValue("settings").jsonObject.filterKeys { it == "name" || it == "dailyGoal" }
    return JsonObject(all + ("settings" to JsonObject(settings)))
}
