/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regresi audit UI-UX: hero Beranda wajib membaca "0 B" (dengan spasi),
 * konsisten dengan baris rincian per jenis berkas di bawahnya.
 */
class FormattersTest {

    @Test
    fun zeroBytesRenderWithSpace() {
        assertEquals("0 B", Formatters.formatBytes(0L))
        assertEquals("0 B", Formatters.formatBytes(-5L))
    }

    @Test
    fun byteBoundaryStaysInBytes() {
        assertEquals("512 B", Formatters.formatBytes(512L))
        assertEquals("1023 B", Formatters.formatBytes(1023L))
    }
}
