/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Helper zero-permission buat nyimpen gambar/video ke Galeri (Pictures/Movies) dan dokumen/PDF/teks ke Downloads lewat MediaStore API 29+ (fallback aman API 26–28), plus Intent share via FileProvider.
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
    suspend fun saveToGalleryOrDownloads(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanMime = mimeType.ifBlank { MediaMimeHelper.resolveMime(displayName) }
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
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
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
                val dest = File(dir, displayName)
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
        val temp = File(context.cacheDir, "tmp_save_${System.currentTimeMillis()}_${displayName.replace('/', '_')}")
        try {
            temp.writeText(content, Charsets.UTF_8)
            saveToGalleryOrDownloads(context, temp, displayName, mimeType)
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
