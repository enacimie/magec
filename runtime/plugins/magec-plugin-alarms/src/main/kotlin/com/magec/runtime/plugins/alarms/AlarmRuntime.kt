package com.magec.runtime.plugins.alarms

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

/** Claves de los intents internos de alarma. */
internal object AlarmIntents {
    const val ACTION_FIRE = "com.magec.runtime.plugins.alarms.FIRE"
    const val EXTRA_ID = "magecAlarmId"
    const val EXTRA_TITLE = "magecAlarmTitle"
    const val EXTRA_BODY = "magecAlarmBody"
}

/** Persistencia de recordatorios pendientes. */
class AlarmStore(private val context: Context) {
    private val preferences
        get() = context.getSharedPreferences("magec_alarms", Context.MODE_PRIVATE)

    fun all(): List<AlarmRecord> {
        val raw = preferences.getString(KEY_RECORDS, null) ?: return emptyList()
        return runCatching { AlarmsCodec.decode(raw) }.getOrElse { emptyList() }
            .sortedBy { it.triggerAt }
    }

    fun save(records: List<AlarmRecord>) {
        preferences.edit().putString(KEY_RECORDS, AlarmsCodec.encode(records)).apply()
    }

    fun add(record: AlarmRecord): List<AlarmRecord> {
        val updated = (all().filterNot { it.id == record.id } + record).sortedBy { it.triggerAt }
        save(updated)
        return updated
    }

    fun remove(id: String): List<AlarmRecord> {
        val updated = all().filterNot { it.id == id }
        save(updated)
        return updated
    }

    /**
     * Nombre de canal persistido: el `AlarmReceiver` se instancia desde el
     * manifiesto (sin acceso a la config del plugin), y sin esto usaba un
     * canal fijo ignorando `config.channelName` (P3).
     */
    var channelName: String?
        get() = preferences.getString(KEY_CHANNEL, null)
        set(value) {
            preferences.edit().putString(KEY_CHANNEL, value).apply()
        }

    private companion object {
        const val KEY_RECORDS = "records"
        const val KEY_CHANNEL = "channel_name"
    }
}

/** Programa recordatorios en AlarmManager. */
class AlarmScheduler(private val context: Context) {

    /** `exact = false` when the system forbids exact alarms and an inexact one was used. */
    data class Outcome(val exact: Boolean)

    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /** True si el sistema permite alarmas exactas (Android 12+ lo restringe). */
    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    /**
     * Programa el recordatorio. En Android 12+ sin permiso de alarmas exactas
     * cae a `setAndAllowWhileIdle` (inexacta, puede retrasarse) y lo informa.
     */
    fun schedule(record: AlarmRecord): Outcome {
        val pendingIntent = firePendingIntent(record, PendingIntent.FLAG_UPDATE_CURRENT)
        val canExact = canScheduleExact()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                record.triggerAt,
                pendingIntent,
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                record.triggerAt,
                pendingIntent,
            )
        }
        return Outcome(exact = canExact)
    }

    /** Cancela el recordatorio si estaba programado. */
    fun cancel(id: String): Boolean {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmIntents.ACTION_FIRE
            putExtra(AlarmIntents.EXTRA_ID, id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode(id),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return false
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        return true
    }

    private fun firePendingIntent(record: AlarmRecord, flags: Int): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmIntents.ACTION_FIRE
            putExtra(AlarmIntents.EXTRA_ID, record.id)
            putExtra(AlarmIntents.EXTRA_TITLE, record.title)
            putExtra(AlarmIntents.EXTRA_BODY, record.body)
        }
        // FLAG_IMMUTABLE es obligatorio desde API 31 (obligatorio, no opcional):
        // without it setExactAndAllowWhileIdle throws IllegalArgumentException.
        return PendingIntent.getBroadcast(
            context,
            requestCode(record.id),
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun requestCode(id: String): Int = id.hashCode()
}

/** Muestra las notificaciones de los recordatorios. */
object AlarmNotifier {

    const val CHANNEL_ID = "magec_alarms"

    /** False when the user blocked notifications (or the permission is missing on 33+). */
    fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun ensureChannel(context: Context, name: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Recordatorios programados por la app"
        }
        manager.createNotificationChannel(channel)
    }

    /** Posts the notification. Returns false (no throw) when permission is missing. */
    fun show(context: Context, id: String, title: String, body: String, channelName: String): Boolean {
        if (!notificationsAllowed(context)) return false
        ensureChannel(context, channelName)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(id.hashCode(), notification)
        return true
    }
}

/** Recibe el disparo de AlarmManager: notifica y limpia el recordatorio. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmIntents.ACTION_FIRE) return
        val id = intent.getStringExtra(AlarmIntents.EXTRA_ID) ?: return
        val title = intent.getStringExtra(AlarmIntents.EXTRA_TITLE).orEmpty().ifBlank { "Recordatorio" }
        val body = intent.getStringExtra(AlarmIntents.EXTRA_BODY).orEmpty()
        val store = AlarmStore(context)

        // Canal real: respeta config.channelName persistido (antes "Recordatorios"
        // fijo, ignorando la config — P3).
        val channel = store.channelName ?: "Recordatorios"
        val shown = AlarmNotifier.show(context, id, title, body, channel)
        if (!shown) {
            android.util.Log.w(
                "MagecAlarms",
                "Recordatorio $id disparado pero la notificación no se mostró (permisos bloqueados)",
            )
        }
        store.remove(id)
    }
}

/**
 * Tras reiniciar el dispositivo AlarmManager pierde las alarmas: se
 * reprograman todas; las que vencieron mientras estaba apagado se disparan al
 * arrancar (comportamiento de recordatorio, no se descartan en silencio).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val scheduler = AlarmScheduler(context)
        AlarmStore(context).all().forEach { record ->
            scheduler.schedule(record)
        }
    }
}
