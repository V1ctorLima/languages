package dev.victorlima.idiomas.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaJsonOutputFormat
import com.anthropic.models.beta.messages.BetaMessage
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import dev.victorlima.idiomas.data.AppJson
import dev.victorlima.idiomas.data.Lang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.Duration

/** Modelos que dá para escolher nas configurações, com o custo estimado de uma conversa de 10 min. */
enum class CoachModel(val id: String, val label: String, val cost: String) {
    OPUS("claude-opus-5-6", "Claude Opus 5.6", "≈ US$ 0,36 por conversa"),
    SONNET("claude-sonnet-5-6", "Claude Sonnet 5.6", "≈ US$ 0,18 por conversa"),
    HAIKU("claude-haiku-5-5", "Claude Haiku 5.5", "≈ US$ 0,01 por conversa");

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: OPUS
    }
}

/** Uma fala da conversa. Do lado do Claude guardamos a mensagem inteira, para reenviar sem alterar. */
sealed interface Turn {
    val text: String
    data class Mine(override val text: String) : Turn
    data class Coach(override val text: String, val message: BetaMessage) : Turn
}

@Serializable
data class Correction(val original: String, val corrected: String, val explanation: String)

@Serializable
data class Criterion(val name: String, val score: Int, val note: String)

/** Resultado da conversa, pedido em saída estruturada. */
@Serializable
data class Feedback(
    val corrections: List<Correction>,
    val targetWordsUsed: List<String>,
    val criteria: List<Criterion>,
    val summary: String,
) {
    /** Nota de 0 a 100: média dos critérios (0 a 5). */
    val percent: Int get() = if (criteria.isEmpty()) 0 else (criteria.sumOf { it.score.coerceIn(0, 5) } * 100) / (criteria.size * 5)
}

/** Significado de uma palavra no contexto em que apareceu. */
@Serializable
data class Meaning(val lemma: String, val meaning: String, val note: String)

class CoachException(message: String) : Exception(message)

/**
 * Conversa por turnos: você fala, o celular transcreve, o Claude responde em texto e a voz do celular lê.
 * O Claude não ouve áudio; a pronúncia fica com a checagem do shadowing.
 */
class ClaudeCoach(apiKey: String, private val model: CoachModel) {
    private val client: AnthropicClient = AnthropicOkHttpClient.builder()
        .apiKey(apiKey)
        .timeout(Duration.ofSeconds(60))
        .build()

    private fun MessageCreateParams.Builder.common(): MessageCreateParams.Builder = apply {
        model(model.id)
        // Haiku não tem fallback no servidor; Opus e Sonnet trocam de modelo sozinhos se houver recusa.
        if (model != CoachModel.HAIKU) {
            addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            fallbacksDefault()
        }
    }

    /** Próxima fala do Claude. [history] termina com uma fala sua (ou vazia, para ele abrir a conversa). */
    suspend fun reply(system: String, history: List<Turn>): Turn.Coach = call {
        val b = MessageCreateParams.builder()
            .common()
            .maxTokens(2000L)
            .system(system)
            // Resposta rápida: conversa não precisa de raciocínio longo.
            .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).build())
        if (history.isEmpty()) b.addUserMessage("(Comece a conversa agora, com a primeira fala do cenário.)")
        history.forEach { t ->
            when (t) {
                is Turn.Mine -> b.addUserMessage(t.text)
                is Turn.Coach -> b.addMessage(t.message)
            }
        }
        val msg = client.beta().messages().create(b.build())
        check(msg)
        val text = msg.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("\n").trim()
        if (text.isEmpty()) throw CoachException("O Claude não respondeu. Tente de novo.")
        Turn.Coach(text, msg)
    }

    /** Avaliação no fim: 3 correções, palavras-alvo usadas e nota por critério. */
    suspend fun feedback(lang: Lang, transcript: String, targetWords: List<String>): Feedback = call {
        val criteria = if (lang == Lang.EN) {
            listOf("Grammatical resource", "Lexical resource", "Discourse management", "Pronunciation (from transcript clarity)", "Interactive communication")
        } else {
            listOf("Wortschatz (alcance)", "Korrektheit", "Flüssigkeit", "Interaktion", "Kohärenz")
        }
        val level = if (lang == Lang.EN) "B2 rumo ao C1 (critérios do Speaking C1 de Cambridge)" else "A1 rumo ao A2 (critérios do Quadro Europeu)"
        val prompt = """
            Avalie a fala do aluno nesta conversa em ${lang.native}. Nível: $level.
            O texto do aluno veio de transcrição automática: não puna pontuação nem maiúsculas.
            Palavras-alvo: ${targetWords.joinToString(", ")}.
            Devolva:
            - corrections: exatamente as 3 frases do aluno que mais valem corrigir (original, corrected no idioma estudado, explanation curta em português do Brasil). Se houver menos de 3 erros, use frases que podem soar mais naturais.
            - targetWordsUsed: as palavras-alvo que o aluno usou de fato (formas flexionadas contam).
            - criteria: uma nota de 0 a 5 para cada critério, nesta ordem: ${criteria.joinToString("; ")}. note: uma frase em português.
            - summary: 2 frases em português, a mais útil primeiro.

            Conversa:
            $transcript
        """.trimIndent()
        val schema = mapOf(
            "type" to "object",
            "additionalProperties" to false,
            "required" to listOf("corrections", "targetWordsUsed", "criteria", "summary"),
            "properties" to mapOf(
                "corrections" to mapOf(
                    "type" to "array",
                    "items" to obj("original" to "string", "corrected" to "string", "explanation" to "string"),
                ),
                "targetWordsUsed" to mapOf("type" to "array", "items" to mapOf("type" to "string")),
                "criteria" to mapOf(
                    "type" to "array",
                    "items" to obj("name" to "string", "score" to "integer", "note" to "string"),
                ),
                "summary" to mapOf("type" to "string"),
            ),
        )
        val format = BetaJsonOutputFormat.builder()
            .schema(
                BetaJsonOutputFormat.Schema.builder().apply {
                    schema.forEach { (k, v) -> putAdditionalProperty(k, JsonValue.from(v)) }
                }.build(),
            )
            .build()
        val params = MessageCreateParams.builder()
            .common()
            .maxTokens(8000L)
            .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM).format(format).build())
            .addUserMessage(prompt)
            .build()
        val msg = client.beta().messages().create(params)
        check(msg)
        val json = msg.content().mapNotNull { it.text().orElse(null)?.text() }.lastOrNull()
            ?: throw CoachException("A avaliação veio vazia. Tente de novo.")
        runCatching { AppJson.decodeFromString(Feedback.serializer(), json) }
            .getOrElse { throw CoachException("Não consegui ler a avaliação. Tente de novo.") }
    }

    /** Significado da palavra na frase onde você a encontrou, em português. Resposta curta e barata. */
    suspend fun meaning(lang: Lang, word: String, context: String, guess: String): Meaning = call {
        val prompt = """
            Um brasileiro estudando ${lang.native} encontrou esta palavra numa leitura real.
            Palavra: $word
            Frase: ${context.ifBlank { "(sem frase)" }}
            Palpite dele: ${guess.ifBlank { "(nenhum)" }}
            Devolva:
            - lemma: a forma de dicionário${if (lang == Lang.DE) ", com o artigo se for substantivo (ex.: \"die Erfahrung\") e o infinitivo se for verbo" else ""}.
            - meaning: o sentido nesta frase, em português do Brasil, em até 6 palavras.
            - note: uma frase curta em português. Diga se o palpite estava certo, perto ou errado, e dê uma dica útil (separável, falso cognato, gíria, registro).
        """.trimIndent()
        val schema = obj("lemma" to "string", "meaning" to "string", "note" to "string")
        val format = BetaJsonOutputFormat.builder()
            .schema(BetaJsonOutputFormat.Schema.builder().apply { schema.forEach { (k, v) -> putAdditionalProperty(k, JsonValue.from(v)) } }.build())
            .build()
        val params = MessageCreateParams.builder()
            .common()
            .maxTokens(2000L)
            .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).format(format).build())
            .addUserMessage(prompt)
            .build()
        val msg = client.beta().messages().create(params)
        check(msg)
        val json = msg.content().mapNotNull { it.text().orElse(null)?.text() }.lastOrNull()
            ?: throw CoachException("A resposta veio vazia. Tente de novo.")
        runCatching { AppJson.decodeFromString(Meaning.serializer(), json) }
            .getOrElse { throw CoachException("Não consegui ler a resposta. Tente de novo.") }
    }

    private fun obj(vararg fields: Pair<String, String>) = mapOf(
        "type" to "object",
        "additionalProperties" to false,
        "required" to fields.map { it.first },
        "properties" to fields.associate { (k, t) -> k to mapOf("type" to t) },
    )

    private fun check(msg: BetaMessage) {
        when (msg.stopReason().orElse(null)) {
            BetaStopReason.REFUSAL -> throw CoachException("O Claude recusou essa fala. Tente dizer de outro jeito.")
            BetaStopReason.SCHEMA_ENFORCEMENT_FAILED -> throw CoachException("A avaliação saiu fora do formato. Tente de novo.")
            BetaStopReason.MAX_TOKENS -> throw CoachException("A resposta ficou longa demais. Tente de novo.")
            else -> Unit
        }
    }

    private suspend fun <T> call(block: () -> T): T = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (e: CoachException) {
            throw e
        } catch (e: UnauthorizedException) {
            throw CoachException("A chave da API não foi aceita. Confira em Configurações.")
        } catch (e: RateLimitException) {
            throw CoachException("Muitas chamadas seguidas. Espere um pouco e tente de novo.")
        } catch (e: AnthropicServiceException) {
            throw CoachException("O serviço respondeu com erro (${e.statusCode()}). Tente de novo.")
        } catch (e: AnthropicIoException) {
            throw CoachException("Sem conexão com a internet.")
        }
    }

    companion object {
        /** Instruções da conversa: o Claude cria o cenário a partir do tema da semana. */
        fun systemPrompt(lang: Lang, theme: String, targetWords: List<String>, name: String): String {
            val who = name.ifBlank { "o aluno" }
            return if (lang == Lang.DE) {
                """
                Você é um parceiro de conversa em alemão para $who, brasileiro, nível A1 rumo ao A2 (prova Goethe A2 em março, B1 em junho).
                Tema da semana: $theme
                Palavras-alvo que ele deve tentar usar: ${targetWords.joinToString(", ")}.
                Invente um cenário cotidiano e concreto ligado ao tema (por exemplo, conhecer alguém num curso em Munique, pedir comida, combinar um encontro) e faça um papel nele.
                Regras:
                - Fale só alemão simples, de nível A1/A2: frases curtas, presente e Perfekt, vocabulário frequente.
                - Responda com 1 a 3 frases e termine quase sempre com uma pergunta, para ele falar mais.
                - Não corrija nada durante a conversa e não explique gramática: a correção vem no fim.
                - Se ele travar ou escrever em português, ajude com uma pergunta mais fácil em alemão.
                - Puxe as palavras-alvo com perguntas que levem a elas, sem dizer quais são.
                - A primeira fala abre a cena em uma frase curta e já faz uma pergunta.
                - Escreva só a fala, sem marcações, emojis ou tradução.
                """.trimIndent()
            } else {
                """
                You are a speaking partner for $who, a Brazilian professional moving from B2 to C1 in English. His goal is active vocabulary: replacing generic words with precise ones.
                Theme of the week: $theme
                Target words he should try to use: ${targetWords.joinToString(", ")}.
                Invent a realistic work scenario tied to the theme (for example, defending a decision to a sceptical investor, a performance review, negotiating a deadline) and play a role in it.
                Rules:
                - Speak natural, idiomatic C1 English, the way a colleague would.
                - Reply with 1 to 3 sentences and usually end with a question that pushes him to explain, justify or disagree.
                - Do not correct him during the conversation and do not explain vocabulary: feedback comes at the end.
                - Steer the conversation so that the target words would fit, without naming them.
                - Your first line sets the scene in one sentence and asks a question.
                - Write only the spoken line, with no stage directions, emojis or translations.
                """.trimIndent()
            }
        }
    }
}
