/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.tl

/**
 * Pondasi baca-tulis biner TL (TlReader/TlWriter): handle little-endian, padding string 4 byte, limit kedalaman vektor, exception terstruktur, plus helper hexToBytes/toHexLower.
 */

import java.nio.charset.StandardCharsets

const val TL_LAYER: Int = 237

const val TL_BOOL_TRUE: Int = 0x997275b5L.toInt()
const val TL_BOOL_FALSE: Int = 0xbc799737L.toInt()
const val TL_VECTOR: Int = 0x1cb5c415

interface TlObject {
    val constructorId: Int
    fun serialize(writer: TlWriter)
}

fun interface TlDecoder<T> {
    fun decode(reader: TlReader): T
}

interface TlFunction<R> : TlObject {
    val responseDecoder: TlDecoder<R>
}

sealed class TlException(message: String) : Exception(message) {
    class UnexpectedEof(val need: Int, val have: Int) :
        TlException("Unexpected EOF: need $need bytes, have $have")

    class UnknownConstructor(val id: Int, val typeName: String) :
        TlException("Unknown constructor 0x${id.toUInt().toString(16)} for $typeName")

    class DepthExceeded : TlException("TL nesting depth exceeded limit")

    class LengthOutOfRange(val value: Long) :
        TlException("TL length out of range: $value")

    class TrailingBytes(val count: Int) :
        TlException("Unexpected trailing bytes: $count")

    class InvalidUtf8(val byteCount: Int) :
        TlException("Invalid UTF-8 in TL string field ($byteCount bytes)")
}

class TlReader(private val data: ByteArray, offset: Int = 0, length: Int = data.size - offset) {
    private var pos: Int = offset
    private val end: Int = offset + length
    private var depth: Int = 0

    init {
        if (offset < 0 || length < 0 || end > data.size) {
            throw TlException.LengthOutOfRange(length.toLong())
        }
    }

    /** Underlying buffer (read-only sharing; do not mutate). */
    val bytes: ByteArray get() = data

    val position: Int get() = pos
    val remaining: Int get() = end - pos

    fun enterContainer() {
        depth++
        if (depth > MAX_DEPTH) throw TlException.DepthExceeded()
    }

    fun exitContainer() {
        if (depth > 0) depth--
    }

    fun peekInt(): Int {
        ensure(4)
        return (data[pos].toInt() and 0xFF) or
            ((data[pos + 1].toInt() and 0xFF) shl 8) or
            ((data[pos + 2].toInt() and 0xFF) shl 16) or
            ((data[pos + 3].toInt() and 0xFF) shl 24)
    }

    fun readInt(): Int {
        val v = peekInt()
        pos += 4
        return v
    }

    fun readLong(): Long {
        ensure(8)
        var v = 0L
        for (i in 0..7) {
            v = v or ((data[pos + i].toLong() and 0xFFL) shl (i * 8))
        }
        pos += 8
        return v
    }

    fun readDouble(): Double = java.lang.Double.longBitsToDouble(readLong())

    fun readInt128(): ByteArray = readRaw(16)

    fun readInt256(): ByteArray = readRaw(32)

    fun readRaw(count: Int): ByteArray {
        if (count < 0) throw TlException.LengthOutOfRange(count.toLong())
        ensure(count)
        val out = data.copyOfRange(pos, pos + count)
        pos += count
        return out
    }

    fun readBytes(): ByteArray {
        ensure(1)
        val first = data[pos++].toInt() and 0xFF
        val len: Int
        val headerSize: Int
        if (first < 254) {
            len = first
            headerSize = 1
        } else if (first == 254) {
            ensure(3)
            len = (data[pos].toInt() and 0xFF) or
                ((data[pos + 1].toInt() and 0xFF) shl 8) or
                ((data[pos + 2].toInt() and 0xFF) shl 16)
            pos += 3
            if (len < 254) throw TlException.LengthOutOfRange(len.toLong())
            headerSize = 4
        } else {
            throw TlException.LengthOutOfRange(first.toLong())
        }
        if (len < 0 || len > remaining) throw TlException.LengthOutOfRange(len.toLong())
        val out = data.copyOfRange(pos, pos + len)
        pos += len
        val pad = (4 - ((headerSize + len) % 4)) % 4
        ensure(pad)
        pos += pad
        return out
    }

    fun readString(): String = String(readBytes(), StandardCharsets.UTF_8)

    /**
     * Strict UTF-8 read: malformed byte sequences throw instead of being
     * silently replaced with U+FFFD. Use for values that are sent back to the
     * server (e.g. phone_code_hash), where lossy decoding would corrupt the
     * echoed value. Display-only fields keep the lossy [readString].
     */
    fun readStringStrict(): String {
        val bytes = readBytes()
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
        return try {
            decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        } catch (e: java.nio.charset.CharacterCodingException) {
            throw TlException.InvalidUtf8(bytes.size)
        }
    }

    fun readBool(): Boolean {
        val ctor = readInt()
        return when (ctor) {
            TL_BOOL_TRUE -> true
            TL_BOOL_FALSE -> false
            else -> throw TlException.UnknownConstructor(ctor, "Bool")
        }
    }

    fun <T> readVector(elementDecoder: TlDecoder<T>): List<T> {
        val ctor = readInt()
        if (ctor != TL_VECTOR) throw TlException.UnknownConstructor(ctor, "Vector")
        return readBareVector(elementDecoder)
    }

    fun <T> readBareVector(elementDecoder: TlDecoder<T>): List<T> {
        val count = readInt()
        if (count < 0 || count.toLong() * 4L > remaining.toLong()) {
            throw TlException.LengthOutOfRange(count.toLong())
        }
        enterContainer()
        try {
            val out = ArrayList<T>(count.coerceAtMost(MAX_INITIAL_CAPACITY))
            repeat(count) { out.add(elementDecoder.decode(this)) }
            return out
        } finally {
            exitContainer()
        }
    }

    fun readRemainingBytes(): ByteArray = readRaw(remaining)

    fun ensureConsumed() {
        if (remaining != 0) throw TlException.TrailingBytes(remaining)
    }

    private fun ensure(need: Int) {
        if (need < 0 || need > remaining) {
            throw TlException.UnexpectedEof(need, remaining)
        }
    }

    companion object {
        const val MAX_DEPTH: Int = 64
        private const val MAX_INITIAL_CAPACITY: Int = 1024
    }
}

class TlWriter(initialCapacity: Int = 256) {
    private var buf: ByteArray = ByteArray(initialCapacity.coerceAtLeast(32))
    private var pos: Int = 0

    val size: Int get() = pos

    fun writeInt(value: Int) {
        ensureCapacity(4)
        buf[pos++] = (value and 0xFF).toByte()
        buf[pos++] = ((value ushr 8) and 0xFF).toByte()
        buf[pos++] = ((value ushr 16) and 0xFF).toByte()
        buf[pos++] = ((value ushr 24) and 0xFF).toByte()
    }

    fun writeLong(value: Long) {
        ensureCapacity(8)
        for (i in 0..7) {
            buf[pos++] = ((value ushr (i * 8)) and 0xFFL).toByte()
        }
    }

    fun writeDouble(value: Double) = writeLong(java.lang.Double.doubleToRawLongBits(value))

    fun writeInt128(value: ByteArray) {
        require(value.size == 16) { "int128 must be 16 bytes" }
        writeRaw(value)
    }

    fun writeInt256(value: ByteArray) {
        require(value.size == 32) { "int256 must be 32 bytes" }
        writeRaw(value)
    }

    fun writeRaw(value: ByteArray) {
        ensureCapacity(value.size)
        System.arraycopy(value, 0, buf, pos, value.size)
        pos += value.size
    }

    fun writeBytes(value: ByteArray) {
        val len = value.size
        val headerSize: Int
        if (len <= 253) {
            ensureCapacity(1 + len + 3)
            buf[pos++] = len.toByte()
            headerSize = 1
        } else {
            require(len <= 0xFFFFFF) { "TL bytes exceed 24-bit length" }
            ensureCapacity(4 + len + 3)
            buf[pos++] = 254.toByte()
            buf[pos++] = (len and 0xFF).toByte()
            buf[pos++] = ((len ushr 8) and 0xFF).toByte()
            buf[pos++] = ((len ushr 16) and 0xFF).toByte()
            headerSize = 4
        }
        System.arraycopy(value, 0, buf, pos, len)
        pos += len
        val pad = (4 - ((headerSize + len) % 4)) % 4
        repeat(pad) { buf[pos++] = 0 }
    }

    fun writeString(value: String) = writeBytes(value.toByteArray(StandardCharsets.UTF_8))

    fun writeBool(value: Boolean) = writeInt(if (value) TL_BOOL_TRUE else TL_BOOL_FALSE)

    fun <T> writeVector(values: List<T>, elementWriter: (TlWriter, T) -> Unit) {
        writeInt(TL_VECTOR)
        writeInt(values.size)
        for (item in values) elementWriter(this, item)
    }

    fun <T> writeBareVector(values: List<T>, elementWriter: (TlWriter, T) -> Unit) {
        writeInt(values.size)
        for (item in values) elementWriter(this, item)
    }

    fun toByteArray(): ByteArray = buf.copyOf(pos)

    private fun ensureCapacity(extra: Int) {
        val required = pos + extra
        if (required <= buf.size) return
        var newCap = buf.size
        while (newCap < required) newCap = (newCap shl 1).coerceAtLeast(required)
        buf = buf.copyOf(newCap)
    }
}

fun ByteArray.toHexLower(): String {
    val chars = CharArray(size * 2)
    val hex = "0123456789abcdef"
    for (i in indices) {
        val b = this[i].toInt() and 0xFF
        chars[i * 2] = hex[b ushr 4]
        chars[i * 2 + 1] = hex[b and 0x0F]
    }
    return String(chars)
}

fun String.hexToBytes(): ByteArray {
    val clean = this.trim()
    require(clean.length % 2 == 0) { "Hex string must have even length" }
    val out = ByteArray(clean.length / 2)
    var i = 0
    while (i < clean.length) {
        val hi = clean[i].digitToInt(16)
        val lo = clean[i + 1].digitToInt(16)
        out[i / 2] = ((hi shl 4) or lo).toByte()
        i += 2
    }
    return out
}
