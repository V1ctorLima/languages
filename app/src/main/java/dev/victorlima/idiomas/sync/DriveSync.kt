package dev.victorlima.idiomas.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import dev.victorlima.idiomas.R
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.AudioPart
import dev.victorlima.idiomas.data.DriveExport
import dev.victorlima.idiomas.data.Library
import dev.victorlima.idiomas.data.ProgressStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Envia o resumo diário (idiomas.json) para a raiz do Google Drive do usuário.
 * Usa só o escopo drive.file: o app vê apenas os arquivos que ele mesmo criou.
 * Não guarda token: a cada envio pede ao Google Play Services um acesso de 1 hora.
 */
object DriveSync {
    const val SCOPE = "https://www.googleapis.com/auth/drive.file"
    private const val PREFS = "drive"
    private const val CHANNEL = "drive"
    private const val WORK_DAILY = "drive-daily"
    private const val WORK_SOON = "drive-soon"

    data class Status(
        val enabled: Boolean = false,
        val lastSync: Long = 0L,
        val error: String? = null,
        val running: Boolean = false,
    )

    sealed interface Outcome {
        data object Sent : Outcome
        data object Unchanged : Outcome
        /** O Google precisa que você confirme (primeira vez ou autorização vencida). */
        data class NeedsConsent(val intent: PendingIntent) : Outcome
        data class Failed(val message: String) : Outcome
    }

    private val _status = MutableStateFlow<Status?>(null)

    fun status(context: Context): StateFlow<Status> {
        if (_status.value == null) _status.value = read(context)
        @Suppress("UNCHECKED_CAST")
        return _status as StateFlow<Status>
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun read(context: Context): Status = prefs(context).let {
        Status(it.getBoolean("enabled", false), it.getLong("lastSync", 0L), it.getString("error", null))
    }

    private fun publish(context: Context, running: Boolean = false) {
        _status.value = read(context).copy(running = running)
    }

    fun isEnabled(context: Context) = prefs(context).getBoolean("enabled", false)

    fun setEnabled(context: Context, on: Boolean) {
        val e = prefs(context).edit().putBoolean("enabled", on)
        if (!on) e.remove("error").remove("fingerprint")
        e.apply()
        if (on) scheduleDaily(context) else WorkManager.getInstance(context).run {
            cancelUniqueWork(WORK_DAILY); cancelUniqueWork(WORK_SOON)
        }
        publish(context)
    }

    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun scheduleDaily(context: Context) {
        val req = PeriodicWorkRequestBuilder<DriveWorker>(24, TimeUnit.HOURS).setConstraints(network).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_DAILY, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Depois de estudar: envia alguns minutos depois da última mudança (cada mudança reinicia a espera). */
    fun scheduleSoon(context: Context) {
        if (!isEnabled(context)) return
        val req = OneTimeWorkRequestBuilder<DriveWorker>().setConstraints(network).setInitialDelay(3, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_SOON, ExistingWorkPolicy.REPLACE, req)
    }

    private fun request(): AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    /** Pede acesso. Com uma Activity, o Google pode mostrar a escolha de conta e o consentimento. */
    suspend fun authorize(context: Context): AuthorizationResult =
        Identity.getAuthorizationClient(context).authorize(request()).await()

    /** Resultado da tela de consentimento. */
    fun resultFromIntent(context: Context, data: android.content.Intent?): AuthorizationResult =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)

    /** Envia agora. [force] envia mesmo sem mudança. */
    suspend fun run(context: Context, force: Boolean = false, token: String? = null): Outcome {
        val app = context.applicationContext
        publish(app, running = true)
        val outcome = runCatching { doRun(context, force, token) }.getOrElse { e ->
            Outcome.Failed(describe(e))
        }
        prefs(app).edit().apply {
            when (outcome) {
                is Outcome.Sent, is Outcome.Unchanged -> { putLong("lastSync", System.currentTimeMillis()); remove("error") }
                is Outcome.NeedsConsent -> putString("error", "Toque em Reconectar para renovar o acesso ao Drive.")
                is Outcome.Failed -> putString("error", outcome.message)
            }
        }.apply()
        publish(app)
        return outcome
    }

    private suspend fun doRun(context: Context, force: Boolean, given: String?): Outcome {
        val app = context.applicationContext
        val token = given ?: run {
            val auth = authorize(context)
            if (auth.hasResolution()) return Outcome.NeedsConsent(auth.pendingIntent!!)
            auth.accessToken ?: return Outcome.Failed("O Google não devolveu um acesso ao Drive.")
        }
        val library = Library.load(app)
        val progress = ProgressStore(app).snapshot()
        val isAudio = { key: String -> BlockRef.parse(key)?.let { library.block(it) }?.parts?.any { it is AudioPart } == true }
        val minutesOf = { key: String -> BlockRef.parse(key)?.let { library.block(it) }?.minutes ?: 0 }
        val summary = DriveExport.build(
            progress, LocalDate.now(), OffsetDateTime.now().withNano(0).toString(), isAudio, minutesOf,
        )
        val fp = DriveExport.fingerprint(summary).hashCode().toString()
        val p = prefs(app)
        if (!force && p.getString("fingerprint", null) == fp && p.getString("fileId", null) != null) return Outcome.Unchanged

        val body = DriveExport.json(summary)
        val id = try {
            upload(app, token, body)
        } catch (e: HttpError) {
            if (e.code != 401) throw e
            // Acesso vencido no cache: limpa e tenta uma vez com um novo.
            Identity.getAuthorizationClient(app).clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
            val auth = authorize(context)
            if (auth.hasResolution()) return Outcome.NeedsConsent(auth.pendingIntent!!)
            upload(app, auth.accessToken ?: throw e, body)
        }
        p.edit().putString("fileId", id).putString("fingerprint", fp).apply()
        return Outcome.Sent
    }

    /** Atualiza o arquivo conhecido; se sumiu, procura pelo nome entre os do app; se não achar, cria. */
    private suspend fun upload(context: Context, token: String, body: String): String = withContext(Dispatchers.IO) {
        val p = prefs(context)
        val known = p.getString("fileId", null)
        if (known != null) {
            try { update(token, known, body); return@withContext known } catch (e: HttpError) {
                if (e.code != 404) throw e
            }
        }
        val found = find(token)
        if (found != null) { update(token, found, body); found } else create(token, body)
    }

    private fun find(token: String): String? {
        val q = URLEncoder.encode("name = '${DriveExport.FILE_NAME}' and trashed = false", "UTF-8")
        val url = "https://www.googleapis.com/drive/v3/files?q=$q&spaces=drive&orderBy=modifiedTime%20desc&fields=files(id)&pageSize=10"
        val res = http("GET", url, token, null, null)
        val files = Json.parseToJsonElement(res).jsonObject["files"]?.jsonArray ?: JsonArray(emptyList())
        return files.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.content
    }

    private fun update(token: String, id: String, body: String) {
        http("PATCH", "https://www.googleapis.com/upload/drive/v3/files/$id?uploadType=media&fields=id", token, "application/json; charset=UTF-8", body)
    }

    private fun create(token: String, body: String): String {
        val boundary = "idiomas${System.currentTimeMillis()}"
        val meta = """{"name":"${DriveExport.FILE_NAME}","mimeType":"application/json","parents":["root"]}"""
        val multipart = buildString {
            append("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n")
            append("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$body\r\n")
            append("--$boundary--")
        }
        val res = http("POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id", token, "multipart/related; boundary=$boundary", multipart)
        return (Json.parseToJsonElement(res) as JsonObject)["id"]!!.jsonPrimitive.content
    }

    class HttpError(val code: Int, message: String) : Exception(message)

    private fun http(method: String, url: String, token: String, type: String?, body: String?): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection não aceita PATCH: o Drive aceita o método pelo cabeçalho.
            if (method == "PATCH") { c.requestMethod = "POST"; c.setRequestProperty("X-HTTP-Method-Override", "PATCH") } else c.requestMethod = method
            c.connectTimeout = 15_000; c.readTimeout = 20_000
            c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", type)
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() } ?: ""
            if (code !in 200..299) throw HttpError(code, "Drive respondeu $code: ${text.take(200)}")
            return text
        } finally { c.disconnect() }
    }

    fun describe(e: Throwable): String = when (e) {
        is ApiException -> when (e.statusCode) {
            10 -> "O Google recusou o app (erro 10). Falta o cliente Android no Google Cloud, com o pacote e o SHA-1 do guia."
            7 -> "Sem internet."
            16 -> "Você cancelou a conexão."
            else -> "Google: erro ${e.statusCode} (${e.message ?: ""})"
        }
        is HttpError -> if (e.code == 403) "O Drive recusou (403). Confira se a Google Drive API está ativada no projeto." else e.message ?: "Erro no Drive"
        is java.io.IOException -> "Sem conexão com o Drive agora. Tento de novo depois."
        else -> e.message ?: e.toString()
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Aviso para reconectar: tocar abre direto a confirmação do Google. */
    fun notifyReconnect(context: Context, intent: PendingIntent) {
        if (!canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Google Drive", NotificationManager.IMPORTANCE_LOW))
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Reconectar Google Drive")
            .setContentText("Toque para renovar o acesso e continuar enviando seu progresso.")
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(4201, n) }
    }
}

class DriveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!DriveSync.isEnabled(applicationContext)) return Result.success()
        return when (val o = DriveSync.run(applicationContext)) {
            is DriveSync.Outcome.Sent, is DriveSync.Outcome.Unchanged -> Result.success()
            is DriveSync.Outcome.NeedsConsent -> { DriveSync.notifyReconnect(applicationContext, o.intent); Result.success() }
            is DriveSync.Outcome.Failed -> if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
