/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.transfer

/**
 * Otak perencanaan transfer: ngatur ukuran part efektif, pembagian rentang byte & slice 512 KiB, SliceBitmask buat resume, state machine job, sama Semaphore ByteBudget buat jagain RAM.
 */

import kotlinx.coroutines.sync.Semaphore
import vaultline.model.JobState
import java.security.SecureRandom

object TransferPlanner {
    const val SLICE_SIZE_BYTES: Int = 512 * 1024
    const val BIG_FILE_THRESHOLD_BYTES: Long = 10L * 1024L * 1024L
    const val DEFAULT_PART_SIZE_MIB: Int = 512
    const val MIN_PART_SIZE_MIB: Int = 64
    const val MAX_PART_SIZE_MIB: Int = 1900

    private val rng = SecureRandom()

    fun effectivePartSizeBytes(preferredMib: Int, identityMaxParts: Int = 4000): Long {
        val clampedMib = preferredMib.coerceIn(MIN_PART_SIZE_MIB, MAX_PART_SIZE_MIB)
        val preferred = clampedMib.toLong() * 1024L * 1024L
        val identityCap = identityMaxParts.toLong() * SLICE_SIZE_BYTES.toLong()
        return minOf(preferred, identityCap)
    }

    fun computePartRanges(totalSize: Long, partSizeBytes: Long): List<LongRange> {
        if (totalSize <= 0L) return emptyList()
        val out = ArrayList<LongRange>()
        var offset = 0L
        while (offset < totalSize) {
            val end = minOf(totalSize, offset + partSizeBytes) - 1L
            out.add(offset..end)
            offset = end + 1L
        }
        return out
    }

    fun sliceCount(partSizeBytes: Long): Int =
        ((partSizeBytes + SLICE_SIZE_BYTES - 1L) / SLICE_SIZE_BYTES).toInt().coerceAtLeast(1)

    fun storedName(originalName: String, partNo: Int, totalParts: Int, randomize: Boolean): String {
        if (randomize) {
            val bytes = ByteArray(16)
            rng.nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }
        return if (totalParts <= 1) originalName else "$originalName.part.${partNo.toString().padStart(3, '0')}"
    }

    fun shouldRolloverChannel(partCountEst: Int, threshold: Int, autoRollover: Boolean): Boolean =
        autoRollover && partCountEst >= threshold

    fun nextRolloverTitle(groupPrefix: String, nextIndex: Int): String =
        "$groupPrefix-${nextIndex.toString().padStart(2, '0')}"
}

class SliceBitmask(val sliceCount: Int, backing: ByteArray? = null) {
    private val bytes: ByteArray = backing?.copyOf() ?: ByteArray((sliceCount + 7) / 8)

    fun isDone(index: Int): Boolean {
        if (index < 0 || index >= sliceCount) return false
        return ((bytes[index / 8].toInt() ushr (index % 8)) and 1) == 1
    }

    fun markDone(index: Int) {
        if (index < 0 || index >= sliceCount) return
        bytes[index / 8] = (bytes[index / 8].toInt() or (1 shl (index % 8))).toByte()
    }

    fun completedCount(): Int {
        var count = 0
        for (i in 0 until sliceCount) if (isDone(i)) count++
        return count
    }

    fun isComplete(): Boolean = completedCount() == sliceCount

    fun toByteArray(): ByteArray = bytes.copyOf()
}

object JobStateMachine {
    private val allowed: Map<JobState, Set<JobState>> = mapOf(
        JobState.QUEUED to setOf(JobState.RUNNING, JobState.PAUSED, JobState.CANCELLED, JobState.FAILED),
        JobState.RUNNING to setOf(JobState.PAUSED, JobState.VERIFYING, JobState.COMPLETED, JobState.FAILED, JobState.CANCELLED),
        JobState.PAUSED to setOf(JobState.QUEUED, JobState.RUNNING, JobState.CANCELLED),
        JobState.VERIFYING to setOf(JobState.COMPLETED, JobState.FAILED, JobState.CANCELLED, JobState.QUEUED),
        JobState.FAILED to setOf(JobState.QUEUED, JobState.CANCELLED),
        JobState.COMPLETED to emptySet(),
        JobState.CANCELLED to emptySet(),
    )

    fun canTransition(from: JobState, to: JobState): Boolean = to in (allowed[from] ?: emptySet())

    fun requireTransition(from: JobState, to: JobState): JobState {
        require(canTransition(from, to)) { "Illegal job transition: $from -> $to" }
        return to
    }
}

class ByteBudget(limitBytes: Long = 64L * 1024L * 1024L) {
    private val permits = (limitBytes / CHUNK_UNIT).toInt().coerceAtLeast(1)
    private val semaphore = Semaphore(permits)

    suspend fun <T> withReservation(bytes: Long, block: suspend () -> T): T {
        val needed = ((bytes + CHUNK_UNIT - 1L) / CHUNK_UNIT).toInt().coerceIn(1, permits)
        repeat(needed) { semaphore.acquire() }
        return try {
            block()
        } finally {
            repeat(needed) { semaphore.release() }
        }
    }

    companion object {
        private const val CHUNK_UNIT = 512L * 1024L
    }
}
