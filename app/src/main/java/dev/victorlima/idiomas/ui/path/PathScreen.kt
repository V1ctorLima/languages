package dev.victorlima.idiomas.ui.path

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.Week
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.fmtMinutes
import dev.victorlima.idiomas.ui.fmtShortDate
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.color
import java.time.LocalDate

/** Um ponto da trilha: uma semana com lições, uma semana futura ou um marco (teste, simulado, prova). */
private sealed interface Stop {
    data class WeekStop(val week: Week) : Stop
    data class Planned(val number: Int, val start: LocalDate) : Stop
    data class Milestone(val title: String, val subtitle: String, val icon: ImageVector) : Stop
}

private fun stopsFor(lang: Lang, weeks: List<Week>): List<Stop> {
    val first = LocalDate.of(2027, 1, 4)
    val out = mutableListOf<Stop>()
    for (n in 1..8) {
        val w = weeks.firstOrNull { it.week == n }
        out += if (w != null) Stop.WeekStop(w) else Stop.Planned(n, first.plusWeeks((n - 1).toLong()))
        if (n == 4) out += Stop.Milestone("Teste mensal de janeiro", "30 e 31 jan · leitura, escuta, escrita e fala", AppIcons.Flag)
        if (n == 8) out += Stop.Milestone("Teste mensal de fevereiro", "27 e 28 fev · 4 habilidades, cronometrado", AppIcons.Flag)
    }
    out += Stop.Milestone("Simulado trimestral", "fim de março · prova oficial e nível estimado", AppIcons.Trophy)
    if (lang == Lang.DE) out += Stop.Milestone("Prova de alemão B1", "junho de 2027", AppIcons.Trophy)
    else out += Stop.Milestone("Meta de inglês: C1", "vocabulário ativo", AppIcons.Trophy)
    return out
}

@Composable
fun PathScreen(vm: AppViewModel, progress: Progress, onOpenDay: (String) -> Unit) {
    var langCode by rememberSaveable { mutableStateOf(Lang.DE.code) }
    val lang = Lang.of(langCode)
    val weeks = vm.library.weeksOf(lang)
    val stops = stopsFor(lang, weeks)
    val accent by animateColorAsState(lang.color(), tween(350), label = "accent")

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Lang.entries.forEach { l ->
                    val sel = l == lang
                    val bg by animateColorAsState(if (sel) l.color() else Color.Transparent, tween(250), label = "lbg")
                    val fg by animateColorAsState(if (sel) Color.White else Palette.Ink, tween(250), label = "lfg")
                    Text(
                        l.native,
                        color = fg,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(bg)
                            .border(1.5.dp, if (sel) Color.Transparent else Palette.Line, RoundedCornerShape(18.dp))
                            .clickable { langCode = l.code }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(if (lang == Lang.DE) "A1 → B1" else "B2 → C1", style = MaterialTheme.typography.displaySmall)
            Text(
                if (lang == Lang.DE) "Cerca de 9h por semana · prova em junho de 2027" else "Cerca de 5h por semana · foco em vocabulário ativo",
                color = Palette.Muted,
            )
            Spacer(Modifier.height(12.dp))
            val all = weeks.flatMap { w -> w.days.flatMap { d -> d.blocks.map { BlockRef(lang, d.date, it.id) } } }
            val frac by animateFloatAsState(
                if (all.isEmpty()) 0f else all.count { it.key in progress.done }.toFloat() / (all.size * 8f / weeks.size.coerceAtLeast(1)),
                tween(700), label = "path",
            )
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Palette.Line)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0f, 1f)).clip(RoundedCornerShape(4.dp)).background(accent))
            }
            Text("Primeiras 8 semanas", color = Palette.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        ) {
            items(stops.size) { i ->
                val stop = stops[i]
                StopRow(stop, lang, progress, last = i == stops.lastIndex, onOpenDay = onOpenDay)
            }
        }
    }
}

@Composable
private fun StopRow(stop: Stop, lang: Lang, progress: Progress, last: Boolean, onOpenDay: (String) -> Unit) {
    val accent = lang.color()
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // Coluna do trilho
        Column(Modifier.width(44.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            when (stop) {
                is Stop.WeekStop -> {
                    val refs = stop.week.days.flatMap { d -> d.blocks.map { BlockRef(lang, d.date, it.id) } }
                    val done = refs.count { it.key in progress.done }
                    val complete = refs.isNotEmpty() && done == refs.size
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(if (complete) Palette.Ok else accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${stop.week.week}", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                is Stop.Planned -> Box(
                    Modifier.size(44.dp).clip(CircleShape).border(2.dp, Palette.Faint, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("${stop.number}", color = Palette.Muted, fontWeight = FontWeight.Bold) }
                is Stop.Milestone -> Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Palette.Sand),
                    contentAlignment = Alignment.Center,
                ) { Icon(stop.icon, null, tint = Palette.ClayDeep, modifier = Modifier.size(22.dp)) }
            }
            if (!last) Box(Modifier.width(3.dp).weight(1f).heightIn(min = 16.dp).background(Palette.Line))
        }
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f).padding(bottom = 18.dp)) {
            when (stop) {
                is Stop.WeekStop -> WeekCard(stop.week, lang, progress, onOpenDay)
                is Stop.Planned -> Column(Modifier.padding(top = 10.dp)) {
                    Text("Semana ${stop.number}", fontWeight = FontWeight.SemiBold, color = Palette.Muted)
                    Text("abre em ${fmtShortDate(stop.start.toString())} · lições geradas na semana anterior", color = Palette.Faint, fontSize = 13.sp)
                }
                is Stop.Milestone -> Column(Modifier.padding(top = 10.dp)) {
                    Text(stop.title, fontWeight = FontWeight.SemiBold)
                    Text(stop.subtitle, color = Palette.Muted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun WeekCard(week: Week, lang: Lang, progress: Progress, onOpenDay: (String) -> Unit) {
    var open by rememberSaveable(week.language + week.week) { mutableStateOf(true) }
    val arrow by animateFloatAsState(if (open) 180f else 0f, label = "arrow")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(18.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("SEMANA ${week.week}", color = lang.color(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(week.title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(week.theme, color = Palette.Muted, fontSize = 13.sp, maxLines = 2)
            }
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = if (open) "Recolher" else "Expandir",
                modifier = Modifier.rotate(arrow),
            )
        }
        AnimatedVisibility(open, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Column(Modifier.padding(bottom = 6.dp)) {
                week.days.forEach { d ->
                    val refs = d.blocks.map { BlockRef(lang, d.date, it.id) }
                    val done = refs.count { it.key in progress.done }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDay(d.date) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val c = when {
                            done == refs.size && refs.isNotEmpty() -> Palette.Ok
                            done > 0 -> Palette.Clay
                            else -> Palette.Line
                        }
                        Box(Modifier.size(10.dp).clip(CircleShape).background(c))
                        Spacer(Modifier.width(12.dp))
                        Text(d.label, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(40.dp))
                        Text(
                            if (d.evaluation) "Avaliação · ${d.focus.removePrefix("Avaliação: ")}" else d.focus,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            color = if (d.evaluation) Palette.ClayDeep else Palette.Ink,
                        )
                        Text(fmtMinutes(d.minutes), color = Palette.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
