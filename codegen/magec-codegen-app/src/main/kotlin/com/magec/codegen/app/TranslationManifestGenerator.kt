package com.magec.codegen.app

import com.magec.codegen.core.BaseGenerator
import com.magec.codegen.core.CodegenUtils
import com.magec.dsl.model.ActionType
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.ScreenType
import com.magec.dsl.model.SettingType
import com.magec.dsl.model.WidgetType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import java.nio.file.Files
import java.nio.file.Path

class TranslationManifestGenerator : BaseGenerator() {

    override fun generate(spec: AppSpec, outputDir: Path): List<Path> {
        val manifestDir = outputDir.resolve("app/src/main/assets/translations")
        Files.createDirectories(manifestDir)

        val manifest = buildManifest(spec)
        val path = manifestDir.resolve("manifest.json")
        Files.writeString(path, manifest.toString())
        return listOf(path)
    }

    private fun buildManifest(spec: AppSpec): JsonObject {
        return buildJsonObject {
            put("version", JsonPrimitive("1.0.0"))
            put("schema", JsonPrimitive("magec-tmf"))
            put("sourceLocale", JsonPrimitive("en"))
            put("app", buildJsonObject {
                put("name", JsonPrimitive(spec.app.name))
                put("id", JsonPrimitive(spec.app.id))
            })
            put("metadata", buildJsonObject {
                put("provenance", JsonPrimitive("source"))
                put("generator", JsonPrimitive("magec-codegen"))
                put("cldrCategories", buildJsonArray {
                    add(JsonPrimitive("zero"))
                    add(JsonPrimitive("one"))
                    add(JsonPrimitive("two"))
                    add(JsonPrimitive("few"))
                    add(JsonPrimitive("many"))
                    add(JsonPrimitive("other"))
                })
            })
            put("translations", buildTranslations(spec))
        }
    }

    private fun buildTranslations(spec: AppSpec): JsonObject {
        return buildJsonObject {
            put("app_name", entry(spec.app.name, "app", "neutral", "general"))
            spec.app.description?.let {
                put("app_description", entry(it, "app", "neutral", "general"))
            }

            putCommonStrings()

            putA11yStrings()

            for ((entityName, entity) in spec.entities) {
                val label = entity.label ?: entityName
                val plural = entity.pluralLabel ?: "${label}s"
                put("entity_${CodegenUtils.snakeCase(entityName)}_label", entry(label, "entity", "neutral", "general"))
                put("entity_${CodegenUtils.snakeCase(entityName)}_plural", entry(plural, "entity", "neutral", "general"))
                put("entity_${CodegenUtils.snakeCase(entityName)}_count", pluralEntry(label, plural, "entity"))

                for ((fieldName, field) in entity.fields) {
                    val fieldLabel = field.label ?: humanize(fieldName)
                    put("entity_${CodegenUtils.snakeCase(entityName)}_field_${CodegenUtils.snakeCase(fieldName)}_label", entry(fieldLabel, "entity-field", "neutral", "general"))
                    if (field.type == FieldType.ENUM && field.values != null) {
                        for (value in field.values) {
                            put("entity_${CodegenUtils.snakeCase(entityName)}_field_${CodegenUtils.snakeCase(fieldName)}_${CodegenUtils.snakeCase(value)}", entry(humanize(value), "entity-field-value", "neutral", "general"))
                        }
                    }
                }
            }

            for ((screenName, screen) in spec.screens) {
                val label = screen.label ?: screenName
                if (!label.contains("?") && !label.contains("item.")) {
                    put("screen_${CodegenUtils.snakeCase(screenName)}_title", entry(label, "screen-title", "neutral", "general"))
                }

                screen.empty?.let { empty ->
                    put("screen_${CodegenUtils.snakeCase(screenName)}_empty_title", entry(empty.title, "screen-empty", "neutral", "general"))
                    empty.message?.let { msg ->
                        put("screen_${CodegenUtils.snakeCase(screenName)}_empty_message", entry(msg, "screen-empty", "neutral", "general"))
                    }
                }

                for (action in screen.actions + resolveActions(screen.onSave) + resolveActions(screen.onDelete)) {
                    val actionLabel = action.label ?: when (action.type) {
                        ActionType.NAVIGATE -> "Open"
                        ActionType.SAVE -> "Save"
                        ActionType.DELETE -> "Delete"
                        ActionType.BACK -> "Back"
                        else -> "Action"
                    }
                    val actionKey = "screen_${CodegenUtils.snakeCase(screenName)}_action_${CodegenUtils.snakeCase(actionLabel)}"
                    put(actionKey, entry(actionLabel, "ui-action", "imperative", "general"))
                    action.confirm?.let { confirm ->
                        put("${actionKey}_confirm", entry(confirm, "ui-action-confirm", "neutral", "general"))
                    }
                }

                for (widget in screen.widgets) {
                    val widgetLabel = widget.label ?: when (widget.type) {
                        WidgetType.STAT -> "Statistic"
                        WidgetType.CHART -> "Chart"
                        WidgetType.LIST -> "List"
                    }
                    put("screen_${CodegenUtils.snakeCase(screenName)}_widget_${CodegenUtils.snakeCase(widgetLabel)}", entry(widgetLabel, "widget-label", "neutral", "general"))
                }

                for (section in screen.sections) {
                    put("screen_${CodegenUtils.snakeCase(screenName)}_section_${CodegenUtils.snakeCase(section.title)}", entry(section.title, "section-title", "neutral", "general"))
                }
            }

            for ((settingName, setting) in spec.settings) {
                val label = setting.label ?: humanize(settingName)
                put("setting_${CodegenUtils.snakeCase(settingName)}_label", entry(label, "setting", "neutral", "general"))
                if (setting.type == SettingType.ENUM && setting.values != null) {
                    for (value in setting.values) {
                        put("setting_${CodegenUtils.snakeCase(settingName)}_${CodegenUtils.snakeCase(value)}", entry(humanize(value), "setting-value", "neutral", "general"))
                    }
                }
            }

            spec.navigation?.let { nav ->
                for (tab in nav.tabs) {
                    put("nav_tab_${CodegenUtils.snakeCase(tab.label)}", entry(tab.label, "navigation", "neutral", "general"))
                    put("a11y_nav_tab_${CodegenUtils.snakeCase(tab.label)}", entry("${tab.label} tab", "a11y", "neutral", "general"))
                }
            }
        }
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.putCommonStrings() {
        put("common_save", entry("Save", "ui-action", "imperative", "general"))
        put("common_delete", entry("Delete", "ui-action", "imperative", "general"))
        put("common_cancel", entry("Cancel", "ui-action", "imperative", "general"))
        put("common_ok", entry("OK", "ui-action", "imperative", "general"))
        put("common_clear", entry("Clear", "ui-action", "imperative", "general"))
        put("common_confirm", entry("Confirm", "ui-action", "imperative", "general"))
        put("common_back", entry("Back", "ui-action", "imperative", "general"))
        put("common_next", entry("Next", "ui-action", "imperative", "general"))
        put("common_finish", entry("Finish", "ui-action", "imperative", "general"))
        put("common_search", entry("Search", "ui-action", "imperative", "general"))
        put("common_add", entry("Add", "ui-action", "imperative", "general"))
        put("common_edit", entry("Edit", "ui-action", "imperative", "general"))
        put("common_close", entry("Close", "ui-action", "imperative", "general"))
        put("common_retry", entry("Retry", "ui-action", "imperative", "general"))
        put("common_loading", entry("Loading…", "status", "neutral", "general"))
        put("common_error", entry("Something went wrong", "status", "neutral", "general"))
        put("common_yes", entry("Yes", "ui-action", "neutral", "general"))
        put("common_no", entry("No", "ui-action", "neutral", "general"))
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.putA11yStrings() {
        put("a11y_navigate_back", entry("Navigate back", "a11y", "neutral", "general"))
        put("a11y_add_item", entry("Add new item", "a11y", "imperative", "general"))
        put("a11y_search_field", entry("Search", "a11y", "neutral", "general"))
        put("a11y_loading", entry("Content is loading", "a11y", "neutral", "general"))
        put("a11y_no_options", entry("No options available", "a11y", "neutral", "general"))
        put("a11y_error_occurred", entry("An error occurred", "a11y", "neutral", "general"))
        put("a11y_empty_list", entry("No items available", "a11y", "neutral", "general"))
        put("a11y_list_item", entry("List item", "a11y", "neutral", "general"))
        put("a11y_form_field", entry("Form field: %1\$s", "a11y", "neutral", "general"))
        put("a11y_switch_on", entry("%1\$s, on", "a11y", "neutral", "general"))
        put("a11y_switch_off", entry("%1\$s, off", "a11y", "neutral", "general"))
        put("a11y_dropdown", entry("%1\$s, dropdown", "a11y", "neutral", "general"))
        put("a11y_dropdown_multi", entry("%1\$s, multiple choice dropdown", "a11y", "neutral", "general"))
        put("a11y_show_password", entry("Show password", "a11y", "neutral", "general"))
        put("a11y_hide_password", entry("Hide password", "a11y", "neutral", "general"))
        put("a11y_password_hidden", entry("Value set (hidden)", "a11y", "neutral", "general"))
        put("action_open_file", entry("Open file", "ui-action", "imperative", "general"))
        put("hint_date_iso", entry("YYYY-MM-DD", "ui-hint", "neutral", "general"))
        put("error_event_unavailable", entry("Event '%1\$s' is not available", "error", "neutral", "general"))
        put("error_component_unavailable", entry("Component '%1\$s' is not available", "error", "neutral", "general"))
        put("error_component_needs_field", entry("Component '%1\$s' needs a 'field' prop", "error", "neutral", "general"))
        put("a11y_pick_date", entry("Select date", "a11y", "imperative", "general"))
        put("a11y_pick_time", entry("Select time", "a11y", "imperative", "general"))
        put("a11y_media_import_failed", entry("Could not import the file: %1\$s", "a11y", "neutral", "general"))
        put("a11y_location_hint", entry("latitude, longitude", "a11y", "neutral", "easy-read"))
        put("a11y_location_unavailable", entry("Could not get the location: %1\$s", "a11y", "neutral", "general"))
        put("a11y_location_denied", entry("Location permission denied", "a11y", "neutral", "general"))
        put("common_use_current_location", entry("Use current location", "ui-action", "imperative", "general"))
        put("common_pick_image", entry("Select image", "ui-action", "imperative", "general"))
        put("common_change_image", entry("Change image", "ui-action", "imperative", "general"))
        put("common_pick_file", entry("Select file", "ui-action", "imperative", "general"))
        put("common_change_file", entry("Change file", "ui-action", "imperative", "general"))
        put("common_remove", entry("Remove", "ui-action", "imperative", "general"))
        put("common_filter_from", entry("From", "ui-label", "neutral", "easy-read"))
        put("common_filter_to", entry("To", "ui-label", "neutral", "easy-read"))
        put("common_chart_line", entry("Line chart", "ui-label", "neutral", "general"))
        put("common_chart_pie", entry("Pie chart", "ui-label", "neutral", "general"))
        put("a11y_progress", entry("Step %1\$d of %2\$d", "a11y", "neutral", "general"))
        put("a11y_stat_value", entry("%1\$s: %2\$s", "a11y", "neutral", "general"))
        put("a11y_image", entry("Image: %1\$s", "a11y", "neutral", "general"))
        put("a11y_delete_confirm", entry("Confirm deletion of %1\$s", "a11y", "neutral", "general"))
        put("a11y_results_count", entry("%1\$d results", "a11y", "neutral", "general"))
        put("a11y_item_saved", entry("Item saved successfully", "a11y", "neutral", "general"))
        put("a11y_item_deleted", entry("Item deleted", "a11y", "neutral", "general"))
        put("a11y_saving", entry("Saving…", "a11y", "neutral", "general"))
    }

    private fun entry(value: String, context: String, tone: String, audience: String): JsonObject {
        return buildJsonObject {
            put("value", JsonPrimitive(value))
            put("context", JsonPrimitive(context))
            put("tone", JsonPrimitive(tone))
            put("audience", JsonPrimitive(audience))
            put("provenance", JsonPrimitive("source"))
        }
    }

    private fun pluralEntry(singular: String, plural: String, context: String): JsonObject {
        return buildJsonObject {
            put("plural", JsonPrimitive(true))
            put("context", JsonPrimitive(context))
            put("tone", JsonPrimitive("neutral"))
            put("audience", JsonPrimitive("general"))
            put("provenance", JsonPrimitive("source"))
            put("variants", buildJsonObject {
                put("zero", JsonPrimitive("No ${plural.lowercase()}"))
                put("one", JsonPrimitive("%1\$d $singular"))
                put("two", JsonPrimitive("%1\$d $plural"))
                put("few", JsonPrimitive("%1\$d $plural"))
                put("many", JsonPrimitive("%1\$d $plural"))
                put("other", JsonPrimitive("%1\$d $plural"))
            })
        }
    }

    private fun resolveActions(actions: List<com.magec.dsl.model.Action>?): List<com.magec.dsl.model.Action> {
        return actions ?: emptyList()
    }


    private fun humanize(text: String): String {
        return text
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replace(Regex("[_\\-]+"), " ")
            .replaceFirstChar { it.uppercase() }
    }
}
