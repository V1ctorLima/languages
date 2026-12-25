package dev.victorlima.idiomas.ui.reading

import android.os.Bundle
import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.ProgressStore
import dev.victorlima.idiomas.data.ReadingCapture
import dev.victorlima.idiomas.sync.DriveSync
import dev.victorlima.idiomas.ui.theme.IdiomasTheme
import dev.victorlima.idiomas.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.LocalDate

fun savedMessage(r: ReadingCapture.Result): String = when {
    r.score == null -> "Guardado em Da leitura. Você confere o significado na revisão."
    r.words.isEmpty() -> "Leitura salva"
    else -> "Leitura salva, ${r.words.size} ${if (r.words.size == 1) "palavra" else "palavras"} no baralho"
}

/** Leitura real dentro do app (Praticar ou a tarefa de leitura da lição). */
@Composable
fun ReadingScreen(vm: AppViewModel, lang: Lang, block: String, onClose: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(Palette.Cream)) {
        Row(
            Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
            Text("Leitura real", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).imePadding()
                .windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                "Em qualquer app, selecione uma palavra e toque em \"Guardar no Idiomas\", ou compartilhe o post com o app.",
                color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp),
            )
            ReadingFlow(
                initialText = "", initialLang = lang, today = LocalDate.now().toString(), block = block,
                onSave = { r ->
                    vm.saveReading(r)
                    Toast.makeText(context, savedMessage(r), Toast.LENGTH_SHORT).show()
                    onClose()
                },
            )
        }
    }
}

/**
 * Aberta pelo menu de seleção de texto ("Guardar no Idiomas") ou pelo compartilhar de outro app.
 * Aparece por cima do app em que você está lendo e fecha ao guardar.
 */
class CaptureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: ""
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
        val initial = if (subject.isNotBlank() && !text.contains(subject)) "$subject\n\n$text" else text
        val store = ProgressStore(applicationContext)
        setContent {
            IdiomasTheme {
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { shown = true }
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
                        .clickable(remember { MutableInteractionSource() }, indication = null) { finish() },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    AnimatedVisibility(shown, enter = slideInVertically(tween(320)) { it }) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Palette.Cream)
                                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                                .windowInsetsPadding(WindowInsets.navigationBars).imePadding()
                                .verticalScroll(rememberScrollState()).padding(20.dp),
                        ) {
                            Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Palette.Line))
                            Spacer(Modifier.height(14.dp))
                            Text("Guardar no Idiomas", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(12.dp))
                            ReadingFlow(
                                initialText = initial, initialLang = null, today = LocalDate.now().toString(),
                                onSave = { r ->
                                    lifecycleScope.launch {
                                        store.update { ReadingCapture.save(it, r, LocalDate.now().toString(), System.currentTimeMillis()) }
                                        DriveSync.scheduleSoon(applicationContext)
                                        Toast.makeText(this@CaptureActivity, savedMessage(r), Toast.LENGTH_SHORT).show()
                                        finish()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
