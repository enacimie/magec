package com.magec.runtime.miniapp

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Row of a mini-app list screen.
 */
data class MiniAppRow(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val trailing: String? = null,
    val image: String? = null,
)

/**
 * Mini-app screen logic (no Compose).
 *
 * The Compose host ([MiniAppScreenHost]) is a thin layer over this
 * controller: all data resolution is testable here.
 */
class MiniAppScreenController(
    private val interpreter: MiniAppInterpreter,
    private val dataStore: MiniAppDataStore,
) {

    /** Loads the definition of a screen. */
    fun loadScreen(miniAppId: String, screenId: String): MiniAppScreen =
        interpreter.load(miniAppId, screenId)

    /**
     * Rows of a list screen, resolved from the records.
     *
     * Uses `screen.items` to know which fields to show; the records
     * without configured fields they stay as empty strings.
     *
     * P8: `search` (case-insensitive contains over the fields
     * declared), `sort` ("field [asc|desc]", nulls last) and `items.image`
     * really apply: when a mini-app declares them, they are not decorative.
     */
    fun listRows(miniAppId: String, screen: MiniAppScreen, query: String? = null): List<MiniAppRow> {
        val entity = screen.entity ?: return emptyList()
        val items = screen.items
        var records = dataStore.list(miniAppId, entity)

        // Search over the fields declared in `screen.search` (not only what
        // is shown): it matches the raw record text.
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

    /** Persistent settings of the mini-app (reserved entity `_settings`). */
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

    /** Records of the screen's entity (for detail/form). */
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
     * Fields of a detail/form screen resolved into ready-to-render
     * (name, value) pairs. Embedded components do not
     * have no record value: they render separately, in order.
     */
    fun fieldValues(screen: MiniAppScreen, record: JsonObject?): List<Pair<String, String>> =
        screen.fieldNames.map { field ->
            field to (record?.stringField(field) ?: "")
        }

    /**
     * Saves a form.
     *
     * @param values per-field values (all text: the runtime model of
     *   screen declares no types yet; records store strings).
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

    /** Deletes a record from a screen. */
    fun deleteRecord(
        miniAppId: String,
        screen: MiniAppScreen,
        recordId: String,
    ): Boolean {
        val entity = screen.entity ?: return false
        return dataStore.delete(miniAppId, entity, recordId)
    }

    /** Number of records of a screen's entity. */
    fun recordCount(miniAppId: String, screen: MiniAppScreen): Int {
        val entity = screen.entity ?: return 0
        return dataStore.count(miniAppId, entity)
    }

    private fun JsonObject.stringField(field: String): String =
        // as? (not jsonPrimitive): a non-primitive value (array/object) in an
        // a corrupt record must degrade to "", not crash the screen.
        (this[field] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: ""
}
