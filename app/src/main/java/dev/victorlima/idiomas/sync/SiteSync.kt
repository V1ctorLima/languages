package dev.victorlima.idiomas.sync

import android.content.Context
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.victorlima.idiomas.data.AppJson
import dev.victorlima.idiomas.data.PendingSync
import dev.victorlima.idiomas.data.ProgressMerge
import dev.victorlima.idiomas.data.ProgressStore
import dev.victorlima.idiomas.data.RemoteState
import dev.victorlima.idiomas.data.SecretStore
import dev.victorlima.idiomas.data.shared
import dev.victorlima.idiomas.data.sharedJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Mantém o mesmo progresso no app e no site, que roda no servidor de casa (pasta web/ do repositório).
 * Fora da rede de casa ou da VPN nada se perde: o app segue sozinho e junta as mudanças quando voltar.
 */
object SiteSync {
    private const val PREFS = "site"
    private const val SECRET = "site"
    private const val WORK_SOON = "site-soon"
    private const val WORK_PERIODIC = "site-periodic"

    data class Pairing(val url: String, val code: String) {
        val host: String get() = Uri.parse(url).host.orEmpty()
    }

    data class Status(val url: String = "", val lastSync: Long = 0L, val error: String? = null, val running: Boolean = false) {
        val enabled: Boolean get() = url.isNotBlank()
    }

    enum class Outcome { OK, OFFLINE, FAILED, OFF }

    private class Problem(message: String) : Exception(message)

    private val mutex = Mutex()
    private val _status = MutableStateFlow<Status?>(null)

    @Suppress("UNCHECKED_CAST")
    fun status(context: Context): StateFlow<Status> {
        if (_status.value == null) _status.value = read(context)
        return _status as StateFlow<Status>
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun read(context: Context) = prefs(context).let {
        Status(it.getString("url", "").orEmpty(), it.getLong("lastSync", 0L), it.getString("error", null))
    }

    fun isEnabled(context: Context) = !prefs(context).getString("url", "").isNullOrBlank()

    /** Só aceita HTTPS: o código dá acesso ao progresso inteiro. */
    fun pairing(url: String, code: String): Pairing? {
        val u = Uri.parse(url.trim().trimEnd('/'))
        return if (u.scheme == "https" && !u.host.isNullOrBlank() && code.isNotBlank()) Pairing(u.toString(), code.trim()) else null
    }

    fun pairingFrom(link: Uri?): Pairing? {
        if (link?.scheme != "idiomas" || link.host != "parear") return null
        return pairing(link.getQueryParameter("url").orEmpty(), link.getQueryParameter("codigo").orEmpty())
    }

    suspend fun pair(context: Context, p: Pairing): Outcome {
        mutex.withLock {
            SecretStore(context).set(SECRET, p.code)
            prefs(context).edit().putString("url", p.url).remove("error").remove("lastSync").apply()
        }
        schedulePeriodic(context)
        return run(context)
    }

    /** O progresso continua no app e no site; só deixam de conversar. */
    fun unpair(context: Context) {
        prefs(context).edit().clear().apply()
        SecretStore(context).set(SECRET, "")
        WorkManager.getInstance(context).run { cancelUniqueWork(WORK_SOON); cancelUniqueWork(WORK_PERIODIC) }
        _status.value = read(context)
    }

    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun scheduleSoon(context: Context) {
        if (!isEnabled(context)) return
        val req = OneTimeWorkRequestBuilder<SiteWorker>().setConstraints(network).setInitialDelay(10, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_SOON, ExistingWorkPolicy.REPLACE, req)
    }

    private fun schedulePeriodic(context: Context) {
        val req = PeriodicWorkRequestBuilder<SiteWorker>(4, TimeUnit.HOURS).setConstraints(network).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    suspend fun run(context: Context): Outcome = mutex.withLock {
        val app = context.applicationContext
        val url = read(app).url
        if (url.isBlank()) return@withLock Outcome.OFF
        _status.value = read(app).copy(running = true)
        val (outcome, error) = try {
            exchange(ProgressStore(app), url, SecretStore(app).get(SECRET))
            Outcome.OK to null
        } catch (e: CancellationException) {
            _status.value = read(app)
            throw e
        } catch (e: IOException) {
            Outcome.OFFLINE to "Sem contato com o site agora. Seu estudo está guardado e vai quando você estiver na rede de casa ou na VPN."
        } catch (e: Problem) {
            Outcome.FAILED to e.message
        } catch (e: Exception) {
            Outcome.FAILED to "Não consegui ler a resposta do site. Confira se o app está atualizado."
        }
        prefs(app).edit().apply {
            if (outcome == Outcome.OK) putLong("lastSync", System.currentTimeMillis())
            putString("error", error)
        }.apply()
        _status.value = read(app)
        outcome
    }

    private suspend fun exchange(store: ProgressStore, url: String, code: String) {
        repeat(5) {
            val remote = AppJson.decodeFromString(RemoteState.serializer(), http("GET", url, code)!!)
            val doc = remote.progress()
            val state = store.sync { it.settle(remote) }
            val local = state.progress.shared()
            val merged = ProgressMerge.merge(state.meta.base, local, doc)
            if (merged == doc) {
                store.sync { it.adopt(local, merged, remote.store) }
                return
            }
            val id = UUID.randomUUID().toString()
            store.sync { it.copy(meta = it.meta.copy(pending = PendingSync(id, local, merged))) }
            val body = JsonObject(mapOf("rev" to JsonPrimitive(remote.rev), "id" to JsonPrimitive(id), "doc" to merged.sharedJson()))
            if (http("PUT", url, code, body.toString()) != null) {
                store.sync { if (it.meta.pending?.id == id) it.adopt(local, merged, remote.store) else it }
                return
            }
        }
        throw Problem("O site está mudando ao mesmo tempo. Tento de novo depois.")
    }

    /** Devolve o corpo da resposta, ou null se o progresso mudou do outro lado (409). */
    private suspend fun http(method: String, url: String, code: String, body: String? = null): String? = withContext(Dispatchers.IO) {
        val c = URL("$url/app/state").openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.instanceFollowRedirects = false
            c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("Authorization", "Bearer $code")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            when (val status = c.responseCode) {
                200 -> c.inputStream.use { it.readBytes().decodeToString() }
                409 -> null
                401 -> throw Problem("O código não vale mais. No site, abra Ajustes e ligue o app de novo.")
                in 300..399, 403 -> throw Problem("O login do servidor barrou o app. O caminho /app/ precisa ficar fora do Authentik.")
                in 500..599 -> throw IOException("erro $status")
                else -> throw Problem("O site respondeu com erro $status.")
            }
        } finally { c.disconnect() }
    }
}

class SiteWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (SiteSync.run(applicationContext)) {
        SiteSync.Outcome.OK, SiteSync.Outcome.OFF -> Result.success()
        SiteSync.Outcome.OFFLINE -> if (runAttemptCount < 6) Result.retry() else Result.failure()
        SiteSync.Outcome.FAILED -> Result.failure()
    }
}
