package dev.victorlima.idiomas.ui.tests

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.victorlima.idiomas.ui.lesson.copyText
import dev.victorlima.idiomas.ui.progress.gradesJson
import dev.victorlima.idiomas.ui.progress.Grades
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.SummaryPart
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.components.LangBadge
import dev.victorlima.idiomas.ui.components.ProgressRing
import dev.victorlima.idiomas.ui.fmtLongDate
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.color
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private data class WeeklyTest(val week: Int, val date: String, val items: List<Pair<Lang, List<BlockRef>>>)

private data class Upcoming(val title: String, val date: String, val detail: String, val icon: ImageVector)

private val upcoming = listOf(
    Upcoming("Teste de partida", "2027-01-02", "Sábado e domingo, 2 e 3 jan · diagnóstico das 4 habilidades nos dois idiomas, antes da semana 1", AppIcons.Flag),
    Upcoming("Teste mensal de janeiro", "2027-01-30", "Sábado e domingo, 30 e 31 jan · leitura, escuta, escrita e fala, cronometrado", AppIcons.Flag),
    Upcoming("Teste mensal de fevereiro", "2027-02-27", "Sábado e domingo, 27 e 28 fev · 4 habilidades, cronometrado", AppIcons.Flag),
    Upcoming("Simulado trimestral", "2027-03-27", "Fim de março · prova oficial e nível estimado por habilidade", AppIcons.Trophy),
)

/** Percentual do check (média dos grupos do resumo), se já foi feito. */
private fun checkScore(vm: AppViewModel, ref: BlockRef, progress: Progress): Int? {
    val block = vm.library.block(ref) ?: return null
    val ids = block.parts.filterIsInstance<SummaryPart>().flatMap { it.groups.flatMap { g -> g.ids } }
    if (ids.isEmpty()) return null
    val scores = ids.map { progress.scores[it] ?: return null }
    val total = scores.sumOf { it.total }
    return if (total == 0) null else 100 * scores.sumOf { it.correct } / total
}

@Composable
fun TestsScreen(vm: AppViewModel, progress: Progress, onOpen: (BlockRef) -> Unit) {
    val tests = vm.library.weeks.groupBy { it.week }.toSortedMap().map { (n, weeks) ->
        val evalDate = weeks.flatMap { w -> w.days.filter { it.evaluation }.map { it.date } }.minOrNull() ?: weeks.first().days.last().date
        WeeklyTest(n, evalDate, weeks.sortedBy { it.language }.mapNotNull { w ->
            val l = Lang.of(w.language)
            val d = w.days.firstOrNull { it.evaluation } ?: return@mapNotNull null
            l to d.blocks.map { BlockRef(l, d.date, it.id) }
        })
    }
    val today = LocalDate.now()
    val nextWeekly = tests.firstOrNull { it.date >= today.toString() }
    val nextBig = upcoming.firstOrNull { it.date >= today.toString() }
    // O próximo teste pode ser um check semanal ou uma prova maior (partida, mensal, simulado).
    val next: Pair<String, String>? = when {
        nextWeekly == null && nextBig == null -> null
        nextBig != null && (nextWeekly == null || nextBig.date < nextWeekly.date) -> nextBig.title to nextBig.date
        else -> "Check da semana ${nextWeekly!!.week}" to nextWeekly.date
    }
    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Testes", style = MaterialTheme.typography.headlineLarge)
            Text("Check toda semana no domingo, teste das 4 habilidades no fim do mês e simulado no fim do trimestre.", color = Palette.Muted)
        }
        if (next != null) {
            item {
                val days = ChronoUnit.DAYS.between(today, LocalDate.parse(next.second))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Palette.Ink).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Timer, null, tint = Palette.Clay, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("PRÓXIMO TESTE", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(next.first, color = Color.White, style = MaterialTheme.typography.titleLarge)
                        Text(
                            when (days) { 0L -> "Hoje"; 1L -> "Amanhã"; else -> "Em $days dias · ${fmtLongDate(next.second)}" },
                            color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp,
                        )
                    }
                }
            }
        }
        item { Text("Checks semanais", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }
        items(tests, key = { it.week }) { t ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
                    .border(1.dp, Palette.Line, RoundedCornerShape(20.dp)).padding(vertical = 12.dp),
            ) {
                Text("SEMANA ${t.week} · ${fmtLongDate(t.date).uppercase()}", color = Palette.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 16.dp))
                t.items.forEach { (l, refs) ->
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        LangBadge(l)
                        Spacer(Modifier.width(8.dp))
                        Text(l.label, fontWeight = FontWeight.SemiBold)
                    }
                    refs.forEachIndexed { i, ref ->
                        val b = vm.library.block(ref) ?: return@forEachIndexed
                        val done = ref.key in progress.done
                        val score = checkScore(vm, ref, progress)
                        if (i > 0) HorizontalDivider(color = Palette.Sand, modifier = Modifier.padding(start = 64.dp))
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpen(ref) }.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (score != null) {
                                ProgressRing(score / 100f, if (score >= 70) Palette.Ok else l.color(), size = 40.dp, stroke = 4.dp) {
                                    Text("$score", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(if (done) Palette.OkSoft else Palette.Sand),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(if (done) AppIcons.Trophy else AppIcons.Timer, null, tint = if (done) Palette.Ok else Palette.Muted, modifier = Modifier.size(20.dp)) }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(b.title, fontWeight = FontWeight.Medium)
                                Text("${b.`when`} · ${b.minutes} min" + if (score != null) " · $score%" else if (done) " · feito" else "", color = Palette.Muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        item {
            val context = LocalContext.current
            Grades(progress.grades) { copyText(context, gradesJson(progress.grades), "JSON copiado: cole no notas.json") }
        }
        item { Text("Provas maiores", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }
        items(upcoming, key = { it.title }) { u ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Palette.Sand).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(u.icon, null, tint = Palette.ClayDeep)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(u.title, fontWeight = FontWeight.SemiBold)
                    Text(u.detail, color = Palette.Muted, fontSize = 13.sp)
                    Text("${fmtLongDate(u.date)} · entra no app na semana do teste.", color = Palette.Faint, fontSize = 12.sp)
                }
            }
        }
    }
}
