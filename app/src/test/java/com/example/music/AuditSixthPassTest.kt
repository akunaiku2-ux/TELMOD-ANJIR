/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Unit test regresi audit keenam (playback macet di SABR-only):
 * profil client yang terbukti masih memberi URL langsung harus persis sama
 * dengan inventory publiknya, dan sumber fallback tidak boleh dipromosikan
 * jadi client pilihan berikutnya.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric 4.16.1 maks SDK 36; app targetSdk 37 bikin init gagal total
class AuditSixthPassTest {

    @Test
    fun visionOs01ProfileMatchesProvenDirectClient() {
        // Profil lama kita (Mac OS X 10_15_7 / "visionOS" 2.0) selalu LOGIN_REQUIRED;
        // profil inilah yang ter-benchmark memberi audio langsung non-SABR.
        assertEquals(
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_6) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Safari/605.1.15",
            VISIONOS_01_USER_AGENT,
        )
        assertEquals("VISION_OS", VISIONOS_01_OS_NAME)
        assertEquals("1.3", VISIONOS_01_OS_VERSION)
    }

    @Test
    fun iosProducerProfileMatchesProgressiveFallbackClient() {
        assertTrue(IOS_PRODUCER_USER_AGENT.contains("com.google.ios.youtubeproducer/0.10"))
        assertTrue(IOS_PRODUCER_USER_AGENT.contains("iPhone16,2"))
        assertTrue(IOS_PRODUCER_USER_AGENT.contains("CPU iOS 18_6_2"))
    }

    @Test
    fun fallbackSourcesAreNeverPromotedButDirectClientsAre() {
        assertFalse(isPromotableStreamSource("IOS_PRODUCER"))
        assertFalse(isPromotableStreamSource("ANDROID_VR"))
        assertFalse(isPromotableStreamSource("ANDROID_VR_143"))
        assertTrue(isPromotableStreamSource("VISIONOS_LEGACY"))
        assertTrue(isPromotableStreamSource("WEB_REMIX"))
        assertTrue(isPromotableStreamSource("IOS"))
    }
}
