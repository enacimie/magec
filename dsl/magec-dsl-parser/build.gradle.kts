plugins {
    id("magec.jvm-library")
}

dependencies {
    api(project(":dsl:magec-dsl-model"))
    implementation(project(":dsl:magec-dsl-schema"))
    implementation(libs.kaml)
    implementation(libs.snakeyaml)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

tasks.test {
    useJUnitPlatform()
}