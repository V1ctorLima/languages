package dev.victorlima.idiomas.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.victorlima.idiomas.data.Habit
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.data.Block
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.Day
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.components.CheckDot
import dev.victorlima.idiomas.ui.components.LangBadge
import dev.victorlima.idiomas.ui.components.ProgressRing
import dev.victorlima.idiomas.ui.components.pressScale
import dev.victorlima.idiomas.ui.components.sharedCard
import dev.victorlima.idiomas.ui.fmtLongDate
import dev.victorlima.idiomas.ui.fmtMinutes
import dev.victorlima.idiomas.ui.fmtShortDate
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.color
import dev.victorlima.idiomas.ui.theme.soft
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.absoluteValue

fun sharedKey(origin: String, ref: BlockRef) = "$origin|${ref.key}"

@Composable
fun TodayScreen(
    vm: AppViewModel,
    progress: Progress,
    date: String,
    onDateChange: (String) -> Unit,
    onSettings: () -> Unit,
    onOpen: (BlockRef, String) -> Unit,
) {
    val dates = vm.library.dates
    if (dates.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Nenhuma lição encontrada.") }
        return
    }
    val pager = rememberPagerState(initialPage = dates.indexOf(date).coerceAtLeast(0)) { dates.size }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(pager.settledPage) {
        val d = dates[pager.settledPage]
        if (d != date) {
            onDateChange(d)
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    LaunchedEffect(date) {
        val i = dates.indexOf(date)
        if (i >= 0 && i != pager.currentPage) pager.animateScrollToPage(i)
    }

    val today = LocalDate.now()
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Header(date, today, dates, progress, vm, onSettings)
        WeekStrip(
            dates = dates,
            selected = dates[pager.currentPage],
            progress = progress,
            vm = vm,
            onPick = { d -> scope.launch { pager.animateScrollToPage(dates.indexOf(d)) } },
        )
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
        ) { page ->
            val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue
            DayPage(
                vm = vm,
                progress = progress,
                date = dates[page],
                onOpen = onOpen,
                modifier = Modifier.graphicsLayer {
                    val s = 1f - 0.04f * offset.coerceIn(0f, 1f)
                    scaleX = s; scaleY = s
                    alpha = 1f - 0.35f * offset.coerceIn(0f, 1f)
                },
            )
        }
    }
}

@Composable
private fun Header(date: String, today: LocalDate, dates: List<String>, progress: Progress, vm: AppViewModel, onSettings: () -> Unit) {
    val habit = remember(progress) { vm.habitDay() }
    val streak = remember(progress) { vm.streak() }
    val first = LocalDate.parse(dates.first())
    val daysToStart = ChronoUnit.DAYS.between(today, first)
    val goal = progress.settings.dailyGoal.coerceAtLeast(1)
    val todayMin = progress.minutes[today.toString()] ?: 0
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val name = progress.settings.name
            val hour = java.time.LocalTime.now().hour
            val hello = when (hour) { in 5..11 -> "Bom dia"; in 12..17 -> "Boa tarde"; else -> "Boa noite" }
            Text(if (name.isBlank()) hello else "$hello, $name", style = MaterialTheme.typography.titleMedium)
        }
        // Sequência: chama acesa quando o dia de hoje já conta
        Row(
            Modifier.clip(RoundedCornerShape(18.dp)).background(if (habit.done) Palette.Clay.copy(alpha = 0.14f) else Palette.Sand)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Flame, null, tint = if (habit.done) Palette.Clay else Palette.Faint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("${streak.days}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(8.dp))
        // Meta do dia: anel que enche com os minutos de hoje
        Box(contentAlignment = Alignment.Center) {
            ProgressRing((todayMin.toFloat() / goal).coerceIn(0f, 1f), Palette.Clay, size = 36.dp, stroke = 4.dp)
            Text("${todayMin.coerceAtMost(999)}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Outlined.Settings, contentDescription = "Configurações", tint = Palette.Ink)
        }
    }
    AnimatedVisibility(!habit.done) {
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(Color.White).border(1.dp, Palette.Line, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Dia mínimo", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            Text(
                "cartões ${habit.cardMinutes.coerceAtMost(Habit.MIN_CARD_MINUTES)}/${Habit.MIN_CARD_MINUTES} min · áudio ${if (habit.audio) "✓" else "—"}",
                color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f),
            )
            Text("ou ${habit.goal} min", color = Palette.Faint, fontSize = 12.sp)
        }
    }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp)) {
        AnimatedVisibility(daysToStart > 0) {
            Row(
                Modifier
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.Sand)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Sparkle, null, tint = Palette.Clay, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Prévia: o plano começa em $daysToStart dias (${fmtShortDate(dates.first())})",
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.Ink,
                )
            }
        }
        val label = when (date) {
            today.toString() -> "Hoje"
            today.plusDays(1).toString() -> "Amanhã"
            today.minusDays(1).toString() -> "Ontem"
            else -> null
        }
        Text(
            (label?.let { "$it · " } ?: "") + fmtLongDate(date),
            style = MaterialTheme.typography.labelLarge,
            color = Palette.Muted,
        )
    }
}

@Composable
private fun WeekStrip(dates: List<String>, selected: String, progress: Progress, vm: AppViewModel, onPick: (String) -> Unit) {
    val sel = LocalDate.parse(selected)
    val monday = sel.minusDays((sel.dayOfWeek.value - 1).toLong())
    val week = (0..6).map { monday.plusDays(it.toLong()).toString() }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        week.forEach { d ->
            val has = d in dates
            val isSel = d == selected
            val bg by animateColorAsState(if (isSel) Palette.Ink else Color.Transparent, tween(250), label = "chip")
            val fg by animateColorAsState(
                when { isSel -> Color.White; has -> Palette.Ink; else -> Palette.Faint }, tween(250), label = "chipfg",
            )
            val frac = dayFraction(vm, progress, d)
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 3.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .clickable(enabled = has) { onPick(d) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val ld = LocalDate.parse(d)
                Text(
                    listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")[ld.dayOfWeek.value - 1],
                    fontSize = 12.sp, color = fg, fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(4.dp))
                ProgressRing(
                    progress = frac,
                    color = if (isSel) Palette.Clay else Palette.Ok,
                    size = 30.dp,
                    stroke = 3.dp,
                    track = if (isSel) Color.White.copy(alpha = 0.18f) else if (has) Palette.Line else Color.Transparent,
                ) {
                    Text("${ld.dayOfMonth}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg)
                }
            }
        }
    }
}

private fun dayFraction(vm: AppViewModel, progress: Progress, date: String): Float {
    val refs = Lang.entries.flatMap { l -> vm.library.day(l, date)?.blocks?.map { BlockRef(l, date, it.id) } ?: emptyList() }
    if (refs.isEmpty()) return 0f
    return refs.count { it.key in progress.done }.toFloat() / refs.size
}

@Composable
private fun DayPage(vm: AppViewModel, progress: Progress, date: String, onOpen: (BlockRef, String) -> Unit, modifier: Modifier) {
    val days = Lang.entries.mapNotNull { l -> vm.library.day(l, date)?.let { l to it } }
    val total = days.sumOf { it.second.minutes }
    val remaining = days.sumOf { (l, d) -> d.blocks.filter { BlockRef(l, date, it.id).key !in progress.done }.sumOf { it.minutes } }
    val next = days.firstNotNullOfOrNull { (l, d) ->
        d.blocks.firstOrNull { BlockRef(l, date, it.id).key !in progress.done }?.let { Triple(l, d, it) }
    }
    val evaluation = days.any { it.second.evaluation }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(
                    if (remaining == 0) "Dia concluído" else "${fmtMinutes(total)} de estudo",
                    style = MaterialTheme.typography.headlineLarge,
                )
                if (remaining in 1 until total) {
                    Text("Faltam ${fmtMinutes(remaining)}", color = Palette.Muted, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        if (evaluation) {
            item { EvaluationBanner() }
        }
        item {
            AnimatedVisibility(
                visible = next != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                if (next != null) {
                    val (l, _, b) = next
                    NextCard(l, b, BlockRef(l, date, b.id), onOpen)
                }
            }
            AnimatedVisibility(visible = next == null, enter = fadeIn() + expandVertically(), exit = fadeOut()) {
                DoneCard()
            }
        }
        items(days, key = { it.first.code }) { (l, d) ->
            LangSection(vm, progress, l, d, onOpen)
        }
    }
}

@Composable
private fun EvaluationBanner() {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.Sand)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Timer, null, tint = Palette.ClayDeep)
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Dia de avaliação", fontWeight = FontWeight.SemiBold)
            Text("Cronometrado e sem consulta. O resultado vai para o Progresso.", color = Palette.Muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun NextCard(lang: Lang, block: Block, ref: BlockRef, onOpen: (BlockRef, String) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .sharedCard(sharedKey("hero", ref))
            .clip(RoundedCornerShape(24.dp))
            .background(lang.color())
            .clickable(interactionSource = interaction, indication = null) { onOpen(ref, "hero") }
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "PRÓXIMA · ${lang.label.uppercase()}",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.weight(1f))
            Text("${block.minutes} min", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Text(block.title, color = Color.White, style = MaterialTheme.typography.headlineSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(block.`when`, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.PlayArrow, null, tint = lang.color(), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("Começar", color = Palette.Ink, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DoneCard() {
    val scale by animateFloatAsState(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "done")
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(24.dp))
            .background(Palette.OkSoft)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Trophy, null, tint = Palette.Ok, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text("Tudo feito por aqui", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text("Deslize para o lado para ver outro dia.", color = Palette.Muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun LangSection(vm: AppViewModel, progress: Progress, lang: Lang, day: Day, onOpen: (BlockRef, String) -> Unit) {
    val refs = day.blocks.map { BlockRef(lang, day.date, it.id) }
    val doneCount = refs.count { it.key in progress.done }
    val frac by animateFloatAsState(
        if (refs.isEmpty()) 0f else doneCount.toFloat() / refs.size,
        spring(stiffness = Spring.StiffnessLow), label = "frac",
    )
    val haptics = LocalHapticFeedback.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(20.dp))
            .padding(vertical = 14.dp),
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            LangBadge(lang)
            Spacer(Modifier.width(10.dp))
            Text("${lang.label} · ${fmtMinutes(day.minutes)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("$doneCount de ${refs.size}", color = Palette.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            day.focus,
            color = Palette.Muted,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
        )
        Box(
            Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Palette.Line),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(RoundedCornerShape(3.dp)).background(lang.color()))
        }
        day.blocks.forEach { b ->
            val ref = BlockRef(lang, day.date, b.id)
            val done = ref.key in progress.done
            TaskRow(
                lang = lang,
                block = b,
                done = done,
                ref = ref,
                onToggle = {
                    haptics.performHapticFeedback(if (!done) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                    vm.setDone(ref, !done)
                },
                onOpen = { onOpen(ref, "row") },
            )
        }
    }
}

@Composable
private fun TaskRow(lang: Lang, block: Block, done: Boolean, ref: BlockRef, onToggle: () -> Unit, onOpen: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val titleColor by animateColorAsState(if (done) Palette.Muted else Palette.Ink, tween(250), label = "title")
    Row(
        Modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .sharedCard(sharedKey("row", ref))
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple()) { onOpen() }
            .heightIn(min = 60.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            CheckDot(done, lang.color())
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(
                block.title,
                color = titleColor,
                fontWeight = FontWeight.Medium,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(block.`when`, color = Palette.Muted, fontSize = 13.sp)
        }
        Text(
            "${block.minutes} min",
            color = Palette.Muted,
            fontSize = 13.sp,
            modifier = Modifier
                .padding(start = 8.dp, end = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (done) Color.Transparent else lang.soft())
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
