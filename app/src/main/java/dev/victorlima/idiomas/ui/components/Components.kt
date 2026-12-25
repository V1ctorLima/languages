package dev.victorlima.idiomas.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.theme.color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Escopos para a transição de "contêiner" entre o cartão da tarefa e a lição. */
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Abre a sessão de revisão de um idioma (com a chave do bloco da lição, se vier de uma). */
/** Abre a revisão: idioma, bloco cujas palavras entram primeiro, e bloco a marcar como feito ao terminar. */
val LocalOpenReview = compositionLocalOf<(Lang, String?, String?) -> Unit> { { _, _, _ -> } }

/** Abre o shadowing de um texto. */
val LocalOpenShadow = compositionLocalOf<(String) -> Unit> { { } }

/** Abre a leitura real: idioma e, se vier de uma lição, a chave do bloco. */
val LocalOpenReading = compositionLocalOf<(Lang, String) -> Unit> { { _, _ -> } }

@Composable
fun Modifier.sharedCard(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val anim = LocalNavAnimScope.current ?: return this
    return with(shared) {
        // Fade-through: o conteúdo antigo some rápido antes do novo aparecer, para os textos não se sobreporem.
        this@sharedCard.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = anim,
            enter = fadeIn(tween(220, delayMillis = 90)),
            exit = fadeOut(tween(90)),
            boundsTransform = { _, _ -> spring(dampingRatio = 0.9f, stiffness = 380f) },
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(22.dp)),
        )
    }
}

/** Afunda levemente quando pressionado, com mola. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed) 0.97f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return this.graphicsLayer { scaleX = s; scaleY = s }
}

@Composable
fun LangBadge(lang: Lang, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(lang.color())
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(lang.badge, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

/** Anel de progresso que anima até o valor. */
@Composable
fun ProgressRing(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    stroke: Dp = 5.dp,
    track: Color = Palette.Line,
    content: @Composable () -> Unit = {},
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            drawArc(color, -90f, 360f * p, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Círculo de "feito" que pula ao marcar. */
@Composable
fun CheckDot(done: Boolean, color: Color, modifier: Modifier = Modifier, size: Dp = 26.dp) {
    val bg by animateColorAsState(if (done) color else Color.Transparent, tween(220), label = "bg")
    val border by animateColorAsState(if (done) color else Palette.Faint, tween(220), label = "border")
    val scale = remember { Animatable(1f) }
    val firstRun = remember { booleanArrayOf(true) }
    LaunchedEffect(done) {
        if (firstRun[0]) { firstRun[0] = false; return@LaunchedEffect }
        if (done) {
            scale.snapTo(0.6f)
            scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
    }
    val tick by animateFloatAsState(if (done) 1f else 0f, tween(260, delayMillis = 60), label = "tick")
    Box(
        modifier
            .size(size)
            .scale(scale.value)
            .clip(CircleShape)
            .background(bg)
            .border(2.dp, border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.5f)) {
            if (tick > 0f) {
                val w = this.size.width
                val h = this.size.height
                val p1 = Offset(0f, h * 0.55f)
                val p2 = Offset(w * 0.38f, h * 0.9f)
                val p3 = Offset(w, h * 0.12f)
                val split = 0.4f
                val t1 = (tick / split).coerceAtMost(1f)
                drawLine(Color.White, p1, p1 + (p2 - p1) * t1, 2.4.dp.toPx(), StrokeCap.Round)
                if (tick > split) {
                    val t2 = (tick - split) / (1 - split)
                    drawLine(Color.White, p2, p2 + (p3 - p2) * t2, 2.4.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }
}

/** Confete leve para comemorar uma tarefa concluída. */
@Composable
fun Confetti(modifier: Modifier = Modifier, colors: List<Color>) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(1600, easing = FastOutSlowInEasing)) }
    val bits = remember {
        List(70) {
            val angle = Random.nextDouble(-PI * 0.95, -PI * 0.05)
            val speed = Random.nextDouble(0.45, 1.1).toFloat()
            Triple(angle, speed, colors[it % colors.size]) to Random.nextFloat() * 360f
        }
    }
    Canvas(modifier) {
        val origin = Offset(size.width / 2, size.height * 0.42f)
        val reach = size.minDimension * 0.75f
        bits.forEach { (b, rot) ->
            val (angle, speed, c) = b
            val d = reach * speed * t.value
            val gravity = size.height * 0.5f * t.value * t.value
            val pos = origin + Offset((cos(angle) * d).toFloat(), (sin(angle) * d).toFloat() + gravity)
            val alpha = (1f - t.value).coerceIn(0f, 1f)
            val r = rot + t.value * 540f
            val rad = r * PI.toFloat() / 180f
            val dx = cos(rad) * 7.dp.toPx()
            val dy = sin(rad) * 3.dp.toPx()
            drawLine(c.copy(alpha = alpha), pos - Offset(dx, dy), pos + Offset(dx, dy), 4.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** Ícones que não existem no pacote básico do Material. */
object AppIcons {
    private fun icon(name: String, d: String, filled: Boolean = false): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(d),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = if (filled) null else SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

    val Volume = icon("volume", "M4 9v6h4l5 4V5L8 9zM16 8a5 5 0 0 1 0 8M18.5 5.5a8.5 8.5 0 0 1 0 13")
    val Slow = icon("slow", "M4 9v6h4l5 4V5L8 9zM16 10a2.5 2.5 0 0 1 0 4")
    val Stop = icon("stop", "M7 7h10v10H7z", filled = true)
    val Timer = icon("timer", "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM12 9v4l2 2M9 2h6")
    val Path = icon("path", "M6 3v6a6 6 0 0 0 6 6a6 6 0 0 1 6 6M6 3a1 1 0 1 0 0.01 0M18 21a1 1 0 1 0 0.01 0")
    val Chart = icon("chart", "M4 20V10M10 20V4M16 20v-7M22 20H2")
    val Today = icon("today", "M3 11 12 4l9 7v9h-6v-6H9v6H3z")
    val Book = icon("book", "M4 4h12a4 4 0 0 1 4 4v12H8a4 4 0 0 1-4-4zM8 9h8M8 13h6")
    val Copy = icon("copy", "M9 9h11v11H9zM5 15H4V4h11v1")
    val External = icon("external", "M14 4h6v6M20 4l-9 9M18 14v6H4V6h6")
    val Sparkle = icon("sparkle", "M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z")
    val Flame = icon("flame", "M12 22a7 7 0 0 0 7-7c0-4-3-6-4-9-1 2-2 3-4 4 0-2-1-4-1-6-3 3-5 7-5 11a7 7 0 0 0 7 7z")
    val Flag = icon("flag", "M5 21V4M5 4h11l-2 4 2 4H5")
    val Trophy = icon("trophy", "M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0zM7 6H4a3 3 0 0 0 3 4M17 6h3a3 3 0 0 1-3 4")
    val Pen = icon("pen", "M4 20h4L19 9l-4-4L4 16zM14 6l4 4")
    val Card = icon("card", "M3 6h18v12H3zM3 10h18")
    val Mic = icon("mic", "M12 3a3 3 0 0 1 3 3v6a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3zM5 11a7 7 0 0 0 14 0M12 18v3")
    val Play = icon("play", "M7 5v14l12-7z", filled = true)
    val Compare = icon("compare", "M4 8h12l-3-3M20 16H8l3 3")
    val Wave = icon("wave", "M3 12h2M7 8v8M11 5v14M15 8v8M19 11v2")
    val Shuffle = icon("shuffle", "M3 7h4l10 10h4M3 17h4l3-3M14 10l3-3h4M18 4l3 3-3 3M18 14l3 3-3 3")
}
