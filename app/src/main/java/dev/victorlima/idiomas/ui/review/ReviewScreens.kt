package dev.victorlima.idiomas.ui.review

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.data.Card
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.Rating
import dev.victorlima.idiomas.data.Srs
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.components.Confetti
import dev.victorlima.idiomas.ui.components.LangBadge
import dev.victorlima.idiomas.ui.components.ProgressRing
import dev.victorlima.idiomas.ui.lesson.Pill
import dev.victorlima.idiomas.ui.lesson.Stat
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.ReadingStyle
import dev.victorlima.idiomas.ui.theme.color
import dev.victorlima.idiomas.ui.theme.soft
import java.time.LocalDate

/** Remove plural e observações para a voz ler só a palavra. */
fun speakable(term: String) = term.substringBefore(",").substringBefore("(").substringBefore("/").trim()

/* ---------------------------------------------------------------------------
 * Aba Revisar: o baralho de cada idioma e os seus cartões.
 * ------------------------------------------------------------------------- */

@Composable
fun ReviewTab(vm: AppViewModel, progress: Progress, onStudy: (Lang) -> Unit) {
    var adding by remember { mutableStateOf<Lang?>(null) }
    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Revisar", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Repetição espaçada: cada palavra volta no dia certo, antes de você esquecer.",
                color = Palette.Muted,
            )
        }
        items(Lang.entries) { l -> DeckCard(vm, progress, l, onStudy = { onStudy(l) }, onAdd = { adding = l }) }
        val mine = progress.customCards
        if (mine.isNotEmpty()) {
            item { Text("Seus cartões", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                        .border(1.dp, Palette.Line, RoundedCornerShape(18.dp)),
                ) {
                    mine.reversed().forEachIndexed { i, c ->
                        if (i > 0) HorizontalDivider(color = Palette.Sand)
                        Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            LangBadge(Lang.of(c.lang))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.front, fontWeight = FontWeight.Medium)
                                Text(c.back, color = Palette.Muted, fontSize = 13.sp)
                            }
                            IconButton(onClick = { vm.deleteCard(c.id) }) {
                                Icon(Icons.Filled.Delete, "Apagar cartão", tint = Palette.Faint)
                            }
                        }
                    }
                }
            }
        }
    }
    adding?.let { l -> AddCardSheet(l, onDismiss = { adding = null }) { f, b -> vm.addCard(l, f, b) } }
}

@Composable
private fun DeckCard(vm: AppViewModel, progress: Progress, lang: Lang, onStudy: () -> Unit, onAdd: () -> Unit) {
    val c = vm.deck.counts(lang, progress)
    val todo = c.due + c.newAvailable
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(24.dp))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LangBadge(lang)
            Spacer(Modifier.width(10.dp))
            Text(lang.label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            ProgressRing(if (c.total == 0) 0f else c.learned.toFloat() / c.total, lang.color(), size = 40.dp, stroke = 4.dp)
        }
        Spacer(Modifier.height(14.dp))
        Row {
            Stat("${c.due}", "para revisar", Modifier.weight(1f))
            Stat("${c.newAvailable}", "novos hoje", Modifier.weight(1f))
            Stat("${c.learned}", "no baralho", Modifier.weight(1f))
            Stat("${c.mature}", "maduros", Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val bg by animateColorAsState(if (todo > 0) lang.color() else Palette.OkSoft, label = "study")
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(bg)
                    .clickable(enabled = todo > 0, onClick = onStudy)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    if (todo > 0) "Estudar $todo cartões" else "Tudo em dia",
                    color = if (todo > 0) Color.White else Palette.Ok,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(Palette.Sand).clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, "Adicionar cartão") }
        }
        if (c.total > 0 && c.learned == 0 && c.newAvailable == 0 && c.due == 0) {
            Spacer(Modifier.height(8.dp))
            Text("As palavras novas entram no dia de cada lição.", color = Palette.Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun AddCardSheet(lang: Lang, onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Palette.Cream) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding()) {
            Text("Novo cartão de ${lang.label.lowercase()}", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            AddCardForm(lang, onAdd = onAdd)
        }
    }
}

@Composable
fun AddCardForm(lang: Lang, frontLabel: String? = null, backLabel: String? = null, onAdd: (String, String) -> Unit) {
    var front by rememberSaveable { mutableStateOf("") }
    var back by rememberSaveable { mutableStateOf("") }
    var added by rememberSaveable { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = lang.color(), unfocusedBorderColor = Palette.Line,
        focusedLabelColor = lang.color(), focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            front, { front = it },
            label = { Text(frontLabel ?: if (lang == Lang.DE) "Frente: palavra em alemão (com artigo)" else "Frente") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
            shape = RoundedCornerShape(12.dp), colors = colors, modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            back, { back = it },
            label = { Text(backLabel ?: if (lang == Lang.DE) "Verso: significado em português" else "Verso") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(12.dp), colors = colors, modifier = Modifier.fillMaxWidth(), minLines = 2,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill("Adicionar ao baralho", Icons.Filled.Add, filled = front.isNotBlank() && back.isNotBlank(), accent = lang.color()) {
                if (front.isNotBlank() && back.isNotBlank()) {
                    onAdd(front, back)
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    front = ""; back = ""; added++
                }
            }
            Spacer(Modifier.width(12.dp))
            AnimatedVisibility(added > 0) {
                Text("$added adicionado${if (added > 1) "s" else ""}", color = Palette.Ok, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}

/* ---------------------------------------------------------------------------
 * Sessão de revisão: um cartão por vez, vira ao tocar, quatro botões de resposta.
 * ------------------------------------------------------------------------- */

@Composable
fun ReviewSession(vm: AppViewModel, lang: Lang, preferBlock: String?, onClose: () -> Unit) {
    val tts = remember { vm.ttsTag(lang) }
    val queue = remember {
        mutableStateListOf<Card>().apply { addAll(vm.deck.queue(lang, vm.progress.value, preferBlock)) }
    }
    val initial = remember { queue.size }
    var pos by rememberSaveable { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var answered by rememberSaveable { mutableIntStateOf(0) }
    var right by rememberSaveable { mutableIntStateOf(0) }
    val progress by vm.progress.collectAsState()
    val haptics = LocalHapticFeedback.current
    val finished = pos >= queue.size

    BackHandler { vm.speaker.stop(); onClose() }

    Box(Modifier.fillMaxSize().background(Palette.Cream)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 4.dp, end = 20.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { vm.speaker.stop(); onClose() }) { Icon(Icons.Filled.Close, "Fechar revisão") }
                val frac by animateFloatAsState(
                    if (queue.isEmpty()) 1f else pos.toFloat() / queue.size, spring(stiffness = Spring.StiffnessLow), label = "rv",
                )
                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Palette.Line)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(RoundedCornerShape(4.dp)).background(lang.color()))
                }
                Spacer(Modifier.width(12.dp))
                Text("${(queue.size - pos).coerceAtLeast(0)}", fontWeight = FontWeight.SemiBold, color = Palette.Muted)
            }

            if (finished) {
                Done(lang, answered, right, initial, onClose)
            } else {
                val card = queue[pos]
                val state = progress.cards[card.id]
                LaunchedEffect(pos) {
                    revealed = false
                    if (!card.custom) vm.speaker.speak(speakable(card.front), tts, "rv-${card.id}", 0.9f)
                }
                AnimatedContent(
                    targetState = pos,
                    transitionSpec = {
                        (slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it / 6 } + fadeIn(tween(220))) togetherWith
                            (slideOutVertically(tween(180)) { -it / 8 } + fadeOut(tween(150)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "card",
                ) { p ->
                    if (p < queue.size) FlipCard(queue[p], lang, revealed && p == pos, isNew = state == null && p == pos, tts, vm) { revealed = true }
                }
                // Botões
                Column(
                    Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    AnimatedContent(revealed, label = "btns") { open ->
                        if (!open) {
                            Box(
                                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(Palette.Ink)
                                    .clickable { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); revealed = true },
                                contentAlignment = Alignment.Center,
                            ) { Text("Mostrar resposta", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
                        } else {
                            val now = System.currentTimeMillis()
                            val today = LocalDate.now().toString()
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Rating.entries.forEach { r ->
                                    val (bg, fg) = when (r) {
                                        Rating.AGAIN -> Palette.BadSoft to Palette.Bad
                                        Rating.HARD -> Palette.WarnSoft to Palette.Warn
                                        Rating.GOOD -> Palette.OkSoft to Palette.Ok
                                        Rating.EASY -> Palette.EnglishSoft to Palette.English
                                    }
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(bg)
                                            .clickable {
                                                haptics.performHapticFeedback(if (r == Rating.AGAIN) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                                                val next = Srs.schedule(state, r, now, today)
                                                vm.rate(card, r)
                                                answered++
                                                if (r != Rating.AGAIN) right++
                                                // Cartões que voltam em minutos entram de novo no fim da sessão.
                                                if (next.due - now < 20 * 60_000L) queue.add(card)
                                                revealed = false
                                                pos++
                                            }
                                            .padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(r.label, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text(Srs.preview(state, r, now, today), color = fg.copy(alpha = 0.75f), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlipCard(card: Card, lang: Lang, revealed: Boolean, isNew: Boolean, tts: String, vm: AppViewModel, onTap: () -> Unit) {
    val rot by animateFloatAsState(if (revealed) 180f else 0f, tween(420, easing = FastOutSlowInEasing), label = "flip")
    LaunchedEffect(revealed) {
        if (revealed && card.custom) vm.speaker.speak(card.back, tts, "rvb-${card.id}", 0.95f)
    }
    Box(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .graphicsLayer { rotationY = rot; cameraDistance = 16f * density }
                .clip(RoundedCornerShape(28.dp))
                .background(if (rot <= 90f) Color.White else lang.soft())
                .border(1.dp, if (rot <= 90f) Palette.Line else lang.color().copy(alpha = 0.25f), RoundedCornerShape(28.dp))
                .clickable(enabled = !revealed, onClick = onTap)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (rot <= 90f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isNew) {
                        Text(
                            "NOVA", color = Palette.ClayDeep, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Palette.Sand).padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                    Text(card.front, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    SpeakButton(lang) { vm.speaker.speak(speakable(card.front), tts, "rv-${card.id}", 0.85f) }
                    Spacer(Modifier.height(24.dp))
                    Text("Tente lembrar, depois toque", color = Palette.Faint, fontSize = 13.sp)
                }
            } else {
                Column(Modifier.graphicsLayer { rotationY = 180f }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(card.front, color = Palette.Muted, fontSize = 16.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.width(40.dp).height(2.dp).background(lang.color().copy(alpha = 0.4f)))
                    Spacer(Modifier.height(14.dp))
                    Text(card.back, style = ReadingStyle.copy(fontSize = 24.sp, lineHeight = 32.sp), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    SpeakButton(lang) {
                        if (card.custom) vm.speaker.speak(card.back, tts, "rvb-${card.id}", 0.9f)
                        else vm.speaker.speak(speakable(card.front), tts, "rv-${card.id}", 0.85f)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeakButton(lang: Lang, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(lang.color()).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(AppIcons.Volume, "Ouvir", tint = Color.White, modifier = Modifier.size(24.dp)) }
}

@Composable
private fun Done(lang: Lang, answered: Int, right: Int, initial: Int, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        if (answered > 0) Confetti(Modifier.fillMaxSize(), listOf(lang.color(), Palette.Clay, Palette.Ok, Color(0xFFF2C14E)))
        var show by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { show = true }
        AnimatedVisibility(
            show,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) + fadeIn(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Box(Modifier.size(96.dp).clip(CircleShape).background(Palette.Ok), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Trophy, null, tint = Color.White, modifier = Modifier.size(48.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(if (initial == 0) "Nada para revisar agora" else "Revisão concluída", style = MaterialTheme.typography.headlineMedium)
                if (answered > 0) {
                    Text("$initial cartões · ${right * 100 / answered}% de acertos nas respostas", color = Palette.Muted, textAlign = TextAlign.Center)
                } else {
                    Text("Volte mais tarde: os cartões aparecem no dia certo.", color = Palette.Muted, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(24.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(26.dp)).background(Palette.Ink).clickable(onClick = onClose)
                        .padding(horizontal = 28.dp, vertical = 14.dp),
                ) { Text("Voltar", color = Color.White, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
