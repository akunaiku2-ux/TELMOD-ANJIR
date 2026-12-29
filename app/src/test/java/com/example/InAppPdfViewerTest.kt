/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Unit test buat PdfViewerLogic dan uji stres 20 coroutine paralel ke PdfRenderLock.withPdfLock biar kebukti nol overlap / bebas IllegalStateException di PdfRenderer.
 */

import com.example.platform.PdfRenderLock
import com.example.ui.viewers.PdfViewerLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class InAppPdfViewerTest {
    @Test
    fun `page and zoom clamping stay safe`() {
        assertEquals(0, PdfViewerLogic.clampPageIndex(-3, 10))
        assertEquals(9, PdfViewerLogic.clampPageIndex(42, 10))
        assertEquals(0, PdfViewerLogic.clampPageIndex(5, 0))
        assertEquals(1f, PdfViewerLogic.clampZoom(0.5f), 0.001f)
        assertEquals(PdfViewerLogic.MAX_ZOOM, PdfViewerLogic.clampZoom(8f), 0.001f)
    }

    @Test
    fun `eviction drops furthest pages first beyond limit`() {
        val cached = listOf(0, 1, 2, 3, 4, 5, 6, 7)
        val evict = PdfViewerLogic.pagesToEvict(cached, currentPage = 4, maxKeep = 4)
        assertEquals(4, evict.size)
        assertTrue(0 in evict)
        assertTrue(1 in evict)
        assertTrue(4 !in evict)
    }

    @Test
    fun `twenty parallel coroutines never overlap inside PdfRenderLock`() = runBlocking {
        val active = AtomicInteger(0)
        val maxObserved = AtomicInteger(0)
        val results = (1..20).map { id ->
            async(Dispatchers.Default) {
                PdfRenderLock.withPdfLock {
                    val now = active.incrementAndGet()
                    maxObserved.updateAndGet { prev -> maxOf(prev, now) }
                    if (now > 1) {
                        throw IllegalStateException("Concurrent PdfRenderer access detected: $now")
                    }
                    delay(5L)
                    active.decrementAndGet()
                    id
                }
            }
        }.awaitAll()
        assertEquals(20, results.size)
        assertEquals(1, maxObserved.get())
    }
}
