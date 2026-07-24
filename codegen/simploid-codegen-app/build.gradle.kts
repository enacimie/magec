plugins {
    id("simploid.jvm-library")
}

dependencies {
    implementation(project(":codegen:simploid-codegen-core"))
    implementation(project(":codegen:simploid-codegen-entity"))
    implementation(project(":codegen:simploid-codegen-screen"))
    implementation(project(":sel:simploid-sel-parser"))
    implementation(project(":sel:simploid-sel-transpiler"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)
}