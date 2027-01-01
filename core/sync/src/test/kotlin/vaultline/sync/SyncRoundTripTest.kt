/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.FileStatus

class SyncRoundTripTest {

    private fun op(
        opId: String,
        kind: String,
        targetId: String,
        lamport: Long = 1L,
        device: String = "dev-A",
        name: String? = null,
        parentId: String? = null,
        bookmarked: Boolean? = null,
        viewPositionMs: Long? = null,
        viewDurationMs: Long? = null,
    ): SyncOp = SyncOp(
        opId = opId,
        deviceId = device,
        lamportTs = lamport,
        kind = kind,
        targetId = targetId,
        name = name,
        parentId = parentId,
        bookmarked = bookmarked,
        viewPositionMs = viewPositionMs,
        viewDurationMs = viewDurationMs,
    )

    @Test
    fun jsonlRoundTripPreservesOps() {
        val merger = DeterministicMerger()
        val ops = listOf(
            op("op-1", "PutFile", "file-1", lamport = 1L, name = "movie.mp4", bookmarked = true, viewPositionMs = 1500L, viewDurationMs = 90000L),
            op("op-2", "CreateFolder", "folder-1", lamport = 2L, name = "Film"),
            op("op-3", "Rename", "file-1", lamport = 3L, name = "film-final.mp4"),
            op("op-4", "SetBookmark", "file-1", lamport = 4L, bookmarked = false),
        )
        val encoded = merger.exportJsonl(ops)
        val decoded = merger.parseJsonl(encoded)
        assertEquals(ops, decoded)
        // Baris kosong diabaikan parser.
        val withBlanks = merger.parseJsonl(encoded + "\n\n".toByteArray(Charsets.UTF_8))
        assertEquals(ops, withBlanks)
        // JSON rusak ditolak.
        assertThrows(Exception::class.java) {
            merger.parseJsonl("{bukan json".toByteArray(Charsets.UTF_8))
        }
    }

    private fun mergerWithFile(): DeterministicMerger {
        val m = DeterministicMerger()
        m.apply(op("c1", "PutFile", "file-1", lamport = 1L, name = "movie.mp4"))
        return m
    }

    @Test
    fun mergerCreateRenameAndStaleVersionIgnored() {
        val m = mergerWithFile()
        assertEquals(FileStatus.ACTIVE, m.items["file-1"]!!.status)
        assertEquals("movie.mp4", m.items["file-1"]!!.name)
        // Rename lebih baru menang.
        m.apply(op("r1", "Rename", "file-1", lamport = 5L, name = "baru.mp4"))
        assertEquals("baru.mp4", m.items["file-1"]!!.name)
        // Rename lebih lama ditolak (versi tetap).
        m.apply(op("r2", "Rename", "file-1", lamport = 2L, name = "lama.mp4"))
        assertEquals("baru.mp4", m.items["file-1"]!!.name)
        // Rename device lain dengan lamport sama tapi deviceId lebih kecil: kalah urutan leksikografis pair.
        m.apply(op("r3", "Rename", "file-1", lamport = 5L, device = "dev-0", name = "kalah.mp4"))
        assertEquals("baru.mp4", m.items["file-1"]!!.name)
        m.apply(op("r4", "Rename", "file-1", lamport = 5L, device = "dev-Z", name = "menang.mp4"))
        assertEquals("menang.mp4", m.items["file-1"]!!.name)
    }

    @Test
    fun mergerDuplicateOpIdAppliedOnce() {
        val m = mergerWithFile()
        m.apply(op("dup", "Rename", "file-1", lamport = 9L, name = "pertama.mp4"))
        // opId sama dengan payload berbeda -> diabaikan.
        m.apply(op("dup", "Rename", "file-1", lamport = 10L, name = "kedua.mp4"))
        assertEquals("pertama.mp4", m.items["file-1"]!!.name)
    }

    @Test
    fun mergerTrashRestoreBookmarkView() {
        val m = mergerWithFile()
        m.apply(op("t1", "Trash", "file-1", lamport = 2L))
        assertEquals(FileStatus.TRASHED, m.items["file-1"]!!.status)
        m.apply(op("t2", "Restore", "file-1", lamport = 3L))
        assertEquals(FileStatus.ACTIVE, m.items["file-1"]!!.status)
        m.apply(op("b1", "SetBookmark", "file-1", lamport = 4L, bookmarked = true))
        assertTrue(m.items["file-1"]!!.bookmarked)
        m.apply(op("v1", "SetViewState", "file-1", lamport = 5L, viewPositionMs = 42000L, viewDurationMs = 100000L))
        assertEquals(42000L, m.items["file-1"]!!.viewPositionMs)
        assertEquals(100000L, m.items["file-1"]!!.viewDurationMs)
        // View state basi ditolak.
        m.apply(op("v0", "SetViewState", "file-1", lamport = 1L, viewPositionMs = 1L, viewDurationMs = 1L))
        assertEquals(42000L, m.items["file-1"]!!.viewPositionMs)
    }

    @Test
    fun mergerPurgeTombstonesTargetForever() {
        val m = mergerWithFile()
        m.apply(op("p1", "Purge", "file-1", lamport = 2L))
        assertFalse(m.items.containsKey("file-1"))
        assertTrue(m.tombstones.contains("file-1"))
        // Create ulang target yang sama ditolak walau lamport lebih baru.
        m.apply(op("c2", "PutFile", "file-1", lamport = 99L, name = "hidup-lagi.mp4"))
        assertFalse(m.items.containsKey("file-1"))
    }

    @Test
    fun mergerNameConflictResolvedWithDeviceSuffix() {
        val m = DeterministicMerger()
        m.apply(op("c1", "PutFile", "file-1", lamport = 1L, name = "laporan.pdf"))
        m.apply(op("c2", "PutFile", "file-2", lamport = 2L, device = "dev-B123456", name = "laporan.pdf"))
        val second = m.items["file-2"]!!.name
        assertTrue("nama konflik harus ber-sufiks: $second", second.startsWith("laporan (conflict "))
        assertTrue(second.endsWith(").pdf"))
        // File pertama tidak berubah.
        assertEquals("laporan.pdf", m.items["file-1"]!!.name)
    }

    @Test
    fun mergerMoveCycleGuard() {
        val m = DeterministicMerger()
        m.apply(op("c1", "CreateFolder", "folder-A", lamport = 1L, name = "A"))
        m.apply(op("c2", "CreateFolder", "folder-B", lamport = 2L, name = "B", parentId = "folder-A"))
        assertEquals("folder-A", m.items["folder-B"]!!.parentId)
        // Pindah A ke bawah B sendiri -> siklus, parent ditolak (null).
        m.apply(op("m1", "Move", "folder-A", lamport = 3L, parentId = "folder-B"))
        assertEquals(null, m.items["folder-A"]!!.parentId)
        // Pindah biasa tetap bekerja.
        m.apply(op("c3", "CreateFolder", "folder-C", lamport = 4L, name = "C"))
        m.apply(op("m2", "Move", "folder-B", lamport = 5L, parentId = "folder-C"))
        assertEquals("folder-C", m.items["folder-B"]!!.parentId)
    }

    @Test
    fun mergerApplyAllSortsByLamportDeviceOp() {
        val m = DeterministicMerger()
        // Sengaja tidak urut: Rename (lamport 2) dikirim sebelum PutFile (lamport 1).
        m.applyAll(
            listOf(
                op("r1", "Rename", "file-1", lamport = 2L, name = "hasil.mp4"),
                op("c1", "PutFile", "file-1", lamport = 1L, name = "awal.mp4"),
            ),
        )
        assertEquals("hasil.mp4", m.items["file-1"]!!.name)
    }

    @Test
    fun wireFormatCaptionsExact() {
        assertEquals(
            "#td-snap-v1 dev=dev-A lamport=42 covers=9001 seq=2/5 sha256=abc123",
            SyncWireFormat.encodeSnapshotCaption("dev-A", 42L, 9001, 2, 5, "abc123"),
        )
        assertEquals(
            "#td-delta-v1 dev=dev-A from=10 to=42 ops=7 sha256=def456",
            SyncWireFormat.encodeDeltaCaption("dev-A", 10L, 42L, 7, "def456"),
        )
    }

    @Test
    fun wireFormatWrapUnwrapRoundTrip() {
        val raw = "baris op satu\nbaris op dua\n".toByteArray(Charsets.UTF_8)
        val (payload, sha) = SyncWireFormat.wrapPayload(raw)
        assertEquals(64, sha.length)
        assertTrue(payload.contentEquals(payload.copyOf()))
        val back = SyncWireFormat.unwrapPayload(payload, sha)
        assertTrue(raw.contentEquals(back))
        // Payload kosong juga round-trip.
        val (p0, s0) = SyncWireFormat.wrapPayload(ByteArray(0))
        assertEquals(0, SyncWireFormat.unwrapPayload(p0, s0).size)
    }

    @Test
    fun wireFormatRejectsTamperAndWrongSha() {
        val raw = "payload rahasia".toByteArray(Charsets.UTF_8)
        val (payload, sha) = SyncWireFormat.wrapPayload(raw)
        // SHA salah.
        assertThrows(IllegalArgumentException::class.java) {
            SyncWireFormat.unwrapPayload(payload, "0".repeat(64))
        }
        // Byte dibalik -> SHA tidak cocok.
        val tampered = payload.copyOf()
        tampered[20] = (tampered[20].toInt() xor 0xFF).toByte()
        assertThrows(IllegalArgumentException::class.java) {
            SyncWireFormat.unwrapPayload(tampered, sha)
        }
        // Payload terlalu pendek (dengan SHA yang benar-benar cocok untuk payload pendek itu).
        val shortPayload = byteArrayOf(1, 2, 3)
        val shortSha = java.security.MessageDigest.getInstance("SHA-256")
            .digest(shortPayload).joinToString("") { "%02x".format(it) }
        assertThrows(IllegalArgumentException::class.java) {
            SyncWireFormat.unwrapPayload(shortPayload, shortSha)
        }
    }

    private fun sha256Hex(bytes: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun craftPayload(declaredLen: Long, gzipBody: ByteArray, magic: ByteArray = byteArrayOf('T'.code.toByte(), 'D'.code.toByte(), 'S'.code.toByte(), 'Y'.code.toByte())): Pair<ByteArray, String> {
        val header = java.nio.ByteBuffer.allocate(16).order(java.nio.ByteOrder.BIG_ENDIAN)
            .put(magic)
            .putShort(1)
            .putShort(SyncWireFormat.FLAG_GZIP)
            .putLong(declaredLen)
            .array()
        val full = header + gzipBody
        return full to sha256Hex(full)
    }

    private fun gzipOf(data: ByteArray): ByteArray {
        val bos = java.io.ByteArrayOutputStream()
        java.util.zip.GZIPOutputStream(bos).use { it.write(data) }
        return bos.toByteArray()
    }

    @Test
    fun wireFormatZipBombGuard() {
        // Gzip kecil yang mengembang jauh melampaui rasio 200x -> ditolak saat dekompresi.
        val zeros = ByteArray(300_000)
        val gz = gzipOf(zeros)
        assertTrue("gzip nol harus kecil: ${gz.size}", gz.size < 5_000)
        val (bombPayload, bombSha) = craftPayload(declaredLen = 300_000L, gzipBody = gz)
        assertThrows(IllegalStateException::class.java) {
            SyncWireFormat.unwrapPayload(bombPayload, bombSha)
        }
        // declaredLen di atas cap 1 GiB ditolak sebelum dekompresi.
        val (hugePayload, hugeSha) = craftPayload(declaredLen = SyncWireFormat.MAX_DECOMPRESSED_BYTES + 1L, gzipBody = gz)
        assertThrows(IllegalArgumentException::class.java) {
            SyncWireFormat.unwrapPayload(hugePayload, hugeSha)
        }
        // Magic salah (SHA tetap benar untuk payload itu) ditolak.
        val (badMagicPayload, badMagicSha) = craftPayload(
            declaredLen = 3L,
            gzipBody = gzipOf("abc".toByteArray(Charsets.UTF_8)),
            magic = byteArrayOf(1, 2, 3, 4),
        )
        assertThrows(IllegalArgumentException::class.java) {
            SyncWireFormat.unwrapPayload(badMagicPayload, badMagicSha)
        }
        // Rasio wajar (payload scan normal) tetap lolos.
        val rawNormal = "baris jsonl biasa untuk sinkronisasi".repeat(50).toByteArray(Charsets.UTF_8)
        val normal = gzipOf(rawNormal)
        val (okPayload, okSha) = craftPayload(declaredLen = rawNormal.size.toLong(), gzipBody = normal)
        val out = SyncWireFormat.unwrapPayload(okPayload, okSha)
        assertEquals("baris jsonl biasa untuk sinkronisasi".repeat(50), String(out, Charsets.UTF_8))
    }
}
