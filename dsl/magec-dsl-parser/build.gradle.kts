plugins {
    id("magec.jvm-library")
}

dependencies {
    api(project(":dsl:magec-dsl-model"))
    implementation(libs.kaml)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

tasks.test {
    useJUnitPlatform()
}