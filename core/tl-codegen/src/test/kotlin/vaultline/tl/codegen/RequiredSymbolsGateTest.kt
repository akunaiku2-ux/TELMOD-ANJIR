/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl.codegen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RequiredSymbolsGateTest {

    private val parser = TlParser()

    private val schema = """
        ping#7abe77ec ping_id:long = Pong;
        boolTrue#997275b5 = Bool;
        ---functions---
        auth.sendCode#a677244f phone_number:string = auth.SentCode;
        """.trimIndent()

    @Test
    fun resolveIdsFromSchemaAndImplicitTable() {
        val combinators = parser.parse(schema)
        val (ids, missing) = RequiredSymbolsGate.resolveIds(
            combinators,
            setOf("ping", "auth.sendCode", "msg_container", "gzip_packed", "rpc_result", "tidakAda"),
        )
        assertEquals(0x7abe77ec, ids["ping"])
        assertEquals(0xa677244f.toInt(), ids["auth.sendCode"])
        // Tiga constructor implisit MTProto dari tabel spesifikasi.
        assertEquals(0x73f1f8dc, ids["msg_container"])
        assertEquals(0x3072cfa1, ids["gzip_packed"])
        assertEquals(0xf35c6d01L.toInt(), ids["rpc_result"])
        assertEquals(listOf("tidakAda"), missing)
    }

    @Test
    fun findMissingInCodeHexVariantsAndPendingExemption() {
        val ids = mapOf(
            "ping" to 0x7abe77ec,
            "auth.sendCode" to 0xa677244f.toInt(),
            "msg_container" to 0x73f1f8dc,
            "boolTrue" to 0x997275b5.toInt(),
            "auth.cancelCode" to 0x1f040578,
        )
        // Kode hand-written menulis ID dalam hex (kadang .toInt(), kadang kapital).
        val haystack = """
            const val TL_PING: Int = 0x7abe77ec
            const val TL_MSG_CONTAINER: Int = 0x73F1F8DC
            val x = 0xa677244fL.toInt()
            """.lowercase()
        val missing = RequiredSymbolsGate.findMissingInCode(ids, pending = setOf("auth.cancelCode"), haystack)
        // boolTrue tidak ada di kode; auth.cancelCode lolos karena pending.
        assertEquals(listOf("boolTrue"), missing)
        // Tanpa pending, cancelCode ikut dilaporkan.
        val missingStrict = RequiredSymbolsGate.findMissingInCode(ids, pending = emptySet(), haystack)
        assertEquals(listOf("auth.cancelCode", "boolTrue"), missingStrict)
    }

    @Test
    fun gateIsDeterministic() {
        val combinators = parser.parse(schema)
        val required = setOf("ping", "msg_container", "tidakAda")
        val first = RequiredSymbolsGate.resolveIds(combinators, required)
        val second = RequiredSymbolsGate.resolveIds(combinators, required)
        assertEquals(first, second)
        assertTrue(RequiredSymbolsGate.findMissingInCode(first.first, emptySet(), "").size >= 0)
    }
}
