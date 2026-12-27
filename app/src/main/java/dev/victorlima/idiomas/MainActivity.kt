package dev.victorlima.idiomas

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import dev.victorlima.idiomas.sync.SiteSync
import kotlinx.coroutines.launch
import dev.victorlima.idiomas.reminders.Reminders
import dev.victorlima.idiomas.ui.IdiomasApp
import dev.victorlima.idiomas.ui.settings.PairingDialog
import dev.victorlima.idiomas.ui.theme.IdiomasTheme

class MainActivity : ComponentActivity() {
    /** Tarefa pedida por um lembrete (chave do bloco), consumida pela navegação. */
    private val openBlock = mutableStateOf<String?>(null)

    /** Pedido para ligar o app ao site, vindo do link idiomas://parear. Só vale depois da sua confirmação. */
    private val pairing = mutableStateOf<SiteSync.Pairing?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            openBlock.value = intent?.getStringExtra(Reminders.EXTRA_BLOCK)
            pairing.value = SiteSync.pairingFrom(intent?.data)
        }
        setContent {
            IdiomasTheme {
                IdiomasApp(openBlock = openBlock.value, onOpenedBlock = { openBlock.value = null })
                pairing.value?.let { PairingDialog(it) { pairing.value = null } }
            }
        }
    }

    /** Ao abrir o app, busca o que você estudou no site. */
    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { SiteSync.run(applicationContext) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Reminders.EXTRA_BLOCK)?.let { openBlock.value = it }
        SiteSync.pairingFrom(intent.data)?.let { pairing.value = it }
    }
}
