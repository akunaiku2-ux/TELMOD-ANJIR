/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.downloader.bt

/**
 * Parser metadata BEP 3 (.torrent single/multi-file) dan magnet URI (hex 40 & base32 32), lengkap sama hash SHA-1 info_hash, hormati flag private=1 (BEP 27), dan sanitasi path anti-traversal buat semua file torrent.
 */

import vaultline.model.PathSanitizer
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

data class ParsedTorrentFileEntry(
    val index: Int,
    val relativePath: String,
    val pathSegments: List<String>,
    val sizeBytes: Long,
    val offsetInTorrent: Long,
)

data class ParsedTorrent(
    val infoHash: ByteArray,
    val infoHashHex: String,
    val name: String,
    val pieceLength: Long,
    val pieceHashes: List<ByteArray>,
    val totalBytes: Long,
    val isPrivate: Boolean,
    val trackers: List<String>,
    val files: List<ParsedTorrentFileEntry>,
    val rawInfoDict: ByteArray,
) {
    fun verifyPiece(pieceIndex: Int, pieceData: ByteArray): Boolean {
        if (pieceIndex !in pieceHashes.indices) return false
        val actual = MessageDigest.getInstance("SHA-1").digest(pieceData)
        return MessageDigest.isEqual(actual, pieceHashes[pieceIndex])
    }
}

data class MagnetLink(
    val infoHash: ByteArray,
    val infoHashHex: String,
    val displayName: String?,
    val trackers: List<String>,
    val webSeeds: List<String>,
)

object TorrentMetadataParser {
    fun parseTorrentBytes(bytes: ByteArray): ParsedTorrent {
        val decoded = Bencode.decodeWithInfoSlice(bytes, enforceTorrentSizeLimit = true, requireSortedKeys = true)
        val root = decoded.value as? BencodeValue.DictVal
            ?: throw BencodeException("Torrent root must be a bencode dictionary")
        val infoSlice = decoded.infoRange
            ?: throw BencodeException("Torrent missing 'info' dictionary")
        val rawInfo = bytes.copyOfRange(infoSlice.first, infoSlice.last + 1)
        val info = root.getDict("info")
            ?: throw BencodeException("Torrent 'info' field must be a dictionary")

        val trackers = LinkedHashSet<String>()
        root.getString("announce")?.trim()?.takeIf { it.isNotEmpty() }?.let { trackers.add(it) }
        root.getList("announce-list")?.forEach { tier ->
            if (tier is BencodeValue.ListVal) {
                tier.items.forEach { entry ->
                    if (entry is BencodeValue.BytesVal) {
                        entry.asUtf8().trim().takeIf { it.isNotEmpty() }?.let { trackers.add(it) }
                    }
                }
            }
        }
        return parseFromInfoDict(info, rawInfo, trackers.toList())
    }

    fun parseFromInfoDict(
        info: BencodeValue.DictVal,
        rawInfoBytes: ByteArray,
        trackers: List<String> = emptyList(),
    ): ParsedTorrent {
        val rawName = info.getString("name") ?: throw BencodeException("Torrent info missing 'name'")
        val safeName = PathSanitizer.sanitizeFileName(rawName, fallback = "torrent_download")
        val pieceLength = info.getLong("piece length") ?: throw BencodeException("Torrent info missing 'piece length'")
        require(pieceLength > 0L && pieceLength <= 64L * 1024L * 1024L) { "Invalid piece length: $pieceLength" }

        val piecesBytes = info.getBytes("pieces") ?: throw BencodeException("Torrent info missing 'pieces'")
        require(piecesBytes.isNotEmpty() && piecesBytes.size % 20 == 0) {
            "Torrent 'pieces' length must be a positive multiple of 20"
        }
        val pieceCount = piecesBytes.size / 20
        val pieceHashes = List(pieceCount) { idx ->
            piecesBytes.copyOfRange(idx * 20, (idx + 1) * 20)
        }

        val isPrivate = (info.getLong("private") ?: 0L) == 1L
        val filesList = info.getList("files")
        val entries = ArrayList<ParsedTorrentFileEntry>()
        var total = 0L

        if (filesList == null) {
            val length = info.getLong("length") ?: throw BencodeException("Single-file torrent missing 'length'")
            require(length >= 0L) { "Negative torrent file length" }
            entries.add(
                ParsedTorrentFileEntry(
                    index = 0,
                    relativePath = safeName,
                    pathSegments = listOf(safeName),
                    sizeBytes = length,
                    offsetInTorrent = 0L,
                ),
            )
            total = length
        } else {
            require(filesList.isNotEmpty()) { "Multi-file torrent has empty 'files' list" }
            filesList.forEachIndexed { idx, node ->
                val fd = node as? BencodeValue.DictVal ?: throw BencodeException("Torrent file entry must be a dictionary")
                val length = fd.getLong("length") ?: throw BencodeException("Torrent file entry missing 'length'")
                require(length >= 0L) { "Negative torrent file length at index $idx" }
                val rawPathItems = fd.getList("path") ?: throw BencodeException("Torrent file entry missing 'path'")
                val rawSegments = rawPathItems.map { seg ->
                    (seg as? BencodeValue.BytesVal)?.asUtf8()
                        ?: throw BencodeException("Torrent file path segment must be bytes")
                }
                // Reject path traversal segments (.. or absolute paths).
                val cleanSegments = PathSanitizer.sanitizeRelativePath(rawSegments)
                    ?: throw BencodeException("Unsafe path traversal segment rejected in torrent file list: $rawSegments")
                val rel = (listOf(safeName) + cleanSegments).joinToString("/")
                entries.add(
                    ParsedTorrentFileEntry(
                        index = idx,
                        relativePath = rel,
                        pathSegments = listOf(safeName) + cleanSegments,
                        sizeBytes = length,
                        offsetInTorrent = total,
                    ),
                )
                total = Math.addExact(total, length)
            }
        }

        val infoHash = MessageDigest.getInstance("SHA-1").digest(rawInfoBytes)
        val infoHashHex = infoHash.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        return ParsedTorrent(
            infoHash = infoHash,
            infoHashHex = infoHashHex,
            name = safeName,
            pieceLength = pieceLength,
            pieceHashes = pieceHashes,
            totalBytes = total,
            isPrivate = isPrivate,
            trackers = trackers,
            files = entries,
            rawInfoDict = rawInfoBytes,
        )
    }
}

object MagnetParser {
    fun parse(rawUri: String): MagnetLink {
        val trimmed = rawUri.trim()
        require(trimmed.startsWith("magnet:?", ignoreCase = true)) { "URI must start with magnet:?" }
        val query = trimmed.substringAfter("?")
        var infoHash: ByteArray? = null
        var displayName: String? = null
        val trackers = LinkedHashSet<String>()
        val webSeeds = LinkedHashSet<String>()

        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val key = pair.substringBefore('=').lowercase(Locale.ROOT)
            val rawVal = pair.substringAfter('=', "")
            val decoded = URLDecoder.decode(rawVal, StandardCharsets.UTF_8.name())
            when (key) {
                "xt" -> {
                    val prefix = "urn:btih:"
                    if (decoded.startsWith(prefix, ignoreCase = true)) {
                        val token = decoded.substring(prefix.length).trim()
                        infoHash = when (token.length) {
                            40 -> decodeHex(token)
                            32 -> decodeBase32(token)
                            else -> throw IllegalArgumentException("Invalid btih length: ${token.length}")
                        }
                    }
                }
                "dn" -> if (decoded.isNotBlank()) displayName = PathSanitizer.sanitizeFileName(decoded)
                "tr" -> if (decoded.isNotBlank()) {
                    val scheme = runCatching { URI(decoded).scheme?.lowercase(Locale.ROOT) }.getOrNull()
                    if (scheme in setOf("http", "https", "udp")) trackers.add(decoded)
                }
                "ws" -> if (decoded.isNotBlank()) {
                    val scheme = runCatching { URI(decoded).scheme?.lowercase(Locale.ROOT) }.getOrNull()
                    if (scheme in setOf("http", "https")) webSeeds.add(decoded)
                }
            }
        }
        val hash = infoHash ?: throw IllegalArgumentException("Magnet URI missing valid xt=urn:btih parameter")
        require(hash.size == 20) { "Info hash must be 20 bytes" }
        return MagnetLink(
            infoHash = hash,
            infoHashHex = hash.joinToString("") { "%02x".format(it.toInt() and 0xFF) },
            displayName = displayName,
            trackers = trackers.toList(),
            webSeeds = webSeeds.toList(),
        )
    }

    private fun decodeHex(hex: String): ByteArray {
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            require(hi >= 0 && lo >= 0) { "Invalid hex character in magnet btih" }
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private fun decodeBase32(input: String): ByteArray {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val clean = input.uppercase(Locale.ROOT).trimEnd('=')
        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>(clean.length * 5 / 8)
        for (ch in clean) {
            val idx = alphabet.indexOf(ch)
            require(idx >= 0) { "Invalid Base32 character '$ch' in magnet btih" }
            buffer = (buffer shl 5) or idx
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return out.toByteArray()
    }
}
