/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Mesin pemutar audio Media3 ExoPlayer 100% native adaptasi Aeri × BitChord: pembaca chunked HTTP Range 1 MiB khusus googlevideo.com biar anti 403/stall tengah lagu, auto-pause saat headset dicabut, hint MIME MediaItem, live telemetry decoder audio, Equalizer 5-band, BassBoost, LoudnessEnhancer, skip silence, crossfade equal-power, gapless preload, plus downloader offline tervalidasi Content-Length.
 */

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

interface MusicPlayerCallback {
    fun onStateChanged(isPlaying: Boolean, isBuffering: Boolean)
    fun onTrackEnded()
    fun onError(message: String, httpStatusCode: Int?)
    fun onAudioSessionReady(bandFreqsHz: List<Int>)
}

class MusicPlaybackEngine(
    private val context: Context,
    private val callback: MusicPlayerCallback,
) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioAttrs = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private var player: ExoPlayer? = null
    private var preloadPlayer: ExoPlayer? = null
    private var preloadedVideoId: String? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private var pendingEqEnabled = false
    private var pendingBandLevelsDb = listOf(0, 0, 0, 0, 0)
    private var pendingBassStrength = 0
    private var pendingFxPreset = AudioFxPreset.NORMAL
    private var pendingNormalizeVolume = true
    private var pendingLoudnessDb: Float? = null
    private var pendingSkipSilence = false
    private var masterVolumeScale = 1.0f

    private var crossfadeJob: Job? = null
    private var crossfadeDurationSec: Int = 0
    private var isCrossfading: Boolean = false

    @OptIn(UnstableApi::class)
    private fun buildExoPlayer(primary: Boolean): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000, // minBufferMs
                60_000, // maxBufferMs
                1_500,  // bufferForPlaybackMs
                3_000,  // bufferForPlaybackAfterRebufferMs
            )
            .build()
        return ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttrs, primary)
            .setHandleAudioBecomingNoisy(primary)
            .setLoadControl(loadControl)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                addListener(createPlayerListener(this))
                playbackParameters = PlaybackParameters(pendingFxPreset.speed, pendingFxPreset.pitch)
                skipSilenceEnabled = pendingSkipSilence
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
                Player.STATE_IDLE -> callback.onStateChanged(false, false)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (target !== player) return
            callback.onStateChanged(isPlaying, target.playbackState == Player.STATE_BUFFERING)
        }

        override fun onPlayerError(error: PlaybackException) {
            if (target !== player) return
            val httpCode = extractHttpStatusCode(error)
            callback.onError(error.message ?: "Playback error", httpCode)
        }
    }

    private fun extractHttpStatusCode(error: PlaybackException): Int? {
        var cur: Throwable? = error
        while (cur != null) {
            val name = cur.javaClass.simpleName
            val msg = cur.message.orEmpty()
            if (name.contains("InvalidResponseCode", ignoreCase = true) || msg.contains("403")) {
                val m = Regex("(?:Response code:|HTTP)\\s*(\\d{3})", RegexOption.IGNORE_CASE).find(msg)
                if (m != null) return m.groupValues[1].toIntOrNull()
                if (msg.contains("403")) return 403
            }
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
            loudnessEnhancer = LoudnessEnhancer(sessionId)
            applyLoudnessNormalization()
        }
    }

    private fun applyLoudnessNormalization() {
        val le = loudnessEnhancer ?: return
        val db = pendingLoudnessDb
        runCatching {
            if (pendingNormalizeVolume && db != null && db.isFinite()) {
                // YouTube reports negative loudnessDb for loud tracks; normalize gently around -14 dB target
                val gainMb = ((-db - 1f).coerceIn(-6f, 6f) * 100f).roundToInt()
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

    fun setTrackLoudnessDb(loudnessDb: Float?) {
        pendingLoudnessDb = loudnessDb
        applyLoudnessNormalization()
    }

    fun setSkipSilence(enabled: Boolean) {
        pendingSkipSilence = enabled
        player?.skipSilenceEnabled = enabled
        preloadPlayer?.skipSilenceEnabled = enabled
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
    ) {
        if (preloadedVideoId == videoId && preloadPlayer != null) return
        releasePreload()
        val p = buildExoPlayer(primary = false)
        val source = buildHttpSource(url, userAgent, headers, contentLengthHint, mimeTypeHint, useQueryRange)
        p.volume = 0f
        p.setMediaSource(source)
        p.playWhenReady = false
        p.prepare()
        preloadPlayer = p
        preloadedVideoId = videoId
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
    }

    fun promotePreloadedIfMatches(videoId: String, crossfadeSec: Int = crossfadeDurationSec): Boolean {
        val next = preloadPlayer ?: return false
        if (preloadedVideoId != videoId) return false
        val old = player
        player = next
        preloadPlayer = null
        preloadedVideoId = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        next.setAudioAttributes(audioAttrs, true)
        next.playbackParameters = PlaybackParameters(pendingFxPreset.speed, pendingFxPreset.pitch)
        next.skipSilenceEnabled = pendingSkipSilence

        if (old != null && old.isPlaying && crossfadeSec > 0) {
            runEqualPowerCrossfade(old, next, crossfadeSec)
        } else {
            crossfadeJob?.cancel()
            isCrossfading = false
            next.volume = masterVolumeScale
            next.play()
            old?.release()
        }
        attachAudioFxIfNeeded(next.audioSessionId)
        return true
    }

    private fun runEqualPowerCrossfade(outgoing: ExoPlayer, incoming: ExoPlayer, seconds: Int) {
        crossfadeJob?.cancel()
        isCrossfading = true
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
    ): ProgressiveMediaSource {
        val mergedHeaders = LinkedHashMap<String, String>().apply {
            put("Accept", "*/*")
            put("Accept-Encoding", "identity")
            putAll(headers)
        }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(20_000)
            .setDefaultRequestProperties(mergedHeaders)
        val dataSourceFactory = DataSource.Factory {
            ChunkedGoogleVideoDataSource(httpFactory, contentLengthHint, useQueryRange)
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
    ) {
        val old = player
        val source = buildHttpSource(url, userAgent, headers, contentLengthHint, mimeTypeHint, useQueryRange)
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

    fun togglePlayPause() {
        val p = player ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun play() {
        player?.play()
    }

    fun pause() {
        player?.pause()
    }

    fun stopAndClear() {
        crossfadeJob?.cancel()
        isCrossfading = false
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
    ): Result<File> =
        withContext(Dispatchers.IO) {
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${target.name}.part")
            runCatching {
                val isGoogleVideo = url.contains("googlevideo.com", ignoreCase = true)
                if (isGoogleVideo && (useQueryRange || contentLengthHint > 0L)) {
                    downloadChunked(url, userAgent, tmp, headers, contentLengthHint, useQueryRange)
                } else {
                    try {
                        downloadSingleGet(url, userAgent, tmp, headers)
                    } catch (e: IllegalStateException) {
                        if (isGoogleVideo && (e.message?.contains("403") == true || e.message?.contains("416") == true)) {
                            downloadChunked(url, userAgent, tmp, headers, contentLengthHint, useQueryRange = true)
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

    private fun downloadSingleGet(
        url: String,
        userAgent: String,
        tmp: File,
        headers: Map<String, String>,
    ) {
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
            val expectedLen = conn.contentLengthLong
            conn.inputStream.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output, bufferSize = 32 * 1024) }
            }
            if (expectedLen > 0L && tmp.length() < (expectedLen * 95L) / 100L) {
                error("Incomplete download (${tmp.length()}/$expectedLen bytes)")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadChunked(
        url: String,
        userAgent: String,
        tmp: File,
        headers: Map<String, String>,
        contentLengthHint: Long,
        useQueryRange: Boolean,
    ) {
        val chunkSize = 1024L * 1024L
        var offset = 0L
        var total = contentLengthHint
        var queryMode = useQueryRange
        val buf = ByteArray(32 * 1024)
        tmp.outputStream().use { out ->
            while (true) {
                if (total > 0L && offset >= total) break
                val end = if (total > 0L) minOf(offset + chunkSize - 1L, total - 1L) else offset + chunkSize - 1L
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
                        if (!k.equals("Range", ignoreCase = true)) setRequestProperty(k, v)
                    }
                    if (!queryMode) {
                        setRequestProperty("Range", "bytes=$offset-$end")
                    }
                }
                try {
                    val code = conn.responseCode
                    if (code == 416) break
                    if (code == 403 && !queryMode && offset == 0L) {
                        queryMode = true
                        continue
                    }
                    if (code !in listOf(200, 206)) error("HTTP $code")
                    val cr = conn.getHeaderField("Content-Range")
                    if (cr != null && total <= 0L) {
                        val slash = cr.indexOf('/')
                        if (slash >= 0) {
                            cr.substring(slash + 1).trim().toLongOrNull()?.let { total = it }
                        }
                    }
                    var readThisChunk = 0L
                    conn.inputStream.use { input ->
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            readThisChunk += n
                        }
                    }
                    if (readThisChunk <= 0L) break
                    offset += readThisChunk
                    if (code == 200 && cr == null) break
                    if (readThisChunk < (end - (offset - readThisChunk) + 1L) && total <= 0L) break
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
    }

    private fun releaseAudioFx() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
    }

    fun release() {
        crossfadeJob?.cancel()
        engineScope.cancel()
        releasePreload()
        releaseAudioFx()
        runCatching { player?.release() }
        player = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }
}

/**
 * DataSource HTTP chunked 1 MiB khusus `*.googlevideo.com` biar stream audio
 * nggak ditolak HTTP 403 atau diputus di ~30 detik gara-gara request GET tanpa batas.
 */
@OptIn(UnstableApi::class)
private class ChunkedGoogleVideoDataSource(
    private val httpFactory: DefaultHttpDataSource.Factory,
    private val contentLengthHint: Long,
    private val initialQueryRange: Boolean = false,
) : DataSource {
    private val transferListeners = mutableListOf<TransferListener>()
    private var delegate: HttpDataSource? = null
    private var baseDataSpec: DataSpec? = null
    private var chunkedMode = false
    private var useQueryRangeMode = initialQueryRange
    private var currentUri: Uri? = null
    private var currentPosition = 0L
    private var requestedEndExclusive = C.LENGTH_UNSET.toLong()
    private var knownTotalLength = C.LENGTH_UNSET.toLong()
    private var currentChunkRequested = 0L
    private var currentChunkBytesRead = 0L

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners.add(transferListener)
        delegate?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        close()
        val uri = dataSpec.uri
        currentUri = uri
        baseDataSpec = dataSpec
        useQueryRangeMode = initialQueryRange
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
        knownTotalLength = contentLengthHint.takeIf { it > 0L } ?: C.LENGTH_UNSET.toLong()
        requestedEndExclusive = if (dataSpec.length != C.LENGTH_UNSET.toLong() && dataSpec.length >= 0L) {
            currentPosition + dataSpec.length
        } else {
            C.LENGTH_UNSET.toLong()
        }

        try {
            openNextChunk(retryOnce = true)
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            if (currentPosition == 0L && e.responseCode in listOf(403, 416)) {
                // Tier 2: retry via &range= query param if header Range was rejected
                if (!useQueryRangeMode) {
                    useQueryRangeMode = true
                    try {
                        openNextChunk(retryOnce = false)
                    } catch (_: Throwable) {
                        // Tier 3: plain direct GET without any range restriction
                        chunkedMode = false
                        closeDelegateOnly()
                        val d = httpFactory.createDataSource().apply {
                            transferListeners.forEach { addTransferListener(it) }
                        }
                        delegate = d
                        return d.open(dataSpec)
                    }
                } else {
                    chunkedMode = false
                    closeDelegateOnly()
                    val d = httpFactory.createDataSource().apply {
                        transferListeners.forEach { addTransferListener(it) }
                    }
                    delegate = d
                    return d.open(dataSpec)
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
        var targetLen = CHUNK_SIZE_BYTES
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
                    // Never corrupt a seek by reading from byte 0; fall back to &range= chunking.
                    useQueryRangeMode = true
                    d.close()
                    if (attempts > 0) continue
                    throw java.io.IOException("Server ignored Range header at offset $currentPosition")
                }
                parseTotalLengthFromHeaders(d.responseHeaders)
                if (knownTotalLength == C.LENGTH_UNSET.toLong() && openedLen != C.LENGTH_UNSET.toLong() && openedLen < targetLen) {
                    knownTotalLength = currentPosition + openedLen
                }
                return true
            } catch (e: HttpDataSource.InvalidResponseCodeException) {
                d.close()
                if (e.responseCode == 416) {
                    knownTotalLength = currentPosition
                    return false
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
            val d = delegate ?: if (!openNextChunk(retryOnce = true)) return C.RESULT_END_OF_INPUT else delegate!!
            val read = try {
                d.read(buffer, offset, length)
            } catch (t: Throwable) {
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
                return read
            }
            // End of current chunk window -> decide whether more bytes remain
            val reachedEnd = (knownTotalLength != C.LENGTH_UNSET.toLong() && currentPosition >= knownTotalLength) ||
                (requestedEndExclusive != C.LENGTH_UNSET.toLong() && currentPosition >= requestedEndExclusive) ||
                (knownTotalLength == C.LENGTH_UNSET.toLong() && currentChunkBytesRead < currentChunkRequested)
            closeDelegateOnly()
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
    }

    private companion object {
        const val CHUNK_SIZE_BYTES = 1024L * 1024L // 1 MiB window
    }
}

