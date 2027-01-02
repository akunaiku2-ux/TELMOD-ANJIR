package vaultline.tl

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.MessageDigest

/** Stage 4: AES-256-CTR CDN parts + SHA-256 verification (real crypto). */
class CdnPartsTest {

    private val key = ByteArray(32) { (it * 7 + 3).toByte() }
    private val iv = ByteArray(16) { (it * 5 + 1).toByte() }

    @Test
    fun ivDerivationZerosBlockAtOffsetZero() {
        val derived = CdnParts.ivForOffset(iv, 0L)
        assertArrayEquals(iv.copyOfRange(0, 12), derived.copyOfRange(0, 12))
        assertTrue(derived.copyOfRange(12, 16).all { it.toInt() == 0 })
    }

    @Test
    fun decryptIsSymmetricAndTrims() {
        val plain = "cdn-plain-payload-0123456789".toByteArray()
        val cipherText = CdnParts.decrypt(key, CdnParts.ivForOffset(iv, 0L), plain)
        assertTrue(!cipherText.contentEquals(plain))
        val back = CdnParts.decryptAndTrim(key, iv, 0L, cipherText, emptyList(), plain.size)
        assertArrayEquals(plain, back)
    }

    @Test
    fun hashMismatchRejected() {
        val plain = "verify-me-please-ok".toByteArray()
        val cipherText = CdnParts.decrypt(key, CdnParts.ivForOffset(iv, 0L), plain)
        val good = TgFileHash(offset = 0L, limit = plain.size, hash = MessageDigest.getInstance("SHA-256").digest(plain))
        CdnParts.decryptAndTrim(key, iv, 0L, cipherText, listOf(good), plain.size)
        val bad = TgFileHash(offset = 0L, limit = plain.size, hash = ByteArray(32))
        try {
            CdnParts.decryptAndTrim(key, iv, 0L, cipherText, listOf(bad), plain.size)
            fail("expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // expected: corrupt bytes never accepted
        }
    }

    @Test
    fun reuploadBound() {
        assertTrue(CdnParts.shouldReupload(0))
        assertTrue(CdnParts.shouldReupload(1))
        assertEquals(false, CdnParts.shouldReupload(CdnParts.MAX_CDN_REUPLOADS))
    }
}
