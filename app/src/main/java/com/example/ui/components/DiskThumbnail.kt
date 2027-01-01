/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Komponen thumbnail disk native 100% bebas Coil3: langsung narik bitmap dari LRU memory cache & disk ThumbnailPipeline, auto-fetch thumbnail Telegram pas belum ada di cache, dan langsung crossfade pas thumbnail baru kelar disimpan dari viewer atau player.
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.flow.filter
import vaultline.engine.DriveEngine
import vaultline.model.AuthStep
import vaultline.model.FileCategory
import java.io.File

val LocalDriveEngine = compositionLocalOf<DriveEngine?> { null }

@Composable
fun DiskThumbnail(
    fileId: String,
    thumbsDir: File?,
    category: FileCategory,
    tint: Color,
    isFolder: Boolean = false,
    iconSize: Dp = 24.dp,
    targetPx: Int = 256,
    autoFetch: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val engine = LocalDriveEngine.current
    var thumbRev by remember(fileId) { mutableIntStateOf(0) }

    LaunchedEffect(fileId, isFolder) {
        if (!isFolder) {
            ThumbnailPipeline.thumbUpdated
                .filter { ThumbnailPipeline.isSameThumbId(it, fileId) }
                .collect { thumbRev++ }
        }
    }

    val cachedNow = remember(fileId, targetPx, isFolder, thumbsDir, thumbRev) {
        if (isFolder || thumbsDir == null) null else ThumbnailPipeline.peekMemoryThumb(fileId, targetPx)
    }
    val bitmap by produceState<Bitmap?>(
        initialValue = cachedNow,
        key1 = fileId,
        key2 = thumbsDir,
        key3 = Triple(isFolder, targetPx, thumbRev),
    ) {
        value = if (isFolder || thumbsDir == null) {
            null
        } else {
            cachedNow ?: ThumbnailPipeline.loadCachedThumbBitmap(
                thumbsDir = thumbsDir,
                fileId = fileId,
                targetPx = targetPx,
                ignoreMissCache = thumbRev > 0,
            )
        }
    }

    // Auth step adalah KEY effect: tile yang pertama terkomposisi sebelum sesi siap
    // (startup / ganti akun) kini fetch ulang begitu sesi AUTHENTICATED, bukan menunggu
    // rekomposisi kebetulan. Fetch jalan di scope pipeline — dispose tile tidak membatalkan.
    val authStep by produceState<AuthStep?>(
        initialValue = null,
        key1 = engine,
    ) {
        engine?.authState?.collect { auth -> value = auth.step }
    }
    LaunchedEffect(fileId, isFolder, thumbsDir, autoFetch, engine, category, bitmap == null, authStep, thumbRev) {
        val shouldFetch = autoFetch &&
            !isFolder &&
            bitmap == null &&
            engine != null &&
            thumbsDir != null &&
            authStep == AuthStep.AUTHENTICATED &&
            (category == FileCategory.IMAGE || category == FileCategory.VIDEO || category == FileCategory.AUDIO || category == FileCategory.DOCUMENT)
        if (shouldFetch) {
            ThumbnailPipeline.enqueueAutoThumb(engine, fileId, category)
        }
    }
    val fetchFailed = remember(fileId, thumbRev, authStep) {
        !isFolder && thumbsDir != null && ThumbnailPipeline.isRemoteMissed(fileId)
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
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    // State jujur: ikon redup berarti thumbnail memang gagal diambil
                    // (bukan sedang loading) — beda dengan ikon penuh saat loading/belum fetch.
                    Icon(
                        imageVector = categoryIcon(isFolder, category),
                        contentDescription = stringResource(if (isFolder) R.string.cd_folder else R.string.cd_file),
                        tint = if (fetchFailed) tint.copy(alpha = 0.35f) else tint,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}
