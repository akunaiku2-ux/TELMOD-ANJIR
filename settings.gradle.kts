/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 *
 * Ngatur repository Google/Maven plus nge-include 13 modul proyek Vaultline mulai dari :app sampai seluruh paket :core, lumayan panjang tapi rapi sih anjay.
 */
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

rootProject.name = "Vaultline"

include(
  ":app",
  ":core:model",
  ":core:tl-codegen",
  ":core:tl",
  ":core:mtproto",
  ":core:client",
  ":core:chat",
  ":core:db",
  ":core:importer",
  ":core:botpool",
  ":core:transfer",
  ":core:sync",
  ":core:stream",
  ":core:downloader-http",
  ":core:downloader-bt",
  ":core:engine",
)
