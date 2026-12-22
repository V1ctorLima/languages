package dev.victorlima.idiomas.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.victorlima.idiomas.MainActivity
import dev.victorlima.idiomas.R
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.data.Library
import dev.victorlima.idiomas.data.Progress
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Lembretes presos aos momentos do dia (café, almoço, noite), como no método:
 * cada um aponta para a tarefa daquele momento e abre direto nela.
 */
object Reminders {
    private const val CHANNEL = "lembretes"
    const val EXTRA_BLOCK = "open_block"
    private const val EXTRA_SLOT = "slot"

    /** Momento do dia → (idioma, id do bloco que ele abre), na ordem dos horários das configurações. */
    val slots = listOf(
        Triple("Café", Lang.DE, "cafe"),
        Triple("Almoço", Lang.EN, "alm"),
        Triple("Noite", Lang.DE, "noite"),
    )

    fun schedule(context: Context, enabled: Boolean, times: List<String>) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        slots.indices.forEach { i ->
            val pi = alarmIntent(context, i)
            am.cancel(pi)
            if (!enabled) return@forEach
            val t = runCatching { LocalTime.parse(times.getOrElse(i) { "08:00" }) }.getOrDefault(LocalTime.of(8, 0))
            var at = LocalDateTime.of(LocalDate.now(), t)
            if (!at.isAfter(LocalDateTime.now())) at = at.plusDays(1)
            val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            // Inexato de propósito: não precisa de permissão especial e economiza bateria.
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, millis, AlarmManager.INTERVAL_DAY, pi)
        }
    }

    private fun alarmIntent(context: Context, slot: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, slot,
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_SLOT, slot),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    internal fun notify(context: Context, slot: Int) {
        if (!canNotify(context)) return
        val (label, lang, blockId) = slots.getOrNull(slot) ?: return
        val today = LocalDate.now().toString()
        val library = Library.load(context)
        val ref = BlockRef(lang, today, blockId)
        val block = library.block(ref)
        val progress = readProgress(context)
        if (block != null && ref.key in progress.done) return // já fez: não incomoda

        val title = block?.title ?: when (slot) {
            0 -> "Hora dos cartões"
            1 -> "Banco de palavras de inglês"
            else -> "Bloco da noite"
        }
        val text = if (block != null) "$label · ${lang.label} · ${block.minutes} min" else "$label · um pouco hoje mantém a sequência"

        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(NotificationChannel(CHANNEL, "Lembretes de estudo", NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { if (block != null) putExtra(EXTRA_BLOCK, ref.key) }
        val pi = PendingIntent.getActivity(context, 100 + slot, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(slot, n) }
    }

    /** Lê o progresso direto do DataStore (o receiver roda sem a tela aberta). */
    private fun readProgress(context: Context): Progress = runCatching {
        kotlinx.coroutines.runBlocking {
            dev.victorlima.idiomas.data.ProgressStore(context).snapshot()
        }
    }.getOrDefault(Progress())
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.notify(context, intent.getIntExtra("slot", -1))
    }
}

/** Depois de reiniciar o celular, os alarmes somem: agenda de novo. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val s = kotlinx.coroutines.runBlocking { dev.victorlima.idiomas.data.ProgressStore(context).snapshot() }.settings
        Reminders.schedule(context, s.reminders, s.reminderTimes)
    }
}
