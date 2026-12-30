/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Helper zero-permission buat nyimpen gambar/video ke Galeri (Pictures/Movies) dan dokumen/PDF/teks ke Downloads lewat MediaStore API 29+ (fallback aman API 26–28) lengkap sanitasi nama file anti path traversal, plus Intent share via FileProvider.
 */

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MediaStoreSaver {
    internal fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace('\\', '_')
            .replace('/', '_')
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), "")
            .replace(Regex("\\.{2,}"), ".")
            .replace(Regex("[:*?\"<>|]"), "_")
            .replace(Regex("_{2,}"), "_")
            .trim()
            .trim('.', ' ', '_')
            .takeIf { s -> s.any { it.isLetterOrDigit() } }
            ?: "vaultline_file"
        if (cleaned.length <= 120) return cleaned
        val dot = cleaned.lastIndexOf('.')
        return if (dot in 1 until cleaned.length - 1 && cleaned.length - dot <= 12) {
            val ext = cleaned.substring(dot)
            cleaned.substring(0, 120 - ext.length).trimEnd('.', ' ', '_') + ext
        } else {
            cleaned.take(120).trimEnd('.', ' ', '_')
        }.ifBlank { "vaultline_file" }
    }

    suspend fun saveToGalleryOrDownloads(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = sanitizeFileName(displayName)
            val cleanMime = mimeType.ifBlank { MediaMimeHelper.resolveMime(safeName) }
            val resolver = context.contentResolver
            val isImage = cleanMime.startsWith("image/")
            val isVideo = cleanMime.startsWith("video/")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val (collection, relativePath) = when {
                    isImage -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                        "${Environment.DIRECTORY_PICTURES}/Vaultline"
                    isVideo -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                        "${Environment.DIRECTORY_MOVIES}/Vaultline"
                    else -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                        "${Environment.DIRECTORY_DOWNLOADS}/Vaultline"
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, cleanMime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values)
                    ?: error("Failed to allocate MediaStore entry")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    } ?: error("Failed to open MediaStore output stream")
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uri
                } catch (t: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw t
                }
            } else {
                val dir = when {
                    isImage -> context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                    isVideo -> context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    else -> context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                } ?: context.filesDir
                dir.mkdirs()
                val dest = File(dir, safeName)
                sourceFile.copyTo(dest, overwrite = true)
                Uri.fromFile(dest)
            }
        }
    }

    suspend fun saveTextToDownloads(
        context: Context,
        displayName: String,
        content: String,
        mimeType: String = "text/plain",
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(displayName)
        val temp = File(context.cacheDir, "tmp_save_${System.currentTimeMillis()}_$safeName")
        try {
            temp.writeText(content, Charsets.UTF_8)
            saveToGalleryOrDownloads(context, temp, safeName, mimeType)
        } finally {
            runCatching { temp.delete() }
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun openExternalFile(context: Context, file: File, mimeType: String, chooserTitle: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun openExternalStreamUrl(context: Context, url: String, mimeType: String, chooserTitle: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(url), mimeType.ifBlank { "video/*" })
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
