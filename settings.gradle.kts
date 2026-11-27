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

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "Human Power Academy"

include(":app")
include(":core")
include(":core-ui")
include(":core-database")
include(":core-navigation")
include(":feature-home")
include(":feature-ascent")
include(":feature-library")
include(":feature-practice")
include(":feature-progress")
include(":feature-settings")
