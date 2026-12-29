/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 *
 * Build script modul client MTProto (JVM target 11), ngegabungin layer tl, mtproto, model, dan coroutines buat ngatur koneksi DC.
 */
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.jvm)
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
  api(project(":core:tl"))
  api(project(":core:mtproto"))
  api(project(":core:model"))
  api(libs.kotlinx.coroutines.core)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}

tasks.withType<Test>().configureEach {
  systemProperty("vaultline.liveTestDcProbe", System.getProperty("vaultline.liveTestDcProbe") ?: "false")
}
