package dev.victorlima.idiomas.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.audio.VoiceOption
import dev.victorlima.idiomas.ai.CoachModel
import dev.victorlima.idiomas.reminders.Reminders
import dev.victorlima.idiomas.sync.DriveSync
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.ui.theme.color
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.components.LangBadge
import dev.victorlima.idiomas.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val RELEASES = "https://github.com/V1ctorLima/languages/releases"

/**
 * Configurações: perfil, voz, estudo, dados e informações do app.
 * Tudo é salvo na hora; não há botão de salvar.
 */
@Composable
fun SettingsScreen(vm: AppViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val progress by vm.progress.collectAsState()
    val ttsReady by vm.speaker.ready.collectAsState()
    val s = progress.settings
    var confirmReset by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)

    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.updateSettings { it.copy(reminders = true) }
        else Toast.makeText(context, "Sem permissão de notificação, os lembretes não aparecem", Toast.LENGTH_SHORT).show()
    }

    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportJson().toByteArray()) } }
                .onSuccess { Toast.makeText(context, "Backup salvo", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "Não consegui salvar o backup", Toast.LENGTH_SHORT).show() }
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            val ok = text != null && vm.importJson(text)
            Toast.makeText(context, if (ok) "Backup restaurado" else "Esse arquivo não é um backup do app", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().background(Palette.Cream)) {
        Row(
            Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
            Text("Configurações", style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SectionTitle("Perfil") }
            item {
                Group {
                    var name by remember { mutableStateOf(s.name) }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; vm.updateSettings { st -> st.copy(name = it.trim()) } },
                        label = { Text("Seu nome") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    Stepper(
                        title = "Meta diária",
                        subtitle = "Aparece no Hoje como um anel que enche ao longo do dia",
                        value = s.dailyGoal,
                        format = { "$it min" },
                        step = 10, min = 10, max = 240,
                    ) { v -> vm.updateSettings { it.copy(dailyGoal = v) } }
                }
            }

            item { SectionTitle("Voz") }
            item {
                Group {
                    var rate by remember(s.speechRate) { mutableFloatStateOf(s.speechRate) }
                    Text("Velocidade da fala", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Vale para todo o app. O shadowing continua com 0,7×, 0,85× e 1× por cima desta.",
                        color = Palette.Muted, fontSize = 13.sp,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Slider(
                            value = rate,
                            onValueChange = { rate = (it * 20).toInt() / 20f },
                            onValueChangeFinished = { vm.updateSettings { st -> st.copy(speechRate = rate) } },
                            valueRange = 0.6f..1.3f,
                            colors = SliderDefaults.colors(thumbColor = Palette.Ink, activeTrackColor = Palette.Ink, inactiveTrackColor = Palette.Line),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("%.2f×".format(rate).replace('.', ','), fontWeight = FontWeight.SemiBold, modifier = Modifier.width(52.dp))
                    }
                }
            }
            Lang.entries.forEach { lang ->
                item(key = "voice-${lang.code}") {
                    VoicePicker(vm, lang, ttsReady, s.voices[lang.code]) { name ->
                        vm.updateSettings { st -> st.copy(voices = if (name == null) st.voices - lang.code else st.voices + (lang.code to name)) }
                    }
                }
            }
            item {
                LinkRow("Instalar ou baixar vozes no Android", "Configurações de texto para fala do sistema") {
                    runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }

            item { SectionTitle("Estudo") }
            item {
                Group {
                    Lang.entries.forEachIndexed { i, lang ->
                        if (i > 0) Spacer(Modifier.height(14.dp))
                        Stepper(
                            title = "Cartões novos por dia · ${lang.label}",
                            subtitle = null,
                            value = vm.deck.newPerDay(lang, progress),
                            format = { "$it" },
                            step = 5, min = 0, max = 100,
                        ) { v -> vm.setNewPerDay(lang, v) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Toggle("Tocar o áudio ao mostrar o cartão", "Nos cartões de alemão a palavra é lida em voz alta", s.autoPlay) { v ->
                        vm.updateSettings { it.copy(autoPlay = v) }
                    }
                    Toggle("Vibração", "Toques leves ao acertar, trocar de aba e concluir", s.haptics) { v ->
                        vm.updateSettings { it.copy(haptics = v) }
                    }
                }
            }

            item { SectionTitle("Lembretes") }
            item {
                Group {
                    Toggle("Lembretes do dia", "Um aviso por momento: cartões no café, inglês no almoço e o bloco da noite. Se a tarefa já foi feita, não avisa.", s.reminders) { v ->
                        if (v && !Reminders.canNotify(context) && Build.VERSION.SDK_INT >= 33) {
                            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            vm.updateSettings { it.copy(reminders = v) }
                        }
                    }
                    if (s.reminders) {
                        Reminders.slots.forEachIndexed { i, (label, lang, _) ->
                            val time = s.reminderTimes.getOrElse(i) { "08:00" }
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                    val (h, m) = time.split(":").map { it.toInt() }
                                    TimePickerDialog(context, { _, hh, mm ->
                                        val t = "%02d:%02d".format(hh, mm)
                                        vm.updateSettings { st ->
                                            val list = st.reminderTimes.toMutableList()
                                            while (list.size <= i) list += "08:00"
                                            list[i] = t
                                            st.copy(reminderTimes = list)
                                        }
                                    }, h, m, true).show()
                                }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.width(80.dp))
                                Text(lang.label, color = lang.color(), fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text(time, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }

            item { SectionTitle("Conversa com IA") }
            item {
                Group {
                    var key by remember { mutableStateOf(vm.apiKey.value) }
                    var show by remember { mutableStateOf(false) }
                    Text("Chave da API", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(
                        "Para a conversa por turnos com o Claude. Fica cifrada só neste celular e não vai no backup. Crie em platform.claude.com e ponha um limite de gasto baixo.",
                        color = Palette.Muted, fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = key,
                        onValueChange = { key = it; vm.setApiKey(it) },
                        placeholder = { Text("sk-ant-…") },
                        singleLine = true,
                        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { show = !show }) { Text(if (show) "Ocultar" else "Mostrar", color = Palette.Ink) }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("Modelo", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    CoachModel.entries.forEach { m ->
                        val sel = s.coachModel == m.id
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (sel) Palette.Sand else Color.Transparent)
                                .clickable { vm.updateSettings { it.copy(coachModel = m.id) } }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(m.label, fontSize = 15.sp)
                                Text(m.cost, color = Palette.Muted, fontSize = 12.sp)
                            }
                            if (sel) Icon(Icons.Filled.Check, null, tint = Palette.Ink, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            item { SectionTitle("Site") }
            item { SiteSection() }

            item { SectionTitle("Google Drive") }
            item { DriveSection() }

            item { SectionTitle("Dados") }
            item {
                LinkRow("Salvar backup", "Progresso, cartões e configurações num arquivo .json") {
                    saveBackup.launch("idiomas-backup-${LocalDate.now()}.json")
                }
            }
            item {
                LinkRow("Restaurar backup", "Substitui o progresso atual pelo do arquivo, também no site") {
                    openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
            }
            item {
                LinkRow("Zerar progresso", "Apaga tarefas, notas e revisões. Mantém estas configurações.", danger = true) { confirmReset = true }
            }

            item { SectionTitle("Sobre") }
            item { About(context) }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Zerar todo o progresso?") },
            text = { Text("Tarefas feitas, notas, minutos e o histórico dos cartões serão apagados, aqui e no site. Se quiser guardar, salve um backup antes.") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; vm.resetProgress() }) { Text("Zerar", color = Palette.Bad) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar", color = Palette.Ink) } },
            containerColor = Color.White,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(), color = Palette.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 12.dp, start = 4.dp),
    )
}

@Composable
internal fun Group(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(18.dp))
            .padding(16.dp)
            .animateContentSize(),
    ) { content() }
}

@Composable
internal fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Palette.Ink, unfocusedBorderColor = Palette.Line, focusedLabelColor = Palette.Ink, cursorColor = Palette.Ink,
)

@Composable
private fun Stepper(title: String, subtitle: String?, value: Int, format: (Int) -> String, step: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = Palette.Muted, fontSize = 13.sp)
        }
        RoundButton("−", enabled = value > min) { onChange((value - step).coerceAtLeast(min)) }
        Text(format(value), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp))
        RoundButton("+", enabled = value < max) { onChange((value + step).coerceAtMost(max)) }
    }
}

@Composable
private fun RoundButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(Palette.Sand).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 18.sp, color = if (enabled) Palette.Ink else Palette.Faint) }
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, color = Palette.Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Palette.Ink, checkedThumbColor = Color.White),
        )
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, Palette.Line, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = if (danger) Palette.Bad else Palette.Ink)
            Text(subtitle, color = Palette.Muted, fontSize = 13.sp)
        }
        Icon(AppIcons.External, null, tint = Palette.Faint, modifier = Modifier.size(18.dp))
    }
}

/** Lista as vozes instaladas do idioma; tocar numa delas escolhe e faz ouvir um exemplo. */
@Composable
private fun VoicePicker(vm: AppViewModel, lang: Lang, ready: Boolean, selected: String?, onPick: (String?) -> Unit) {
    val tag = remember { vm.ttsTag(lang) }
    var voices by remember { mutableStateOf<List<VoiceOption>>(emptyList()) }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(ready) { if (ready) voices = vm.speaker.voices(tag) }
    val sample = if (lang == Lang.DE) "Hallo! Ich heiße Lukas und ich lerne jeden Tag ein bisschen Deutsch." else "Hi! Consistency beats intensity when you're building a new habit."
    val current = voices.firstOrNull { it.name == selected }

    Group {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
            LangBadge(lang)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Voz do ${lang.label.lowercase()}", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    when {
                        !ready -> "Carregando vozes…"
                        voices.isEmpty() -> "Nenhuma voz instalada. Baixe em Instalar vozes, abaixo."
                        current != null -> current.label
                        else -> "Padrão do Android · ${voices.size} opções"
                    },
                    color = Palette.Muted, fontSize = 13.sp,
                )
            }
            Text(if (expanded) "Fechar" else "Trocar", color = lang.color(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            VoiceRow("Padrão do Android", null, selected == null, lang) {
                onPick(null); vm.speaker.preferredVoices = vm.speaker.preferredVoices - lang.code
                vm.speaker.speak(sample, tag, "voice-test")
            }
            voices.forEach { v ->
                VoiceRow(v.label, if (v.network) "precisa de internet" else null, v.name == selected, lang) {
                    onPick(v.name)
                    vm.speaker.preferredVoices = vm.speaker.preferredVoices + (lang.code to v.name)
                    vm.speaker.speak(sample, tag, "voice-test")
                }
            }
        }
    }
}

@Composable
private fun VoiceRow(label: String, note: String?, selected: Boolean, lang: Lang, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) lang.color().copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Volume, null, tint = lang.color(), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 15.sp)
            if (note != null) Text(note, color = Palette.Muted, fontSize = 12.sp)
        }
        if (selected) Icon(Icons.Filled.Check, null, tint = lang.color(), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun About(context: android.content.Context) {
    val info = remember {
        runCatching {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
            "${pi.versionName} (build $code)"
        }.getOrDefault("?")
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Group {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Idiomas", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("Versão $info", color = Palette.Muted, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "As atualizações chegam pelo Obtainium: abra o Obtainium e puxe para baixo para buscar a versão nova.",
                color = Palette.Muted, fontSize = 13.sp,
            )
        }
        LinkRow("Ver novidades das versões", "Lista de versões no GitHub") {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        Spacer(Modifier.height(4.dp).windowInsetsPadding(WindowInsets.navigationBars))
    }
}

/** Envia o resumo diário (idiomas.json) para o Drive, que o Goals for Life lê. */
@Composable
private fun DriveSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by remember { DriveSync.status(context) }.collectAsState()

    fun after(o: DriveSync.Outcome) {
        val msg = when (o) {
            is DriveSync.Outcome.Sent -> "Progresso enviado ao Drive"
            is DriveSync.Outcome.Unchanged -> "Nada novo para enviar"
            is DriveSync.Outcome.Failed -> o.message
            is DriveSync.Outcome.NeedsConsent -> null
        }
        if (msg != null) Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        scope.launch {
            val token = runCatching { DriveSync.resultFromIntent(context, res.data).accessToken }
                .onFailure { Toast.makeText(context, DriveSync.describe(it), Toast.LENGTH_LONG).show() }.getOrNull()
            if (token != null) {
                DriveSync.setEnabled(context, true)
                after(DriveSync.run(context, force = true, token = token))
            }
        }
    }

    fun connect() = scope.launch {
        runCatching { DriveSync.authorize(context) }
            .onFailure { Toast.makeText(context, DriveSync.describe(it), Toast.LENGTH_LONG).show() }
            .onSuccess { r ->
                val pi = r.pendingIntent
                if (r.hasResolution() && pi != null) consent.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                else {
                    DriveSync.setEnabled(context, true)
                    after(DriveSync.run(context, force = true, token = r.accessToken))
                }
            }
    }

    Group {
        Text(
            if (status.enabled) "Conectado" else "Não conectado",
            fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
        )
        val sub = when {
            status.running -> "Enviando…"
            status.enabled && status.lastSync > 0 -> "Último envio: " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(status.lastSync))
            status.enabled -> "Ainda não enviou"
            else -> "Envia um resumo diário (idiomas.json) para o seu Drive. O app só vê os arquivos que ele mesmo cria."
        }
        Text(sub, color = Palette.Muted, fontSize = 13.sp)
        status.error?.takeIf { status.enabled }?.let { Text(it, color = Palette.Bad, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!status.enabled || status.error != null) {
                Button(
                    onClick = { connect() }, enabled = !status.running,
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Ink),
                ) { Text(if (status.enabled) "Reconectar" else "Conectar") }
            }
            if (status.enabled) {
                OutlinedButton(onClick = {
                    scope.launch {
                        val o = DriveSync.run(context, force = true)
                        if (o is DriveSync.Outcome.NeedsConsent) consent.launch(IntentSenderRequest.Builder(o.intent.intentSender).build()) else after(o)
                    }
                }, enabled = !status.running) { Text("Sincronizar agora", color = Palette.Ink) }
            }
        }
        if (status.enabled) {
            TextButton(onClick = { DriveSync.setEnabled(context, false) }) { Text("Desconectar", color = Palette.Muted) }
        }
    }
}
