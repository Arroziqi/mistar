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
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "mistar"

include(":app")

// Pure Kotlin: geometry, measurement rules and units. No Android, no ARCore.
include(":core:measure")
// ARCore session, camera rendering and the per-frame measuring loop.
include(":core:ar")
// Persistence: saved measurements and user settings.
include(":core:data")
// Theme and shared Compose components.
include(":core:designsystem")

include(":feature:measure")
include(":feature:history")
include(":feature:settings")
