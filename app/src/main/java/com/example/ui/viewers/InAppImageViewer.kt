/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * Viewer foto fullscreen (#000000): HorizontalPager lintas foto (aktif saat zoom 1x), pinch-to-zoom 1x..5x mulus tanpa restart gesture, double-tap zoom spring di titik ketuk, pan ter-clamp rapi, rotasi 90° animasi, bookmark, pin offline, simpan ke Galeri, share, hapus aman read_only, dan menu ⋮.
 */

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.R
import com.example.platform.ThumbnailPipeline
import com.example.ui.Formatters
import com.example.ui.theme.MonoNumericStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vaultline.engine.DriveEngine
import vaultline.model.CacheCategory
import vaultline.model.FileItem
import java.io.File
import kotlin.math.abs

object ImageViewerLogic {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 5f
    const val DOUBLE_TAP_SCALE = 2.5f

    fun clampScale(raw: Float): Float = raw.coerceIn(MIN_SCALE, MAX_SCALE)
    fun nextDoubleTapScale(current: Float): Float = if (current > 1.25f) MIN_SCALE else DOUBLE_TAP_SCALE
    fun rotateNext90(currentDeg: Int): Int = (currentDeg + 90) % 360

    fun clampOffset(offset: Offset, scale: Float, size: IntSize): Offset {
        if (scale <= 1.01f || size.width <= 0 || size.height <= 0) return Offset.Zero
        val maxX = (size.width * (scale - 1f)) / 2f
        val maxY = (size.height * (scale - 1f)) / 2f
        return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
    }
}

@Composable
fun InAppImageViewer(
    images: List<FileItem>,
    initialIndex: Int,
    engine: DriveEngine,
    readOnlyMode: Boolean,
    onBack: () -> Unit,
    onToggleBookmark: (FileItem) -> Unit,
    onToggleOfflinePin: (FileItem) -> Unit,
    onSaveToGallery: (FileItem, File) -> Unit,
    onShare: (FileItem, File) -> Unit,
    onOpenExternal: (FileItem, File?) -> Unit,
    onShowDetails: (FileItem) -> Unit,
    onTrash: (FileItem) -> Unit,
    onSetAsCover: (FileItem, File) -> Unit,
) {
    val safeImages = remember(images) { images.ifEmpty { emptyList() } }
    if (safeImages.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, safeImages.lastIndex),
        pageCount = { safeImages.size },
    )
    var chromeVisible by remember { mutableStateOf(true) }
    var menuExpanded by remember { mutableStateOf(false) }
    var currentScale by remember { mutableFloatStateOf(1f) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var currentLoadedFile by remember { mutableStateOf<File?>(null) }
    var currentDims by remember { mutableStateOf(0 to 0) }
    var isLoadingCurrent by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    val activeItem = safeImages[pagerState.currentPage.coerceIn(0, safeImages.lastIndex)]

    LaunchedEffect(pagerState.currentPage) {
        currentScale = 1f
        rotationDeg = 0
        currentLoadedFile = null
        loadError = null
        currentDims = 0 to 0
    }

    val animatedRotation by animateFloatAsState(
        targetValue = rotationDeg.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "img_rot",
    )

    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("in_app_image_viewer"),
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = currentScale <= 1.03f,
            modifier = Modifier.fillMaxSize(),
        ) { pageIdx ->
            val item = safeImages[pageIdx]
            ImagePage(
                item = item,
                engine = engine,
                isActive = pageIdx == pagerState.currentPage,
                rotationDeg = if (pageIdx == pagerState.currentPage) animatedRotation else 0f,
                onTap = { chromeVisible = !chromeVisible },
                onScaleChange = { if (pageIdx == pagerState.currentPage) currentScale = it },
                onLoaded = { file, dims, loading, err ->
                    if (pageIdx == pagerState.currentPage) {
                        currentLoadedFile = file
                        currentDims = dims
                        isLoadingCurrent = loading
                        loadError = err
                    }
                },
            )
        }

        if (isLoadingCurrent && currentLoadedFile == null) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(40.dp).align(Alignment.Center),
            )
        }

        if (loadError != null && currentLoadedFile == null) {
            Text(
                text = loadError.orEmpty(),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("image_viewer_back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = activeItem.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val dimLabel = if (currentDims.first > 0 && currentDims.second > 0) {
                        "${currentDims.first}×${currentDims.second} px · "
                    } else ""
                    Text(
                        text = "$dimLabel${Formatters.formatBytes(activeItem.sizeBytes)}",
                        style = MonoNumericStyle,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.testTag("image_viewer_more")) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.cd_more_options), tint = Color.White)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_info)) },
                            onClick = {
                                menuExpanded = false
                                onShowDetails(activeItem)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.image_set_cover)) },
                            onClick = {
                                menuExpanded = false
                                currentLoadedFile?.let { onSetAsCover(activeItem, it) }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_open_with_other)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenExternal(activeItem, currentLoadedFile)
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { rotationDeg = ImageViewerLogic.rotateNext90(rotationDeg) }, modifier = Modifier.testTag("image_rotate_button")) {
                    Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = stringResource(R.string.action_rotate), tint = Color.White)
                }
                IconButton(onClick = { onToggleBookmark(activeItem) }, modifier = Modifier.testTag("image_bookmark_button")) {
                    Icon(
                        if (activeItem.bookmarked) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = stringResource(R.string.action_bookmark),
                        tint = if (activeItem.bookmarked) MaterialTheme.colorScheme.primary else Color.White,
                    )
                }
                IconButton(onClick = { onToggleOfflinePin(activeItem) }, modifier = Modifier.testTag("image_pin_button")) {
                    Icon(
                        if (activeItem.offline) Icons.Outlined.OfflinePin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(R.string.action_pin_offline),
                        tint = if (activeItem.offline) MaterialTheme.colorScheme.primary else Color.White,
                    )
                }
                IconButton(
                    onClick = { currentLoadedFile?.let { onSaveToGallery(activeItem, it) } },
                    enabled = currentLoadedFile != null,
                    modifier = Modifier.testTag("image_save_button"),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = stringResource(R.string.image_save_gallery), tint = Color.White)
                }
                IconButton(
                    onClick = { currentLoadedFile?.let { onShare(activeItem, it) } },
                    enabled = currentLoadedFile != null,
                    modifier = Modifier.testTag("image_share_button"),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.action_share), tint = Color.White)
                }
                IconButton(onClick = { onShowDetails(activeItem) }, modifier = Modifier.testTag("image_info_button")) {
                    Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.action_info), tint = Color.White)
                }
                if (!readOnlyMode) {
                    IconButton(onClick = { onTrash(activeItem) }, modifier = Modifier.testTag("image_trash_button")) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.action_trash), tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImagePage(
    item: FileItem,
    engine: DriveEngine,
    isActive: Boolean,
    rotationDeg: Float,
    onTap: () -> Unit,
    onScaleChange: (Float) -> Unit,
    onLoaded: (File?, Pair<Int, Int>, Boolean, String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scaleAnim = remember(item.id) { Animatable(1f) }
    val offsetXAnim = remember(item.id) { Animatable(0f) }
    val offsetYAnim = remember(item.id) { Animatable(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var thumbFile by remember(item.id) { mutableStateOf(ThumbnailPipeline.getCachedThumbFile(engine, item.id)) }
    var fullFile by remember(item.id) { mutableStateOf<File?>(null) }

    LaunchedEffect(isActive) {
        if (!isActive && scaleAnim.value != 1f) {
            scaleAnim.snapTo(1f)
            offsetXAnim.snapTo(0f)
            offsetYAnim.snapTo(0f)
        }
    }

    LaunchedEffect(item.id, isActive) {
        if (!isActive) return@LaunchedEffect
        onLoaded(fullFile, 0 to 0, fullFile == null, null)
        runCatching {
            val file = engine.downloadFileToCache(item.id, CacheCategory.MEDIA, item.name)
            val dims = withContext(Dispatchers.IO) { ThumbnailPipeline.decodeImageDimensions(file) }
            if (thumbFile == null) {
                ThumbnailPipeline.generateFromLocalFile(file, item.name, item.mimeType)?.let { gen ->
                    thumbFile = ThumbnailPipeline.saveThumbBytes(engine, item.id, gen.jpegBytes)
                }
            }
            fullFile = file
            onLoaded(file, dims, false, null)
        }.onFailure { err ->
            onLoaded(null, 0 to 0, false, err.message ?: "Failed to load image")
        }
    }

    val modelFile = fullFile ?: thumbFile
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tapOffset ->
                        val curScale = scaleAnim.value
                        val targetScale = ImageViewerLogic.nextDoubleTapScale(curScale)
                        val targetOffset = if (targetScale > 1.05f && containerSize.width > 0 && containerSize.height > 0) {
                            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                            val focalDelta = (center - tapOffset) * (targetScale - 1f)
                            ImageViewerLogic.clampOffset(focalDelta, targetScale, containerSize)
                        } else {
                            Offset.Zero
                        }
                        onScaleChange(targetScale)
                        val spec = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                        scope.launch { scaleAnim.animateTo(targetScale, spec) }
                        scope.launch { offsetXAnim.animateTo(targetOffset.x, spec) }
                        scope.launch { offsetYAnim.animateTo(targetOffset.y, spec) }
                    },
                )
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val curScale = scaleAnim.value

                        if (pointerCount >= 2 || curScale > 1.02f) {
                            val shouldZoom = abs(zoomChange - 1f) > 0.002f
                            val shouldPan = panChange != Offset.Zero
                            if (shouldZoom || shouldPan) {
                                val nextScale = (curScale * zoomChange).coerceIn(0.85f, ImageViewerLogic.MAX_SCALE)
                                val clampedScale = ImageViewerLogic.clampScale(nextScale)
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                                val currentOffset = Offset(offsetXAnim.value, offsetYAnim.value)
                                val zoomRatio = if (curScale > 0f) nextScale / curScale else 1f
                                val rawOffset = if (pointerCount >= 2 && centroid != Offset.Unspecified) {
                                    (currentOffset + (center - centroid) * (zoomRatio - 1f)) + panChange
                                } else {
                                    currentOffset + panChange
                                }
                                val finalOffset = ImageViewerLogic.clampOffset(rawOffset, clampedScale, containerSize)
                                scope.launch {
                                    scaleAnim.snapTo(nextScale)
                                    offsetXAnim.snapTo(finalOffset.x)
                                    offsetYAnim.snapTo(finalOffset.y)
                                }
                                onScaleChange(clampedScale)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (scaleAnim.value < ImageViewerLogic.MIN_SCALE) {
                        val spec = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                        onScaleChange(ImageViewerLogic.MIN_SCALE)
                        scope.launch { scaleAnim.animateTo(ImageViewerLogic.MIN_SCALE, spec) }
                        scope.launch { offsetXAnim.animateTo(0f, spec) }
                        scope.launch { offsetYAnim.animateTo(0f, spec) }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (modelFile != null) {
            AsyncImage(
                model = remember(modelFile, context) {
                    ImageRequest.Builder(context)
                        .data(modelFile)
                        .size(2048, 2048)
                        .crossfade(true)
                        .build()
                },
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = scaleAnim.value
                        scaleX = s
                        scaleY = s
                        translationX = offsetXAnim.value
                        translationY = offsetYAnim.value
                        rotationZ = rotationDeg
                    },
            )
        }
    }
}
