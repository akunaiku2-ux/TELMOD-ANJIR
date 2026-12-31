/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl.codegen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipTableEmitterTest {

    @Test
    fun specForMapsKindsAndConditionals() {
        val c = TlCombinator(
            name = "message",
            id = 0x7600b9d3,
            isFunction = false,
            typeParams = emptyList(),
            params = listOf(
                TlParam("flags", "#"),
                TlParam("id", "int"),
                TlParam("peer_id", "Peer"),
                TlParam("title", "string", flagsField = "flags", flagBit = 3),
                TlParam("scores", "Vector<long>"),
                TlParam("items", "Vector<Message>"),
                TlParam("ok", "true", flagsField = "flags", flagBit = 1),
                TlParam("rank", "string", flagsField = "flags2", flagBit = 12),
                TlParam("hash", "bytes", flagsField = "flags2", flagBit = 0),
            ),
            resultType = "Message",
        )
        // f i x | F003 s | vl | V | (true skipped) | F112 s | F100 s
        assertEquals("fixF003svlVF112sF100s", SkipTableEmitter.specFor(c))
    }

    @Test
    fun emitIncludesRootClosureAndExcludesUnrelatedTypes() {
        val schema = """
            peerUser#59511722 user_id:long = Peer;
            user#b1b8cc83 flags:# id:long = User;
            message#7600b9d3 flags:# id:int peer:Peer = Message;
            zzzThing#11111111 x:int = ZzzThing;
            ---functions---
            messages.getHistory#4423e6c5 peer:InputPeer = messages.Messages;
        """.trimIndent()
        val all = TlParser().parse(schema)
        val emitted = SkipTableEmitter.emit(all)
        assertTrue(emitted.contains("0x7600b9d3L.toInt() to \"fix\""))
        assertTrue(emitted.contains("0x59511722L.toInt() to \"l\""))
        assertFalse(emitted.contains("0x11111111"))
    }
}
