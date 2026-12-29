/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.stream

/**
 * Property test buat ngecek aturan alignment upload.getFile pada 12.000 pasangan offset/limit acak:
 * hasil alignBlockRequest wajib kelipatan 4 KB dan selalu nge-cover byte target tanpa overflow batas limit 1 MiB.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class UploadGetFileAlignmentPropertyTest {

    @Test
    fun `12000 random offsets satisfy upload getFile alignment invariants`() {
        val rng = Random(20261228L)
        repeat(12_000) {
            val rawOffset = rng.nextLong(0L, 4L * 1024L * 1024L * 1024L)
            val (alignedOffset, skip) = UploadGetFileAlignment.alignBlockRequest(rawOffset)

            assertTrue("alignedOffset must be non-negative", alignedOffset >= 0L)
            assertEquals("offset must align to 1 MiB block", 0L, alignedOffset % UploadGetFileAlignment.ONE_MIB.toLong())
            assertTrue("skip must fit inside 1 MiB block", skip in 0 until UploadGetFileAlignment.ONE_MIB)
            assertEquals("alignedOffset + skip must equal rawOffset", rawOffset, alignedOffset + skip.toLong())
            assertTrue(
                "aligned request must satisfy isValid(..., ONE_MIB, precise=false)",
                UploadGetFileAlignment.isValid(alignedOffset, UploadGetFileAlignment.ONE_MIB, precise = false),
            )
        }
    }

    @Test
    fun `isValid rejects unaligned offsets and invalid limits`() {
        assertEquals(false, UploadGetFileAlignment.isValid(-4096L, 4096, precise = false))
        assertEquals(false, UploadGetFileAlignment.isValid(1024L, 4096, precise = false))
        assertEquals(false, UploadGetFileAlignment.isValid(0L, 0, precise = false))
        assertEquals(false, UploadGetFileAlignment.isValid(0L, 2 * 1024 * 1024, precise = false))
        assertEquals(false, UploadGetFileAlignment.isValid(0L, 5000, precise = false))
        assertEquals(true, UploadGetFileAlignment.isValid(0L, 1024 * 1024, precise = false))
        assertEquals(true, UploadGetFileAlignment.isValid(1024L, 4096, precise = true))
    }
}
