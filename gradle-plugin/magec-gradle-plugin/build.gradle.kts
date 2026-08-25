plugins {
    id("magec.jvm-library")
    `java-gradle-plugin`
}

dependencies {
    implementation(gradleApi())
    implementation(project(":dsl:magec-dsl-parser"))
    implementation(project(":codegen:magec-codegen-core"))
    implementation(project(":codegen:magec-codegen-entity"))
    implementation(project(":codegen:magec-codegen-screen"))
    implementation(project(":codegen:magec-codegen-app"))
    implementation(project(":codegen:magec-codegen-gradle"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)
}

gradlePlugin {
    plugins {
        register("magec") {
            id = "com.magec.codegen"
            implementationClass = "com.magec.gradle.MagecGradlePlugin"
        }
    }
}