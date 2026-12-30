/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Komponen thumbnail disk native 100% bebas Coil3: langsung narik bitmap dari LRU memory cache & disk ThumbnailPipeline dengan miss-cache anti-jank, pemangkasan memori aman, dan fallback ikon kategori kalau file belum ada atau rusak.
 */

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.platform.ThumbnailPipeline
import vaultline.model.FileCategory
import java.io.File

@Composable
fun DiskThumbnail(
    fileId: String,
    thumbsDir: File?,
    category: FileCategory,
    tint: Color,
    isFolder: Boolean = false,
    iconSize: Dp = 24.dp,
    targetPx: Int = 256,
    modifier: Modifier = Modifier,
) {
    val cachedNow = remember(fileId, targetPx, isFolder, thumbsDir) {
        if (isFolder || thumbsDir == null) null else ThumbnailPipeline.peekMemoryThumb(fileId, targetPx)
    }
    val bitmap by produceState<Bitmap?>(
        initialValue = cachedNow,
        key1 = fileId,
        key2 = thumbsDir,
        key3 = isFolder to targetPx,
    ) {
        value = if (isFolder || thumbsDir == null) {
            null
        } else {
            cachedNow ?: ThumbnailPipeline.loadCachedThumbBitmap(thumbsDir, fileId, targetPx)
        }
    }
    val validBitmap = bitmap?.takeIf { !it.isRecycled }
    Box(
        modifier = modifier.background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = validBitmap,
            animationSpec = tween(durationMillis = 160),
            label = "disk_thumb_crossfade",
        ) { bmp ->
            if (bmp != null && !bmp.isRecycled) {
                val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = stringResource(R.string.cd_file),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = categoryIcon(isFolder, category),
                        contentDescription = stringResource(if (isFolder) R.string.cd_folder else R.string.cd_file),
                        tint = tint,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}
