@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.alarms

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch

/**
 * Pantalla del plugin alarms: permisos, formulario de programación y lista de
 * recordatorios pendientes con cancelación.
 */
@Composable
fun AlarmsScreen(navController: NavController, plugin: AlarmsPlugin) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf(plugin.defaultMinutes.toInt().toString()) }
    var pending by remember { mutableStateOf(plugin.pending()) }
    var notificationsAllowed by remember { mutableStateOf(plugin.notificationsAllowed()) }
    var canExact by remember { mutableStateOf(plugin.canScheduleExact()) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsAllowed = plugin.notificationsAllowed()
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Sin permiso de notificaciones no se pueden mostrar los recordatorios"
                )
            }
        }
    }

    val exactSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        canExact = plugin.canScheduleExact()
    }

    LaunchedEffect(Unit) {
        plugin.ensureChannel()
        notificationsAllowed = plugin.notificationsAllowed()
        canExact = plugin.canScheduleExact()
        pending = plugin.pending()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recordatorios") },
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!notificationsAllowed) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Las notificaciones están bloqueadas: los recordatorios no se verán.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            TextButton(
                                onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Conceder permiso de notificaciones" },
                            ) { Text("Permitir notificaciones") }
                        } else {
                            TextButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Abrir ajustes de notificaciones" },
                            ) { Text("Abrir ajustes") }
                        }
                    }
                }
            }

            if (!canExact) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Sin permiso de alarmas exactas, los recordatorios pueden retrasarse " +
                                "unos minutos (el sistema agrupa alarmas para ahorrar batería).",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    runCatching {
                                        exactSettingsLauncher.launch(
                                            Intent(
                                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                Uri.parse("package:${context.packageName}"),
                                            )
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "Permitir alarmas exactas" },
                        ) { Text("Permitir alarmas exactas") }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Título") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Título del recordatorio" },
            )

            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Detalle (opcional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Detalle del recordatorio" },
            )

            OutlinedTextField(
                value = minutes,
                onValueChange = { minutes = it },
                label = { Text("Dentro de (minutos)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Minutos hasta el recordatorio" },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val parsedMinutes = minutes.trim().toDoubleOrNull()
                        when {
                            title.isBlank() -> scope.launch {
                                snackbarHostState.showSnackbar("Pon un título al recordatorio")
                            }

                            parsedMinutes == null || parsedMinutes <= 0 -> scope.launch {
                                snackbarHostState.showSnackbar("Minutos no válidos")
                            }

                            else -> {
                                val now = System.currentTimeMillis()
                                val triggerAt = now + (parsedMinutes * 60_000).toLong()
                                val (record, exact) = plugin.scheduleRecord(title.trim(), body.trim(), triggerAt)
                                pending = plugin.pending()
                                title = ""
                                body = ""
                                val whenText = AlarmSupport.formatWhen(record.triggerAt, System.currentTimeMillis())
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (exact) {
                                            "Programado $whenText (alarma exacta)"
                                        } else {
                                            "Programado $whenText (alarma inexacta: sin permiso exacto)"
                                        }
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Programar recordatorio" },
                ) { Text("Programar") }

                OutlinedButton(
                    onClick = {
                        val shown = plugin.notifyNow("Aviso de prueba", "Las notificaciones funcionan")
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (shown) "Notificación enviada" else "No se pudo notificar (permisos)"
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Enviar notificación de prueba" },
                ) { Text("Probar") }
            }

            Text(
                text = if (pending.isEmpty()) {
                    "No hay recordatorios programados"
                } else {
                    "${pending.size} recordatorio(s) programado(s)"
                },
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "Recordatorios pendientes"
                },
            )

            pending.forEach { record ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(record.title, style = MaterialTheme.typography.bodyLarge)
                            if (record.body.isNotBlank()) {
                                Text(record.body, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                AlarmSupport.formatWhen(record.triggerAt, System.currentTimeMillis()),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        TextButton(
                            onClick = {
                                plugin.cancel(record.id)
                                pending = plugin.pending()
                                scope.launch { snackbarHostState.showSnackbar("Cancelado") }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "Cancelar recordatorio ${record.title}" },
                        ) { Text("Cancelar") }
                    }
                }
            }

            if (pending.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        plugin.cancelAll()
                        pending = plugin.pending()
                        scope.launch { snackbarHostState.showSnackbar("Todos cancelados") }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Cancelar todos los recordatorios" },
                ) { Text("Cancelar todos") }
            }
        }
    }
}
