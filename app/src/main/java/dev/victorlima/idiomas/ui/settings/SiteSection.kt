package dev.victorlima.idiomas.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.sync.SiteSync
import dev.victorlima.idiomas.ui.theme.Palette
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Configurações › Site: liga o app ao site para os dois usarem o mesmo progresso. */
@Composable
internal fun SiteSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by remember { SiteSync.status(context) }.collectAsState()
    var url by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }

    Group {
        Text(if (status.enabled) "Ligado ao site" else "Não ligado", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(
            when {
                status.running -> "Sincronizando…"
                !status.enabled -> "Para estudar também no navegador, com o mesmo progresso. O jeito mais fácil: neste celular, abra o site, vá em Ajustes e toque em Ligar o app."
                status.lastSync > 0 -> "${status.url}\nÚltima sincronização: " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(status.lastSync))
                else -> "${status.url}\nAinda não sincronizou"
            },
            color = Palette.Muted, fontSize = 13.sp,
        )
        status.error?.let { Text(it, color = Palette.Bad, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(12.dp))
        if (status.enabled && status.needsLogin) {
            var user by rememberSaveable { mutableStateOf("") }
            var password by remember { mutableStateOf("") }
            LoginFields(user, { user = it }, password, { password = it }, !status.running)
            Button(
                onClick = { scope.launch { SiteSync.login(context, user, password) } },
                enabled = !status.running && user.isNotBlank() && password.isNotBlank(), modifier = Modifier.padding(vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Ink),
            ) { Text("Entrar") }
        }
        if (status.enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { scope.launch { SiteSync.run(context) } }, enabled = !status.running) { Text("Sincronizar agora", color = Palette.Ink) }
                TextButton(onClick = { SiteSync.unpair(context) }, enabled = !status.running) { Text("Desligar", color = Palette.Muted) }
            }
        } else {
            OutlinedTextField(
                url, { url = it }, Modifier.fillMaxWidth(), label = { Text("Endereço do site") }, placeholder = { Text("https://…") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), colors = fieldColors(),
            )
            OutlinedTextField(
                code, { code = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Código") },
                singleLine = true, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password), colors = fieldColors(),
            )
            Button(
                onClick = {
                    val p = SiteSync.pairing(url, code)
                    if (p == null) Toast.makeText(context, "Confira o endereço (com https://) e o código", Toast.LENGTH_LONG).show()
                    else { code = ""; scope.launch { SiteSync.pair(context, p) } }
                },
                enabled = url.isNotBlank() && code.isNotBlank(), modifier = Modifier.padding(top = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Ink),
            ) { Text("Ligar") }
        }
    }
}

/** O Authentik na frente do site não deixa o app passar pela tela de login, então ele usa uma senha de app. */
@Composable
private fun LoginFields(user: String, onUser: (String) -> Unit, password: String, onPassword: (String) -> Unit, enabled: Boolean) {
    OutlinedTextField(
        user, onUser, Modifier.fillMaxWidth(), enabled = enabled, label = { Text("Usuário do Authentik") }, singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email), colors = fieldColors(),
    )
    OutlinedTextField(
        password, onPassword, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = enabled, label = { Text("Senha de app") }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password), colors = fieldColors(),
    )
}

/** Qualquer página pode abrir o link idiomas://parear, então mostra o endereço e espera a sua confirmação. */
@Composable
fun PairingDialog(pairing: SiteSync.Pairing, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var login by remember { mutableStateOf<String?>(null) }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Ligar o app a ${pairing.host}?") },
        text = {
            Column {
                Text(login ?: "Seu progresso vai para esse endereço e passa a ser o mesmo nos dois. Só confirme se for o seu site.")
                if (login != null) {
                    Spacer(Modifier.height(12.dp))
                    LoginFields(user, { user = it }, password, { password = it }, !busy)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && (login == null || user.isNotBlank() && password.isNotBlank()), onClick = {
                busy = true
                scope.launch {
                    val outcome = if (login == null) SiteSync.pair(context, pairing) else SiteSync.login(context, user, password)
                    if (outcome == SiteSync.Outcome.LOGIN) {
                        login = SiteSync.status(context).value.error
                        busy = false
                        return@launch
                    }
                    val ok = outcome == SiteSync.Outcome.OK
                    Toast.makeText(context, if (ok) "Pronto: app e site com o mesmo progresso" else SiteSync.status(context).value.error ?: "Não consegui sincronizar agora", Toast.LENGTH_LONG).show()
                    onClose()
                }
            }) { Text(if (busy) "Ligando…" else "Ligar", color = Palette.Ink) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onClose) { Text("Cancelar", color = Palette.Muted) } },
        containerColor = Color.White,
    )
}
