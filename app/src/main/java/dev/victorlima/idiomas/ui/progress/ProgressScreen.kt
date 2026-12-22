package dev.victorlima.idiomas.ui.progress

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.data.AppJson
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.GradeEntry
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.components.LangBadge
import dev.victorlima.idiomas.ui.components.ProgressRing
import dev.victorlima.idiomas.ui.fmtMinutes
import dev.victorlima.idiomas.ui.fmtShortDate
import dev.victorlima.idiomas.ui.lesson.Pill
import dev.victorlima.idiomas.ui.lesson.copyText
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.color
import kotlinx.serialization.builtins.ListSerializer
import java.time.LocalDate

@Composable
fun ProgressScreen(vm: AppViewModel, progress: Progress, onSettings: () -> Unit) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val week = (0..6).map { today.minusDays((6 - it).toLong()) }
    val weekMinutes = week.sumOf { progress.minutes[it.toString()] ?: 0 }
    val streak = remember(progress) { vm.streak() }
    val st = streak.days

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Progresso", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Configurações", tint = Palette.Ink)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigStat(st, "dias seguidos · ${streak.freezesLeft} folga${if (streak.freezesLeft == 1) "" else "s"} no mês", AppIcons.Flame, Palette.Clay, Modifier.weight(1f))
                BigStat(weekMinutes, "min nos últimos 7 dias", AppIcons.Timer, Palette.Ink, Modifier.weight(1f))
            }
        }
        item { WeekBars(week, progress) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Lang.entries.forEach { l -> LangCard(vm, progress, l, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BigStat(value: Int, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier) {
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    val shown by animateIntAsState(if (start) value else 0, tween(900), label = "stat")
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(10.dp))
        Text("$shown", style = MaterialTheme.typography.headlineLarge)
        Text(label, color = Palette.Muted, fontSize = 13.sp)
    }
}

@Composable
private fun WeekBars(week: List<LocalDate>, progress: Progress) {
    val max = (week.maxOf { progress.minutes[it.toString()] ?: 0 }).coerceAtLeast(60)
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Text("Minutos por dia", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            week.forEachIndexed { i, d ->
                val m = progress.minutes[d.toString()] ?: 0
                val h by animateFloatAsState(if (start) m.toFloat() / max else 0f, tween(700, delayMillis = i * 60), label = "bar")
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    if (m > 0) Text("$m", fontSize = 11.sp, color = Palette.Muted)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(h.coerceIn(0.02f, 0.8f))
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (d == week.last()) Palette.Clay else Palette.Ink.copy(alpha = if (m > 0) 0.85f else 0.08f)),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(listOf("S", "T", "Q", "Q", "S", "S", "D")[d.dayOfWeek.value - 1], fontSize = 12.sp, color = Palette.Muted)
                }
            }
        }
    }
}

@Composable
private fun LangCard(vm: AppViewModel, progress: Progress, lang: Lang, modifier: Modifier) {
    val refs = vm.library.weeksOf(lang).flatMap { w -> w.days.flatMap { d -> d.blocks.map { BlockRef(lang, d.date, it.id) } } }
    val done = refs.count { it.key in progress.done }
    val minutes = vm.library.weeksOf(lang).flatMap { w -> w.days.flatMap { d -> d.blocks.filter { BlockRef(lang, d.date, it.id).key in progress.done } } }.sumOf { it.minutes }
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(20.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LangBadge(lang)
        Spacer(Modifier.height(10.dp))
        ProgressRing(if (start && refs.isNotEmpty()) done.toFloat() / refs.size else 0f, lang.color(), size = 84.dp, stroke = 8.dp) {
            Text("$done/${refs.size}", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        Text("tarefas feitas", color = Palette.Muted, fontSize = 12.sp)
        Text(fmtMinutes(minutes), fontWeight = FontWeight.SemiBold)
    }
}

/** Tipos que o notas.json aceita. Checks semanais e conversas ficam só no app. */
internal val NOTAS_TIPOS = setOf("mensal", "simulado", "diagnostico")

/** Só testes mensais, simulados e diagnósticos vão para o notas.json; os checks semanais ficam no app. */
internal fun gradesJson(grades: List<GradeEntry>): String =
    AppJson.encodeToString(ListSerializer(GradeEntry.serializer()), grades.filter { it.tipo in NOTAS_TIPOS }.sortedBy { it.data })

@Composable
internal fun Grades(grades: List<GradeEntry>, onCopy: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(20.dp))
            .padding(vertical = 14.dp),
    ) {
        Text("Notas das avaliações", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
        if (grades.isEmpty()) {
            Text(
                "Os resultados dos checks de domingo aparecem aqui. Os testes mensais e simulados também, e esses você copia para o notas.json, que o Goals for Life lê.",
                color = Palette.Muted, fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        } else {
            Spacer(Modifier.height(6.dp))
            grades.sortedByDescending { it.data }.forEachIndexed { i, g ->
                if (i > 0) HorizontalDivider(color = Palette.Sand, modifier = Modifier.padding(horizontal = 16.dp))
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LangBadge(if (g.idioma == "alemao") Lang.DE else Lang.EN)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.habilidade.replace("_", " ").replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Medium)
                        Text("${fmtShortDate(g.data)} · ${g.tipo}", color = Palette.Muted, fontSize = 12.sp)
                    }
                    Text("${g.nota}%", fontWeight = FontWeight.Bold)
                }
            }
            Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                if (grades.any { it.tipo in NOTAS_TIPOS }) {
                    Pill("Copiar JSON para o notas.json", AppIcons.Copy, onClick = onCopy)
                } else {
                    Text("Checks semanais ficam só aqui. Os testes mensais e simulados vão para o notas.json.", color = Palette.Muted, fontSize = 13.sp)
                }
            }
        }
    }
}
