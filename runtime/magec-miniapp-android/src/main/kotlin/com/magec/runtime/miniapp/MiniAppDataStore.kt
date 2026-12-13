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
 * Data store of a mini-app.
 *
 * Each entity lives in `data/<entity>.json` as an array of
 * JSON. Records are generic (JSON maps): the data model of the
 * is defined by the mini-app itself in its `entities.yaml`, not by the runtime.
 *
 * All operations are safe against corrupt files: an invalid
 * file is treated as an empty list and rewritten on the next
 * `save`. Reads never throw.
 */
class MiniAppDataStore(
    private val installRoot: File,
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    /** Lists all records of an entity. */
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

    /** Gets a record by id (`id` field). */
    fun get(miniAppId: String, entity: String, id: String): JsonObject? =
        list(miniAppId, entity).find { (it["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content == id }

    /**
     * Saves (creates or updates) a record.
     *
     * When the record has no `id`, a UUID is generated and the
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

    /** Deletes a record by id. Returns `true` if it existed. */
    fun delete(miniAppId: String, entity: String, id: String): Boolean {
        val records = list(miniAppId, entity).toMutableList()
        val removed = records.removeAll { (it["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content == id }
        if (removed) writeAll(miniAppId, entity, records)
        return removed
    }

    /** Counts the records of an entity. */
    fun count(miniAppId: String, entity: String): Int = list(miniAppId, entity).size

    /** Deletes all data of a mini-app (uninstallation). */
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
