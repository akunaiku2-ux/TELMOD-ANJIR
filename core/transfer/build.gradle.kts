/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 *
 * Build script modul transfer & hashing BLAKE3; narik BouncyCastle plus botpool dan db biar planner sama bitmask resume bisa jalan rapi.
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
  api(project(":core:model"))
  api(project(":core:db"))
  api(project(":core:client"))
  api(project(":core:botpool"))
  api(project(":core:tl"))
  implementation(libs.bouncycastle.prov)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.androidx.sqlite.bundled)
}
