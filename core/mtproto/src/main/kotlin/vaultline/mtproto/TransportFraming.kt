/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

/**
 * Framing AES-CTR Obfuscated2 (abridged & padded intermediate) plus AbridgedCodec polos—lengkap sama filter header terlarang, pemotong trailer random, dan deteksi kode error transport negatif biar wire Telegram nggak ngadat.
 */

import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

sealed interface TransportFrame {
    data class Payload(val bytes: ByteArray) : TransportFrame {
        override fun equals(other: Any?): Boolean = other is Payload && bytes.contentEquals(other.bytes)
        override fun hashCode(): Int = bytes.contentHashCode()
    }

    data class TransportError(val code: Int) : TransportFrame
}

class ObfuscatedTransport(
    val dcId: Int,
    private val paddedIntermediate: Boolean = false,
    private val mtProxySecret: ByteArray? = null,
    private val rng: SecureRandom = SecureRandom(),
) {
    private val usePaddedIntermediate: Boolean =
        paddedIntermediate || (mtProxySecret != null && mtProxySecret.size == 17 && mtProxySecret[0] == 0xdd.toByte())
    private val txCipher = Cipher.getInstance("AES/CTR/NoPadding")
    private val rxCipher = Cipher.getInstance("AES/CTR/NoPadding")
    private val rxBuffer = ByteArrayOutputStream()
    private var initialized = false

    fun createInitHeader(): ByteArray {
        val rawSecret = mtProxySecret?.let { s ->
            when {
                s.isEmpty() -> null
                s[0] == 0xee.toByte() ->
                    throw IllegalArgumentException("FakeTLS (ee) MTProxy secrets are not supported in v1.0")
                s[0] == 0xdd.toByte() && s.size != 17 ->
                    throw IllegalArgumentException("Invalid dd MTProxy secret size: ${s.size}")
                s.size == 17 && s[0] == 0xdd.toByte() -> s.copyOfRange(1, 17)
                s.size != 16 ->
                    throw IllegalArgumentException("Invalid MTProxy secret size: ${s.size} (expected 16 or 17 bytes)")
                else -> s.copyOfRange(0, 16)
            }
        }
        val buf = ByteArray(64)
        while (true) {
            rng.nextBytes(buf)
            if (!isForbiddenInit(buf)) break
        }
        val tag = if (usePaddedIntermediate) 0xdd.toByte() else 0xef.toByte()
        buf[56] = tag
        buf[57] = tag
        buf[58] = tag
        buf[59] = tag
        buf[60] = (dcId and 0xFF).toByte()
        buf[61] = ((dcId ushr 8) and 0xFF).toByte()

        val rev = buf.copyOfRange(8, 56).reversedArray()
        var txKey = buf.copyOfRange(8, 40)
        val txIv = buf.copyOfRange(40, 56)
        var rxKey = rev.copyOfRange(0, 32)
        val rxIv = rev.copyOfRange(32, 48)
        if (rawSecret != null && rawSecret.isNotEmpty()) {
            txKey = MtprotoCrypto.sha256(txKey, rawSecret)
            rxKey = MtprotoCrypto.sha256(rxKey, rawSecret)
        }
        txCipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(txKey, "AES"), IvParameterSpec(txIv))
        rxCipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(rxKey, "AES"), IvParameterSpec(rxIv))
        MtprotoCrypto.zeroize(txKey, rxKey, txIv, rxIv, rev)
        rawSecret?.let { MtprotoCrypto.zeroize(it) }
        initialized = true
        val encrypted = txCipher.update(buf)
        val header = buf.copyOf()
        System.arraycopy(encrypted, 56, header, 56, 8)
        return header
    }

    fun encodeFrame(payload: ByteArray): ByteArray {
        check(initialized) { "Call createInitHeader() before encoding frames" }
        val framed = if (usePaddedIntermediate) {
            require(payload.size <= MAX_PACKET_BYTES) { "Packet exceeds 16 MiB limit" }
            val maxPad = minOf(15, MAX_PACKET_BYTES - payload.size)
            val padLen = if (maxPad > 0) rng.nextInt(maxPad + 1) else 0
            val total = payload.size + padLen
            val out = ByteArray(4 + total)
            out[0] = (total and 0xFF).toByte()
            out[1] = ((total ushr 8) and 0xFF).toByte()
            out[2] = ((total ushr 16) and 0xFF).toByte()
            out[3] = ((total ushr 24) and 0xFF).toByte()
            System.arraycopy(payload, 0, out, 4, payload.size)
            if (padLen > 0) {
                val pad = ByteArray(padLen)
                rng.nextBytes(pad)
                System.arraycopy(pad, 0, out, 4 + payload.size, padLen)
            }
            out
        } else {
            require(payload.size % 4 == 0) { "Abridged packet must be 4-byte aligned" }
            val words = payload.size / 4
            if (words < 127) {
                val out = ByteArray(1 + payload.size)
                out[0] = words.toByte()
                System.arraycopy(payload, 0, out, 1, payload.size)
                out
            } else {
                val out = ByteArray(4 + payload.size)
                out[0] = 0x7f.toByte()
                out[1] = (words and 0xFF).toByte()
                out[2] = ((words ushr 8) and 0xFF).toByte()
                out[3] = ((words ushr 16) and 0xFF).toByte()
                System.arraycopy(payload, 0, out, 4, payload.size)
                out
            }
        }
        return txCipher.update(framed)
    }

    fun feed(chunk: ByteArray): List<TransportFrame> {
        check(initialized) { "Call createInitHeader() before decoding frames" }
        if (chunk.size > MAX_RX_BUFFER_BYTES - rxBuffer.size()) {
            rxBuffer.reset()
            throw IllegalStateException("RX buffer exceeded $MAX_RX_BUFFER_BYTES bytes")
        }
        val plain = rxCipher.update(chunk)
        if (plain != null && plain.isNotEmpty()) {
            rxBuffer.write(plain)
        }
        return drainFrames()
    }

    private fun drainFrames(): List<TransportFrame> {
        val frames = ArrayList<TransportFrame>()
        val all = rxBuffer.toByteArray()
        var offset = 0
        while (offset < all.size) {
            val result = if (usePaddedIntermediate) {
                readPaddedIntermediate(all, offset)
            } else {
                readAbridged(all, offset)
            } ?: break
            frames.add(result.first)
            offset = result.second
        }
        rxBuffer.reset()
        if (offset < all.size) {
            rxBuffer.write(all, offset, all.size - offset)
        }
        return frames
    }

    private fun readAbridged(buf: ByteArray, offset: Int): Pair<TransportFrame, Int>? {
        val avail = buf.size - offset
        if (avail < 1) return null
        val first = buf[offset].toInt() and 0xFF
        val len: Int
        val hdr: Int
        if (first < 127) {
            len = first * 4
            hdr = 1
        } else if (first == 127) {
            if (avail < 4) return null
            val words = (buf[offset + 1].toInt() and 0xFF) or
                ((buf[offset + 2].toInt() and 0xFF) shl 8) or
                ((buf[offset + 3].toInt() and 0xFF) shl 16)
            len = words * 4
            hdr = 4
        } else {
            throw IllegalStateException("Invalid abridged frame header: $first")
        }
        if (len <= 0 || len > MAX_PACKET_BYTES) throw IllegalStateException("Packet length out of bounds: $len")
        if (avail < hdr + len) return null
        val payload = buf.copyOfRange(offset + hdr, offset + hdr + len)
        if (len == 4) {
            val code = readLeInt(payload, 0)
            if (isTransportErrorCode(code)) {
                return TransportFrame.TransportError(code) to (offset + hdr + len)
            }
        }
        return TransportFrame.Payload(payload) to (offset + hdr + len)
    }

    private fun readPaddedIntermediate(buf: ByteArray, offset: Int): Pair<TransportFrame, Int>? {
        val avail = buf.size - offset
        if (avail < 4) return null
        val len = readLeInt(buf, offset)
        if (len <= 0 || len > MAX_PACKET_BYTES) throw IllegalStateException("Invalid frame length: $len")
        if (avail < 4 + len) return null
        val rawPayload = buf.copyOfRange(offset + 4, offset + 4 + len)
        if (len in 4..19) {
            val code = readLeInt(rawPayload, 0)
            if (isTransportErrorCode(code)) {
                return TransportFrame.TransportError(code) to (offset + 4 + len)
            }
        }
        val payload = stripPaddedIntermediateTrailer(rawPayload)
        return TransportFrame.Payload(payload) to (offset + 4 + len)
    }

    private fun stripPaddedIntermediateTrailer(raw: ByteArray): ByteArray {
        if (raw.size < 20) return raw
        val isUnencrypted = (0..7).all { raw[it] == 0.toByte() }
        return if (isUnencrypted) {
            val bodyLen = readLeInt(raw, 16)
            val exact = 20 + bodyLen
            if (bodyLen >= 0 && exact <= raw.size) raw.copyOf(exact) else raw
        } else if (raw.size >= 24) {
            val extraPad = (raw.size - 24) % 16
            if (extraPad in 1..15) raw.copyOf(raw.size - extraPad) else raw
        } else {
            raw
        }
    }

    private fun isTransportErrorCode(code: Int): Boolean = code < 0

    private fun isForbiddenInit(buf: ByteArray): Boolean {
        if ((buf[0].toInt() and 0xFF) == 0xEF) return true
        val b0 = readLeInt(buf, 0)
        val b1 = readLeInt(buf, 4)
        if (b1 == 0) return true
        val forbidden = intArrayOf(
            0x44414548, // HEAD
            0x54534f50, // POST
            0x20544547, // GET 
            0x4954504f, // OPTI
            0xeeeeeeeeL.toInt(),
            0xddddddddL.toInt(),
            0x02010316,
        )
        return b0 in forbidden
    }

    private fun readLeInt(buf: ByteArray, off: Int): Int =
        (buf[off].toInt() and 0xFF) or
            ((buf[off + 1].toInt() and 0xFF) shl 8) or
            ((buf[off + 2].toInt() and 0xFF) shl 16) or
            ((buf[off + 3].toInt() and 0xFF) shl 24)

    companion object {
        const val MAX_PACKET_BYTES: Int = 16 * 1024 * 1024
        const val MAX_RX_BUFFER_BYTES: Int = MAX_PACKET_BYTES + 1024
    }
}

class AbridgedCodec {
    private val rx = ByteArrayOutputStream()

    fun initByte(): ByteArray = byteArrayOf(0xEF.toByte())

    fun encode(payload: ByteArray): ByteArray {
        require(payload.size % 4 == 0 && payload.size <= ObfuscatedTransport.MAX_PACKET_BYTES)
        val words = payload.size / 4
        return if (words < 127) {
            byteArrayOf(words.toByte()) + payload
        } else {
            byteArrayOf(
                0x7f.toByte(),
                (words and 0xFF).toByte(),
                ((words ushr 8) and 0xFF).toByte(),
                ((words ushr 16) and 0xFF).toByte(),
            ) + payload
        }
    }

    fun feed(chunk: ByteArray): List<TransportFrame> {
        if (chunk.size > ObfuscatedTransport.MAX_RX_BUFFER_BYTES - rx.size()) {
            rx.reset()
            throw IllegalStateException("RX buffer exceeded ${ObfuscatedTransport.MAX_RX_BUFFER_BYTES} bytes")
        }
        rx.write(chunk)
        val all = rx.toByteArray()
        val frames = ArrayList<TransportFrame>()
        var offset = 0
        while (offset < all.size) {
            val first = all[offset].toInt() and 0xFF
            val len: Int
            val hdr: Int
            if (first < 127) {
                len = first * 4
                hdr = 1
            } else if (first == 127) {
                if (all.size - offset < 4) break
                val words = (all[offset + 1].toInt() and 0xFF) or
                    ((all[offset + 2].toInt() and 0xFF) shl 8) or
                    ((all[offset + 3].toInt() and 0xFF) shl 16)
                len = words * 4
                hdr = 4
            } else {
                throw IllegalStateException("Invalid abridged length byte: $first")
            }
            if (len <= 0 || len > ObfuscatedTransport.MAX_PACKET_BYTES) throw IllegalStateException("Frame length out of bounds: $len")
            if (all.size - offset < hdr + len) break
            val payload = all.copyOfRange(offset + hdr, offset + hdr + len)
            if (len == 4) {
                val code = (payload[0].toInt() and 0xFF) or
                    ((payload[1].toInt() and 0xFF) shl 8) or
                    ((payload[2].toInt() and 0xFF) shl 16) or
                    ((payload[3].toInt() and 0xFF) shl 24)
                if (code < 0) {
                    frames.add(TransportFrame.TransportError(code))
                    offset += hdr + len
                    continue
                }
            }
            frames.add(TransportFrame.Payload(payload))
            offset += hdr + len
        }
        rx.reset()
        if (offset < all.size) rx.write(all, offset, all.size - offset)
        return frames
    }
}
