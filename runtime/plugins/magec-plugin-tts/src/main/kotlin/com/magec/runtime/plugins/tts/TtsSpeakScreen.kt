package com.magec.runtime.plugins.tts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.magec.runtime.ui.MagecOutlinedTextField

/**
 * Pantalla de prueba del motor de voz: texto, idioma y controles.
 */
@Composable
fun TtsSpeakScreen(
    navController: NavController,
    engine: TtsEngine,
    defaultLanguage: String,
    defaultRate: Float,
    defaultPitch: Float,
) {
    val status by engine.status.collectAsState()
    var text by remember { mutableStateOf("") }
    var language by remember { mutableStateOf(defaultLanguage) }
    var rate by remember { mutableStateOf(defaultRate.toString()) }
    var pitch by remember { mutableStateOf(defaultPitch.toString()) }
    // P5: el mensaje de error de speak() era descartado por la pantalla; ahora
    // se anuncia (se limpia al intentarlo de nuevo con éxito).
    var speakError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Síntesis de voz" },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Síntesis de voz",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )

        MagecOutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Texto a pronunciar") },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MagecOutlinedTextField(
                value = language,
                onValueChange = { language = it },
                modifier = Modifier.weight(1f),
                label = { Text("Idioma (es-ES)") },
                singleLine = true,
            )
            MagecOutlinedTextField(
                value = rate,
                onValueChange = { rate = it },
                modifier = Modifier.weight(1f),
                label = { Text("Velocidad") },
                singleLine = true,
            )
            MagecOutlinedTextField(
                value = pitch,
                onValueChange = { pitch = it },
                modifier = Modifier.weight(1f),
                label = { Text("Tono") },
                singleLine = true,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    // El error del motor (idioma no soportado, sin servicio)
                    // se muestra en pantalla: antes se descartaba en silencio.
                    speakError = engine.speak(text, TtsSettings.voice(language, rate, pitch))
                },
                enabled = text.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Pronunciar texto" },
            ) {
                Text("Pronunciar")
            }
            OutlinedButton(
                onClick = { engine.stop() },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Detener voz" },
            ) {
                Text("Detener")
            }
        }

        val statusText = speakError ?: when (val s = status) {
            is TtsStatus.Initializing -> "Inicializando motor de voz…"
            is TtsStatus.Idle -> "Listo"
            is TtsStatus.Speaking -> "Pronunciando: «${s.text}»"
            is TtsStatus.Error -> s.message
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "Estado: $statusText"
            },
        )
    }
}
