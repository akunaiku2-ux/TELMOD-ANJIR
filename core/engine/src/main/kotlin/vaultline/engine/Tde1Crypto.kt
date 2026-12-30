/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.engine

/**
 * Enkripsi opt-in per-drive khusus file baru: format TDE1 (frame 1 MiB AES-256-GCM yang bisa di-seek O(1)), backup kunci TDKB pake PBKDF2-HMAC-SHA256 BouncyCastle (10k–10M iterasi), dan codec backup konfigurasi VLCF tanpa pernah ngikutin rahasia API/bot. Berkas lama yang tidak terenkripsi nggak disentuh sama sekali.
 */

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.PKCS5S2ParametersGenerator
import org.bouncycastle.crypto.params.KeyParameter
import vaultline.model.EncryptedConfigPayload
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object Tde1Cipher {
    val MAGIC: ByteArray = byteArrayOf('T'.code.toByte(), 'D'.code.toByte(), 'E'.code.toByte(), '1'.code.toByte())
    const val VERSION: Byte = 0x01
    const val SALT_BYTES: Int = 8
    const val HEADER_BYTES: Int = 13 // 4 magic + 1 version + 8 salt
    const val FRAME_PLAINTEXT_SIZE: Int = 1_048_576 // 1 MiB
    const val GCM_TAG_BYTES: Int = 16
    const val GCM_TAG_BITS: Int = 128
    private const val LAST_BIT_MASK: Int = 1 shl 31
    private val rng = SecureRandom()

    fun generateContentKey(): ByteArray = ByteArray(32).also { rng.nextBytes(it) }

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }

    fun encryptedTotalSize(plainSize: Long): Long {
        if (plainSize <= 0L) return HEADER_BYTES + 4L + GCM_TAG_BYTES
        val fullFrames = plainSize / FRAME_PLAINTEXT_SIZE
        val remainder = plainSize % FRAME_PLAINTEXT_SIZE
        val frameCount = fullFrames + if (remainder > 0L) 1L else 0L
        return HEADER_BYTES + plainSize + frameCount * (4L + GCM_TAG_BYTES)
    }

    fun buildNonce(salt: ByteArray, frameIndex: Int): ByteArray {
        require(salt.size == SALT_BYTES)
        val out = ByteArray(12)
        salt.copyInto(out, 0)
        ByteBuffer.wrap(out, 8, 4).order(ByteOrder.BIG_ENDIAN).putInt(frameIndex)
        return out
    }

    fun buildAad(version: Byte, frameIndex: Int, isLast: Boolean): ByteArray =
        ByteBuffer.allocate(6).order(ByteOrder.BIG_ENDIAN)
            .put(version)
            .putInt(frameIndex)
            .put(if (isLast) 1.toByte() else 0.toByte())
            .array()

    fun encryptFrame(key: ByteArray, salt: ByteArray, frameIndex: Int, plaintext: ByteArray, isLast: Boolean): ByteArray {
        require(key.size == 32) { "TDE1 key must be 32 bytes" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val nonce = buildNonce(salt, frameIndex)
        val aad = buildAad(VERSION, frameIndex, isLast)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(aad)
        val ct = cipher.doFinal(plaintext)
        val lenWord = ct.size or (if (isLast) LAST_BIT_MASK else 0)
        return ByteBuffer.allocate(4 + ct.size).order(ByteOrder.BIG_ENDIAN)
            .putInt(lenWord)
            .put(ct)
            .array()
    }

    fun decryptFrame(key: ByteArray, salt: ByteArray, frameIndex: Int, ciphertextWithTag: ByteArray, isLast: Boolean): ByteArray {
        require(key.size == 32) { "TDE1 key must be 32 bytes" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val nonce = buildNonce(salt, frameIndex)
        val aad = buildAad(VERSION, frameIndex, isLast)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertextWithTag)
    }

    fun encryptStream(input: InputStream, output: OutputStream, key: ByteArray, salt: ByteArray = generateSalt()): ByteArray {
        require(key.size == 32) { "TDE1 key must be 32 bytes" }
        require(salt.size == SALT_BYTES) { "TDE1 salt must be 8 bytes" }
        output.write(MAGIC)
        output.write(byteArrayOf(VERSION))
        output.write(salt)

        val buf = ByteArray(FRAME_PLAINTEXT_SIZE)
        var frameIdx = 0
        var pending = readUpTo(input, buf)
        if (pending == 0) {
            // 0-byte file still gets one authenticated final empty frame.
            output.write(encryptFrame(key, salt, 0, ByteArray(0), isLast = true))
            return salt.copyOf()
        }
        while (pending > 0) {
            val currentChunk = if (pending == buf.size) buf.copyOf() else buf.copyOf(pending)
            val nextRead = readUpTo(input, buf)
            val isLast = nextRead == 0
            output.write(encryptFrame(key, salt, frameIdx++, currentChunk, isLast))
            pending = nextRead
        }
        return salt.copyOf()
    }

    fun decryptStream(input: InputStream, output: OutputStream, key: ByteArray) {
        val header = ByteArray(HEADER_BYTES)
        if (readFully(input, header) != HEADER_BYTES) error("Truncated TDE1 header")
        if (!header.copyOfRange(0, 4).contentEquals(MAGIC)) error("Invalid TDE1 magic")
        if (header[4] != VERSION) error("Unsupported TDE1 version: ${header[4]}")
        val salt = header.copyOfRange(5, 13)

        val lenBuf = ByteArray(4)
        var frameIdx = 0
        var sawLast = false
        while (!sawLast) {
            val n = readFully(input, lenBuf)
            if (n == 0) error("Truncated TDE1 stream before final frame")
            if (n != 4) error("Truncated TDE1 frame length prefix")
            val word = ByteBuffer.wrap(lenBuf).order(ByteOrder.BIG_ENDIAN).int
            val isLast = (word and LAST_BIT_MASK) != 0
            val ctLen = word and LAST_BIT_MASK.inv()
            if (ctLen < GCM_TAG_BYTES || ctLen > FRAME_PLAINTEXT_SIZE + GCM_TAG_BYTES) {
                error("Invalid TDE1 frame length: $ctLen")
            }
            val ct = ByteArray(ctLen)
            if (readFully(input, ct) != ctLen) error("Truncated TDE1 frame ciphertext")
            val pt = decryptFrame(key, salt, frameIdx++, ct, isLast)
            output.write(pt)
            sawLast = isLast
        }
        if (input.read() != -1) error("Unexpected trailing bytes after TDE1 final frame")
    }

    fun encryptBytes(plaintext: ByteArray, key: ByteArray, salt: ByteArray = generateSalt()): ByteArray {
        val out = ByteArrayOutputStream()
        encryptStream(plaintext.inputStream(), out, key, salt)
        return out.toByteArray()
    }

    fun decryptBytes(ciphertext: ByteArray, key: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        decryptStream(ciphertext.inputStream(), out, key)
        return out.toByteArray()
    }

    /**
     * O(1) random-access plaintext reader over an arbitrary ciphertext byte fetcher.
     * Directly computes starting frameIndex = plainOffset / 1_048_576 without decrypting from byte 0.
     */
    fun readPlainRange(
        key: ByteArray,
        plainStart: Long,
        length: Int,
        totalPlainSize: Long,
        encryptedSize: Long,
        fetchEncrypted: (offset: Long, len: Int) -> ByteArray,
    ): ByteArray {
        if (length <= 0 || plainStart >= totalPlainSize) return ByteArray(0)
        val header = fetchEncrypted(0L, HEADER_BYTES)
        require(header.size == HEADER_BYTES && header.copyOfRange(0, 4).contentEquals(MAGIC) && header[4] == VERSION) {
            "Invalid TDE1 header during random access"
        }
        val salt = header.copyOfRange(5, 13)
        val clampedLen = minOf(length.toLong(), totalPlainSize - plainStart).toInt()
        val out = ByteArray(clampedLen)
        val fullEncFrameSize = 4L + FRAME_PLAINTEXT_SIZE + GCM_TAG_BYTES
        val totalFrames = if (totalPlainSize == 0L) 1L else ((totalPlainSize + FRAME_PLAINTEXT_SIZE - 1L) / FRAME_PLAINTEXT_SIZE)

        var written = 0
        var pos = plainStart
        while (written < clampedLen) {
            val frameIndex = (pos / FRAME_PLAINTEXT_SIZE).toInt()
            val inFrameOffset = (pos % FRAME_PLAINTEXT_SIZE).toInt()
            val encOffset = HEADER_BYTES + frameIndex.toLong() * fullEncFrameSize
            val isLast = frameIndex.toLong() == totalFrames - 1L
            val expectedPlainFrameSize = if (isLast) {
                val rem = (totalPlainSize - frameIndex.toLong() * FRAME_PLAINTEXT_SIZE).toInt()
                rem.coerceAtLeast(0)
            } else {
                FRAME_PLAINTEXT_SIZE
            }
            val expectedEncFrameSize = (4 + expectedPlainFrameSize + GCM_TAG_BYTES)
            val rawFrame = fetchEncrypted(encOffset, expectedEncFrameSize)
            require(rawFrame.size == expectedEncFrameSize && encOffset + rawFrame.size <= encryptedSize) {
                "Truncated TDE1 frame $frameIndex at offset $encOffset"
            }
            val word = ByteBuffer.wrap(rawFrame, 0, 4).order(ByteOrder.BIG_ENDIAN).int
            val frameIsLast = (word and LAST_BIT_MASK) != 0
            val ctLen = word and LAST_BIT_MASK.inv()
            require(frameIsLast == isLast && ctLen == expectedPlainFrameSize + GCM_TAG_BYTES) {
                "Corrupt TDE1 frame metadata at index $frameIndex"
            }
            val pt = decryptFrame(key, salt, frameIndex, rawFrame.copyOfRange(4, rawFrame.size), isLast)
            val take = minOf(pt.size - inFrameOffset, clampedLen - written)
            System.arraycopy(pt, inFrameOffset, out, written, take)
            written += take
            pos += take
        }
        return out
    }

    private fun readUpTo(input: InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val n = input.read(buf, total, buf.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun readFully(input: InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val n = input.read(buf, total, buf.size - total)
            if (n < 0) return total
            total += n
        }
        return total
    }
}

object TdkbKeyBackup {
    val MAGIC: ByteArray = byteArrayOf('T'.code.toByte(), 'D'.code.toByte(), 'K'.code.toByte(), 'B'.code.toByte())
    const val VERSION: Byte = 0x01
    const val MIN_ITERATIONS: Int = 10_000
    const val MAX_ITERATIONS: Int = 10_000_000
    const val DEFAULT_ITERATIONS: Int = 600_000
    private val rng = SecureRandom()

    fun pbkdf2Sha256(passphrase: CharArray, salt: ByteArray, iterations: Int, keyBytes: Int = 32): ByteArray {
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) {
            "PBKDF2 iterations must be in $MIN_ITERATIONS..$MAX_ITERATIONS"
        }
        val pwBytes = String(passphrase).toByteArray(StandardCharsets.UTF_8)
        return try {
            val gen = PKCS5S2ParametersGenerator(SHA256Digest())
            gen.init(pwBytes, salt, iterations)
            (gen.generateDerivedParameters(keyBytes * 8) as KeyParameter).key
        } finally {
            pwBytes.fill(0)
        }
    }

    fun sealKey(
        contentKey: ByteArray,
        passphrase: CharArray,
        hint: String = "",
        iterations: Int = DEFAULT_ITERATIONS,
    ): ByteArray {
        require(contentKey.size == 32) { "Content key must be 32 bytes" }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) {
            "TDKB iterations out of range ($MIN_ITERATIONS..$MAX_ITERATIONS)"
        }
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val nonce = ByteArray(12).also { rng.nextBytes(it) }
        val hintBytes = hint.toByteArray(StandardCharsets.UTF_8)
        require(hintBytes.size <= 65_535) { "Hint too long" }

        val header = ByteBuffer.allocate(4 + 1 + 4 + 16 + 2 + hintBytes.size)
            .order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC)
            .put(VERSION)
            .putInt(iterations)
            .put(salt)
            .putShort(hintBytes.size.toShort())
            .put(hintBytes)
            .array()

        val derived = pbkdf2Sha256(passphrase, salt, iterations, 32)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(derived, "AES"), GCMParameterSpec(128, nonce))
            cipher.updateAAD(header)
            val ct = cipher.doFinal(contentKey)
            header + nonce + ct
        } finally {
            derived.fill(0)
        }
    }

    fun unsealKey(blob: ByteArray, passphrase: CharArray): Pair<ByteArray, String> {
        require(blob.size >= 4 + 1 + 4 + 16 + 2 + 12 + 16) { "TDKB blob too short" }
        val bb = ByteBuffer.wrap(blob).order(ByteOrder.BIG_ENDIAN)
        val m = ByteArray(4)
        bb.get(m)
        require(m.contentEquals(MAGIC)) { "Invalid TDKB magic" }
        val ver = bb.get()
        require(ver == VERSION) { "Unsupported TDKB version: $ver" }
        val iterations = bb.int
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "TDKB iterations out of bounds: $iterations" }
        val salt = ByteArray(16)
        bb.get(salt)
        val hintLen = bb.short.toInt() and 0xFFFF
        val headerSize = 4 + 1 + 4 + 16 + 2 + hintLen
        require(blob.size >= headerSize + 12 + 16) { "TDKB blob truncated" }
        val hintBytes = ByteArray(hintLen)
        bb.get(hintBytes)
        val header = blob.copyOfRange(0, headerSize)
        val nonce = ByteArray(12)
        bb.get(nonce)
        val ct = blob.copyOfRange(headerSize + 12, blob.size)
        val derived = pbkdf2Sha256(passphrase, salt, iterations, 32)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(derived, "AES"), GCMParameterSpec(128, nonce))
            cipher.updateAAD(header)
            val key = cipher.doFinal(ct)
            require(key.size == 32) { "Invalid unwrapped TDKB key size" }
            key to String(hintBytes, StandardCharsets.UTF_8)
        } finally {
            derived.fill(0)
        }
    }
}

object EncryptedConfigCodec {
    private val MAGIC = byteArrayOf('V'.code.toByte(), 'L'.code.toByte(), 'C'.code.toByte(), 'F'.code.toByte())
    private const val VERSION: Byte = 0x01
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val rng = SecureRandom()

    fun exportConfig(
        payload: EncryptedConfigPayload,
        passphrase: CharArray,
        iterations: Int = TdkbKeyBackup.DEFAULT_ITERATIONS,
    ): ByteArray {
        val raw = json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8)
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val nonce = ByteArray(12).also { rng.nextBytes(it) }
        val header = ByteBuffer.allocate(4 + 1 + 4 + 16).order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC)
            .put(VERSION)
            .putInt(iterations)
            .put(salt)
            .array()
        val key = TdkbKeyBackup.pbkdf2Sha256(passphrase, salt, iterations, 32)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            cipher.updateAAD(header)
            header + nonce + cipher.doFinal(raw)
        } finally {
            key.fill(0)
            raw.fill(0)
        }
    }

    fun importConfig(blob: ByteArray, passphrase: CharArray): EncryptedConfigPayload {
        require(blob.size >= 4 + 1 + 4 + 16 + 12 + 16) { "Config archive too short" }
        val bb = ByteBuffer.wrap(blob).order(ByteOrder.BIG_ENDIAN)
        val m = ByteArray(4)
        bb.get(m)
        require(m.contentEquals(MAGIC)) { "Invalid config archive magic" }
        val ver = bb.get()
        require(ver == VERSION) { "Unsupported config archive version: $ver" }
        val iterations = bb.int
        require(iterations in TdkbKeyBackup.MIN_ITERATIONS..TdkbKeyBackup.MAX_ITERATIONS) {
            "Invalid config KDF iterations: $iterations"
        }
        val salt = ByteArray(16)
        bb.get(salt)
        val header = blob.copyOfRange(0, 25)
        val nonce = blob.copyOfRange(25, 37)
        val ct = blob.copyOfRange(37, blob.size)
        val key = TdkbKeyBackup.pbkdf2Sha256(passphrase, salt, iterations, 32)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            cipher.updateAAD(header)
            val plain = cipher.doFinal(ct)
            try {
                json.decodeFromString(String(plain, StandardCharsets.UTF_8))
            } finally {
                plain.fill(0)
            }
        } finally {
            key.fill(0)
        }
    }
}
