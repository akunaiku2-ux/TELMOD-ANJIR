/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.example.R
import com.example.chat.YtmVoiceFocus
import com.example.ui.Formatters
import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultSheetTopRadius
import com.example.ui.components.vaultTagShape
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.ui.graphics.graphicsLayer
import java.io.File
import java.util.Base64
import java.util.Locale
import kotlinx.coroutines.delay
import vaultline.chat.ChatMessageRow
import vaultline.tl.ChatWaveform

// ---------------------------------------------------------------------------
// Import URI (Photo Picker / SAF) ke berkas cache lokal untuk diunggah.
// ---------------------------------------------------------------------------

data class PendingAttachment(
    val localPath: String,
    val displayName: String,
    val mimeType: String,
    val isPhoto: Boolean,
    val width: Int = 0,
    val height: Int = 0,
    val durationSec: Double = 0.0,
)

private fun mimeFromName(name: String): String {
    val lower = name.lowercase()
    return when {
        lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
        lower.endsWith(".png") -> "image/png"
        lower.endsWith(".webp") -> "image/webp"
        lower.endsWith(".gif") -> "image/gif"
        lower.endsWith(".mp4") -> "video/mp4"
        lower.endsWith(".mkv") -> "video/x-matroska"
        lower.endsWith(".mp3") -> "audio/mpeg"
        lower.endsWith(".ogg") -> "audio/ogg"
        lower.endsWith(".m4a") -> "audio/mp4"
        lower.endsWith(".pdf") -> "application/pdf"
        else -> "application/octet-stream"
    }
}

fun importUriToCacheFile(context: Context, uri: Uri): PendingAttachment? {
    val resolver = context.contentResolver
    var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) displayName = name
                }
            }
        }
    }
    val mime = runCatching { resolver.getType(uri) }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: mimeFromName(displayName)
    val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "file" }
    val dir = File(context.cacheDir, "chat-attach").apply { mkdirs() }
    val target = File(dir, System.currentTimeMillis().toString() + "-" + safeName)
    val copied = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        target.isFile && target.length() > 0L
    }.getOrDefault(false)
    if (!copied) return null
    var width = 0
    var height = 0
    var durationSec = 0.0
    runCatching {
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, uri)
        width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        durationSec = durMs / 1000.0
        retriever.release()
    }
    if (width <= 0 || height <= 0) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(target.absolutePath, bounds)
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                width = bounds.outWidth
                height = bounds.outHeight
            }
        }
    }
    return PendingAttachment(
        localPath = target.absolutePath,
        displayName = displayName,
        mimeType = mime,
        isPhoto = mime.startsWith("image/") || mime.startsWith("video/"),
        width = width,
        height = height,
        durationSec = durationSec,
    )
}

/**
 * Kompresi foto aman: decode ulang + encode JPEG (metadata EXIF/GPS ikut
 * terbuang karena hanya piksel yang ditulis), maks sisi terpanjang 1600px.
 */
fun compressImageAttachment(context: Context, att: PendingAttachment): PendingAttachment {
    if (!att.mimeType.startsWith("image/") || att.mimeType == "image/gif") return att
    val source = File(att.localPath)
    if (!source.isFile) return att
    val decoded = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / (sample * 2) >= 1600 && sample < 16) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(source.absolutePath, opts)
    }.getOrNull() ?: return att
    val scaled = if (maxOf(decoded.width, decoded.height) > 1600) {
        val ratio = 1600f / maxOf(decoded.width, decoded.height).toFloat()
        val nw = (decoded.width * ratio).toInt().coerceAtLeast(1)
        val nh = (decoded.height * ratio).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(decoded, nw, nh, true)
    } else {
        decoded
    }
    val dir = File(context.cacheDir, "chat-attach").apply { mkdirs() }
    val baseName = att.displayName.substringBeforeLast('.', "photo")
        .replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "photo" }
    val out = File(dir, "cmp-" + System.currentTimeMillis() + "-" + baseName + ".jpg")
    val ok = runCatching {
        out.outputStream().use { stream -> scaled.compress(Bitmap.CompressFormat.JPEG, 82, stream) }
    }.getOrDefault(false)
    if (scaled !== decoded) scaled.recycle()
    decoded.recycle()
    if (!ok || !out.isFile) return att
    return att.copy(
        localPath = out.absolutePath,
        displayName = baseName + ".jpg",
        mimeType = "image/jpeg",
        width = scaled.width,
        height = scaled.height,
    )
}

internal fun formatClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}

// ---------------------------------------------------------------------------
// Bubble media Stage 4
// ---------------------------------------------------------------------------

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun VoiceNoteBubble(
    row: ChatMessageRow,
    localPath: String?,
    downloadProgress: Float?,
    onEnsureDownload: () -> Unit,
) {
    val context = LocalContext.current
    var player by remember(row.msgId) { mutableStateOf<ExoPlayer?>(null) }
    var isPlaying by remember(row.msgId) { mutableStateOf(false) }
    var positionMs by remember(row.msgId) { mutableLongStateOf(0L) }
    var durationMs by remember(row.msgId) { mutableLongStateOf(0L) }
    var speedIndex by remember(row.msgId) { mutableIntStateOf(0) }
    var ytmWasPlaying by remember(row.msgId) { mutableStateOf(false) }
    val speeds = remember { floatArrayOf(1f, 1.5f, 2f) }
    val waveformBars = remember(row.docWaveformB64) {
        val bytes = row.docWaveformB64?.takeIf { it.isNotBlank() }?.let { encoded ->
            runCatching { Base64.getDecoder().decode(encoded) }.getOrNull()
        }
        if (bytes != null && bytes.isNotEmpty()) {
            ChatWaveform.bucketize(ChatWaveform.unpack(bytes), 28)
        } else {
            List(28) { 0 }
        }
    }
    DisposableEffect(localPath) {
        val exo = if (localPath != null) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(File(localPath))))
                prepare()
            }
        } else {
            null
        }
        player = exo
        onDispose {
            exo?.release()
            player = null
            if (ytmWasPlaying) {
                YtmVoiceFocus.restoreAfterVoiceNote(true)
                ytmWasPlaying = false
            }
        }
    }
    LaunchedEffect(player, isPlaying) {
        val exo = player ?: return@LaunchedEffect
        while (true) {
            positionMs = exo.currentPosition.coerceAtLeast(0L)
            val dur = exo.duration
            if (dur > 0L) durationMs = dur
            if (!isPlaying && exo.playbackState == Player.STATE_ENDED) {
                isPlaying = false
                break
            }
            delay(200L)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val exo = player
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            when {
                exo != null -> IconButton(
                    onClick = {
                        if (isPlaying) {
                            exo.pause()
                            isPlaying = false
                            if (ytmWasPlaying) {
                                YtmVoiceFocus.restoreAfterVoiceNote(true)
                                ytmWasPlaying = false
                            }
                        } else {
                            ytmWasPlaying = YtmVoiceFocus.pauseForVoiceNote()
                            exo.setPlaybackSpeed(speeds[speedIndex])
                            exo.play()
                            isPlaying = true
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.chat_s4_pause else R.string.chat_s4_play,
                        ),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                downloadProgress != null -> CircularProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.size(26.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f),
                )
                else -> IconButton(
                    onClick = onEnsureDownload,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = stringResource(R.string.chat_s4_download),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            var boxWidthPx by remember(row.msgId) { mutableIntStateOf(1) }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .onSizeChanged { boxWidthPx = it.width.coerceAtLeast(1) }
                    .pointerInput(durationMs) {
                        detectTapGestures { tap ->
                            val exoNow = player
                            if (exoNow != null && durationMs > 0L) {
                                val fraction = (tap.x / boxWidthPx.toFloat()).coerceIn(0f, 1f)
                                exoNow.seekTo((fraction * durationMs.toFloat()).toLong())
                                positionMs = exoNow.currentPosition
                            }
                        }
                    },
            ) {
                val playedBars = if (durationMs > 0L) {
                    (positionMs.toFloat() / durationMs.toFloat() * waveformBars.size).toInt()
                        .coerceIn(0, waveformBars.size)
                } else {
                    0
                }
                waveformBars.forEachIndexed { index, sample ->
                    val barHeight = (3 + sample * 1).dp
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(barHeight.coerceAtLeast(3.dp))
                            .clip(CircleShape)
                            .background(
                                if (index < playedBars && player != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            ),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = buildString {
                        append(formatClock(positionMs))
                        append(" / ")
                        append(formatClock(durationMs))
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.chat_s4_speed) + " " +
                        when (speeds[speedIndex]) {
                            1.5f -> "1.5x"
                            2f -> "2x"
                            else -> "1x"
                        },
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable {
                            speedIndex = (speedIndex + 1) % speeds.size
                            player?.setPlaybackSpeed(speeds[speedIndex])
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun VideoNoteBubble(
    row: ChatMessageRow,
    localPath: String?,
    downloadProgress: Float?,
    onEnsureDownload: () -> Unit,
    onOpenViewer: (File) -> Unit,
) {
    val context = LocalContext.current
    var player by remember(row.msgId) { mutableStateOf<ExoPlayer?>(null) }
    var isPlaying by remember(row.msgId) { mutableStateOf(false) }
    var isMuted by remember(row.msgId) { mutableStateOf(true) }
    DisposableEffect(localPath) {
        val exo = if (localPath != null) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(File(localPath))))
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                prepare()
            }
        } else {
            null
        }
        player = exo
        onDispose {
            exo?.release()
            player = null
        }
    }
    Box(
        modifier = Modifier
            .size(168.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        val exo = player
        if (exo != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exo
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clickable {
                        if (isPlaying) {
                            exo.pause()
                            isPlaying = false
                        } else {
                            exo.play()
                            isPlaying = true
                        }
                    },
            )
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable {
                            isMuted = !isMuted
                            exo.volume = if (isMuted) 0f else 1f
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = stringResource(R.string.chat_s4_video_note),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (!isPlaying) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = stringResource(R.string.chat_s4_play),
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (downloadProgress != null) {
                    CircularProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.size(40.dp),
                    )
                } else {
                    IconButton(
                        onClick = onEnsureDownload,
                        modifier = Modifier.size(52.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = stringResource(R.string.chat_s4_download),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.chat_s4_video_note),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.chat_s4_download),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onEnsureDownload)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
internal fun ImageMediaBubble(
    row: ChatMessageRow,
    localPath: String?,
    downloadProgress: Float?,
    isSticker: Boolean,
    isGif: Boolean,
    onEnsureDownload: () -> Unit,
    onOpenViewer: (File) -> Unit,
) {
    val ratio = remember(row.photoWidth, row.photoHeight) {
        if (row.photoWidth > 0 && row.photoHeight > 0) {
            row.photoWidth.toFloat() / row.photoHeight.toFloat()
        } else {
            1.5f
        }
    }
    val file = localPath?.let { File(it) }
    Box(
        modifier = Modifier
            .then(
                if (isSticker) {
                    Modifier.size(160.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio.coerceIn(0.5f, 2.2f))
                        .heightIn(max = 360.dp)
                },
            )
            .clip(vaultCardShape())
            .background(
                if (isSticker) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (file != null && file.isFile) {
            AsyncImage(
                model = file,
                contentDescription = stringResource(mediaLabelRes(row.mediaKind)),
                contentScale = if (isSticker) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenViewer(file) },
            )
            if (isGif) {
                Surface(
                    shape = vaultTagShape(),
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp),
                ) {
                    Text(
                        text = "GIF",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onEnsureDownload)
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                if (downloadProgress != null) {
                    CircularProgressIndicator(progress = { downloadProgress }, modifier = Modifier.size(36.dp))
                } else {
                    Icon(
                        imageVector = if (isSticker) Icons.Outlined.GraphicEq else Icons.Outlined.Image,
                        contentDescription = stringResource(mediaLabelRes(row.mediaKind)),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.chat_s4_download),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

internal fun openFileExternally(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, context.contentResolver.getType(uri) ?: "application/octet-stream")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}

@Composable
internal fun mediaKindLabelText(row: ChatMessageRow): String = stringResource(mediaLabelRes(row.mediaKind))

internal fun formatMediaSize(bytes: Long, locale: Locale): String = Formatters.formatBytes(bytes, locale)

// ---------------------------------------------------------------------------
// Viewer media layar penuh (in-app): gambar/video/audio/dokumen.
// ---------------------------------------------------------------------------

@kotlin.OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
@androidx.compose.runtime.Composable
fun ChatMediaViewerDialog(
    file: File,
    kind: String,
    displayName: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales.get(0)
    val normalizedKind = kind.lowercase()
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.chat_s4_attach_close),
                            tint = Color.White,
                        )
                    }
                }
                when (normalizedKind) {
                    "photo", "gif", "sticker" -> {
                        var scale by remember(file) { mutableFloatStateOf(1f) }
                        var offX by remember(file) { mutableFloatStateOf(0f) }
                        var offY by remember(file) { mutableFloatStateOf(0f) }
                        val state = androidx.compose.foundation.gestures.rememberTransformableState { zoom, pan, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            offX += pan.x
                            offY += pan.y
                        }
                        AsyncImage(
                            model = file,
                            contentDescription = displayName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(file) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            scale = 1f
                                            offX = 0f
                                            offY = 0f
                                        },
                                    )
                                }
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offX,
                                    translationY = offY,
                                )
                                .transformable(state),
                        )
                    }
                    "video", "video_note" -> {
                        val exo = remember(file) {
                            ExoPlayer.Builder(context).build().apply {
                                setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                                prepare()
                                playWhenReady = true
                            }
                        }
                        DisposableEffect(file) {
                            onDispose { exo.release() }
                        }
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exo
                                    useController = true
                                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    }
                    "audio", "voice" -> {
                        AudioViewerPlayer(file = file, displayName = displayName)
                    }
                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.InsertDriveFile,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(56.dp),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = Formatters.formatBytes(file.length(), locale),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = Color.White.copy(alpha = 0.7f),
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Surface(
                                shape = vaultControlShape(),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(vaultControlShape())
                                    .clickable { openFileExternally(context, file) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.chat_s4_open),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun AudioViewerPlayer(file: File, displayName: String) {
    val context = LocalContext.current
    val exo = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
        }
    }
    var isPlaying by remember(file) { mutableStateOf(false) }
    var positionMs by remember(file) { mutableLongStateOf(0L) }
    var durationMs by remember(file) { mutableLongStateOf(0L) }
    DisposableEffect(file) {
        onDispose { exo.release() }
    }
    LaunchedEffect(exo, isPlaying) {
        while (true) {
            positionMs = exo.currentPosition.coerceAtLeast(0L)
            val dur = exo.duration
            if (dur > 0L) durationMs = dur
            delay(250L)
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Mic,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = displayName,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    if (isPlaying) {
                        exo.pause()
                        isPlaying = false
                    } else {
                        exo.play()
                        isPlaying = true
                    }
                },
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.chat_s4_pause else R.string.chat_s4_play,
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = formatClock(positionMs) + " / " + formatClock(durationMs),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = Color.White,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Bar rekaman voice note (live, di composer)
// ---------------------------------------------------------------------------

@Composable
internal fun VoiceRecordingBar(
    peaks: List<Float>,
    elapsedMs: Long,
    paused: Boolean,
    isOpus: Boolean,
    onCancel: () -> Unit,
    onPauseToggle: () -> Unit,
    onSend: () -> Unit,
) {
    val bars = remember(peaks) {
        val window = peaks.takeLast(28)
        val normalized = window.map { (it * 31f).toInt().coerceIn(0, 31) }
        ChatWaveform.bucketize(normalized, 28)
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.chat_s4_voice_cancel),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.height(32.dp),
                ) {
                    bars.forEach { sample ->
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height((3 + sample).dp.coerceAtLeast(3.dp))
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatClock(elapsedMs),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.chat_s4_voice_recording),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (!isOpus) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.chat_s4_voice_fallback_aac),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            IconButton(onClick = onPauseToggle, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    contentDescription = stringResource(
                        if (paused) R.string.chat_s4_voice_resume else R.string.chat_s4_voice_pause,
                    ),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = stringResource(R.string.chat_s4_voice_send),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Sheet lampiran, pratinjau sebelum kirim, pemilih Vaultline, drawer GIF/stiker
// ---------------------------------------------------------------------------

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AttachmentPickerSheet(
    onPhotoVideo: () -> Unit,
    onDocument: () -> Unit,
    onVaultline: () -> Unit,
    onGifs: () -> Unit,
    onStickers: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.chat_s4_attach_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            AttachmentRow(
                icon = { tint -> Icon(Icons.Outlined.Image, null, tint = tint, modifier = Modifier.size(22.dp)) },
                label = stringResource(R.string.chat_s4_attach_photo_video),
                onClick = onPhotoVideo,
            )
            AttachmentRow(
                icon = { tint -> Icon(Icons.AutoMirrored.Outlined.InsertDriveFile, null, tint = tint, modifier = Modifier.size(22.dp)) },
                label = stringResource(R.string.chat_s4_attach_document),
                onClick = onDocument,
            )
            AttachmentRow(
                icon = { tint -> Icon(Icons.Outlined.Storage, null, tint = tint, modifier = Modifier.size(22.dp)) },
                label = stringResource(R.string.chat_s4_attach_vaultline),
                onClick = onVaultline,
            )
            AttachmentRow(
                icon = { tint -> Icon(Icons.Outlined.PlayCircleOutline, null, tint = tint, modifier = Modifier.size(22.dp)) },
                label = stringResource(R.string.chat_s4_attach_gif),
                onClick = onGifs,
            )
            AttachmentRow(
                icon = { tint -> Icon(Icons.Outlined.EmojiEmotions, null, tint = tint, modifier = Modifier.size(22.dp)) },
                label = stringResource(R.string.chat_s4_attach_stickers),
                onClick = onStickers,
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AttachmentRow(
    icon: @Composable (Color) -> Unit,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(vaultCardShape())
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .heightIn(min = 48.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            icon(MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AttachmentPreviewSheet(
    items: List<PendingAttachment>,
    onDismiss: () -> Unit,
    onRemove: (PendingAttachment) -> Unit,
    onSend: (items: List<PendingAttachment>, caption: String, compress: Boolean, spoiler: Boolean, forceFile: Boolean) -> Unit,
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var caption by remember { mutableStateOf("") }
    var compress by remember { mutableStateOf(false) }
    var spoiler by remember { mutableStateOf(false) }
    var forceFile by remember { mutableStateOf(false) }
    val hasPhoto = items.any { it.mimeType.startsWith("image/") }
    val hasDocument = items.any { !it.isPhoto }
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.chat_s4_preview_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.chat_s4_album_count, items.size),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(items, key = { it.localPath }) { att ->
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(vaultCardShape())
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        if (att.isPhoto && (att.mimeType.startsWith("image/"))) {
                            AsyncImage(
                                model = File(att.localPath),
                                contentDescription = att.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (att.mimeType.startsWith("video/")) {
                                        Icons.Outlined.Videocam
                                    } else {
                                        Icons.AutoMirrored.Outlined.InsertDriveFile
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .clickable { onRemove(att) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.chat_s4_preview_remove),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = att.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            androidx.compose.material3.OutlinedTextField(
                value = caption,
                onValueChange = { caption = it },
                placeholder = { Text(stringResource(R.string.chat_s4_preview_caption_hint)) },
                modifier = Modifier.fillMaxWidth(),
                shape = vaultControlShape(),
                maxLines = 4,
            )
            if (hasPhoto) {
                SheetSwitchRow(
                    checked = compress,
                    onCheckedChange = { compress = it },
                    title = stringResource(R.string.chat_s4_opt_compress),
                    subtitle = stringResource(R.string.chat_s4_opt_compress_desc),
                )
            }
            SheetSwitchRow(
                checked = spoiler,
                onCheckedChange = { spoiler = it },
                title = stringResource(R.string.chat_s4_opt_spoiler),
                subtitle = null,
            )
            if (hasDocument) {
                SheetSwitchRow(
                    checked = forceFile,
                    onCheckedChange = { forceFile = it },
                    title = stringResource(R.string.chat_s4_opt_force_file),
                    subtitle = null,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            androidx.compose.material3.Button(
                onClick = { onSend(items, caption, compress, spoiler, forceFile) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = vaultControlShape(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.chat_s4_send))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SheetSwitchRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    subtitle: String?,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(vaultCardShape())
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .heightIn(min = 48.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun VaultlinePickerSheet(
    files: List<vaultline.model.FileItem>,
    onPick: (vaultline.model.FileItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val locale = LocalConfiguration.current.locales.get(0)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.chat_s4_attach_vaultline),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            if (files.isEmpty()) {
                Text(
                    text = stringResource(R.string.chat_s4_vaultline_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                ) {
                    items(files, key = { it.id }) { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(vaultCardShape())
                                .clickable { onPick(item) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = if (item.mimeType.startsWith("image/")) {
                                    Icons.Outlined.Image
                                } else if (item.mimeType.startsWith("video/")) {
                                    Icons.Outlined.Videocam
                                } else {
                                    Icons.AutoMirrored.Outlined.InsertDriveFile
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = Formatters.formatBytes(item.sizeBytes, locale),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = stringResource(R.string.chat_s4_vaultline_send),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)
@Composable
internal fun GifDrawerSheet(
    gifs: List<vaultline.chat.ChatSavedGifRow>,
    onSend: (vaultline.chat.ChatSavedGifRow) -> Unit,
    onToggleSave: (vaultline.chat.ChatSavedGifRow) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.chat_s4_gifs_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            if (gifs.isEmpty()) {
                Text(
                    text = stringResource(R.string.chat_s4_gifs_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                ) {
                    items(gifs, key = { it.docId }) { gif ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(vaultCardShape())
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .combinedClickable(
                                    onClick = { onSend(gif) },
                                    onLongClick = { onToggleSave(gif) },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayCircleOutline,
                                    contentDescription = stringResource(R.string.chat_s4_gifs_title),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text(
                                    text = "GIF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun StickerDrawerSheet(
    sets: List<vaultline.chat.ChatStickerSetRow>,
    docsBySet: Map<Long, List<vaultline.tl.TgDocumentInfo>>,
    selectedSetId: Long?,
    onSelectSet: (vaultline.chat.ChatStickerSetRow) -> Unit,
    onSendDoc: (vaultline.tl.TgDocumentInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedDocs = selectedSetId?.let { docsBySet[it] }.orEmpty()
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.chat_s4_stickers_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            if (sets.isEmpty()) {
                Text(
                    text = stringResource(R.string.chat_s4_stickers_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(sets, key = { it.setId }) { set ->
                        Surface(
                            shape = vaultTagShape(),
                            color = if (set.setId == selectedSetId) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.clickable { onSelectSet(set) },
                        ) {
                            Text(
                                text = set.title.ifBlank { set.shortName },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (selectedDocs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.chat_s4_stickers_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                    ) {
                        items(selectedDocs, key = { it.id }) { doc ->
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(vaultCardShape())
                                    .clickable { onSendDoc(doc) },
                                contentAlignment = Alignment.Center,
                            ) {
                                val thumb = doc.strippedThumb
                                if (thumb != null && thumb.isNotEmpty()) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = doc.fileName ?: "",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.EmojiEmotions,
                                        contentDescription = doc.fileName ?: "",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.chat_s4_sticker_animated_static),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
