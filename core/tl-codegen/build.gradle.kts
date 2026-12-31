/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 *
 * Build config CLI generator skema TL dengan plugin application yang ngarahin mainClass ke vaultline.tl.codegen.MainKt.
 */
import org.gradle.api.tasks.bundled.Jar
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.jvm)
  application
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

application {
  mainClass.set("vaultline.tl.codegen.MainKt")
}

dependencies {
  testImplementation(libs.junit)
}

// Fat jar untuk dijalankan sebagai JavaExec dari modul lain (mis. :core:tl
// generateTlSchemaIndex) tanpa resolusi konfigurasi lintas proyek: cukup
// satu file provider yang aman untuk configuration cache.
val codegenFatJar by tasks.registering(Jar::class) {
    archiveClassifier.set("codegen-fat")
    duplicatesStrategy = org.gradle.api.file.DuplicatesStrategy.EXCLUDE
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from(configurations.runtimeClasspath.get().filter { it.name.startsWith("kotlin-stdlib") })
}
