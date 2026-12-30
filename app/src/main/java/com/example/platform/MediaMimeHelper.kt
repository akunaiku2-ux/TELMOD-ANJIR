/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Pemilah tipe file & MIME yang konsisten buat nentuin viewer internal (Video/Audio/Image/PDF/Text/ArchiveDoc), deteksi GIF/WebP animasi, Markdown, CSV, sampai MIME akurat buat Intent aplikasi eksternal.
 */

import vaultline.model.FileCategory
import vaultline.model.FileItem
import java.util.Locale

enum class ViewerKind {
    VIDEO,
    AUDIO,
    IMAGE,
    PDF,
    TEXT,
    ARCHIVE_DOC,
    OTHER,
}

object MediaMimeHelper {
    private val VIDEO_EXT = setOf("mp4", "m4v", "mkv", "webm", "mov", "avi", "ts", "m2ts", "3gp", "3g2", "flv", "wmv", "mpg", "mpeg", "m2v", "ogv")
    private val AUDIO_EXT = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma", "amr", "mka")
    private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "heix", "avif", "jxl")
    private val TEXT_EXT = setOf(
        "txt", "md", "markdown", "csv", "tsv", "log", "json", "xml", "yaml", "yml",
        "ini", "cfg", "conf", "toml", "kt", "kts", "java", "py", "js", "ts", "html",
        "css", "sql", "sh", "gradle", "properties", "srt", "vtt", "ass", "ssa",
    )
    private val ARCHIVE_DOC_EXT = setOf("zip", "docx", "xlsx", "pptx", "odt", "ods", "odp", "odf", "epub")

    fun extOf(fileName: String): String =
        fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)

    fun viewerKindFor(item: FileItem): ViewerKind {
        if (item.isFolder) return ViewerKind.OTHER
        val ext = extOf(item.name)
        val mime = item.mimeType.lowercase(Locale.ROOT)
        return when {
            ext == "pdf" || mime == "application/pdf" -> ViewerKind.PDF
            item.category == FileCategory.VIDEO || ext in VIDEO_EXT || mime.startsWith("video/") -> ViewerKind.VIDEO
            item.category == FileCategory.AUDIO || ext in AUDIO_EXT || mime.startsWith("audio/") -> ViewerKind.AUDIO
            item.category == FileCategory.IMAGE || ext in IMAGE_EXT || mime.startsWith("image/") -> ViewerKind.IMAGE
            ext in ARCHIVE_DOC_EXT -> ViewerKind.ARCHIVE_DOC
            ext in TEXT_EXT || mime.startsWith("text/") || mime == "application/json" || mime == "application/xml" -> ViewerKind.TEXT
            item.category == FileCategory.ARCHIVE -> ViewerKind.ARCHIVE_DOC
            else -> ViewerKind.OTHER
        }
    }

    fun isAnimatedImage(fileName: String, mimeType: String): Boolean {
        val ext = extOf(fileName)
        val mime = mimeType.lowercase(Locale.ROOT)
        return ext == "gif" || mime == "image/gif" || ext == "webp" || mime == "image/webp" || ext == "avif" || mime == "image/avif"
    }

    fun isMarkdown(fileName: String): Boolean = extOf(fileName) in setOf("md", "markdown")
    fun isCsv(fileName: String): Boolean = extOf(fileName) in setOf("csv", "tsv")

    fun isExternalOnlyArchive(fileName: String): Boolean = extOf(fileName) in setOf("rar", "7z", "tar", "gz", "bz2", "xz", "iso")

    fun resolveMime(fileName: String, fallbackMime: String? = null): String {
        val ext = extOf(fileName)
        val fromExt = when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "ts", "m2ts" -> "video/mp2t"
            "3gp" -> "video/3gpp"
            "3g2" -> "video/3gpp2"
            "mpg", "mpeg", "m2v" -> "video/mpeg"
            "ogv" -> "video/ogg"
            "flv" -> "video/x-flv"
            "wmv" -> "video/x-ms-wmv"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "mka" -> "audio/x-matroska"
            "flac" -> "audio/flac"
            "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "wma" -> "audio/x-ms-wma"
            "amr" -> "audio/amr"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            "heic", "heif", "heix" -> "image/heic"
            "avif" -> "image/avif"
            "jxl" -> "image/jxl"
            "pdf" -> "application/pdf"
            "txt", "log", "ini", "cfg", "conf", "kt", "kts", "java", "py", "sh", "sql" -> "text/plain"
            "md", "markdown" -> "text/markdown"
            "csv" -> "text/csv"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "zip" -> "application/zip"
            "epub" -> "application/epub+zip"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "srt" -> "application/x-subrip"
            "vtt" -> "text/vtt"
            "ass", "ssa" -> "text/x-ssa"
            else -> null
        }
        return fromExt ?: fallbackMime?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
    }
}
