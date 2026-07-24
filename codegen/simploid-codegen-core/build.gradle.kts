plugins {
    id("simploid.jvm-library")
}

dependencies {
    api(project(":dsl:simploid-dsl-model"))
    implementation(project(":sel:simploid-sel-parser"))
    implementation(project(":sel:simploid-sel-transpiler"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinpoet.ksp)
    implementation(libs.kotlinx.serialization.json)
}