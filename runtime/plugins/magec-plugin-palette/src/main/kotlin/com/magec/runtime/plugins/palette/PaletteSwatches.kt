package com.magec.runtime.plugins.palette

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.magec.runtime.plugin.PluginComponent

/**
 * Selector de color embebible (`palette/swatches`, F4).
 *
 * Props:
 * - `field` (obligatoria en pantallas: validación bloqueante): campo del
 *   formulario donde se escribe el color elegido.
 * - `colors`: lista `#RRGGBB` separada por comas (defecto: paleta Material).
 * - `columns`: columnas de la cuadrícula 1–6 (defecto 4).
 * - `selected`: color inicial; el anfitrión lo sobrescribe con el valor vivo
 *   del campo para no desincronizarse al editar un registro existente.
 *
 * Emite `onEvent("select", "#RRGGBB")` al tocar un color. Si `colors` se
 * declara pero no contiene ningún color válido, muestra el error en vez de
 * una cuadrícula vacía.
 */
class PaletteSwatches : PluginComponent {
    override val id = "palette/swatches"
    override val propKeys = listOf("field", "colors", "columns", "selected")

    @Composable
    override fun render(props: Map<String, String>, onEvent: (event: String, value: String) -> Unit) {
        val rawColors = props["colors"]
        val colors = remember(rawColors) {
            if (rawColors == null) PaletteColors.DEFAULTS
            else PaletteColors.parse(rawColors)
        }

        if (rawColors != null && colors.isEmpty()) {
            val invalid = PaletteColors.invalid(rawColors)
            Text(
                text = "Sin colores válidos en 'colors' (${invalid.joinToString(", ")}). Usa #RRGGBB separados por comas.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            return
        }

        val columns = remember(props["columns"]) { PaletteColors.columns(props["columns"]) }
        val initial = PaletteColors.normalize(props["selected"])
        var current by remember(props["selected"]) { mutableStateOf(initial) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Selector de color" },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            colors.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { hex ->
                        val selected = current == hex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(PaletteColors.toColor(hex))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable {
                                    current = hex
                                    onEvent("select", hex)
                                }
                                .heightIn(min = 48.dp)
                                .semantics {
                                    contentDescription = "Color $hex" +
                                        if (selected) ", seleccionado" else ""
                                },
                        )
                    }
                }
            }
        }
    }
}
