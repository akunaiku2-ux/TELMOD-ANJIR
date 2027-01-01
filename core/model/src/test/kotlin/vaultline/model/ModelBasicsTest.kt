/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.UUID

class ModelBasicsTest {

    // ---------- FileNames ----------

    @Test
    fun validateNewNameAcceptsAndNormalizes() {
        assertEquals("movie.mp4", FileNames.validateNewName("movie.mp4"))
        assertEquals("rapi", FileNames.validateNewName("  rapi  "))
        // NFC: e + combining acute (U+0301) menjadi é tunggal.
        val decomposed = "cafe\u0301.mkv"
        val normalized = FileNames.validateNewName(decomposed)
        assertEquals("caf\u00e9.mkv", normalized)
        // Tepat 255 byte UTF-8 ASCII diterima.
        val maxName = "a".repeat(255)
        assertEquals(maxName, FileNames.validateNewName(maxName))
    }

    @Test
    fun validateNewNameRejectsBadNames() {
        for (bad in listOf("", "   ", ".", "..", "a/b.mkv", "a\u0000b.mkv")) {
            assertThrows("harus ditolak: ${bad.replace("\u0000", "<NUL>")}", IllegalArgumentException::class.java) {
                FileNames.validateNewName(bad)
            }
        }
        // Backslash BUKAN ditolak validateNewName (hanya '/' dan NUL); sanitasi path
        // lokal adalah tugas sanitizeLocalFileName. Dokumentasikan perilaku apa adanya.
        assertEquals("a\\b.mkv", FileNames.validateNewName("a\\b.mkv"))
        // 256 byte ASCII melebihi batas 255.
        assertThrows(IllegalArgumentException::class.java) {
            FileNames.validateNewName("a".repeat(256))
        }
        // Multibyte: 128 x 'é' (2 byte) = 256 byte > 255.
        assertThrows(IllegalArgumentException::class.java) {
            FileNames.validateNewName("\u00e9".repeat(128))
        }
    }

    @Test
    fun sanitizeLocalFileNameRules() {
        assertEquals("movie.mp4", FileNames.sanitizeLocalFileName("movie.mp4"))
        assertEquals("a_b_c_d_e_f_g_h_i", FileNames.sanitizeLocalFileName("a/b:c*d?e\"f<g>h|i"))
        assertEquals("a_b", FileNames.sanitizeLocalFileName("a\\b"))
        // Hanya NUL yang disanitasi; kontrol lain (mis. U+0001) dibiarkan apa adanya.
        assertEquals("a_b", FileNames.sanitizeLocalFileName("a\u0000b"))
        assertEquals("a\u0001b", FileNames.sanitizeLocalFileName("a\u0001b"))
        assertEquals("name", FileNames.sanitizeLocalFileName("name..."))
        assertEquals("file", FileNames.sanitizeLocalFileName(""))
        assertEquals("file", FileNames.sanitizeLocalFileName("..."))
        assertEquals("file", FileNames.sanitizeLocalFileName("."))
        val long = FileNames.sanitizeLocalFileName("x".repeat(300))
        assertEquals(200, long.length)
    }

    @Test
    fun conflictNameRules() {
        assertEquals("movie (conflict dev123).mp4", FileNames.conflictName("movie.mp4", "dev123456"))
        assertEquals("archive.tar (conflict abcdef).gz", FileNames.conflictName("archive.tar.gz", "abcdefZZZ"))
        assertEquals("README (conflict dev123)", FileNames.conflictName("README", "dev123456"))
        // Dot di awal (hidden file) -> sufiks ditempel di akhir.
        assertEquals(".hidden (conflict dev123)", FileNames.conflictName(".hidden", "dev123456"))
        // Dot terakhir di ujung -> sufiks di akhir.
        assertEquals("name. (conflict dev123)", FileNames.conflictName("name.", "dev123456"))
        // Device id panjang dipotong 6 karakter.
        assertTrue(FileNames.conflictName("a.txt", "1234567890").contains("(conflict 123456)"))
    }

    // ---------- Uuids ----------

    @Test
    fun uuidV7StructureAndTimestamp() {
        val id = Uuids.uuidV7String(nowMs = 0x0123456789ABL)
        assertEquals(36, id.length)
        assertTrue(id.startsWith("01234567-89ab-7"))
        // Variant nibble 8/9/a/b di posisi 19.
        assertTrue(id[19] in "89ab")
        // Timestamp nol.
        assertTrue(Uuids.uuidV7String(nowMs = 0L).startsWith("00000000-0000-7"))
        // Dua panggilan berbeda (random bits).
        assertFalse(Uuids.uuidV7String(1000L) == Uuids.uuidV7String(1000L))
        // Bisa diparse UUID dan round-trip bytes.
        val parsed = UUID.fromString(id)
        assertEquals(id, Uuids.fromBytes(Uuids.toBytes(parsed)))
        assertEquals(id, Uuids.fromBytes(Uuids.toBytes(id)))
    }

    @Test
    fun uuidBytesRoundTripAndGuards() {
        val uuid = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff")
        val bytes = Uuids.toBytes(uuid)
        assertEquals(16, bytes.size)
        assertEquals(0x00.toByte(), bytes[0])
        assertEquals(0x11.toByte(), bytes[1])
        assertEquals(0xFF.toByte(), bytes[15])
        assertEquals(uuid.toString(), Uuids.fromBytes(bytes))
        assertThrows(IllegalArgumentException::class.java) { Uuids.fromBytes(ByteArray(15)) }
        assertThrows(IllegalArgumentException::class.java) { Uuids.fromBytes(ByteArray(17)) }
        val random = Uuids.randomString()
        assertEquals(36, random.length)
        UUID.fromString(random) // harus parseable
        val randomBytes = Uuids.randomBytes()
        assertEquals(16, randomBytes.size)
        assertEquals(
            randomBytes.toList(),
            Uuids.toBytes(Uuids.fromBytes(randomBytes)).toList(),
        )
    }

    // ---------- NaturalNameComparator ----------

    @Test
    fun naturalSortEpisodesAndNumbers() {
        val input = listOf("ep10.mkv", "ep2.mkv", "ep1.mkv", "ep20.mkv", "ep3.mkv")
        assertEquals(
            listOf("ep1.mkv", "ep2.mkv", "ep3.mkv", "ep10.mkv", "ep20.mkv"),
            input.sortedWith(NaturalNameComparator),
        )
        assertTrue(NaturalNameComparator.compare("episode2", "episode10") < 0)
        assertTrue(NaturalNameComparator.compare("episode10", "episode2") > 0)
        assertEquals(0, NaturalNameComparator.compare("same1", "same1"))
        // Angka besar lintas digit.
        assertTrue(NaturalNameComparator.compare("f999999999999999999", "f1000000000000000000") < 0)
    }

    @Test
    fun naturalComparatorCaseAndPadding() {
        // Case-fold: huruf besar/kecil dianggap sama pada pass pertama.
        assertTrue(NaturalNameComparator.compare("File2", "file10") < 0)
        assertTrue(NaturalNameComparator.compare("FILE10", "file2") > 0)
        // Prefix lebih pendek duluan.
        assertTrue(NaturalNameComparator.compare("a", "ab") < 0)
        assertTrue(NaturalNameComparator.compare("", "a") < 0)
        assertEquals(0, NaturalNameComparator.compare("", ""))
        // Tie-break zero-padding: rentang digit mentah lebih panjang dianggap lebih besar.
        assertTrue(NaturalNameComparator.compare("file2", "file02") < 0)
        assertTrue(NaturalNameComparator.compare("file02", "file2") > 0)
        // Urutan total stabil untuk campuran.
        val mixed = listOf("B10", "a2", "A10", "b2", "a02")
        val sorted = mixed.sortedWith(NaturalNameComparator)
        assertEquals(listOf("a2", "a02", "A10", "b2", "B10"), sorted)
    }

    // ---------- Redactor ----------

    @Test
    fun redactorMasksSecrets() {
        val pg = Redactor.redact("connect postgresql://user:s3cr3tpass@db.internal:5432/teldrive now")
        assertFalse(pg.contains("s3cr3tpass"))
        assertTrue(pg.contains("postgresql://[REDACTED]"))

        val botToken = Redactor.redact("token 123456789:AAEaaBBccDDeeFFggHHiiJJkkLLmmNN99 leaked")
        assertFalse(botToken.contains("AAEaaBBccDDeeFFggHHiiJJkkLLmmNN99"))
        assertTrue(botToken.contains("[REDACTED_BOT_TOKEN]"))

        val kv = Redactor.redact("api_hash=0123456789abcdef0123456789abcdef")
        assertFalse(kv.contains("0123456789abcdef0123456789abcdef"))
        assertTrue(kv.contains("api_hash=[REDACTED]"))

        val hex = Redactor.redact("key deadbeefdeadbeefdeadbeefdeadbeefdeadbeef end")
        assertFalse(hex.contains("deadbeefdeadbeef"))
        assertTrue(hex.contains("[REDACTED_HEX]"))
    }

    @Test
    fun redactorMasksStreamTokenAndPhone() {
        val stream = Redactor.redact("open http://127.0.0.1:8765/abcdef0123456789abcdef/movie.mp4 please")
        assertFalse(stream.contains("abcdef0123456789abcdef"))
        assertTrue(stream.contains("[REDACTED_TOKEN]"))

        val phone = Redactor.redact("call +6281234567890 tomorrow")
        assertFalse(phone.contains("6281234567890"))
        assertTrue(phone.contains("[REDACTED_PHONE]"))

        assertEquals("", Redactor.redact(""))
        val plain = Redactor.redact("tidak ada rahasia di sini 123")
        assertEquals("tidak ada rahasia di sini 123", plain)
    }

    @Test
    fun redactorMaskPhoneAndPreviewToken() {
        assertEquals("****", Redactor.maskPhone("12"))
        assertEquals("****", Redactor.maskPhone("+62"))
        val masked = Redactor.maskPhone("+6281234567890")
        assertEquals("+62" + "•".repeat(9) + "90", masked)
        assertEquals("123••45", Redactor.maskPhone("12345"))
        // Karakter non-digit/+ dibuang dulu.
        assertTrue(Redactor.maskPhone("+62 812-3456-7890").startsWith("+62"))

        assertEquals("••••", Redactor.previewToken("abc123"))
        assertEquals("abc…ghi", Redactor.previewToken("abcdefghi"))
        assertEquals("••••", Redactor.previewToken(""))
    }

    // ---------- BinarySizes ----------

    @Test
    fun binarySizesFormat() {
        val us = Locale.US
        assertEquals("0 B", BinarySizes.format(0L, us))
        assertEquals("512 B", BinarySizes.format(512L, us))
        assertEquals("1023 B", BinarySizes.format(1023L, us))
        assertEquals("1.00 KiB", BinarySizes.format(1024L, us))
        assertEquals("1.50 KiB", BinarySizes.format(1536L, us))
        assertEquals("1.00 MiB", BinarySizes.format(1024L * 1024L, us))
        assertEquals("2.50 GiB", BinarySizes.format(5L * 1024L * 1024L * 1024L / 2L, us))
        assertEquals("—", BinarySizes.format(-1L, us))
        assertEquals("—", BinarySizes.formatRate(null, us))
        assertEquals("—", BinarySizes.formatRate(0L, us))
        assertEquals("1.00 KiB/s", BinarySizes.formatRate(1024L, us))
    }

    @Test
    fun engineErrorFloodWaitCarriesSeconds() {
        val err = EngineError.FloodWait(42)
        assertEquals(42, err.seconds)
        assertTrue(err.message!!.contains("42"))
    }
}
