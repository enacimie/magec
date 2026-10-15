@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.camera

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch

/**
 * Intent de captura: en Android 10+ guarda la foto en MediaStore y devuelve
 * su URI (resolución completa); en versiones anteriores no hay URI y se usa
 * la miniatura que entrega la app de cámara.
 */
internal fun buildCaptureIntent(context: Context): Pair<Intent, Uri?> {
    val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "magec_${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Magec")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            intent.putExtra(MediaStore.EXTRA_OUTPUT, uri)
        }
        return intent to uri
    }
    return intent to null
}

/**
 * Pantalla de captura: foto, previsualización, metadatos, Base64 (para
 * encadenar con visión de IA), copia de la URI y compartir.
 */
@Composable
fun CameraCaptureScreen(
    navController: NavController,
    plugin: CameraPlugin,
    maxSize: Int,
    quality: Int,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var source by remember { mutableStateOf<String?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var infoText by remember { mutableStateOf("Sin foto todavía") }
    var base64Text by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    // Al cancelar, la fila creada en MediaStore queda vacía (0 bytes) en la
    // galería del usuario: se borra explícitamente.
    fun discardPendingRow() {
        pendingUri?.let { uri ->
            runCatching { context.contentResolver.delete(uri, null, null) }
        }
        pendingUri = null
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            discardPendingRow()
            infoText = "Captura cancelada"
            return@rememberLauncherForActivityResult
        }
        val uri = pendingUri ?: result.data?.data
        val thumbnail = result.data?.extras?.get("data") as? Bitmap
        pendingUri = null
        base64Text = null

        when {
            uri != null -> {
                source = uri.toString()
                busy = true
                infoText = "Cargando foto…"
                scope.launch {
                    plugin.preview(uri.toString(), maxSize)
                        .onSuccess { image ->
                            bitmap = image
                            infoText = "${image.width} × ${image.height} px (máx. $maxSize px)"
                        }
                        .onFailure { error ->
                            bitmap = null
                            infoText = "Error"
                            snackbarHostState.showSnackbar(error.message ?: "No se pudo leer la foto")
                        }
                    plugin.infoOf(uri.toString())
                        .onSuccess { info ->
                            infoText = "${info.width} × ${info.height} px · ${info.sizeLabel} · ${info.mimeType}"
                        }
                    busy = false
                }
            }

            thumbnail != null -> {
                source = null
                bitmap = thumbnail
                infoText = "Miniatura de la cámara: ${thumbnail.width} × ${thumbnail.height} px " +
                    "(Android 9 o anterior no entrega una URI de alta resolución)"
                busy = false
            }

            else -> {
                source = null
                bitmap = null
                busy = false
                discardPendingRow()
                infoText = "La cámara no devolvió ninguna imagen"
                scope.launch { snackbarHostState.showSnackbar("La cámara no devolvió ninguna imagen") }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cámara") },
                navigationIcon = {
                    IconButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.semantics { contentDescription = "Volver" },
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Button(
                onClick = {
                    val (intent, uri) = buildCaptureIntent(context)
                    pendingUri = uri
                    launchCatching(intent, launcher::launch) { message ->
                        scope.launch { snackbarHostState.showSnackbar(message) }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Hacer foto" },
            ) { Text("Hacer foto") }

            val currentSource = source
            if (currentSource != null) {
                Button(
                    onClick = {
                        // Return the capture to the caller screen (navigate
                        // action with `resultField`).
                        com.magec.runtime.plugin.PluginResults.put("camera/capture", currentSource)
                        navController.popBackStack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Usar esta foto" },
                ) { Text("Usar esta foto") }
            }

            Text(
                text = infoText,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = infoText
                },
            )

            val image = bitmap
            if (image != null) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = "Foto capturada",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                )
            }

            if (busy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator()
                    Text("Procesando…")
                }
            }

            if (image != null && !busy) {
                OutlinedButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            val currentSource = source
                            val converted = if (currentSource != null) {
                                plugin.readBase64(currentSource, maxSize, quality)
                            } else {
                                plugin.readBase64Of(image, quality)
                            }
                            converted
                                .onSuccess { result ->
                                    base64Text = result.base64
                                    infoText = "${result.width} × ${result.height} px · " +
                                        "${CameraSupport.humanBytes(result.bytes.toLong())} en Base64"
                                }
                                .onFailure { error ->
                                    snackbarHostState.showSnackbar(error.message ?: "No se pudo generar el Base64")
                                }
                            busy = false
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Convertir foto a Base64" },
                ) { Text("Convertir a Base64") }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val currentSource = source
                            if (currentSource == null) {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        "Esta captura es una miniatura sin URI; usa Convertir a Base64"
                                    )
                                }
                            } else {
                                clipboard.setText(AnnotatedString(currentSource))
                                scope.launch { snackbarHostState.showSnackbar("URI copiada") }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Copiar URI de la foto" },
                    ) { Text("Copiar URI") }

                    OutlinedButton(
                        onClick = {
                            val currentSource = source
                            if (currentSource == null) {
                                scope.launch { snackbarHostState.showSnackbar("No hay URI que compartir") }
                            } else {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/jpeg"
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(currentSource))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                launchCatching(Intent.createChooser(share, "Compartir foto"), context::startActivity) { message ->
                                    scope.launch { snackbarHostState.showSnackbar(message) }
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Compartir foto" },
                    ) { Text("Compartir") }
                }
            }

            base64Text?.let { base64 ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Base64 listo: ${base64.length} caracteres " +
                            "(≈ ${CameraSupport.humanBytes(base64.length.toLong())}). " +
                            "Úsalo con openai.converse (imageBase64) o guárdalo en un campo image.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .padding(12.dp)
                            .semantics { contentDescription = "Imagen convertida a Base64, ${base64.length} caracteres" },
                    )
                }
            }
        }
    }
}

/**
 * Lanza un intent informando del fallo real (sin app de cámara, sin
 * actividad que pueda compartir) en lugar de romper la pantalla.
 */
private fun launchCatching(
    intent: Intent,
    launch: (Intent) -> Unit,
    onError: (String) -> Unit,
) {
    try {
        launch(intent)
    } catch (e: Exception) {
        onError(e.message ?: "No se pudo lanzar la acción (${e.javaClass.simpleName})")
    }
}
