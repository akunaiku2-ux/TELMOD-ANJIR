/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 *
 * Build script paling ramping di proyek—murni Kotlin JVM plus JUnit doang buat codec biner Type Language (TL).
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
  testImplementation(libs.junit)
}

// --- BAB 7.3/7.4 (Stage 2): generate TlSchemaIndex lewat :core:tl-codegen
// dan tegakkan gate kelengkapan simbol wajib. Output deterministik di
// build/generated, terhubung sebagai source set lewat task JavaExec dengan
// input/output terdeklarasi. Tidak disunting tangan.
val generatedTlDir = layout.buildDirectory.dir("generated/tlSchema/kotlin")
val tlSchemasDir = rootProject.file("schemas")
val handWrittenTlDirs = listOf(
    file("src/main/kotlin"),
    file("../mtproto/src/main/kotlin"),
    file("../client/src/main/kotlin"),
)

val codegenRuntime by configurations.registering

dependencies {
    codegenRuntime(project(":core:tl-codegen"))
}

val generateTlSchemaIndex by tasks.registering(JavaExec::class) {
    dependsOn(project(":core:tl-codegen").tasks.named("jar"))
    classpath = codegenRuntime.get()
    mainClass.set("vaultline.tl.codegen.MainKt")
    val outFile = generatedTlDir.get().file("vaultline/tl/generated/TlSchemaIndex.kt").asFile
    val skipOutFile = generatedTlDir.get().file("vaultline/tl/generated/TlSkipTable.kt").asFile
    args = listOf(
        tlSchemasDir.absolutePath,
        tlSchemasDir.resolve("required_symbols.txt").absolutePath,
        outFile.absolutePath,
        tlSchemasDir.resolve("required_pending.txt").absolutePath,
        handWrittenTlDirs.joinToString(",") { it.absolutePath },
        skipOutFile.absolutePath,
    )
    inputs.dir(tlSchemasDir)
    handWrittenTlDirs.forEach { inputs.dir(it) }
    outputs.file(outFile)
    outputs.file(skipOutFile)
}

kotlin {
    sourceSets.named("main") {
        kotlin.srcDir(generatedTlDir)
    }
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    dependsOn(generateTlSchemaIndex)
}
