package dev.victorlima.idiomas.sync

import dev.victorlima.idiomas.data.AppJson
import dev.victorlima.idiomas.data.PendingSync
import dev.victorlima.idiomas.data.ProgressMerge
import dev.victorlima.idiomas.data.RemoteState
import dev.victorlima.idiomas.data.SyncState
import dev.victorlima.idiomas.data.shared
import dev.victorlima.idiomas.data.sharedJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import java.util.UUID

/**
 * A conversa com o servidor do site. O código de pareamento vai num cabeçalho próprio, porque o Authentik lê o
 * "Authorization": nele vai [login], no formato "usuário:senha de app". Sem nada do Android, para ser testada contra o servidor
 * de verdade.
 */
class SiteClient(private val url: String, private val code: String, private val login: String = "") {
    /** Um erro que tentar de novo não resolve sozinho, com a mensagem pronta para a tela. */
    open class Problem(message: String) : Exception(message)

    /** Um login na frente do site (o Authentik) barrou o pedido: falta o usuário e a senha de app, ou não valem. */
    class LoginNeeded(message: String) : Problem(message)

    /** Busca, junta e envia. [sync] lê e grava o progresso e o estado da sincronização numa transação só. */
    suspend fun exchange(sync: suspend ((SyncState) -> SyncState) -> SyncState) {
        repeat(5) {
            val remote = AppJson.decodeFromString(RemoteState.serializer(), http("GET")!!)
            val doc = remote.progress()
            val state = sync { it.settle(remote) }
            val local = state.progress.shared()
            val merged = ProgressMerge.merge(state.meta.base, local, doc)
            if (merged == doc) {
                sync { it.adopt(local, merged, remote.store) }
                return
            }
            val id = UUID.randomUUID().toString()
            sync { it.copy(meta = it.meta.copy(pending = PendingSync(id, local, merged))) }
            val body = JsonObject(mapOf("rev" to JsonPrimitive(remote.rev), "id" to JsonPrimitive(id), "doc" to merged.sharedJson()))
            if (http("PUT", body.toString()) != null) {
                sync { if (it.meta.pending?.id == id) it.adopt(local, merged, remote.store) else it }
                return
            }
        }
        throw Problem("O site está mudando ao mesmo tempo. Tento de novo depois.")
    }

    private fun loginNeeded() = LoginNeeded(
        if (login.isBlank()) "O site fica atrás do Authentik: informe o usuário e uma senha de app." else "O Authentik não aceitou o usuário ou a senha de app.",
    )

    /** Devolve o corpo da resposta, ou null se o progresso mudou do outro lado (409). */
    private suspend fun http(method: String, body: String? = null): String? = withContext(Dispatchers.IO) {
        val c = URL("$url/app/state").openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.instanceFollowRedirects = false
            c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("X-Idiomas-Code", code)
            if (login.isNotBlank()) c.setRequestProperty("Authorization", "Basic " + Base64.getEncoder().encodeToString(login.toByteArray()))
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            when (val status = c.responseCode) {
                200 -> c.inputStream.use { it.readBytes().decodeToString() }
                409 -> null
                // O servidor do site responde JSON com "erro"; o login da frente, não.
                401 -> if (c.errorStream?.use { it.readBytes().decodeToString() }.orEmpty().startsWith("{\"erro\"")) {
                    throw Problem("O código não vale mais. No site, abra Ajustes e ligue o app de novo.")
                } else throw loginNeeded()
                in 300..399 -> throw loginNeeded()
                403 -> throw LoginNeeded("Esse usuário não tem acesso ao site no Authentik.")
                in 500..599 -> throw IOException("erro $status")
                else -> throw Problem("O site respondeu com erro $status.")
            }
        } finally { c.disconnect() }
    }
}
