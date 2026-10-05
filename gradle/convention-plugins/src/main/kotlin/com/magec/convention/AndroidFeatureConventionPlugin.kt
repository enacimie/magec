package com.magec.convention

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/**
 * Convención para módulos de feature de Magec: plugins de fábrica
 * (`magec-plugin-*`) y runtime de mini-apps (`magec-miniapp-android`).
 *
 * Cada módulo es un artefacto AAR independiente que solo se publica y se
 * consume cuando una app lo declara en `app.yaml`. Esto es lo que permite
 * compilar únicamente los plugins que la app usa.
 *
 * - minSdk 24 (igual que el runtime core) para que el manifest merge no
 *   falle en apps con minSdk bajo.
 * - Dependencia `api` del runtime core: el plugin expone tipos del SPI
 *   (`MagecPlugin`, `PluginRegistry`) en su API pública.
 * - Publicación `com.magec:<nombre-del-proyecto>:<version>` a mavenLocal.
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("org.jetbrains.kotlin.android")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
        pluginManager.apply("maven-publish")

        extensions.configure<LibraryExtension> {
            compileSdk = 35
            defaultConfig {
                minSdk = 24
                targetSdk = 35
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            buildFeatures {
                compose = true
            }
        }

        extensions.configure<KotlinAndroidProjectExtension> {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_17)
                freeCompilerArgs.addAll(
                    "-Xjvm-default=all",
                    "-opt-in=kotlin.RequiresOptIn",
                )
            }
        }

        val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
        dependencies {
            "api"(project(":runtime:magec-runtime-android"))
            "implementation"(platform(libs.findLibrary("compose-bom").get()))
            "implementation"(libs.findLibrary("compose-ui").get())
            "implementation"(libs.findLibrary("compose-ui-graphics").get())
            "implementation"(libs.findLibrary("compose-material3").get())
            "implementation"(libs.findLibrary("compose-material-icons-core").get())
            "implementation"(libs.findLibrary("compose-navigation").get())
            // Los plugins que resuelven Context/estado vía Koin (keyvalue,
            // tts, sensors, theme…) lo necesitan en su classpath.
            "implementation"(libs.findLibrary("koin-android").get())

            "testImplementation"(libs.findLibrary("junit-api").get())
            "testRuntimeOnly"(libs.findLibrary("junit-engine").get())
            "testRuntimeOnly"(libs.findLibrary("junit-launcher").get())
        }

        tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
            useJUnitPlatform()
        }

        extensions.configure<PublishingExtension> {
            publications {
                create<MavenPublication>("release") {
                    groupId = "com.magec"
                    artifactId = project.name
                    version = project.version.toString()
                    afterEvaluate { from(target.components.getByName("release")) }
                }
            }
        }
    }
}
