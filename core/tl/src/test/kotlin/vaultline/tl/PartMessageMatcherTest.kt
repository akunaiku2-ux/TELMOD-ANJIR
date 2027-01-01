/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PartMessageMatcherTest {

    private fun docMessage(
        id: Int,
        fileName: String?,
        size: Long,
        mimeType: String,
    ): TgMessageInfo = TgMessageInfo(
        id = id,
        document = TgDocumentInfo(
            id = 1000L + id,
            accessHash = 55L,
            fileReference = byteArrayOf(1, 2, 3),
            date = 1700000000,
            mimeType = mimeType,
            size = size,
            dcId = 5,
            fileName = fileName,
        ),
    )

    private val criteria = PartMessageMatcher.Criteria(
        storedName = "movie.mkv.part.001",
        sizeBytes = 2_000_000_000L,
        mimeType = "video/x-matroska",
    )

    @Test
    fun exactNameSizeMimeMatchWins() {
        val messages = listOf(
            docMessage(10, "other.mkv", 2_000_000_000L, "video/x-matroska"),
            docMessage(11, "movie.mkv.part.001", 2_000_000_000L, "video/x-matroska"),
            TgMessageInfo(id = 12, text = "no document"),
        )
        assertEquals(11, PartMessageMatcher.findMessageId(messages, criteria))
    }

    @Test
    fun mimeMatchIsCaseInsensitive() {
        val messages = listOf(docMessage(20, "movie.mkv.part.001", 2_000_000_000L, "VIDEO/X-MATROSKA"))
        assertEquals(20, PartMessageMatcher.findMessageId(messages, criteria))
    }

    @Test
    fun uniqueSizeMimeFallbackWhenNameAbsent() {
        val messages = listOf(
            docMessage(30, null, 2_000_000_000L, "video/x-matroska"),
            docMessage(31, "unrelated.bin", 123L, "video/x-matroska"),
        )
        assertEquals(30, PartMessageMatcher.findMessageId(messages, criteria))
    }

    @Test
    fun ambiguousFallbackReturnsNull() {
        val messages = listOf(
            docMessage(40, null, 2_000_000_000L, "video/x-matroska"),
            docMessage(41, "something-else", 2_000_000_000L, "video/x-matroska"),
        )
        assertNull(PartMessageMatcher.findMessageId(messages, criteria))
    }

    @Test
    fun sizeOrMimeMismatchReturnsNull() {
        val wrongSize = listOf(docMessage(50, "movie.mkv.part.001", 999L, "video/x-matroska"))
        assertNull(PartMessageMatcher.findMessageId(wrongSize, criteria))
        val wrongMime = listOf(docMessage(51, "movie.mkv.part.001", 2_000_000_000L, "application/octet-stream"))
        assertNull(PartMessageMatcher.findMessageId(wrongMime, criteria))
        assertNull(PartMessageMatcher.findMessageId(emptyList(), criteria))
    }
}
