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
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.ui.components.LocalOpenReading
import dev.victorlima.idiomas.data.ReadingCapture
import dev.victorlima.idiomas.data.Card
import dev.victorlima.idiomas.data.CardPhase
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
import dev.victorlima.idiomas.ui.reading.openTranslator
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString

/** Remove plural e observações para a voz ler só a palavra. */
fun speakable(term: String) = term.substringBefore(",").substringBefore("(").substringBefore("/").trim()

/* ---------------------------------------------------------------------------
 * Aba Revisar: o baralho de cada idioma e os seus cartões.
 * ------------------------------------------------------------------------- */

@Composable
fun ReviewTab(
    vm: AppViewModel,
    progress: Progress,
    onStudy: (Lang, String?) -> Unit,
    onBrowse: (Lang) -> Unit,
    onShadow: (String) -> Unit,
    onConversation: (Lang) -> Unit = {},
) {
    var adding by remember { mutableStateOf<Lang?>(null) }
    var langCode by rememberSaveable { mutableStateOf(Lang.DE.code) }
    var section by rememberSaveable { mutableIntStateOf(0) }
    val lang = Lang.of(langCode)
    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Praticar", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Lang.entries.forEach { l ->
                    val sel = l == lang
                    val bg by animateColorAsState(if (sel) l.color() else Color.Transparent, label = "lbg")
                    Text(
                        l.native, color = if (sel) Color.White else Palette.Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(bg)
                            .border(1.5.dp, if (sel) Color.Transparent else Palette.Line, RoundedCornerShape(18.dp))
                            .clickable { langCode = l.code }.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.clip(RoundedCornerShape(20.dp)).background(Palette.Sand).padding(3.dp)) {
                listOf("Cartões", "Shadowing", "Conversa").forEachIndexed { i, t ->
                    val bg by animateColorAsState(if (section == i) Color.White else Color.Transparent, label = "sec")
                    Text(
                        t, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                        modifier = Modifier.clip(RoundedCornerShape(17.dp)).background(bg).clickable { section = i }.padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                }
            }
        }
        if (section == 0) {
            item { StudyCard(vm, progress, lang, onStudy = { onStudy(lang, null) }, onAdd = { adding = lang }, onBrowse = { onBrowse(lang) }) }
            item {
                val openReading = LocalOpenReading.current
                val avg = ReadingCapture.average(progress, lang, LocalDate.now().minusDays(6).toString(), LocalDate.now().toString())
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                        .border(1.dp, Palette.Line, RoundedCornerShape(18.dp)).clickable { openReading(lang, "") }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(lang.soft()), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Book, null, tint = lang.color())
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Leitura real", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (avg == null) "Cole um post, toque nas palavras novas e dê nota ao seu palpite."
                            else "Nesta semana: ${avg.second} ${if (avg.second == 1) "leitura" else "leituras"}, palpite médio ${"%.1f".format(avg.first)} de 3",
                            color = Palette.Muted, fontSize = 13.sp,
                        )
                    }
                }
            }
            item { Text("Baralhos", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }
            items(vm.deck.decks(lang, progress), key = { it.id }) { d ->
                val c = vm.deck.counts(lang, progress, d.id)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                        .border(1.dp, Palette.Line, RoundedCornerShape(18.dp))
                        .clickable(enabled = c.due + c.newAvailable > 0) { onStudy(lang, d.id) }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProgressRing(if (c.total == 0) 0f else c.learned.toFloat() / c.total, lang.color(), size = 40.dp, stroke = 4.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.title, fontWeight = FontWeight.SemiBold)
                        Text("${c.total} cartões · ${c.learned} no baralho", color = Palette.Muted, fontSize = 13.sp)
                    }
                    if (c.due > 0) CountChip("${c.due}", Palette.English)
                    if (c.newAvailable > 0) { Spacer(Modifier.width(6.dp)); CountChip("${c.newAvailable}", Palette.Ok) }
                }
            }
            item {
                Text("Azul: para revisar · verde: novos hoje. Toque num baralho para estudar só ele.", color = Palette.Muted, fontSize = 12.sp)
            }
            val mine = progress.customCards.filter { it.lang == lang.code }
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
        } else if (section == 2) {
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(lang.color()).clickable { onConversation(lang) }.padding(20.dp),
                ) {
                    Icon(AppIcons.Mic, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Conversa com o Claude", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "5 a 10 minutos sobre o tema da semana. Você fala, ele responde em voz alta. No fim: 3 correções, palavras-alvo e nota de fala.",
                        color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp,
                    )
                }
            }
            item {
                Text(
                    "Use também no check semanal de inglês (3 minutos). As notas ficam na aba Testes e não vão para o notas.json.",
                    color = Palette.Muted, fontSize = 13.sp,
                )
            }
        } else {
            item {
                Text(
                    "Shadowing: ouça uma frase e repita junto, imitando ritmo e entonação. Grave a sua voz, compare com o modelo e cheque a pronúncia.",
                    color = Palette.Muted,
                )
            }
            val texts = vm.library.shadowTexts(lang)
            items(texts, key = { it.id }) { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                        .border(1.dp, Palette.Line, RoundedCornerShape(18.dp)).clickable { onShadow(t.id) }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(lang.soft()), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Wave, null, tint = lang.color())
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, fontWeight = FontWeight.SemiBold)
                        Text("${t.subtitle} · ${t.sentences.size} frases", color = Palette.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    adding?.let { l -> AddCardSheet(l, onDismiss = { adding = null }) { f, b -> vm.addCard(l, f, b) } }
}

@Composable
private fun CountChip(text: String, color: Color) {
    Text(
        text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(color).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun StudyCard(vm: AppViewModel, progress: Progress, lang: Lang, onStudy: () -> Unit, onAdd: () -> Unit, onBrowse: () -> Unit) {
    val c = vm.deck.counts(lang, progress)
    val todo = c.due + c.newAvailable
    val perDay = vm.deck.newPerDay(lang, progress)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(24.dp))
            .padding(18.dp),
    ) {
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
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(Palette.Sand).clickable(onClick = onBrowse),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Search, "Ver todos os cartões") }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Novos por dia", color = Palette.Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Pill("−") { vm.setNewPerDay(lang, perDay - 5) }
            Text("$perDay", fontWeight = FontWeight.Bold, modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
            Pill("+") { vm.setNewPerDay(lang, perDay + 5) }
        }
    }
}

/** Lista de todos os cartões de um idioma, com busca e o estado de cada um. */
@Composable
fun BrowseScreen(vm: AppViewModel, lang: Lang, onClose: () -> Unit) {
    val progress by vm.progress.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val tts = remember { vm.ttsTag(lang) }
    val now = System.currentTimeMillis()
    val all = vm.deck.decks(lang, progress).flatMap { d -> d.cards.map { it to d.title } }
    val shown = if (query.isBlank()) all else all.filter { (c, _) ->
        c.front.contains(query, ignoreCase = true) || c.back.contains(query, ignoreCase = true)
    }
    BackHandler { onClose() }
    Column(Modifier.fillMaxSize().background(Palette.Cream)) {
        Row(
            Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Fechar") }
            Text("Cartões de ${lang.label.lowercase()} · ${all.size}", style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            query, { query = it }, placeholder = { Text("Buscar palavra ou tradução") }, singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = lang.color(), unfocusedBorderColor = Palette.Line, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            items(shown, key = { it.first.id }) { (c, deck) ->
                val st = progress.cards[c.id]
                val status = when {
                    st == null -> "nova" to Palette.Ok
                    st.phase != CardPhase.REVIEW -> "aprendendo" to Palette.Warn
                    st.due <= now -> "para revisar" to Palette.English
                    else -> "volta em ${fmtDue(st.due - now)}" to Palette.Muted
                }
                Row(
                    Modifier.fillMaxWidth().clickable { vm.speaker.speak(speakable(if (c.speakFront) c.front else c.back), tts, "br-${c.id}", 0.9f) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(c.front, fontWeight = FontWeight.Medium)
                        Text(c.back, color = Palette.Muted, fontSize = 13.sp)
                        Text(deck, color = Palette.Faint, fontSize = 11.sp)
                    }
                    Text(status.first, color = status.second, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = Palette.Sand)
            }
        }
    }
}

private fun fmtDue(ms: Long): String {
    val d = ms / 86_400_000L
    return when {
        d >= 30 -> "${d / 30} m"
        d >= 1 -> "$d d"
        else -> "${(ms / 3_600_000L).coerceAtLeast(1)} h"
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
fun ReviewSession(vm: AppViewModel, lang: Lang, preferBlock: String?, deckId: String?, onFinished: () -> Unit = {}, onClose: () -> Unit) {
    val tts = remember { vm.ttsTag(lang) }
    val queue = remember {
        mutableStateListOf<Card>().apply { addAll(vm.deck.queue(lang, vm.progress.value, preferBlock, deckId)) }
    }
    val initial = remember { queue.size }
    var pos by rememberSaveable { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var answered by rememberSaveable { mutableIntStateOf(0) }
    var right by rememberSaveable { mutableIntStateOf(0) }
    val progress by vm.progress.collectAsState()
    val haptics = LocalHapticFeedback.current
    val finished = pos >= queue.size
    val lastTick = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(finished) { if (finished) onFinished() }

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
                    if (card.speakFront && vm.progress.value.settings.autoPlay) vm.speaker.speak(speakable(card.front), tts, "rv-${card.id}", 0.9f)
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
                                                // Tempo neste cartão, até 60 s (se ficou parado, não conta tudo).
                                                val tick = System.currentTimeMillis()
                                                vm.addReviewTime((((tick - lastTick.longValue) / 1000).toInt()).coerceIn(1, 60), card.lang)
                                                lastTick.longValue = tick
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
        if (revealed && !card.speakFront) vm.speaker.speak(speakable(card.back), tts, "rvb-${card.id}", 0.95f)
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
                    if (card.context != null) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            highlight(card.context, card.front, lang.color()),
                            style = ReadingStyle.copy(fontSize = 16.sp, lineHeight = 24.sp, color = Palette.Muted),
                            textAlign = TextAlign.Center, maxLines = 6, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    if (card.speakFront) SpeakButton(lang) { vm.speaker.speak(speakable(card.front), tts, "rv-${card.id}", 0.85f) }
                    else Text("Diga em ${lang.label.lowercase()}", color = lang.color(), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(24.dp))
                    Text("Tente lembrar, depois toque", color = Palette.Faint, fontSize = 13.sp)
                }
            } else {
                Column(Modifier.graphicsLayer { rotationY = 180f }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(card.front, color = Palette.Muted, fontSize = 16.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.width(40.dp).height(2.dp).background(lang.color().copy(alpha = 0.4f)))
                    Spacer(Modifier.height(14.dp))
                    if (card.unchecked || card.context != null) {
                        ReadingBack(card, lang, vm)
                    } else {
                        Text(card.back, style = ReadingStyle.copy(fontSize = 24.sp, lineHeight = 32.sp), textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(20.dp))
                    SpeakButton(lang) {
                        if (card.speakFront) vm.speaker.speak(speakable(card.front), tts, "rv-${card.id}", 0.85f)
                        else vm.speaker.speak(speakable(card.back), tts, "rvb-${card.id}", 0.9f)
                    }
                    if (card.example != null) {
                        Spacer(Modifier.height(20.dp))
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.7f))
                                .clickable { vm.speaker.speak(card.example, tts, "rve-${card.id}", 0.9f) }.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(card.example, style = ReadingStyle.copy(fontSize = 17.sp, lineHeight = 25.sp), textAlign = TextAlign.Center)
                            if (card.exampleTranslation != null) Text(card.exampleTranslation, color = Palette.Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
                            Text("toque para ouvir a frase", color = Palette.Faint, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

/** A frase com a palavra destacada. */
private fun highlight(sentence: String, word: String, color: Color): AnnotatedString = buildAnnotatedString {
    val i = sentence.indexOf(word, ignoreCase = true)
    if (i < 0) { append(sentence); return@buildAnnotatedString }
    append(sentence.substring(0, i))
    withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(sentence.substring(i, i + word.length)) }
    append(sentence.substring(i + word.length))
}

/**
 * Verso de um cartão guardado de uma leitura: primeiro o seu palpite; se ainda não conferiu,
 * dá para perguntar ao Claude, abrir o tradutor ou escrever o significado.
 */
@Composable
private fun ReadingBack(card: Card, lang: Lang, vm: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apiKey by vm.apiKey.collectAsState()
    var meaning by remember(card.id) { mutableStateOf(if (card.unchecked) null else card.back) }
    var note by remember(card.id) { mutableStateOf(card.note) }
    var loading by remember(card.id) { mutableStateOf(false) }
    var error by remember(card.id) { mutableStateOf<String?>(null) }
    var typing by remember(card.id) { mutableStateOf(false) }
    var typed by remember(card.id) { mutableStateOf("") }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        if (meaning != null) {
            Text(meaning!!, style = ReadingStyle.copy(fontSize = 24.sp, lineHeight = 32.sp), textAlign = TextAlign.Center)
        }
        if (!card.guess.isNullOrBlank()) {
            Text(
                "Seu palpite: ${card.guess}", color = Palette.Muted, fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
        } else if (meaning == null) {
            Text("Você não deu palpite. Pense agora, antes de conferir.", color = Palette.Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        note?.let { Text(it, color = lang.color(), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)) }
        if (meaning == null) {
            Spacer(Modifier.height(14.dp))
            when {
                loading -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = lang.color())
                typing -> Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        typed, { typed = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Significado") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = lang.color(), unfocusedBorderColor = Palette.Line, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
                    )
                    TextButton(onClick = {
                        if (typed.isNotBlank()) { vm.setMeaning(card.id, typed); meaning = typed.trim(); typing = false }
                    }) { Text("Salvar", color = lang.color()) }
                }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (apiKey.isNotBlank()) {
                        SmallAction("Conferir com o Claude", lang.color(), filled = true) {
                            loading = true; error = null
                            scope.launch {
                                runCatching { vm.lookUpMeaning(card) }
                                    .onSuccess { m ->
                                        meaning = if (m.lemma.isNotBlank() && !m.lemma.equals(card.front, true)) "${m.lemma} · ${m.meaning}" else m.meaning
                                        note = m.note
                                    }
                                    .onFailure { error = it.message }
                                loading = false
                            }
                        }
                    }
                    SmallAction("Tradutor", lang.color()) { openTranslator(context, card.context ?: card.front, lang); typing = true }
                    if (apiKey.isBlank()) SmallAction("Escrever", lang.color()) { typing = true }
                }
            }
            error?.let { Text(it, color = Palette.Bad, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
        }
    }
}

@Composable
private fun SmallAction(label: String, color: Color, filled: Boolean = false, onClick: () -> Unit) {
    Text(
        label, color = if (filled) Color.White else color, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (filled) color else Color.White)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(16.dp)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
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
