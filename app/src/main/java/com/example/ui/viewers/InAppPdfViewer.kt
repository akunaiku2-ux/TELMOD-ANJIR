/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * Pembaca PDF internal anti-crash & anti-OOM: PdfRenderLock Mutex tunggal, mode vertikal/pager, zoom pinch & double-tap mulus di level container (tanpa restart gesture atau halaman saling tindih), re-render tajam setelah zoom berhenti, fullscreen, rotasi 90°, simpan Downloads, share, dan opsi eksternal.
 */

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.DialogProperties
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.platform.PdfRenderLock
import com.example.platform.ThumbnailPipeline
import com.example.ui.Formatters
import com.example.ui.components.ExtraFileProperty
import com.example.ui.components.FilePropertiesSheet
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.PdfViewerCanvas
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vaultline.db.FileViewerMeta
import vaultline.engine.DriveEngine
import vaultline.model.CacheCategory
import vaultline.model.FileItem
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

object PdfViewerLogic {
    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 4f
    const val DOUBLE_TAP_ZOOM = 2.4f
    const val MAX_CACHED_BITMAPS = 6
    const val MAX_CACHE_BYTES: Long = 48L * 1024L * 1024L

    fun clampPageIndex(rawPage: Int, pageCount: Int): Int {
        if (pageCount <= 0) return 0
        return rawPage.coerceIn(0, pageCount - 1)
    }

    fun clampZoom(raw: Float): Float = raw.coerceIn(MIN_ZOOM, MAX_ZOOM)

    fun clampOffset(offset: Offset, scale: Float, size: IntSize): Offset {
        if (scale <= 1.02f || size.width <= 0 || size.height <= 0) return Offset.Zero
        val maxX = (size.width * (scale - 1f)) / 2f
        val maxY = (size.height * (scale - 1f)) / 2f
        return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
    }

    fun pagesToEvict(cachedPages: Collection<Int>, currentPage: Int, maxKeep: Int = MAX_CACHED_BITMAPS): List<Int> {
        if (cachedPages.size <= maxKeep) return emptyList()
        return cachedPages.sortedByDescending { abs(it - currentPage) }
            .take(cachedPages.size - maxKeep)
    }

    fun pagesToEvictByBytes(
        pageSizes: Map<Int, Long>,
        currentPage: Int,
        maxBytes: Long = MAX_CACHE_BYTES,
    ): List<Int> {
        var total = pageSizes.values.sum()
        if (total <= maxBytes) return emptyList()
        val evict = ArrayList<Int>()
        for (page in pageSizes.keys.sortedByDescending { abs(it - currentPage) }) {
            if (total <= maxBytes || page == currentPage) break
            evict.add(page)
            total -= (pageSizes[page] ?: 0L)
        }
        return evict
    }
}

class PdfDocumentController(private val file: File) {
    private var pfd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    var pageCount: Int = 0
        private set

    suspend fun open(): Result<Int> = withContext(Dispatchers.IO) {
        PdfRenderLock.withPdfLock {
            var openedPfd: ParcelFileDescriptor? = null
            runCatching {
                openedPfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val openedRenderer = PdfRenderer(openedPfd!!)
                pfd = openedPfd
                renderer = openedRenderer
                pageCount = openedRenderer.pageCount
                pageCount
            }.onFailure {
                runCatching { openedPfd?.close() }
            }
        }
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        PdfRenderLock.withPdfLock {
            val r = renderer ?: return@withPdfLock null
            if (pageIndex !in 0 until r.pageCount) return@withPdfLock null
            val page = r.openPage(pageIndex)
            try {
                val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                val w = (page.width * scale).roundToInt().coerceIn(240, 2400)
                val h = (page.height * scale).roundToInt().coerceIn(240, 3600)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(AndroidColor.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            } finally {
                page.close()
            }
        }
    }

    suspend fun close() = withContext(Dispatchers.IO) {
        PdfRenderLock.withPdfLock {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            renderer = null
            pfd = null
            pageCount = 0
        }
    }
}

@Composable
fun InAppPdfViewer(
    file: FileItem,
    engine: DriveEngine,
    onBack: () -> Unit,
    onSaveToDownloads: (FileItem, File) -> Unit,
    onShare: (FileItem, File) -> Unit,
    onOpenExternal: (FileItem, File?) -> Unit,
    onShowDetails: (FileItem) -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val passwordProtectedText = stringResource(R.string.pdf_password_protected)
    val corruptErrorText = stringResource(R.string.pdf_corrupt_error)

    var localFile by remember(file.id) { mutableStateOf<File?>(null) }
    var downloadDone by remember(file.id) { mutableLongStateOf(0L) }
    var downloadTotal by remember(file.id) { mutableLongStateOf(file.sizeBytes.coerceAtLeast(1L)) }
    var errorMessage by remember(file.id) { mutableStateOf<String?>(null) }
    var isPasswordError by remember(file.id) { mutableStateOf(false) }
    var loadRetryNonce by remember(file.id) { mutableIntStateOf(0) }

    var controller by remember(file.id) { mutableStateOf<PdfDocumentController?>(null) }
    var pageCount by remember(file.id) { mutableIntStateOf(0) }
    var currentPage by remember(file.id) { mutableIntStateOf(0) }
    var pagerMode by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showPropertiesSheet by remember { mutableStateOf(false) }
    var jumpInput by remember { mutableStateOf("") }

    val scaleAnim = remember(file.id) { Animatable(1f) }
    val offsetXAnim = remember(file.id) { Animatable(0f) }
    val offsetYAnim = remember(file.id) { Animatable(0f) }
    var uiZoom by remember(file.id) { mutableFloatStateOf(1f) }
    var renderZoom by remember(file.id) { mutableFloatStateOf(1f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val pageBitmaps = remember(file.id) { mutableStateMapOf<Int, Bitmap>() }
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount.coerceAtLeast(1) })

    // Debounce sharper re-rendering until after pinch gesture settles.
    LaunchedEffect(uiZoom) {
        delay(220L)
        renderZoom = uiZoom.coerceIn(1f, 2.2f)
    }

    LaunchedEffect(file.id, loadRetryNonce) {
        errorMessage = null
        isPasswordError = false
        val meta = runCatching { engine.loadFileViewerMeta(file.id) }.getOrNull()
        if (meta != null && meta.lastPage > 0) currentPage = meta.lastPage
        try {
            val cached = engine.downloadFileToCache(
                fileId = file.id,
                category = CacheCategory.DOCS,
                fileNameHint = file.name,
                onProgress = { done, total ->
                    downloadDone = done
                    downloadTotal = total.coerceAtLeast(1L)
                },
            )
            localFile = cached
            val doc = PdfDocumentController(cached)
            val result = doc.open()
            if (!coroutineContext.isActive) {
                doc.close()
                throw CancellationException("PDF open cancelled")
            }
            if (result.isSuccess) {
                controller = doc
                val totalPages = result.getOrDefault(0)
                pageCount = totalPages
                val restored = PdfViewerLogic.clampPageIndex(currentPage, totalPages)
                currentPage = restored
                if (totalPages > 0 && ThumbnailPipeline.getCachedThumbFile(engine, file.id) == null) {
                    val thumbBmp = doc.renderPage(0, 480)
                    if (thumbBmp != null) {
                        val jpegBytes = withContext(Dispatchers.IO) {
                            runCatching {
                                ByteArrayOutputStream().use { out ->
                                    thumbBmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
                                    out.toByteArray()
                                }
                            }.getOrNull()
                        }
                        runCatching { if (!thumbBmp.isRecycled) thumbBmp.recycle() }
                        if (jpegBytes != null && jpegBytes.isNotEmpty()) {
                            ThumbnailPipeline.saveThumbBytes(engine, file.id, jpegBytes)
                        }
                    }
                }
                if (restored > 0) {
                    listState.scrollToItem(restored)
                }
            } else {
                val ex = result.exceptionOrNull()
                isPasswordError = ex is SecurityException
                errorMessage = if (isPasswordError) {
                    passwordProtectedText
                } else {
                    corruptErrorText
                }
            }
        } catch (_: CancellationException) {
            // Cancelled by user navigating back.
        } catch (t: Throwable) {
            errorMessage = t.message ?: corruptErrorText
        }
    }

    val visibleListPage by remember {
        derivedStateOf { listState.firstVisibleItemIndex }
    }
    LaunchedEffect(visibleListPage, pagerMode, pageCount) {
        if (!pagerMode && pageCount > 0) {
            currentPage = PdfViewerLogic.clampPageIndex(visibleListPage, pageCount)
        }
    }
    LaunchedEffect(pagerState.currentPage, pagerMode, pageCount) {
        if (pagerMode && pageCount > 0) {
            currentPage = PdfViewerLogic.clampPageIndex(pagerState.currentPage, pageCount)
        }
    }

    LaunchedEffect(currentPage, pageCount) {
        if (pageCount > 0) {
            runCatching {
                engine.saveFileViewerMeta(
                    FileViewerMeta(
                        fileId = file.id,
                        lastPage = currentPage,
                        pageCount = pageCount,
                        rotationDeg = rotationDeg,
                    ),
                )
            }
            val toEvict = PdfViewerLogic.pagesToEvict(pageBitmaps.keys.toList(), currentPage)
            toEvict.forEach { p ->
                val evicted = pageBitmaps.remove(p)
                if (evicted != null) {
                    scope.launch {
                        delay(350L)
                        runCatching { if (!evicted.isRecycled) evicted.recycle() }
                    }
                }
            }
            val byteMap = pageBitmaps.mapValues { (_, bmp) ->
                if (bmp.isRecycled) 0L else bmp.allocationByteCount.toLong()
            }
            PdfViewerLogic.pagesToEvictByBytes(byteMap, currentPage).forEach { p ->
                val evicted = pageBitmaps.remove(p)
                if (evicted != null) {
                    scope.launch {
                        delay(350L)
                        runCatching { if (!evicted.isRecycled) evicted.recycle() }
                    }
                }
            }
        }
    }

    fun resetZoomSmooth() {
        val spec = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
        uiZoom = 1f
        scope.launch { scaleAnim.animateTo(1f, spec) }
        scope.launch { offsetXAnim.animateTo(0f, spec) }
        scope.launch { offsetYAnim.animateTo(0f, spec) }
    }

    DisposableEffect(activity, fullscreen) {
        if (activity != null) {
            val wc = WindowCompat.getInsetsController(activity.window, view)
            wc.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen) wc.hide(WindowInsetsCompat.Type.systemBars())
            else wc.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (activity != null) {
                WindowCompat.getInsetsController(activity.window, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(controller) {
        onDispose {
            val c = controller
            val snapshot = pageBitmaps.values.toList()
            pageBitmaps.clear()
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                runCatching { c?.close() }
                delay(350L)
                snapshot.forEach { runCatching { if (!it.isRecycled) it.recycle() } }
            }
        }
    }

    val backProgress = remember { Animatable(0f) }
    val reducedMotion = rememberReducedMotion()
    val canExitOnBack = uiZoom <= 1.05f && !fullscreen

    BackHandler(enabled = !canExitOnBack) {
        when {
            uiZoom > 1.05f -> resetZoomSmooth()
            fullscreen -> {
                fullscreen = false
                chromeVisible = true
            }
        }
    }

    PredictiveBackHandler(enabled = canExitOnBack) { events ->
        try {
            events.collect { event -> backProgress.snapTo(event.progress) }
            onBack()
        } catch (e: CancellationException) {
            scope.launch {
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
                    scaleX = 1f - 0.05f * p
                    scaleY = 1f - 0.05f * p
                    alpha = 1f - 0.22f * p
                }
            }
            .background(PdfViewerCanvas)
            .testTag("in_app_pdf_viewer"),
    ) {
        when {
            errorMessage != null -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(errorMessage.orEmpty(), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = onBack) { Text(stringResource(R.string.action_close), color = Color.White) }
                        if (!isPasswordError) {
                            TextButton(
                                onClick = { loadRetryNonce++ },
                                modifier = Modifier.testTag("pdf_retry_button"),
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.action_retry), color = Color.White)
                            }
                        }
                        Button(onClick = { onOpenExternal(file, localFile) }) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.player_open_with_other))
                        }
                    }
                }
            }
            pageCount <= 0 -> {
                val frac = (downloadDone.toFloat() / downloadTotal.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(file.name, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth(0.75f))
                    Text(
                        text = "${Formatters.formatBytes(downloadDone)} / ${Formatters.formatBytes(downloadTotal)}",
                        style = MonoNumericStyle,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                    TextButton(onClick = onBack) { Text(stringResource(R.string.action_cancel), color = Color.White) }
                }
            }
            else -> {
                val activeController = controller
                val widthPx = (1080 * renderZoom).roundToInt().coerceIn(1080, 2200)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .onSizeChanged { containerSize = it }
                        .pointerInput(file.id) {
                            detectTapGestures(
                                onTap = { chromeVisible = !chromeVisible },
                                onDoubleTap = { tapOffset ->
                                    val cur = scaleAnim.value
                                    val targetScale = if (cur > 1.25f) 1f else PdfViewerLogic.DOUBLE_TAP_ZOOM
                                    val targetOffset = if (targetScale > 1.05f && containerSize.width > 0 && containerSize.height > 0) {
                                        val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                                        val delta = (center - tapOffset) * (targetScale - 1f)
                                        PdfViewerLogic.clampOffset(delta, targetScale, containerSize)
                                    } else {
                                        Offset.Zero
                                    }
                                    uiZoom = targetScale
                                    val spec = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                                    scope.launch { scaleAnim.animateTo(targetScale, spec) }
                                    scope.launch { offsetXAnim.animateTo(targetOffset.x, spec) }
                                    scope.launch { offsetYAnim.animateTo(targetOffset.y, spec) }
                                },
                            )
                        }
                        .pointerInput(file.id) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pointerCount = event.changes.count { it.pressed }
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val curScale = scaleAnim.value

                                    if (pointerCount >= 2 || curScale > 1.03f) {
                                        val shouldZoom = abs(zoomChange - 1f) > 0.002f
                                        val shouldPan = panChange != Offset.Zero
                                        if (shouldZoom || shouldPan) {
                                            val nextScale = (curScale * zoomChange).coerceIn(0.9f, PdfViewerLogic.MAX_ZOOM)
                                            val clampedScale = PdfViewerLogic.clampZoom(nextScale)
                                            val centroid = event.calculateCentroid(useCurrent = true)
                                            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                                            val currentOffset = Offset(offsetXAnim.value, offsetYAnim.value)
                                            val ratio = if (curScale > 0f) nextScale / curScale else 1f
                                            val rawOffset = if (pointerCount >= 2 && centroid != Offset.Unspecified) {
                                                (currentOffset + (center - centroid) * (ratio - 1f)) + panChange
                                            } else {
                                                currentOffset + panChange
                                            }
                                            val finalOffset = PdfViewerLogic.clampOffset(rawOffset, clampedScale, containerSize)
                                            scope.launch {
                                                scaleAnim.snapTo(nextScale)
                                                offsetXAnim.snapTo(finalOffset.x)
                                                offsetYAnim.snapTo(finalOffset.y)
                                            }
                                            uiZoom = clampedScale
                                            event.changes.forEach { change ->
                                                if (change.positionChanged()) change.consume()
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })

                                if (scaleAnim.value < PdfViewerLogic.MIN_ZOOM) {
                                    resetZoomSmooth()
                                }
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = scaleAnim.value
                                scaleX = s
                                scaleY = s
                                translationX = offsetXAnim.value
                                translationY = offsetYAnim.value
                            },
                    ) {
                        if (pagerMode) {
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = uiZoom <= 1.04f,
                                modifier = Modifier.fillMaxSize(),
                            ) { pIdx ->
                                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                                    PdfPageItem(
                                        pageIndex = pIdx,
                                        controller = activeController,
                                        widthPx = widthPx,
                                        rotationDeg = rotationDeg.toFloat(),
                                        cached = pageBitmaps[pIdx],
                                        onRendered = { bmp ->
                                            val old = pageBitmaps[pIdx]?.takeIf { it !== bmp }
                                            pageBitmaps[pIdx] = bmp
                                            if (old != null) {
                                                scope.launch {
                                                    delay(350L)
                                                    runCatching { if (!old.isRecycled) old.recycle() }
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                userScrollEnabled = uiZoom <= 1.04f,
                                contentPadding = PaddingValues(top = 64.dp, bottom = 84.dp, start = 8.dp, end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(count = pageCount, key = { it }) { pIdx ->
                                    PdfPageItem(
                                        pageIndex = pIdx,
                                        controller = activeController,
                                        widthPx = widthPx,
                                        rotationDeg = rotationDeg.toFloat(),
                                        cached = pageBitmaps[pIdx],
                                        onRendered = { bmp ->
                                            val old = pageBitmaps[pIdx]?.takeIf { it !== bmp }
                                            pageBitmaps[pIdx] = bmp
                                            if (old != null) {
                                                scope.launch {
                                                    delay(350L)
                                                    runCatching { if (!old.isRecycled) old.recycle() }
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Bar
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("pdf_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(file.name, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (pageCount > 0) {
                        Text(
                            text = stringResource(R.string.pdf_page_counter, currentPage + 1, pageCount),
                            style = MonoNumericStyle,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                }
                IconButton(onClick = { pagerMode = !pagerMode; resetZoomSmooth() }, modifier = Modifier.testTag("pdf_layout_toggle")) {
                    Icon(
                        if (pagerMode) Icons.Outlined.ViewDay else Icons.AutoMirrored.Outlined.MenuBook,
                        contentDescription = stringResource(R.string.pdf_toggle_mode),
                        tint = Color.White,
                    )
                }
                IconButton(onClick = { fullscreen = !fullscreen }, modifier = Modifier.testTag("pdf_fullscreen_toggle")) {
                    Icon(
                        if (fullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = stringResource(R.string.player_fullscreen_landscape),
                        tint = Color.White,
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.testTag("pdf_more_menu")) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.cd_more_options), tint = Color.White)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_rotate)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                rotationDeg = (rotationDeg + 90) % 360
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_info)) },
                            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                showPropertiesSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_save_downloads)) },
                            leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                            enabled = localFile != null,
                            onClick = {
                                menuExpanded = false
                                localFile?.let { onSaveToDownloads(file, it) }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_share)) },
                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                            enabled = localFile != null,
                            onClick = {
                                menuExpanded = false
                                localFile?.let { onShare(file, it) }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_open_with_other)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenExternal(file, localFile)
                            },
                        )
                    }
                }
            }
        }

        // Bottom Scrubber & Zoom reset chip
        AnimatedVisibility(
            visible = chromeVisible && pageCount > 0,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .clickable {
                                jumpInput = (currentPage + 1).toString()
                                showJumpDialog = true
                            }
                            .testTag("pdf_page_jump_button"),
                    ) {
                        Text(
                            text = "${currentPage + 1} / $pageCount",
                            style = MonoNumericStyle,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { v ->
                            val target = PdfViewerLogic.clampPageIndex(v.roundToInt(), pageCount)
                            currentPage = target
                            scope.launch {
                                if (pagerMode) pagerState.scrollToPage(target) else listState.scrollToItem(target)
                            }
                        },
                        valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                        enabled = pageCount > 1,
                        modifier = Modifier.weight(1f).testTag("pdf_page_slider"),
                    )
                    if (uiZoom > 1.05f) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable { resetZoomSmooth() },
                        ) {
                            Text(
                                text = "%.1f×".format(uiZoom),
                                style = MonoNumericStyle,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            title = { Text(stringResource(R.string.pdf_jump_title)) },
            text = {
                OutlinedTextField(
                    value = jumpInput,
                    onValueChange = { jumpInput = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.pdf_jump_hint, pageCount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    val idx = ((jumpInput.toIntOrNull() ?: 1) - 1)
                    val clamped = PdfViewerLogic.clampPageIndex(idx, pageCount)
                    currentPage = clamped
                    scope.launch {
                        if (pagerMode) pagerState.scrollToPage(clamped) else listState.scrollToItem(clamped)
                    }
                    showJumpDialog = false
                }) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showPropertiesSheet) {
        val extras = buildList {
            if (pageCount > 0) {
                add(ExtraFileProperty(stringResource(R.string.properties_pages), "$pageCount (${currentPage + 1} / $pageCount)"))
            }
        }
        FilePropertiesSheet(
            file = file,
            engine = engine,
            extraProperties = extras,
            onDismiss = { showPropertiesSheet = false },
        )
    }
}

@Composable
private fun PdfPageItem(
    pageIndex: Int,
    controller: PdfDocumentController?,
    widthPx: Int,
    rotationDeg: Float,
    cached: Bitmap?,
    onRendered: (Bitmap) -> Unit,
) {
    LaunchedEffect(pageIndex, controller, widthPx) {
        if (controller != null && (cached == null || cached.width < widthPx * 0.8f)) {
            controller.renderPage(pageIndex, widthPx)?.let(onRendered)
        }
    }
    val isSideways = cached != null && (rotationDeg.roundToInt() % 180) != 0
    val effectiveAspect = if (cached != null) {
        val w = cached.width.coerceAtLeast(1).toFloat()
        val h = cached.height.coerceAtLeast(1).toFloat()
        if (isSideways) h / w else w / h
    } else {
        null
    }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (effectiveAspect != null) Modifier.aspectRatio(effectiveAspect)
                else Modifier.height(420.dp),
            ),
    ) {
        if (cached != null && !cached.isRecycled) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val imageModifier = if (isSideways) {
                    Modifier
                        .requiredSize(width = maxHeight, height = maxWidth)
                        .graphicsLayer { rotationZ = rotationDeg }
                } else {
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = rotationDeg }
                }
                Image(
                    bitmap = cached.asImageBitmap(),
                    contentDescription = stringResource(R.string.pdf_page_cd, pageIndex + 1),
                    contentScale = ContentScale.Fit,
                    modifier = imageModifier,
                )
            }
        } else {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
            }
        }
    }
}
