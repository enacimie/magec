package com.magec.runtime.miniapp

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Fila de una pantalla de lista de mini-app.
 */
data class MiniAppRow(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val trailing: String? = null,
    val image: String? = null,
)

/**
 * Lógica de pantallas de mini-apps (sin Compose).
 *
 * El host Compose ([MiniAppScreenHost]) es una capa fina sobre este
 * controlador: toda la resolución de datos es testeable aquí.
 */
class MiniAppScreenController(
    private val interpreter: MiniAppInterpreter,
    private val dataStore: MiniAppDataStore,
) {

    /** Carga la definición de una pantalla. */
    fun loadScreen(miniAppId: String, screenId: String): MiniAppScreen =
        interpreter.load(miniAppId, screenId)

    /**
     * Filas de una pantalla de lista, resueltas desde los registros.
     *
     * Usa `screen.items` para saber qué campos mostrar; los registros
     * sin los campos configurados quedan con cadena vacía.
     *
     * P8: `search` (contains ignorando mayúsculas sobre los campos
     * declarados), `sort` ("campo [asc|desc]", nulls último) e `items.image`
     * se aplican de verdad: si una mini-app los declara, no son decorativos.
     */
    fun listRows(miniAppId: String, screen: MiniAppScreen, query: String? = null): List<MiniAppRow> {
        val entity = screen.entity ?: return emptyList()
        val items = screen.items
        var records = dataStore.list(miniAppId, entity)

        // Búsqueda sobre los campos declarados en `screen.search` (no solo lo
        // que se muestra): coincide con el texto crudo del registro.
        val trimmed = query?.trim().orEmpty()
        if (trimmed.isNotEmpty() && screen.search.isNotEmpty()) {
            records = records.filter { record ->
                screen.search.any { field ->
                    record.stringField(field).contains(trimmed, ignoreCase = true)
                }
            }
        }

        val rows = records.map { record ->
            val id = record.stringField("id")
            MiniAppRow(
                id = id,
                title = record.stringField(items?.title ?: "title"),
                subtitle = items?.subtitle?.let { record.stringField(it) },
                trailing = items?.trailing?.let { record.stringField(it) },
                image = items?.image?.let { record.stringField(it) }?.takeIf { it.isNotBlank() },
            )
        }

        return when {
            screen.sort.isNullOrBlank() -> rows
            else -> applySort(rows, screen.sort!!)
        }
    }

    /** Ajustes persistentes de la mini-app (entidad reservada `_settings`). */
    fun settingsValues(miniAppId: String): Map<String, String> {
        val record = dataStore.list(miniAppId, SETTINGS_ENTITY).firstOrNull {
            (it["id"] as? JsonPrimitive)?.content == SETTINGS_ID
        } ?: return emptyMap()
        return record.entries
            .filter { (key, _) -> key != "id" }
            .mapNotNull { (key, value) -> (value as? JsonPrimitive)?.content?.let { key to it } }
            .toMap()
    }

    fun saveSettings(miniAppId: String, values: Map<String, String>): JsonObject {
        val record = buildJsonObject {
            put("id", JsonPrimitive(SETTINGS_ID))
            values.forEach { (key, value) -> put(key, JsonPrimitive(value)) }
        }
        return dataStore.save(miniAppId, SETTINGS_ENTITY, record)
    }

    private fun applySort(rows: List<MiniAppRow>, spec: String): List<MiniAppRow> {
        val parts = spec.trim().split(Regex("\\s+"))
        val field = parts[0]
        val desc = parts.getOrNull(1)?.equals("desc", ignoreCase = true) == true
        val selector: (MiniAppRow) -> String? = { row ->
            when (field) {
                "title" -> row.title
                "subtitle" -> row.subtitle
                "trailing" -> row.trailing
                "id" -> row.id
                else -> null
            }
        }
        val extracted: (MiniAppRow) -> String = { row -> selector(row) ?: "" }
        return if (desc) rows.sortedByDescending(extracted) else rows.sortedBy(extracted)
    }

    private companion object {
        const val SETTINGS_ENTITY = "_settings"
        const val SETTINGS_ID = "settings"
    }

    /** Registros de la entidad de la pantalla (para detail/form). */
    fun records(miniAppId: String, screen: MiniAppScreen): List<JsonObject> {
        val entity = screen.entity ?: return emptyList()
        return dataStore.list(miniAppId, entity)
    }

    /** Registro concreto (o null si no existe). */
    fun record(miniAppId: String, screen: MiniAppScreen, recordId: String?): JsonObject? {
        if (recordId == null) return null
        val entity = screen.entity ?: return null
        return dataStore.get(miniAppId, entity, recordId)
    }

    /**
     * Campos de una pantalla de detalle/form resueltos a pares
     * (nombre, valor) listos para renderizar. Los componentes embebidos no
     * tienen valor de registro: se renderizan aparte, en orden.
     */
    fun fieldValues(screen: MiniAppScreen, record: JsonObject?): List<Pair<String, String>> =
        screen.fieldNames.map { field ->
            field to (record?.stringField(field) ?: "")
        }

    /**
     * Guarda un formulario.
     *
     * @param values valores por campo (todos texto: el modelo runtime de
     *   pantalla no declara tipos aún; los registros guardan strings).
     * @param recordId si existe, actualiza ese registro; si no, crea uno.
     */
    fun saveRecord(
        miniAppId: String,
        screen: MiniAppScreen,
        values: Map<String, String>,
        recordId: String? = null,
    ): JsonObject {
        val entity = screen.entity
            ?: throw MiniAppException("Screen '${screen.label ?: screen.type}' has no entity to save into")

        val record = buildJsonObject {
            if (recordId != null) put("id", JsonPrimitive(recordId))
            values.forEach { (k, v) -> put(k, JsonPrimitive(v)) }
        }
        return dataStore.save(miniAppId, entity, record)
    }

    /** Elimina un registro desde una pantalla. */
    fun deleteRecord(
        miniAppId: String,
        screen: MiniAppScreen,
        recordId: String,
    ): Boolean {
        val entity = screen.entity ?: return false
        return dataStore.delete(miniAppId, entity, recordId)
    }

    /** Número de registros de la entidad de una pantalla. */
    fun recordCount(miniAppId: String, screen: MiniAppScreen): Int {
        val entity = screen.entity ?: return 0
        return dataStore.count(miniAppId, entity)
    }

    private fun JsonObject.stringField(field: String): String =
        // as? (no jsonPrimitive): un valor no primitivo (array/objeto) en un
        // registro corrupto debe degradar a "", no tumbar la pantalla.
        (this[field] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: ""
}
