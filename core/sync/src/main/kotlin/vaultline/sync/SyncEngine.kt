/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.sync

/**
 * Format wire TDSY (header 16 byte + gzip + cek SHA-256 anti zip-bomb) bareng DeterministicMerger berbasis Lamport clock dan tombstone biar katalog tetap sinkron walau urutan pesan sync acak-acakan.
 */

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import vaultline.model.FileNames
import vaultline.model.FileStatus
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Serializable
data class SyncOp(
    val opId: String,
    val deviceId: String,
    val lamportTs: Long,
    val kind: String,
    val targetId: String,
    val name: String? = null,
    val parentId: String? = null,
    val bookmarked: Boolean? = null,
    val viewPositionMs: Long? = null,
    val viewDurationMs: Long? = null,
)

data class MergeItemState(
    val id: String,
    val name: String,
    val parentId: String?,
    val status: FileStatus,
    val bookmarked: Boolean,
    val viewPositionMs: Long,
    val viewDurationMs: Long,
    val nameVersion: Pair<Long, String> = 0L to "",
    val statusVersion: Pair<Long, String> = 0L to "",
    val bookmarkVersion: Pair<Long, String> = 0L to "",
    val viewVersion: Pair<Long, String> = 0L to "",
)

object SyncWireFormat {
    private val magic = byteArrayOf('T'.code.toByte(), 'D'.code.toByte(), 'S'.code.toByte(), 'Y'.code.toByte())
    const val FORMAT_VERSION: Short = 1
    const val FLAG_GZIP: Short = 1
    const val MAX_DECOMPRESSED_BYTES: Long = 1024L * 1024L * 1024L
    const val MAX_RATIO: Long = 200L

    fun encodeSnapshotCaption(devId: String, lamport: Long, coversMsgId: Int, seq: Int, total: Int, sha256: String): String =
        "#td-snap-v1 dev=$devId lamport=$lamport covers=$coversMsgId seq=$seq/$total sha256=$sha256"

    fun encodeDeltaCaption(devId: String, fromLamport: Long, toLamport: Long, ops: Int, sha256: String): String =
        "#td-delta-v1 dev=$devId from=$fromLamport to=$toLamport ops=$ops sha256=$sha256"

    fun wrapPayload(rawJsonl: ByteArray): Pair<ByteArray, String> {
        val rawLen = rawJsonl.size.toLong()
        val gzipOut = ByteArrayOutputStream()
        GZIPOutputStream(gzipOut).use { it.write(rawJsonl) }
        val compressed = gzipOut.toByteArray()
        val header = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
            .put(magic)
            .putShort(FORMAT_VERSION)
            .putShort(FLAG_GZIP)
            .putLong(rawLen)
            .array()
        val full = header + compressed
        val sha = MessageDigest.getInstance("SHA-256").digest(full).joinToString("") { "%02x".format(it) }
        return full to sha
    }

    fun unwrapPayload(payload: ByteArray, expectedSha256: String): ByteArray {
        val actualSha = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        require(MessageDigest.isEqual(actualSha.toByteArray(), expectedSha256.lowercase().toByteArray())) {
            "Sync payload SHA-256 mismatch"
        }
        require(payload.size >= 16) { "Sync payload too short" }
        val header = ByteBuffer.wrap(payload, 0, 16).order(ByteOrder.BIG_ENDIAN)
        val m = ByteArray(4)
        header.get(m)
        require(m.contentEquals(magic)) { "Invalid sync magic" }
        val ver = header.short
        require(ver == FORMAT_VERSION) { "Unsupported sync format version: $ver" }
        val flags = header.short
        val declaredLen = header.long
        require(declaredLen in 0..MAX_DECOMPRESSED_BYTES) { "Sync declared length exceeds safety cap" }
        val compressed = payload.copyOfRange(16, payload.size)
        if ((flags.toInt() and FLAG_GZIP.toInt()) == 0) return compressed
        val maxAllowed = minOf(MAX_DECOMPRESSED_BYTES, compressed.size.toLong().coerceAtLeast(1L) * MAX_RATIO)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        GZIPInputStream(ByteArrayInputStream(compressed)).use { gis ->
            var total = 0L
            while (true) {
                val n = gis.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxAllowed) error("Sync payload exceeded zip-bomb limit")
                out.write(buf, 0, n)
            }
        }
        return out.toByteArray()
    }
}

class DeterministicMerger {
    private val json = Json { ignoreUnknownKeys = true }
    val items: LinkedHashMap<String, MergeItemState> = LinkedHashMap()
    val tombstones: HashSet<String> = HashSet()
    val appliedOps: HashSet<String> = HashSet()

    fun applyAll(ops: List<SyncOp>) {
        val sorted = ops.sortedWith(compareBy({ it.lamportTs }, { it.deviceId }, { it.opId }))
        for (op in sorted) apply(op)
    }

    fun apply(op: SyncOp) {
        if (!appliedOps.add(op.opId)) return
        if (op.targetId in tombstones) return
        val ver = op.lamportTs to op.deviceId
        when (op.kind) {
            "Purge" -> {
                tombstones.add(op.targetId)
                items.remove(op.targetId)
            }
            "CreateFolder", "PutFile" -> {
                if (op.targetId !in items) {
                    val baseName = op.name ?: "untitled"
                    val resolvedName = resolveConflictName(op.parentId, baseName, op.targetId, op.deviceId)
                    items[op.targetId] = MergeItemState(
                        id = op.targetId,
                        name = resolvedName,
                        parentId = op.parentId,
                        status = FileStatus.ACTIVE,
                        bookmarked = op.bookmarked ?: false,
                        viewPositionMs = op.viewPositionMs ?: 0L,
                        viewDurationMs = op.viewDurationMs ?: 0L,
                        nameVersion = ver,
                        statusVersion = ver,
                        bookmarkVersion = ver,
                        viewVersion = ver,
                    )
                }
            }
            "Rename" -> {
                val cur = items[op.targetId] ?: return
                if (compareVer(ver, cur.nameVersion) > 0 && op.name != null) {
                    val resolved = resolveConflictName(cur.parentId, op.name, cur.id, op.deviceId)
                    items[op.targetId] = cur.copy(name = resolved, nameVersion = ver)
                }
            }
            "Move" -> {
                val cur = items[op.targetId] ?: return
                if (compareVer(ver, cur.nameVersion) > 0) {
                    val targetParent = if (wouldCreateCycle(cur.id, op.parentId)) null else op.parentId
                    val resolved = resolveConflictName(targetParent, cur.name, cur.id, op.deviceId)
                    items[op.targetId] = cur.copy(parentId = targetParent, name = resolved, nameVersion = ver)
                }
            }
            "Trash" -> {
                val cur = items[op.targetId] ?: return
                if (compareVer(ver, cur.statusVersion) > 0) {
                    items[op.targetId] = cur.copy(status = FileStatus.TRASHED, statusVersion = ver)
                }
            }
            "Restore" -> {
                val cur = items[op.targetId] ?: return
                if (cur.status != FileStatus.DELETION_PENDING && compareVer(ver, cur.statusVersion) > 0) {
                    items[op.targetId] = cur.copy(status = FileStatus.ACTIVE, statusVersion = ver)
                }
            }
            "SetBookmark" -> {
                val cur = items[op.targetId] ?: return
                if (compareVer(ver, cur.bookmarkVersion) > 0 && op.bookmarked != null) {
                    items[op.targetId] = cur.copy(bookmarked = op.bookmarked, bookmarkVersion = ver)
                }
            }
            "SetViewState" -> {
                val cur = items[op.targetId] ?: return
                if (compareVer(ver, cur.viewVersion) > 0) {
                    items[op.targetId] = cur.copy(
                        viewPositionMs = op.viewPositionMs ?: cur.viewPositionMs,
                        viewDurationMs = op.viewDurationMs ?: cur.viewDurationMs,
                        viewVersion = ver,
                    )
                }
            }
        }
    }

    fun exportJsonl(ops: List<SyncOp>): ByteArray =
        ops.joinToString("\n") { json.encodeToString(it) }.toByteArray(Charsets.UTF_8)

    fun parseJsonl(bytes: ByteArray): List<SyncOp> =
        bytes.toString(Charsets.UTF_8).lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { json.decodeFromString<SyncOp>(it) }
            .toList()

    private fun resolveConflictName(parentId: String?, candidate: String, selfId: String, deviceId: String): String {
        val conflict = items.values.any {
            it.id != selfId && it.status == FileStatus.ACTIVE && it.parentId == parentId && it.name == candidate
        }
        return if (conflict) FileNames.conflictName(candidate, deviceId) else candidate
    }

    private fun wouldCreateCycle(movingId: String, targetParent: String?): Boolean {
        var cur = targetParent
        var guard = 0
        while (cur != null && guard < 128) {
            if (cur == movingId) return true
            cur = items[cur]?.parentId
            guard++
        }
        return false
    }

    private fun compareVer(a: Pair<Long, String>, b: Pair<Long, String>): Int {
        val cmp = a.first.compareTo(b.first)
        return if (cmp != 0) cmp else a.second.compareTo(b.second)
    }
}
