/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Unit test buat matematika engine video native, helper resolusi/rotasi/SAR, deteksi decoder software, kebijakan retry jaringan, dan pemilih ukuran decode/region tile full-res di viewer gambar.
 */

import com.example.ui.viewers.ImageViewerLogic
import com.example.ui.viewers.MediaPlayerLogic
import com.example.ui.viewers.NativeVideoMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeVideoMathTest {
    @Test
    fun `playback head delta handles unsigned 32-bit wraparound cleanly`() {
        assertEquals(480L, NativeVideoMath.playbackHeadDelta(1000, 1480))
        // Wrap around past 0xFFFFFFFF -> 0x00000010
        assertEquals(32L, NativeVideoMath.playbackHeadDelta(-16, 16))
        assertEquals(500_000L, NativeVideoMath.framesToUs(24_000L, 48_000))
        assertEquals(0L, NativeVideoMath.framesToUs(0L, 48_000))
    }

    @Test
    fun `frame pacing drops late frames sleeps early frames and renders on-time frames`() {
        assertEquals(-1L, NativeVideoMath.computeFramePacing(framePtsUs = 1_000_000L, masterClockUs = 1_060_000L, playbackSpeed = 1.0f))
        assertEquals(0L, NativeVideoMath.computeFramePacing(framePtsUs = 1_000_000L, masterClockUs = 1_000_000L, playbackSpeed = 1.0f))
        val sleep = NativeVideoMath.computeFramePacing(framePtsUs = 1_030_000L, masterClockUs = 1_000_000L, playbackSpeed = 1.0f)
        assertEquals(30L, sleep)
        // Clamped to MAX_SLEEP_SLICE_MS even if far ahead
        assertEquals(
            NativeVideoMath.MAX_SLEEP_SLICE_MS,
            NativeVideoMath.computeFramePacing(framePtsUs = 5_000_000L, masterClockUs = 1_000_000L, playbackSpeed = 1.0f),
        )
        // Speed scaling shortens sleep time at 2x speed
        assertEquals(20L, NativeVideoMath.computeFramePacing(framePtsUs = 1_040_000L, masterClockUs = 1_000_000L, playbackSpeed = 2.0f))
    }

    @Test
    fun `preferred codec selector orders hardware and software codecs accurately`() {
        assertNull(NativeVideoMath.selectPreferredCodec(emptyList(), preferSoftware = false))
        val candidates = listOf(
            "c2.android.avc.decoder" to true,
            "c2.qti.avc.decoder" to false,
        )
        assertEquals("c2.qti.avc.decoder", NativeVideoMath.selectPreferredCodec(candidates, preferSoftware = false)?.first)
        assertEquals("c2.android.avc.decoder", NativeVideoMath.selectPreferredCodec(candidates, preferSoftware = true)?.first)

        assertTrue(MediaPlayerLogic.isSoftwareCodecName("OMX.google.h264.decoder"))
        assertTrue(MediaPlayerLogic.isSoftwareCodecName("c2.android.hevc.decoder"))
        assertFalse(MediaPlayerLogic.isSoftwareCodecName("c2.qti.hevc.decoder"))
    }

    @Test
    fun `display dimensions honor rotation and pixel aspect ratio`() {
        assertEquals(1920 to 1080, MediaPlayerLogic.computeDisplayDimensions(1920, 1080, 0, 1f))
        assertEquals(1080 to 1920, MediaPlayerLogic.computeDisplayDimensions(1920, 1080, 90, 1f))
        assertEquals(1080 to 1920, MediaPlayerLogic.computeDisplayDimensions(1920, 1080, 270, 1f))
        // Anamorphic 1440x1080 with PAR 4/3 -> 1920x1080
        assertEquals(1920 to 1080, MediaPlayerLogic.computeDisplayDimensions(1440, 1080, 0, 4f / 3f))
        assertEquals(0 to 0, MediaPlayerLogic.computeDisplayDimensions(0, 1080, 0, 1f))
    }

    @Test
    fun `network retry policy and bitrate formatter behave deterministically`() {
        assertTrue(MediaPlayerLogic.shouldAutoRetryNetworkError(retryAttempt = 0, isCodecError = false))
        assertTrue(MediaPlayerLogic.shouldAutoRetryNetworkError(retryAttempt = 1, isCodecError = false))
        assertFalse(MediaPlayerLogic.shouldAutoRetryNetworkError(retryAttempt = 2, isCodecError = false))
        assertFalse(MediaPlayerLogic.shouldAutoRetryNetworkError(retryAttempt = 0, isCodecError = true))
        assertEquals(1_200L, MediaPlayerLogic.retryBackoffMs(0))
        assertEquals(2_800L, MediaPlayerLogic.retryBackoffMs(1))
        assertEquals("500 kbps", MediaPlayerLogic.formatBitrate(500_000))
        assertTrue(MediaPlayerLogic.formatBitrate(12_500_000).endsWith("Mbps"))
    }

    @Test
    fun `image viewer full-res decode sizing and region tile rules avoid unnecessary downscaling and OOM`() {
        // Active image <= 4096 loads CoilSize.ORIGINAL (0)
        assertEquals(0, ImageViewerLogic.selectDecodeDimension(3840, 2160, isActive = true))
        assertEquals(0, ImageViewerLogic.selectDecodeDimension(4096, 3072, isActive = true))
        // Neighbor inactive page stays bounded at 2048
        assertEquals(2048, ImageViewerLogic.selectDecodeDimension(4000, 3000, isActive = false))
        // Huge 48MP image caps base at 4096 and enables BitmapRegionDecoder when zoomed > 1.6x
        assertEquals(4096, ImageViewerLogic.selectDecodeDimension(8000, 6000, isActive = true))
        assertFalse(ImageViewerLogic.needsRegionTileUpgrade(3840, 2160, 3.0f))
        assertFalse(ImageViewerLogic.needsRegionTileUpgrade(8000, 6000, 1.2f))
        assertTrue(ImageViewerLogic.needsRegionTileUpgrade(8000, 6000, 2.2f))
        assertEquals(1, ImageViewerLogic.computeSampleSize(2400, 1600, 2400))
        assertEquals(2, ImageViewerLogic.computeSampleSize(5000, 3000, 2400))
    }
}
