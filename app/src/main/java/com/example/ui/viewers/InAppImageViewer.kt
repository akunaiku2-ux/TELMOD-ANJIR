/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * Viewer foto fullscreen (#000000): HorizontalPager lintas foto (aktif saat zoom 1x), pinch-to-zoom 1x..5x mulus tanpa restart gesture, double-tap zoom spring di titik ketuk, pan ter-clamp rapi, rotasi 90° animasi, bookmark, pin offline, simpan ke Galeri, share, hapus, dan menu ⋮.
 */

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.media.ExifInterface
import android.os.Build
import android.widget.ImageView
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.platform.MediaMimeHelper
import com.example.platform.ThumbnailPipeline
import com.example.ui.Formatters
import com.example.ui.components.ExtraFileProperty
import com.example.ui.components.FilePropertiesSheet
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vaultline.engine.DriveEngine
import vaultline.model.CacheCategory
import vaultline.model.FileItem
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageViewerLogic {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 5f
    const val DOUBLE_TAP_SCALE = 2.5f
    const val FULL_RES_DIRECT_LIMIT_PX = 4096

    fun clampScale(raw: Float): Float = raw.coerceIn(MIN_SCALE, MAX_SCALE)
    fun nextDoubleTapScale(current: Float): Float = if (current > 1.25f) MIN_SCALE else DOUBLE_TAP_SCALE
    fun rotateNext90(currentDeg: Int): Int = (currentDeg + 90) % 360

    /**
     * Returns max decode dimension (0 means CoilSize.ORIGINAL full resolution).
     */
    fun selectDecodeDimension(width: Int, height: Int, isActive: Boolean): Int {
        if (!isActive) return 2048
        val maxSide = max(width, height)
        return when {
            maxSide <= 0 -> FULL_RES_DIRECT_LIMIT_PX
            maxSide <= FULL_RES_DIRECT_LIMIT_PX -> 0
            else -> FULL_RES_DIRECT_LIMIT_PX
        }
    }

    fun needsRegionTileUpgrade(width: Int, height: Int, scale: Float): Boolean =
        max(width, height) > FULL_RES_DIRECT_LIMIT_PX && scale > 1.6f

    fun computeSampleSize(regionWidth: Int, regionHeight: Int, targetMaxPx: Int = 2400): Int {
        val largest = max(regionWidth, regionHeight).coerceAtLeast(1)
        var sample = 1
        while (largest / (sample * 2) >= targetMaxPx) {
            sample *= 2
        }
        return sample
    }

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
    var showPropertiesSheet by remember { mutableStateOf(false) }
    var currentScale by remember { mutableFloatStateOf(1f) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var currentLoadedFile by remember { mutableStateOf<File?>(null) }
    var currentDims by remember { mutableStateOf(0 to 0) }
    var isLoadingCurrent by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }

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

    val backScope = rememberCoroutineScope()
    val backProgress = remember { Animatable(0f) }
    val reducedMotion = rememberReducedMotion()

    PredictiveBackHandler(enabled = true) { events ->
        try {
            events.collect { event -> backProgress.snapTo(event.progress) }
            onBack()
        } catch (e: CancellationException) {
            backScope.launch {
                if (reducedMotion) {
                    backProgress.snapTo(0f)
                } else {
                    backProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = VaultlineMotion.snappySpring(),
                        initialVelocity = backProgress.velocity,
                    )
                }
            }
            throw e
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = backProgress.value.coerceIn(0f, 1f)
                if (p > 0f && !reducedMotion) {
                    scaleX = 1f - 0.06f * p
                    scaleY = 1f - 0.06f * p
                    alpha = 1f - 0.25f * p
                }
            }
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
                retryNonce = if (pageIdx == pagerState.currentPage) retryNonce else 0,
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
            Column(
                modifier = Modifier.align(Alignment.Center).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = loadError.orEmpty(),
                    color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        onClick = {
                            loadError = null
                            isLoadingCurrent = true
                            retryNonce++
                        },
                        modifier = Modifier.testTag("image_retry_button"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_retry), color = Color.White)
                    }
                    Button(
                        onClick = { onOpenExternal(activeItem, currentLoadedFile) },
                        modifier = Modifier.testTag("image_error_external_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.player_open_with_other))
                    }
                }
            }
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
                            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                showPropertiesSheet = true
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
                IconButton(onClick = { showPropertiesSheet = true }, modifier = Modifier.testTag("image_info_button")) {
                    Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.action_info), tint = Color.White)
                }
                IconButton(onClick = { onTrash(activeItem) }, modifier = Modifier.testTag("image_trash_button")) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.action_trash), tint = Color.White)
                }
            }
        }
    }

    if (showPropertiesSheet) {
        val extras = buildList {
            if (currentDims.first > 0 && currentDims.second > 0) {
                add(ExtraFileProperty(stringResource(R.string.properties_dimensions), "${currentDims.first}×${currentDims.second} px"))
            }
        }
        FilePropertiesSheet(
            file = activeItem,
            engine = engine,
            extraProperties = extras,
            onToggleBookmark = onToggleBookmark,
            onToggleOfflinePin = onToggleOfflinePin,
            onDismiss = { showPropertiesSheet = false },
        )
    }
}

@Composable
private fun ImagePage(
    item: FileItem,
    engine: DriveEngine,
    isActive: Boolean,
    rotationDeg: Float,
    retryNonce: Int,
    onTap: () -> Unit,
    onScaleChange: (Float) -> Unit,
    onLoaded: (File?, Pair<Int, Int>, Boolean, String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fallbackErrorText = stringResource(R.string.image_load_failed)
    val scaleAnim = remember(item.id) { Animatable(1f) }
    val offsetXAnim = remember(item.id) { Animatable(0f) }
    val offsetYAnim = remember(item.id) { Animatable(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var thumbFile by remember(item.id) { mutableStateOf(ThumbnailPipeline.getCachedThumbFile(engine, item.id)) }
    var fullFile by remember(item.id) { mutableStateOf<File?>(null) }
    var fullDims by remember(item.id) { mutableStateOf(0 to 0) }
    var exifNormal by remember(item.id) { mutableStateOf(true) }
    var settledZoom by remember(item.id) { mutableFloatStateOf(1f) }
    var isGesturing by remember(item.id) { mutableStateOf(false) }
    var regionBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var nativeBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var nativeAnimatedDrawable by remember(item.id) { mutableStateOf<Drawable?>(null) }

    LaunchedEffect(isActive) {
        if (!isActive && scaleAnim.value != 1f) {
            scaleAnim.snapTo(1f)
            offsetXAnim.snapTo(0f)
            offsetYAnim.snapTo(0f)
            settledZoom = 1f
            val prev = regionBitmap
            regionBitmap = null
            if (prev != null) {
                scope.launch {
                    delay(350L)
                    runCatching { if (!prev.isRecycled) prev.recycle() }
                }
            }
        }
    }

    LaunchedEffect(item.id, isActive, retryNonce) {
        if (!isActive) return@LaunchedEffect
        val existing = fullFile
        if (existing != null && existing.exists() && retryNonce == 0) {
            onLoaded(existing, fullDims, false, null)
            return@LaunchedEffect
        }
        onLoaded(fullFile, fullDims, fullFile == null, null)
        runCatching {
            val file = engine.downloadFileToCache(item.id, CacheCategory.MEDIA, item.name)
            val dims = withContext(Dispatchers.IO) { ThumbnailPipeline.decodeImageDimensions(file) }
            val isNormalOrientation = withContext(Dispatchers.IO) {
                runCatching {
                    val o = ExifInterface(file.absolutePath).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                    o == ExifInterface.ORIENTATION_NORMAL || o == ExifInterface.ORIENTATION_UNDEFINED
                }.getOrDefault(true)
            }
            if (thumbFile == null) {
                ThumbnailPipeline.generateFromLocalFile(file, item.name, item.mimeType)?.let { gen ->
                    thumbFile = ThumbnailPipeline.saveThumbBytes(engine, item.id, gen.jpegBytes)
                }
            }
            exifNormal = isNormalOrientation
            fullFile = file
            fullDims = dims
            onLoaded(file, dims, false, null)
        }.onFailure { err ->
            onLoaded(null, 0 to 0, false, err.message ?: fallbackErrorText)
        }
    }

    // Native zero-dependency image decode (ImageDecoder API 28+ with AnimatedImageDrawable + BitmapFactory fallback)
    val modelFile = fullFile ?: thumbFile
    val decodeDim = remember(fullDims, isActive) {
        ImageViewerLogic.selectDecodeDimension(fullDims.first, fullDims.second, isActive)
    }
    LaunchedEffect(modelFile, decodeDim, isActive) {
        val file = modelFile ?: return@LaunchedEffect
        val wantAnimated = isActive && fullFile == file && MediaMimeHelper.isAnimatedImage(item.name, item.mimeType)
        val result = withContext(Dispatchers.IO) {
            if (wantAnimated && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val drawable = runCatching {
                    ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }.getOrNull()
                if (drawable is AnimatedImageDrawable) {
                    return@withContext null to drawable
                }
            }
            val maxDim = if (decodeDim <= 0) 4096 else decodeDim
            val bmp = ThumbnailPipeline.decodeSampledBitmap(file, maxDim)
            bmp to null
        }
        val (bmp, anim) = result
        if (anim != null) {
            nativeAnimatedDrawable = anim
            nativeBitmap = null
        } else if (bmp != null) {
            nativeAnimatedDrawable = null
            nativeBitmap = bmp
        }
    }

    // For gigantic >4096 px images with normal EXIF orientation, decode a crisp 1:1 viewport region when zoomed past 1.6x.
    LaunchedEffect(isActive, fullFile, fullDims, exifNormal, settledZoom, rotationDeg, isGesturing) {
        val file = fullFile ?: return@LaunchedEffect
        val imgW = fullDims.first
        val imgH = fullDims.second
        val shouldTile = isActive &&
            exifNormal &&
            nativeAnimatedDrawable == null &&
            !isGesturing &&
            (rotationDeg.roundToInt() % 180 == 0) &&
            ImageViewerLogic.needsRegionTileUpgrade(imgW, imgH, settledZoom) &&
            containerSize.width > 0 && containerSize.height > 0
        if (!shouldTile) {
            val old = regionBitmap
            if (old != null) {
                regionBitmap = null
                scope.launch {
                    delay(350L)
                    runCatching { if (!old.isRecycled) old.recycle() }
                }
            }
            return@LaunchedEffect
        }
        delay(220L)
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val cw = containerSize.width.toFloat()
                val ch = containerSize.height.toFloat()
                val fitScale = min(cw / imgW.toFloat(), ch / imgH.toFloat())
                val drawnW = imgW * fitScale
                val drawnH = imgH * fitScale
                val viewWInImg = (cw / (fitScale * settledZoom)).coerceIn(1f, imgW.toFloat())
                val viewHInImg = (ch / (fitScale * settledZoom)).coerceIn(1f, imgH.toFloat())
                val centerShiftX = -offsetXAnim.value / (fitScale * settledZoom)
                val centerShiftY = -offsetYAnim.value / (fitScale * settledZoom)
                val left = ((imgW / 2f) + centerShiftX - (viewWInImg / 2f)).roundToInt().coerceIn(0, imgW - 1)
                val top = ((imgH / 2f) + centerShiftY - (viewHInImg / 2f)).roundToInt().coerceIn(0, imgH - 1)
                val right = (left + viewWInImg.roundToInt()).coerceIn(left + 1, imgW)
                val bottom = (top + viewHInImg.roundToInt()).coerceIn(top + 1, imgH)
                if (drawnW <= 0f || drawnH <= 0f) return@runCatching null
                val decoder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    BitmapRegionDecoder.newInstance(file.absolutePath)
                } else {
                    @Suppress("DEPRECATION")
                    BitmapRegionDecoder.newInstance(file.absolutePath, false)
                }
                try {
                    val sample = ImageViewerLogic.computeSampleSize(right - left, bottom - top, 2400)
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    decoder.decodeRegion(Rect(left, top, right, bottom), opts)
                } finally {
                    runCatching { decoder.recycle() }
                }
            }.getOrNull()
        }
        if (decoded != null) {
            val prev = regionBitmap
            regionBitmap = decoded
            if (prev != null && prev !== decoded) {
                scope.launch {
                    delay(350L)
                    runCatching { if (!prev.isRecycled) prev.recycle() }
                }
            }
        }
    }

    DisposableEffect(item.id) {
        onDispose {
            val prevAnim = nativeAnimatedDrawable
            nativeAnimatedDrawable = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { (prevAnim as? AnimatedImageDrawable)?.stop() }
            }
            val prevBmp = nativeBitmap
            nativeBitmap = null
            val prev = regionBitmap
            regionBitmap = null
            if (prev != null || prevBmp != null) {
                kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                    delay(350L)
                    if (prev != null) runCatching { if (!prev.isRecycled) prev.recycle() }
                    if (prevBmp != null) runCatching { if (!prevBmp.isRecycled) prevBmp.recycle() }
                }
            }
        }
    }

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
                        settledZoom = targetScale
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
                                if (!isGesturing) isGesturing = true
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

                    isGesturing = false
                    settledZoom = ImageViewerLogic.clampScale(scaleAnim.value)
                    if (scaleAnim.value < ImageViewerLogic.MIN_SCALE) {
                        val spec = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                        onScaleChange(ImageViewerLogic.MIN_SCALE)
                        settledZoom = ImageViewerLogic.MIN_SCALE
                        scope.launch { scaleAnim.animateTo(ImageViewerLogic.MIN_SCALE, spec) }
                        scope.launch { offsetXAnim.animateTo(0f, spec) }
                        scope.launch { offsetYAnim.animateTo(0f, spec) }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (nativeAnimatedDrawable != null || nativeBitmap != null) {
            val isSideways = (rotationDeg.roundToInt() % 180) != 0
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val baseModifier = if (isSideways) {
                    Modifier.requiredSize(width = maxHeight, height = maxWidth)
                } else {
                    Modifier.fillMaxSize()
                }
                val transformModifier = baseModifier.graphicsLayer {
                    val s = scaleAnim.value
                    scaleX = s
                    scaleY = s
                    translationX = offsetXAnim.value
                    translationY = offsetYAnim.value
                    rotationZ = rotationDeg
                }
                val animDrawable = nativeAnimatedDrawable
                val staticBmp = nativeBitmap?.takeIf { !it.isRecycled }
                if (animDrawable != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    AndroidView(
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                adjustViewBounds = true
                                setImageDrawable(animDrawable)
                                (animDrawable as? AnimatedImageDrawable)?.start()
                            }
                        },
                        update = { iv ->
                            if (iv.drawable !== animDrawable) {
                                iv.setImageDrawable(animDrawable)
                                (animDrawable as? AnimatedImageDrawable)?.start()
                            }
                        },
                        modifier = transformModifier,
                    )
                } else if (staticBmp != null) {
                    Image(
                        bitmap = staticBmp.asImageBitmap(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = transformModifier,
                    )
                }
            }
            val tile = regionBitmap
            if (tile != null && !tile.isRecycled && !isSideways && !isGesturing && settledZoom > 1.6f) {
                Image(
                    bitmap = tile.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
