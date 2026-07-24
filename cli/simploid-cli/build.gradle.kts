plugins {
    id("simploid.jvm-library")
    application
    alias(libs.plugins.shadow)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

dependencies {
    implementation(project(":dsl:simploid-dsl-parser"))
    implementation(project(":codegen:simploid-codegen-core"))
    implementation(project(":codegen:simploid-codegen-entity"))
    implementation(project(":codegen:simploid-codegen-screen"))
    implementation(project(":codegen:simploid-codegen-app"))
    implementation(project(":codegen:simploid-codegen-gradle"))
    implementation(project(":sel:simploid-sel-transpiler"))
    implementation(libs.clikt)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.snakeyaml)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

val bundleRuntime by tasks.registering(Copy::class) {
    from(rootProject.file("runtime/simploid-runtime-android/src/main/kotlin"))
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
    mainClass = "com.simploid.cli.SimploidCliKt"
}

tasks.jar {
    manifest {
        attributes["Main-Class"] = "com.simploid.cli.SimploidCliKt"
    }
}

tasks.shadowJar {
    archiveClassifier = "all"
    mergeServiceFiles()
}