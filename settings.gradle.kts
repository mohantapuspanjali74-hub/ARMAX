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
    }
}

rootProject.name = "ARMAX"

include(
    ":app",
    ":core-common",
    ":core-theme",
    ":core-game",
    ":core-data",
    ":core-camera",
    ":core-vision",
    ":core-tracking",
    ":core-render",
    ":core-audio",
    ":core-network",
    ":feature-lobby",
    ":feature-blaster",
    ":feature-hud",
    ":feature-settings",
)
