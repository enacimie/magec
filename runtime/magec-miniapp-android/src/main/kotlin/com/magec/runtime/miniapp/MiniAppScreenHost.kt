package com.magec.runtime.miniapp

import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import coil.compose.AsyncImage
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.ui.ErrorScreen
import com.magec.runtime.ui.LoadingScreen
import com.magec.runtime.ui.MagecOutlinedTextField
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent

/**
 * Host Compose de pantallas de mini-apps.
 *
 * Carga la pantalla vía [MiniAppScreenController] y renderiza según el
 * tipo: lista, detalle, formulario, wizard, settings, web (WebView real) y
 * `plugin` (pantalla de un plugin del anfitrión: dibujar, sensores, chat…).
 *
 * Las pantallas pueden declarar `actions:` con el mismo vocabulario que
 * app.yaml: `call` a plugins del anfitrión (con `=campo` y `${result.clave}`
 * en cadenas), `set`, `navigate` (relativo a la mini-app), `back`,
 * `openUrl`, `share` y `showSnackbar`.
 */
@Composable
fun MiniAppScreenHost(
    miniAppId: String,
    screenId: String,
    controller: MiniAppScreenController,
    executor: MiniAppActionExecutor,
    recordId: String? = null,
    navController: NavController? = null,
    onNavigate: (String) -> Unit = {},
) {
    var screen by remember(miniAppId, screenId) { mutableStateOf<MiniAppScreen?>(null) }
    var error by remember(miniAppId, screenId) { mutableStateOf<String?>(null) }

    LaunchedEffect(miniAppId, screenId) {
        try {
            screen = controller.loadScreen(miniAppId, screenId)
            error = null
        } catch (e: MiniAppException) {
            error = e.message
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var miniDialog by remember { mutableStateOf<MiniAppEffect.Dialog?>(null) }

    // Efectos genéricos; SetField/RecordUpdated los aplica la pantalla.
    val applyEffects: (List<MiniAppEffect>) -> Unit = { effects ->
        effects.forEach { effect ->
            when (effect) {
                is MiniAppEffect.SetField, is MiniAppEffect.RecordUpdated -> Unit
                is MiniAppEffect.Navigate -> onNavigate(effect.route)
                MiniAppEffect.Back -> onNavigate("back")
                is MiniAppEffect.Snackbar -> scope.launch {
                    snackbarHostState.showSnackbar(effect.message)
                }

                is MiniAppEffect.Dialog -> miniDialog = effect

                is MiniAppEffect.OpenUrl -> runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(effect.url))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.onFailure {
                    scope.launch { snackbarHostState.showSnackbar("No se pudo abrir el enlace") }
                }

                is MiniAppEffect.Share -> runCatching {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, effect.text)
                    }
                    context.startActivity(Intent.createChooser(send, "Compartir"))
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val currentScreen = screen
        when {
            error != null -> ErrorScreen(message = error!!)
            currentScreen == null -> LoadingScreen()
            else -> when (currentScreen.type) {
                MiniAppScreenType.LIST -> MiniAppListScreen(
                    miniAppId, currentScreen, controller, executor, applyEffects, onNavigate,
                )

                MiniAppScreenType.DETAIL -> MiniAppDetailScreen(
                    miniAppId, currentScreen, recordId, controller, executor, applyEffects,
                )

                MiniAppScreenType.FORM -> MiniAppFormScreen(
                    miniAppId, currentScreen, recordId, controller, executor, applyEffects, onNavigate,
                )

                MiniAppScreenType.WIZARD -> MiniAppWizardScreen(
                    miniAppId, currentScreen, controller, executor, applyEffects, onNavigate,
                )

                MiniAppScreenType.SETTINGS -> MiniAppSettingsScreen(miniAppId, currentScreen, controller)
                MiniAppScreenType.DASHBOARD -> MiniAppDashboardScreen(miniAppId, currentScreen, controller)
                MiniAppScreenType.WEB -> MiniAppWebScreen(currentScreen, onNavigate)
                MiniAppScreenType.PLUGIN -> MiniAppPluginScreen(currentScreen, navController)
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    miniDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { miniDialog = null },
            confirmButton = {
                TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { miniDialog = null }) { Text("OK") }
            },
            title = { if (dialog.title.isNotEmpty()) Text(dialog.title) },
            text = { Text(dialog.message) },
        )
    }
}

/**
 * Estado de un formulario de mini-app conservado entre navegaciones.
 *
 * `rememberSaveable` va ligado a la entrada del NavGraph, así que ir a otra
 * pantalla (p. ej. el lienzo de dibujo) y volver no pierde lo escrito.
 */
@Composable
private fun rememberFormValues(
    miniAppId: String,
    screen: MiniAppScreen,
    recordId: String?,
    existing: kotlinx.serialization.json.JsonObject?,
): androidx.compose.runtime.snapshots.SnapshotStateMap<String, String> =
    rememberSaveable(
        miniAppId,
        screen.label,
        recordId,
        saver = listSaver(
            save = { values -> screen.fieldNames.flatMap { listOf(it, values[it] ?: "") } },
            restore = { flat ->
                mutableStateMapOf<String, String>().apply {
                    flat.chunked(2).forEach { pair -> if (pair.size == 2) put(pair[0], pair[1]) }
                }
            },
        ),
    ) {
        mutableStateMapOf<String, String>().apply {
            screen.fieldNames.forEach { field ->
                val current = existing?.get(field)
                    ?.let { runCatching { it.toString().trim('"') }.getOrNull() }
                    ?: ""
                put(field, current)
            }
        }
    }

/**
 * Componente embebido de plugin dentro de un formulario/detalle de mini-app.
 *
 * Resuelve `"plugin/componente"` en el registro del anfitrión; si falta
 * (no debería pasar: validado en la instalación) muestra un error honesto.
 * `selected` siempre refleja el valor vivo del campo destino.
 */
@Composable
private fun MiniAppComponentField(
    ref: MiniAppComponentRef,
    currentValue: String,
    onSelect: (String) -> Unit,
) {
    // Koin puede no estar listo: error honesto en vez de lanzar.
    val registry = remember {
        runCatching { KoinJavaComponent.getKoin().get<PluginRegistry>() }.getOrNull()
    }
    val fullId = ref.fullId()
    val target = registry?.let { remember(fullId) { it.getComponent(fullId) } }
    if (target == null) {
        Text(
            text = "Component '$fullId' is not available",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        target.render(
            props = ref.props + ("selected" to currentValue),
            onEvent = { event, value ->
                if (event == "select") onSelect(value)
            },
        )
    }
}

/** Botones de las acciones declaradas en una pantalla. */
@Composable
private fun MiniAppActionButtons(
    actions: List<MiniAppAction>,
    modifier: Modifier = Modifier,
    scope: CoroutineScope,
    executor: MiniAppActionExecutor,
    environment: () -> MiniAppActionExecutor.Environment,
    onLocal: (MiniAppEffect) -> Boolean,
    applyEffects: (List<MiniAppEffect>) -> Unit,
) {
    if (actions.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.forEach { action ->
            when (action.type) {
                MiniAppActionType.REQUEST_PERMISSION -> MiniAppPermissionButton(
                    action = action,
                    scope = scope,
                    executor = executor,
                    environment = environment,
                    onLocal = onLocal,
                    applyEffects = applyEffects,
                )

                MiniAppActionType.SHOW_CHOOSE -> MiniAppChooseButton(
                    action = action,
                    scope = scope,
                    executor = executor,
                    environment = environment,
                    onLocal = onLocal,
                    applyEffects = applyEffects,
                )

                else -> {
                    if (action.confirm != null) {
                        // P8: `confirm` deja de ser decorativo también en
                        // mini-apps: el botón abre el diálogo y solo ACEPTAR
                        // ejecuta la cadena.
                        var confirmOpen by remember(action) { mutableStateOf(false) }
                        Button(
                            onClick = { confirmOpen = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = action.label ?: action.type.name.lowercase() },
                        ) {
                            Text(action.label ?: action.type.name.lowercase())
                        }
                        if (confirmOpen) {
                            AlertDialog(
                                onDismissRequest = { confirmOpen = false },
                                title = { Text(action.label ?: "Confirmar") },
                                text = { Text(action.confirm) },
                                confirmButton = {
                                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                                        confirmOpen = false
                                        runAction(scope, executor, action, environment(), onLocal, applyEffects)
                                    }) { Text("OK") }
                                },
                                dismissButton = {
                                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { confirmOpen = false }) { Text("Cancelar") }
                                },
                            )
                        }
                    } else Button(
                        onClick = { runAction(scope, executor, action, environment(), onLocal, applyEffects) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = action.label ?: action.type.name.lowercase() },
                    ) {
                    Text(action.label ?: action.action ?: action.type.name.lowercase())
                }
                }
            }
        }
    }
}

/**
 * Botón `requestPermission` de mini-app (F5): diálogo real del sistema con
 * ramas granted (`onSuccess`) y denied (`onError`, snackbar por defecto).
 *
 * El launcher vive en composición (aquí); las ramas se ejecutan con el
 * entorno fresco vía [executor], igual que `runAction`.
 */
@Composable
private fun MiniAppPermissionButton(
    action: MiniAppAction,
    scope: CoroutineScope,
    executor: MiniAppActionExecutor,
    environment: () -> MiniAppActionExecutor.Environment,
    onLocal: (MiniAppEffect) -> Boolean,
    applyEffects: (List<MiniAppEffect>) -> Unit,
) {
    val context = LocalContext.current
    val entry = MiniAppPermissions.resolve(action.permission)
    if (entry == null) {
        Text(
            text = "Unknown permission '${action.permission}'",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }
    var granted by remember(entry.manifest) {
        mutableStateOf(isPermissionGranted(context, entry.manifest))
    }
    fun runBranch(branch: List<MiniAppAction>) {
        scope.launch {
            for (chained in branch) {
                val effects = executor.run(chained, environment())
                applyEffects(effects.filterNot(onLocal))
            }
        }
    }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { isGranted: Boolean ->
        granted = isGranted
        if (isGranted) {
            runBranch(action.onSuccess)
        } else {
            runBranch(
                action.onError ?: listOf(
                    MiniAppAction(
                        type = MiniAppActionType.SNACKBAR,
                        message = "Permission denied: ${entry.humanName}",
                    )
                )
            )
        }
    }
    Button(
        onClick = {
            if (granted) {
                runBranch(action.onSuccess)
            } else {
                launcher.launch(entry.manifest)
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { contentDescription = action.label ?: "Allow ${entry.humanName}" },
    ) {
        Text(action.label ?: "Allow ${entry.humanName}")
    }
}

/**
 * Botón `showChoose` de mini-app: diálogo autocontenido de dos botones
 * (`options[0]` → `then`, `options[1]` → `else`), con estado local para que
 * convivan varios en una pantalla. Mismo vocabulario que app.yaml.
 *
 * La instalación garantiza `message` + dos `options` (ver
 * [MiniAppCapabilities.verifyChoose]); aquí solo queda mostrar y ejecutar.
 */
@Composable
private fun MiniAppChooseButton(
    action: MiniAppAction,
    scope: CoroutineScope,
    executor: MiniAppActionExecutor,
    environment: () -> MiniAppActionExecutor.Environment,
    onLocal: (MiniAppEffect) -> Boolean,
    applyEffects: (List<MiniAppEffect>) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    fun runBranch(branch: List<MiniAppAction>) {
        scope.launch {
            for (chained in branch) {
                val effects = executor.run(chained, environment())
                applyEffects(effects.filterNot(onLocal))
            }
        }
    }
    Button(
        onClick = { open = true },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { contentDescription = action.label ?: "Elegir" },
    ) {
        Text(action.label ?: "Elegir")
    }
    if (open) {
        val fields = environment().fields
        val title = action.title?.let { MiniAppActionParams.resolve(it, fields, null) } ?: ""
        val message = MiniAppActionParams.resolve(action.message.orEmpty(), fields, null)
        val option0 = action.options.getOrNull(0)?.let { MiniAppActionParams.resolve(it, fields, null) }
            ?.takeIf { it.isNotBlank() } ?: "Sí"
        val option1 = action.options.getOrNull(1)?.let { MiniAppActionParams.resolve(it, fields, null) }
            ?.takeIf { it.isNotBlank() } ?: "No"
        AlertDialog(
            // P8: `cancelable: false` bloquea el cierre por fuera/Back, como
            // en el showChoose nativo (las ramas siguen cerrando).
            onDismissRequest = { if (action.cancelable != false) open = false },
            title = { if (title.isNotEmpty()) Text(title) },
            text = { Text(message) },
            confirmButton = {
                TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                    open = false
                    runBranch(action.thenActions.orEmpty())
                }) { Text(option0) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                    open = false
                    runBranch(action.elseActions.orEmpty())
                }) { Text(option1) }
            },
        )
    }
}

/**
 * Concedido inicial: `checkSelfPermission` (no se pide dos veces lo ya
 * concedido). `POST_NOTIFICATIONS` no existe antes de API 33: allí no hay
 * diálogo que mostrar y se trata como concedido.
 */
private fun isPermissionGranted(context: android.content.Context, manifest: String): Boolean {
    if (manifest == "android.permission.POST_NOTIFICATIONS" && android.os.Build.VERSION.SDK_INT < 33) {
        return true
    }
    return androidx.core.content.ContextCompat.checkSelfPermission(
        context,
        manifest,
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
}

/**
 * Ejecuta una acción y reparte los efectos: los que la pantalla trata
 * localmente ([onLocal]) no llegan al aplicador genérico.
 */
private fun runAction(
    scope: CoroutineScope,
    executor: MiniAppActionExecutor,
    action: MiniAppAction,
    environment: MiniAppActionExecutor.Environment,
    onLocal: (MiniAppEffect) -> Boolean,
    applyEffects: (List<MiniAppEffect>) -> Unit,
) {
    scope.launch {
        val effects = executor.run(action, environment)
        applyEffects(effects.filterNot(onLocal))
    }
}

/**
 * Colecciona las suscripciones `events:` de una pantalla mientras está en
 * composición y ejecuta `onEvent` con `${event.clave}`.
 *
 * El entorno se pide fresco en cada evento ([environment]) para ver los
 * campos actuales; los efectos locales (SetField/RecordUpdated) los aplica
 * la pantalla ([onLocal]) y el resto va al aplicador genérico.
 */
@Composable
private fun MiniAppEventCollector(
    screen: MiniAppScreen,
    executor: MiniAppActionExecutor,
    environment: () -> MiniAppActionExecutor.Environment,
    onLocal: (MiniAppEffect) -> Boolean,
    applyEffects: (List<MiniAppEffect>) -> Unit,
) {
    if (screen.events.isEmpty()) return
    val registry = remember { KoinJavaComponent.getKoin().get<PluginRegistry>() }
    LaunchedEffect(screen) {
        screen.events.forEach { subscription ->
            launch {
                val plugin = subscription.plugin?.trim().orEmpty()
                val event = subscription.event?.trim().orEmpty()
                val flow = registry.getEvent("$plugin.$event")
                if (flow == null) {
                    applyEffects(
                        listOf(MiniAppEffect.Snackbar("Event '$plugin.$event' is not available"))
                    )
                    return@launch
                }
                val throttle = subscription.throttleMs?.trim()?.toLongOrNull()
                    ?.coerceIn(0L, 60_000L) ?: 0L
                val collected = if (throttle > 0) flow.sample(throttle) else flow
                collected.collect { payload ->
                    // Un evento que falla no puede matar el collect entero
                    // (las demás suscripciones morirían en silencio).
                    try {
                        val eventData = payload.mapValues { (_, value) -> value?.toString() ?: "" }
                        // El trabajo del plugin (red incluida) fuera de Main;
                        // applyEffects vuelve a Main para tocar estado Compose.
                        val effects = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            executor.runEvent(subscription.onEvent, environment(), eventData)
                        }
                        applyEffects(effects.filterNot(onLocal))
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        applyEffects(
                            listOf(
                                MiniAppEffect.Snackbar(
                                    "Event '$plugin.$event' failed: ${t.message ?: t::class.simpleName}"
                                )
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier
            .padding(bottom = 16.dp)
            .semantics { heading() },
    )
}

@Composable
private fun MiniAppListScreen(
    miniAppId: String,
    screen: MiniAppScreen,
    controller: MiniAppScreenController,
    executor: MiniAppActionExecutor,
    applyEffects: (List<MiniAppEffect>) -> Unit,
    onNavigate: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // P8: `search`/`sort`/`items.image` del vocabulario de lista ahora se
    // aplican (antes se parseaban y se ignoraban en silencio).
    var query by remember(miniAppId, screen) { mutableStateOf("") }
    val rows = remember(miniAppId, screen, query) { controller.listRows(miniAppId, screen, query) }
    val label = screen.label ?: "Items"
    val detailScreen = screen.detail?.trim()?.takeIf { it.isNotEmpty() }
    val environment = MiniAppActionExecutor.Environment(miniAppId, screen)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "$label screen" },
    ) {
        ScreenHeader(label)

        if (screen.search.isNotEmpty()) {
            MagecOutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search $label" },
                label = { Text("Search") },
                singleLine = true,
            )
            Spacer(modifier = Modifier.height(8.dp))
            // Recuento anunciado para lectores de pantalla (igual que CRUD).
            Text(
                text = "${rows.size} items",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        MiniAppActionButtons(
            actions = screen.actions,
            scope = scope,
            executor = executor,
            environment = { environment },
            onLocal = { false },
            applyEffects = applyEffects,
        )

        if (rows.isEmpty()) {
            Text(
                text = "No items yet",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { contentDescription = "Empty list" },
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rows, key = { it.id }) { row ->
                    val navigable = detailScreen != null
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .then(
                                if (navigable) {
                                    Modifier.clickable {
                                        onNavigate("$miniAppId/$detailScreen?recordId=${row.id}")
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .semantics(mergeDescendants = true) {
                                contentDescription = if (navigable) {
                                    "Abrir ${row.title}"
                                } else {
                                    listOfNotNull(row.title, row.subtitle).joinToString(". ")
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            row.image?.let { source ->
                                // 48dp como en las listas CRUD; decorativa:
                                // la fusión de semánticos ya anuncia el título.
                                AsyncImage(
                                    model = source,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = row.title, style = MaterialTheme.typography.titleMedium)
                                row.subtitle?.takeIf { it.isNotBlank() }?.let {
                                    Text(text = it, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            row.trailing?.takeIf { it.isNotBlank() }?.let {
                                Text(text = it, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniAppDetailScreen(
    miniAppId: String,
    screen: MiniAppScreen,
    recordId: String?,
    controller: MiniAppScreenController,
    executor: MiniAppActionExecutor,
    applyEffects: (List<MiniAppEffect>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var record by remember(miniAppId, recordId) {
        mutableStateOf(controller.record(miniAppId, screen, recordId))
    }
    val environment = MiniAppActionExecutor.Environment(
        miniAppId = miniAppId,
        screen = screen,
        recordId = recordId,
        fields = record?.textFields().orEmpty(),
    )

    MiniAppEventCollector(
        screen = screen,
        executor = executor,
        environment = {
            environment.copy(fields = record?.textFields().orEmpty())
        },
        onLocal = { effect ->
            if (effect is MiniAppEffect.RecordUpdated) {
                record = controller.record(miniAppId, screen, recordId)
                true
            } else {
                false
            }
        },
        applyEffects = applyEffects,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Detail screen" },
    ) {
        ScreenHeader(screen.label ?: "Detail")

        if (record == null) {
            Text(text = "Item not found", style = MaterialTheme.typography.bodyMedium)
        } else {
            val recordFields = record?.textFields().orEmpty()
            // Orden del YAML: campos y componentes embebidos (F4) mezclados.
            screen.fields.forEach { ref ->
                when (ref) {
                    is MiniAppField.Field -> {
                        val value = recordFields[ref.name].orEmpty()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "${ref.name}: $value"
                                },
                        ) {
                            Text(
                                text = ref.name.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(text = value, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    is MiniAppField.Component -> {
                        val target = ref.component.props["field"]?.trim().orEmpty()
                        MiniAppComponentField(
                            ref = ref.component,
                            currentValue = recordFields[target].orEmpty(),
                            onSelect = { selected ->
                                if (target.isNotEmpty()) {
                                    controller.saveRecord(
                                        miniAppId,
                                        screen,
                                        recordFields + (target to selected),
                                        recordId,
                                    )
                                    record = controller.record(miniAppId, screen, recordId)
                                }
                            },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        MiniAppActionButtons(
            actions = screen.actions,
            scope = scope,
            executor = executor,
            environment = { environment },
            onLocal = { effect ->
                if (effect is MiniAppEffect.RecordUpdated) {
                    record = controller.record(miniAppId, screen, recordId)
                    scope.launch { }
                    true
                } else {
                    false
                }
            },
            applyEffects = applyEffects,
        )
    }
}

@Composable
private fun MiniAppFormScreen(
    miniAppId: String,
    screen: MiniAppScreen,
    recordId: String?,
    controller: MiniAppScreenController,
    executor: MiniAppActionExecutor,
    applyEffects: (List<MiniAppEffect>) -> Unit,
    onNavigate: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val existing = remember(miniAppId, recordId) { controller.record(miniAppId, screen, recordId) }
    val values = rememberFormValues(miniAppId, screen, recordId, existing)

    fun environment() = MiniAppActionExecutor.Environment(
        miniAppId = miniAppId,
        screen = screen,
        recordId = recordId,
        fields = values.toMap(),
    )

    MiniAppEventCollector(
        screen = screen,
        executor = executor,
        environment = ::environment,
        onLocal = { effect ->
            if (effect is MiniAppEffect.SetField) {
                values[effect.field] = effect.value
                true
            } else {
                false
            }
        },
        applyEffects = applyEffects,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Form screen" },
    ) {
        ScreenHeader(screen.label ?: if (recordId == null) "New item" else "Edit item")

        MiniAppActionButtons(
            actions = screen.actions,
            scope = scope,
            executor = executor,
            environment = { environment() },
            onLocal = { effect ->
                if (effect is MiniAppEffect.SetField) {
                    values[effect.field] = effect.value
                    true
                } else {
                    false
                }
            },
            applyEffects = applyEffects,
        )

        screen.fields.forEach { ref ->
            when (ref) {
                is MiniAppField.Field -> {
                    val field = ref.name
                    MagecOutlinedTextField(
                        value = values[field] ?: "",
                        onValueChange = { values[field] = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(field.replaceFirstChar { it.uppercase() }) },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                is MiniAppField.Component -> {
                    val target = ref.component.props["field"]?.trim().orEmpty()
                    MiniAppComponentField(
                        ref = ref.component,
                        currentValue = values[target] ?: "",
                        onSelect = { selected ->
                            if (target.isNotEmpty()) values[target] = selected
                        },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    controller.saveRecord(miniAppId, screen, values.toMap(), recordId)
                    onNavigate("back")
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save")
            }
            OutlinedButton(
                onClick = { onNavigate("back") },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun MiniAppWizardScreen(
    miniAppId: String,
    screen: MiniAppScreen,
    controller: MiniAppScreenController,
    executor: MiniAppActionExecutor,
    applyEffects: (List<MiniAppEffect>) -> Unit,
    onNavigate: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // Sin `steps:` declarados, un wizard es un formulario de un solo paso con
    // sus campos (igual que el wizard nativo: lo no agrupado cae en el último).
    val stepEntries: List<Pair<String, List<String>>> =
        if (screen.steps.isNotEmpty()) screen.steps.map { (title, fields) -> title to fields }
        else listOf((screen.label ?: "Details") to screen.fieldNames)
    val totalSteps = stepEntries.size.coerceAtLeast(1)
    val allStepFields = stepEntries.flatMap { it.second }.distinct()
    val values = rememberFormValues(
        miniAppId = miniAppId,
        screen = screen.copy(fields = allStepFields.map { MiniAppField.Field(it) }),
        recordId = null,
        existing = null,
    )
    var currentStep by rememberSaveable { mutableStateOf(0) }

    fun environment() = MiniAppActionExecutor.Environment(
        miniAppId = miniAppId,
        screen = screen,
        fields = values.toMap(),
    )

    MiniAppEventCollector(
        screen = screen,
        executor = executor,
        environment = ::environment,
        onLocal = { effect ->
            if (effect is MiniAppEffect.SetField) {
                values[effect.field] = effect.value
                true
            } else {
                false
            }
        },
        applyEffects = applyEffects,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Wizard screen" },
    ) {
        ScreenHeader(screen.label ?: "Wizard")

        MiniAppActionButtons(
            actions = screen.actions,
            scope = scope,
            executor = executor,
            environment = { environment() },
            onLocal = { effect ->
                if (effect is MiniAppEffect.SetField) {
                    values[effect.field] = effect.value
                    true
                } else {
                    false
                }
            },
            applyEffects = applyEffects,
        )

        // T20: paginación real por paso (igual que el wizard nativo): barra de
        // progreso, anuncio de "paso N de M" en región viva, y SOLO los campos
        // del paso activo componibles (antes salían todos de golpe).
        LinearProgressIndicator(
            progress = { (currentStep + 1).toFloat() / totalSteps },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Paso ${currentStep + 1} de $totalSteps" },
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Step ${currentStep + 1} of $totalSteps",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
        )
        val (stepTitle, stepFields) = stepEntries.getOrElse(currentStep) { stepEntries.last() }
        Text(
            text = stepTitle,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .padding(top = 8.dp, bottom = 4.dp)
                .semantics { heading() },
        )
        stepFields.forEach { field ->
            MagecOutlinedTextField(
                value = values[field] ?: "",
                onValueChange = { values[field] = it },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = field },
                label = { Text(field.replaceFirstChar { it.uppercase() }) },
            )
            Spacer(modifier = Modifier.height(8.dp))
            // Componentes embebidos (F4/T7): se renderizan tras el campo
            // al que escriben, igual que en el wizard nativo.
            screen.fields.forEach { ref ->
                if (ref is MiniAppField.Component && ref.component.props["field"]?.trim() == field) {
                    MiniAppComponentField(
                        ref = ref.component,
                        currentValue = values[field] ?: "",
                        onSelect = { selected -> values[field] = selected },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (currentStep > 0) {
                OutlinedButton(
                    onClick = { currentStep-- },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Back")
                }
            }
            if (currentStep < totalSteps - 1) {
                Button(
                    onClick = { currentStep++ },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = {
                        controller.saveRecord(miniAppId, screen, values.toMap())
                        onNavigate("back")
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Finish")
                }
            }
        }
    }
}

@Composable
private fun MiniAppSettingsScreen(
    miniAppId: String,
    screen: MiniAppScreen,
    controller: MiniAppScreenController,
) {
    // P8: ajustes de mini-app reales y persistentes (antes texto estático
    // sin inputs). Se guardan como un registro por clave bajo la entidad
    // reservada `_settings`; valores de cadena (el modelo runtime de pantalla
    // no declara tipos).
    val saved = remember(miniAppId, screen) { controller.settingsValues(miniAppId) }
    val values = remember(miniAppId, screen) { mutableStateMapOf<String, String>().apply { putAll(saved) } }
    var confirmation by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Settings screen" },
    ) {
        ScreenHeader(screen.label ?: "Settings")
        if (screen.fieldNames.isEmpty()) {
            Text(text = "No settings", style = MaterialTheme.typography.bodyMedium)
        } else {
            screen.fieldNames.forEach { field ->
                MagecOutlinedTextField(
                    value = values[field] ?: "",
                    onValueChange = { values[field] = it },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = field },
                    label = { Text(field.replaceFirstChar { it.uppercase() }) },
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Button(
                onClick = {
                    controller.saveSettings(miniAppId, values.toMap())
                    confirmation = "Settings saved"
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save")
            }
            confirmation?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

@Composable
private fun MiniAppDashboardScreen(
    miniAppId: String,
    screen: MiniAppScreen,
    controller: MiniAppScreenController,
) {
    val count = remember(miniAppId, screen) { controller.recordCount(miniAppId, screen) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Dashboard screen" },
    ) {
        ScreenHeader(screen.label ?: "Dashboard")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = screen.entity ?: "Items", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = "${screen.entity ?: "items"}: $count"
                    },
                )
            }
        }
    }
}

/**
 * Puerta de esquemas del WebView (mini-apps y navegación interna): solo
 * http(s). Todo lo demás (`file:`, `javascript:`, `intent:`, `data:`…)
 * se rechaza, con o sin `://`.
 */
internal fun isWebUrlAllowed(url: String): Boolean {
    val scheme = url.trim().substringBefore("://", "").substringBefore(":").lowercase()
    return scheme == "http" || scheme == "https"
}

/**
 * Pantalla `type: web`: WebView real con JavaScript y navegación atrás.
 */
@Composable
private fun MiniAppWebScreen(screen: MiniAppScreen, onNavigate: (String) -> Unit) {
    val url = screen.url?.trim().orEmpty()
    if (url.isEmpty()) {
        ErrorScreen(
            message = "La pantalla web no declara 'url': añade `url: \"https://…\"` al YAML de la pantalla."
        )
        return
    }
    // Solo http(s): un file:///javascript:/intent: de un paquete de terceros
    // no debe cargarse en el WebView del anfitrión.
    if (!isWebUrlAllowed(url)) {
        ErrorScreen(
            message = "La pantalla web solo admite http(s): '$url'. " +
                "Esquemas como file://, javascript: o intent: están bloqueados por seguridad."
        )
        return
    }

    var webView by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val view = webView
        if (view?.canGoBack() == true) view.goBack() else onNavigate("back")
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.let { view ->
                (view.parent as? android.view.ViewGroup)?.removeView(view)
                view.stopLoading()
                view.removeAllViews()
                view.destroy()
            }
            webView = null
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                // Un YAML de terceros no navega fuera del contenido web.
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: android.webkit.WebResourceRequest?,
                    ): Boolean {
                        // Cancela (true) todo lo que no sea http(s): la
                        // navegación interna no puede escapar a otros esquemas.
                        val target = request?.url?.toString() ?: return false
                        return !isWebUrlAllowed(target)
                    }
                }
                webView = this
                loadUrl(url)
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .semantics { contentDescription = "Web content" },
    )
}

/**
 * Pantalla `type: plugin`: renderiza la pantalla de un plugin del anfitrión
 * (dibujar, sensores en vivo, chat de IA…). Errores honestos si el plugin
 * no está compilado, la pantalla no existe o no acepta params.
 */
@Composable
private fun MiniAppPluginScreen(screen: MiniAppScreen, navController: NavController?) {
    val pluginId = screen.plugin?.trim().orEmpty()
    val screenId = screen.screen?.trim().orEmpty()

    when {
        pluginId.isEmpty() || screenId.isEmpty() -> ErrorScreen(
            message = "La pantalla de plugin necesita 'plugin' y 'screen' en el YAML"
        )

        navController == null -> ErrorScreen(
            message = "Esta pantalla de plugin necesita el NavController del anfitrión (ruta generada sin navegación)"
        )

        else -> {
            val registry = remember {
                runCatching { KoinJavaComponent.getKoin().get<PluginRegistry>() }.getOrNull()
            }
            val target = registry?.activeScreen(pluginId, screenId)
            when {
                target == null -> ErrorScreen(
                    message = "La mini-app necesita el plugin '$pluginId' (pantalla '$screenId') y esta app " +
                        "no lo incluye o está desactivado"
                )

                screen.params.isNotEmpty() -> {
                    val withParams = target.composableWithParams
                    if (withParams == null) {
                        ErrorScreen(
                            message = "La pantalla '$pluginId/$screenId' no acepta params y la mini-app los declara"
                        )
                    } else {
                        withParams(navController, screen.params)
                    }
                }

                else -> target.composable(navController)
            }
        }
    }
}
