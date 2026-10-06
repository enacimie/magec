package com.magec.runtime.miniapp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.UUID

/**
 * Almacén de datos de una mini-app.
 *
 * Cada entidad vive en `data/<entity>.json` como un array de objetos
 * JSON. Los registros son genéricos (mapas JSON): el modelo de datos
 * lo define la propia mini-app en su `entities.yaml`, no el runtime.
 *
 * Todas las operaciones son seguras ante ficheros corruptos: un archivo
 * inválido se trata como lista vacía y se reescribe en el siguiente
 * `save`. Nunca lanza en lectura.
 */
class MiniAppDataStore(
    private val installRoot: File,
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    /** Lista todos los registros de una entidad. */
    fun list(miniAppId: String, entity: String): List<JsonObject> {
        val file = dataFile(miniAppId, entity)
        if (!file.exists()) return emptyList()
        return try {
            json.parseToJsonElement(file.readText()).jsonArray
                .mapNotNull { it as? JsonObject }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Obtiene un registro por id (campo `id`). */
    fun get(miniAppId: String, entity: String, id: String): JsonObject? =
        list(miniAppId, entity).find { (it["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content == id }

    /**
     * Guarda (crea o actualiza) un registro.
     *
     * Si el registro no trae `id`, se genera un UUID y se devuelve el
     * registro completo creado/actualizado.
     */
    fun save(miniAppId: String, entity: String, record: JsonObject): JsonObject {
        val withId = if (record["id"] != null) {
            record
        } else {
            buildJsonObject {
                record.forEach { (k, v) -> put(k, v) }
                put("id", kotlinx.serialization.json.JsonPrimitive(UUID.randomUUID().toString()))
            }
        }
        val id = (withId["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content
            ?: throw IllegalArgumentException("Record id must be a JSON string")

        val records = list(miniAppId, entity).toMutableList()
        val index = records.indexOfFirst { (it["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content == id }
        if (index >= 0) records[index] = withId else records.add(withId)

        writeAll(miniAppId, entity, records)
        return withId
    }

    /** Elimina un registro por id. Devuelve `true` si existía. */
    fun delete(miniAppId: String, entity: String, id: String): Boolean {
        val records = list(miniAppId, entity).toMutableList()
        val removed = records.removeAll { (it["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content == id }
        if (removed) writeAll(miniAppId, entity, records)
        return removed
    }

    /** Cuenta los registros de una entidad. */
    fun count(miniAppId: String, entity: String): Int = list(miniAppId, entity).size

    /** Borra todos los datos de una mini-app (desinstalación). */
    fun clear(miniAppId: String) {
        dataDir(miniAppId).deleteRecursively()
    }

    private fun writeAll(miniAppId: String, entity: String, records: List<JsonObject>) {
        val file = dataFile(miniAppId, entity)
        file.parentFile?.mkdirs()
        file.writeText(
            json.encodeToString(
                kotlinx.serialization.json.JsonArray.serializer(),
                kotlinx.serialization.json.JsonArray(records.toList())
            )
        )
    }

    private fun dataFile(miniAppId: String, entity: String): File =
        File(dataDir(miniAppId), "${sanitize(entity)}.json")

    private fun dataDir(miniAppId: String): File =
        File(File(installRoot, sanitize(miniAppId)), "data")

    private fun sanitize(segment: String): String =
        segment.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
}
