/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Ekstraktor thumbnail & cover tertanam pure Kotlin buat berkas Office (.docx/.xlsx/.pptx), ODF (.odt/.ods/.odp), dan EPUB (baca container.xml -> OPF -> cover-image) dengan guard ketat anti zip-bomb, anti path-traversal, dan batas 2 MiB.
 */

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

object CoverExtractor {
    const val MAX_ENTRIES: Int = 512
    const val MAX_THUMB_BYTES: Int = 2 * 1024 * 1024
    const val MAX_XML_BYTES: Int = 512 * 1024
    const val MAX_TOTAL_DECOMPRESSED: Long = 8L * 1024L * 1024L
    const val MAX_RATIO: Long = 100L

    fun extractCoverBytes(fileName: String, openStream: () -> InputStream): ByteArray? {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "docx", "xlsx", "pptx" -> extractOfficeThumbnail(openStream)
            "odt", "ods", "odp", "odf" -> extractSingleZipEntry(openStream, "thumbnails/thumbnail.png")
            "epub" -> extractEpubCover(openStream)
            else -> null
        }
    }

    private fun extractOfficeThumbnail(openStream: () -> InputStream): ByteArray? {
        val primary = listOf("docprops/thumbnail.jpeg", "docprops/thumbnail.jpg", "docprops/thumbnail.png", "docprops/thumbnail.webp")
        var fallbackMedia: ByteArray? = null
        openStream().use { raw ->
            ZipInputStream(raw).use { zis ->
                var entries = 0
                var totalRead = 0L
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (++entries > MAX_ENTRIES) break
                    val norm = normalizeSafeZipEntryName(entry.name) ?: continue
                    if (entry.isDirectory) continue
                    val lower = norm.lowercase(Locale.ROOT)
                    if (lower in primary) {
                        val bytes = readBounded(zis, MAX_THUMB_BYTES, entry.compressedSize) ?: return null
                        totalRead += bytes.size
                        if (totalRead > MAX_TOTAL_DECOMPRESSED) return null
                        return bytes
                    }
                    if (fallbackMedia == null &&
                        (lower.startsWith("word/media/") || lower.startsWith("ppt/media/") || lower.startsWith("xl/media/")) &&
                        (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp"))
                    ) {
                        val bytes = readBounded(zis, MAX_THUMB_BYTES, entry.compressedSize)
                        if (bytes != null) {
                            totalRead += bytes.size
                            if (totalRead > MAX_TOTAL_DECOMPRESSED) return null
                            fallbackMedia = bytes
                        }
                    }
                }
            }
        }
        return fallbackMedia
    }

    private fun extractSingleZipEntry(openStream: () -> InputStream, targetLower: String): ByteArray? {
        openStream().use { raw ->
            ZipInputStream(raw).use { zis ->
                var entries = 0
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (++entries > MAX_ENTRIES) break
                    val norm = normalizeSafeZipEntryName(entry.name) ?: continue
                    if (norm.lowercase(Locale.ROOT) == targetLower) {
                        return readBounded(zis, MAX_THUMB_BYTES, entry.compressedSize)
                    }
                }
            }
        }
        return null
    }

    private fun extractEpubCover(openStream: () -> InputStream): ByteArray? {
        val containerBytes = extractXmlEntry(openStream, "meta-inf/container.xml") ?: return null
        val opfPath = parseContainerOpfPath(containerBytes) ?: return null
        val safeOpf = normalizeSafeZipEntryName(opfPath) ?: return null
        val opfBytes = extractXmlEntry(openStream, safeOpf.lowercase(Locale.ROOT)) ?: return null
        val coverHref = parseOpfCoverHref(opfBytes) ?: return null
        val opfDir = safeOpf.substringBeforeLast('/', "")
        val combined = if (opfDir.isEmpty()) coverHref else "$opfDir/$coverHref"
        val safeCover = normalizeSafeZipEntryName(combined) ?: return null
        return extractSingleZipEntry(openStream, safeCover.lowercase(Locale.ROOT))
    }

    private fun extractXmlEntry(openStream: () -> InputStream, targetLower: String): ByteArray? {
        openStream().use { raw ->
            ZipInputStream(raw).use { zis ->
                var entries = 0
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (++entries > MAX_ENTRIES) break
                    val norm = normalizeSafeZipEntryName(entry.name) ?: continue
                    if (norm.lowercase(Locale.ROOT) == targetLower) {
                        return readBounded(zis, MAX_XML_BYTES, entry.compressedSize)
                    }
                }
            }
        }
        return null
    }

    fun normalizeSafeZipEntryName(rawName: String): String? {
        if (rawName.isBlank() || rawName.contains('\u0000')) return null
        val clean = rawName.replace('\\', '/')
        if (clean.startsWith('/')) return null
        val segments = clean.split('/')
        for (seg in segments) {
            if (seg == "..") return null
        }
        return segments.filter { it.isNotEmpty() && it != "." }.joinToString("/")
    }

    private fun readBounded(zis: ZipInputStream, maxBytes: Int, compressedSize: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = zis.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) return null
            if (compressedSize > 0L && total.toLong() > compressedSize * MAX_RATIO) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun parseContainerOpfPath(xmlBytes: ByteArray): String? = runCatching {
        val parser = Xml.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.equals("rootfile", ignoreCase = true)) {
                val path = parser.getAttributeValue(null, "full-path")
                if (!path.isNullOrBlank()) return@runCatching path
            }
            event = parser.next()
        }
        null
    }.getOrNull()

    private fun parseOpfCoverHref(xmlBytes: ByteArray): String? = runCatching {
        val parser = Xml.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")
        var coverId: String? = null
        val idToHref = HashMap<String, String>()
        var epub3CoverHref: String? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name.lowercase(Locale.ROOT).substringAfter(':')) {
                    "meta" -> {
                        val name = parser.getAttributeValue(null, "name")
                        if (name.equals("cover", ignoreCase = true)) {
                            coverId = parser.getAttributeValue(null, "content")
                        }
                    }
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id")
                        val href = parser.getAttributeValue(null, "href")
                        val props = parser.getAttributeValue(null, "properties").orEmpty()
                        if (id != null && href != null) idToHref[id] = href
                        if (props.contains("cover-image", ignoreCase = true) && href != null) {
                            epub3CoverHref = href
                        }
                    }
                }
            }
            event = parser.next()
        }
        epub3CoverHref ?: coverId?.let { idToHref[it] }
    }.getOrNull()
}
