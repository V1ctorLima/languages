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
import dev.victorlima.idiomas.data.ProgressStore
import dev.victorlima.idiomas.data.SecretStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Mantém o mesmo progresso no app e no site, que roda no servidor de casa (pasta web/ do repositório).
 * Fora da rede de casa ou da VPN nada se perde: o app segue sozinho e junta as mudanças quando voltar.
 */
object SiteSync {
    private const val PREFS = "site"
    private const val SECRET = "site"
    private const val SECRET_LOGIN = "site-login"
    private const val WORK_SOON = "site-soon"
    private const val WORK_PERIODIC = "site-periodic"

    data class Pairing(val url: String, val code: String) {
        val host: String get() = Uri.parse(url).host.orEmpty()
    }

    data class Status(val url: String = "", val lastSync: Long = 0L, val error: String? = null, val needsLogin: Boolean = false, val running: Boolean = false) {
        val enabled: Boolean get() = url.isNotBlank()
    }

    enum class Outcome { OK, OFFLINE, LOGIN, FAILED, OFF }

    private val mutex = Mutex()
    private val _status = MutableStateFlow<Status?>(null)

    @Suppress("UNCHECKED_CAST")
    fun status(context: Context): StateFlow<Status> {
        if (_status.value == null) _status.value = read(context)
        return _status as StateFlow<Status>
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun read(context: Context) = prefs(context).let {
        Status(it.getString("url", "").orEmpty(), it.getLong("lastSync", 0L), it.getString("error", null), it.getBoolean("needsLogin", false))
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
            // A senha de app só vai para o endereço em que você a digitou.
            if (p.url != read(context).url) SecretStore(context).set(SECRET_LOGIN, "")
            SecretStore(context).set(SECRET, p.code)
            prefs(context).edit().putString("url", p.url).remove("error").remove("needsLogin").remove("lastSync").apply()
        }
        schedulePeriodic(context)
        return run(context)
    }

    /** Guarda, cifrados, o usuário e a senha de app do Authentik e tenta de novo. */
    suspend fun login(context: Context, user: String, password: String): Outcome {
        mutex.withLock { SecretStore(context).set(SECRET_LOGIN, user.trim() + ":" + password.trim()) }
        return run(context)
    }

    /** O progresso continua no app e no site; só deixam de conversar. */
    fun unpair(context: Context) {
        prefs(context).edit().clear().apply()
        SecretStore(context).run { set(SECRET, ""); set(SECRET_LOGIN, "") }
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
            SiteClient(url, SecretStore(app).get(SECRET), SecretStore(app).get(SECRET_LOGIN)).exchange(ProgressStore(app)::sync)
            Outcome.OK to null
        } catch (e: CancellationException) {
            _status.value = read(app)
            throw e
        } catch (e: IOException) {
            Outcome.OFFLINE to "Sem contato com o site agora. Seu estudo está guardado e vai quando você estiver na rede de casa ou na VPN."
        } catch (e: SiteClient.LoginNeeded) {
            Outcome.LOGIN to e.message
        } catch (e: SiteClient.Problem) {
            Outcome.FAILED to e.message
        } catch (e: Exception) {
            Outcome.FAILED to "Não consegui ler a resposta do site. Confira se o app está atualizado."
        }
        prefs(app).edit().apply {
            if (outcome == Outcome.OK) putLong("lastSync", System.currentTimeMillis())
            putString("error", error)
            if (outcome != Outcome.OFFLINE) putBoolean("needsLogin", outcome == Outcome.LOGIN)
        }.apply()
        _status.value = read(app)
        outcome
    }
}

class SiteWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (SiteSync.run(applicationContext)) {
        SiteSync.Outcome.OK, SiteSync.Outcome.OFF -> Result.success()
        SiteSync.Outcome.OFFLINE -> if (runAttemptCount < 6) Result.retry() else Result.failure()
        SiteSync.Outcome.LOGIN, SiteSync.Outcome.FAILED -> Result.failure()
    }
}
