/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Jam lirik monotonik ala Aeri: posisi player jadi anchor, waktu antar-tick diekstrapolasi dari elapsedRealtime biar sweep kata jalan per-frame tanpa nunggu ticker 80-350ms. Dulu anchor direset tiap tick apa pun selisihnya, makanya sweep-nya patah-patah kayak kaset kusut; sekarang cuma re-anchor kalau drift lewat 50ms, freeze total pas pause/buffering.
 */

import kotlin.math.abs

/**
 * Ekstrapolator posisi lirik dari anchor player terakhir.
 *
 * Matematika murni (tanpa Android API) supaya bisa diunit-test deterministik:
 * pemanggil memasok `elapsedRealtimeMs` dari `SystemClock.elapsedRealtime()`.
 *
 * Kontrak:
 * - `sync` dipanggil setiap update posisi player (ticker VM / seek / ganti kecepatan).
 * - Saat playing & tidak buffering, posisi di antara sync = anchor + elapsed × speed.
 * - Drift kecil (< [DRIFT_SNAP_MS]) diabaikan agar sweep tidak sawtooth; drift besar
 *   (termasuk seek manual) snap keras ke posisi player.
 * - Pause/buffering membekukan jam tepat di posisi player terakhir.
 */
class LyricsClock {
    private var anchored = false
    private var anchorPosMs: Long = 0L
    private var anchorElapsedMs: Long = 0L
    private var playing: Boolean = false
    private var buffering: Boolean = false
    private var speed: Float = 1f

    /** Selaraskan jam dengan posisi player terbaru. */
    @Synchronized
    fun sync(
        playerPosMs: Long,
        elapsedRealtimeMs: Long,
        isPlaying: Boolean,
        isBuffering: Boolean,
        playbackSpeed: Float,
    ) {
        val safeSpeed = playbackSpeed.coerceIn(0.25f, 4f)
        if (!isPlaying || isBuffering) {
            anchorPosMs = playerPosMs.coerceAtLeast(0L)
            anchorElapsedMs = elapsedRealtimeMs
            playing = false
            buffering = isBuffering
            speed = safeSpeed
            anchored = true
            return
        }
        if (!anchored || !playing) {
            // Belum pernah anchor, atau baru resume dari pause/buffering: jangkar ulang
            // elapsedRealtime di titik ini supaya jeda panjang tak ikut diekstrapolasi.
            reanchor(playerPosMs, elapsedRealtimeMs, safeSpeed)
            playing = true
            buffering = false
            return
        }
        val extrapolated = interpolated(elapsedRealtimeMs)
        val drift = abs(extrapolated - playerPosMs)
        if (drift > DRIFT_SNAP_MS) {
            reanchor(playerPosMs, elapsedRealtimeMs, safeSpeed)
        } else if (safeSpeed != speed) {
            // Ganti kecepatan: jangkar ulang dari hasil ekstrapolasi lama supaya
            // posisi tidak meloncat, lalu kecepatan baru berlaku dari titik ini.
            reanchor(extrapolated, elapsedRealtimeMs, safeSpeed)
        }
        playing = true
        buffering = false
    }

    /** Posisi lirik terinterpolasi pada momen [elapsedRealtimeMs] yang sama. */
    @Synchronized
    fun interpolated(elapsedRealtimeMs: Long): Long {
        if (!anchored) return 0L
        if (!playing || buffering) return anchorPosMs.coerceAtLeast(0L)
        val elapsed = (elapsedRealtimeMs - anchorElapsedMs).coerceAtLeast(0L)
        return (anchorPosMs + (elapsed.toDouble() * speed.toDouble())).toLong().coerceAtLeast(0L)
    }

    /** Lupakan anchor (ganti lagu / lirik baru). */
    @Synchronized
    fun reset() {
        anchored = false
        anchorPosMs = 0L
        anchorElapsedMs = 0L
        playing = false
        buffering = false
        speed = 1f
    }

    private fun reanchor(posMs: Long, elapsedRealtimeMs: Long, playbackSpeed: Float) {
        anchorPosMs = posMs.coerceAtLeast(0L)
        anchorElapsedMs = elapsedRealtimeMs
        speed = playbackSpeed
        anchored = true
    }

    companion object {
        /** Drift di bawah ini dianggap noise ticker dan tidak memicu re-anchor. */
        const val DRIFT_SNAP_MS: Long = 50L
    }
}
