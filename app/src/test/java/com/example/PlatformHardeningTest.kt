/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Tes Robolectric buat mastiin sanitasi nama file anti path-traversal di MediaStoreSaver dan alur nyata BackupExecutor (skip read-only, skip belum login, filter glob, resolve folder template, dan dedup).
 */

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.platform.BackupExecutor
import com.example.platform.MediaStoreSaver
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import vaultline.engine.DriveGateway
import vaultline.engine.RingLogger
import vaultline.model.AppSettingsSnapshot
import vaultline.model.AuthState
import vaultline.model.AuthStep
import vaultline.model.BackupRule
import vaultline.model.ConnectionState
import vaultline.model.DriveEvent
import vaultline.model.JobState
import vaultline.model.TransferJob
import vaultline.model.TransferKind
import java.io.File
import java.lang.reflect.Proxy
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlatformHardeningTest {

    @Test
    fun sanitizeFileNameBlocksTraversalAndControlChars() {
        assertEquals("etc_passwd", MediaStoreSaver.sanitizeFileName("../../etc/passwd"))
        assertEquals("folder_file.txt", MediaStoreSaver.sanitizeFileName("folder\\file.txt"))
        assertEquals("vaultline_file", MediaStoreSaver.sanitizeFileName("...  / \\ \u0000"))
        assertEquals("a_b_c_d.pdf", MediaStoreSaver.sanitizeFileName("a:b*c?d.pdf"))

        val longName = "x".repeat(200) + ".tar.gz"
        val sanitized = MediaStoreSaver.sanitizeFileName(longName)
        assertTrue("Expected <= 120 chars, got ${sanitized.length}", sanitized.length <= 120)
        assertTrue("Expected extension preserved, got $sanitized", sanitized.endsWith(".gz"))
    }

    @Test
    fun backupExecutorRespectsReadOnlyAndAuthGuards() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val roGateway = fakeGateway(
            readOnly = true,
            authStep = AuthStep.AUTHENTICATED,
            rules = emptyList(),
        )
        val roSummary = BackupExecutor.runRules(ctx, roGateway.proxy, force = true)
        assertTrue(roSummary.skippedReadOnly)
        assertEquals(0, roSummary.queuedUploads)

        val unauthGateway = fakeGateway(
            readOnly = false,
            authStep = AuthStep.SIGNED_OUT,
            rules = emptyList(),
        )
        val unauthSummary = BackupExecutor.runRules(ctx, unauthGateway.proxy, force = true)
        assertFalse(unauthSummary.skippedReadOnly)
        assertTrue(unauthSummary.skippedUnauthenticated)
        assertEquals(0, unauthSummary.queuedUploads)
    }

    @Test
    fun backupExecutorFiltersGlobsResolvesFolderAndDeduplicates() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dir = Files.createTempDirectory("vl_backup_test").toFile()
        try {
            val keepFile = File(dir, "photo.jpg").apply { writeBytes(ByteArray(128) { 1 }) }
            val dupFile = File(dir, "already.pdf").apply { writeBytes(ByteArray(64) { 2 }) }
            File(dir, "ignore.tmp").apply { writeBytes(ByteArray(16) { 3 }) }
            File(dir, ".nomedia").apply { writeBytes(ByteArray(4) { 4 }) }

            val rule = BackupRule(
                id = "r1",
                folderUri = Uri.fromFile(dir).toString(),
                targetParentId = null,
                wifiOnly = true,
                chargingOnly = true,
                minBatteryPct = 95,
                exclusions = listOf("*.tmp", ".nomedia"),
                folderTemplate = "Backups/{device}",
                sortByMime = true,
                enabled = true,
            )

            val fake = fakeGateway(
                readOnly = false,
                authStep = AuthStep.AUTHENTICATED,
                rules = listOf(rule),
                existingNames = setOf("already.pdf" to 64L),
            )
            val summary = BackupExecutor.runRules(ctx, fake.proxy, force = true)

            assertEquals(1, summary.rulesEvaluated)
            assertEquals(1, summary.rulesEligible)
            assertEquals(1, summary.queuedUploads)
            assertEquals(1, summary.skippedDuplicates)
            assertEquals(listOf("photo.jpg"), fake.enqueuedNames)
            assertEquals(listOf("Backups/{device}" to true, "Backups/{device}" to true), fake.resolvedTemplates)
            assertTrue(fake.enqueuedUris.single().endsWith(keepFile.name))
            assertFalse(fake.enqueuedNames.contains(dupFile.name))
        } finally {
            dir.deleteRecursively()
        }
    }

    private class FakeGatewayHandle(
        val proxy: DriveGateway,
        val enqueuedNames: MutableList<String>,
        val enqueuedUris: MutableList<String>,
        val resolvedTemplates: MutableList<Pair<String, Boolean>>,
    )

    private fun fakeGateway(
        readOnly: Boolean,
        authStep: AuthStep,
        rules: List<BackupRule>,
        existingNames: Set<Pair<String, Long>> = emptySet(),
    ): FakeGatewayHandle {
        val authFlow = MutableStateFlow(AuthState(step = authStep, readOnlyMode = readOnly))
        val connFlow = MutableStateFlow(ConnectionState.DISCONNECTED)
        val settingsFlow = MutableStateFlow(AppSettingsSnapshot(readOnlyMode = readOnly))
        val eventsFlow = MutableSharedFlow<DriveEvent>(extraBufferCapacity = 8)
        val logger = RingLogger()
        val enqueuedNames = mutableListOf<String>()
        val enqueuedUris = mutableListOf<String>()
        val resolvedTemplates = mutableListOf<Pair<String, Boolean>>()

        val proxy = Proxy.newProxyInstance(
            DriveGateway::class.java.classLoader,
            arrayOf(DriveGateway::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getAuthState" -> authFlow
                "getConnectionState" -> connFlow
                "getSettings" -> settingsFlow
                "getEvents" -> eventsFlow
                "getLogger" -> logger
                "backupRules" -> rules
                "resolveBackupFolder" -> {
                    val template = args[0] as String
                    val sortByMime = args[3] as Boolean
                    resolvedTemplates.add(template to sortByMime)
                    "resolved_folder_id"
                }
                "hasFileMatching" -> {
                    val name = args[1] as String
                    val size = args[2] as Long
                    existingNames.contains(name to size)
                }
                "enqueueUpload" -> {
                    val uri = args[0] as String
                    val name = args[1] as String
                    val size = args[2] as Long
                    val parentId = args[3] as String?
                    enqueuedUris.add(uri)
                    enqueuedNames.add(name)
                    TransferJob(
                        id = "job_${enqueuedNames.size}",
                        kind = TransferKind.UPLOAD,
                        fileId = null,
                        parentId = parentId,
                        localUri = uri,
                        name = name,
                        sizeBytes = size,
                        doneBytes = 0L,
                        state = JobState.QUEUED,
                    )
                }
                else -> error("Unexpected call in FakeGateway: ${method.name}")
            }
        } as DriveGateway

        return FakeGatewayHandle(proxy, enqueuedNames, enqueuedUris, resolvedTemplates)
    }
}
