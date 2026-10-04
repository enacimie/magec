package com.magec.runtime.miniapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.magec.runtime.ui.ErrorScreen
import com.magec.runtime.ui.LoadingScreen
import com.magec.runtime.ui.MagecOutlinedTextField

/**
 * Host Compose de pantallas de mini-apps.
 *
 * Carga la pantalla vía [MiniAppScreenController] y renderiza según el
 * tipo: lista, detalle, formulario, wizard, settings. Es la capa fina
 * sobre la lógica testeable del controlador.
 *
 * Rutas: `onNavigate("back")` para volver; `onNavigate(route)` para
 * navegar a otras rutas de la app o de la mini-app.
 */
@Composable
fun MiniAppScreenHost(
    miniAppId: String,
    screenId: String,
    controller: MiniAppScreenController,
    recordId: String? = null,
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

    val currentScreen = screen
    when {
        error != null -> ErrorScreen(message = error!!)
        currentScreen == null -> LoadingScreen()
        else -> when (currentScreen.type) {
            MiniAppScreenType.LIST -> MiniAppListScreen(miniAppId, currentScreen, controller)
            MiniAppScreenType.DETAIL -> MiniAppDetailScreen(miniAppId, currentScreen, recordId, controller, onNavigate)
            MiniAppScreenType.FORM -> MiniAppFormScreen(miniAppId, currentScreen, recordId, controller, onNavigate)
            MiniAppScreenType.WIZARD -> MiniAppWizardScreen(miniAppId, currentScreen, controller, onNavigate)
            MiniAppScreenType.SETTINGS -> MiniAppSettingsScreen(currentScreen)
            MiniAppScreenType.DASHBOARD -> MiniAppDashboardScreen(miniAppId, currentScreen, controller)
            MiniAppScreenType.WEB -> MiniAppWebPlaceholderScreen(currentScreen)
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
) {
    val rows = remember(miniAppId, screen) { controller.listRows(miniAppId, screen) }
    val label = screen.label ?: "Items"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "$label screen" },
    ) {
        ScreenHeader(label)

        if (rows.isEmpty()) {
            Text(
                text = "No items yet",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { contentDescription = "Empty list" },
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rows, key = { it.id }) { row ->
                    // La navegación al detalle se conectará cuando el
                    // manifest declare la ruta de detalle; por ahora la
                    // fila es informativa (sin click falso).
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = listOfNotNull(row.title, row.subtitle).joinToString(". ")
                            },
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = row.title, style = MaterialTheme.typography.titleMedium)
                            row.subtitle?.takeIf { it.isNotBlank() }?.let {
                                Text(text = it, style = MaterialTheme.typography.bodyMedium)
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
    onNavigate: (String) -> Unit,
) {
    val record = remember(miniAppId, recordId) { controller.record(miniAppId, screen, recordId) }
    val fields = controller.fieldValues(screen, record)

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
            fields.forEach { (name, value) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$name: $value"
                        },
                ) {
                    Text(
                        text = name.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(text = value, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun MiniAppFormScreen(
    miniAppId: String,
    screen: MiniAppScreen,
    recordId: String?,
    controller: MiniAppScreenController,
    onNavigate: (String) -> Unit,
) {
    val existing = remember(miniAppId, recordId) { controller.record(miniAppId, screen, recordId) }
    val values = remember(miniAppId, recordId) {
        mutableStateMapOf<String, String>().apply {
            screen.fields.forEach { field ->
                val current = existing?.get(field)
                    ?.let { runCatching { it.toString().trim('"') }.getOrNull() }
                    ?: ""
                put(field, current)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Form screen" },
    ) {
        ScreenHeader(screen.label ?: if (recordId == null) "New item" else "Edit item")

        screen.fields.forEach { field ->
            MagecOutlinedTextField(
                value = values[field] ?: "",
                onValueChange = { values[field] = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(field.replaceFirstChar { it.uppercase() }) },
            )
            Spacer(modifier = Modifier.height(8.dp))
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
    onNavigate: (String) -> Unit,
) {
    // El wizard renderiza los pasos como secciones de un formulario único
    // (la navegación por pasos es una mejora posterior del host).
    val values = remember(miniAppId) {
        mutableStateMapOf<String, String>().apply {
            screen.steps.values.flatten().forEach { field -> put(field, "") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Wizard screen" },
    ) {
        ScreenHeader(screen.label ?: "Wizard")

        screen.steps.forEach { (stepTitle, fields) ->
            Text(
                text = stepTitle,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 4.dp)
                    .semantics { heading() },
            )
            fields.forEach { field ->
                MagecOutlinedTextField(
                    value = values[field] ?: "",
                    onValueChange = { values[field] = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(field.replaceFirstChar { it.uppercase() }) },
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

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

@Composable
private fun MiniAppSettingsScreen(screen: MiniAppScreen) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Settings screen" },
    ) {
        ScreenHeader(screen.label ?: "Settings")
        if (screen.fields.isEmpty()) {
            Text(text = "No settings", style = MaterialTheme.typography.bodyMedium)
        } else {
            screen.fields.forEach { field ->
                Text(
                    text = field.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 8.dp),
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

@Composable
private fun MiniAppWebPlaceholderScreen(screen: MiniAppScreen) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
            .semantics { contentDescription = "Web screen" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = screen.label ?: "Web",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Web content is not available for this mini-app",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
