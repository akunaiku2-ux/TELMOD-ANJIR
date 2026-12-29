/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 *
 * Modul orkestrator utama yang nyatuin semua 10 modul core lainnya ke satu API engine buat dipakai lapisan UI Android.
 */
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.serialization)
}

java {
  sourceCompatibility = JavaVersion.VERSION_11
  targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_11)
  }
}

dependencies {
  api(project(":core:model"))
  api(project(":core:tl"))
  api(project(":core:mtproto"))
  api(project(":core:client"))
  api(project(":core:db"))
  api(project(":core:importer"))
  api(project(":core:botpool"))
  api(project(":core:transfer"))
  api(project(":core:sync"))
  api(project(":core:stream"))
  api(project(":core:downloader-http"))
  api(project(":core:downloader-bt"))
  api(libs.kotlinx.coroutines.core)
  api(libs.kotlinx.serialization.json)
  implementation(libs.bouncycastle.prov)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.androidx.sqlite.bundled)
}
