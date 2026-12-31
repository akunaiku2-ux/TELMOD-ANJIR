/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.security.MessageDigest
import java.util.Base64

class PgDumpParserTest {

    // ---------- decodeCopyField ----------

    @Test
    fun decodeCopyFieldNullAndPlain() {
        assertNull(PgDumpCopyParser.decodeCopyField("\\N"))
        assertEquals("teks polos", PgDumpCopyParser.decodeCopyField("teks polos"))
        assertEquals("", PgDumpCopyParser.decodeCopyField(""))
        assertEquals("12345", PgDumpCopyParser.decodeCopyField("12345"))
    }

    @Test
    fun decodeCopyFieldEscapes() {
        assertEquals("a\tb", PgDumpCopyParser.decodeCopyField("a\\tb"))
        assertEquals("a\nb", PgDumpCopyParser.decodeCopyField("a\\nb"))
        assertEquals("a\rb", PgDumpCopyParser.decodeCopyField("a\\rb"))
        assertEquals("a\\b", PgDumpCopyParser.decodeCopyField("a\\\\b"))
        assertEquals("\b\u000C\u000B", PgDumpCopyParser.decodeCopyField("\\b\\f\\v"))
        // Hex escape.
        assertEquals("A", PgDumpCopyParser.decodeCopyField("\\x41"))
        assertEquals("AB", PgDumpCopyParser.decodeCopyField("\\x41\\x42"))
        // Octal escape: 101 = 65 = 'A'; 011 = 9 = tab.
        assertEquals("A", PgDumpCopyParser.decodeCopyField("\\101"))
        assertEquals("\t", PgDumpCopyParser.decodeCopyField("\\011"))
        // Escape tak dikenal -> karakter berikutnya apa adanya.
        assertEquals("q", PgDumpCopyParser.decodeCopyField("\\q"))
        assertEquals(" ", PgDumpCopyParser.decodeCopyField("\\ "))
        // Backslash menggantung di akhir string dipertahankan.
        assertEquals("abc\\", PgDumpCopyParser.decodeCopyField("abc\\"))
        // \x tak lengkap dibiarkan literal.
        assertEquals("\\x4", PgDumpCopyParser.decodeCopyField("\\x4"))
        assertEquals("\\xZZ", PgDumpCopyParser.decodeCopyField("\\xZZ"))
    }

    // ---------- decodeBytea ----------

    @Test
    fun decodeByteaHexAndEscapeForms() {
        val hex = PgDumpCopyParser.decodeBytea("\\xdeadBEEF00")
        assertTrue(hex!!.contentEquals(byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte(), 0x00)))
        // Bentuk escape COPY mentah (dua backslash + x).
        val esc = PgDumpCopyParser.decodeBytea("\\\\x00112233")
        assertTrue(esc!!.contentEquals(byteArrayOf(0x00, 0x11, 0x22, 0x33)))
        assertEquals(0, PgDumpCopyParser.decodeBytea("\\x")!!.size)
    }

    @Test
    fun decodeByteaRejectsBadInput() {
        assertNull(PgDumpCopyParser.decodeBytea(null))
        assertNull(PgDumpCopyParser.decodeBytea(""))
        assertNull(PgDumpCopyParser.decodeBytea("deadbeef"))
        assertNull(PgDumpCopyParser.decodeBytea("\\xabc")) // ganjil
        assertNull(PgDumpCopyParser.decodeBytea("\\xzzzz")) // bukan hex
        assertNull(PgDumpCopyParser.decodeBytea("\\X00ff")) // X kapital bukan bytea hex PG
    }

    // ---------- parseCsvLine ----------

    @Test
    fun parseCsvLineQuoting() {
        assertEquals(listOf("a", "b", "c"), PgDumpCopyParser.parseCsvLine("a,b,c"))
        assertEquals(listOf("a", "b,c", "d"), PgDumpCopyParser.parseCsvLine("a,\"b,c\",d"))
        assertEquals(listOf("d\"e"), PgDumpCopyParser.parseCsvLine("\"d\"\"e\""))
        assertEquals(listOf("a", ""), PgDumpCopyParser.parseCsvLine("a,\"\""))
        assertEquals(listOf("spasi dalam", "x"), PgDumpCopyParser.parseCsvLine("\"spasi dalam\",x"))
    }

    // ---------- parseStream: COPY ----------

    private fun parseDump(text: String): Pair<String, List<DumpEvent.Row>> {
        val rows = ArrayList<DumpEvent.Row>()
        val kind = PgDumpCopyParser.parseStream(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))) { rows.add(it) }
        return kind to rows
    }

    @Test
    fun parseStreamCopyBlock() {
        val dump = buildString {
            append("-- dump contoh teldrive\n")
            append("\n")
            append("COPY public.files (id, name, mime, data) FROM stdin;\n")
            append("1\tmovie.mp4\tvideo/mp4\t\\\\xdeadbeef\n")
            append("2\tcatatan\\titem\t\\N\t\\\\x00ff\n")
            append("\\.\n")
            append("COPY users (id, telegram_id) FROM stdin;\n")
            append("9\t555001\n")
            append("\\.\n")
        }
        val (kind, rows) = parseDump(dump)
        assertEquals("pg_dump_copy", kind)
        assertEquals(3, rows.size)
        assertEquals("files", rows[0].table)
        assertEquals(listOf("id", "name", "mime", "data"), rows[0].columns)
        assertEquals(listOf("1", "movie.mp4", "video/mp4", "\\xdeadbeef"), rows[0].values)
        // Tab dalam field terdekode; \N -> null.
        assertEquals("catatan\titem", rows[1].values[1])
        assertNull(rows[1].values[2])
        assertEquals(listOf("9", "555001"), rows[2].values)
    }

    @Test
    fun parseStreamInsertRows() {
        val dump = buildString {
            append("INSERT INTO files (id, name, note) VALUES (1, 'it''s fine, ok', NULL);\n")
            append("INSERT INTO \"Files\" (\"ID\", name, note) VALUES (2, 'don''t', 'teks');\n")
            append("INSERT INTO files (id, name) VALUES (3, 'NULL');\n")
        }
        val (kind, rows) = parseDump(dump)
        assertEquals("pg_dump_insert", kind)
        assertEquals(3, rows.size)
        // Perilaku lama parser yang dikunci sebagai regression guard: spasi
        // sebelum tanda kutip pembuka ikut terbawa ke nilai ter-quote.
        assertEquals(listOf("1", " it's fine, ok", null), rows[0].values)
        assertEquals(listOf("2", " don't", " teks"), rows[1].values)
        assertEquals("files", rows[1].table)
        // 'NULL' ter-quote tetap string (dengan spasi pembuka yang sama), bukan null.
        assertEquals(listOf("3", " NULL"), rows[2].values)
    }

    @Test
    fun parseStreamInsertCountMismatchSkipped() {
        val dump = "INSERT INTO files (id, name, note) VALUES (1, 'x');\n"
        val (kind, rows) = parseDump(dump)
        assertEquals("pg_dump_insert", kind)
        assertTrue(rows.isEmpty())
    }

    @Test
    fun parseStreamMixedAndEmpty() {
        val mixed = buildString {
            append("COPY t (a) FROM stdin;\n")
            append("1\n")
            append("\\.\n")
            append("INSERT INTO t (a) VALUES (2);\n")
        }
        val (kind, rows) = parseDump(mixed)
        assertEquals("pg_dump_plain_mixed", kind)
        assertEquals(2, rows.size)

        val (emptyKind, emptyRows) = parseDump("-- cuma komentar\n\n")
        assertEquals("pg_dump_plain", emptyKind)
        assertTrue(emptyRows.isEmpty())
    }

    @Test
    fun parseStreamRejectsBinaryTruncatedAndMismatchedCopy() {
        val binary = assertThrows(IllegalStateException::class.java) {
            parseDump("PGDMPxxxx biner\n")
        }
        assertTrue(binary.message!!.contains("Binary pg_dump"))

        val truncated = assertThrows(IllegalStateException::class.java) {
            parseDump("COPY files (id) FROM stdin;\n1\n")
        }
        assertTrue(truncated.message!!.contains("Truncated COPY block"))

        val mismatched = assertThrows(IllegalStateException::class.java) {
            parseDump("COPY files (id, name) FROM stdin;\n1\n\\.\n")
        }
        assertTrue(mismatched.message!!.contains("COPY column mismatch"))
    }

    // ---------- PgConnectionParams ----------

    @Test
    fun pgConnectionParamsFullUri() {
        val p = PgConnectionParams.parse(
            "postgresql://user.name:pa%20ss%2Bword@db.example.com:5433/mydb?sslmode=disable&schema=teldrive&options=-c%20search_path%3Dteldrive",
        )
        assertEquals("db.example.com", p.host)
        assertEquals(5433, p.port)
        assertEquals("mydb", p.database)
        assertEquals("user.name", p.username)
        assertEquals("pa ss+word", String(p.password))
        assertEquals("disable", p.sslMode)
        assertEquals("teldrive", p.schemaOverride)
        assertEquals("-c search_path=teldrive", p.options)
        // toString tidak membocorkan password/username.
        assertFalse(p.toString().contains("pa ss+word"))
        assertFalse(p.toString().contains("user.name"))
    }

    @Test
    fun pgConnectionParamsDefaults() {
        val p = PgConnectionParams.parse("postgres://alice@localhost/teldrive")
        assertEquals("localhost", p.host)
        assertEquals(5432, p.port)
        assertEquals("teldrive", p.database)
        assertEquals("alice", p.username)
        assertEquals(0, p.password.size)
        assertEquals("require", p.sslMode)
        assertNull(p.schemaOverride)
        assertNull(p.options)
        // Scheme kapital diterima.
        val upper = PgConnectionParams.parse("PostgreSQL://bob@db.local/x")
        assertEquals("db.local", upper.host)
        assertEquals("x", upper.database)
        // SSLMode case-insensitive dinormalkan lowercase.
        val ssl = PgConnectionParams.parse("postgres://u@h/d?SSLMODE=VERIFY-FULL")
        assertEquals("verify-full", ssl.sslMode)
    }

    @Test
    fun pgConnectionParamsRejectsBadUris() {
        for (bad in listOf(
            "mysql://u:p@h/db",
            "postgresql:///db",
            "postgresql://u:p@host/",
            "postgresql://host/db",
            "bukan uri sama sekali",
        )) {
            assertThrows("harus ditolak: $bad", IllegalArgumentException::class.java) {
                PgConnectionParams.parse(bad)
            }
        }
    }

    @Test
    fun pgConnectionParamsClearPassword() {
        val p = PgConnectionParams.parse("postgresql://u:secret@h/db")
        assertEquals("secret", String(p.password))
        p.clearPassword()
        assertTrue(p.password.all { it == '\u0000' })
    }

    // ---------- SCRAM-SHA-256 ----------

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = javax.crypto.spec.PBEKeySpec(password, salt, iterations, 256)
        return javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    @Test
    fun scramClientProofVerifiesServerSide() {
        val password = "pencil".toCharArray()
        val client = ScramSha256Client(password)
        val firstMessage = client.clientFirstMessage()
        assertTrue(firstMessage.startsWith("n,,n=,r="))
        val clientNonce = firstMessage.substringAfter("r=")
        assertTrue(clientNonce.length >= 24)

        // Server palsu: salt tetap seperti vektor RFC 7677.
        val salt = Base64.getDecoder().decode("W22ZaJ0SNY7soEsUEjb6gQ==")
        val iterations = 4096
        val serverFirst = "r=$clientNonce,s=${Base64.getEncoder().encodeToString(salt)},i=$iterations"
        val clientFinal = client.processServerFirst(serverFirst)
        val marker = ",p="
        val idx = clientFinal.indexOf(marker)
        assertTrue("client-final harus berisi proof: $clientFinal", idx > 0)
        val withoutProof = clientFinal.substring(0, idx)
        assertEquals("c=biws,r=$clientNonce", withoutProof)
        val proof = Base64.getDecoder().decode(clientFinal.substring(idx + marker.length))

        // Verifikasi sisi server secara independen (RFC 5802):
        // AuthMessage = client-first-bare "," server-first "," client-final-without-proof.
        val authMessage = "n=,r=$clientNonce,$serverFirst,$withoutProof"
        val salted = pbkdf2(password, salt, iterations)
        val clientKey = hmacSha256(salted, "Client Key".toByteArray(Charsets.UTF_8))
        val storedKey = MessageDigest.getInstance("SHA-256").digest(clientKey)
        val clientSignature = hmacSha256(storedKey, authMessage.toByteArray(Charsets.UTF_8))
        val recoveredClientKey = ByteArray(proof.size) { (proof[it].toInt() xor clientSignature[it].toInt()).toByte() }
        val recoveredStored = MessageDigest.getInstance("SHA-256").digest(recoveredClientKey)
        assertTrue("proof SCRAM harus memverifikasi: storedKey cocok", recoveredStored.contentEquals(storedKey))

        // Server signature (v=) dihitung server-side harus diterima klien;
        // tanda tangan salah ditolak, dan e= berarti error server.
        val serverKey = hmacSha256(salted, "Server Key".toByteArray(Charsets.UTF_8))
        val serverSig = hmacSha256(serverKey, authMessage.toByteArray(Charsets.UTF_8))
        client.verifyServerFinal("v=" + Base64.getEncoder().encodeToString(serverSig))
        assertThrows(IllegalArgumentException::class.java) {
            client.verifyServerFinal("v=" + Base64.getEncoder().encodeToString(ByteArray(32)))
        }
        assertThrows(IllegalStateException::class.java) {
            client.verifyServerFinal("e=invalid-proof")
        }
    }


    @Test
    fun scramRejectsNonceMismatchAndLowIterations() {
        val client = ScramSha256Client("pw".toCharArray())
        val first = client.clientFirstMessage()
        val nonce = first.substringAfter("r=")
        val saltB64 = Base64.getEncoder().encodeToString(ByteArray(16))
        // Nonce server tidak berawalan nonce klien.
        assertThrows(IllegalArgumentException::class.java) {
            client.processServerFirst("r=bedaTotalNonce12345,s=$saltB64,i=4096")
        }
        // Iterasi di bawah 4096 ditolak.
        val client2 = ScramSha256Client("pw".toCharArray())
        val nonce2 = client2.clientFirstMessage().substringAfter("r=")
        assertThrows(IllegalStateException::class.java) {
            client2.processServerFirst("r=$nonce2,s=$saltB64,i=1000")
        }
        assertTrue(nonce.isNotEmpty())
    }
}
