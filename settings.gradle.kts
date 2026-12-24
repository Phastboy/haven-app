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
    // Maven Central rate-limits the large Robolectric native test runtime on hosted runners.
    maven("https://maven-central.storage-download.googleapis.com/maven2/") {
      content { includeVersion("org.robolectric", "nativeruntime-dist-compat", "1.0.20") }
    }
    mavenCentral()
  }
}

rootProject.name = "Haven"

include(":app")
