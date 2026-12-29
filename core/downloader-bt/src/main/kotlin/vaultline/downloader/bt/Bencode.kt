/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.downloader.bt

/**
 * Codec Bencode ketat 100% Kotlin buat metadata torrent & tracker: batas kedalaman 64, batas ukuran 10 MiB, plus validasi kunci dictionary terurut biar nggak kena bomb atau OOM aneh.
 */

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

sealed interface BencodeValue {
    data class IntVal(val value: Long) : BencodeValue
    data class BytesVal(val value: ByteArray) : BencodeValue {
        fun asUtf8(): String = String(value, StandardCharsets.UTF_8)
        override fun equals(other: Any?): Boolean = other is BytesVal && value.contentEquals(other.value)
        override fun hashCode(): Int = value.contentHashCode()
    }
    data class ListVal(val items: List<BencodeValue>) : BencodeValue
    data class DictVal(val entries: LinkedHashMap<String, BencodeValue>) : BencodeValue {
        operator fun get(key: String): BencodeValue? = entries[key]
        fun getString(key: String): String? = (entries[key] as? BytesVal)?.asUtf8()
        fun getLong(key: String): Long? = (entries[key] as? IntVal)?.value
        fun getBytes(key: String): ByteArray? = (entries[key] as? BytesVal)?.value
        fun getList(key: String): List<BencodeValue>? = (entries[key] as? ListVal)?.items
        fun getDict(key: String): DictVal? = entries[key] as? DictVal
    }
}

class BencodeException(message: String) : IllegalArgumentException(message)

data class DecodedBencodeWithRawSlice(
    val value: BencodeValue,
    val consumedBytes: Int,
    val infoRange: IntRange? = null,
)

object Bencode {
    const val MAX_DEPTH: Int = 64
    const val MAX_TORRENT_BYTES: Int = 10 * 1024 * 1024

    fun decode(bytes: ByteArray, enforceTorrentSizeLimit: Boolean = true, requireSortedKeys: Boolean = true): BencodeValue =
        decodeWithInfoSlice(bytes, enforceTorrentSizeLimit, requireSortedKeys).value

    fun decodeWithInfoSlice(
        bytes: ByteArray,
        enforceTorrentSizeLimit: Boolean = true,
        requireSortedKeys: Boolean = true,
    ): DecodedBencodeWithRawSlice {
        if (enforceTorrentSizeLimit && bytes.size > MAX_TORRENT_BYTES) {
            throw BencodeException("Bencode payload exceeds 10 MiB safety cap")
        }
        val parser = Parser(bytes, requireSortedKeys)
        val result = parser.parseValue(depth = 0, isRootDict = true)
        return DecodedBencodeWithRawSlice(result, parser.pos, parser.infoSlice)
    }

    fun encode(value: BencodeValue): ByteArray {
        val out = ByteArrayOutputStream()
        writeValue(value, out, depth = 0)
        return out.toByteArray()
    }

    private fun writeValue(value: BencodeValue, out: ByteArrayOutputStream, depth: Int) {
        if (depth > MAX_DEPTH) throw BencodeException("Bencode encode depth exceeded ($MAX_DEPTH)")
        when (value) {
            is BencodeValue.IntVal -> {
                out.write('i'.code)
                out.write(value.value.toString().toByteArray(StandardCharsets.US_ASCII))
                out.write('e'.code)
            }
            is BencodeValue.BytesVal -> {
                out.write(value.value.size.toString().toByteArray(StandardCharsets.US_ASCII))
                out.write(':'.code)
                out.write(value.value)
            }
            is BencodeValue.ListVal -> {
                out.write('l'.code)
                for (item in value.items) writeValue(item, out, depth + 1)
                out.write('e'.code)
            }
            is BencodeValue.DictVal -> {
                out.write('d'.code)
                val sorted = value.entries.entries.sortedBy { it.key.toByteArray(StandardCharsets.UTF_8).toUnsignedKey() }
                for ((k, v) in sorted) {
                    val kb = k.toByteArray(StandardCharsets.UTF_8)
                    out.write(kb.size.toString().toByteArray(StandardCharsets.US_ASCII))
                    out.write(':'.code)
                    out.write(kb)
                    writeValue(v, out, depth + 1)
                }
                out.write('e'.code)
            }
        }
    }

    private fun ByteArray.toUnsignedKey(): String = joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private class Parser(
        private val data: ByteArray,
        private val requireSortedKeys: Boolean,
    ) {
        var pos: Int = 0
        var infoSlice: IntRange? = null

        fun parseValue(depth: Int, isRootDict: Boolean = false): BencodeValue {
            if (depth > MAX_DEPTH) throw BencodeException("Bencode nesting exceeds MAX_DEPTH ($MAX_DEPTH)")
            if (pos >= data.size) throw BencodeException("Unexpected EOF at offset $pos")
            return when (val ch = data[pos].toInt() and 0xFF) {
                'i'.code -> parseInt()
                'l'.code -> parseList(depth)
                'd'.code -> parseDict(depth, isRootDict)
                in '0'.code..'9'.code -> parseBytes()
                else -> throw BencodeException("Invalid bencode token 0x${ch.toString(16)} at offset $pos")
            }
        }

        private fun parseInt(): BencodeValue.IntVal {
            pos++ // skip 'i'
            val end = indexOf('e'.code.toByte(), pos)
            if (end < 0) throw BencodeException("Unterminated bencode integer")
            val raw = String(data, pos, end - pos, StandardCharsets.US_ASCII)
            if (raw.isEmpty() || raw == "-0" || (raw.length > 1 && raw.startsWith('0')) || raw.startsWith("-0")) {
                throw BencodeException("Invalid canonical bencode integer: '$raw'")
            }
            val parsed = raw.toLongOrNull() ?: throw BencodeException("Integer overflow in bencode: '$raw'")
            pos = end + 1
            return BencodeValue.IntVal(parsed)
        }

        private fun parseBytes(): BencodeValue.BytesVal {
            val colon = indexOf(':'.code.toByte(), pos)
            if (colon < 0) throw BencodeException("Unterminated bencode string length")
            val lenStr = String(data, pos, colon - pos, StandardCharsets.US_ASCII)
            if (lenStr.isEmpty() || (lenStr.length > 1 && lenStr.startsWith('0'))) {
                throw BencodeException("Invalid bencode string length: '$lenStr'")
            }
            val len = lenStr.toIntOrNull() ?: throw BencodeException("String length overflow: '$lenStr'")
            if (len < 0) throw BencodeException("Negative bencode string length: $len")
            val start = colon + 1
            val remaining = data.size - start
            if (len > remaining) throw BencodeException("Bencode string length $len exceeds remaining bytes $remaining")
            val slice = data.copyOfRange(start, start + len)
            pos = start + len
            return BencodeValue.BytesVal(slice)
        }

        private fun parseList(depth: Int): BencodeValue.ListVal {
            pos++ // skip 'l'
            val items = ArrayList<BencodeValue>()
            while (true) {
                if (pos >= data.size) throw BencodeException("Unterminated bencode list")
                if (data[pos] == 'e'.code.toByte()) {
                    pos++
                    return BencodeValue.ListVal(items)
                }
                items.add(parseValue(depth + 1))
            }
        }

        private fun parseDict(depth: Int, isRootDict: Boolean): BencodeValue.DictVal {
            pos++ // skip 'd'
            val map = LinkedHashMap<String, BencodeValue>()
            var prevKeyBytes: ByteArray? = null
            while (true) {
                if (pos >= data.size) throw BencodeException("Unterminated bencode dictionary")
                if (data[pos] == 'e'.code.toByte()) {
                    pos++
                    return BencodeValue.DictVal(map)
                }
                val keyObj = parseBytes()
                if (requireSortedKeys && prevKeyBytes != null && compareUnsigned(prevKeyBytes, keyObj.value) >= 0) {
                    throw BencodeException("Dictionary keys are not strictly sorted/unique")
                }
                prevKeyBytes = keyObj.value
                val key = keyObj.asUtf8()
                val valueStart = pos
                val value = parseValue(depth + 1)
                if (isRootDict && depth == 0 && key == "info") {
                    infoSlice = valueStart until pos
                }
                map[key] = value
            }
        }

        private fun indexOf(target: Byte, from: Int): Int {
            for (i in from until data.size) {
                if (data[i] == target) return i
            }
            return -1
        }

        private fun compareUnsigned(a: ByteArray, b: ByteArray): Int {
            val min = minOf(a.size, b.size)
            for (i in 0 until min) {
                val cmp = (a[i].toInt() and 0xFF).compareTo(b[i].toInt() and 0xFF)
                if (cmp != 0) return cmp
            }
            return a.size.compareTo(b.size)
        }
    }
}
