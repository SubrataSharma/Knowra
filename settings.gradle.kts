enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Knowra"
include(":app")

// Core Modules
include(":core:common")
include(":core:designsystem")
include(":core:database")
include(":core:datastore")
include(":core:firebase")
include(":core:ai")
include(":core:network")
include(":core:testing")

// Feature Modules
include(":feature:home")
include(":feature:research")
include(":feature:chat")
include(":feature:library")
include(":feature:profile")
include(":feature:auth")
