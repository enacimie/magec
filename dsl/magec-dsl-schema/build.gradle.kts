plugins {
    id("magec.jvm-library")
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.json.schema.validator)

    testImplementation(project(":dsl:magec-dsl-model"))
    testImplementation(libs.snakeyaml)
    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

tasks.test {
    useJUnitPlatform()
}