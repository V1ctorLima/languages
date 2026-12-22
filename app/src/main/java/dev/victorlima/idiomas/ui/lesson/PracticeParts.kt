package dev.victorlima.idiomas.ui.lesson

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.data.ChoicePart
import dev.victorlima.idiomas.data.DictationPart
import dev.victorlima.idiomas.data.FillPart
import dev.victorlima.idiomas.data.GradeEntry
import dev.victorlima.idiomas.data.Grading
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.Score
import dev.victorlima.idiomas.data.SummaryPart
import dev.victorlima.idiomas.data.TimerPart
import dev.victorlima.idiomas.data.WordStatsPart
import dev.victorlima.idiomas.data.WritePart
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.components.ProgressRing
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.ReadingStyle
import dev.victorlima.idiomas.ui.theme.color
import dev.victorlima.idiomas.ui.theme.soft
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.Normalizer

/* ---------------------------------------------------------------------------
 * Baralho de exercícios: um item por vez, com correção na hora e resultado no fim.
 * ------------------------------------------------------------------------- */

private enum class Verdict { RIGHT, ALMOST, WRONG }

@Composable
private fun Deck(
    id: String,
    count: Int,
    title: String,
    ctx: LessonCtx,
    progress: Progress,
    item: @Composable (index: Int, onNext: (Boolean) -> Unit) -> Unit,
) {
    val saved = progress.scores[id]
    // O ponto onde você parou fica no ViewModel: voltar para "Entender" e retornar não recomeça do zero.
    val kept = ctx.vm.practiceState[id]
    var index by rememberSaveable(id) { mutableIntStateOf(kept?.first ?: 0) }
    val results = remember(id) { mutableStateListOf<Boolean>().apply { kept?.second?.let { addAll(it) } } }
    LaunchedEffect(index, results.size) { ctx.vm.practiceState[id] = index to results.toList() }
    val accent = ctx.lang.color()

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (saved == null) Text("${(index + 1).coerceAtMost(count)} de $count", color = Palette.Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        // Segmentos de progresso: verde certo, vermelho errado.
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(count) { i ->
                val target = when {
                    saved != null -> if (i < saved.correct) Palette.Ok else Palette.Line
                    i < results.size -> if (results[i]) Palette.Ok else Palette.Bad
                    i == index -> Palette.Ink
                    else -> Palette.Line
                }
                val c by animateColorAsState(target, tween(300), label = "seg")
                Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(c))
            }
        }
        Spacer(Modifier.height(12.dp))
        if (saved != null) {
            ResultCard(saved, accent) {
                results.clear()
                index = 0
                ctx.vm.resetExercise(id, count)
            }
        } else {
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 2 } + fadeIn()) togetherWith
                        (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(150)))
                },
                label = "deck",
            ) { i ->
                if (i < count) {
                    item(i) { ok ->
                        if (results.size == i) results.add(ok)
                        if (i + 1 >= count) {
                            ctx.vm.setScore(id, Score(results.count { it }, count))
                        } else {
                            index = i + 1
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(score: Score, accent: Color, onRetry: () -> Unit) {
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    val shown by animateIntAsState(if (start) score.percent else 0, tween(900), label = "pct")
    val msg = when {
        score.percent >= 90 -> "Excelente!"
        score.percent >= 70 -> "Muito bem"
        score.percent >= 50 -> "Quase lá"
        else -> "Vale revisar o conteúdo"
    }
    PartCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(if (start) score.percent / 100f else 0f, if (score.percent >= 70) Palette.Ok else accent, size = 72.dp, stroke = 7.dp) {
                Text("$shown%", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(msg, style = MaterialTheme.typography.titleMedium)
                Text("${score.correct} de ${score.total} certos", color = Palette.Muted)
                Spacer(Modifier.height(8.dp))
                Pill("Refazer", AppIcons.Shuffle, onClick = onRetry)
            }
        }
    }
}

/** Sacode o campo quando a resposta está errada. */
@Composable
private fun rememberShake(): Pair<Animatable<Float, *>, suspend () -> Unit> {
    val a = remember { Animatable(0f) }
    return a to suspend {
        for (x in listOf(14f, -12f, 9f, -6f, 3f, 0f)) a.animateTo(x, tween(45))
    }
}

@Composable
private fun Feedback(verdict: Verdict?, solution: String, extra: String? = null) {
    AnimatedVisibility(verdict != null, enter = fadeIn() + expandVertically()) {
        val ok = verdict == Verdict.RIGHT
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (ok) Palette.OkSoft else if (verdict == Verdict.ALMOST) Palette.WarnSoft else Palette.BadSoft)
                .padding(14.dp),
        ) {
            Text(
                when (verdict) {
                    Verdict.RIGHT -> "Certo!"
                    Verdict.ALMOST -> "Quase: confira acentos e tremas"
                    else -> "Ainda não"
                },
                fontWeight = FontWeight.Bold,
                color = if (ok) Palette.Ok else if (verdict == Verdict.ALMOST) Palette.Warn else Palette.Bad,
            )
            if (!ok) Text("Resposta: $solution", color = Palette.Ink, modifier = Modifier.padding(top = 2.dp))
            if (extra != null) Text(extra, color = Palette.Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun DeckButton(label: String, enabled: Boolean = true, accent: Color = Palette.Ink, onClick: () -> Unit) {
    val bg by animateColorAsState(if (enabled) accent else Palette.Line, label = "deckbtn")
    Box(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (enabled) Color.White else Palette.Muted, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AnswerField(
    value: String,
    onChange: (String) -> Unit,
    locked: Boolean,
    verdict: Verdict?,
    shakeX: Float,
    numeric: Boolean = false,
    placeholder: String = "Sua resposta",
    onDone: () -> Unit,
) {
    val border = when (verdict) {
        Verdict.RIGHT -> Palette.Ok
        Verdict.ALMOST -> Palette.Warn
        Verdict.WRONG -> Palette.Bad
        null -> Palette.Ink
    }
    OutlinedTextField(
        value = value,
        onValueChange = { if (!locked) onChange(it) },
        readOnly = locked,
        singleLine = true,
        placeholder = { Text(placeholder, color = Palette.Faint) },
        textStyle = ReadingStyle.copy(fontSize = 19.sp),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = if (numeric) KeyboardType.Ascii else KeyboardType.Text,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = border,
            unfocusedBorderColor = if (verdict == null) Palette.Line else border,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
        ),
        modifier = Modifier.fillMaxWidth().offset { IntOffset(shakeX.dp.roundToPx(), 0) },
    )
}

/** Mostra a lacuna "___" como um traço destacado. */
@Composable
private fun PromptText(prompt: String, accent: Color) {
    val parts = prompt.split("___")
    val text = androidx.compose.ui.text.buildAnnotatedString {
        parts.forEachIndexed { i, p ->
            append(p)
            if (i < parts.size - 1) {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = accent, fontWeight = FontWeight.Bold))
                append(" ____ ")
                pop()
            }
        }
    }
    Text(text, style = ReadingStyle.copy(fontSize = 20.sp, lineHeight = 29.sp))
}

@Composable
fun FillDeck(part: FillPart, ctx: LessonCtx, progress: Progress) {
    Deck(part.id, part.items.size, "Complete", ctx, progress) { i, onNext ->
        val item = part.items[i]
        val key = "${part.id}-$i"
        var text by rememberSaveable(key) { mutableStateOf("") }
        var verdict by remember(key) { mutableStateOf<Verdict?>(null) }
        val (shake, doShake) = rememberShake()
        val scope = rememberCoroutineScope()
        val haptics = LocalHapticFeedback.current
        val check = {
            if (text.isNotBlank() && verdict == null) {
                verdict = when {
                    Grading.isCorrect(text, item.answers) -> Verdict.RIGHT
                    Grading.isAlmost(text, item.answers) -> Verdict.ALMOST
                    else -> Verdict.WRONG
                }
                ctx.vm.setAnswer(key, text)
                if (verdict == Verdict.RIGHT) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                else { haptics.performHapticFeedback(HapticFeedbackType.LongPress); scope.launch { doShake() } }
            }
        }
        PartCard {
            Column {
                PromptText(item.prompt, ctx.lang.color())
                Spacer(Modifier.height(14.dp))
                AnswerField(text, { text = it }, verdict != null, verdict, shake.value, onDone = check)
                Feedback(verdict, item.answers.first())
                if (verdict == null) DeckButton("Verificar", text.isNotBlank(), onClick = check)
                else DeckButton("Continuar", accent = if (verdict == Verdict.RIGHT) Palette.Ok else Palette.Ink) { onNext(verdict == Verdict.RIGHT) }
            }
        }
    }
}

@Composable
fun DictationDeck(part: DictationPart, ctx: LessonCtx, progress: Progress) {
    Deck(part.id, part.items.size, "Ditado: escreva o que ouvir", ctx, progress) { i, onNext ->
        val item = part.items[i]
        val key = "${part.id}-$i"
        var text by rememberSaveable(key) { mutableStateOf("") }
        var verdict by remember(key) { mutableStateOf<Verdict?>(null) }
        val (shake, doShake) = rememberShake()
        val scope = rememberCoroutineScope()
        val haptics = LocalHapticFeedback.current
        val speaking by ctx.vm.speaker.speaking.collectAsState()
        val sid = "dict-$key"
        LaunchedEffect(key) {
            delay(350)
            ctx.vm.speaker.speak(item.audio, ctx.tts, sid, 0.9f)
        }
        val check = {
            if (text.isNotBlank() && verdict == null) {
                val ok = Grading.isCorrectNumber(text, item.answers) || Grading.isCorrect(text, item.answers)
                verdict = if (ok) Verdict.RIGHT else Verdict.WRONG
                ctx.vm.setAnswer(key, text)
                if (ok) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                else { haptics.performHapticFeedback(HapticFeedbackType.LongPress); scope.launch { doShake() } }
            }
        }
        PartCard {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val active = speaking?.id == sid
                    val sc by animateFloatAsState(if (active) 1.08f else 1f, spring(dampingRatio = 0.4f), label = "play")
                    Box(
                        Modifier
                            .size((64 * sc).dp)
                            .clip(CircleShape)
                            .background(ctx.lang.color())
                            .clickable { ctx.vm.speaker.speak(item.audio, ctx.tts, sid, 0.9f) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(AppIcons.Volume, "Ouvir", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Pill("Devagar", AppIcons.Slow) { ctx.vm.speaker.speak(item.audio, ctx.tts, sid, 0.65f) }
                }
                Spacer(Modifier.height(14.dp))
                AnswerField(text, { text = it }, verdict != null, verdict, shake.value, numeric = true, placeholder = "47, 3,90, 7:30, 4/1", onDone = check)
                Feedback(verdict, item.answers.first(), extra = if (verdict != null) "Áudio: ${item.audio}" else null)
                if (verdict == null) DeckButton("Verificar", text.isNotBlank(), onClick = check)
                else DeckButton("Continuar", accent = if (verdict == Verdict.RIGHT) Palette.Ok else Palette.Ink) { onNext(verdict == Verdict.RIGHT) }
            }
        }
    }
}

@Composable
fun ChoiceDeck(part: ChoicePart, ctx: LessonCtx, progress: Progress) {
    val listening = part.items.any { it.audio != null }
    Deck(part.id, part.items.size, if (listening) "Ouça e escolha" else "Escolha a resposta", ctx, progress) { i, onNext ->
        val item = part.items[i]
        val key = "${part.id}-$i"
        var chosen by remember(key) { mutableStateOf<Int?>(null) }
        val haptics = LocalHapticFeedback.current
        val sid = "mc-$key"
        if (item.audio != null) {
            LaunchedEffect(key) {
                delay(350)
                ctx.vm.speaker.speak(item.audio, ctx.tts, sid, 0.95f)
            }
        }
        PartCard {
            Column {
                if (item.audio != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                        Pill("Ouvir de novo", AppIcons.Volume, filled = true, accent = ctx.lang.color()) {
                            ctx.vm.speaker.speak(item.audio, ctx.tts, sid, 0.95f)
                        }
                    }
                }
                PromptText(item.prompt, ctx.lang.color())
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item.options.forEachIndexed { n, opt ->
                        val state = when {
                            chosen == null -> 0
                            n == item.answer -> 1
                            n == chosen -> 2
                            else -> 3
                        }
                        val bg by animateColorAsState(
                            when (state) { 1 -> Palette.OkSoft; 2 -> Palette.BadSoft; else -> Color.White }, tween(250), label = "optbg",
                        )
                        val bd by animateColorAsState(
                            when (state) { 1 -> Palette.Ok; 2 -> Palette.Bad; else -> Palette.Line }, tween(250), label = "optbd",
                        )
                        val scale by animateFloatAsState(if (state == 1) 1.02f else 1f, spring(dampingRatio = 0.4f), label = "optsc")
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .androidxScale(scale)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bg)
                                .border(1.5.dp, bd, RoundedCornerShape(14.dp))
                                .clickable(enabled = chosen == null) {
                                    chosen = n
                                    ctx.vm.setAnswer(key, n.toString())
                                    haptics.performHapticFeedback(if (n == item.answer) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress)
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(opt, fontSize = 16.sp, modifier = Modifier.weight(1f), color = if (state == 3) Palette.Muted else Palette.Ink)
                        }
                    }
                }
                if (chosen != null) {
                    DeckButton("Continuar", accent = if (chosen == item.answer) Palette.Ok else Palette.Ink) { onNext(chosen == item.answer) }
                }
            }
        }
    }
}

private fun Modifier.androidxScale(s: Float) = this.graphicsLayer { scaleX = s; scaleY = s }

/* ---------------------------------------------------------------------------
 * Escrita, formulários, cronômetro e resumo.
 * ------------------------------------------------------------------------- */

@Composable
fun WriteView(part: WritePart, ctx: LessonCtx, progress: Progress) {
    var text by rememberSaveable(part.id) { mutableStateOf(progress.texts[part.id] ?: "") }
    LaunchedEffect(text) {
        delay(600)
        if (text != (ctx.vm.progress.value.texts[part.id] ?: "")) ctx.vm.setText(part.id, text)
    }
    val words = Grading.wordCount(text)
    val frac by animateFloatAsState((words.toFloat() / part.minWords.coerceAtLeast(1)).coerceIn(0f, 1f), label = "words")
    val reached = words >= part.minWords
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Pen, null, tint = ctx.lang.color(), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Escreva sem tradutor e sem IA", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(part.placeholder, color = Palette.Faint) },
            minLines = if (part.minWords > 40) 8 else 4,
            textStyle = ReadingStyle.copy(fontSize = 17.sp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ctx.lang.color(),
                unfocusedBorderColor = Palette.Line,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Line)) {
                val c by animateColorAsState(if (reached) Palette.Ok else ctx.lang.color(), label = "wc")
                Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(RoundedCornerShape(3.dp)).background(c))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                if (part.minWords <= 20) "$words palavras" else "$words de ${part.minWords} palavras",
                color = if (reached) Palette.Ok else Palette.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        val week = ctx.week
        if (part.detect && week != null && week.targetWords.isNotEmpty() && text.isNotBlank()) {
            val used = Grading.hits(text, week.targetWords)
            val generic = Grading.genericHits(text, week.genericWords)
            Spacer(Modifier.height(10.dp))
            if (used.isNotEmpty()) {
                Text("Substitutos usados", fontSize = 13.sp, color = Palette.Muted, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                ChipsView(used, ctx, bg = Palette.OkSoft, fg = Palette.Ok)
                Spacer(Modifier.height(10.dp))
            }
            if (generic.isNotEmpty()) {
                Text("Palavras genéricas que ainda aparecem", fontSize = 13.sp, color = Palette.Muted, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                ChipsView(generic.map { "${it.first} × ${it.second}" }, ctx, bg = Palette.BadSoft, fg = Palette.Bad)
            }
        }
    }
}

@Composable
fun FieldsView(id: String, fields: List<String>, numeric: Boolean, ctx: LessonCtx, progress: Progress) {
    PartCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fields.forEachIndexed { j, label ->
                val key = "$id-$j"
                var v by rememberSaveable(key) { mutableStateOf(progress.answers[key] ?: "") }
                LaunchedEffect(v) {
                    delay(500)
                    if (v != (ctx.vm.progress.value.answers[key] ?: "")) ctx.vm.setAnswer(key, v)
                }
                OutlinedTextField(
                    value = v,
                    onValueChange = { v = it },
                    label = { Text(label) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
                        capitalization = if (numeric) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ctx.lang.color(),
                        unfocusedBorderColor = Palette.Line,
                        focusedLabelColor = ctx.lang.color(),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun fmtClock(s: Int) = "${s / 60}:${(s % 60).toString().padStart(2, '0')}"

@Composable
fun TimerView(part: TimerPart, ctx: LessonCtx) {
    var round by rememberSaveable(part.id) { mutableIntStateOf(0) }
    var left by rememberSaveable(part.id) { mutableIntStateOf(part.seconds.first()) }
    var running by rememberSaveable(part.id) { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val total = part.seconds[round]

    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(running) {
        while (running) {
            delay(1000)
            left -= 1
            if (left <= 0) {
                running = false
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                if (round + 1 < part.seconds.size) {
                    round += 1
                    left = part.seconds[round]
                }
            }
        }
    }
    PartCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(left.toFloat() / total, ctx.lang.color(), size = 112.dp, stroke = 8.dp) {
                Text(fmtClock(left), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (part.seconds.size > 1) {
                    Text("Rodada ${round + 1} de ${part.seconds.size}", fontWeight = FontWeight.SemiBold)
                } else {
                    Text("Cronômetro", fontWeight = FontWeight.SemiBold)
                }
                Pill(if (running) "Pausar" else if (left < total) "Continuar" else "Iniciar", AppIcons.Timer, filled = true, accent = ctx.lang.color()) {
                    running = !running
                }
                Pill("Zerar") {
                    running = false
                    round = 0
                    left = part.seconds.first()
                }
            }
        }
    }
}

private fun skillKey(label: String): String =
    Normalizer.normalize(label.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        .replace("uso do ", "").replace(" ", "_")

@Composable
fun SummaryView(part: SummaryPart, ctx: LessonCtx, progress: Progress) {
    val context = LocalContext.current
    val rows = part.groups.map { g ->
        val scores = g.ids.mapNotNull { progress.scores[it] }
        val c = scores.sumOf { it.correct }
        val t = scores.sumOf { it.total }
        Triple(g.label, Score(c, t), scores.size == g.ids.size)
    }
    val complete = rows.all { it.third }
    PartCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Resultado da semana", style = MaterialTheme.typography.titleMedium)
            rows.forEach { (label, s, done) ->
                val frac by animateFloatAsState(if (done) s.percent / 100f else 0f, tween(800), label = "sum")
                Column {
                    Row {
                        Text(label, modifier = Modifier.weight(1f))
                        Text(if (done) "${s.percent}%" else "falta fazer", color = if (done) Palette.Ink else Palette.Muted, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Palette.Line)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(RoundedCornerShape(4.dp)).background(ctx.lang.color()))
                    }
                }
            }
            DeckButton("Salvar no histórico", enabled = complete, accent = ctx.lang.color()) {
                val entries = rows.map { (label, s, _) ->
                    GradeEntry(
                        data = ctx.ref.date,
                        idioma = if (ctx.lang.code == "de") "alemao" else "ingles",
                        tipo = "semanal",
                        habilidade = skillKey(label),
                        nota = s.percent,
                        obs = "Check da semana ${ctx.week?.week ?: ""}".trim(),
                    )
                }
                ctx.vm.saveGrades(entries)
                android.widget.Toast.makeText(context, "Notas salvas na aba Testes", android.widget.Toast.LENGTH_SHORT).show()
            }
            if (!complete) Text("Faça todos os exercícios acima para liberar.", color = Palette.Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun WordStatsView(part: WordStatsPart, ctx: LessonCtx, progress: Progress) {
    val text = progress.texts[part.source] ?: ""
    val week = ctx.week
    PartCard {
        if (text.isBlank() || week == null) {
            Text("O texto de sábado ainda está vazio. Ele aparece aqui quando você escrever.", color = Palette.Muted)
        } else {
            val generic = Grading.genericHits(text, week.genericWords)
            val n = generic.sumOf { it.second }
            val w = Grading.wordCount(text).coerceAtLeast(1)
            val used = Grading.hits(text, week.targetWords).size
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row {
                    Stat("$n", "palavras genéricas", Modifier.weight(1f))
                    Stat(String.format(dev.victorlima.idiomas.ui.PtBr, "%.1f", n * 100f / w), "por 100 palavras", Modifier.weight(1f))
                    Stat("$used", "substitutos usados", Modifier.weight(1f))
                }
                if (generic.isNotEmpty()) ChipsView(generic.map { "${it.first} × ${it.second}" }, ctx, bg = Palette.BadSoft, fg = Palette.Bad)
            }
        }
    }
}

@Composable
fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, color = Palette.Muted, fontSize = 12.sp)
    }
}
