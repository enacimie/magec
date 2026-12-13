package com.magec.runtime.plugins.i18n

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import org.koin.java.KoinJavaComponent
import java.util.Locale

/** Bridge to the API 33+ per-app language (`android.app.LocaleManager`). */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object LocaleManagerBridge {

    fun apply(context: Context, languageTag: String) {
        val manager = context.getSystemService(Context.LOCALE_SERVICE) as? LocaleManager
            ?: throw IllegalStateException("El servicio de idioma por app no está disponible")
        manager.applicationLocales = LocaleList.forLanguageTags(languageTag)
    }

    fun current(context: Context): String? =
        (context.getSystemService(Context.LOCALE_SERVICE) as? LocaleManager)
            ?.applicationLocales
            ?.takeIf { !it.isEmpty }
            ?.toLanguageTags()
            ?.substringBefore(',')
}

/**
 * Factory plugin: per-app language.
 *
 * En Android 13+ cambia el idioma de la aplicación de verdad
 * (`LocaleManager`, persistente y visible en los ajustes del sistema) y la
 * plataforma recrea la actividad. En versiones anteriores Android no ofrece
 * that API without AppCompat, so `setLanguage` returns an **honest error**
 * en lugar de fingir el cambio.
 *
 * Configuración en app.yaml (obligatoria — sin ella el build falla):
 * ```yaml
 * plugins:
 *   - id: i18n
 *     version: "1.0.0"
 *     config: {languages: "es, en"}
 * ```
 *
 * Acciones:
 * - `i18n.setLanguage` (`language`) → `{language}`
 * - `i18n.getLanguage` → `{language}`
 * - `i18n.languages` → `{languages}`
 *
 * Pantalla: `type: plugin`, `plugin: i18n`, `screen: settings`.
 */
class I18nPlugin : MagecPlugin {
    override val id = "i18n"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var config = I18nConfig()

    override fun configure(config: Map<String, String>) {
        this.config = I18nConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("i18n.setLanguage") { input ->
            val raw = input.params["language"]?.toString()
            val normalized = I18nSupport.normalize(raw)
            when {
                normalized == null -> ActionResult.Error(
                    "i18n.setLanguage requires 'language' (p. ej. \"es\", \"en\", \"es-ES\")"
                )

                !I18nSupport.isSupported(normalized, config.languages) -> ActionResult.Error(
                    "i18n.setLanguage: '$normalized' no está entre los idiomas configurados " +
                        "(${config.languages.joinToString(", ")})"
                )

                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> ActionResult.Error(
                    "i18n.setLanguage: cambiar el idioma de la app requiere Android 13+ " +
                        "(API 33). Este dispositivo no ofrece esa API."
                )

                else -> setLanguage(normalized).fold(
                    onSuccess = { ActionResult.Success(mapOf("language" to normalized)) },
                    onFailure = { error ->
                        ActionResult.Error(error.message ?: "No se pudo cambiar el idioma")
                    },
                )
            }
        }

        registry.registerAction("i18n.getLanguage") {
            ActionResult.Success(mapOf("language" to (currentLanguage() ?: "")))
        }

        registry.registerAction("i18n.languages") {
            ActionResult.Success(mapOf("languages" to config.languages.joinToString(",")))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "i18n/settings",
            label = "Idioma",
        ) { navController: NavController -> I18nSettingsScreen(navController, this) },
    )

    // ─── API usada también por la pantalla ───────────────────────────────

    fun languages(): List<String> = config.languages

    /** Idioma actual de la app, o null si usa el del sistema. */
    fun currentLanguage(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            LocaleManagerBridge.current(context())
        } else {
            Locale.getDefault().toLanguageTag()
        }

    /** True si el dispositivo puede cambiar el idioma de la app. */
    fun canSetLanguage(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun setLanguage(normalized: String): Result<Unit> = runCatching {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            "cambiar el idioma de la app requiere Android 13+ (API 33)"
        }
        LocaleManagerBridge.apply(context(), normalized)
    }

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()
}
