package dev.victorlima.idiomas.ui.lesson

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Part
import dev.victorlima.idiomas.data.Progress
import dev.victorlima.idiomas.data.Week
import dev.victorlima.idiomas.data.phases
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.components.Confetti
import dev.victorlima.idiomas.ui.components.sharedCard
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.color
import dev.victorlima.idiomas.ui.today.sharedKey
import kotlinx.coroutines.delay

/** O que as partes de uma lição precisam saber. */
class LessonCtx(
    val vm: AppViewModel,
    val lang: Lang,
    val week: Week?,
    val ref: BlockRef,
    val tts: String,
)

@Composable
fun LessonScreen(vm: AppViewModel, ref: BlockRef, origin: String, onClose: () -> Unit) {
    val block = vm.library.block(ref)
    val progress by vm.progress.collectAsState()
    val haptics = LocalHapticFeedback.current

    Box(
        Modifier
            .fillMaxSize()
            .sharedCard(sharedKey(origin, ref))
            .background(Palette.Cream),
    ) {
        if (block == null) {
            Text("Lição não encontrada.", Modifier.align(Alignment.Center))
            return@Box
        }
        val ctx = remember(ref) { LessonCtx(vm, ref.lang, vm.library.weekOf(ref.lang, ref.date), ref, vm.ttsTag(ref.lang)) }
        val (learn, practice) = remember(block) { block.phases() }
        val hasBoth = learn.isNotEmpty() && practice.isNotEmpty()
        var phase by rememberSaveable { mutableIntStateOf(if (learn.isEmpty()) 1 else 0) }
        var celebrate by remember { mutableStateOf(false) }
        val done = ref.key in progress.done

        BackHandler(enabled = hasBoth && phase == 1) { phase = 0 }

        LaunchedEffect(celebrate) {
            if (celebrate) {
                delay(1500)
                onClose()
            }
        }

        Column(Modifier.fillMaxSize().imePadding()) {
            // Barra do topo: fechar + etapas
            Row(
                Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 4.dp, end = 16.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { vm.speaker.stop(); onClose() }) {
                    Icon(Icons.Filled.Close, contentDescription = "Fechar lição")
                }
                if (hasBoth) {
                    PhaseTabs(phase, ref.lang) { phase = it }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(320)) { w -> if (forward) w / 3 else -w / 3 } + fadeIn(tween(320))) togetherWith
                        (slideOutHorizontally(tween(260)) { w -> if (forward) -w / 4 else w / 4 } + fadeOut(tween(200)))
                },
                modifier = Modifier.weight(1f),
                label = "phase",
            ) { ph ->
                val parts = if (ph == 0) learn else practice
                PartsList(parts, ctx, progress, header = {
                    Column(Modifier.padding(bottom = 4.dp)) {
                        Text(
                            "${ref.lang.label} · ${block.`when`} · ${block.minutes} min",
                            color = ref.lang.color(),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(block.title, style = MaterialTheme.typography.headlineMedium)
                        if (hasBoth) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (ph == 0) "Primeiro entenda. Os exercícios vêm depois." else "Agora é com você.",
                                color = Palette.Muted,
                                fontSize = 14.sp,
                            )
                        }
                    }
                })
            }
            // Botão principal
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.Cream)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                val primaryLabel = when {
                    phase == 0 && hasBoth -> "Entendi, vamos praticar"
                    done -> "Concluída · voltar"
                    else -> "Concluir tarefa"
                }
                val bg by animateColorAsState(if (done && !(phase == 0 && hasBoth)) Palette.Ok else Palette.Ink, label = "btn")
                Button(
                    onClick = {
                        when {
                            phase == 0 && hasBoth -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                phase = 1
                            }
                            done -> onClose()
                            else -> {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.speaker.stop()
                                vm.setDone(ref, true)
                                celebrate = true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = Color.White),
                ) {
                    Text(primaryLabel, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        AnimatedVisibility(celebrate, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Palette.Cream.copy(alpha = 0.92f)).clickable { onClose() }) {
                Confetti(Modifier.fillMaxSize(), listOf(ref.lang.color(), Palette.Clay, Palette.Ok, Palette.English, Color(0xFFF2C14E)))
                AnimatedVisibility(
                    visible = celebrate,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(96.dp).clip(RoundedCornerShape(48.dp)).background(Palette.Ok),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(AppIcons.Trophy, null, tint = Color.White, modifier = Modifier.size(48.dp))
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Feito!", style = MaterialTheme.typography.headlineLarge)
                        Text("+${block.minutes} min de ${ref.lang.label.lowercase()}", color = Palette.Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.PhaseTabs(phase: Int, lang: Lang, onPick: (Int) -> Unit) {
    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("1 · Entender", "2 · Praticar").forEachIndexed { i, label ->
            val active = i <= phase
            val bar by animateColorAsState(if (active) lang.color() else Palette.Line, tween(300), label = "bar")
            val fg by animateColorAsState(if (i == phase) Palette.Ink else Palette.Muted, tween(300), label = "fg")
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onPick(i) }
                    .padding(vertical = 8.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(bar))
                Spacer(Modifier.height(6.dp))
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg)
            }
        }
    }
}

@Composable
private fun PartsList(parts: List<Part>, ctx: LessonCtx, progress: Progress, header: @Composable () -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { header() }
        itemsIndexed(parts) { _, part ->
            PartView(part, ctx, progress)
        }
    }
}
