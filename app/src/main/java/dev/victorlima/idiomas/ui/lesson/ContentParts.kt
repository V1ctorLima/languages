package dev.victorlima.idiomas.ui.lesson

import dev.victorlima.idiomas.ui.components.LocalOpenReading

import dev.victorlima.idiomas.data.ReadingCapture

import dev.victorlima.idiomas.data.ReadingStatsPart

import dev.victorlima.idiomas.data.RealReadingPart

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.data.AudioPart
import dev.victorlima.idiomas.data.AddCardsPart
import dev.victorlima.idiomas.data.ReviewPart
import dev.victorlima.idiomas.ui.components.LocalOpenReview
import dev.victorlima.idiomas.ui.components.LocalOpenShadow
import dev.victorlima.idiomas.ui.review.AddCardForm
import dev.victorlima.idiomas.data.ChipsPart
import dev.victorlima.idiomas.data.ChoicePart
import dev.victorlima.idiomas.data.CopyPart
import dev.victorlima.idiomas.data.DictationPart
import dev.victorlima.idiomas.data.FillPart
import dev.victorlima.idiomas.data.FormPart
import dev.victorlima.idiomas.data.HeadingPart
import dev.victorlima.idiomas.data.LinksPart
import dev.victorlima.idiomas.data.NumbersPart
import dev.victorlima.idiomas.data.Part
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.PromptPart
import dev.victorlima.idiomas.data.SummaryPart
import dev.victorlima.idiomas.data.TablePart
import dev.victorlima.idiomas.data.TextPart
import dev.victorlima.idiomas.data.TimerPart
import dev.victorlima.idiomas.data.VocabPart
import dev.victorlima.idiomas.data.WordStatsPart
import dev.victorlima.idiomas.data.WritePart
import dev.victorlima.idiomas.data.Srs
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.ReadingStyle
import dev.victorlima.idiomas.ui.theme.color
import dev.victorlima.idiomas.ui.theme.soft
import kotlin.math.absoluteValue

@Composable
fun PartView(part: Part, ctx: LessonCtx, progress: Progress) {
    when (part) {
        is TextPart -> Text(html(part.html), style = ReadingStyle)
        is HeadingPart -> Text(part.text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
        is TablePart -> TableView(part)
        is AudioPart -> AudioView(part, ctx)
        is VocabPart -> VocabView(part, ctx)
        is ChipsPart -> ChipsView(part.items, ctx)
        is CopyPart -> CopyView(part)
        is PromptPart -> PromptView(part)
        is LinksPart -> LinksView(part)
        is FillPart -> FillDeck(part, ctx, progress)
        is ChoicePart -> ChoiceDeck(part, ctx, progress)
        is DictationPart -> DictationDeck(part, ctx, progress)
        is WritePart -> WriteView(part, ctx, progress)
        is FormPart -> FieldsView(part.id, part.fields, numeric = false, ctx, progress)
        is NumbersPart -> FieldsView(part.id, part.fields, numeric = true, ctx, progress)
        is TimerPart -> TimerView(part, ctx)
        is SummaryPart -> SummaryView(part, ctx, progress)
        is WordStatsPart -> WordStatsView(part, ctx, progress)
        is ReviewPart -> ReviewLauncher(part, ctx, progress)
        is RealReadingPart -> RealReadingLauncher(part, ctx, progress)
        is ReadingStatsPart -> PartCard {
            val to = ctx.ref.date
            val from = java.time.LocalDate.parse(to).minusDays((part.days - 1).toLong()).toString()
            val avg = ReadingCapture.average(progress, ctx.lang, from, to)
            Column {
                Text("Leitura real da semana", fontWeight = FontWeight.SemiBold)
                Text(
                    if (avg == null) "Nenhuma leitura registrada de $from a $to."
                    else "${avg.second} ${if (avg.second == 1) "leitura" else "leituras"}, palpite médio ${"%.1f".format(avg.first)} de 3",
                    color = Palette.Muted, fontSize = 14.sp,
                )
            }
        }
        is AddCardsPart -> PartCard {
            Column {
                Text("Novo cartão", fontWeight = FontWeight.SemiBold)
                if (part.hint.isNotBlank()) Text(part.hint, color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
                AddCardForm(ctx.lang, frontLabel = "Frente", backLabel = "Verso") { f, b -> ctx.vm.addCard(ctx.lang, f, b) }
            }
        }
    }
}

@Composable
private fun RealReadingLauncher(part: RealReadingPart, ctx: LessonCtx, progress: Progress) {
    val open = LocalOpenReading.current
    val accent = ctx.lang.color()
    val done = progress.readings.filter { it.block == ctx.ref.key }
    PartCard {
        Column {
            Text("Leitura real", fontWeight = FontWeight.SemiBold)
            if (part.hint.isNotBlank()) Text(html(part.hint), color = Palette.Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            if (done.isNotEmpty()) {
                Text(
                    "Feita: ${done.size} ${if (done.size == 1) "post" else "posts"}, palpite ${done.joinToString(" · ") { "${it.score}/3" }}",
                    color = Palette.Ok, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(accent)
                    .clickable { open(ctx.lang, ctx.ref.key) },
                contentAlignment = Alignment.Center,
            ) { Text(if (done.isEmpty()) "Começar a leitura" else "Ler outro post", color = Color.White, fontWeight = FontWeight.SemiBold) }
        }
    }
}

fun html(s: String): AnnotatedString = AnnotatedString.fromHtml(s)

/** Cartão branco padrão das partes. */
@Composable
fun PartCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(16.dp), content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(18.dp))
            .padding(padding),
    ) { content() }
}

@Composable
private fun TableView(part: TablePart) {
    PartCard(padding = PaddingValues(vertical = 4.dp)) {
        Column {
            part.rows.forEachIndexed { r, row ->
                if (r > 0) HorizontalDivider(color = Palette.Sand)
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    row.forEachIndexed { c, cell ->
                        Text(
                            html(cell),
                            modifier = Modifier.weight(1f),
                            fontSize = 16.sp,
                            color = if (c == 0) Palette.Muted else Palette.Ink,
                        )
                    }
                }
            }
        }
    }
}

/** Botão com ícone, em pílula. */
@Composable
fun Pill(
    label: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    accent: Color = Palette.Ink,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (filled) accent else Palette.Sand)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (filled) Color.White else accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = if (filled) Color.White else Palette.Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun AudioView(part: AudioPart, ctx: LessonCtx) {
    val speaking by ctx.vm.speaker.speaking.collectAsState()
    val missing by ctx.vm.speaker.missingVoice.collectAsState()
    val id = "audio-" + part.text.hashCode()
    val active = speaking?.id == id
    var showPt by rememberSaveable(id) { mutableStateOf(false) }
    val accent = ctx.lang.color()

    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseScale by pulse.animateFloat(1f, 1.12f, infiniteRepeatable(tween(600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")

    PartCard {
        Column(Modifier.animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .scale(if (active) pulseScale else 1f)
                        .clip(CircleShape)
                        .background(accent)
                        .clickable {
                            if (active) ctx.vm.speaker.stop() else ctx.vm.speaker.speak(part.text, ctx.tts, id, 0.95f)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (active) AppIcons.Stop else AppIcons.Volume, if (active) "Parar" else "Ouvir", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Áudio", fontWeight = FontWeight.SemiBold)
                    Text(if (active) "Acompanhe o texto" else "Toque para ouvir", color = Palette.Muted, fontSize = 13.sp)
                }
                Pill("Devagar", AppIcons.Slow) { ctx.vm.speaker.speak(part.text, ctx.tts, id, 0.7f) }
            }
            Spacer(Modifier.height(10.dp))
            val openShadow = LocalOpenShadow.current
            Pill("Fazer shadowing deste texto", AppIcons.Mic, filled = true, accent = Palette.Ink) {
                ctx.vm.speaker.stop()
                openShadow("${ctx.lang.code}-" + Integer.toHexString(part.text.hashCode()))
            }
            Spacer(Modifier.height(14.dp))
            val s = speaking
            val text = buildAnnotatedString {
                append(part.text)
                if (s != null && s.id == id && s.end > s.start && s.end <= part.text.length) {
                    addStyle(SpanStyle(background = ctx.lang.soft(), color = accent), s.start, s.end)
                }
            }
            Text(text, style = ReadingStyle)
            if (missing) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "A voz em ${ctx.lang.native} não está instalada. Em Configurações › Sistema › Idiomas › Saída de texto para fala, baixe a voz.",
                    color = Palette.Warn, fontSize = 13.sp,
                )
            }
            if (part.translation != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    if (showPt) "Esconder tradução" else "Mostrar tradução",
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showPt = !showPt }.padding(vertical = 6.dp),
                )
                AnimatedVisibility(showPt, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Text(part.translation, color = Palette.Muted, style = ReadingStyle.copy(fontSize = 16.sp, lineHeight = 24.sp, color = Palette.Muted))
                }
            }
        }
    }
}

/** Remove artigo/plural para a voz ler só a palavra. */
private fun speakable(term: String) = term.substringBefore(",").substringBefore("(").substringBefore("/").trim()

@Composable
private fun VocabView(part: VocabPart, ctx: LessonCtx) {
    val pager = rememberPagerState { part.items.size }
    var asList by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Card, null, tint = ctx.lang.color(), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (asList) "${part.items.size} palavras" else "Cartão ${pager.currentPage + 1} de ${part.items.size}",
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Pill(if (asList) "Cartões" else "Lista") { asList = !asList }
        }
        Spacer(Modifier.height(10.dp))
        if (asList) {
            PartCard(padding = PaddingValues(vertical = 4.dp)) {
                Column {
                    part.items.forEachIndexed { i, v ->
                        if (i > 0) HorizontalDivider(color = Palette.Sand)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { ctx.vm.speaker.speak(speakable(v.term), ctx.tts, "w-${v.term}", 0.9f) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(v.term, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(v.meaning, color = Palette.Muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        }
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(horizontal = 28.dp),
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth().height(200.dp),
            ) { page ->
                val v = part.items[page]
                var flipped by rememberSaveable(page) { mutableStateOf(false) }
                val rot by animateFloatAsState(if (flipped) 180f else 0f, tween(450, easing = FastOutSlowInEasing), label = "flip")
                val off = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .graphicsLayer {
                            rotationY = rot
                            cameraDistance = 14f * density
                            val sc = 1f - 0.08f * off
                            scaleX = sc; scaleY = sc
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (rot <= 90f) Color.White else ctx.lang.color())
                        .border(1.dp, if (rot <= 90f) Palette.Line else Color.Transparent, RoundedCornerShape(24.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!flipped) ctx.vm.speaker.speak(speakable(v.term), ctx.tts, "w-${v.term}", 0.9f)
                            flipped = !flipped
                        }
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (rot <= 90f) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(v.term, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(10.dp))
                            Text("toque para virar", color = Palette.Faint, fontSize = 13.sp)
                        }
                    } else {
                        Text(
                            v.meaning,
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.graphicsLayer { rotationY = 180f },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChipsView(items: List<String>, ctx: LessonCtx, bg: Color = Palette.Sand, fg: Color = Palette.Ink) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach {
            Text(
                it,
                color = fg,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

fun copyText(context: Context, text: String, message: String = "Copiado") {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText("texto", text))
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

/** Abre o texto no app do Claude, se estiver instalado; senão, deixa o Android perguntar. */
fun shareToClaude(context: Context, text: String) {
    val base = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    try {
        context.startActivity(Intent(base).setPackage("com.anthropic.claude"))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent.createChooser(base, "Enviar para"))
    }
}

@Composable
private fun CopyView(part: CopyPart) {
    val context = LocalContext.current
    Pill(part.label, AppIcons.Copy) { copyText(context, part.text, part.message) }
}

@Composable
private fun PromptView(part: PromptPart) {
    val context = LocalContext.current
    var open by rememberSaveable(part.text) { mutableStateOf(false) }
    PartCard(Modifier.animateContentSize()) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Sparkle, null, tint = Palette.Clay, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(part.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
            Text("Prompt para usar com a IA, depois de tentar sozinho.", color = Palette.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                part.text,
                fontSize = 14.sp,
                color = Palette.Ink,
                maxLines = if (open) Int.MAX_VALUE else 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.Sand)
                    .clickable { open = !open }
                    .padding(12.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Copiar", AppIcons.Copy) { copyText(context, part.text, "Prompt copiado") }
                Pill("Abrir no Claude", AppIcons.External, filled = true, accent = Palette.Clay) { shareToClaude(context, part.text) }
            }
        }
    }
}

@Composable
private fun LinksView(part: LinksPart) {
    val uri = LocalUriHandler.current
    PartCard(padding = PaddingValues(vertical = 4.dp)) {
        Column {
            part.items.forEachIndexed { i, l ->
                if (i > 0) HorizontalDivider(color = Palette.Sand)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = l.url != null) { l.url?.let { runCatching { uri.openUri(it) } } }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (l.url != null) AppIcons.External else AppIcons.Book, null, tint = Palette.Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(l.title, modifier = Modifier.weight(1f), fontSize = 15.sp, color = if (l.url != null) Palette.Ink else Palette.Muted)
                }
            }
        }
    }
}

@Composable
private fun ReviewLauncher(part: ReviewPart, ctx: LessonCtx, progress: Progress) {
    val open = LocalOpenReview.current
    val counts = ctx.vm.deck.counts(ctx.lang, progress)
    val blockCards = if (part.newCards) {
        ctx.vm.deck.cards(ctx.lang, progress).count { it.blockKey == ctx.ref.key && it.id !in progress.cards }
    } else 0
    val n = counts.due + if (part.newCards) maxOf(counts.newAvailable, minOf(blockCards, Srs.NEW_PER_DAY)) else counts.newAvailable
    val accent = ctx.lang.color()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(accent)
            .clickable {
                if (part.newCards) ctx.vm.unlock(ctx.ref.key)
                open(ctx.lang, if (part.newCards) ctx.ref.key else null, ctx.ref.key)
            }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Card, null, tint = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (part.newCards) "Começar a revisão com as palavras novas" else "Revisar agora",
                color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
            )
            Text(
                if (n > 0) "$n cartões de ${ctx.lang.label.lowercase()} esperando" else "Nada pendente agora",
                color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp,
            )
        }
    }
}
