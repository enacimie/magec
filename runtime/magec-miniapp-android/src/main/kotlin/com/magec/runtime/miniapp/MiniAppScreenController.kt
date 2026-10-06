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
     */
    fun listRows(miniAppId: String, screen: MiniAppScreen): List<MiniAppRow> {
        val entity = screen.entity ?: return emptyList()
        val items = screen.items
        return dataStore.list(miniAppId, entity).map { record ->
            val id = record.stringField("id")
            MiniAppRow(
                id = id,
                title = record.stringField(items?.title ?: "title"),
                subtitle = items?.subtitle?.let { record.stringField(it) },
                trailing = items?.trailing?.let { record.stringField(it) },
            )
        }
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
