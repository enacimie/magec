plugins {
    id("simploid.jvm-library")
}

dependencies {
    api(project(":dsl:simploid-dsl-model"))
    implementation(project(":dsl:simploid-dsl-schema"))
    implementation(libs.kaml)
    implementation(libs.snakeyaml)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

tasks.test {
    useJUnitPlatform()
}