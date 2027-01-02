/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Kumpulan panel pendukung pemutar musik gaya Apple Music: lirik sinkron karaoke murni bahasa utama (tanpa terjemahan) dengan sapuan kata halus mengikuti tempo, skala huruf & rata tengah, romanisasi, tombol salin lirik + chip Karaoke + shortcut pilih provider, antrean radio drag-to-reorder, sheet Opsi Lainnya (`•••`), Stats for Nerds berisi log diagnostik, efek audio/EQ 5-band, dan sleep timer fade-out.
 */

import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidCardShape
import com.example.ui.components.isAppleFluid
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidGroupedShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.VaultlineStyleDivider
import com.example.ui.components.fluidSheetTopRadius
import com.example.ui.components.fluidTagShape
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.foundation.interaction.DragInteraction
import android.os.SystemClock
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun TonalPillChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    testTag: String? = null,
) {
    val bg by animateColorAsState(
        targetValue = if (active) Color.White else Color.White.copy(alpha = 0.12f),
        animationSpec = tween(180),
        label = "pill_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) Color(0xFF121215) else Color.White.copy(alpha = 0.88f),
        animationSpec = tween(180),
        label = "pill_fg",
    )
    Surface(
        shape = fluidControlShape(),
        color = bg,
        modifier = modifier
            .heightIn(min = 38.dp)
            .minimumInteractiveComponentSize()
            .clip(fluidControlShape())
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) leadingIcon()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun LyricsPane(
    state: MusicUiState,
    vm: MusicViewModel,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack
    val offsetMs = track?.let { state.library.lyricOffsets[it.videoId] } ?: 0L
    val effectivePosMs = (state.positionMs + offsetMs).coerceAtLeast(0L)
    // Jam lirik monotonik (LyricsClock, pola Aeri): anchor hanya diselaraskan ulang
    // bila drift dari posisi player > 50ms — noise baca posisi ticker 80-350ms tak lagi
    // membuat sweep kata lompat maju-mundur (sawtooth). Freeze total saat pause/buffering;
    // seek manual tetap snap keras karena drift-nya besar. Disimpan sebagai posisi mentah
    // tanpa offset: offsetMs ditambahkan sekali di tiap konsumen mengikuti effectivePosMs.
    val framePosState = remember(track?.videoId) { mutableLongStateOf(state.positionMs) }
    val lyricsClock = remember(track?.videoId) { LyricsClock() }
    // Param state langsung dipakai sebagai key effect — tak perlu rememberUpdatedState
    // (lint melarang baca .value StateFlow/State di dalam komposisi).
    LaunchedEffect(state.positionMs, state.isPlaying, state.isBuffering) {
        lyricsClock.sync(
            playerPosMs = state.positionMs,
            elapsedRealtimeMs = SystemClock.elapsedRealtime(),
            isPlaying = state.isPlaying,
            isBuffering = state.isBuffering,
            playbackSpeed = state.fxPreset.speed,
        )
        if (!state.isPlaying || state.isBuffering) {
            framePosState.longValue = lyricsClock.interpolated(SystemClock.elapsedRealtime())
        }
    }
    LaunchedEffect(track?.videoId, state.isPlaying) {
        if (!state.isPlaying) {
            framePosState.longValue = state.positionMs
            return@LaunchedEffect
        }
        while (true) {
            withFrameMillis {
                framePosState.longValue = lyricsClock.interpolated(SystemClock.elapsedRealtime())
            }
        }
    }
    // listState mulai tepat di baris yang sedang dinyanyikan (buka panel di tengah
    // lagu langsung pada posisi lagu); dibuat ulang saat set lirik berganti.
    val initialIdx = activeLyricIndex(state.lyrics, effectivePosMs)
    val listState = remember(track?.videoId, state.lyrics) {
        LazyListState(firstVisibleItemIndex = initialIdx)
    }
    // Aeri-style follow: HANYA drag manual user yang mematikan auto-scroll.
    // Cara lama (isScrollInProgress) juga menangkap scroll terprogram, sehingga
    // animateScrollToItem pertama langsung membatalkan dirinya sendiri dan follow
    // mati permanen sampai user tap baris. DragInteraction hanya lahir dari jari user.
    var followActive by remember(track?.videoId) { mutableStateOf(true) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) followActive = false
        }
    }
    val clipboard = LocalClipboardManager.current
    var showSyncBar by remember(track?.videoId) { mutableStateOf(false) }
    var copiedLyrics by remember(track?.videoId, state.lyrics.size, state.plainLyrics) { mutableStateOf(false) }
    val fontScale = state.library.lyricsFontScale.coerceIn(0.8f, 1.35f)
    val textAlign = if (state.library.lyricsCenterAlign) TextAlign.Center else TextAlign.Start
    val columnAlign = if (state.library.lyricsCenterAlign) Alignment.CenterHorizontally else Alignment.Start
    val lyricFontSp = (26f * fontScale).sp
    val lyricLineHeightSp = (33f * fontScale).sp

    // derivedStateOf: pane hanya recompose saat nomor baris aktif berubah,
    // bukan tiap frame jam karaoke berdetak.
    val activeIdx by remember(state.lyrics, offsetMs) {
        derivedStateOf { activeLyricIndex(state.lyrics, framePosState.longValue + offsetMs) }
    }
    var lastScrolledTarget by remember(track?.videoId, state.lyrics) { mutableIntStateOf(-1) }
    val density = LocalDensity.current
    val scrollOffsetPx = -with(density) { (if (isFullscreen) 200.dp else 130.dp).toPx().toInt() }
    LaunchedEffect(activeIdx, state.lyrics.size, followActive, isFullscreen) {
        if (!followActive || listState.isScrollInProgress || state.lyrics.isEmpty() || activeIdx !in state.lyrics.indices) {
            return@LaunchedEffect
        }
        val previousTarget = lastScrolledTarget
        lastScrolledTarget = activeIdx
        // Jauh dari posisi terlihat (pertama tampil / baru seek / baru tap saat follow
        // nyala lagi): lompat langsung seperti Aeri — animate melewati puluhan baris
        // terasa seperti lirik "tidak realtime". Tetangga dekat: animasikan halus.
        val distance = abs(activeIdx - listState.firstVisibleItemIndex)
        runCatching {
            if (previousTarget == -1 || distance > 3) {
                listState.scrollToItem(activeIdx, scrollOffsetPx)
            } else if (activeIdx != previousTarget) {
                listState.animateScrollToItem(activeIdx, scrollOffsetPx)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isFullscreen) {
                detectTapGestures { onToggleFullscreen() }
            }
            .testTag("music_lyrics_pane"),
    ) {
        when {
            state.isLoadingLyrics -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = stringResource(R.string.music_lyrics_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
            }

            state.lyrics.isNotEmpty() -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.07f to Color.Black,
                                    0.86f to Color.Black,
                                    1f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                    contentPadding = PaddingValues(
                        start = 24.dp,
                        end = 24.dp,
                        top = if (isFullscreen) 24.dp else 18.dp,
                        bottom = if (isFullscreen) 96.dp else 88.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (isFullscreen) 18.dp else 16.dp),
                ) {
                    itemsIndexed(state.lyrics, key = { i, l -> "${i}_${l.timeMs}" }) { index, line ->
                        val isActive = index == activeIdx
                        val distance = abs(index - activeIdx)
                        val targetAlpha = when {
                            isActive -> 1f
                            distance == 1 -> 0.48f
                            distance == 2 -> 0.34f
                            distance == 3 -> 0.24f
                            else -> 0.16f
                        }
                        val lyrAnimMs = if (state.library.reduceAnimation) 0 else 260
                        val lineAlpha by animateFloatAsState(targetAlpha, tween(lyrAnimMs), label = "lyr_alpha")
                        val lineScale by animateFloatAsState(
                            targetValue = if (isActive) 1.0f else 0.96f,
                            animationSpec = tween(lyrAnimMs),
                            label = "lyr_scale",
                        )
                        val blurDp = if (
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            state.library.blurInactiveLyrics &&
                            !state.library.reduceDynamicBlur &&
                            !isActive
                        ) {
                            when (distance) {
                                1 -> 1.1.dp
                                2 -> 1.8.dp
                                else -> 2.4.dp
                            }
                        } else {
                            0.dp
                        }
                        val lyricFontFamily = when (state.library.lyricsFontStyle) {
                            LyricsFontStyle.DEFAULT -> FontFamily.Default
                            LyricsFontStyle.SERIF -> FontFamily.Serif
                            LyricsFontStyle.MONO -> FontFamily.Monospace
                        }
                        val romanized = remember(line.text, state.library.romanizeLyrics) {
                            if (state.library.romanizeLyrics) LyricsClient.romanizeIfNonLatin(line.text) else null
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = lineAlpha
                                    scaleX = lineScale
                                    scaleY = lineScale
                                }
                                .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (isActive) {
                                        onToggleFullscreen()
                                    } else {
                                        followActive = true
                                        vm.seekTo((line.timeMs - offsetMs).coerceAtLeast(0L))
                                    }
                                }
                                .padding(vertical = 4.dp)
                                .testTag("music_lyric_line_$index"),
                            horizontalAlignment = columnAlign,
                        ) {
                            val karaokeOn = state.library.karaokeLyricsEnabled
                            if (isActive && line.words.isNotEmpty()) {
                                // Lead 150ms untuk word-synced seperti Aeri/Better Lyrics:
                                // highlight menyala tepat saat kata terdengar di telinga,
                                // bukan tertinggal satu tick di belakang audio.
                                val karaokePosMs = framePosState.longValue + offsetMs + if (karaokeOn) 150L else 0L
                                val wordAnnotated = buildAnnotatedString {
                                    line.words.forEachIndexed { wi, w ->
                                        val wDur = (w.endMs - w.startMs).coerceAtLeast(80L).toFloat()
                                        val wProg = ((karaokePosMs - w.startMs).toFloat() / wDur).coerceIn(0f, 1f)
                                        val wordColor = if (karaokeOn) {
                                            when {
                                                karaokePosMs >= w.endMs -> Color.White
                                                karaokePosMs < w.startMs -> Color.White.copy(alpha = 0.36f)
                                                else -> lerp(Color.White.copy(alpha = 0.44f), Color.White, wProg)
                                            }
                                        } else {
                                            if (karaokePosMs >= w.startMs) Color.White else Color.White.copy(alpha = 0.42f)
                                        }
                                        val activeGlow = if (karaokeOn && karaokePosMs in w.startMs until w.endMs) {
                                            Shadow(
                                                color = Color.White.copy(alpha = 0.38f + 0.25f * wProg),
                                                offset = Offset.Zero,
                                                blurRadius = 10f,
                                            )
                                        } else {
                                            null
                                        }
                                        withStyle(
                                            SpanStyle(
                                                color = wordColor,
                                                fontWeight = FontWeight.ExtraBold,
                                                shadow = activeGlow,
                                            ),
                                        ) {
                                            append(w.text)
                                        }
                                        val nextWord = line.words.getOrNull(wi + 1)
                                        if (nextWord != null &&
                                            w.text.lastOrNull()?.isWhitespace() != true &&
                                            nextWord.text.firstOrNull()?.isWhitespace() != true
                                        ) {
                                            append(" ")
                                        }
                                    }
                                }
                                Text(
                                    text = wordAnnotated,
                                    fontFamily = lyricFontFamily,
                                    fontSize = lyricFontSp,
                                    lineHeight = lyricLineHeightSp,
                                    letterSpacing = (-0.4).sp,
                                    textAlign = textAlign,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else if (isActive && karaokeOn) {
                                val nextLineTimeMs = state.lyrics.getOrNull(index + 1)?.timeMs
                                val lineEndMs = when {
                                    line.endMs > line.timeMs + 250L && nextLineTimeMs != null ->
                                        minOf(line.endMs, nextLineTimeMs + 250L)
                                    line.endMs > line.timeMs + 250L -> line.endMs
                                    nextLineTimeMs != null && nextLineTimeMs > line.timeMs + 300L -> nextLineTimeMs
                                    else -> line.timeMs + 3_600L
                                }
                                // Lead 115ms untuk line-synced ala Aeri. Progres diambil
                                // langsung dari jam frame (60fps) — tween 110ms lama
                                // selalu tertinggal sehingga sweep tersendat per tick.
                                val karaokePosMs = framePosState.longValue + offsetMs + 115L
                                val smoothProgress = ((karaokePosMs - line.timeMs).toFloat() /
                                    (lineEndMs - line.timeMs).coerceAtLeast(600L).toFloat()).coerceIn(0f, 1f)
                                val karaokeTokens = remember(line.text) {
                                    Regex("""(\S+|\s+)""").findAll(line.text).map { it.value }.toList()
                                }
                                val karaokeLineText = remember(line.text, karaokeTokens, smoothProgress) {
                                    val totalLen = line.text.length.coerceAtLeast(1).toFloat()
                                    var cursor = 0
                                    buildAnnotatedString {
                                        for (tok in karaokeTokens) {
                                            val startF = cursor / totalLen
                                            val endF = (cursor + tok.length) / totalLen
                                            cursor += tok.length
                                            if (tok.isBlank()) {
                                                append(tok)
                                                continue
                                            }
                                            val tokProg = ((smoothProgress - startF) / (endF - startF).coerceAtLeast(0.01f))
                                                .coerceIn(0f, 1f)
                                            val col = lerp(Color.White.copy(alpha = 0.38f), Color.White, tokProg)
                                            val glow = if (tokProg > 0.05f && tokProg < 0.98f) {
                                                Shadow(
                                                    color = Color.White.copy(alpha = 0.42f),
                                                    offset = Offset.Zero,
                                                    blurRadius = 10f,
                                                )
                                            } else {
                                                null
                                            }
                                            withStyle(
                                                SpanStyle(
                                                    color = col,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    shadow = glow,
                                                ),
                                            ) {
                                                append(tok)
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = karaokeLineText,
                                    fontFamily = lyricFontFamily,
                                    fontSize = lyricFontSp,
                                    lineHeight = lyricLineHeightSp,
                                    letterSpacing = (-0.4).sp,
                                    textAlign = textAlign,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                Text(
                                    text = line.text,
                                    fontFamily = lyricFontFamily,
                                    fontSize = lyricFontSp,
                                    lineHeight = lyricLineHeightSp,
                                    letterSpacing = (-0.4).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isActive) Color.White else Color.White.copy(alpha = 0.90f),
                                    textAlign = textAlign,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (!romanized.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = romanized,
                                    fontSize = (13.5f * fontScale).sp,
                                    lineHeight = (18f * fontScale).sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = if (isActive) 0.72f else 0.48f),
                                    textAlign = textAlign,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            !state.plainLyrics.isNullOrBlank() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(remember(track?.videoId) { ScrollState(0) })
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = columnAlign,
                ) {
                    Text(
                        text = state.plainLyrics,
                        fontSize = (22f * fontScale).sp,
                        lineHeight = (31f * fontScale).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.90f),
                        textAlign = textAlign,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(72.dp))
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = stringResource(R.string.music_lyrics_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.70f),
                        textAlign = TextAlign.Center,
                    )
                    TonalPillChip(
                        label = stringResource(R.string.music_lyrics_refresh),
                        active = false,
                        onClick = vm::refreshLyrics,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        testTag = "music_lyrics_refresh_btn",
                    )
                }
            }
        }

        // Jalan kembali yang terlihat saat auto-scroll mati karena drag manual: satu tap
        // mengembalikan follow ke baris aktif (sebelumnya hanya tap baris yang bisa).
        AnimatedVisibility(
            visible = !followActive && state.lyrics.isNotEmpty() && !state.isLoadingLyrics,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (showSyncBar && !isFullscreen) 136.dp else 72.dp),
        ) {
            Surface(
                shape = fluidTagShape(),
                color = Color(0xFF1A1A20).copy(alpha = 0.92f),
                modifier = Modifier
                    .clip(fluidTagShape())
                    .clickable { followActive = true }
                    .testTag("music_lyrics_follow_btn"),
            ) {
                Text(
                    text = stringResource(R.string.music_lyrics_resume_follow),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        // Inline sync/display strip when right floating button is toggled
        AnimatedVisibility(
            visible = !isFullscreen && showSyncBar,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 68.dp),
        ) {
            Surface(
                shape = fluidCardShape(),
                color = Color(0xFF1A1A20).copy(alpha = 0.92f),
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val offsetLabel = String.format(LocalConfiguration.current.locales.get(0), "%+.1fs", offsetMs / 1000f)
                    TonalPillChip(
                        label = stringResource(R.string.music_lyrics_offset_minus),
                        active = false,
                        onClick = { vm.adjustLyricOffset(-100L) },
                        testTag = "music_lyrics_offset_minus",
                    )
                    Text(
                        text = stringResource(R.string.music_lyrics_offset, offsetLabel),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    TonalPillChip(
                        label = stringResource(R.string.music_lyrics_offset_plus),
                        active = false,
                        onClick = { vm.adjustLyricOffset(100L) },
                        testTag = "music_lyrics_offset_plus",
                    )
                    if (offsetMs != 0L) {
                        TonalPillChip(
                            label = stringResource(R.string.music_lyrics_offset_reset),
                            active = false,
                            onClick = vm::resetLyricOffset,
                            testTag = "music_lyrics_offset_reset",
                        )
                    }
                    TonalPillChip(
                        label = stringResource(R.string.music_lyrics_blur),
                        active = state.library.blurInactiveLyrics,
                        onClick = vm::toggleBlurInactiveLyrics,
                        testTag = "music_lyrics_blur_toggle",
                    )
                    TonalPillChip(
                        label = stringResource(R.string.music_lyrics_karaoke_chip),
                        active = state.library.karaokeLyricsEnabled,
                        onClick = vm::toggleKaraokeLyrics,
                        testTag = "music_lyrics_karaoke_toggle",
                    )
                    TonalPillChip(
                        label = stringResource(R.string.music_settings_lyrics_center),
                        active = state.library.lyricsCenterAlign,
                        onClick = vm::toggleLyricsCenterAlign,
                        testTag = "music_lyrics_align_toggle",
                    )
                    if (state.lyrics.isNotEmpty() || !state.plainLyrics.isNullOrBlank()) {
                        TonalPillChip(
                            label = stringResource(
                                if (copiedLyrics) R.string.music_lyrics_copied else R.string.music_lyrics_copy,
                            ),
                            active = copiedLyrics,
                            onClick = {
                                val textToCopy = if (state.lyrics.isNotEmpty()) {
                                    state.lyrics.joinToString("\n") { it.text }
                                } else {
                                    state.plainLyrics.orEmpty()
                                }
                                if (textToCopy.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(textToCopy))
                                    copiedLyrics = true
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (copiedLyrics) Icons.Outlined.CheckCircle else Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    tint = if (copiedLyrics) Color(0xFF121215) else Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            testTag = "music_lyrics_copy_btn",
                        )
                    }
                    TonalPillChip(
                        label = stringResource(R.string.music_lyrics_refresh),
                        active = false,
                        onClick = vm::refreshLyrics,
                        testTag = "music_lyrics_sync_refresh",
                    )
                    TonalPillChip(
                        label = stringResource(R.string.music_lyrics_provider_btn),
                        active = false,
                        onClick = {
                            vm.setNowPlayingOpen(false)
                            vm.setMusicSettingsSheetOpen(true)
                        },
                        testTag = "music_lyrics_provider_shortcut",
                    )
                }
            }
        }

        // Screenshot 1 bottom floating circles: Globe (left) + Translate/Sync (right)
        AnimatedVisibility(
            visible = !isFullscreen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = vm::toggleRomanizeLyrics,
                    modifier = Modifier.testTag("music_lyrics_romanize_toggle"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(fluidControlShape())
                            .background(
                                if (state.library.romanizeLyrics) {
                                    Color.White
                                } else {
                                    Color.White.copy(alpha = 0.16f)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = stringResource(R.string.music_lyrics_romanize),
                            tint = if (state.library.romanizeLyrics) Color(0xFF141418) else Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                IconButton(
                    onClick = { showSyncBar = !showSyncBar },
                    modifier = Modifier.testTag("music_lyrics_sync_toggle"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(fluidControlShape())
                            .background(
                                if (showSyncBar) {
                                    Color.White
                                } else {
                                    Color.White.copy(alpha = 0.16f)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.music_lyrics_sync_panel),
                            tint = if (showSyncBar) Color(0xFF141418) else Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun QueuePane(
    state: MusicUiState,
    vm: MusicViewModel,
    modifier: Modifier = Modifier,
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    // Reset tiap dialog dibuka: nama playlist sesi sebelumnya jangan kebawa ke sesi baru.
    var saveName by remember(showSaveDialog) { mutableStateOf("") }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumPx by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { 64.dp.toPx() }
    // Scroll langsung ke lagu yang sedang diputar saat antrean dibuka, dan ikut
    // berpindah tiap lagu berganti — kecuali saat user sedang drag reorder.
    val queueListState = rememberLazyListState(
        initialFirstVisibleItemIndex = state.queueIndex.coerceIn(0, (state.queue.size - 1).coerceAtLeast(0)),
    )
    LaunchedEffect(state.queueIndex) {
        if (draggingIndex == -1 && state.queueIndex in state.queue.indices) {
            queueListState.animateScrollToItem(state.queueIndex)
        }
    }
    // Kunci item stabil per kemunculan videoId: kunci berbasis index berubah tiap
    // langkah reorder, yang membuang komposisi item yang sedang di-drag di tengah
    // gesture (detector ke-cancel, harus long-press ulang tiap langkah).
    val itemKeys = remember(state.queue) { queueItemKeys(state.queue) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("music_queue_pane"),
    ) {
        // Shuffle / Repeat / Radio mode row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TonalPillChip(
                label = stringResource(R.string.music_shuffle),
                active = state.shuffleEnabled,
                onClick = vm::toggleShuffle,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = if (state.shuffleEnabled) Color(0xFF121215) else Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                },
                testTag = "music_queue_shuffle",
            )
            TonalPillChip(
                label = stringResource(R.string.music_action_repeat),
                active = state.repeatMode != RepeatMode.OFF,
                onClick = vm::cycleRepeatMode,
                leadingIcon = {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = null,
                        tint = if (state.repeatMode != RepeatMode.OFF) Color(0xFF121215) else Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                },
                testTag = "music_queue_repeat",
            )
            RadioMode.entries.forEach { mode ->
                val labelRes = when (mode) {
                    RadioMode.NORMAL -> R.string.music_radio_normal
                    RadioMode.FAMILIAR -> R.string.music_radio_familiar
                    RadioMode.DISCOVER -> R.string.music_radio_discover
                    RadioMode.DEEP_CUTS -> R.string.music_radio_deep
                }
                TonalPillChip(
                    label = stringResource(labelRes),
                    active = state.radioMode == mode,
                    onClick = { vm.setRadioMode(mode) },
                    testTag = "music_radio_${mode.name.lowercase()}",
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.music_tracks_count, state.queue.size),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.60f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        saveName = ""
                        showSaveDialog = true
                    },
                    enabled = state.queue.isNotEmpty(),
                    modifier = Modifier.testTag("music_queue_save_playlist_btn"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.PlaylistAdd,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.music_queue_save_playlist),
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                TextButton(
                    onClick = vm::clearQueue,
                    enabled = state.queue.size > 1,
                    modifier = Modifier.testTag("music_queue_clear_btn"),
                ) {
                    Text(
                        stringResource(R.string.music_action_clear),
                        color = Color.White.copy(alpha = 0.68f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        if (state.queue.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.music_queue_empty),
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        } else {
            LazyColumn(
                state = queueListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(state.queue, key = { idx, _ -> itemKeys.getOrElse(idx) { "queue_fallback_$idx" } }) { index, item ->
                    val isCurrent = index == state.queueIndex
                    val isDragging = index == draggingIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isDragging -> Color.White.copy(alpha = 0.18f)
                                    isCurrent -> Color.White.copy(alpha = 0.12f)
                                    else -> Color.Transparent
                                },
                            )
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer { if (isDragging) translationY = dragAccumPx }
                            .clickable { vm.playQueueAt(index) }
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("music_queue_row_$index"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MusicArtwork(
                            url = item.thumbnailUrl,
                            contentDescription = item.title,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            iconSize = 20.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!isCurrent) {
                            IconButton(
                                onClick = { vm.removeFromQueue(index) },
                                modifier = Modifier.testTag("music_queue_remove_$index"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.music_action_remove),
                                    tint = Color.White.copy(alpha = 0.55f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        val currentQueue by rememberUpdatedState(state.queue)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(44.dp)
                                // Key videoId (bukan index!): key index me-restart detector
                                // di tengah drag tiap item pindah satu langkah, bikin
                                // reorder putus dan harus long-press ulang tiap langkah.
                                .pointerInput(item.videoId) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggingIndex = index
                                            dragAccumPx = 0f
                                        },
                                        onDragCancel = {
                                            draggingIndex = -1
                                            dragAccumPx = 0f
                                        },
                                        onDragEnd = {
                                            draggingIndex = -1
                                            dragAccumPx = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragAccumPx += dragAmount.y
                                            if (abs(dragAccumPx) >= rowHeightPx * 0.72f) {
                                                val delta = if (dragAccumPx > 0f) 1 else -1
                                                val q = currentQueue
                                                val target = (draggingIndex + delta).coerceIn(0, q.lastIndex)
                                                if (target != draggingIndex && draggingIndex in q.indices) {
                                                    vm.moveQueueItem(draggingIndex, target)
                                                    draggingIndex = target
                                                }
                                                dragAccumPx = 0f
                                            }
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DragHandle,
                                contentDescription = stringResource(R.string.music_queue_drag_hint),
                                tint = Color.White.copy(alpha = 0.48f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            containerColor = Color(0xFF18181D),
            title = {
                Text(
                    stringResource(R.string.music_queue_save_playlist),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    placeholder = {
                        Text(stringResource(R.string.music_playlist_name_hint), color = Color.White.copy(alpha = 0.5f))
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (saveName.isNotBlank()) {
                            vm.saveQueueAsPlaylist(saveName)
                            showSaveDialog = false
                        }
                    },
                    enabled = saveName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF121215)),
                ) {
                    Text(stringResource(R.string.music_new_playlist))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(stringResource(android.R.string.cancel), color = Color.White.copy(alpha = 0.8f))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoreOptionsSheet(
    track: MusicTrack,
    state: MusicUiState,
    palette: ArtworkPalette,
    onDismiss: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownloadOffline: () -> Unit,
    onShare: () -> Unit,
    onOpenFx: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenStats: () -> Unit,
    onToggleDislike: () -> Unit,
    onOpenArtist: (() -> Unit)?,
    onOpenAlbum: (() -> Unit)?,
    onToggleBlur: () -> Unit,
    onRefreshLyrics: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bg = lerp(palette.deep, Color(0xFF111115), 0.72f)
    val isOffline = state.library.offlinePaths.containsKey(track.videoId)
    val isDownloading = track.videoId in state.downloadingIds
    val isDisliked = track.videoId in state.library.dislikedIds

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = fluidSheetTopRadius(), topEnd = fluidSheetTopRadius()),
        containerColor = bg,
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(fluidTagShape())
                    .background(Color.White.copy(alpha = 0.35f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MusicArtwork(
                    url = track.thumbnailUrl,
                    contentDescription = track.title,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    iconSize = 22.dp,
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            VaultlineStyleDivider(alpha = 0.10f, darkPanel = true, modifier = Modifier.padding(vertical = 6.dp))
            MoreSheetRow(
                icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                label = stringResource(R.string.music_add_to_playlist),
                onClick = { onDismiss(); onAddToPlaylist() },
                testTag = "music_more_add_playlist",
            )
            if (track.localUri == null) {
                MoreSheetRow(
                    icon = when {
                        isOffline -> Icons.Rounded.DownloadDone
                        else -> Icons.Outlined.DownloadForOffline
                    },
                    label = when {
                        isDownloading -> stringResource(R.string.music_downloading_offline)
                        isOffline -> stringResource(R.string.music_remove_offline)
                        else -> stringResource(R.string.music_download_offline)
                    },
                    onClick = { onDismiss(); onDownloadOffline() },
                    testTag = "music_more_download",
                )
            }
            MoreSheetRow(
                icon = Icons.Outlined.Share,
                label = stringResource(R.string.music_action_share),
                onClick = { onDismiss(); onShare() },
                testTag = "music_more_share",
            )
            MoreSheetRow(
                icon = Icons.Outlined.GraphicEq,
                label = stringResource(R.string.music_audio_output_fx),
                onClick = { onDismiss(); onOpenFx() },
                testTag = "music_more_fx",
            )
            MoreSheetRow(
                icon = Icons.Outlined.Bedtime,
                label = stringResource(R.string.music_sleep_timer),
                onClick = { onDismiss(); onOpenSleep() },
                testTag = "music_more_sleep",
            )
            MoreSheetRow(
                icon = Icons.Outlined.Info,
                label = stringResource(R.string.music_action_open_stats),
                onClick = { onDismiss(); onOpenStats() },
                testTag = "music_more_stats",
            )
            MoreSheetRow(
                icon = if (isDisliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                label = stringResource(if (isDisliked) R.string.music_action_disliked else R.string.music_action_dislike),
                onClick = { onDismiss(); onToggleDislike() },
                testTag = "music_more_dislike",
            )
            if (onOpenArtist != null) {
                MoreSheetRow(
                    icon = Icons.Outlined.Person,
                    label = stringResource(R.string.music_artist_open),
                    onClick = { onDismiss(); onOpenArtist() },
                    testTag = "music_more_artist",
                )
            }
            if (onOpenAlbum != null) {
                MoreSheetRow(
                    icon = Icons.Outlined.Album,
                    label = stringResource(R.string.music_album_open),
                    onClick = { onDismiss(); onOpenAlbum() },
                    testTag = "music_more_album",
                )
            }
            MoreSheetRow(
                icon = Icons.Outlined.BlurOn,
                label = "${stringResource(R.string.music_lyrics_blur)}: ${stringResource(if (state.library.blurInactiveLyrics) R.string.music_state_on else R.string.music_state_off)}",
                onClick = onToggleBlur,
                testTag = "music_more_blur",
            )
            MoreSheetRow(
                icon = Icons.Outlined.Refresh,
                label = stringResource(R.string.music_lyrics_refresh),
                onClick = { onDismiss(); onRefreshLyrics() },
                testTag = "music_more_refresh_lyrics",
            )
        }
    }
}

@Composable
private fun MoreSheetRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatsForNerdsSheet(
    state: MusicUiState,
    palette: ArtworkPalette,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val stats = state.streamStats
    val diag = stats?.diagnostics ?: state.lastDiagnostics
    var copied by remember { mutableStateOf(false) }
    val bg = lerp(palette.deep, Color(0xFF101014), 0.78f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = fluidSheetTopRadius(), topEnd = fluidSheetTopRadius()),
        containerColor = bg,
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(fluidTagShape())
                    .background(Color.White.copy(alpha = 0.35f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(R.string.music_stats_for_nerds),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                if (!diag.isNullOrBlank()) {
                    TonalPillChip(
                        label = stringResource(if (copied) R.string.music_stats_copied else R.string.music_stats_copy),
                        active = copied,
                        onClick = {
                            clipboard.setText(AnnotatedString(diag))
                            copied = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (copied) Icons.Outlined.CheckCircle else Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                tint = if (copied) Color(0xFF121215) else Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        testTag = "music_stats_copy_btn",
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatSpecRow(stringResource(R.string.music_stats_source), stats?.sourceClient?.ifBlank { "—" } ?: "—")
                StatSpecRow(stringResource(R.string.music_stats_codec), stats?.audioCodec ?: "—")
                StatSpecRow(stringResource(R.string.music_stats_container), stats?.container ?: "—")
                StatSpecRow(stringResource(R.string.music_stats_bitrate), if ((stats?.bitrateKbps ?: 0) > 0) "${stats?.bitrateKbps} kbps" else "—")
                StatSpecRow(
                    stringResource(R.string.music_stats_sample_rate),
                    if ((stats?.sampleRateHz ?: 0) > 0) String.format(Locale.US, "%.1f kHz", (stats?.sampleRateHz ?: 0) / 1000f) else "—",
                )
                StatSpecRow(
                    stringResource(R.string.music_stats_channels),
                    when (stats?.channels) {
                        1 -> stringResource(R.string.music_channel_mono)
                        2 -> stringResource(R.string.music_channel_stereo)
                        else -> if ((stats?.channels ?: 0) > 0) "${stats?.channels} ch" else "—"
                    },
                )
                StatSpecRow(stringResource(R.string.music_stats_itag), stats?.itag?.toString() ?: "—")
                StatSpecRow(
                    stringResource(R.string.music_stats_loudness),
                    stats?.loudnessDb?.let { String.format(Locale.US, "%+.1f dB", it) } ?: "—",
                )
                StatSpecRow(
                    stringResource(R.string.music_stats_size),
                    stats?.contentLengthBytes?.takeIf { it > 0L }?.let(::formatMusicBytes) ?: "—",
                )
                StatSpecRow(stringResource(R.string.music_stats_mode), stats?.streamMode?.ifBlank { "—" } ?: "—")
            }

            if (!diag.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.music_stats_diagnostics),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.78f),
                )
                SelectionContainer {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.42f))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = diag,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun StatSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.60f),
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioFxBottomSheet(
    state: MusicUiState,
    vm: MusicViewModel,
    palette: ArtworkPalette,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bg = lerp(palette.deep, Color(0xFF101014), 0.76f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = fluidSheetTopRadius(), topEnd = fluidSheetTopRadius()),
        containerColor = bg,
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(fluidTagShape())
                    .background(Color.White.copy(alpha = 0.35f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text(
                    text = stringResource(R.string.music_fx_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }

            // Active network streaming quality readout (configured in Music Settings)
            val activeQuality = if (state.isOnWifi) {
                state.library.streamingQualityWifi
            } else {
                state.library.streamingQualityCellular
            }
            val qualityName = when (activeQuality) {
                StreamingQuality.LOW -> stringResource(R.string.music_quality_low)
                StreamingQuality.MEDIUM -> stringResource(R.string.music_quality_medium)
                StreamingQuality.HIGH -> stringResource(R.string.music_quality_high)
            }
            val networkTag = stringResource(
                if (state.isOnWifi) R.string.music_settings_quality_wifi else R.string.music_settings_quality_cellular,
            )
            val qualitySummary = buildString {
                append("$qualityName · $networkTag")
                if (state.library.streamWifiOnly) {
                    append(" · ${stringResource(R.string.music_tools_wifi_only)}")
                }
            }
            Surface(
                shape = if (isAppleFluid()) fluidCardShape() else RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${stringResource(R.string.music_quality_title)}: $qualitySummary",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                        if (state.audioOutputInfo.isNotBlank()) {
                            Text(
                                text = state.audioOutputInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Speed / pitch presets
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AudioFxPreset.entries.forEach { preset ->
                    val labelRes = when (preset) {
                        AudioFxPreset.NORMAL -> R.string.music_speed_normal
                        AudioFxPreset.SLOWED -> R.string.music_speed_slowed
                        AudioFxPreset.SPED_UP -> R.string.music_speed_spedup
                        AudioFxPreset.NIGHTCORE -> R.string.music_speed_nightcore
                        AudioFxPreset.DAYCORE -> R.string.music_speed_daycore
                    }
                    TonalPillChip(
                        label = stringResource(labelRes),
                        active = state.fxPreset == preset,
                        onClick = { vm.setFxPreset(preset) },
                        testTag = "music_fx_preset_${preset.name.lowercase()}",
                    )
                }
            }

            // Equalizer
            FxSwitchRow(
                label = stringResource(R.string.music_eq_enable),
                checked = state.eqEnabled,
                onCheckedChange = vm::setEqEnabled,
                testTag = "music_eq_enable_switch",
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EqPreset.entries.forEach { preset ->
                    val labelRes = when (preset) {
                        EqPreset.FLAT -> R.string.music_eq_flat
                        EqPreset.BASS_BOOST -> R.string.music_eq_bass
                        EqPreset.VOCAL -> R.string.music_eq_vocal
                        EqPreset.POP -> R.string.music_eq_pop
                        EqPreset.ROCK -> R.string.music_eq_rock
                        EqPreset.ELECTRONIC -> R.string.music_eq_electronic
                    }
                    TonalPillChip(
                        label = stringResource(labelRes),
                        active = state.eqEnabled && state.eqPreset == preset,
                        onClick = { vm.setEqPreset(preset) },
                        testTag = "music_eq_preset_${preset.name.lowercase()}",
                    )
                }
            }

            state.eqBandLevels.forEachIndexed { idx, gain ->
                val freq = state.eqBandFreqsHz.getOrElse(idx) { 0 }
                val freqLabel = if (freq >= 1000) "${freq / 1000} kHz" else "$freq Hz"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = freqLabel,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.width(52.dp),
                    )
                    Slider(
                        value = gain.toFloat(),
                        onValueChange = { vm.setEqBandLevel(idx, it.roundToInt()) },
                        valueRange = -12f..12f,
                        enabled = state.eqEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.20f),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = String.format(Locale.US, "%+d", gain),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.width(28.dp),
                        textAlign = TextAlign.End,
                    )
                }
            }

            Text(
                text = "${stringResource(R.string.music_bass_boost)}: ${state.bassBoostStrength / 10}%",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.75f),
            )
            Slider(
                value = state.bassBoostStrength.toFloat(),
                onValueChange = { vm.setBassBoost(it.roundToInt()) },
                valueRange = 0f..1000f,
                enabled = state.eqEnabled,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.20f),
                ),
            )

            // Stereo L/R Balance (pure-Kotlin StereoBalanceAudioProcessor)
            val balPct = (state.stereoBalance * 100f).roundToInt()
            val balLabel = when {
                balPct < 0 -> stringResource(R.string.music_playback_balance_left, -balPct)
                balPct > 0 -> stringResource(R.string.music_playback_balance_right, balPct)
                else -> stringResource(R.string.music_playback_balance_center)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${stringResource(R.string.music_playback_balance_title)}: $balLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.78f),
                )
                if (balPct != 0) {
                    Text(
                        text = stringResource(R.string.music_playback_balance_reset),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.library.disableBlendEffects) Color.White else palette.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { vm.setStereoBalance(0f) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("music_balance_reset_btn"),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.music_eq_balance_left_short),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.7f),
                )
                Slider(
                    value = state.stereoBalance,
                    onValueChange = { raw ->
                        val snapped = if (kotlin.math.abs(raw) < 0.05f) 0f else raw
                        vm.setStereoBalance(snapped)
                    },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.20f),
                    ),
                    modifier = Modifier.weight(1f).testTag("music_slider_stereo_balance"),
                )
                Text(
                    text = stringResource(R.string.music_eq_balance_right_short),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }

            FxSwitchRow(
                label = stringResource(R.string.music_playback_spatial_audio),
                checked = state.spatialAudioEnabled,
                onCheckedChange = vm::setSpatialAudioEnabled,
                testTag = "music_fx_spatial_audio_switch",
            )

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun FxSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF121215),
                checkedTrackColor = Color.White,
                uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SleepTimerBottomSheet(
    state: MusicUiState,
    vm: MusicViewModel,
    palette: ArtworkPalette,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bg = lerp(palette.deep, Color(0xFF101014), 0.76f)
    val presets = listOf(10, 15, 30, 45, 60, 90)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = fluidSheetTopRadius(), topEnd = fluidSheetTopRadius()),
        containerColor = bg,
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(fluidTagShape())
                    .background(Color.White.copy(alpha = 0.35f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text(
                    text = stringResource(R.string.music_sleep_timer),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            Text(
                text = stringResource(R.string.music_sleep_fade_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.60f),
                modifier = Modifier.padding(bottom = 6.dp),
            )
            SleepOptionRow(
                label = stringResource(R.string.music_sleep_off),
                selected = state.sleepTimerRemainingMs <= 0L && !state.sleepAtEndOfTrack,
                onClick = { vm.setSleepTimerMinutes(0); onDismiss() },
            )
            SleepOptionRow(
                label = stringResource(R.string.music_sleep_end_track),
                selected = state.sleepAtEndOfTrack,
                onClick = { vm.setSleepAtEndOfTrack(); onDismiss() },
            )
            presets.forEach { mins ->
                SleepOptionRow(
                    label = stringResource(R.string.music_sleep_minutes, mins),
                    selected = state.sleepTimerRemainingMs > 0L && state.sleepTimerPresetMinutes == mins,
                    onClick = { vm.setSleepTimerMinutes(mins); onDismiss() },
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SleepOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = Color.White)
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

internal fun formatAudioSpecLine(stats: StreamStats?, stereoLabel: String, monoLabel: String): String {
    if (stats == null) return ""
    val parts = mutableListOf<String>()
    val codecPretty = when {
        !stats.audioCodec.isNullOrBlank() -> stats.audioCodec.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }
        !stats.container.isNullOrBlank() -> stats.container
        else -> null
    }
    if (codecPretty != null && stats.sourceClient != "FAILED") parts.add(codecPretty)
    if (stats.sampleRateHz > 0) {
        parts.add(String.format(Locale.US, "%.1f kHz", stats.sampleRateHz / 1000f))
    }
    if (stats.bitrateKbps > 0) {
        parts.add("${stats.bitrateKbps} kbps")
    }
    when (stats.channels) {
        1 -> parts.add(monoLabel)
        2 -> parts.add(stereoLabel)
        else -> if (stats.channels > 2) parts.add("${stats.channels}ch")
    }
    return parts.joinToString(" · ")
}

/**
 * Kunci LazyColumn antrean yang stabil per kemunculan: videoId + nomor urut
 * kemunculan di dalam antrean. Kunci stabil melewati reorder (selama bukan
 * melewati kembarannya sendiri), sedangkan kunci berbasis index berubah dan
 * membuang komposisi item di tengah drag.
 */
internal fun queueItemKeys(queue: List<MusicTrack>): List<String> {
    val counts = mutableMapOf<String, Int>()
    return queue.map { item ->
        val occurrence = counts[item.videoId] ?: 0
        counts[item.videoId] = occurrence + 1
        "${item.videoId}#$occurrence"
    }
}


/**
 * Indeks baris lirik aktif buat [posMs] via binary search (lirik hasil parser selalu
 * terurut naik). indexOfLast linear per tick 250ms itu O(n) tiap frame dan terasa di
 * lirik ribuan baris; binary search cukup O(log n).
 */
internal fun activeLyricIndex(lines: List<LyricLine>, posMs: Long): Int {
    if (lines.isEmpty()) return 0
    var lo = 0
    var hi = lines.lastIndex
    var result = 0
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (lines[mid].timeMs <= posMs) {
            result = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return result
}

internal fun formatMusicTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

internal fun formatMusicBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
