/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example

/**
 * Tes ringan buat CoverExtractor (anti zip-bomb dan tolak path traversal ../) tanpa butuh emulator fisik.
 */

import com.example.platform.CoverExtractor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CoverExtractorTest {
    @Test
    fun extractsDocxThumbnailAndRejectsTraversal() {
        val goodOut = ByteArrayOutputStream()
        val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
        ZipOutputStream(goodOut).use { zos ->
            zos.putNextEntry(ZipEntry("docProps/thumbnail.png"))
            zos.write(fakePng)
            zos.closeEntry()
        }
        assertArrayEquals(fakePng, CoverExtractor.extractCoverBytes("report.docx") { goodOut.toByteArray().inputStream() })

        val evilOut = ByteArrayOutputStream()
        ZipOutputStream(evilOut).use { zos ->
            zos.putNextEntry(ZipEntry("../docProps/thumbnail.png"))
            zos.write(fakePng)
            zos.closeEntry()
        }
        assertNull(CoverExtractor.extractCoverBytes("evil.docx") { evilOut.toByteArray().inputStream() })
    }
}
