plugins {
    id("simploid.jvm-library")
}

dependencies {
    api(project(":sel:simploid-sel-parser"))
    api(project(":sel:simploid-sel-grammar"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

tasks.test {
    useJUnitPlatform()
}