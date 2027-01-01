package vaultline.tl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage 4: codec waveform 5-bit (pack/unpack/fromPeakAmplitudes/bucketize). */
class ChatWaveformTest {

    @Test
    fun roundTripPreservesSamples() {
        val samples = listOf(0, 1, 31, 17, 5, 9, 31, 0, 12)
        val packed = ChatWaveform.pack(samples)
        val unpacked = ChatWaveform.unpack(packed)
        assertEquals(samples, unpacked.take(samples.size))
    }

    @Test
    fun emptyInputs() {
        assertEquals(0, ChatWaveform.pack(emptyList()).size)
        assertTrue(ChatWaveform.unpack(ByteArray(0)).isEmpty())
        assertEquals(0, ChatWaveform.fromPeakAmplitudes(FloatArray(0)).size)
        assertEquals(listOf(0, 0, 0), ChatWaveform.bucketize(emptyList(), 3))
    }

    @Test
    fun clampsOutOfRange() {
        val packed = ChatWaveform.pack(listOf(-5, 999))
        assertEquals(listOf(0, 31), ChatWaveform.unpack(packed).take(2))
    }

    @Test
    fun fromPeakAmplitudesScales() {
        val bytes = ChatWaveform.fromPeakAmplitudes(floatArrayOf(0f, 1f, 0.5f, Float.NaN))
        val samples = ChatWaveform.unpack(bytes)
        assertEquals(0, samples[0])
        assertEquals(31, samples[1])
        assertEquals(15, samples[2])
        assertEquals(0, samples[3])
    }

    @Test
    fun bucketizeProducesExactBarCount() {
        assertEquals(28, ChatWaveform.bucketize((1..100).toList(), 28).size)
        assertEquals(5, ChatWaveform.bucketize(listOf(7), 5).size)
        assertTrue(ChatWaveform.bucketize(listOf(1, 2, 3), 0).isEmpty())
        // peak-preserving: bar covering sample 31 must be 31.
        val buckets = ChatWaveform.bucketize(listOf(0, 31, 0, 0), 2)
        assertEquals(31, buckets[0])
    }
}
