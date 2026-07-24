plugins {
    id("simploid.jvm-library")
}

dependencies {
    implementation(project(":codegen:simploid-codegen-core"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)
}