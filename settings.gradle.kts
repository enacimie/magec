pluginManagement {
    includeBuild("gradle/convention-plugins")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "simploid"

include(":dsl:simploid-dsl-schema")
include(":dsl:simploid-dsl-model")
include(":dsl:simploid-dsl-parser")

include(":sel:simploid-sel-grammar")
include(":sel:simploid-sel-parser")
include(":sel:simploid-sel-transpiler")

include(":codegen:simploid-codegen-core")
include(":codegen:simploid-codegen-entity")
include(":codegen:simploid-codegen-screen")
include(":codegen:simploid-codegen-app")
include(":codegen:simploid-codegen-gradle")

include(":gradle-plugin:simploid-gradle-plugin")

include(":runtime:simploid-runtime-android")

include(":cli:simploid-cli")