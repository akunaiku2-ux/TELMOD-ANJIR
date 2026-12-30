/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Komponen thumbnail disk aman 200 TB: cuma nampilin cache lokal cache/thumbs/<fileId>.jpg lewat Coil3 dengan downsampling presisi dan fallback ikon kategori tanpa pernah auto-download file arsip gede.
 */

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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val context = LocalContext.current
    val thumbFile by produceState<File?>(initialValue = null, key1 = fileId, key2 = thumbsDir, key3 = isFolder) {
        value = if (isFolder || thumbsDir == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                File(thumbsDir, "${fileId.replace("-", "")}.jpg").takeIf { it.exists() && it.length() > 0L }
            }
        }
    }
    Box(
        modifier = modifier.background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        if (thumbFile != null) {
            AsyncImage(
                model = remember(thumbFile, context, targetPx) {
                    ImageRequest.Builder(context)
                        .data(thumbFile)
                        .size(targetPx, targetPx)
                        .crossfade(true)
                        .build()
                },
                contentDescription = stringResource(R.string.cd_file),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = categoryIcon(isFolder, category),
                contentDescription = stringResource(if (isFolder) R.string.cd_folder else R.string.cd_file),
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
