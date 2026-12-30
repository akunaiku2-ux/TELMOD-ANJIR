/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * State dan helper murni buat InAppMediaPlayer: aturan wajib mulai di portrait dulu, auto-fill buat video vertikal (height > width), toggle fullscreen landscape, mode rasio Fit/Fill/Zoom/16:9, format timestamp tabular-nums, serta clamp seek double-tap.
 */

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Immutable

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

enum class VideoAspectMode(val labelEn: String, val labelId: String) {
    FIT("Fit", "Pas"),
    FILL("Fill", "Penuh"),
    ZOOM("Zoom", "Perbesar"),
    RATIO_16_9("16:9", "16:9"),
}

@Immutable
data class PlayerTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean,
)

@Immutable
data class PlayerUiRules(
    val isPortraitVideo: Boolean = false,
    val isLandscapeFullscreen: Boolean = false,
    val aspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val playbackSpeed: Float = 1.0f,
    val isLocked: Boolean = false,
    val isLooping: Boolean = false,
    val externalIntentTriggeredAutomatically: Boolean = false,
)

object MediaPlayerLogic {
    val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    /** Player always starts in portrait first regardless of video aspect ratio. */
    fun initialRules(videoWidth: Int, videoHeight: Int): PlayerUiRules {
        val portrait = videoHeight > videoWidth && videoHeight > 0
        return PlayerUiRules(
            isPortraitVideo = portrait,
            isLandscapeFullscreen = false,
            aspectMode = if (portrait) VideoAspectMode.ZOOM else VideoAspectMode.FIT,
            externalIntentTriggeredAutomatically = false,
        )
    }

    fun onVideoSizeKnown(current: PlayerUiRules, width: Int, height: Int, userChangedAspect: Boolean): PlayerUiRules {
        val portrait = height > width && height > 0
        return current.copy(
            isPortraitVideo = portrait,
            aspectMode = if (userChangedAspect) current.aspectMode else if (portrait) VideoAspectMode.ZOOM else VideoAspectMode.FIT,
        )
    }

    fun toggleLandscapeFullscreen(current: PlayerUiRules): PlayerUiRules =
        current.copy(isLandscapeFullscreen = !current.isLandscapeFullscreen)

    fun cycleAspectMode(current: VideoAspectMode): VideoAspectMode {
        val values = VideoAspectMode.entries
        return values[(current.ordinal + 1) % values.size]
    }

    fun clampSeekPosition(currentMs: Long, deltaMs: Long, durationMs: Long): Long {
        val target = currentMs + deltaMs
        return if (durationMs > 0L) target.coerceIn(0L, durationMs) else target.coerceAtLeast(0L)
    }

    fun formatDurationMs(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L)) / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    fun formatDeltaMs(deltaMs: Long): String {
        val sign = if (deltaMs >= 0L) "+" else "-"
        val abs = kotlin.math.abs(deltaMs)
        return "$sign${formatDurationMs(abs)}"
    }

    fun isSoftwareCodecName(codecName: String): Boolean {
        val lower = codecName.lowercase()
        return lower.startsWith("omx.google.") ||
            lower.startsWith("c2.android.") ||
            lower.contains(".sw.") ||
            lower.contains(".google.") ||
            lower.contains("ffmpeg") ||
            lower.contains("dav1d") ||
            lower.contains("libvpx")
    }

    fun computeDisplayDimensions(
        encodedWidth: Int,
        encodedHeight: Int,
        rotationDeg: Int,
        pixelWidthHeightRatio: Float = 1f,
    ): Pair<Int, Int> {
        if (encodedWidth <= 0 || encodedHeight <= 0) return 0 to 0
        val safePar = if (pixelWidthHeightRatio.isFinite() && pixelWidthHeightRatio > 0.1f) pixelWidthHeightRatio else 1f
        val parWidth = (encodedWidth * safePar).toInt().coerceAtLeast(1)
        val normRot = ((rotationDeg % 360) + 360) % 360
        return if (normRot == 90 || normRot == 270) {
            encodedHeight to parWidth
        } else {
            parWidth to encodedHeight
        }
    }

    fun shouldAutoRetryNetworkError(retryAttempt: Int, isCodecError: Boolean, maxRetries: Int = 2): Boolean =
        !isCodecError && retryAttempt < maxRetries

    fun retryBackoffMs(retryAttempt: Int): Long = when (retryAttempt.coerceAtLeast(0)) {
        0 -> 1_200L
        1 -> 2_800L
        else -> 5_000L
    }

    fun formatBitrate(bps: Int): String {
        if (bps <= 0) return ""
        return if (bps >= 1_000_000) {
            "%.1f Mbps".format(bps / 1_000_000f)
        } else {
            "${bps / 1_000} kbps"
        }
    }
}

enum class VideoEngineMode {
    EXO_PLAYER,
    VAULTLINE_NATIVE,
}

@Immutable
data class NativeAudioTrackInfo(
    val extractorTrackIndex: Int,
    val label: String,
    val language: String?,
    val mimeType: String,
    val channels: Int,
    val sampleRateHz: Int,
)

@Immutable
data class StreamTechInfo(
    val engineMode: VideoEngineMode = VideoEngineMode.EXO_PLAYER,
    val videoMime: String = "",
    val videoDecoderName: String = "",
    val videoIsHardware: Boolean? = null,
    val width: Int = 0,
    val height: Int = 0,
    val rawWidth: Int = 0,
    val rawHeight: Int = 0,
    val rotationDeg: Int = 0,
    val fps: Float = 0f,
    val videoBitrateBps: Int = 0,
    val colorInfo: String = "",
    val audioMime: String = "",
    val audioDecoderName: String = "",
    val audioChannels: Int = 0,
    val audioSampleRateHz: Int = 0,
    val warningNote: String? = null,
)

