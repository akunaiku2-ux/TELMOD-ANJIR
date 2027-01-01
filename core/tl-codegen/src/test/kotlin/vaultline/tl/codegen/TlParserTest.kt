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

class TlParserTest {

    private val parser = TlParser()

    private val sampleSchema = """
        // contoh skema
        boolTrue#997275b5 = Bool;
        boolFalse#bc799737 = Bool;
        ---types---
        codeSettings#ad253d78 flags:# allow_flashcall:flags.0?true current_number:flags.1?true = CodeSettings;
        auth.sentCodeTypeSms#c000bba2 length:int = auth.SentCodeType;
        auth.sentCode#5e002502 flags:# type:auth.SentCodeType phone_code_hash:string = auth.SentCode;
        peerUser#59511722 user_id:long = Peer;
        inputPeerSelf#7da07ec9 = InputPeer;
        vector#1cb5c415 {t:Type} n:int arr:Vector<t> = Vector<t>;
        ---functions---
        auth.sendCode#a677244f phone_number:string api_id:int api_hash:string settings:CodeSettings = auth.SentCode;
        messages.getHistory#4423e6c5 flags:# peer:InputPeer offset_id:int offset_date:int add_offset:int limit:int max_id:int min_id:int hash:long = messages.Messages;
        """.trimIndent()

    @Test
    fun parseSectionsFlagsAndTypeParams() {
        val parsed = parser.parse(sampleSchema)
        assertEquals(10, parsed.size)
        val byName = parsed.associateBy { it.name }
        assertFalse(byName.getValue("boolTrue").isFunction)
        assertFalse(byName.getValue("codeSettings").isFunction)
        assertTrue(byName.getValue("auth.sendCode").isFunction)
        assertTrue(byName.getValue("messages.getHistory").isFunction)

        val sendCode = byName.getValue("auth.sendCode")
        assertEquals(0xa677244f.toInt(), sendCode.id)
        assertEquals(listOf("phone_number", "api_id", "api_hash", "settings"), sendCode.params.map { it.name })
        assertEquals("auth.SentCode", sendCode.resultType)

        val settings = byName.getValue("codeSettings")
        val flash = settings.params.first { it.name == "allow_flashcall" }
        assertEquals("flags", flash.flagsField)
        assertEquals(0, flash.flagBit)
        assertEquals("true", flash.typeRaw)

        val vector = byName.getValue("vector")
        // Token {t:Type} dibuang kurungnya utuh oleh parser -> "t:Type".
        assertEquals(listOf("t:Type"), vector.typeParams)
        assertEquals(0x1cb5c415, vector.id)
    }

    @Test
    fun parseIsDeterministic() {
        assertEquals(parser.parse(sampleSchema), parser.parse(sampleSchema))
    }

    @Test
    fun crc32MatchesOfficialConstructorIds() {
        // Deklarasi persis seperti di berkas skema resmi; CRC32 hasil normalisasi
        // harus sama dengan ID resmi yang dideklarasikan.
        val vectors = listOf(
            "boolTrue#997275b5 = Bool;" to 0x997275b5,
            "boolFalse#bc799737 = Bool;" to 0xbc799737.toInt(),
            "ping#7abe77ec ping_id:long = Pong;" to 0x7abe77ec,
            "pong#347773c5 msg_id:long ping_id:long = Pong;" to 0x347773c5,
            "msgs_ack#62d6b459 msg_ids:Vector<long> = MsgsAck;" to 0x62d6b459,
            "inputPeerSelf#7da07ec9 = InputPeer;" to 0x7da07ec9,
            "upload.fileCdnRedirect#f18cda44 dc_id:int file_token:bytes encryption_key:bytes encryption_iv:bytes file_hashes:Vector<FileHash> = upload.File;" to 0xf18cda44.toInt(),
            "auth.sendCode#a677244f phone_number:string api_id:int api_hash:string settings:CodeSettings = auth.SentCode;" to 0xa677244f.toInt(),
        )
        for ((declaration, expected) in vectors) {
            assertEquals("CRC32 untuk $declaration", expected.toLong() and 0xFFFFFFFFL, parser.computeCrc32(declaration).toLong() and 0xFFFFFFFFL)
        }
    }

    @Test
    fun crc32StripsTrueFlagFields() {
        // Field flags.N?true tidak ikut CRC; garis di bawah dari skema resmi.
        val declaration = "inputMediaUploadedDocument#37c9330 flags:# nosound_video:flags.3?true force_file:flags.4?true spoiler:flags.5?true file:InputFile thumb:flags.2?InputFile mime_type:string attributes:Vector<DocumentAttribute> stickers:flags.0?Vector<InputDocument> video_cover:flags.6?InputPhoto video_timestamp:flags.7?int ttl_seconds:flags.1?int = InputMedia;"
        assertEquals(0x037c9330, parser.computeCrc32(declaration))
    }

    @Test
    fun validateRequiredReportsMissing() {
        val parsed = parser.parse(sampleSchema)
        val missing = ClosureResolver.validateRequired(parsed, setOf("auth.sendCode", "auth.notThere"))
        assertEquals(listOf("auth.notThere"), missing)
        assertTrue(ClosureResolver.validateRequired(parsed, setOf("auth.sendCode")).isEmpty())
    }

    @Test
    fun resolveClosureIncludesTransitiveTypesOnly() {
        val parsed = parser.parse(sampleSchema)
        val closure = ClosureResolver.resolveClosure(parsed, setOf("auth.sendCode"))
        val names = closure.map { it.name }.toSet()
        assertTrue(names.containsAll(setOf("auth.sendCode", "codeSettings", "auth.sentCode", "auth.sentCodeTypeSms")))
        assertFalse(names.contains("peerUser"))
        assertFalse(names.contains("messages.getHistory"))
        // Deterministik: urutan hasil selalu sama.
        assertEquals(closure, ClosureResolver.resolveClosure(parsed, setOf("auth.sendCode")))
    }
}
