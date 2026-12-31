/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Unit test regresi buat temuan audit keempat YTM Client: params filter search harus
 * persis generasi yang dipakai BitChord terkini, dan klasifikasi klien range-sempit
 * (512 KiB) harus kena varian ber-excludeKey (ANDROID_VR_143) maupun
 * TVHTML5_SIMPLY_EMBEDDED_PLAYER — ResolvedStream.source berisi excludeKey spec.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric 4.16.1 maks SDK 36; app targetSdk 37 bikin init gagal total
class AuditFourthPassTest {

    @Test
    fun searchFilterParams_matchBitChordCurrentGeneration() {
        assertNull(MusicSearchFilter.ALL.params)
        assertEquals("EgWKAQIIAWoKEAkQChAFEAMQBA==", MusicSearchFilter.SONGS.params)
        assertEquals("EgWKAQIQAWoKEAkQChAFEAMQBA==", MusicSearchFilter.VIDEOS.params)
        assertEquals("EgWKAQIYAWoKEAkQChAFEAMQBA==", MusicSearchFilter.ALBUMS.params)
        assertEquals("EgWKAQIgAWoKEAkQChAFEAMQBA==", MusicSearchFilter.ARTISTS.params)
        assertEquals("EgWKAQIoAWoKEAkQChAFEAMQBA==", MusicSearchFilter.PLAYLISTS.params)
    }

    @Test
    fun narrowRangeSourceClient_prefixRules() {
        // Klien range-sempit: nama client persis maupun excludeKey variannya.
        assertTrue(isNarrowRangeSourceClient("ANDROID_VR"))
        assertTrue(isNarrowRangeSourceClient("ANDROID_VR_143"))
        assertTrue(isNarrowRangeSourceClient("ANDROID_VR_160"))
        assertTrue(isNarrowRangeSourceClient("TVHTML5_SIMPLY"))
        assertTrue(isNarrowRangeSourceClient("TVHTML5_SIMPLY_EMBEDDED_PLAYER"))
        // Klien lain tetap range lebar 1 MiB.
        assertFalse(isNarrowRangeSourceClient("IOS"))
        assertFalse(isNarrowRangeSourceClient("IOS_LEGACY"))
        assertFalse(isNarrowRangeSourceClient("ANDROID"))
        assertFalse(isNarrowRangeSourceClient("ANDROID_MUSIC"))
        assertFalse(isNarrowRangeSourceClient("TVHTML5"))
        assertFalse(isNarrowRangeSourceClient("WEB"))
        assertFalse(isNarrowRangeSourceClient("WEB_REMIX"))
        assertFalse(isNarrowRangeSourceClient("VISIONOS"))
        assertFalse(isNarrowRangeSourceClient(""))
    }
}
