package com.magec.dsl.schema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SpecVersion
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.yaml.snakeyaml.Yaml
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * Every example app must validate against the published schema: the Studio's
 * ajv and the server's jsonschema both consume it, so a spec that builds but
 * fails here would be un-authorable (or worse, silently wrong) in the Studio.
 *
 * This also exercises the `json-schema-validator` dependency the module ships.
 */
class ExamplesSchemaTest {

    private val schemaText: String =
        javaClass.getResourceAsStream("/schemas/appspec-v1.json")!!
            .bufferedReader().use { it.readText() }

    private val mapper = ObjectMapper()

    private val schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
        .getSchema(mapper.readTree(schemaText))

    @Test
    fun `every example app yaml validates against the schema`() {
        val examplesDir = repoRoot().resolve("examples")
        val apps = File(examplesDir.toUri()).listFiles()
            ?.filter { File(it, "app.yaml").isFile }
            ?.sortedBy { it.name }
            .orEmpty()
        assertTrue(apps.isNotEmpty(), "no example apps found under $examplesDir")

        for (dir in apps) {
            val text = File(dir, "app.yaml").readText()
            val spec = Yaml().load<Any>(text)
            val node: JsonNode = mapper.valueToTree(spec)
            val errors = schema.validate(node)
            assertTrue(
                errors.isEmpty(),
                "${dir.name}/app.yaml does not validate: " +
                    errors.take(3).joinToString("; ") { it.message },
            )
        }
    }

    private fun repoRoot(): Path {
        var dir: Path? = Path.of("").toAbsolutePath()
        while (dir != null) {
            if (Files.exists(dir.resolve("settings.gradle.kts"))) return dir
            dir = dir.parent
        }
        throw IllegalStateException("settings.gradle.kts not found from ${Path.of("").toAbsolutePath()}")
    }
}
