/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui

/**
 * Regresi total-repair angka Beranda/Galeri: ribuan & desimal persen harus ikut locale
 * aktif (ID `8.934` / `70,1%`, EN `8,934` / `70.1%`), bukan selalu titik gaya US.
 */

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FormattersLocaleTest {

    private val id = Locale.forLanguageTag("id-ID")

    @Test
    fun countsUseLocaleThousandsSeparator() {
        assertEquals("8.934", Formatters.formatCount(8_934, id))
        assertEquals("8,934", Formatters.formatCount(8_934, Locale.US))
        assertEquals("72.961", Formatters.formatCount(72_961L, id))
        assertEquals("7.717", Formatters.formatCount(7_717, id))
        assertEquals("120", Formatters.formatCount(120, id))
    }

    @Test
    fun percentUsesLocaleDecimalAndKeepsOneDecimalForIntermediateValues() {
        assertEquals("70,1%", Formatters.formatPercent(70.14, id))
        assertEquals("70.1%", Formatters.formatPercent(70.14, Locale.US))
        assertEquals("23,0%", Formatters.formatPercent(23.0, id))
        assertEquals("23.0%", Formatters.formatPercent(23.0, Locale.US))
        assertEquals("100%", Formatters.formatPercent(100.0, id))
        assertEquals("100%", Formatters.formatPercent(100.0, Locale.US))
        assertEquals("0%", Formatters.formatPercent(0.0, id))
    }

    @Test
    fun tinyPositivePercentStaysHonest() {
        assertEquals("<0,1%", Formatters.formatPercent(0.04, id))
        assertEquals("<0.1%", Formatters.formatPercent(0.04, Locale.US))
    }

    @Test
    fun zeroBytesStillRenderWithSpace() {
        assertEquals("0 B", Formatters.formatBytes(0L, id))
        assertEquals("0 B", Formatters.formatBytes(0L, Locale.US))
    }
}
