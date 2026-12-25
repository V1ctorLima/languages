package dev.victorlima.idiomas.ui.reading

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.ReadingCapture
import dev.victorlima.idiomas.data.RedditFetch
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.ReadingStyle
import dev.victorlima.idiomas.ui.theme.color
import dev.victorlima.idiomas.ui.theme.soft

/** Notas do palpite depois de traduzir. */
val GuessScores = listOf("Errei", "Só o assunto", "Quase tudo", "Certinho")

/**
 * Leitura real, do jeito que você propôs: ler sem tradutor, tocar nas palavras que não conhece,
 * escrever o que acha que o texto diz, só então traduzir e dar nota ao palpite.
 * Um trecho curto (até 3 palavras) vira direto um cartão com o seu palpite.
 */
@Composable
fun ReadingFlow(
    initialText: String,
    initialLang: Lang?,
    today: String,
    onSave: (ReadingCapture.Result) -> Unit,
    block: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sharedUrl = remember(initialText) { RedditFetch.firstUrl(initialText) }
    val sharedIsOnlyUrl = sharedUrl != null && initialText.trim().length <= sharedUrl.length + 40 && ReadingCapture.tokens(initialText.replace(sharedUrl, "")).size < 8
    var text by rememberSaveable { mutableStateOf(if (sharedIsOnlyUrl) "" else initialText.trim()) }
    var url by rememberSaveable { mutableStateOf(sharedUrl.orEmpty()) }
    var langCode by rememberSaveable { mutableStateOf((initialLang ?: ReadingCapture.guessLang(initialText)).code) }
    val lang = Lang.of(langCode)
    var step by rememberSaveable { mutableIntStateOf(if (text.isBlank()) 0 else 1) }
    var fetching by remember { mutableStateOf(false) }
    var fetchFailed by remember { mutableStateOf(false) }

    // Link do Reddit sem texto: busca o post.
    LaunchedEffect(sharedUrl) {
        if (sharedIsOnlyUrl && sharedUrl != null && RedditFetch.isRedditUrl(sharedUrl) && text.isBlank()) {
            fetching = true
            val got = RedditFetch.fetch(sharedUrl)
            fetching = false
            if (got != null) {
                text = got
                if (initialLang == null) langCode = ReadingCapture.guessLang(got).code
                step = 1
            } else fetchFailed = true
        }
    }

    Column(modifier) {
        LangPicker(lang) { langCode = it.code }
        Spacer(Modifier.height(12.dp))
        AnimatedContent(
            targetState = if (step > 0 && ReadingCapture.isWord(text)) -1 else step,
            transitionSpec = {
                (slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(150)))
            },
            label = "reading-step",
        ) { s ->
            when (s) {
                -1 -> SingleWord(text, lang, onSave = { w, ctx, g -> onSave(ReadingCapture.Result(lang, ctx, url, "", null, listOf(Triple(w, ctx, g)), block)) })
                0 -> PasteStep(text, url, fetching, fetchFailed, context, onText = { text = it }, onUrl = { url = it }) {
                    if (initialLang == null) langCode = ReadingCapture.guessLang(text).code
                    step = 1
                }
                else -> PostSteps(text, lang, url, today, block, onSave)
            }
        }
    }
}

@Composable
private fun LangPicker(lang: Lang, onPick: (Lang) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Lang.entries.forEach { l ->
            val sel = l == lang
            Text(
                l.label,
                color = if (sel) Color.White else Palette.Ink,
                fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (sel) l.color() else Palette.Sand)
                    .clickable { onPick(l) }.padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun fieldColors(lang: Lang) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = lang.color(), unfocusedBorderColor = Palette.Line,
    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White, cursorColor = lang.color(),
)

@Composable
private fun PrimaryButton(label: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp))
            .background(if (enabled) color else Palette.Line).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (enabled) Color.White else Palette.Faint, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
}

@Composable
private fun SecondaryButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).border(1.dp, Palette.Line, RoundedCornerShape(24.dp))
            .background(Color.White).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Palette.Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}

@Composable
private fun PasteStep(
    text: String, url: String, fetching: Boolean, fetchFailed: Boolean, context: Context,
    onText: (String) -> Unit, onUrl: (String) -> Unit, onStart: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            fetching -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Palette.Ink)
                Text("  Buscando o post…", color = Palette.Muted)
            }
            fetchFailed -> Text("Não consegui abrir o post pelo link. Copie o texto no Reddit e cole aqui.", color = Palette.Muted, fontSize = 14.sp)
            else -> Text("Cole o texto do post (ou de qualquer coisa real que esteja lendo).", color = Palette.Muted, fontSize = 14.sp)
        }
        OutlinedTextField(
            value = text, onValueChange = onText, modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
            placeholder = { Text("Texto") }, colors = fieldColors(Lang.DE),
        )
        OutlinedTextField(
            value = url, onValueChange = onUrl, modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Link (opcional)") }, colors = fieldColors(Lang.DE),
        )
        SecondaryButton("Colar") {
            val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
            val pasted = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
            if (pasted.isNotBlank()) {
                val link = RedditFetch.firstUrl(pasted)
                if (link != null && pasted.trim() == link) onUrl(link) else onText(pasted)
            }
        }
        PrimaryButton("Começar a ler", Palette.Ink, enabled = text.isNotBlank(), onClick = onStart)
    }
}

/** Uma palavra solta (selecionada noutro app): seu palpite já vira o cartão. */
@Composable
private fun SingleWord(selection: String, lang: Lang, onSave: (String, String, String) -> Unit) {
    var word by rememberSaveable { mutableStateOf(ReadingCapture.tokens(selection).joinToString(" ")) }
    var ctx by rememberSaveable { mutableStateOf("") }
    var guess by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(word, { word = it }, Modifier.fillMaxWidth(), label = { Text("Palavra") }, singleLine = true, colors = fieldColors(lang))
        OutlinedTextField(ctx, { ctx = it }, Modifier.fillMaxWidth(), label = { Text("Frase onde apareceu (opcional)") }, colors = fieldColors(lang))
        OutlinedTextField(
            guess, { guess = it }, Modifier.fillMaxWidth(), label = { Text("O que você acha que significa?") },
            supportingText = { Text("Tente pelo contexto. Você confere na revisão.") }, colors = fieldColors(lang),
        )
        PrimaryButton("Guardar no baralho", lang.color(), enabled = word.isNotBlank()) { onSave(word.trim(), ctx.trim(), guess.trim()) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostSteps(text: String, lang: Lang, url: String, today: String, block: String, onSave: (ReadingCapture.Result) -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val sentences = remember(text) { ReadingCapture.sentences(text) }
    val max = ReadingCapture.maxWords(today)
    // Palavras escolhidas: "frase:posição".
    var picked by rememberSaveable { mutableStateOf(listOf<String>()) }
    var phase by rememberSaveable { mutableIntStateOf(0) }
    var guess by rememberSaveable { mutableStateOf("") }
    var score by rememberSaveable { mutableIntStateOf(-1) }
    val accent = lang.color()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StepDots(phase, accent)
        when (phase) {
            0 -> {
                Text("Leia sem tradutor. Toque nas palavras que não conhece.", fontWeight = FontWeight.SemiBold)
                Text("${picked.size} de $max palavras", color = if (picked.size >= max) accent else Palette.Muted, fontSize = 13.sp)
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(18.dp)).background(Color.White)
                        .border(1.dp, Palette.Line, RoundedCornerShape(18.dp)).verticalScroll(rememberScrollState()).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    sentences.forEachIndexed { si, sentence ->
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            sentence.split(' ').forEachIndexed { wi, raw ->
                                val key = "$si:$wi"
                                val on = key in picked
                                val word = ReadingCapture.tokens(raw).firstOrNull()
                                val bg by animateColorAsState(if (on) lang.soft() else Color.Transparent, label = "w")
                                Text(
                                    raw,
                                    style = ReadingStyle.copy(fontSize = 17.sp, lineHeight = 26.sp, color = if (on) accent else Palette.Ink, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg)
                                        .clickable(enabled = word != null) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            picked = if (on) picked - key else if (picked.size < max) picked + key else picked
                                        }
                                        .padding(horizontal = 3.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
                PrimaryButton("Escrever o que entendi", accent) { phase = 1 }
            }
            1 -> {
                Text("O que o texto diz?", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    guess, { guess = it }, Modifier.fillMaxWidth().heightIn(min = 110.dp),
                    placeholder = { Text("Em 1 ou 2 frases, em português, antes de traduzir") }, colors = fieldColors(lang),
                )
                PrimaryButton("Agora traduzir", accent, enabled = guess.isNotBlank()) { phase = 2 }
                SecondaryButton("Voltar ao texto") { phase = 0 }
            }
            else -> {
                Text("Traduza e compare com o seu palpite.", fontWeight = FontWeight.SemiBold)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Palette.Sand).padding(14.dp)) {
                    Text("Seu palpite: $guess", style = ReadingStyle.copy(fontSize = 16.sp, lineHeight = 24.sp))
                }
                SecondaryButton("Abrir no tradutor") { openTranslator(context, text, lang) }
                Text("Quanto o palpite acertou?", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GuessScores.forEachIndexed { i, label ->
                        val on = score == i
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) accent else Color.White)
                                .border(1.dp, if (on) accent else Palette.Line, RoundedCornerShape(14.dp))
                                .clickable { score = i }.padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$i", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = if (on) Color.White else Palette.Ink)
                            Text(label, fontSize = 11.sp, color = if (on) Color.White else Palette.Muted, maxLines = 1)
                        }
                    }
                }
                val words = picked.mapNotNull { key ->
                    val (si, wi) = key.split(':').map(String::toInt)
                    val s = sentences.getOrNull(si) ?: return@mapNotNull null
                    val w = ReadingCapture.tokens(s.split(' ').getOrNull(wi) ?: "").firstOrNull() ?: return@mapNotNull null
                    Triple(w, s, "")
                }
                PrimaryButton(
                    if (words.isEmpty()) "Salvar leitura" else "Salvar leitura e ${words.size} ${if (words.size == 1) "palavra" else "palavras"}",
                    accent, enabled = score >= 0,
                ) { onSave(ReadingCapture.Result(lang, text, url, guess, score, words, block)) }
            }
        }
    }
}

@Composable
private fun StepDots(phase: Int, accent: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf("Ler", "Palpite", "Traduzir").forEachIndexed { i, label ->
            val on = i <= phase
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(if (on) accent else Palette.Line))
            Text(label, fontSize = 12.sp, color = if (i == phase) Palette.Ink else Palette.Faint, modifier = Modifier.padding(end = 6.dp))
        }
    }
}

/** Abre o Google Tradutor (app, se tiver; senão o site) com o texto. */
fun openTranslator(context: Context, text: String, lang: Lang) {
    val app = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        .setPackage("com.google.android.apps.translate").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val ok = runCatching { context.startActivity(app) }.isSuccess
    if (!ok) {
        val web = Uri.parse("https://translate.google.com/?sl=${lang.code}&tl=pt&op=translate&text=" + Uri.encode(text.take(4000)))
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, web).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
