/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Codec waveform pesan suara Telegram: setiap sampel adalah nilai 5-bit
 * (0..31) yang dipadatkan LSB-first ke dalam byte stream. Dipakai untuk
 * `documentAttributeAudio.waveform` pada catatan suara yang direkam
 * (API 29+ OGG/Opus maupun fallback AAC API 26–28) dan untuk menggambar
 * scrubber gelombang di bubble pemutar.
 */
object ChatWaveform {

    const val BITS_PER_SAMPLE: Int = 5
    const val MAX_SAMPLE: Int = 31

    /** Padatkan sampel amplitudo (diclamp 0..31) menjadi byte waveform. */
    fun pack(samples: List<Int>): ByteArray {
        if (samples.isEmpty()) return ByteArray(0)
        val out = ByteArray((samples.size * BITS_PER_SAMPLE + 7) / 8)
        var bitPos = 0
        for (raw in samples) {
            val value = raw.coerceIn(0, MAX_SAMPLE)
            var v = value
            var remaining = BITS_PER_SAMPLE
            while (remaining > 0) {
                val byteIndex = bitPos shr 3
                val bitIndex = bitPos and 7
                val take = minOf(remaining, 8 - bitIndex)
                val mask = (1 shl take) - 1
                out[byteIndex] = (out[byteIndex].toInt() or ((v and mask) shl bitIndex)).toByte()
                v = v ushr take
                remaining -= take
                bitPos += take
            }
        }
        return out
    }

    /** Uraikan byte waveform menjadi sampel 0..31 (sebanyak yang muat). */
    fun unpack(bytes: ByteArray): List<Int> {
        if (bytes.isEmpty()) return emptyList()
        val count = bytes.size * 8 / BITS_PER_SAMPLE
        val out = ArrayList<Int>(count)
        var bitPos = 0
        repeat(count) {
            var value = 0
            var shift = 0
            var remaining = BITS_PER_SAMPLE
            while (remaining > 0) {
                val byteIndex = bitPos shr 3
                val bitIndex = bitPos and 7
                val take = minOf(remaining, 8 - bitIndex)
                val mask = (1 shl take) - 1
                val chunk = (bytes[byteIndex].toInt() ushr bitIndex) and mask
                value = value or (chunk shl shift)
                shift += take
                remaining -= take
                bitPos += take
            }
            out.add(value)
        }
        return out
    }

    /** Konversi puncak amplitudo RMS hasil rekaman (0f..1f) ke byte waveform. */
    fun fromPeakAmplitudes(peaks: FloatArray): ByteArray {
        if (peaks.isEmpty()) return ByteArray(0)
        val samples = List(peaks.size) { i ->
            val p = peaks[i]
            val scaled = if (p.isNaN() || p <= 0f) 0 else (p.coerceAtMost(1f) * MAX_SAMPLE.toFloat()).toInt()
            scaled.coerceIn(0, MAX_SAMPLE)
        }
        return pack(samples)
    }

    /** Normalisasi batch amplitudo rekaman menjadi tepat [barCount] batang. */
    fun bucketize(samples: List<Int>, barCount: Int): List<Int> {
        if (barCount <= 0) return emptyList()
        if (samples.isEmpty()) return List(barCount) { 0 }
        if (samples.size <= barCount) return samples + List(barCount - samples.size) { 0 }
        val out = ArrayList<Int>(barCount)
        for (bar in 0 until barCount) {
            val from = bar * samples.size / barCount
            val to = ((bar + 1) * samples.size / barCount).coerceAtLeast(from + 1)
            var peak = 0
            for (i in from until minOf(to, samples.size)) {
                if (samples[i] > peak) peak = samples[i]
            }
            out.add(peak)
        }
        return out
    }
}
