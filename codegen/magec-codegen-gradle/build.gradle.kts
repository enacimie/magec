plugins {
    id("magec.jvm-library")
}

dependencies {
    implementation(project(":codegen:magec-codegen-core"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}