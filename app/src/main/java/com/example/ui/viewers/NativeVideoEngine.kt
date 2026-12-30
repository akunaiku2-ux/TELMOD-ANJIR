/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * Mesin pemutar video native 100% Kotlin tanpa library tambahan: pakai MediaExtractor terpisah buat video/audio, MediaCodec langsung ke SurfaceView resolusi penuh (tanpa salin bitmap), AudioTrack sebagai master clock A/V sync, seek frame-akurat, audio focus API 26+, deteksi hardware/software decoder, dan fallback aman kalau codec nggak didukung perangkat.
 */

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.PlaybackParams
import android.os.Build
import android.view.Surface
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Pure JVM-testable helpers for A/V sync pacing, head-position wraparound, and codec preference.
 */
object NativeVideoMath {
    const val LATE_DROP_THRESHOLD_US: Long = 45_000L
    const val EARLY_SLEEP_THRESHOLD_US: Long = 3_000L
    const val MAX_SLEEP_SLICE_MS: Long = 40L
    const val SEEK_MATCH_TOLERANCE_US: Long = 20_000L

    /**
     * Unsigned 32-bit playback head delta (handles AudioTrack wraparound safely).
     */
    fun playbackHeadDelta(previousRawHead: Int, currentRawHead: Int): Long {
        val prev = previousRawHead.toLong() and 0xFFFFFFFFL
        val curr = currentRawHead.toLong() and 0xFFFFFFFFL
        return if (curr >= prev) curr - prev else (0x1_0000_0000L - prev) + curr
    }

    /**
     * Converts audio frames written/played into presentation delta microseconds.
     */
    fun framesToUs(frames: Long, sampleRateHz: Int): Long {
        if (frames <= 0L || sampleRateHz <= 0) return 0L
        return (frames * 1_000_000L) / sampleRateHz.toLong()
    }

    /**
     * Computes render pacing decision for a decoded video frame.
     * Returns positive sleep milliseconds if early, 0 if on-time, or -1 if too late and should be dropped.
     */
    fun computeFramePacing(framePtsUs: Long, masterClockUs: Long, playbackSpeed: Float): Long {
        val safeSpeed = playbackSpeed.coerceIn(0.25f, 4.0f)
        val deltaUs = ((framePtsUs - masterClockUs) / safeSpeed).toLong()
        return when {
            deltaUs < -LATE_DROP_THRESHOLD_US -> -1L
            deltaUs > EARLY_SLEEP_THRESHOLD_US -> (deltaUs / 1_000L).coerceAtMost(MAX_SLEEP_SLICE_MS)
            else -> 0L
        }
    }

    /**
     * Orders candidate codec names according to hardware-first or software-first preference.
     */
    fun selectPreferredCodec(
        candidates: List<Pair<String, Boolean>>, // (codecName, isSoftware)
        preferSoftware: Boolean,
    ): Pair<String, Boolean>? {
        if (candidates.isEmpty()) return null
        return if (preferSoftware) {
            candidates.firstOrNull { it.second } ?: candidates.first()
        } else {
            candidates.firstOrNull { !it.second } ?: candidates.first()
        }
    }
}

object NativeCodecProbe {
    data class SelectedDecoder(
        val name: String,
        val isHardware: Boolean,
        val supportsSizeAndRate: Boolean = true,
    )

    fun findDecoders(
        mimeType: String,
        preferSoftware: Boolean,
        width: Int = 0,
        height: Int = 0,
        fps: Float = 0f,
    ): List<SelectedDecoder> = runCatching {
        val list = MediaCodecList(MediaCodecList.ALL_CODECS)
        val matched = ArrayList<SelectedDecoder>()
        for (info in list.codecInfos) {
            if (info.isEncoder) continue
            val matchedMime = info.supportedTypes.firstOrNull { it.equals(mimeType, ignoreCase = true) } ?: continue
            val isSoftware = isSoftwareInfo(info)
            val supportsSize = if (mimeType.startsWith("video/") && width > 0 && height > 0) {
                runCatching {
                    val caps = info.getCapabilitiesForType(matchedMime).videoCapabilities ?: return@runCatching true
                    if (fps > 1f) {
                        caps.areSizeAndRateSupported(width, height, fps.toDouble()) || caps.isSizeSupported(width, height)
                    } else {
                        caps.isSizeSupported(width, height)
                    }
                }.getOrDefault(true)
            } else {
                true
            }
            matched.add(SelectedDecoder(name = info.name, isHardware = !isSoftware, supportsSizeAndRate = supportsSize))
        }
        // Order: (supportsSize first) -> (preferred HW/SW first)
        matched.sortedWith(
            compareByDescending<SelectedDecoder> { it.supportsSizeAndRate }
                .thenByDescending { if (preferSoftware) !it.isHardware else it.isHardware },
        )
    }.getOrDefault(emptyList())

    fun findDecoder(
        mimeType: String,
        preferSoftware: Boolean,
        width: Int = 0,
        height: Int = 0,
        fps: Float = 0f,
    ): SelectedDecoder? = findDecoders(mimeType, preferSoftware, width, height, fps).firstOrNull()

    fun describeColorInfo(format: MediaFormat): String {
        val std = format.getIntOrDefault(MediaFormat.KEY_COLOR_STANDARD, -1)
        val tr = format.getIntOrDefault(MediaFormat.KEY_COLOR_TRANSFER, -1)
        val parts = ArrayList<String>(2)
        when (std) {
            MediaFormat.COLOR_STANDARD_BT2020 -> parts.add("BT.2020")
            MediaFormat.COLOR_STANDARD_BT709 -> parts.add("BT.709")
            MediaFormat.COLOR_STANDARD_BT601_PAL, MediaFormat.COLOR_STANDARD_BT601_NTSC -> parts.add("BT.601")
        }
        when (tr) {
            MediaFormat.COLOR_TRANSFER_ST2084 -> parts.add("HDR10 / PQ")
            MediaFormat.COLOR_TRANSFER_HLG -> parts.add("HLG")
            MediaFormat.COLOR_TRANSFER_SDR_VIDEO -> if (parts.isNotEmpty()) parts.add("SDR")
        }
        return parts.joinToString(" · ")
    }

    fun extractCroppedSize(format: MediaFormat): Pair<Int, Int> {
        val w = format.getIntOrDefault(MediaFormat.KEY_WIDTH, 0)
        val h = format.getIntOrDefault(MediaFormat.KEY_HEIGHT, 0)
        if (format.containsKey("crop-left") && format.containsKey("crop-right") &&
            format.containsKey("crop-top") && format.containsKey("crop-bottom")
        ) {
            val cropW = format.getInteger("crop-right") - format.getInteger("crop-left") + 1
            val cropH = format.getInteger("crop-bottom") - format.getInteger("crop-top") + 1
            if (cropW > 0 && cropH > 0) return cropW to cropH
        }
        return w to h
    }

    private fun isSoftwareInfo(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (info.isSoftwareOnly) return true
            if (info.isHardwareAccelerated) return false
        }
        return MediaPlayerLogic.isSoftwareCodecName(info.name)
    }
}

/**
 * Callback interface emitted on worker threads; consumers should dispatch UI state updates safely.
 */
interface NativeVideoListener {
    fun onPrepared(durationMs: Long, techInfo: StreamTechInfo, audioTracks: List<NativeAudioTrackInfo>)
    fun onStateChanged(isPlaying: Boolean, isBuffering: Boolean)
    fun onVideoSizeChanged(displayWidth: Int, displayHeight: Int, rawWidth: Int, rawHeight: Int, rotationDeg: Int)
    fun onPositionUpdated(positionMs: Long, durationMs: Long)
    fun onTechInfoUpdated(techInfo: StreamTechInfo)
    fun onCompleted()
    fun onError(message: String, isCodecUnsupported: Boolean)
}

/**
 * Custom Vaultline native video/audio engine built solely on Android's MediaExtractor + MediaCodec + AudioTrack.
 */
class VaultlineNativeVideoEngine(
    context: Context,
    private val streamUrl: String,
    private val initialPositionMs: Long,
    private val preferSoftwareDecoder: Boolean,
    private val listener: NativeVideoListener,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val surfaceLock = Any()
    @Volatile private var activeSurface: Surface? = null
    @Volatile private var activeVideoCodec: MediaCodec? = null

    private val released = AtomicBoolean(false)
    private val playingRequested = AtomicBoolean(true)
    private val looping = AtomicBoolean(false)
    private val playbackSpeedBits = AtomicInteger(java.lang.Float.floatToRawIntBits(1.0f))

    private val prepared = AtomicBoolean(false)
    private val videoStarted = AtomicBoolean(false)
    private val durationUs = AtomicLong(0L)
    private val currentPosUs = AtomicLong(initialPositionMs.coerceAtLeast(0L) * 1_000L)

    // Seek coordination
    private val seekGeneration = AtomicInteger(0)
    private val pendingVideoSeekUs = AtomicLong(-1L)
    private val pendingAudioSeekUs = AtomicLong(-1L)
    private val selectedAudioTrackIndex = AtomicInteger(-1)
    private val audioTrackSwitchRequested = AtomicBoolean(false)

    // Shared A/V master clock (driven by AudioTrack when available, monotonic fallback otherwise)
    private val clockLock = Any()
    private val idleLock = Object()
    @Volatile private var hasActiveAudioClock = false
    @Volatile private var audioAnchorPtsUs = 0L
    @Volatile private var audioFramesPlayedTotal = 0L
    @Volatile private var audioSampleRateHz = 48_000
    @Volatile private var fallbackClockBasePtsUs = 0L
    @Volatile private var fallbackClockBaseNs = 0L
    @Volatile private var activeAudioTrack: AudioTrack? = null

    private fun wakeWorkers() {
        synchronized(idleLock) {
            idleLock.notifyAll()
        }
    }

    @Volatile private var videoThread: Thread? = null
    @Volatile private var audioThread: Thread? = null
    @Volatile private var prepThread: Thread? = null
    @Volatile private var cachedAudioTracks: List<NativeAudioTrackInfo> = emptyList()
    @Volatile private var cachedVideoTrackIndex: Int = -1
    @Volatile private var cachedTechInfo: StreamTechInfo = StreamTechInfo(engineMode = VideoEngineMode.VAULTLINE_NATIVE)

    private var audioFocusRequest: AudioFocusRequest? = null
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_GAIN -> if (!released.get()) {
                runCatching { activeAudioTrack?.setVolume(1f) }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { activeAudioTrack?.setVolume(0.25f) }
            }
        }
    }

    fun start() {
        if (released.get() || prepThread != null) return
        listener.onStateChanged(isPlaying = false, isBuffering = true)
        prepThread = Thread({ prepareAndLaunch() }, "VaultNative-Prep").apply {
            isDaemon = true
            start()
        }
    }

    fun attachSurface(surface: Surface) {
        if (released.get()) return
        var needStartVideo = false
        synchronized(surfaceLock) {
            activeSurface = surface
            val codec = activeVideoCodec
            if (codec != null) {
                runCatching {
                    codec.setOutputSurface(surface)
                }.onFailure {
                    // Surface change unsupported by codec; restart video loop at current position
                    pendingVideoSeekUs.set(currentPosUs.get().coerceAtLeast(0L))
                    seekGeneration.incrementAndGet()
                }
            } else if (prepared.get() && cachedVideoTrackIndex >= 0 && !videoStarted.get()) {
                needStartVideo = true
            }
        }
        if (needStartVideo) {
            launchVideoThread()
        }
    }

    fun detachSurface() {
        synchronized(surfaceLock) {
            activeSurface = null
        }
    }

    fun play() {
        if (released.get()) return
        requestAudioFocus()
        playingRequested.set(true)
        synchronized(clockLock) {
            fallbackClockBasePtsUs = currentPosUs.get()
            fallbackClockBaseNs = System.nanoTime()
        }
        runCatching { activeAudioTrack?.play() }
        wakeWorkers()
        listener.onStateChanged(isPlaying = true, isBuffering = !prepared.get())
    }

    fun pause() {
        if (released.get()) return
        playingRequested.set(false)
        synchronized(clockLock) {
            fallbackClockBasePtsUs = currentPosUs.get()
            fallbackClockBaseNs = System.nanoTime()
        }
        runCatching { activeAudioTrack?.pause() }
        listener.onStateChanged(isPlaying = false, isBuffering = false)
    }

    fun setLooping(loop: Boolean) {
        looping.set(loop)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        synchronized(clockLock) {
            val nowPts = getMasterClockUs()
            fallbackClockBasePtsUs = nowPts
            fallbackClockBaseNs = System.nanoTime()
            playbackSpeedBits.set(java.lang.Float.floatToRawIntBits(clamped))
        }
        applyAudioTrackSpeed(clamped)
    }

    fun seekTo(positionMs: Long) {
        if (released.get()) return
        val maxUs = durationUs.get()
        val rawUs = positionMs.coerceAtLeast(0L) * 1_000L
        val targetUs = if (maxUs > 0L) rawUs.coerceIn(0L, maxUs) else rawUs
        currentPosUs.set(targetUs)
        synchronized(clockLock) {
            audioAnchorPtsUs = targetUs
            audioFramesPlayedTotal = 0L
            fallbackClockBasePtsUs = targetUs
            fallbackClockBaseNs = System.nanoTime()
        }
        pendingVideoSeekUs.set(targetUs)
        pendingAudioSeekUs.set(targetUs)
        seekGeneration.incrementAndGet()
        wakeWorkers()
        listener.onPositionUpdated(targetUs / 1_000L, maxUs / 1_000L)
    }

    fun selectAudioTrack(extractorTrackIndex: Int) {
        if (released.get()) return
        if (cachedAudioTracks.none { it.extractorTrackIndex == extractorTrackIndex }) return
        if (selectedAudioTrackIndex.get() == extractorTrackIndex) return
        selectedAudioTrackIndex.set(extractorTrackIndex)
        audioTrackSwitchRequested.set(true)
        pendingAudioSeekUs.set(currentPosUs.get().coerceAtLeast(0L))
        seekGeneration.incrementAndGet()
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        playingRequested.set(false)
        wakeWorkers()
        abandonAudioFocus()
        prepThread?.interrupt()
        videoThread?.interrupt()
        audioThread?.interrupt()
        runCatching { activeAudioTrack?.pause() }
        runCatching { activeAudioTrack?.flush() }
        runCatching { activeAudioTrack?.release() }
        activeAudioTrack = null
        // Wait briefly so worker threads release codecs cleanly rather than racing native free.
        runCatching { videoThread?.join(450L) }
        runCatching { audioThread?.join(350L) }
        synchronized(surfaceLock) {
            activeVideoCodec = null
            activeSurface = null
        }
    }

    fun currentPositionMs(): Long = currentPosUs.get() / 1_000L
    fun getDurationMs(): Long = durationUs.get() / 1_000L
    fun isPlayingNow(): Boolean = playingRequested.get() && prepared.get() && !released.get()

    private fun currentSpeed(): Float = java.lang.Float.intBitsToFloat(playbackSpeedBits.get()).coerceIn(0.5f, 2.0f)

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        audioFocusRequest = req
        runCatching { am.requestAudioFocus(req) }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        audioFocusRequest?.let { req ->
            runCatching { am.abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null
    }

    private fun applyAudioTrackSpeed(speed: Float) {
        val track = activeAudioTrack ?: return
        runCatching {
            val params = PlaybackParams().setSpeed(speed).setPitch(1.0f)
            track.playbackParams = params
        }
    }

    private fun getMasterClockUs(): Long = synchronized(clockLock) {
        if (hasActiveAudioClock && activeAudioTrack != null) {
            audioAnchorPtsUs + NativeVideoMath.framesToUs(audioFramesPlayedTotal, audioSampleRateHz)
        } else {
            if (!playingRequested.get()) {
                fallbackClockBasePtsUs
            } else {
                val elapsedNs = (System.nanoTime() - fallbackClockBaseNs).coerceAtLeast(0L)
                fallbackClockBasePtsUs + ((elapsedNs / 1_000L) * currentSpeed()).toLong()
            }
        }
    }

    private fun prepareAndLaunch() {
        val probeExtractor = MediaExtractor()
        try {
            probeExtractor.setDataSource(streamUrl)
            if (released.get()) return

            var videoIdx = -1
            var videoFmt: MediaFormat? = null
            val audioList = ArrayList<NativeAudioTrackInfo>()
            var maxDurationUs = 0L

            for (i in 0 until probeExtractor.trackCount) {
                val fmt = probeExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                val dur = fmt.getLongOrDefault(MediaFormat.KEY_DURATION, 0L)
                if (dur > maxDurationUs) maxDurationUs = dur
                when {
                    mime.startsWith("video/") && videoIdx < 0 -> {
                        videoIdx = i
                        videoFmt = fmt
                    }
                    mime.startsWith("audio/") -> {
                        val lang = fmt.getStringOrNull(MediaFormat.KEY_LANGUAGE)
                        val ch = fmt.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 0)
                        val sr = fmt.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, 0)
                        val label = buildString {
                            if (!lang.isNullOrBlank() && lang != "und") append(lang.uppercase()).append(" · ")
                            append(mime.substringAfter('/').uppercase())
                            if (ch > 0) append(" ").append(ch).append("ch")
                        }
                        audioList.add(NativeAudioTrackInfo(i, label, lang, mime, ch, sr))
                    }
                }
            }

            if (videoIdx < 0 || videoFmt == null) {
                listener.onError("No supported video track found in container.", true)
                return
            }

            val encW = videoFmt.getIntOrDefault(MediaFormat.KEY_WIDTH, 0)
            val encH = videoFmt.getIntOrDefault(MediaFormat.KEY_HEIGHT, 0)
            val (cropW, cropH) = NativeCodecProbe.extractCroppedSize(videoFmt)
            val rot = videoFmt.getIntOrDefault(MediaFormat.KEY_ROTATION, 0)
            val sarW = videoFmt.getIntOrDefault("sar-width", 1)
            val sarH = videoFmt.getIntOrDefault("sar-height", 1)
            val par = if (sarW > 0 && sarH > 0) sarW.toFloat() / sarH.toFloat() else 1f
            val (dispW, dispH) = MediaPlayerLogic.computeDisplayDimensions(cropW, cropH, rot, par)
            val fps = videoFmt.getFloatOrDefault(MediaFormat.KEY_FRAME_RATE, 0f)
            val vBitrate = videoFmt.getIntOrDefault(MediaFormat.KEY_BIT_RATE, 0)
            val colorInfo = NativeCodecProbe.describeColorInfo(videoFmt)

            val vMime = videoFmt.getString(MediaFormat.KEY_MIME).orEmpty()
            val vDecoder = NativeCodecProbe.findDecoder(vMime, preferSoftwareDecoder, encW, encH, fps)
            if (vDecoder == null) {
                listener.onError("Device has no native MediaCodec decoder for $vMime.", true)
                return
            }

            val firstAudio = audioList.firstOrNull()
            val aDecoder = firstAudio?.let { NativeCodecProbe.findDecoder(it.mimeType, preferSoftwareDecoder) }
            val warning = when {
                firstAudio != null && aDecoder == null ->
                    "Unsupported audio codec (${firstAudio.mimeType}); playing video without audio."
                !vDecoder.supportsSizeAndRate && encW > 0 && encH > 0 ->
                    "Video ${encW}×${encH} may exceed declared decoder capabilities on this device."
                else -> null
            }

            cachedVideoTrackIndex = videoIdx
            cachedAudioTracks = audioList
            if (firstAudio != null) selectedAudioTrackIndex.set(firstAudio.extractorTrackIndex)
            durationUs.set(maxDurationUs)

            val tech = StreamTechInfo(
                engineMode = VideoEngineMode.VAULTLINE_NATIVE,
                videoMime = vMime,
                videoDecoderName = vDecoder.name,
                videoIsHardware = vDecoder.isHardware,
                width = dispW.takeIf { it > 0 } ?: encW,
                height = dispH.takeIf { it > 0 } ?: encH,
                rawWidth = encW,
                rawHeight = encH,
                rotationDeg = rot,
                fps = fps,
                videoBitrateBps = vBitrate,
                colorInfo = colorInfo,
                audioMime = firstAudio?.mimeType.orEmpty(),
                audioDecoderName = aDecoder?.name.orEmpty(),
                audioChannels = firstAudio?.channels ?: 0,
                audioSampleRateHz = firstAudio?.sampleRateHz ?: 0,
                warningNote = warning,
            )
            cachedTechInfo = tech
            prepared.set(true)

            listener.onPrepared(maxDurationUs / 1_000L, tech, audioList)
            if (dispW > 0 && dispH > 0) {
                listener.onVideoSizeChanged(dispW, dispH, encW, encH, rot)
            }
            if (playingRequested.get()) requestAudioFocus()

            if (firstAudio != null && aDecoder != null) {
                launchAudioThread()
            }
            val hasSurface = synchronized(surfaceLock) { activeSurface != null }
            if (hasSurface) {
                launchVideoThread()
            }
            listener.onStateChanged(isPlaying = playingRequested.get(), isBuffering = !hasSurface)
        } catch (t: Throwable) {
            if (!released.get()) {
                listener.onError(t.localizedMessage ?: t.javaClass.simpleName, false)
            }
        } finally {
            runCatching { probeExtractor.release() }
        }
    }

    private fun launchVideoThread() {
        if (released.get() || !videoStarted.compareAndSet(false, true)) return
        videoThread = Thread({ runVideoLoop() }, "VaultNative-Video").apply {
            isDaemon = true
            start()
        }
    }

    private fun launchAudioThread() {
        if (released.get()) return
        audioThread = Thread({ runAudioLoop() }, "VaultNative-Audio").apply {
            isDaemon = true
            start()
        }
    }

    private fun runVideoLoop() {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            val surface = synchronized(surfaceLock) { activeSurface } ?: run {
                videoStarted.set(false)
                return
            }
            extractor.setDataSource(streamUrl)
            extractor.selectTrack(cachedVideoTrackIndex)
            val format = extractor.getTrackFormat(cachedVideoTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            val encW = format.getIntOrDefault(MediaFormat.KEY_WIDTH, 0)
            val encH = format.getIntOrDefault(MediaFormat.KEY_HEIGHT, 0)
            val fps = format.getFloatOrDefault(MediaFormat.KEY_FRAME_RATE, 0f)
            // Hint realtime priority & operating rate for smoother 4K/60fps decoding.
            runCatching { format.setInteger(MediaFormat.KEY_PRIORITY, 0) }
            if (fps > 1f) {
                runCatching { format.setFloat(MediaFormat.KEY_OPERATING_RATE, fps) }
            }
            val candidates = NativeCodecProbe.findDecoders(mime, preferSoftwareDecoder, encW, encH, fps)
            if (candidates.isEmpty()) throw IllegalStateException("No decoder for $mime")

            var activeSelected: NativeCodecProbe.SelectedDecoder? = null
            var lastInitError: Throwable? = null
            for (cand in candidates) {
                var attempt: MediaCodec? = null
                try {
                    attempt = MediaCodec.createByCodecName(cand.name)
                    attempt.configure(format, surface, null, 0)
                    attempt.start()
                    codec = attempt
                    activeSelected = cand
                    break
                } catch (t: Throwable) {
                    lastInitError = t
                    runCatching { attempt?.release() }
                }
            }
            if (codec == null || activeSelected == null) {
                throw lastInitError ?: IllegalStateException("Failed to initialize any decoder for $mime")
            }
            cachedTechInfo = cachedTechInfo.copy(
                videoDecoderName = activeSelected.name,
                videoIsHardware = activeSelected.isHardware,
            )
            listener.onTechInfoUpdated(cachedTechInfo)
            synchronized(surfaceLock) {
                activeVideoCodec = codec
            }

            val startUs = currentPosUs.get().coerceAtLeast(0L)
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }
            synchronized(clockLock) {
                fallbackClockBasePtsUs = startUs
                fallbackClockBaseNs = System.nanoTime()
            }

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var targetDropUntilUs = if (startUs > 0L) startUs else -1L
            var lastUiReportNs = 0L

            while (!released.get() && !Thread.currentThread().isInterrupted) {
                // Handle seek requests
                val seekTarget = pendingVideoSeekUs.getAndSet(-1L)
                if (seekTarget >= 0L) {
                    extractor.seekTo(seekTarget, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                    runCatching { codec.flush() }
                    inputDone = false
                    outputDone = false
                    targetDropUntilUs = seekTarget
                }

                // Pause idle wait (wakes immediately on play/seek/release)
                if (!playingRequested.get() && pendingVideoSeekUs.get() < 0L) {
                    try {
                        synchronized(idleLock) {
                            if (!released.get() && !playingRequested.get() && pendingVideoSeekUs.get() < 0L) {
                                idleLock.wait(120L)
                            }
                        }
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf: ByteBuffer = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                            val flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                                MediaCodec.BUFFER_FLAG_KEY_FRAME
                            } else 0
                            codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, flags)
                            extractor.advance()
                        }
                    }
                }

                if (!outputDone) {
                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            val (w, h) = NativeCodecProbe.extractCroppedSize(outFmt)
                            val rawW = outFmt.getIntOrDefault(MediaFormat.KEY_WIDTH, w)
                            val rawH = outFmt.getIntOrDefault(MediaFormat.KEY_HEIGHT, h)
                            val rot = format.getIntOrDefault(MediaFormat.KEY_ROTATION, 0)
                            val sarW = format.getIntOrDefault("sar-width", 1)
                            val sarH = format.getIntOrDefault("sar-height", 1)
                            val par = if (sarW > 0 && sarH > 0) sarW.toFloat() / sarH.toFloat() else 1f
                            val (dw, dh) = MediaPlayerLogic.computeDisplayDimensions(w, h, rot, par)
                            val colorInfo = NativeCodecProbe.describeColorInfo(outFmt).ifBlank { cachedTechInfo.colorInfo }
                            if (dw > 0 && dh > 0) {
                                cachedTechInfo = cachedTechInfo.copy(
                                    width = dw,
                                    height = dh,
                                    rawWidth = rawW,
                                    rawHeight = rawH,
                                    rotationDeg = rot,
                                    colorInfo = colorInfo,
                                )
                                listener.onVideoSizeChanged(dw, dh, rawW, rawH, rot)
                                listener.onTechInfoUpdated(cachedTechInfo)
                            }
                        }
                        outIdx >= 0 -> {
                            val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            val ptsUs = info.presentationTimeUs.coerceAtLeast(0L)

                            if (targetDropUntilUs >= 0L && ptsUs < targetDropUntilUs - NativeVideoMath.SEEK_MATCH_TOLERANCE_US && !isEos) {
                                codec.releaseOutputBuffer(outIdx, false)
                            } else {
                                targetDropUntilUs = -1L
                                var shouldRender = !isEos || info.size > 0
                                if (!isEos) {
                                    // Pace frame against master A/V clock
                                    while (!released.get() && playingRequested.get() && pendingVideoSeekUs.get() < 0L) {
                                        val sleepMs = NativeVideoMath.computeFramePacing(
                                            framePtsUs = ptsUs,
                                            masterClockUs = getMasterClockUs(),
                                            playbackSpeed = currentSpeed(),
                                        )
                                        if (sleepMs < 0L) {
                                            shouldRender = false
                                            break
                                        }
                                        if (sleepMs == 0L) break
                                        try {
                                            Thread.sleep(sleepMs)
                                        } catch (_: InterruptedException) {
                                            return
                                        }
                                    }
                                }
                                if (pendingVideoSeekUs.get() >= 0L) {
                                    codec.releaseOutputBuffer(outIdx, false)
                                } else {
                                    codec.releaseOutputBuffer(outIdx, shouldRender)
                                    currentPosUs.set(ptsUs)
                                    val nowNs = System.nanoTime()
                                    if (nowNs - lastUiReportNs > 250_000_000L) {
                                        lastUiReportNs = nowNs
                                        listener.onPositionUpdated(ptsUs / 1_000L, durationUs.get() / 1_000L)
                                    }
                                }
                            }

                            if (isEos) {
                                outputDone = true
                                if (looping.get() && !released.get()) {
                                    seekTo(0L)
                                } else if (!released.get()) {
                                    playingRequested.set(false)
                                    listener.onStateChanged(isPlaying = false, isBuffering = false)
                                    listener.onCompleted()
                                }
                            }
                        }
                    }
                } else {
                    try {
                        Thread.sleep(40L)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            }
        } catch (t: Throwable) {
            if (!released.get()) {
                listener.onError(t.localizedMessage ?: "Native video decode failed", true)
            }
        } finally {
            synchronized(surfaceLock) {
                activeVideoCodec = null
            }
            videoStarted.set(false)
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun runAudioLoop() {
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        var track: AudioTrack? = null
        try {
            while (!released.get() && !Thread.currentThread().isInterrupted) {
                val trackIdx = selectedAudioTrackIndex.get()
                if (trackIdx < 0) return

                audioTrackSwitchRequested.set(false)
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor?.release() }
                runCatching { track?.pause(); track?.flush(); track?.release() }
                activeAudioTrack = null
                hasActiveAudioClock = false

                extractor = MediaExtractor().apply {
                    setDataSource(streamUrl)
                    selectTrack(trackIdx)
                }
                val fmt = extractor.getTrackFormat(trackIdx)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                val dec = NativeCodecProbe.findDecoder(mime, preferSoftwareDecoder) ?: run {
                    cachedTechInfo = cachedTechInfo.copy(
                        audioMime = mime,
                        audioDecoderName = "",
                        warningNote = "Audio codec $mime unavailable on this device.",
                    )
                    listener.onTechInfoUpdated(cachedTechInfo)
                    return
                }

                codec = MediaCodec.createByCodecName(dec.name).apply {
                    configure(fmt, null, null, 0)
                    start()
                }
                var sampleRate = fmt.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, 48_000).coerceAtLeast(8_000)
                var channels = fmt.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 2).coerceIn(1, 8)
                audioSampleRateHz = sampleRate

                fun rebuildAudioTrack(sr: Int, ch: Int, encoding: Int): AudioTrack {
                    val mask = when (ch) {
                        1 -> AudioFormat.CHANNEL_OUT_MONO
                        2 -> AudioFormat.CHANNEL_OUT_STEREO
                        4 -> AudioFormat.CHANNEL_OUT_QUAD
                        6 -> AudioFormat.CHANNEL_OUT_5POINT1
                        8 -> AudioFormat.CHANNEL_OUT_7POINT1_SURROUND
                        else -> AudioFormat.CHANNEL_OUT_STEREO
                    }
                    val minBuf = AudioTrack.getMinBufferSize(sr, mask, encoding).coerceAtLeast(8192)
                    val t = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(encoding)
                                .setSampleRate(sr)
                                .setChannelMask(mask)
                                .build(),
                        )
                        .setBufferSizeInBytes(minBuf * 2)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                    val spd = currentSpeed()
                    if (abs(spd - 1.0f) > 0.01f) {
                        runCatching { t.playbackParams = PlaybackParams().setSpeed(spd).setPitch(1.0f) }
                    }
                    if (playingRequested.get()) t.play()
                    return t
                }

                var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
                track = rebuildAudioTrack(sampleRate, channels, pcmEncoding)
                activeAudioTrack = track
                var prevRawHead = track.playbackHeadPosition
                var framesAccum = 0L
                val startUs = currentPosUs.get().coerceAtLeast(0L)
                if (startUs > 0L) extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                synchronized(clockLock) {
                    audioAnchorPtsUs = startUs
                    audioFramesPlayedTotal = 0L
                    audioSampleRateHz = sampleRate
                    hasActiveAudioClock = true
                }

                cachedTechInfo = cachedTechInfo.copy(
                    audioMime = mime,
                    audioDecoderName = dec.name,
                    audioChannels = channels,
                    audioSampleRateHz = sampleRate,
                )
                listener.onTechInfoUpdated(cachedTechInfo)

                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                var pcmScratch = ByteArray(16 * 1024)

                while (!released.get() && !audioTrackSwitchRequested.get() && !Thread.currentThread().isInterrupted) {
                    val seekTarget = pendingAudioSeekUs.getAndSet(-1L)
                    if (seekTarget >= 0L) {
                        extractor.seekTo(seekTarget, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                        runCatching { codec.flush() }
                        runCatching {
                            track?.pause()
                            track?.flush()
                            if (playingRequested.get()) track?.play()
                        }
                        prevRawHead = runCatching { track?.playbackHeadPosition ?: 0 }.getOrDefault(0)
                        framesAccum = 0L
                        synchronized(clockLock) {
                            audioAnchorPtsUs = seekTarget
                            audioFramesPlayedTotal = 0L
                        }
                        inputDone = false
                        outputDone = false
                    }

                    // Keep master clock updated from AudioTrack playback head
                    track?.let { t ->
                        val rawHead = runCatching { t.playbackHeadPosition }.getOrDefault(prevRawHead)
                        val delta = NativeVideoMath.playbackHeadDelta(prevRawHead, rawHead)
                        prevRawHead = rawHead
                        if (delta > 0L) {
                            framesAccum += delta
                            synchronized(clockLock) {
                                audioFramesPlayedTotal = framesAccum
                            }
                        }
                    }

                    if (!playingRequested.get()) {
                        try {
                            Thread.sleep(25L)
                        } catch (_: InterruptedException) {
                            return
                        }
                        continue
                    }

                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(8_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx) ?: continue
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime.coerceAtLeast(0L), 0)
                                extractor.advance()
                            }
                        }
                    }

                    if (!outputDone) {
                        val outIdx = codec.dequeueOutputBuffer(info, 8_000L)
                        when {
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                val outFmt = codec.outputFormat
                                val newSr = outFmt.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                                val newCh = outFmt.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channels)
                                val newEnc = outFmt.getIntOrDefault(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                                if (newSr != sampleRate || newCh != channels || newEnc != pcmEncoding) {
                                    sampleRate = newSr
                                    channels = newCh
                                    pcmEncoding = newEnc
                                    runCatching { track?.stop(); track?.release() }
                                    track = rebuildAudioTrack(sampleRate, channels, pcmEncoding)
                                    activeAudioTrack = track
                                    prevRawHead = 0
                                    framesAccum = 0L
                                    synchronized(clockLock) {
                                        audioAnchorPtsUs = currentPosUs.get()
                                        audioFramesPlayedTotal = 0L
                                        audioSampleRateHz = sampleRate
                                    }
                                }
                            }
                            outIdx >= 0 -> {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null && info.size > 0) {
                                    if (pcmScratch.size < info.size) pcmScratch = ByteArray(info.size)
                                    outBuf.position(info.offset)
                                    outBuf.limit(info.offset + info.size)
                                    outBuf.get(pcmScratch, 0, info.size)
                                    var offset = 0
                                    while (offset < info.size &&
                                        !released.get() &&
                                        !audioTrackSwitchRequested.get() &&
                                        pendingAudioSeekUs.get() < 0L
                                    ) {
                                        if (!playingRequested.get()) {
                                            try {
                                                Thread.sleep(15L)
                                            } catch (_: InterruptedException) {
                                                return
                                            }
                                            continue
                                        }
                                        val written = runCatching {
                                            track?.write(
                                                pcmScratch,
                                                offset,
                                                info.size - offset,
                                                AudioTrack.WRITE_NON_BLOCKING,
                                            ) ?: 0
                                        }.getOrDefault(-1)
                                        if (written < 0) break
                                        if (written == 0) {
                                            try {
                                                Thread.sleep(4L)
                                            } catch (_: InterruptedException) {
                                                return
                                            }
                                        } else {
                                            offset += written
                                        }
                                    }
                                }
                                codec.releaseOutputBuffer(outIdx, false)
                                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    outputDone = true
                                }
                            }
                        }
                    } else {
                        try {
                            Thread.sleep(30L)
                        } catch (_: InterruptedException) {
                            return
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Audio failure must not kill video playback; fall back to monotonic clock silently.
            hasActiveAudioClock = false
        } finally {
            hasActiveAudioClock = false
            activeAudioTrack = null
            runCatching { track?.pause(); track?.flush(); track?.release() }
            runCatching { codec?.stop(); codec?.release() }
            runCatching { extractor?.release() }
        }
    }
}

private fun MediaFormat.getIntOrDefault(key: String, default: Int): Int =
    if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(default) else default

private fun MediaFormat.getLongOrDefault(key: String, default: Long): Long =
    if (containsKey(key)) runCatching { getLong(key) }.getOrDefault(default) else default

private fun MediaFormat.getFloatOrDefault(key: String, default: Float): Float =
    if (containsKey(key)) runCatching { getFloat(key) }.getOrElse { getIntOrDefault(key, 0).toFloat() } else default

private fun MediaFormat.getStringOrNull(key: String): String? =
    if (containsKey(key)) runCatching { getString(key) }.getOrNull() else null
