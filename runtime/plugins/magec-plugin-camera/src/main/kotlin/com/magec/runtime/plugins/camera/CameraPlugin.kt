package com.magec.runtime.plugins.camera

import android.content.Context
import android.graphics.Bitmap
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.java.KoinJavaComponent

/** Configuración del plugin camera declarada en app.yaml. */
data class CameraConfig(
    val maxSize: Int = 768,
    val quality: Int = 85,
) {
    companion object {
        fun from(config: Map<String, String>): CameraConfig = CameraConfig(
            maxSize = (config["maxSize"]?.trim()?.toIntOrNull() ?: 768)
                .coerceIn(CameraSupport.MAX_SIZE_RANGE.first, CameraSupport.MAX_SIZE_RANGE.last),
            quality = (config["quality"]?.trim()?.toIntOrNull() ?: 85)
                .coerceIn(CameraSupport.QUALITY_RANGE.first, CameraSupport.QUALITY_RANGE.last),
        )
    }
}

/** Imagen convertida a Base64 con sus metadatos. */
data class Base64Image(
    val base64: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val bytes: Int,
)

/**
 * Plugin de fábrica: cámara e imágenes.
 *
 * La captura usa la cámara del sistema (`MediaStore.ACTION_IMAGE_CAPTURE`),
 * así que no hace falta declarar `android.permission.CAMERA` ni un
 * FileProvider. En Android 10+ la foto se guarda en MediaStore a resolución
 * completa; en Android 9 e inferiores se recibe la miniatura que devuelve la
 * app de cámara (limitación real del sistema, informada en la UI).
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: camera
 *     version: "1.0.0"
 *     config: {maxSize: "768", quality: "85"}
 * ```
 *
 * Acciones (aceptan `content://`, `file://`, `http(s)://` o ruta absoluta):
 * - `camera.toBase64` (`source`, `maxSize?`, `quality?`)
 *   → `{base64, mimeType, width, height, bytes}`
 * - `camera.info` (`source`) → `{width, height, bytes, mimeType}`
 *
 * Pantalla: `type: plugin`, `plugin: camera`, `screen: capture`
 * (params opcionales `maxSize`, `quality`).
 *
 * Combinación típica con visión de IA:
 * ```yaml
 * - type: call
 *   plugin: camera
 *   action: toBase64
 *   params: {source: "=foto"}          # campo image del registro
 *   onSuccess:
 *     - type: call
 *       plugin: openai
 *       action: converse
 *       params: {message: "¿Qué ves?", imageBase64: "${result.base64}"}
 * ```
 */
class CameraPlugin : MagecPlugin {
    override val id = "camera"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var config = CameraConfig()

    override fun configure(config: Map<String, String>) {
        this.config = CameraConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("camera.toBase64") { input ->
            val source = sourceOf(input.params)
            if (source == null) {
                ActionResult.Error("camera.toBase64 requires 'source' (content://, file://, http(s):// o ruta absoluta)")
            } else {
                val maxSize = CameraSupport.intParam(input.params["maxSize"], config.maxSize, CameraSupport.MAX_SIZE_RANGE)
                val quality = CameraSupport.intParam(input.params["quality"], config.quality, CameraSupport.QUALITY_RANGE)
                readBase64(source, maxSize, quality).fold(
                    onSuccess = { image ->
                        ActionResult.Success(
                            mapOf(
                                "base64" to image.base64,
                                "mimeType" to image.mimeType,
                                "width" to image.width.toString(),
                                "height" to image.height.toString(),
                                "bytes" to image.bytes.toString(),
                            )
                        )
                    },
                    onFailure = { error -> ActionResult.Error(error.message ?: "No se pudo convertir la imagen") },
                )
            }
        }

        registry.registerAction("camera.info") { input ->
            val source = sourceOf(input.params)
            if (source == null) {
                ActionResult.Error("camera.info requires 'source'")
            } else {
                infoOf(source).fold(
                    onSuccess = { info ->
                        ActionResult.Success(
                            mapOf(
                                "width" to info.width.toString(),
                                "height" to info.height.toString(),
                                "bytes" to info.bytes.toString(),
                                "mimeType" to info.mimeType,
                            )
                        )
                    },
                    onFailure = { error -> ActionResult.Error(error.message ?: "No se pudo leer la imagen") },
                )
            }
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "camera/capture",
            label = "Cámara",
            composableWithParams = { navController: NavController, params: Map<String, String> ->
                CameraCaptureScreen(
                    navController = navController,
                    plugin = this,
                    maxSize = CameraSupport.intParam(params["maxSize"], config.maxSize, CameraSupport.MAX_SIZE_RANGE),
                    quality = CameraSupport.intParam(params["quality"], config.quality, CameraSupport.QUALITY_RANGE),
                )
            },
        ) { navController: NavController ->
            CameraCaptureScreen(navController, this, config.maxSize, config.quality)
        },
    )

    // ─── API usada también por la pantalla ───────────────────────────────

    suspend fun readBase64(source: String, maxSize: Int = config.maxSize, quality: Int = config.quality): Result<Base64Image> =
        withContext(Dispatchers.IO) {
            runCatching {
                val context = context()
                val bitmap = ImageOps.decode(context, source, maxSize)
                val (base64, bytes) = ImageOps.toJpegBase64(bitmap, quality)
                Base64Image(
                    base64 = base64,
                    mimeType = "image/jpeg",
                    width = bitmap.width,
                    height = bitmap.height,
                    bytes = bytes,
                )
            }
        }

    /** Base64 de un [Bitmap] ya capturado (ruta de miniatura en Android ≤ 9). */
    suspend fun readBase64Of(bitmap: Bitmap, quality: Int = config.quality): Result<Base64Image> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (base64, bytes) = ImageOps.toJpegBase64(bitmap, quality)
                Base64Image(
                    base64 = base64,
                    mimeType = "image/jpeg",
                    width = bitmap.width,
                    height = bitmap.height,
                    bytes = bytes,
                )
            }
        }

    suspend fun infoOf(source: String): Result<ImageOps.Info> = withContext(Dispatchers.IO) {
        runCatching { ImageOps.info(context(), source) }
    }

    suspend fun preview(source: String, maxSize: Int = config.maxSize): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching { ImageOps.decode(context(), source, maxSize) }
    }

    private fun sourceOf(params: Map<String, Any?>): String? =
        (params["source"] ?: params["uri"] ?: params["path"])?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()
}
