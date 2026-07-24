package com.simploid.codegen.app

import com.simploid.codegen.core.BaseGenerator
import com.simploid.dsl.model.AppSpec
import java.nio.file.Files
import java.nio.file.Path

class ResourceGenerator : BaseGenerator() {

    override fun generate(spec: AppSpec, outputDir: Path): List<Path> {
        val generated = mutableListOf<Path>()
        generated.add(generateStrings(spec, outputDir))
        generated.add(generateColors(spec, outputDir))
        generated.add(generateThemes(spec, outputDir))
        return generated
    }

    private fun generateStrings(spec: AppSpec, outputDir: Path): Path {
        val resDir = outputDir.resolve("app/src/main/res/values")
        Files.createDirectories(resDir)

        val content = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<resources>")
            appendLine("    <string name=\"app_name\">${escapeXml(spec.app.name)}</string>")

            for ((entityName, entity) in spec.entities) {
                val label = entity.label ?: entityName
                val plural = entity.pluralLabel ?: "${label}s"
                appendLine("    <string name=\"entity_${entityName}_label\">${escapeXml(label)}</string>")
                appendLine("    <string name=\"entity_${entityName}_plural_label\">${escapeXml(plural)}</string>")

                for ((fieldName, field) in entity.fields) {
                    val fieldLabel = field.label ?: fieldName.replaceFirstChar { it.uppercase() }
                    appendLine("    <string name=\"entity_${entityName}_field_${fieldName}_label\">${escapeXml(fieldLabel)}</string>")
                }
            }

            for ((screenName, screen) in spec.screens) {
                val label = screen.label ?: screenName
                if (!label.contains("?") && !label.contains("item.")) {
                    appendLine("    <string name=\"screen_${screenName}_label\">${escapeXml(label)}</string>")
                }
                screen.empty?.let { empty ->
                    appendLine("    <string name=\"screen_${screenName}_empty_title\">${escapeXml(empty.title)}</string>")
                    empty.message?.let { msg ->
                        appendLine("    <string name=\"screen_${screenName}_empty_message\">${escapeXml(msg)}</string>")
                    }
                }
            }

            for ((settingName, setting) in spec.settings) {
                val label = setting.label ?: settingName
                appendLine("    <string name=\"setting_${settingName}_label\">${escapeXml(label)}</string>")
            }

            appendLine("</resources>")
        }

        val path = resDir.resolve("strings.xml")
        Files.writeString(path, content)
        return path
    }

    private fun generateColors(spec: AppSpec, outputDir: Path): Path {
        val resDir = outputDir.resolve("app/src/main/res/values")
        Files.createDirectories(resDir)

        val primary = spec.theme?.primary ?: "#2563EB"
        val secondary = spec.theme?.secondary ?: "#7C3AED"
        val surface = spec.theme?.surface ?: "#FFFFFF"

        val content = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<resources>")
            appendLine("    <color name=\"primary\">$primary</color>")
            appendLine("    <color name=\"secondary\">$secondary</color>")
            appendLine("    <color name=\"surface\">$surface</color>")
            appendLine("    <color name=\"white\">#FFFFFF</color>")
            appendLine("    <color name=\"black\">#000000</color>")
            appendLine("</resources>")
        }

        val path = resDir.resolve("colors.xml")
        Files.writeString(path, content)
        return path
    }

    private fun generateThemes(spec: AppSpec, outputDir: Path): Path {
        val resDir = outputDir.resolve("app/src/main/res/values")
        Files.createDirectories(resDir)

        val content = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<resources>")
            appendLine("    <style name=\"Theme.Simploid\" parent=\"android:Theme.Material.Light.NoActionBar\">")
            appendLine("        <item name=\"android:statusBarColor\">@color/primary</item>")
            appendLine("    </style>")
            appendLine("</resources>")
        }

        val path = resDir.resolve("themes.xml")
        Files.writeString(path, content)
        return path
    }

    private fun escapeXml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}