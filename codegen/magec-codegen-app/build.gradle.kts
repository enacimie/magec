plugins {
    id("magec.jvm-library")
}

dependencies {
    implementation(project(":codegen:magec-codegen-core"))
    implementation(project(":codegen:magec-codegen-entity"))
    implementation(project(":codegen:magec-codegen-screen"))
    implementation(project(":sel:magec-sel-parser"))
    implementation(project(":sel:magec-sel-transpiler"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}