package com.magec.runtime.plugins.alarms

import android.content.Context
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import org.koin.java.KoinJavaComponent

/**
 * Factory plugin: reminders and notifications.
 *
 * Schedules real alarms in `AlarmManager` with notification and re-schedules
 * them after device reboot (`BootReceiver`). On Android 12+
 * without the exact-alarms permission it falls back to inexact alarms and reports it
 * (`exact: false`), en lugar de fallar o mentir.
 *
 * The receivers (`AlarmReceiver`, `BootReceiver`) are declared in the
 * generated manifest from `PluginCatalog.manifestXml`: in copy mode the
 * module manifests are not copied, so the catalog is the only
 * source that works in both modes.
 *
 * Configuration in app.yaml:
 * ```yaml
 * plugins:
 *   - id: alarms
 *     version: "1.0.0"
 *     config: {channelName: "Mis avisos", defaultMinutes: "10"}
 * ```
 *
 * Acciones:
 * - `alarms.schedule` (`title`, `body?`, `inMs?` | `inMinutes?` | `atEpochMs?` | `date?`+`time?`)
 *   -> `{id, triggerAt, when, exact}` (`date` = YYYY-MM-DD of a `date` field,
 *   `time` = HH:MM 24h of a `time` field, 09:00 by default)
 * - `alarms.cancel` (`id`) → `{cancelled}`
 * - `alarms.cancelAll` → `{cancelledCount}`
 * - `alarms.list` → `{count, alarms}` (JSON)
 * - `alarms.notify` (`title`, `body?`) -> immediate notification `{shown}`
 *
 * Pantalla: `type: plugin`, `plugin: alarms`, `screen: reminders`.
 */
class AlarmsPlugin : MagecPlugin {
    override val id = "alarms"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var config = AlarmsConfig()

    override fun configure(config: Map<String, String>) {
        this.config = AlarmsConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("alarms.schedule") { input ->
            val title = (input.params["title"] ?: input.params["message"])?.toString()?.trim()
            if (title.isNullOrEmpty()) {
                ActionResult.Error("alarms.schedule requires 'title'")
            } else {
                // The receiver (instantiated from the manifest) reads the channel of
                // prefs: it is persisted here so it honors config.channelName.
                store().channelName = config.channelName
                val ps = input.params.toMutableMap()
                val hasExplicit = ps["inMs"] != null || ps["inMinutes"] != null || ps["atEpochMs"] != null ||
                    !(ps["date"]?.toString()?.trim().isNullOrEmpty())
                if (!hasExplicit && config.defaultMinutes != null) {
                    ps["inMinutes"] = config.defaultMinutes
                }
                val now = System.currentTimeMillis()
                AlarmSupport.parseSchedule(ps, now).fold(
                    onSuccess = { triggerAt ->
                        val record = AlarmRecord(
                            id = AlarmSupport.newId(),
                            triggerAt = triggerAt,
                            title = title,
                            body = (input.params["body"] ?: input.params["text"])?.toString().orEmpty(),
                        )
                        // setExactAndAllowWhileIdle may throw (permission
                        // exact revoked, aggressive OEM): the action must
                        // return Error instead of letting the exception escape.
                        runCatching { scheduler().schedule(record) }.fold(
                            onSuccess = { outcome ->
                                store().add(record)
                                ActionResult.Success(
                                    mapOf(
                                        "id" to record.id,
                                        "triggerAt" to record.triggerAt.toString(),
                                        "when" to AlarmSupport.formatWhen(record.triggerAt, System.currentTimeMillis()),
                                        "exact" to outcome.exact,
                                        // Scheduling without the notify permission leaves the
                                        // notice invisible: it is reported in the result
                                        // en vez de prometer en silencio (P3).
                                        "notificationsBlocked" to !AlarmNotifier.notificationsAllowed(context()),
                                    )
                                )
                            },
                            onFailure = { error ->
                                ActionResult.Error(
                                    "No se pudo programar el recordatorio: ${error.message ?: error.javaClass.simpleName}"
                                )
                            },
                        )
                    },
                    onFailure = { error -> ActionResult.Error(error.message ?: "Programación no válida") },
                )
            }
        }

        registry.registerAction("alarms.cancel") { input ->
            val id = input.params["id"]?.toString()?.trim()
            if (id.isNullOrEmpty()) {
                ActionResult.Error("alarms.cancel requires 'id'")
            } else {
                val existed = store().all().any { it.id == id }
                scheduler().cancel(id)
                store().remove(id)
                ActionResult.Success(mapOf("cancelled" to existed))
            }
        }

        registry.registerAction("alarms.cancelAll") {
            val records = store().all()
            records.forEach { scheduler().cancel(it.id) }
            store().save(emptyList())
            ActionResult.Success(mapOf("cancelledCount" to records.size.toString()))
        }

        registry.registerAction("alarms.list") {
            val records = store().all()
            ActionResult.Success(
                mapOf(
                    "count" to records.size.toString(),
                    "alarms" to AlarmsCodec.encode(records),
                )
            )
        }

        registry.registerAction("alarms.notify") { input ->
            val title = (input.params["title"] ?: input.params["message"])?.toString()?.trim()
            if (title.isNullOrEmpty()) {
                ActionResult.Error("alarms.notify requires 'title'")
            } else {
                val body = (input.params["body"] ?: input.params["text"])?.toString().orEmpty()
                val shown = notifyNow(title, body)
                if (shown) {
                    ActionResult.Success(mapOf("shown" to true))
                } else {
                    ActionResult.Error(
                        "No se puede notificar: faltan permisos de notificación. " +
                            "Concédelos en la pantalla del plugin (screen: reminders)."
                    )
                }
            }
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "alarms/reminders",
            label = "Recordatorios",
            composableWithParams = { navController: NavController, _: Map<String, String> ->
                AlarmsScreen(navController, this)
            },
        ) { navController: NavController -> AlarmsScreen(navController, this) },
    )

    // --- API also used by the screen ------------------------------------

    fun pending(): List<AlarmRecord> = store().all()

    /** Schedules and persists a reminder; returns the id and whether it was exact. */
    fun scheduleRecord(title: String, body: String, triggerAt: Long): Pair<AlarmRecord, Boolean> {
        store().channelName = config.channelName
        val record = AlarmRecord(id = AlarmSupport.newId(), triggerAt = triggerAt, title = title, body = body)
        val outcome = scheduler().schedule(record)
        store().add(record)
        return record to outcome.exact
    }

    fun cancel(id: String) {
        scheduler().cancel(id)
        store().remove(id)
    }

    fun cancelAll() {
        store().all().forEach { scheduler().cancel(it.id) }
        store().save(emptyList())
    }

    fun notificationsAllowed(): Boolean = AlarmNotifier.notificationsAllowed(context())

    fun canScheduleExact(): Boolean = scheduler().canScheduleExact()

    fun notifyNow(title: String, body: String): Boolean =
        AlarmNotifier.show(context(), AlarmSupport.newId(), title, body, config.channelName)

    fun ensureChannel() {
        AlarmNotifier.ensureChannel(context(), config.channelName)
    }

    val defaultMinutes: Double
        get() = config.defaultMinutes ?: 10.0

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()

    private fun store(): AlarmStore = AlarmStore(context())

    private fun scheduler(): AlarmScheduler = AlarmScheduler(context())
}
