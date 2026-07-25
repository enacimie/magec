plugins {
    id("magec.jvm-library")
}

dependencies {
    api(project(":sel:magec-sel-parser"))
    api(project(":sel:magec-sel-grammar"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

tasks.test {
    useJUnitPlatform()
}