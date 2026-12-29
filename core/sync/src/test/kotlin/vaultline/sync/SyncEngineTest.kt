/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.sync

/**
 * Tes ringkas buat mastiin payload TDSY lolos round-trip SHA-256, merge Lamport konvergen meski ops dibalik, dan item yang udah di-purge nggak hidup lagi gegara tombstone.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.FileStatus

class SyncEngineTest {
    @Test
    fun `wire format round trips gzipped jsonl with sha256 verification`() {
        val raw = """{"opId":"op1","deviceId":"d1","lamportTs":1,"kind":"CreateFolder","targetId":"f1","name":"Docs"}"""
            .toByteArray(Charsets.UTF_8)
        val (wrapped, sha) = SyncWireFormat.wrapPayload(raw)
        val unwrapped = SyncWireFormat.unwrapPayload(wrapped, sha)
        assertArrayEquals(raw, unwrapped)
    }

    @Test
    fun `deterministic merger converges regardless of arrival order`() {
        val ops = listOf(
            SyncOp("op1", "devA", 1L, "CreateFolder", "f1", name = "Alpha"),
            SyncOp("op2", "devA", 2L, "Rename", "f1", name = "Beta"),
            SyncOp("op3", "devB", 2L, "Rename", "f1", name = "Gamma"),
            SyncOp("op4", "devA", 3L, "SetBookmark", "f1", bookmarked = true),
            SyncOp("op5", "devB", 4L, "Trash", "f1"),
        )
        val m1 = DeterministicMerger().apply { applyAll(ops) }
        val m2 = DeterministicMerger().apply { applyAll(ops.reversed()) }

        assertEquals(m1.items["f1"]?.name, m2.items["f1"]?.name)
        assertEquals("Gamma", m1.items["f1"]?.name)
        assertEquals(true, m1.items["f1"]?.bookmarked)
        assertEquals(FileStatus.TRASHED, m1.items["f1"]?.status)
    }

    @Test
    fun `purge tombstone blocks resurrection`() {
        val ops = listOf(
            SyncOp("op1", "devA", 1L, "CreateFolder", "f1", name = "Docs"),
            SyncOp("op2", "devA", 2L, "Purge", "f1"),
            SyncOp("op3", "devB", 10L, "Rename", "f1", name = "Resurrected"),
        )
        val merger = DeterministicMerger().apply { applyAll(ops) }
        assertTrue("f1" in merger.tombstones)
        assertTrue("f1" !in merger.items)
    }
}
