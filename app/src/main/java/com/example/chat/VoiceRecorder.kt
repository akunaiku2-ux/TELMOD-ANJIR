/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.chat

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

data class VoiceRecording(
    val file: File,
    val durationMs: Long,
    val isOpusOgg: Boolean,
    val mimeType: String,
    val peaks: FloatArray,
)

/**
 * Perekam catatan suara Stage 4 yang aman untuk API 26–37:
 * API 29+ memakai OGG/Opus Telegram-native; API 26–28 memakai AAC/M4A
 * (guard ketat — tidak pernah menyentuh konstanta API 29 di bawah 29).
 */
class VoiceRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L
    private var accumulatedPauseMs: Long = 0L
    private var pausedAtMs: Long = 0L
    private var opus: Boolean = false

    val isRecording: Boolean get() = recorder != null
    var isPaused: Boolean = false
        private set

    fun usesOpusOgg(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun start(): File {
        stopInternal(delete = true)
        val dir = File(context.cacheDir, "voice-notes").apply { mkdirs() }
        opus = usesOpusOgg()
        val file = File(dir, "vn-" + System.currentTimeMillis() + if (opus) ".ogg" else ".m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.setAudioSource(MediaRecorder.AudioSource.MIC)
        if (opus && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            rec.setOutputFormat(MediaRecorder.OutputFormat.OGG)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
            rec.setAudioSamplingRate(48000)
            rec.setAudioEncodingBitRate(64000)
        } else {
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioSamplingRate(44100)
            rec.setAudioEncodingBitRate(64000)
        }
        rec.setOutputFile(file.absolutePath)
        rec.prepare()
        rec.start()
        recorder = rec
        outputFile = file
        startedAtMs = System.currentTimeMillis()
        accumulatedPauseMs = 0L
        pausedAtMs = 0L
        isPaused = false
        return file
    }

    fun pause() {
        val rec = recorder ?: return
        if (isPaused) return
        runCatching {
            rec.pause()
            pausedAtMs = System.currentTimeMillis()
            isPaused = true
        }
    }

    fun resume() {
        val rec = recorder ?: return
        if (!isPaused) return
        runCatching {
            rec.resume()
            if (pausedAtMs > 0L) {
                accumulatedPauseMs += System.currentTimeMillis() - pausedAtMs
            }
            pausedAtMs = 0L
            isPaused = false
        }
    }

    /** Amplitudo sesaat ternormalisasi 0f..1f untuk batang live. */
    fun peakNow(): Float {
        val rec = recorder ?: return 0f
        if (isPaused) return 0f
        return runCatching { (rec.maxAmplitude.toFloat() / 32767f).coerceIn(0f, 1f) }.getOrDefault(0f)
    }

    fun elapsedMs(): Long {
        val now = if (isPaused && pausedAtMs > 0L) pausedAtMs else System.currentTimeMillis()
        return (now - startedAtMs - accumulatedPauseMs).coerceAtLeast(0L)
    }

    fun stop(peaks: FloatArray): VoiceRecording? {
        val rec = recorder ?: return null
        val file = outputFile ?: return null
        val duration = elapsedMs()
        runCatching { rec.stop() }
        runCatching { rec.release() }
        recorder = null
        isPaused = false
        if (!file.isFile || file.length() == 0L) return null
        return VoiceRecording(
            file = file,
            durationMs = duration,
            isOpusOgg = opus,
            mimeType = if (opus) "audio/ogg" else "audio/mp4",
            peaks = peaks,
        )
    }

    fun cancel() {
        stopInternal(delete = true)
    }

    private fun stopInternal(delete: Boolean) {
        val rec = recorder
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.release() }
            recorder = null
        }
        isPaused = false
        if (delete) {
            outputFile?.delete()
        }
        outputFile = null
    }
}
