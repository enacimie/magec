package com.magec.runtime.plugins.sensors

import android.Manifest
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

/**
 * Monitor de sensores en vivo con inicio/parada y gestión del permiso del
 * podómetro. Las lecturas se actualizan en tiempo real con suavizado.
 */
@Composable
fun SensorsLiveScreen(navController: NavController, hub: SensorHub) {
    val snapshot by hub.snapshot.collectAsState()
    val running by hub.running.collectAsState()
    var warnings by remember { mutableStateOf<List<String>>(emptyList()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        warnings = if (granted) {
            warnings.filterNot { it.startsWith("Podómetro") || it.startsWith("Permiso") } +
                "Permiso del podómetro concedido: pulsa Iniciar de nuevo para incluirlo"
        } else {
            warnings.filterNot { it.startsWith("Permiso") } + "Permiso del podómetro denegado"
        }
    }

    // Al salir de la pantalla los listeners se sueltan: dejarlos registrados
    // drena batería a tasa `game` de forma indefinida.
    DisposableEffect(Unit) {
        onDispose { hub.stop() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .semantics { contentDescription = "Monitor de sensores" },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Sensores",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { warnings = hub.start() },
                enabled = !running,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Iniciar sensores" },
            ) {
                Text("Iniciar")
            }
            OutlinedButton(
                onClick = { hub.stop() },
                enabled = running,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Detener sensores" },
            ) {
                Text("Detener")
            }
        }

        if (hub.stepsPermissionNeeded) {
            OutlinedButton(
                onClick = { permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Permitir acceso al podómetro" },
            ) {
                Text("Permitir podómetro")
            }
        }

        for (warning in warnings) {
            Text(
                text = warning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        SensorRow("Acelerómetro (m/s²)", SensorFormat.axis(snapshot.accelerometer))
        SensorRow("Giroscopio (rad/s)", SensorFormat.axis(snapshot.gyroscope))
        SensorRow("Campo magnético (µT)", SensorFormat.axis(snapshot.magneticField))
        SensorRow(
            "Orientación (azimut / inclinación / balanceo)",
            SensorFormat.axis(snapshot.orientation, decimals = 1),
        )
        SensorRow("Luz (lx)", SensorFormat.single(snapshot.light, decimals = 0))
        SensorRow("Proximidad (cm)", SensorFormat.single(snapshot.proximity, decimals = 1))
        SensorRow("Presión (hPa)", SensorFormat.single(snapshot.pressure, decimals = 1))
        SensorRow("Humedad (%HR)", SensorFormat.single(snapshot.humidity, decimals = 0))
        SensorRow("Temperatura (°C)", SensorFormat.single(snapshot.temperature, decimals = 1))
        SensorRow("Pasos", SensorFormat.steps(snapshot.steps))
    }
}

@Composable
private fun SensorRow(label: String, value: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
