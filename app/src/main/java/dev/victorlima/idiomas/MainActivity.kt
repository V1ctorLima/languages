package dev.victorlima.idiomas

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import dev.victorlima.idiomas.reminders.Reminders
import dev.victorlima.idiomas.ui.IdiomasApp
import dev.victorlima.idiomas.ui.theme.IdiomasTheme

class MainActivity : ComponentActivity() {
    /** Tarefa pedida por um lembrete (chave do bloco), consumida pela navegação. */
    private val openBlock = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openBlock.value = intent?.getStringExtra(Reminders.EXTRA_BLOCK)
        setContent {
            IdiomasTheme {
                IdiomasApp(openBlock = openBlock.value, onOpenedBlock = { openBlock.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Reminders.EXTRA_BLOCK)?.let { openBlock.value = it }
    }
}
