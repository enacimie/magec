plugins {
    id("magec.jvm-library")
}

dependencies {
    api(project(":sel:magec-sel-grammar"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

tasks.test {
    useJUnitPlatform()
}