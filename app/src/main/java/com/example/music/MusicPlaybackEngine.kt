/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Mesin pemutar audio Media3 ExoPlayer 100% native adaptasi Aeri × BitChord: pembaca chunked HTTP Range 1 MiB khusus googlevideo.com yang nolak EOF kosong & loop stall, download offline anti-kepotong di mode ?range=, pemulihan otomatis tombol Play dari STATE_ENDED/STATE_IDLE, pelapor status suppression, EQ 5-band, crossfade equal-power, dan gapless preload.
 */

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class AudioOutputStatus(
    val readout: String,
    val deviceLabel: String,
    val isBuiltInSpeaker: Boolean,
    val usbDevice: AudioDeviceInfo?,
)

interface MusicPlayerCallback {
    fun onStateChanged(isPlaying: Boolean, isBuffering: Boolean)
    fun onTrackEnded()
    fun onError(message: String, httpStatusCode: Int?)
    fun onAudioSessionReady(bandFreqsHz: List<Int>)
}

@OptIn(UnstableApi::class)
class MusicPlaybackEngine(
    private val context: Context,
    private val callback: MusicPlayerCallback,
) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val stereoBalanceProcessor = StereoBalanceAudioProcessor()

    private fun buildAudioAttributes(spatial: Boolean): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
                    setSpatializationBehavior(
                        if (spatial) C.SPATIALIZATION_BEHAVIOR_AUTO else C.SPATIALIZATION_BEHAVIOR_NEVER,
                    )
                }
            }
            .build()

    private var player: ExoPlayer? = null
    private var preloadPlayer: ExoPlayer? = null
    private var preloadedVideoId: String? = null
    private var preloadedSource: LastLoadedSource? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var virtualizer: Virtualizer? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private var pendingEqEnabled = false
    private var pendingBandLevelsDb = listOf(0, 0, 0, 0, 0)
    private var pendingBassStrength = 0
    private var pendingFxPreset = AudioFxPreset.NORMAL
    private var pendingNormalizeVolume = true
    private var pendingDisableLoudnessOnSpeaker = true
    private var pendingLoudnessDb: Float? = null
    private var pendingSkipSilence = false
    private var pendingOutputPrecisionFloat = false
    private var pendingSmartBuffering = false
    private var pendingPreferUsbDac = false
    private var pendingSpatialAudio = false
    private var pendingFadeOutBeforePause = false
    private var masterVolumeScale = 1.0f

    private var lastLoadedSource: LastLoadedSource? = null
    private var crossfadeJob: Job? = null
    private var fadePauseJob: Job? = null
    private var crossfadeDurationSec: Int = 0
    private var isCrossfading: Boolean = false

    private sealed interface LastLoadedSource {
        data class Remote(
            val url: String,
            val userAgent: String,
            val headers: Map<String, String>,
            val contentLengthHint: Long,
            val mimeTypeHint: String?,
            val useQueryRange: Boolean,
            val sourceClient: String = "",
        ) : LastLoadedSource

        data class Local(val uri: Uri) : LastLoadedSource
    }

    @OptIn(UnstableApi::class)
    private fun buildExoPlayer(primary: Boolean): ExoPlayer {
        val minBuf = if (pendingSmartBuffering) 30_000 else 15_000
        val maxBuf = if (pendingSmartBuffering) 120_000 else 60_000
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                minBuf,
                maxBuf,
                1_000,
                2_000,
            )
            .build()
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(pendingOutputPrecisionFloat)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(stereoBalanceProcessor))
                .build()
        }
        return ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(buildAudioAttributes(pendingSpatialAudio), primary)
            .setHandleAudioBecomingNoisy(primary)
            .setLoadControl(loadControl)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                addListener(createPlayerListener(this))
                playbackParameters = PlaybackParameters(pendingFxPreset.speed, pendingFxPreset.pitch)
                skipSilenceEnabled = pendingSkipSilence
                if (primary) {
                    applyPreferredOutputDeviceTo(this)
                }
            }
    }

    private fun createPlayerListener(target: ExoPlayer): Player.Listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (target !== player) return
            when (playbackState) {
                Player.STATE_BUFFERING -> callback.onStateChanged(target.isPlaying, true)
                Player.STATE_READY -> {
                    attachAudioFxIfNeeded(target.audioSessionId)
                    callback.onStateChanged(target.isPlaying, false)
                }
                Player.STATE_ENDED -> {
                    if (!isCrossfading) callback.onTrackEnded()
                }
                Player.STATE_IDLE -> {
                    // Media kosong = bukan "paused karena user": jangan paksa UI berhenti.
                    // Dulu idle sesaat setelah rebuild/seek menimpa isPlaying jadi false.
                    if (target.mediaItemCount == 0) return
                    callback.onStateChanged(false, false)
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (target !== player) return
            callback.onStateChanged(isPlaying, target.playbackState == Player.STATE_BUFFERING)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (target !== player) return
            if (target.mediaItemCount == 0 && lastLoadedSource == null) return
            callback.onStateChanged(target.isPlaying, target.playbackState == Player.STATE_BUFFERING)
        }

        override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
            if (target !== player) return
            if (target.mediaItemCount == 0 && lastLoadedSource == null) return
            callback.onStateChanged(target.isPlaying, target.playbackState == Player.STATE_BUFFERING)
        }

        override fun onPlayerError(error: PlaybackException) {
            if (target !== player) return
            val httpCode = extractHttpStatusCode(error)
            callback.onError(error.message ?: "Playback error", httpCode)
        }
    }

    @OptIn(UnstableApi::class)
    private fun extractHttpStatusCode(error: PlaybackException): Int? {
        var cur: Throwable? = error
        while (cur != null) {
            if (cur is HttpDataSource.InvalidResponseCodeException) {
                return cur.responseCode
            }
            val msg = cur.message.orEmpty()
            val m = Regex("(?:Response code:|HTTP)\\s*(\\d{3})", RegexOption.IGNORE_CASE).find(msg)
            if (m != null) return m.groupValues[1].toIntOrNull()
            cur = cur.cause
        }
        return null
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val p = buildExoPlayer(primary = true)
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
        runCatching {
            val virt = Virtualizer(0, sessionId).apply {
                enabled = pendingSpatialAudio
                if (strengthSupported) setStrength(if (pendingSpatialAudio) 650 else 0)
            }
            virtualizer = virt
        }
        runCatching {
            loudnessEnhancer = LoudnessEnhancer(sessionId)
            applyLoudnessNormalization()
        }
    }

    fun getOutputStatus(): AudioOutputStatus {
        val devices = runCatching { audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty() }.getOrDefault(emptyArray())
        val usbDevice = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val btDevice = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET || it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }
        val wiredDevice = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }
        val activeDevice = when {
            pendingPreferUsbDac && usbDevice != null -> usbDevice
            btDevice != null -> btDevice
            wiredDevice != null -> wiredDevice
            usbDevice != null -> usbDevice
            else -> null
        }
        val isBuiltInSpeaker = activeDevice == null
        val deviceLabel = when {
            activeDevice == null -> Build.MODEL ?: "Speaker"
            activeDevice === usbDevice -> activeDevice.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB DAC"
            else -> activeDevice.productName?.toString()?.takeIf { it.isNotBlank() } ?: Build.MODEL ?: "Audio"
        }
        val sampleRateHz = getAudioDecoderStats()?.first?.takeIf { it > 0 }
            ?: runCatching { audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() }.getOrNull()
            ?: 48_000
        val khz = String.format(java.util.Locale.US, "%.1f kHz", sampleRateHz / 1000.0)
        val precision = if (pendingOutputPrecisionFloat) "32-bit float" else "16-bit PCM"
        val readout = "AudioTrack · $deviceLabel · $khz · $precision"
        return AudioOutputStatus(
            readout = readout,
            deviceLabel = deviceLabel,
            isBuiltInSpeaker = isBuiltInSpeaker,
            usbDevice = usbDevice,
        )
    }

    @OptIn(UnstableApi::class)
    private fun applyPreferredOutputDeviceTo(target: ExoPlayer?) {
        target ?: return
        runCatching {
            val status = getOutputStatus()
            target.setPreferredAudioDevice(if (pendingPreferUsbDac) status.usbDevice else null)
        }
    }

    fun refreshAudioOutputDevice(): AudioOutputStatus {
        applyPreferredOutputDeviceTo(player)
        applyLoudnessNormalization()
        return getOutputStatus()
    }

    private fun applyLoudnessNormalization() {
        val le = loudnessEnhancer ?: return
        val db = pendingLoudnessDb
        val speakerBypass = pendingDisableLoudnessOnSpeaker && getOutputStatus().isBuiltInSpeaker
        runCatching {
            if (pendingNormalizeVolume && !speakerBypass && db != null && db.isFinite()) {
                // Sama persis dengan BitChord loudnessGainMb: gainMb = -loudnessDb*100,
                // dibatasi [-1500, +300] milibel (maks boost +3 dB, maks potong -15 dB).
                // Formula lama (-db-1 clamp +-6 dB) nge-boost nyaris semua lagu sampai +6 dB.
                val gainMb = (-db * 100f).roundToInt().coerceIn(-1500, 300)
                le.setTargetGain(gainMb)
                le.enabled = gainMb != 0
            } else {
                le.setTargetGain(0)
                le.enabled = false
            }
        }
    }

    fun setNormalizeVolume(enabled: Boolean) {
        pendingNormalizeVolume = enabled
        applyLoudnessNormalization()
    }

    fun setDisableLoudnessOnSpeaker(enabled: Boolean) {
        pendingDisableLoudnessOnSpeaker = enabled
        applyLoudnessNormalization()
    }

    fun setTrackLoudnessDb(loudnessDb: Float?) {
        pendingLoudnessDb = loudnessDb
        applyLoudnessNormalization()
    }

    fun setSkipSilence(enabled: Boolean) {
        pendingSkipSilence = enabled
        player?.skipSilenceEnabled = enabled
        preloadPlayer?.skipSilenceEnabled = enabled
    }

    fun setOutputPrecisionFloat(enabled: Boolean) {
        if (pendingOutputPrecisionFloat == enabled) return
        pendingOutputPrecisionFloat = enabled
        rebuildPlayerPreservingState()
    }

    fun setSmartTrackBuffering(enabled: Boolean) {
        if (pendingSmartBuffering == enabled) return
        pendingSmartBuffering = enabled
        rebuildPlayerPreservingState()
    }

    fun setPreferUsbDac(enabled: Boolean) {
        pendingPreferUsbDac = enabled
        applyPreferredOutputDeviceTo(player)
        applyLoudnessNormalization()
    }

    fun setStereoBalance(balance: Float) {
        stereoBalanceProcessor.balance = balance.coerceIn(-1f, 1f)
    }

    fun setSpatialAudio(enabled: Boolean) {
        pendingSpatialAudio = enabled
        runCatching {
            virtualizer?.let { virt ->
                virt.enabled = enabled
                if (virt.strengthSupported) virt.setStrength(if (enabled) 650 else 0)
            }
        }
        runCatching {
            player?.setAudioAttributes(buildAudioAttributes(enabled), true)
        }
    }

    fun setFadeOutBeforePause(enabled: Boolean) {
        pendingFadeOutBeforePause = enabled
    }

    private fun rebuildPlayerPreservingState() {
        val old = player ?: return
        val source = lastLoadedSource ?: return
        val pos = old.currentPosition.coerceAtLeast(0L)
        val wasPlaying = old.playWhenReady && old.playbackState != Player.STATE_IDLE
        crossfadeJob?.cancel()
        fadePauseJob?.cancel()
        isCrossfading = false
        releasePreload()
        releaseAudioFx()
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        runCatching { old.release() }
        val next = buildExoPlayer(primary = true)
        player = next
        next.volume = masterVolumeScale
        when (source) {
            is LastLoadedSource.Remote -> {
                next.setMediaSource(
                    buildHttpSource(
                        source.url,
                        source.userAgent,
                        source.headers,
                        source.contentLengthHint,
                        source.mimeTypeHint,
                        source.useQueryRange,
                        source.sourceClient,
                    ),
                )
            }
            is LastLoadedSource.Local -> next.setMediaItem(MediaItem.fromUri(source.uri))
        }
        if (pos > 0L) next.seekTo(pos)
        next.prepare()
        next.playWhenReady = wasPlaying
    }

    fun setVolumeScale(scale: Float) {
        masterVolumeScale = scale.coerceIn(0f, 1f)
        if (!isCrossfading) {
            player?.volume = masterVolumeScale
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        crossfadeDurationSec = seconds.coerceIn(0, 12)
    }

    fun isPreloadedFor(videoId: String): Boolean = preloadedVideoId == videoId && preloadPlayer != null

    fun preloadRemote(
        videoId: String,
        url: String,
        userAgent: String,
        headers: Map<String, String> = emptyMap(),
        contentLengthHint: Long = -1L,
        mimeTypeHint: String? = null,
        useQueryRange: Boolean = false,
        sourceClient: String = "",
    ) {
        if (preloadedVideoId == videoId && preloadPlayer != null) return
        releasePreload()
        val p = buildExoPlayer(primary = false)
        val source = buildHttpSource(url, userAgent, headers, contentLengthHint, mimeTypeHint, useQueryRange, sourceClient)
        p.volume = 0f
        p.setMediaSource(source)
        p.playWhenReady = false
        p.prepare()
        preloadPlayer = p
        preloadedVideoId = videoId
        preloadedSource = LastLoadedSource.Remote(url, userAgent, headers, contentLengthHint, mimeTypeHint, useQueryRange, sourceClient)
    }

    fun preloadLocal(videoId: String, uri: Uri) {
        if (preloadedVideoId == videoId && preloadPlayer != null) return
        releasePreload()
        val p = buildExoPlayer(primary = false)
        p.volume = 0f
        p.setMediaItem(MediaItem.fromUri(uri))
        p.playWhenReady = false
        p.prepare()
        preloadPlayer = p
        preloadedVideoId = videoId
        preloadedSource = LastLoadedSource.Local(uri)
    }

    fun promotePreloadedIfMatches(videoId: String, crossfadeSec: Int = crossfadeDurationSec): Boolean {
        val next = preloadPlayer ?: return false
        if (preloadedVideoId != videoId) return false
        val old = player
        player = next
        lastLoadedSource = preloadedSource
        preloadPlayer = null
        preloadedVideoId = null
        preloadedSource = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        next.setAudioAttributes(buildAudioAttributes(pendingSpatialAudio), true)
        applyPreferredOutputDeviceTo(next)
        next.playbackParameters = PlaybackParameters(pendingFxPreset.speed, pendingFxPreset.pitch)
        next.skipSilenceEnabled = pendingSkipSilence

        if (old != null && old.isPlaying && crossfadeSec > 0) {
            runEqualPowerCrossfade(old, next, crossfadeSec)
        } else {
            crossfadeJob?.cancel()
            isCrossfading = false
            next.volume = masterVolumeScale
            next.play()
            runCatching {
                old?.stop()
                old?.release()
            }
        }
        attachAudioFxIfNeeded(next.audioSessionId)
        return true
    }

    private fun runEqualPowerCrossfade(outgoing: ExoPlayer, incoming: ExoPlayer, seconds: Int) {
        crossfadeJob?.cancel()
        isCrossfading = true
        // Pemain lama melepas handle audio-focus: dua player sama-sama handle fokus
        // bikin incoming yang baru play memicu outgoing kena transient loss di tengah fade.
        runCatching { outgoing.setAudioAttributes(buildAudioAttributes(pendingSpatialAudio), false) }
        val durationMs = (seconds.coerceIn(1, 12) * 1000L)
        incoming.volume = 0f
        incoming.play()
        crossfadeJob = engineScope.launch {
            try {
                val steps = (durationMs / 60L).toInt().coerceAtLeast(10)
                val stepDelay = durationMs / steps
                for (i in 1..steps) {
                    val t = (i.toFloat() / steps.toFloat()).coerceIn(0f, 1f)
                    val angle = t * (Math.PI / 2.0)
                    outgoing.volume = (cos(angle).toFloat() * masterVolumeScale).coerceIn(0f, 1f)
                    incoming.volume = (sin(angle).toFloat() * masterVolumeScale).coerceIn(0f, 1f)
                    delay(stepDelay)
                }
                incoming.volume = masterVolumeScale
            } finally {
                runCatching {
                    outgoing.stop()
                    outgoing.release()
                }
                isCrossfading = false
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildHttpSource(
        url: String,
        userAgent: String,
        headers: Map<String, String>,
        contentLengthHint: Long,
        mimeTypeHint: String?,
        useQueryRange: Boolean,
        sourceClient: String = "",
    ): ProgressiveMediaSource {
        val mergedHeaders = LinkedHashMap<String, String>().apply {
            put("Accept", "*/*")
            put("Accept-Encoding", "identity")
            putAll(headers)
        }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setAllowCrossProtocolRedirects(false)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(20_000)
            .setDefaultRequestProperties(mergedHeaders)
        val dataSourceFactory = DataSource.Factory {
            ChunkedGoogleVideoDataSource(httpFactory, contentLengthHint, useQueryRange, sourceClient)
        }
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
        val cleanMime = mimeTypeHint
            ?.substringBefore(';')
            ?.trim()
            ?.takeIf { it.startsWith("audio/", ignoreCase = true) }
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(url))
            .apply { if (cleanMime != null) setMimeType(cleanMime) }
            .build()
        return ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
            .createMediaSource(mediaItem)
    }

    fun playRemote(
        url: String,
        userAgent: String,
        headers: Map<String, String> = emptyMap(),
        startPositionMs: Long = 0L,
        allowCrossfadeOnSkip: Boolean = false,
        contentLengthHint: Long = -1L,
        mimeTypeHint: String? = null,
        useQueryRange: Boolean = false,
        sourceClient: String = "",
    ) {
        val old = player
        lastLoadedSource = LastLoadedSource.Remote(url, userAgent, headers, contentLengthHint, mimeTypeHint, useQueryRange, sourceClient)
        fadePauseJob?.cancel()
        val source = buildHttpSource(url, userAgent, headers, contentLengthHint, mimeTypeHint, useQueryRange, sourceClient)
        if (allowCrossfadeOnSkip && old != null && old.isPlaying && crossfadeDurationSec > 0) {
            val next = buildExoPlayer(primary = true)
            next.setMediaSource(source)
            if (startPositionMs > 0L) next.seekTo(startPositionMs)
            next.prepare()
            player = next
            attachedSessionId = C.AUDIO_SESSION_ID_UNSET
            runEqualPowerCrossfade(old, next, crossfadeDurationSec.coerceAtMost(4))
            return
        }
        crossfadeJob?.cancel()
        isCrossfading = false
        val p = ensurePlayer()
        p.volume = masterVolumeScale
        p.setMediaSource(source)
        p.playbackParameters = PlaybackParameters(pendingFxPreset.speed, pendingFxPreset.pitch)
        p.skipSilenceEnabled = pendingSkipSilence
        if (startPositionMs > 0L) p.seekTo(startPositionMs)
        p.prepare()
        p.playWhenReady = true
    }

    fun playLocal(file: File, allowCrossfadeOnSkip: Boolean = false) {
        playUri(Uri.fromFile(file), allowCrossfadeOnSkip = allowCrossfadeOnSkip)
    }

    fun playUri(uri: Uri, allowCrossfadeOnSkip: Boolean = false) {
        val old = player
        lastLoadedSource = LastLoadedSource.Local(uri)
        fadePauseJob?.cancel()
        if (allowCrossfadeOnSkip && old != null && old.isPlaying && crossfadeDurationSec > 0) {
            val next = buildExoPlayer(primary = true)
            next.setMediaItem(MediaItem.fromUri(uri))
            next.prepare()
            player = next
            attachedSessionId = C.AUDIO_SESSION_ID_UNSET
            runEqualPowerCrossfade(old, next, crossfadeDurationSec.coerceAtMost(4))
            return
        }
        crossfadeJob?.cancel()
        isCrossfading = false
        val p = ensurePlayer()
        p.volume = masterVolumeScale
        p.setMediaItem(MediaItem.fromUri(uri))
        p.playbackParameters = PlaybackParameters(pendingFxPreset.speed, pendingFxPreset.pitch)
        p.skipSilenceEnabled = pendingSkipSilence
        p.prepare()
        p.playWhenReady = true
    }

    fun hasPlayableMedia(): Boolean = player?.let {
        it.mediaItemCount > 0 && it.playerError == null
    } == true

    fun togglePlayPause(): Boolean {
        val p = player ?: return false
        return if (p.isPlaying) {
            pause()
            true
        } else {
            play()
        }
    }

    fun play(): Boolean {
        fadePauseJob?.cancel()
        fadePauseJob = null
        val p = player ?: return false
        if (p.mediaItemCount == 0 || p.playerError != null) return false
        if (!isCrossfading) p.volume = masterVolumeScale
        when (p.playbackState) {
            Player.STATE_ENDED -> p.seekTo(0L)
            Player.STATE_IDLE -> p.prepare()
            else -> Unit
        }
        p.play()
        return true
    }

    fun pause() {
        val p = player ?: return
        if (pendingFadeOutBeforePause && p.isPlaying && !isCrossfading) {
            fadePauseJob?.cancel()
            val startVol = p.volume.coerceIn(0f, 1f)
            fadePauseJob = engineScope.launch {
                try {
                    val steps = 12
                    val stepDelay = 50L // ~600 ms smooth fade out
                    for (i in 1..steps) {
                        if (player !== p) break
                        val factor = 1f - (i.toFloat() / steps.toFloat())
                        p.volume = (startVol * factor).coerceIn(0f, 1f)
                        delay(stepDelay)
                    }
                    // Track bisa saja diganti di tengah fade: pause hanya player yang masih aktif.
                    if (player === p) p.pause()
                } finally {
                    if (player === p) p.volume = masterVolumeScale
                    fadePauseJob = null
                }
            }
        } else {
            fadePauseJob?.cancel()
            fadePauseJob = null
            p.pause()
        }
    }

    fun stopAndClear() {
        crossfadeJob?.cancel()
        fadePauseJob?.cancel()
        fadePauseJob = null
        isCrossfading = false
        lastLoadedSource = null
        releasePreload()
        player?.let { p ->
            runCatching {
                p.playWhenReady = false
                p.stop()
                p.clearMediaItems()
                p.volume = masterVolumeScale
            }
        }
    }

    fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun currentPositionMs(): Long = player?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun durationMs(): Long = player?.duration?.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L

    @OptIn(UnstableApi::class)
    fun getAudioDecoderStats(): Triple<Int, Int, Int>? {
        val fmt = player?.audioFormat ?: return null
        return Triple(
            fmt.sampleRate.takeIf { it > 0 } ?: 0,
            fmt.channelCount.takeIf { it > 0 } ?: 0,
            fmt.bitrate.takeIf { it > 0 } ?: 0,
        )
    }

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
        contentLengthHint: Long = -1L,
        useQueryRange: Boolean = false,
        sourceClient: String = "",
    ): Result<File> =
        withContext(Dispatchers.IO) {
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${target.name}.part")
            runCatching {
                val isGoogleVideo = url.contains("googlevideo.com", ignoreCase = true)
                if (isGoogleVideo && (useQueryRange || contentLengthHint > 0L)) {
                    downloadChunked(url, userAgent, tmp, headers, contentLengthHint, useQueryRange, sourceClient)
                } else {
                    try {
                        downloadSingleGet(url, userAgent, tmp, headers)
                    } catch (e: IllegalStateException) {
                        if (isGoogleVideo && (e.message?.contains("403") == true || e.message?.contains("416") == true)) {
                            downloadChunked(url, userAgent, tmp, headers, contentLengthHint, useQueryRange = true, sourceClient = sourceClient)
                        } else {
                            throw e
                        }
                    }
                }
                if (tmp.length() < 4096L) {
                    error("Downloaded file too small")
                }
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                target
            }.onFailure {
                runCatching { if (tmp.exists()) tmp.delete() }
            }
        }

    private suspend fun downloadSingleGet(
        url: String,
        userAgent: String,
        tmp: File,
        headers: Map<String, String>,
    ) {
        require(url.startsWith("https://", ignoreCase = true)) { "Only HTTPS downloads are allowed" }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Accept-Encoding", "identity")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val ct = conn.contentType.orEmpty().lowercase(java.util.Locale.US)
            if (ct.contains("text/html") || ct.contains("application/json")) {
                error("Unexpected content type: $ct")
            }
            val expectedLen = conn.contentLengthLong
            conn.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                    }
                }
            }
            if (expectedLen > 0L && tmp.length() < (expectedLen * 95L) / 100L) {
                error("Incomplete download (${tmp.length()}/$expectedLen bytes)")
            }
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun downloadChunked(
        url: String,
        userAgent: String,
        tmp: File,
        headers: Map<String, String>,
        contentLengthHint: Long,
        useQueryRange: Boolean,
        sourceClient: String = "",
    ) {
        require(url.startsWith("https://", ignoreCase = true)) { "Only HTTPS downloads are allowed" }
        // Sama kayak playback (ChunkedGoogleVideoDataSource): jendela 512 KiB buat
        // klien VR/TV, 1 MiB buat lainnya — jangan hardcode 1 MiB buat semua unduhan.
        val chunkSize = if (isNarrowRangeSourceClient(sourceClient)) {
            512L * 1024L
        } else {
            1024L * 1024L
        }
        var offset = 0L
        var total = contentLengthHint
        var queryMode = useQueryRange
        var stripOriginReferer = false
        val buf = ByteArray(32 * 1024)
        tmp.outputStream().use { out ->
            while (true) {
                currentCoroutineContext().ensureActive()
                if (total > 0L && offset >= total) break
                val end = if (total > 0L) minOf(offset + chunkSize - 1L, total - 1L) else offset + chunkSize - 1L
                val requestedLen = end - offset + 1L
                val reqUrl = if (queryMode) {
                    val sep = if (url.contains('?')) "&" else "?"
                    "$url${sep}range=$offset-$end"
                } else {
                    url
                }
                val conn = (URL(reqUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Accept", "*/*")
                    setRequestProperty("Accept-Encoding", "identity")
                    headers.forEach { (k, v) ->
                        if (k.equals("Range", ignoreCase = true)) return@forEach
                        if (stripOriginReferer && (k.equals("Origin", ignoreCase = true) || k.equals("Referer", ignoreCase = true))) {
                            return@forEach
                        }
                        setRequestProperty(k, v)
                    }
                    if (!queryMode) {
                        setRequestProperty("Range", "bytes=$offset-$end")
                    }
                }
                try {
                    val code = conn.responseCode
                    if (code == 416) break
                    if (code == 403 && offset == 0L) {
                        if (!queryMode) {
                            queryMode = true
                            continue
                        }
                        val hasOriginOrReferer = headers.keys.any {
                            it.equals("Origin", ignoreCase = true) || it.equals("Referer", ignoreCase = true)
                        }
                        if (!stripOriginReferer && hasOriginOrReferer) {
                            stripOriginReferer = true
                            continue
                        }
                    }
                    if (code !in listOf(200, 206)) error("HTTP $code")
                    val ct = conn.contentType.orEmpty().lowercase(java.util.Locale.US)
                    if (ct.contains("text/html") || ct.contains("application/json")) {
                        error("Unexpected content type: $ct")
                    }
                    val cr = conn.getHeaderField("Content-Range")
                    if (cr != null) {
                        // "bytes START-END/TOTAL": verifikasi body memang mulai di offset kita.
                        val rangePart = cr.substringAfter(' ', "").substringBefore('/')
                        val startPart = rangePart.substringBefore('-').trim().toLongOrNull()
                        if (startPart != null && startPart != offset) {
                            if (!queryMode && startPart == 0L) {
                                // Server mengabaikan Range header: retry chunk ini via &range=
                                queryMode = true
                                continue
                            }
                            error("Content-Range mismatch: start=$startPart offset=$offset")
                        }
                        if (total <= 0L) {
                            cr.substringAfter('/').trim().toLongOrNull()?.let { total = it }
                        }
                    } else if (offset > 0L && code == 200) {
                        // Range diabaikan, body mulai dari byte 0 — menulisnya di offset > 0
                        // mengkorup file secara permanen (bug lama). Retry via query range;
                        // kalau query mode juga kena 200 penuh, gagal bersih daripada korup.
                        if (!queryMode) {
                            queryMode = true
                            continue
                        }
                        error("Server returned full body for ranged request at offset $offset")
                    }
                    // Batasi tulisan per chunk sesuai requestedLen saat server menghormati range,
                    // supaya body berlebih tidak menggeser offset chunk berikutnya.
                    val chunkCap = if (code == 200 && cr == null) Long.MAX_VALUE else requestedLen
                    var readThisChunk = 0L
                    conn.inputStream.use { input ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val remainingCap = chunkCap - readThisChunk
                            if (remainingCap <= 0L) break
                            val n = input.read(buf, 0, minOf(buf.size.toLong(), remainingCap).toInt())
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            readThisChunk += n
                        }
                    }
                    if (readThisChunk <= 0L) break
                    offset += readThisChunk
                    if (!queryMode && code == 200 && cr == null) break
                    if (readThisChunk < requestedLen && total <= 0L) break
                } finally {
                    conn.disconnect()
                }
            }
        }
        if (total > 0L && tmp.length() < (total * 95L) / 100L) {
            error("Incomplete download (${tmp.length()}/$total bytes)")
        }
    }

    private fun releasePreload() {
        runCatching { preloadPlayer?.release() }
        preloadPlayer = null
        preloadedVideoId = null
        preloadedSource = null
    }

    private fun releaseAudioFx() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }

    fun release() {
        crossfadeJob?.cancel()
        fadePauseJob?.cancel()
        engineScope.cancel()
        releasePreload()
        releaseAudioFx()
        runCatching { player?.release() }
        player = null
        lastLoadedSource = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }
}

/**
 * AudioProcessor stereo L/R balance ringan (pure Kotlin, zero lib) untuk PCM 16-bit & 32-bit float.
 */
@OptIn(UnstableApi::class)
private class StereoBalanceAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var balance: Float = 0f

    // Sisa byte parsial (< 1 frame stereo) ditahan antar queueInput biar frame tidak
    // bergeser: dulu byte ekor dibuang diam-diam dan frame berikutnya mulai miring.
    private var pendingCarry: ByteArray = ByteArray(0)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Mono wajib diterima sebagai pass-through: menolaknya bikin audio sink gagal
        // total buat track mono (balance memang tak relevan buat 1 channel).
        val supported = (inputAudioFormat.channelCount == 1 || inputAudioFormat.channelCount == 2) &&
            (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT)
        return if (supported) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // Gabung sisa frame sebelumnya dengan input kali ini dulu.
        var working: ByteBuffer = inputBuffer
        if (pendingCarry.isNotEmpty()) {
            val merged = ByteArray(pendingCarry.size + inputBuffer.remaining())
            System.arraycopy(pendingCarry, 0, merged, 0, pendingCarry.size)
            val copy = inputBuffer.duplicate()
            copy.get(merged, pendingCarry.size, copy.remaining())
            pendingCarry = ByteArray(0)
            working = ByteBuffer.wrap(merged)
        }
        val remaining = working.remaining()
        if (remaining == 0) return
        val bal = balance.coerceIn(-1f, 1f)
        val out = replaceOutputBuffer(remaining)
        if (abs(bal) < 0.005f) {
            out.put(working)
            out.flip()
            return
        }
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val bytesPerSample = if (isFloat) 4 else 2
        val frameBytes = bytesPerSample * channels
        val usable = remaining - (remaining % frameBytes)
        if (usable < remaining) {
            // Tahan byte ekor parsial buat queueInput berikutnya (bukan dibuang).
            pendingCarry = ByteArray(remaining - usable)
            val pos = working.position()
            working.position(pos + usable)
            working.get(pendingCarry)
            working.position(pos)
        }
        val leftGain = if (bal > 0f) (1f - bal) else 1f
        val rightGain = if (bal < 0f) (1f + bal) else 1f
        working.order(ByteOrder.nativeOrder())
        out.order(ByteOrder.nativeOrder())
        var processed = 0
        if (isFloat) {
            while (processed + frameBytes <= usable) {
                val l = if (channels >= 1) working.float * leftGain else 0f
                if (channels == 1) {
                    out.putFloat(l.coerceIn(-1f, 1f))
                } else {
                    val r = working.float * rightGain
                    out.putFloat(l.coerceIn(-1f, 1f))
                    out.putFloat(r.coerceIn(-1f, 1f))
                }
                processed += frameBytes
            }
        } else {
            while (processed + frameBytes <= usable) {
                if (channels == 1) {
                    val l = (working.short * leftGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    out.putShort(l)
                } else {
                    val l = (working.short * leftGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    val r = (working.short * rightGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    out.putShort(l)
                    out.putShort(r)
                }
                processed += frameBytes
            }
        }
        out.flip()
    }
}

/**
 * Klien yang googlevideo-nya hanya melayani range sempit 512 KiB (BitChord
 * `PlayerClient.rangeBytesFor`): ANDROID_VR termasuk legacy (excludeKey
 * ANDROID_VR_143) dan semua varian TVHTML5_SIMPLY*
 * (TVHTML5_SIMPLY_EMBEDDED_PLAYER). ResolvedStream.source berisi excludeKey
 * spec, bukan clientName — pencocokan exact nama tak pernah kena keduanya,
 * makanya di sini ber-prefix, sama seperti BitChord.
 */
internal fun isNarrowRangeSourceClient(sourceClient: String): Boolean =
    sourceClient == "ANDROID_VR" ||
        sourceClient.startsWith("ANDROID_VR_") ||
        sourceClient.startsWith("TVHTML5_SIMPLY")

/**
 * DataSource HTTP chunked 1 MiB khusus `*.googlevideo.com` biar stream audio
 * nggak ditolak HTTP 403 atau diputus di ~30 detik gara-gara request GET tanpa batas.
 */
@OptIn(UnstableApi::class)
private class ChunkedGoogleVideoDataSource(
    private val httpFactory: DefaultHttpDataSource.Factory,
    private val contentLengthHint: Long,
    private val initialQueryRange: Boolean = false,
    private val sourceClient: String = "",
) : DataSource {
    private val transferListeners = mutableListOf<TransferListener>()
    private var delegate: HttpDataSource? = null
    private var baseDataSpec: DataSpec? = null
    private var chunkedMode = false
    private var stickyQueryRangeMode = initialQueryRange
    private var useQueryRangeMode = initialQueryRange
    private var eofReachedFromServer = false
    private var currentUri: Uri? = null
    private var currentPosition = 0L
    private var requestedEndExclusive = C.LENGTH_UNSET.toLong()
    private var knownTotalLength = C.LENGTH_UNSET.toLong()
    private var currentChunkRequested = 0L
    private var currentChunkBytesRead = 0L
    private var consecutiveEmptyChunks = 0

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners.add(transferListener)
        delegate?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        close()
        val uri = dataSpec.uri
        currentUri = uri
        baseDataSpec = dataSpec
        useQueryRangeMode = stickyQueryRangeMode
        eofReachedFromServer = false
        val host = uri.host.orEmpty()
        val hasExplicitRange = uri.getQueryParameter("range") != null
        chunkedMode = host.endsWith("googlevideo.com", ignoreCase = true) && !hasExplicitRange

        if (!chunkedMode) {
            val d = httpFactory.createDataSource().apply {
                transferListeners.forEach { addTransferListener(it) }
            }
            delegate = d
            return d.open(dataSpec)
        }

        currentPosition = dataSpec.position.coerceAtLeast(0L)
        consecutiveEmptyChunks = 0
        knownTotalLength = contentLengthHint.takeIf { it > 0L } ?: C.LENGTH_UNSET.toLong()
        requestedEndExclusive = if (dataSpec.length != C.LENGTH_UNSET.toLong() && dataSpec.length >= 0L) {
            currentPosition + dataSpec.length
        } else {
            C.LENGTH_UNSET.toLong()
        }

        try {
            openNextChunk(retryOnce = true)
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            if (e.responseCode in listOf(403, 416)) {
                // Tier 2: retry via &range= query param at ANY offset (initial open or seek)
                if (!useQueryRangeMode) {
                    useQueryRangeMode = true
                    stickyQueryRangeMode = true
                    try {
                        openNextChunk(retryOnce = false)
                    } catch (err: Throwable) {
                        if (currentPosition > 0L ||
                            err is java.io.InterruptedIOException ||
                            Thread.currentThread().isInterrupted ||
                            (err is HttpDataSource.InvalidResponseCodeException && err.responseCode in listOf(401, 404, 410))
                        ) {
                            throw err
                        }
                        // Tier 3: plain direct GET only safe from offset 0
                        chunkedMode = false
                        closeDelegateOnly()
                        val d = httpFactory.createDataSource().apply {
                            transferListeners.forEach { addTransferListener(it) }
                        }
                        delegate = d
                        return d.open(dataSpec)
                    }
                } else if (currentPosition == 0L) {
                    chunkedMode = false
                    closeDelegateOnly()
                    val d = httpFactory.createDataSource().apply {
                        transferListeners.forEach { addTransferListener(it) }
                    }
                    delegate = d
                    return d.open(dataSpec)
                } else {
                    throw e
                }
            } else {
                throw e
            }
        }
        return when {
            requestedEndExclusive != C.LENGTH_UNSET.toLong() -> (requestedEndExclusive - currentPosition).coerceAtLeast(0L)
            knownTotalLength != C.LENGTH_UNSET.toLong() -> (knownTotalLength - currentPosition).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }
    }

    private fun openNextChunk(retryOnce: Boolean): Boolean {
        val base = baseDataSpec ?: return false
        if (knownTotalLength != C.LENGTH_UNSET.toLong() && currentPosition >= knownTotalLength) {
            return false
        }
        if (requestedEndExclusive != C.LENGTH_UNSET.toLong() && currentPosition >= requestedEndExclusive) {
            return false
        }
        // BitChord rangeBytesFor: 1 MiB umum, 512 KiB khusus ANDROID_VR/TVHTML5_SIMPLY —
        // server googlevideo buat klien TV/VR itu sensitif sama window range yang kegedean.
        var targetLen = if (isNarrowRangeSourceClient(sourceClient)) {
            SMALL_CHUNK_SIZE_BYTES
        } else {
            CHUNK_SIZE_BYTES
        }
        if (knownTotalLength != C.LENGTH_UNSET.toLong()) {
            targetLen = minOf(targetLen, knownTotalLength - currentPosition)
        }
        if (requestedEndExclusive != C.LENGTH_UNSET.toLong()) {
            targetLen = minOf(targetLen, requestedEndExclusive - currentPosition)
        }
        if (targetLen <= 0L) return false

        val endInclusive = currentPosition + targetLen - 1L
        val chunkSpec = if (useQueryRangeMode) {
            val rangedUri = base.uri.buildUpon()
                .appendQueryParameter("range", "$currentPosition-$endInclusive")
                .build()
            base.buildUpon()
                .setUri(rangedUri)
                .setPosition(0L)
                .setLength(C.LENGTH_UNSET.toLong())
                .build()
        } else {
            base.buildUpon()
                .setPosition(currentPosition)
                .setLength(targetLen)
                .build()
        }

        var attempts = if (retryOnce) 2 else 1
        var lastError: Throwable? = null
        while (attempts > 0) {
            attempts--
            closeDelegateOnly()
            val d = httpFactory.createDataSource().apply {
                transferListeners.forEach { addTransferListener(it) }
            }
            try {
                val openedLen = d.open(chunkSpec)
                delegate = d
                currentChunkBytesRead = 0L
                currentChunkRequested = targetLen
                val hasContentRange = d.responseHeaders.keys.any { it.equals("Content-Range", ignoreCase = true) }
                if (!useQueryRangeMode && d.responseCode == 200 && !hasContentRange && currentPosition == 0L) {
                    // Server ignored Range header and sent full body from offset 0 -> read straight through
                    chunkedMode = false
                    return true
                }
                if (!useQueryRangeMode && d.responseCode == 200 && !hasContentRange && currentPosition > 0L) {
                    // Never corrupt a seek by reading from byte 0; fall back to &range= chunking and remember it.
                    useQueryRangeMode = true
                    stickyQueryRangeMode = true
                    d.close()
                    if (attempts > 0) continue
                    throw java.io.IOException("Server ignored Range header at offset $currentPosition")
                }
                parseTotalLengthFromHeaders(d.responseHeaders)
                if (openedLen != C.LENGTH_UNSET.toLong() && openedLen < targetLen) {
                    if (knownTotalLength == C.LENGTH_UNSET.toLong()) {
                        knownTotalLength = currentPosition + openedLen
                    }
                    eofReachedFromServer = true
                }
                return true
            } catch (e: HttpDataSource.InvalidResponseCodeException) {
                d.close()
                if (e.responseCode == 416) {
                    if (knownTotalLength != C.LENGTH_UNSET.toLong() && currentPosition >= knownTotalLength) {
                        eofReachedFromServer = true
                        return false
                    }
                    throw e
                }
                lastError = e
                if (attempts == 0 || e.responseCode in listOf(401, 403, 404, 410)) {
                    throw e
                }
            } catch (t: Throwable) {
                runCatching { d.close() }
                lastError = t
                if (attempts == 0) throw t
            }
        }
        lastError?.let { throw it }
        return false
    }

    private fun parseTotalLengthFromHeaders(headers: Map<String, List<String>>) {
        if (knownTotalLength != C.LENGTH_UNSET.toLong()) return
        val contentRange = headers.entries
            .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value
            ?.firstOrNull()
            ?: return
        val total = Regex("/(\\d+)$").find(contentRange.trim())?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (total != null && total > 0L) {
            knownTotalLength = total
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!chunkedMode) {
            return delegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
        }
        if (knownTotalLength != C.LENGTH_UNSET.toLong() && currentPosition >= knownTotalLength) {
            return C.RESULT_END_OF_INPUT
        }
        if (requestedEndExclusive != C.LENGTH_UNSET.toLong() && currentPosition >= requestedEndExclusive) {
            return C.RESULT_END_OF_INPUT
        }

        while (true) {
            var d = delegate
            if (d == null) {
                if (!openNextChunk(retryOnce = true)) return C.RESULT_END_OF_INPUT
                d = delegate ?: return C.RESULT_END_OF_INPUT
            }
            val read = try {
                d.read(buffer, offset, length)
            } catch (t: Throwable) {
                // Do not retry fatal HTTP rejections or cancelled/interrupted reads during seek/stop
                if (t is java.io.InterruptedIOException ||
                    Thread.currentThread().isInterrupted ||
                    (t is HttpDataSource.InvalidResponseCodeException && t.responseCode in listOf(401, 403, 404, 410))
                ) {
                    throw t
                }
                // Retry the current chunk once at exact currentPosition if connection dropped mid-window
                if (openNextChunk(retryOnce = false)) {
                    delegate?.read(buffer, offset, length) ?: throw t
                } else {
                    throw t
                }
            }
            if (read > 0) {
                currentPosition += read
                currentChunkBytesRead += read
                consecutiveEmptyChunks = 0
                return read
            }
            // End of current chunk window -> fail loudly on empty offset-0 or repeated empty chunks
            closeDelegateOnly()
            if (currentChunkBytesRead == 0L) {
                if (currentPosition == 0L) {
                    throw java.io.IOException("Empty audio stream response")
                }
                consecutiveEmptyChunks++
                if (consecutiveEmptyChunks >= 3) {
                    throw java.io.IOException("Stream closed prematurely at byte $currentPosition")
                }
            }
            val reachedEnd = eofReachedFromServer ||
                (knownTotalLength != C.LENGTH_UNSET.toLong() && currentPosition >= knownTotalLength) ||
                (requestedEndExclusive != C.LENGTH_UNSET.toLong() && currentPosition >= requestedEndExclusive)
            if (reachedEnd) return C.RESULT_END_OF_INPUT
            if (!openNextChunk(retryOnce = true)) return C.RESULT_END_OF_INPUT
        }
    }

    override fun getUri(): Uri? = currentUri

    override fun getResponseHeaders(): Map<String, List<String>> = delegate?.responseHeaders.orEmpty()

    private fun closeDelegateOnly() {
        runCatching { delegate?.close() }
        delegate = null
    }

    override fun close() {
        closeDelegateOnly()
        baseDataSpec = null
        currentUri = null
        currentChunkBytesRead = 0L
        currentChunkRequested = 0L
        consecutiveEmptyChunks = 0
    }

    private companion object {
        const val CHUNK_SIZE_BYTES = 1024L * 1024L // 1 MiB window
        const val SMALL_CHUNK_SIZE_BYTES = 512L * 1024L // 512 KiB (ANDROID_VR / TVHTML5_SIMPLY)
    }
}

