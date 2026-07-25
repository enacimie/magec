plugins {
    id("magec.jvm-library")
}

dependencies {
    api(project(":dsl:magec-dsl-model"))
    implementation(project(":sel:magec-sel-parser"))
    implementation(project(":sel:magec-sel-transpiler"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinpoet.ksp)
    implementation(libs.kotlinx.serialization.json)
}