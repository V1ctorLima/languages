package dev.victorlima.idiomas.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/**
 * Quando você compartilha um post do Reddit, vem só o link. Aqui buscamos o título e o texto do post
 * pela versão .json pública da página. Se não der (post só com imagem, rede, bloqueio), você cola o texto.
 */
object RedditFetch {
    fun isRedditUrl(s: String) = Regex("^https?://([a-z0-9-]+\\.)?(reddit\\.com|redd\\.it)/", RegexOption.IGNORE_CASE).containsMatchIn(s.trim())

    /** O primeiro link do texto compartilhado, se houver. */
    fun firstUrl(s: String): String? = Regex("https?://\\S+").find(s)?.value?.trimEnd(')', '.', ',')

    suspend fun fetch(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            // Links curtos (/s/…, redd.it) redirecionam para o post: segue até o endereço final.
            val final = resolve(url)
            val clean = final.substringBefore('?').trimEnd('/')
            val json = get("$clean.json?raw_json=1")
            val root = Json.parseToJsonElement(json)
            val post = (root as? JsonArray)?.firstOrNull()?.jsonObject?.get("data")?.jsonObject
                ?.get("children")?.jsonArray?.firstOrNull()?.jsonObject?.get("data")?.jsonObject ?: return@runCatching null
            val title = post["title"]?.jsonPrimitive?.content.orEmpty()
            val body = post["selftext"]?.jsonPrimitive?.content.orEmpty()
            listOf(title, body).filter { it.isNotBlank() }.joinToString("\n\n").ifBlank { null }
        }.getOrNull()
    }

    private fun resolve(url: String): String {
        var current = url
        repeat(5) {
            val c = URL(current).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.requestMethod = "HEAD"
            c.setRequestProperty("User-Agent", UA)
            c.connectTimeout = 10_000; c.readTimeout = 10_000
            val code = c.responseCode
            val loc = c.getHeaderField("Location")
            c.disconnect()
            if (code in 300..399 && loc != null) current = URL(URL(current), loc).toString() else return current
        }
        return current
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.setRequestProperty("User-Agent", UA)
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes().decodeToString() }
        } finally { c.disconnect() }
    }

    private const val UA = "android:dev.victorlima.idiomas:1.0 (leitura pessoal)"
}
