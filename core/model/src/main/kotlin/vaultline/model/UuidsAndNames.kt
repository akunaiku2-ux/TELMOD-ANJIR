/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.model

/**
 * Utility buat bikin UUIDv7 berurutan waktu, normalisasi NFC & validasi nama file biar bebas slash/NUL, tebak MIME & kategori, plus formatter ukuran biner KiB/MiB dan sanitasi sel CSV anti formula injection.
 */

import java.security.SecureRandom
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

object Uuids {
    private val rng = SecureRandom()

    fun randomBytes(): ByteArray = toBytes(UUID.randomUUID())

    fun randomString(): String = UUID.randomUUID().toString()

    fun uuidV7String(nowMs: Long = System.currentTimeMillis()): String {
        val bytes = ByteArray(16)
        rng.nextBytes(bytes)
        bytes[0] = ((nowMs ushr 40) and 0xFFL).toByte()
        bytes[1] = ((nowMs ushr 32) and 0xFFL).toByte()
        bytes[2] = ((nowMs ushr 24) and 0xFFL).toByte()
        bytes[3] = ((nowMs ushr 16) and 0xFFL).toByte()
        bytes[4] = ((nowMs ushr 8) and 0xFFL).toByte()
        bytes[5] = (nowMs and 0xFFL).toByte()
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x70).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        return fromBytes(bytes)
    }

    fun toBytes(uuid: String): ByteArray {
        val parsed = UUID.fromString(uuid)
        return toBytes(parsed)
    }

    fun toBytes(uuid: UUID): ByteArray {
        val out = ByteArray(16)
        var msb = uuid.mostSignificantBits
        var lsb = uuid.leastSignificantBits
        for (i in 7 downTo 0) {
            out[i] = (msb and 0xFFL).toByte()
            msb = msb ushr 8
        }
        for (i in 15 downTo 8) {
            out[i] = (lsb and 0xFFL).toByte()
            lsb = lsb ushr 8
        }
        return out
    }

    fun fromBytes(bytes: ByteArray): String {
        require(bytes.size == 16) { "UUID must be exactly 16 bytes" }
        var msb = 0L
        var lsb = 0L
        for (i in 0..7) msb = (msb shl 8) or (bytes[i].toLong() and 0xFFL)
        for (i in 8..15) lsb = (lsb shl 8) or (bytes[i].toLong() and 0xFFL)
        return UUID(msb, lsb).toString()
    }
}

object FileNames {
    fun validateNewName(raw: String): String {
        val normalized = Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
        val utf8 = normalized.toByteArray(Charsets.UTF_8)
        require(utf8.isNotEmpty() && utf8.size <= 255) { "File name must be 1..255 UTF-8 bytes" }
        require('/' !in normalized && '\u0000' !in normalized) { "File name cannot contain slash or NUL" }
        require(normalized != "." && normalized != "..") { "Invalid file name" }
        return normalized
    }

    fun sanitizeLocalFileName(name: String): String {
        val replaced = name.map { ch ->
            if (ch == '/' || ch == '\\' || ch == ':' || ch == '*' || ch == '?' ||
                ch == '"' || ch == '<' || ch == '>' || ch == '|' || ch == '\u0000'
            ) '_' else ch
        }.joinToString("").trim().trimEnd('.')
        return if (replaced.isEmpty() || replaced == "." || replaced == "..") "file" else replaced.take(200)
    }

    fun conflictName(original: String, shortDeviceId: String): String {
        val dot = original.lastIndexOf('.')
        val suffix = " (conflict ${shortDeviceId.take(6)})"
        return if (dot > 0 && dot < original.length - 1) {
            original.substring(0, dot) + suffix + original.substring(dot)
        } else {
            original + suffix
        }
    }

    fun inferCategory(mimeType: String?, fileName: String): FileCategory {
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        return when {
            mime.startsWith("video/") -> FileCategory.VIDEO
            mime.startsWith("audio/") -> FileCategory.AUDIO
            mime.startsWith("image/") -> FileCategory.IMAGE
            mime in ARCHIVE_MIMES -> FileCategory.ARCHIVE
            mime.startsWith("text/") || mime == "application/pdf" || mime.contains("document") || mime.contains("spreadsheet") -> FileCategory.DOCUMENT
            else -> inferCategoryByExtension(fileName)
        }
    }

    private fun inferCategoryByExtension(name: String): FileCategory {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "mp4", "mkv", "mov", "avi", "webm", "m4v", "ts" -> FileCategory.VIDEO
            "mp3", "flac", "wav", "m4a", "ogg", "opus", "aac" -> FileCategory.AUDIO
            "jpg", "jpeg", "png", "webp", "gif", "heic", "bmp", "svg" -> FileCategory.IMAGE
            "pdf", "md", "txt", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "json", "xml", "rtf" -> FileCategory.DOCUMENT
            "zip", "tar", "gz", "bz2", "xz", "7z", "rar", "zst" -> FileCategory.ARCHIVE
            else -> FileCategory.OTHER
        }
    }

    fun inferMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            "m4a" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "pdf" -> "application/pdf"
            "md" -> "text/markdown"
            "txt", "log" -> "text/plain"
            "json" -> "application/json"
            "csv" -> "text/csv"
            "zip" -> "application/zip"
            "tar" -> "application/x-tar"
            "gz" -> "application/gzip"
            "7z" -> "application/x-7z-compressed"
            else -> "application/octet-stream"
        }
    }

    private val ARCHIVE_MIMES = setOf(
        "application/zip",
        "application/x-tar",
        "application/gzip",
        "application/x-7z-compressed",
        "application/x-rar-compressed",
        "application/zstd",
    )
}

object BinarySizes {
    private val UNITS = arrayOf("B", "KiB", "MiB", "GiB", "TiB", "PiB")

    fun format(bytes: Long, locale: Locale = Locale.getDefault()): String {
        if (bytes < 0) return "—"
        if (bytes < 1024L) return "$bytes B"
        var value = bytes.toDouble()
        var idx = 0
        while (value >= 1024.0 && idx < UNITS.lastIndex) {
            value /= 1024.0
            idx++
        }
        return String.format(locale, "%.2f %s", value, UNITS[idx])
    }

    fun formatRate(bytesPerSecond: Long?, locale: Locale = Locale.getDefault()): String {
        if (bytesPerSecond == null || bytesPerSecond <= 0L) return "—"
        return "${format(bytesPerSecond, locale)}/s"
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSec = ms / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.ROOT, "%d:%02d", m, s)
        }
    }

    fun csvCell(raw: String): String {
        val guarded = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else raw
        return if (guarded.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${guarded.replace("\"", "\"\"")}\""
        } else guarded
    }
}
