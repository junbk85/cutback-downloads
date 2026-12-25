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
// Prism: the Java auto-download helper is off. Building needs a local JDK 17 or newer.
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "My Application"
include(":app")
include(":baselineprofile")
include(":ffmpeg-decoder-downmix")
// CUTBACK screens (own code).
include(":cutback-ui")
include(":vpn-core")
include(":vpn-android")

// Full TV build. Keep the external media engine behind a single inclusion point.
apply(from = "optional-videos/select.settings.gradle.kts")
