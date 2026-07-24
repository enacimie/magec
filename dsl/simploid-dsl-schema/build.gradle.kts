plugins {
    id("simploid.jvm-library")
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.json.schema.validator)
}