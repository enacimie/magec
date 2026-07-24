plugins {
    id("simploid.jvm-library")
    `java-gradle-plugin`
}

dependencies {
    implementation(gradleApi())
    implementation(project(":dsl:simploid-dsl-parser"))
    implementation(project(":codegen:simploid-codegen-core"))
    implementation(project(":codegen:simploid-codegen-entity"))
    implementation(project(":codegen:simploid-codegen-screen"))
    implementation(project(":codegen:simploid-codegen-app"))
    implementation(project(":codegen:simploid-codegen-gradle"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)
}

gradlePlugin {
    plugins {
        register("simploid") {
            id = "com.simploid.codegen"
            implementationClass = "com.simploid.gradle.SimploidGradlePlugin"
        }
    }
}