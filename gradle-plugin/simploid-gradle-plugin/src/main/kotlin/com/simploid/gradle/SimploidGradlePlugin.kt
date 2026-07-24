package com.simploid.gradle

import com.simploid.codegen.app.AppGenerator
import com.simploid.codegen.app.ResourceGenerator
import com.simploid.codegen.app.RulesGenerator
import com.simploid.codegen.entity.EntityGenerator
import com.simploid.codegen.gradle.GradleGenerator
import com.simploid.codegen.screen.ScreenGenerator
import com.simploid.dsl.parser.AppSpecParser
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.nio.file.Files

class SimploidGradlePlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.tasks.register("simploidCodegen", SimploidCodegenTask::class.java) { task ->
            task.group = "simploid"
            task.description = "Generates Kotlin source code from app.yaml"
        }
    }
}

abstract class SimploidCodegenTask : DefaultTask() {

    @TaskAction
    fun execute() {
        val appYamlFile = File(project.rootDir, "../../app.yaml")
        if (!appYamlFile.exists()) {
            logger.warn("app.yaml not found at ${appYamlFile.absolutePath}. Skipping codegen.")
            return
        }

        val parser = AppSpecParser()
        val result = parser.parseAndValidate(appYamlFile.readText())

        result.fold(
            onSuccess = { (spec, errors) ->
                if (errors.isNotEmpty()) {
                    errors.forEach { error ->
                        logger.error("${error.path}: ${error.message}")
                        error.suggestion?.let { logger.error("  Suggestion: $it") }
                    }
                    throw RuntimeException("Semantic validation failed with ${errors.size} errors")
                }

                val outputDir = project.rootDir.toPath()
                Files.createDirectories(outputDir)
                val javaDir = outputDir.resolve("app/src/main/java")
                Files.createDirectories(javaDir)

                val generated = mutableListOf<java.nio.file.Path>()
                generated.addAll(GradleGenerator().generate(spec, outputDir))
                generated.addAll(EntityGenerator().generate(spec, javaDir))
                generated.addAll(ScreenGenerator().generate(spec, javaDir))
                generated.addAll(AppGenerator().generate(spec, javaDir))
                generated.addAll(RulesGenerator().generate(spec, javaDir))
                generated.addAll(ResourceGenerator().generate(spec, outputDir))

                logger.lifecycle("Simploid codegen: ${generated.size} files generated (${spec.entities.size} entities, ${spec.screens.size} screens)")
            },
            onFailure = { error ->
                throw RuntimeException("Failed to parse app.yaml: ${error.message}", error)
            },
        )
    }
}
