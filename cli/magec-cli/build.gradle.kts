plugins {
    id("magec.jvm-library")
    application
    alias(libs.plugins.shadow)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

dependencies {
    implementation(project(":dsl:magec-dsl-parser"))
    implementation(project(":codegen:magec-codegen-core"))
    implementation(project(":codegen:magec-codegen-entity"))
    implementation(project(":codegen:magec-codegen-screen"))
    implementation(project(":codegen:magec-codegen-app"))
    implementation(project(":codegen:magec-codegen-gradle"))
    implementation(project(":sel:magec-sel-transpiler"))
    implementation(libs.clikt)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.snakeyaml)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

val bundleRuntime by tasks.registering(Sync::class) {
    // Todo el árbol runtime/ (core + plugins/ + miniapp) con su estructura
    // de módulos; el pipeline copia en cada build solo lo declarado en app.yaml.
    // Sync: elimina restos de layouts anteriores en resources/main/bundle/runtime.
    from(rootProject.file("runtime")) {
        include("**/src/main/kotlin/**")
        exclude("**/build/**")
    }
    into(layout.buildDirectory.dir("resources/main/bundle/runtime"))
}

val bundleWrapper by tasks.registering(Copy::class) {
    from(rootProject.file("gradle/wrapper/gradle-wrapper.jar"))
    rename("gradle-wrapper.jar", "gradle-wrapper.bin")
    into(layout.buildDirectory.dir("resources/main/bundle"))
}

tasks.processResources {
    dependsOn(bundleRuntime, bundleWrapper)
}

tasks.test {
    useJUnitPlatform()
}

application {
    mainClass = "com.magec.cli.MagecCliKt"
}

tasks.jar {
    manifest {
        attributes["Main-Class"] = "com.magec.cli.MagecCliKt"
    }
}

tasks.shadowJar {
    archiveClassifier = "all"
    mergeServiceFiles()
}