package dev.victorlima.idiomas.ui.conversation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.ai.ClaudeCoach
import dev.victorlima.idiomas.ai.CoachException
import dev.victorlima.idiomas.ai.CoachModel
import dev.victorlima.idiomas.ai.Feedback
import dev.victorlima.idiomas.ai.Turn
import dev.victorlima.idiomas.audio.PronunciationChecker
import dev.victorlima.idiomas.data.Grading
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.components.Confetti
import dev.victorlima.idiomas.ui.components.LangBadge
import dev.victorlima.idiomas.ui.components.ProgressRing
import dev.victorlima.idiomas.ui.shadow.rememberMic
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.color
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Phase { INTRO, TALK, GRADING, RESULT }

/**
 * Conversa por turnos com o Claude:
 * você fala, o celular transcreve (e você confere), o Claude responde e a voz do celular lê.
 * No fim: 3 correções, palavras-alvo usadas e nota de fala; as correções viram cartões.
 */
@Composable
fun ConversationScreen(vm: AppViewModel, lang: Lang, onClose: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val progress by vm.progress.collectAsState()
    val apiKey by vm.apiKey.collectAsState()
    val model = CoachModel.of(progress.settings.coachModel)
    val tts = remember { vm.ttsTag(lang) }
    val (theme, words) = remember { vm.conversationSetup(lang) }
    val system = remember { ClaudeCoach.systemPrompt(lang, theme, words, progress.settings.name) }
    val coach = remember(apiKey, model) { if (apiKey.isBlank()) null else ClaudeCoach(apiKey, model) }
    val listener = remember { PronunciationChecker(context) }
    val mic = rememberMic()

    var phase by remember { mutableStateOf(Phase.INTRO) }
    val turns = remember { mutableStateListOf<Turn>() }
    var draft by remember { mutableStateOf<String?>(null) }
    var partial by remember { mutableStateOf("") }
    var waiting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<Feedback?>(null) }
    var startedAt by remember { mutableStateOf(0L) }
    var elapsed by remember { mutableIntStateOf(0) }
    val listening by listener.listening.collectAsState()
    val level by listener.level.collectAsState()

    DisposableEffect(Unit) { onDispose { listener.cancel(); vm.speaker.stop() } }
    BackHandler { onClose() }
    LaunchedEffect(phase) {
        while (phase == Phase.TALK) {
            elapsed = ((System.currentTimeMillis() - startedAt) / 1000).toInt()
            delay(1000)
        }
    }

    fun ask() {
        val c = coach ?: return
        waiting = true
        error = null
        scope.launch {
            try {
                val t = c.reply(system, turns.toList())
                turns += t
                vm.speaker.speak(t.text, tts, "coach-${turns.size}", 0.95f)
            } catch (e: CoachException) {
                error = e.message
            } finally {
                waiting = false
            }
        }
    }

    fun finish() {
        val c = coach ?: return
        listener.cancel()
        vm.speaker.stop()
        phase = Phase.GRADING
        error = null
        val transcript = turns.joinToString("\n") { t -> (if (t is Turn.Mine) "ALUNO: " else "PARCEIRO: ") + t.text }
        scope.launch {
            try {
                val f = c.feedback(lang, transcript, words)
                feedback = f
                vm.saveConversation(
                    lang, f.percent, (elapsed + 30) / 60,
                    f.corrections.take(3).map { it.corrected to "Você disse: ${it.original}\n${it.explanation}" },
                )
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                phase = Phase.RESULT
            } catch (e: CoachException) {
                error = e.message
                phase = Phase.TALK
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Palette.Cream).imePadding()) {
        Row(
            Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Fechar") }
            Column(Modifier.weight(1f)) {
                Text("CONVERSA · ${lang.label.uppercase()}", color = lang.color(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(theme.ifBlank { "Conversa livre" }, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            if (phase == Phase.TALK) {
                Text("%d:%02d".format(elapsed / 60, elapsed % 60), color = Palette.Muted, fontWeight = FontWeight.SemiBold)
            }
        }

        AnimatedContent(
            phase, label = "phase", modifier = Modifier.weight(1f),
            transitionSpec = { (fadeIn(tween(220, delayMillis = 80)) + slideInVertically(tween(260)) { it / 20 }) togetherWith fadeOut(tween(90)) },
        ) { ph ->
            when (ph) {
                Phase.INTRO -> Intro(lang, theme, words, model, hasKey = coach != null, onSettings = onSettings) {
                    phase = Phase.TALK
                    startedAt = System.currentTimeMillis()
                    ask()
                }
                Phase.TALK -> Talk(vm, lang, tts, turns, waiting, partial.takeIf { listening })
                Phase.GRADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = lang.color())
                        Spacer(Modifier.height(16.dp))
                        Text("Avaliando a sua fala…", color = Palette.Muted)
                    }
                }
                Phase.RESULT -> feedback?.let { Result(vm, lang, tts, it, words) }
            }
        }

        error?.let {
            Text(
                it, color = Palette.Bad, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().background(Palette.Bad.copy(alpha = 0.08f)).padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }

        // Barra de baixo: microfone, conferir a transcrição, terminar
        if (phase == Phase.TALK || phase == Phase.RESULT) {
            Column(
                Modifier.fillMaxWidth().background(Color.White).windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 12.dp).animateContentSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (phase == Phase.RESULT) {
                    BottomButton("Concluir", Palette.Ink, Modifier.fillMaxWidth()) { onClose() }
                } else if (draft != null) {
                    Text("Confira o que o celular entendeu. Pode corrigir à mão ou gravar de novo.", color = Palette.Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft!!, onValueChange = { draft = it }, modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = lang.color(), unfocusedBorderColor = Palette.Line),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BottomButton("Gravar de novo", Palette.Sand, Modifier.weight(1f), dark = false) {
                            draft = null
                            mic { partial = ""; listener.transcribe(tts, { partial = it }) { r -> draft = r?.takeIf { it.isNotBlank() } ?: draft.also { error = "Não entendi. Tente de novo." } } }
                        }
                        BottomButton("Enviar", lang.color(), Modifier.weight(1f), enabled = !draft.isNullOrBlank() && !waiting) {
                            turns += Turn.Mine(draft!!.trim())
                            draft = null
                            ask()
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val mine = turns.count { it is Turn.Mine }
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (listening) "Ouvindo… fale e faça uma pausa no fim" else if (waiting) "Esperando a resposta…" else "Toque no microfone e responda",
                                fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                            )
                            Text("$mine fala${if (mine == 1) "" else "s"} suas · meta: 5 a 10 min", color = Palette.Muted, fontSize = 12.sp)
                        }
                        val pulse by animateFloatAsState(if (listening) 1f + level * 0.25f else 1f, label = "pulse")
                        Box(
                            Modifier.size(64.dp).scale(pulse).clip(CircleShape)
                                .background(if (listening) Palette.Bad else lang.color())
                                .clickable(enabled = !waiting) {
                                    if (listening) {
                                        listener.stopListening()
                                    } else {
                                        vm.speaker.stop()
                                        error = null
                                        mic {
                                            partial = ""
                                            listener.transcribe(tts, { partial = it }) { r ->
                                                if (r.isNullOrBlank()) error = "Não entendi. Tente de novo, mais perto do microfone." else draft = r
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) { Icon(AppIcons.Mic, "Falar", tint = Color.White, modifier = Modifier.size(28.dp)) }
                    }
                    if (turns.count { it is Turn.Mine } >= 2) {
                        Spacer(Modifier.height(10.dp))
                        BottomButton("Terminar e ver a nota", Palette.Ink, Modifier.fillMaxWidth(), enabled = !waiting && !listening) { finish() }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomButton(label: String, bg: Color, modifier: Modifier, dark: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.height(50.dp).clip(RoundedCornerShape(25.dp)).background(if (enabled) bg else Palette.Line)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (dark && enabled) Color.White else Palette.Ink, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun Intro(lang: Lang, theme: String, words: List<String>, model: CoachModel, hasKey: Boolean, onSettings: () -> Unit, onStart: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text(
                if (lang == Lang.DE) "Conversa em alemão, no seu nível" else "Conversation at C1",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "O Claude monta uma cena com o tema da semana e conversa com você. Ele não corrige no meio, para não travar. No fim vêm 3 correções, as palavras-alvo que você usou e a nota de fala. As correções viram cartões.",
                color = Palette.Muted,
            )
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).border(1.dp, Palette.Line, RoundedCornerShape(18.dp)).padding(16.dp)) {
                Text("Tema", color = Palette.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(theme.ifBlank { "Conversa livre" }, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Text("Tente usar", color = Palette.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    words.forEach { w ->
                        Text(w, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(lang.color().copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }
        }
        item {
            Text(
                "Como funciona: toque no microfone, fale e faça uma pausa. Confira o texto que o celular entendeu e envie. O Claude não ouve o áudio, só o texto. A pronúncia fica com a checagem do shadowing.",
                color = Palette.Muted, fontSize = 13.sp,
            )
        }
        item {
            Text("Modelo: ${model.label} · ${model.cost}", color = Palette.Faint, fontSize = 12.sp)
        }
        item {
            if (hasKey) {
                BottomButton("Começar a conversa", lang.color(), Modifier.fillMaxWidth(), onClick = onStart)
            } else {
                Column {
                    Text("Falta a chave da API do Claude. Ela fica cifrada só no seu celular.", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    BottomButton("Colar a chave nas configurações", Palette.Ink, Modifier.fillMaxWidth(), onClick = onSettings)
                }
            }
        }
    }
}

@Composable
private fun Talk(vm: AppViewModel, lang: Lang, tts: String, turns: List<Turn>, waiting: Boolean, partial: String?) {
    val state = rememberLazyListState()
    val speaking by vm.speaker.speaking.collectAsState()
    LaunchedEffect(turns.size, waiting, partial) {
        val n = turns.size + (if (waiting) 1 else 0) + (if (partial != null) 1 else 0)
        if (n > 0) state.animateScrollToItem(n - 1)
    }
    LazyColumn(state = state, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        itemsIndexed(turns) { i, t ->
            val mine = t is Turn.Mine
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                val id = "coach-${i + 1}"
                Column(
                    Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (mine) lang.color().copy(alpha = 0.10f) else Color.White)
                        .border(1.dp, if (mine) Color.Transparent else Palette.Line, RoundedCornerShape(18.dp))
                        .clickable(enabled = !mine) { vm.speaker.speak(t.text, tts, id, 0.95f) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(t.text, fontSize = 16.sp, color = Palette.Ink)
                    if (!mine) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.Volume, null, tint = if (speaking?.id == id) lang.color() else Palette.Faint, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (speaking?.id == id) "lendo…" else "toque para ouvir", color = Palette.Faint, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        if (partial != null) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        partial.ifBlank { "…" }, color = Palette.Muted, fontSize = 16.sp,
                        modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp)).background(Palette.Sand).padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
        if (waiting) {
            item {
                Row(Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White).border(1.dp, Palette.Line, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = lang.color(), strokeWidth = 2.dp)
                }
            }
        }
    }
}

@Composable
private fun Result(vm: AppViewModel, lang: Lang, tts: String, f: Feedback, words: List<String>) {
    val context = LocalContext.current
    val checker = remember { PronunciationChecker(context) }
    val mic = rememberMic()
    val retries = remember { mutableStateMapOf<Int, Int>() }
    DisposableEffect(Unit) { onDispose { checker.cancel() } }
    Box {
        if (f.percent >= 70) Confetti(Modifier.fillMaxSize(), listOf(lang.color(), Palette.Clay, Palette.Ok))
        LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center) {
                        ProgressRing(f.percent / 100f, lang.color(), size = 72.dp, stroke = 7.dp)
                        Text("${f.percent}", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("Nota de fala", style = MaterialTheme.typography.titleLarge)
                        Text(f.summary, color = Palette.Muted, fontSize = 14.sp)
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).border(1.dp, Palette.Line, RoundedCornerShape(18.dp)).padding(16.dp)) {
                    f.criteria.forEach { c ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text("${c.score.coerceIn(0, 5)}/5", fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Line)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(c.score.coerceIn(0, 5) / 5f).clip(RoundedCornerShape(3.dp)).background(lang.color()))
                        }
                        Text(c.note, color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
                    }
                }
            }
            item {
                val used = f.targetWordsUsed.map { Grading.norm(it) }.toSet()
                Column {
                    Text("Palavras-alvo · ${words.count { Grading.norm(it) in used }} de ${words.size}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        words.forEach { w ->
                            val ok = Grading.norm(w) in used
                            Text(
                                (if (ok) "✓ " else "") + w, fontSize = 14.sp, color = if (ok) Palette.Ok else Palette.Muted,
                                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (ok) Palette.OkSoft else Palette.Sand).padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
            item { Text("Refaça em voz alta · viraram cartões", style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(f.corrections.take(3)) { i, c ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).border(1.dp, Palette.Line, RoundedCornerShape(18.dp)).padding(16.dp)) {
                    Text(c.original, color = Palette.Muted, textDecoration = TextDecoration.LineThrough, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(c.corrected, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(c.explanation, color = Palette.Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clip(RoundedCornerShape(18.dp)).background(Palette.Sand).clickable { vm.speaker.speak(c.corrected, tts, "fix-$i", 0.9f) }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text("Ouvir", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Box(
                            Modifier.clip(RoundedCornerShape(18.dp)).background(lang.color()).clickable {
                                mic { checker.check(c.corrected, tts) { r -> retries[i] = r?.score ?: -1 } }
                            }.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) { Text("Repetir", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
                        retries[i]?.let { s ->
                            Text(if (s < 0) "não entendi" else "$s% das palavras", color = if (s >= 80) Palette.Ok else Palette.Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
