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

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "RecordingApp"

include(":app")
include(":core:camera")
include(":core:facedetection")
include(":core:bluetooth")
include(":core:video")
include(":core:streaming")
include(":core:model")
include(":feature:recorder")
include(":feature:remote")
include(":feature:recordings")
include(":feature:settings")
