/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Mesin pemutar audio Media3 ExoPlayer khusus tab Musik: lengkap sama Equalizer 5-band & BassBoost bawaan Android SDK, preset speed/pitch (Normal/Slowed/Sped Up/Nightcore/Daycore), sleep timer otomatis, dan downloader audio offline ke filesDir/music_offline.
 */

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

interface MusicPlayerCallback {
    fun onStateChanged(isPlaying: Boolean, isBuffering: Boolean)
    fun onTrackEnded()
    fun onError(message: String)
    fun onAudioSessionReady(bandFreqsHz: List<Int>)
}

class MusicPlaybackEngine(
    private val context: Context,
    private val callback: MusicPlayerCallback,
) {
    private var player: ExoPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var pendingEqEnabled = false
    private var pendingBandLevelsDb = listOf(0, 0, 0, 0, 0)
    private var pendingBassStrength = 0
    private var pendingFxPreset = AudioFxPreset.NORMAL

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val p = ExoPlayer.Builder(context)
            .setAudioAttributes(attrs, true)
            .build()
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> callback.onStateChanged(p.isPlaying, true)
                    Player.STATE_READY -> {
                        attachAudioFxIfNeeded(p.audioSessionId)
                        callback.onStateChanged(p.isPlaying, false)
                    }
                    Player.STATE_ENDED -> callback.onTrackEnded()
                    Player.STATE_IDLE -> callback.onStateChanged(false, false)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                callback.onStateChanged(isPlaying, p.playbackState == Player.STATE_BUFFERING)
            }

            override fun onPlayerError(error: PlaybackException) {
                callback.onError(error.message ?: "Playback error")
            }
        })
        p.playbackParameters = PlaybackParameters(pendingFxPreset.speed, pendingFxPreset.pitch)
        player = p
        return p
    }

    private fun attachAudioFxIfNeeded(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == attachedSessionId) return
        attachedSessionId = sessionId
        releaseAudioFx()
        runCatching {
            val eq = Equalizer(0, sessionId).apply { enabled = pendingEqEnabled }
            equalizer = eq
            val bands = eq.numberOfBands.toInt().coerceAtMost(5)
            val freqs = (0 until bands).map { idx -> eq.getCenterFreq(idx.toShort()) / 1000 }
            callback.onAudioSessionReady(freqs)
            applyEqualizerLevels(pendingEqEnabled, pendingBandLevelsDb)
        }
        runCatching {
            val bb = BassBoost(0, sessionId).apply {
                enabled = pendingEqEnabled && pendingBassStrength > 0
                if (strengthSupported) setStrength(pendingBassStrength.coerceIn(0, 1000).toShort())
            }
            bassBoost = bb
        }
    }

    fun playRemote(
        url: String,
        userAgent: String,
        headers: Map<String, String> = emptyMap(),
    ) {
        val p = ensurePlayer()
        val factory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(20_000)
        if (headers.isNotEmpty()) {
            factory.setDefaultRequestProperties(headers)
        }
        val source = ProgressiveMediaSource.Factory(factory)
            .createMediaSource(MediaItem.fromUri(Uri.parse(url)))
        p.setMediaSource(source)
        p.playbackParameters = PlaybackParameters(pendingFxPreset.speed, pendingFxPreset.pitch)
        p.prepare()
        p.playWhenReady = true
    }

    fun playLocal(file: File) {
        val p = ensurePlayer()
        p.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        p.playbackParameters = PlaybackParameters(pendingFxPreset.speed, pendingFxPreset.pitch)
        p.prepare()
        p.playWhenReady = true
    }

    fun togglePlayPause() {
        val p = player ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun pause() {
        player?.pause()
    }

    fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun currentPositionMs(): Long = player?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun durationMs(): Long = player?.duration?.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L

    fun applyFxPreset(preset: AudioFxPreset) {
        pendingFxPreset = preset
        player?.playbackParameters = PlaybackParameters(preset.speed, preset.pitch)
    }

    fun applyEqualizer(enabled: Boolean, levelsDb: List<Int>, bassStrength: Int) {
        pendingEqEnabled = enabled
        pendingBandLevelsDb = levelsDb
        pendingBassStrength = bassStrength
        applyEqualizerLevels(enabled, levelsDb)
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = enabled && bassStrength > 0
                if (bb.strengthSupported) bb.setStrength(bassStrength.coerceIn(0, 1000).toShort())
            }
        }
    }

    private fun applyEqualizerLevels(enabled: Boolean, levelsDb: List<Int>) {
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = enabled
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                val count = eq.numberOfBands.toInt()
                for (i in 0 until count) {
                    val db = levelsDb.getOrElse(i) { 0 }
                    val mb = (db * 100).coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(i.toShort(), mb)
                }
            }
        }
    }

    suspend fun downloadToFile(
        url: String,
        userAgent: String,
        target: File,
        headers: Map<String, String> = emptyMap(),
    ): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                target.parentFile?.mkdirs()
                val tmp = File(target.parentFile, "${target.name}.part")
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", userAgent)
                    headers.forEach { (k, v) -> setRequestProperty(k, v) }
                }
                try {
                    if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                    conn.inputStream.use { input ->
                        tmp.outputStream().use { output -> input.copyTo(output, bufferSize = 32 * 1024) }
                    }
                } finally {
                    conn.disconnect()
                }
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                target
            }
        }

    private fun releaseAudioFx() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }

    fun release() {
        releaseAudioFx()
        runCatching { player?.release() }
        player = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }
}
