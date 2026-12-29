/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.db

/**
 * Tes alur hidup `upload_intents` buat persistensi `random_id` pas upload part ke Telegram:
 * `prepared` bisa dipakai ulang pas retry, pindah ke `sent`/`committed`/`orphaned`, terus bersih lagi saat job kelar.
 */

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.JobState
import vaultline.model.TransferJob
import vaultline.model.TransferKind
import java.io.File
import java.nio.file.Files

class UploadIntentsTest {
    private class NoopSealer : SecretSealer {
        override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray = plaintext.copyOf()
        override fun unseal(sealed: ByteArray, associatedData: ByteArray): ByteArray = sealed.copyOf()
    }

    @Test
    fun uploadIntentLifecyclePreparedSentCommittedOrphanedAndDelete() = runTest {
        val dir = Files.createTempDirectory("vl_intents_").toFile()
        val db = VaultDatabase(BundledSQLiteDriver(), File(dir, "intents.db"), File(dir, "backups"), NoopSealer())
        db.open()
        try {
            val now = 1_750_000_000_000L
            db.upsertTransferJob(
                TransferJob(
                    id = "job-1",
                    kind = TransferKind.UPLOAD,
                    fileId = null,
                    parentId = null,
                    localUri = "/tmp/test.bin",
                    name = "test.bin",
                    sizeBytes = 1024L,
                    doneBytes = 0L,
                    state = JobState.RUNNING,
                    updatedAtMs = now,
                ),
            )

            db.saveUploadIntent(
                UploadIntentRow(
                    randomId = 9001L,
                    jobId = "job-1",
                    partNo = 1,
                    channelId = 777L,
                    messageId = null,
                    state = "prepared",
                    createdAtMs = now,
                ),
            )
            val reusable1 = db.loadReusableUploadIntent("job-1", 1, 777L)
            assertNotNull(reusable1)
            assertEquals(9001L, reusable1?.randomId)
            assertEquals("prepared", reusable1?.state)

            db.updateUploadIntentState(9001L, state = "sent")
            val reusable2 = db.loadReusableUploadIntent("job-1", 1, 777L)
            assertEquals("sent", reusable2?.state)

            db.updateUploadIntentState(9001L, state = "committed", messageId = 55)
            assertNull(db.loadReusableUploadIntent("job-1", 1, 777L))

            db.saveUploadIntent(
                UploadIntentRow(
                    randomId = 9002L,
                    jobId = "job-1",
                    partNo = 2,
                    channelId = 777L,
                    messageId = null,
                    state = "prepared",
                    createdAtMs = now + 1,
                ),
            )
            db.updateUploadIntentState(9002L, state = "orphaned")
            assertNull(db.loadReusableUploadIntent("job-1", 2, 777L))

            val all = db.listUploadIntentsForJob("job-1")
            assertEquals(2, all.size)
            assertEquals(55, all.first { it.randomId == 9001L }.messageId)
            assertEquals("orphaned", all.first { it.randomId == 9002L }.state)

            db.deleteJobUploadIntents("job-1")
            assertTrue(db.listUploadIntentsForJob("job-1").isEmpty())
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }
}
