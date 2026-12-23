package dev.victorlima.idiomas.ui.shadow

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.audio.PronunciationChecker
import dev.victorlima.idiomas.audio.SpeechCheck
import dev.victorlima.idiomas.audio.VoiceRecorder
import dev.victorlima.idiomas.data.ShadowText
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.ReadingStyle
import dev.victorlima.idiomas.ui.theme.color
import dev.victorlima.idiomas.ui.theme.soft
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val speeds = listOf(0.7f to "0,7×", 0.85f to "0,85×", 1f to "1×")

@Composable
fun ShadowingScreen(vm: AppViewModel, textId: String, onClose: () -> Unit) {
    val text = remember(textId) { vm.library.shadowText(textId) }
    val context = LocalContext.current
    val recorder = remember { VoiceRecorder(context) }
    val checker = remember { PronunciationChecker(context) }
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1000); seconds++ } }
    DisposableEffect(Unit) {
        onDispose {
            recorder.release(); checker.cancel(); vm.speaker.stop()
            text?.let { vm.addShadowing(seconds.coerceAtMost(30 * 60), it.lang) }
        }
    }
    BackHandler { onClose() }

    Box(Modifier.fillMaxSize().background(Palette.Cream)) {
        if (text == null) { Text("Texto não encontrado.", Modifier.align(Alignment.Center)); return@Box }
        var mode by rememberSaveable { mutableIntStateOf(0) }
        var speed by rememberSaveable { mutableFloatStateOf(0.85f) }
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 4.dp, end = 16.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Fechar") }
                Column(Modifier.weight(1f)) {
                    Text("SHADOWING · ${text.lang.label.uppercase()}", color = text.lang.color(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(text.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
            }
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Segmented(listOf("Frases", "Texto todo"), mode, text.lang.color()) { mode = it; vm.speaker.stop(); recorder.stopPlaying() }
                Spacer(Modifier.weight(1f))
                Segmented(speeds.map { it.second }, speeds.indexOfFirst { it.first == speed }, Palette.Ink, compact = true) { speed = speeds[it].first }
            }
            AnimatedContent(mode, label = "mode", modifier = Modifier.weight(1f), transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }) { m ->
                if (m == 0) SentenceMode(vm, text, speed, recorder, checker) else WholeMode(vm, text, speed, recorder)
            }
        }
    }
}

@Composable
private fun Segmented(items: List<String>, selected: Int, accent: Color, compact: Boolean = false, onPick: (Int) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(20.dp)).background(Palette.Sand).padding(3.dp)) {
        items.forEachIndexed { i, s ->
            val bg by animateColorAsState(if (i == selected) accent else Color.Transparent, label = "seg")
            Text(
                s, color = if (i == selected) Color.White else Palette.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(17.dp)).background(bg).clickable { onPick(i) }.padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 7.dp),
            )
        }
    }
}

/** Pede o microfone quando precisa; devolve uma função que roda a ação depois da permissão. */
@Composable
fun rememberMic(): ((() -> Unit) -> Unit) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) pending?.invoke()
        pending = null
    }
    return { action ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) action()
        else { pending = action; launcher.launch(Manifest.permission.RECORD_AUDIO) }
    }
}

@Composable
private fun SentenceMode(vm: AppViewModel, text: ShadowText, speed: Float, recorder: VoiceRecorder, checker: PronunciationChecker) {
    val pager = rememberPagerState { text.sentences.size }
    val tts = remember { vm.ttsTag(text.lang) }
    val mic = rememberMic()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val speaking by vm.speaker.speaking.collectAsState()
    val recording by recorder.recording.collectAsState()
    val playing by recorder.playing.collectAsState()
    val listening by checker.listening.collectAsState()
    val level by checker.level.collectAsState()
    val checks = remember { mutableStateMapOf<Int, SpeechCheck?>() }
    var recorded by remember { mutableStateOf(setOf<Int>()) }
    val accent = text.lang.color()

    LaunchedEffect(pager.currentPage) {
        if (recording) recorder.stop()
        delay(250)
        vm.speaker.speak(text.sentences[pager.currentPage], tts, "sh-${text.id}-${pager.currentPage}", speed)
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Frase ${pager.currentPage + 1} de ${text.sentences.size}",
            color = Palette.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) { i ->
            val s = text.sentences[i]
            val sid = "sh-${text.id}-$i"
            val sp = speaking
            Column(
                Modifier.fillMaxSize().padding(vertical = 12.dp).clip(RoundedCornerShape(24.dp)).background(Color.White)
                    .border(1.dp, Palette.Line, RoundedCornerShape(24.dp)).verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                val check = checks[i]
                val annotated = buildAnnotatedString {
                    if (check != null) {
                        check.words.forEachIndexed { k, (w, ok) ->
                            if (k > 0) append(" ")
                            pushStyle(SpanStyle(color = if (ok) Palette.Ok else Palette.Bad, background = if (ok) Color.Transparent else Palette.BadSoft))
                            append(w); pop()
                        }
                    } else {
                        append(s)
                        if (sp != null && sp.id == sid && sp.end > sp.start && sp.end <= s.length) {
                            addStyle(SpanStyle(background = text.lang.soft(), color = accent), sp.start, sp.end)
                        }
                    }
                }
                Text(annotated, style = ReadingStyle.copy(fontSize = 26.sp, lineHeight = 38.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                AnimatedVisibility(check != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    if (check != null) Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${check.score}% das palavras entendidas", fontWeight = FontWeight.Bold, color = if (check.score >= 80) Palette.Ok else Palette.Warn)
                        Text("O celular ouviu: “${check.heard}”", color = Palette.Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        // Controles
        Column(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val i = pager.currentPage
            val sentence = text.sentences[i]
            val key = "${text.id}-$i"
            Text(
                when {
                    recording -> "Gravando… fale a frase igual ao modelo"
                    listening -> "Ouvindo… diga a frase"
                    i in recorded -> "Compare: o ritmo e a melodia estão parecidos?"
                    else -> "Ouça, repita junto em voz alta e depois grave"
                },
                color = Palette.Muted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 10.dp),
            )
            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                RoundAction("Modelo", AppIcons.Volume, accent, active = speaking?.id == "sh-${text.id}-$i") {
                    recorder.stopPlaying(); vm.speaker.speak(sentence, tts, "sh-${text.id}-$i", speed)
                }
                RoundAction(if (recording) "Parar" else "Gravar", if (recording) AppIcons.Stop else AppIcons.Mic, Palette.Bad, active = recording, big = true) {
                    if (recording) {
                        recorder.stop(); recorded = recorded + i
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    } else mic {
                        vm.speaker.stop()
                        if (recorder.start(key)) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                RoundAction("Minha voz", AppIcons.Play, Palette.Ink, active = playing, enabled = i in recorded || recorder.has(key)) {
                    vm.speaker.stop(); recorder.play(key)
                }
                RoundAction("Comparar", AppIcons.Compare, Palette.ClayDeep, enabled = i in recorded || recorder.has(key)) {
                    scope.launch {
                        recorder.stopPlaying()
                        vm.speaker.speak(sentence, tts, "sh-${text.id}-$i", speed)
                        delay(300)
                        while (vm.speaker.speaking.value != null) delay(100)
                        delay(250)
                        recorder.play(key)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            val scale by animateFloatAsState(if (listening) 1f + level * 0.08f else 1f, label = "lvl")
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).scale(scale).clip(RoundedCornerShape(26.dp))
                    .background(if (listening) Palette.Ok else Palette.Sand)
                    .clickable(enabled = checker.available) {
                        if (listening) checker.stopListening()
                        else mic {
                            vm.speaker.stop(); recorder.stopPlaying(); checks.remove(i)
                            checker.check(sentence, tts) { r -> checks[i] = r; haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        }
                    },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                Icon(AppIcons.Sparkle, null, tint = if (listening) Color.White else Palette.Clay, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when { !checker.available -> "Reconhecimento de voz indisponível"; listening -> "Ouvindo… toque para terminar"; else -> "Checar pronúncia" },
                    color = if (listening) Color.White else Palette.Ink, fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun WholeMode(vm: AppViewModel, text: ShadowText, speed: Float, recorder: VoiceRecorder) {
    val tts = remember { vm.ttsTag(text.lang) }
    val mic = rememberMic()
    val speaking by vm.speaker.speaking.collectAsState()
    val recording by recorder.recording.collectAsState()
    val playing by recorder.playing.collectAsState()
    var shadowRun by remember { mutableStateOf(false) }
    var showPt by rememberSaveable { mutableStateOf(false) }
    var hideText by rememberSaveable { mutableStateOf(false) }
    val key = "${text.id}-all"
    val sid = "shw-${text.id}"
    val accent = text.lang.color()

    // Quando a voz termina durante o shadowing, para a gravação.
    LaunchedEffect(speaking, shadowRun) {
        if (shadowRun && speaking == null) {
            delay(800)
            if (vm.speaker.speaking.value == null) { recorder.stop(); shadowRun = false }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(
                "1. Ouça uma vez sem ler.  2. Leia junto, em voz baixa.  3. Faça o shadowing: fale junto com a voz, imitando ritmo e entonação, e grave. Use fone, para o microfone pegar só você.",
                color = Palette.Muted, fontSize = 14.sp,
            )
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).border(1.dp, Palette.Line, RoundedCornerShape(20.dp)).padding(18.dp)) {
                if (hideText) {
                    Text("Texto escondido: só ouvido e boca.", color = Palette.Faint, style = ReadingStyle, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                } else {
                    val sp = speaking
                    val a = buildAnnotatedString {
                        append(text.text)
                        if (sp != null && sp.id == sid && sp.end > sp.start && sp.end <= text.text.length) addStyle(SpanStyle(background = text.lang.soft(), color = accent), sp.start, sp.end)
                    }
                    Text(a, style = ReadingStyle.copy(fontSize = 19.sp, lineHeight = 30.sp))
                }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(if (hideText) "Mostrar texto" else "Esconder texto", color = accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { hideText = !hideText }.padding(vertical = 6.dp))
                if (text.translation != null) Text(if (showPt) "Esconder tradução" else "Tradução", color = accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { showPt = !showPt }.padding(vertical = 6.dp))
            }
            AnimatedVisibility(showPt && text.translation != null) {
                Text(text.translation ?: "", color = Palette.Muted, style = ReadingStyle.copy(fontSize = 16.sp, lineHeight = 24.sp, color = Palette.Muted))
            }
        }
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            RoundAction("Ouvir", AppIcons.Volume, accent, active = speaking?.id == sid && !shadowRun) {
                if (speaking?.id == sid) vm.speaker.stop() else { recorder.stopPlaying(); vm.speaker.speak(text.text, tts, sid, speed) }
            }
            RoundAction(if (shadowRun) "Parar" else "Shadowing", if (shadowRun) AppIcons.Stop else AppIcons.Mic, Palette.Bad, active = shadowRun, big = true) {
                if (shadowRun) { vm.speaker.stop(); recorder.stop(); shadowRun = false }
                else mic {
                    recorder.stopPlaying()
                    if (recorder.start(key)) { shadowRun = true; vm.speaker.speak(text.text, tts, sid, speed) }
                }
            }
            RoundAction("Minha voz", AppIcons.Play, Palette.Ink, active = playing, enabled = !recording && recorder.has(key)) {
                vm.speaker.stop(); recorder.play(key)
            }
        }
    }
}

@Composable
private fun RoundAction(label: String, icon: ImageVector, color: Color, active: Boolean = false, enabled: Boolean = true, big: Boolean = false, onClick: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val p by pulse.animateFloat(1f, 1.1f, infiniteRepeatable(tween(550, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")
    val size = if (big) 72.dp else 56.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(size).scale(if (active) p else 1f).clip(CircleShape)
                .background(if (!enabled) Palette.Line else if (active || big) color else color.copy(alpha = 0.12f))
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, tint = if (!enabled) Palette.Faint else if (active || big) Color.White else color, modifier = Modifier.size(if (big) 30.dp else 24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) Palette.Ink else Palette.Faint)
    }
}
