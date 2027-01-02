/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Komponen sheet & kartu pendukung tab Musik: MusicDetailBottomSheet ber-tema warna cover (lengkap deskripsi, batch tambah playlist, antrean play-all-next, rename/hapus untuk playlist akun YouTube Music maupun reorder/hapus untuk playlist lokal), MusicStatsSheet recap pemutaran, HeroFeaturedCard 3-warna, shimmer loading, dan baris item ber-menu.
 */

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.Formatters
import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultSheetShape
import com.example.ui.components.vaultSheetTopRadius
import com.example.ui.components.vaultTagShape
import com.example.ui.theme.MonoNumericStyle
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode

@Composable
internal fun musicKindLabel(kind: MusicItemKind): String = stringResource(
    when (kind) {
        MusicItemKind.SONG -> R.string.music_kind_song
        MusicItemKind.VIDEO -> R.string.music_kind_video
        MusicItemKind.ALBUM -> R.string.music_kind_album
        MusicItemKind.ARTIST -> R.string.music_kind_artist
        MusicItemKind.PLAYLIST -> R.string.music_kind_playlist
    },
)

@Composable
internal fun FeedShimmerPlaceholder() {
    val transition = rememberInfiniteTransition(label = "music_shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart,
        ),
        label = "shimmer_x",
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift, 0f),
        end = Offset(shift + 320f, 120f),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(vaultSheetShape())
                .background(brush),
        )
        Box(
            modifier = Modifier
                .width(160.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(brush),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .clip(vaultCardShape())
                            .background(brush),
                    )
                    Box(
                        modifier = Modifier
                            .width(110.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush),
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(brush),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .width(190.dp)
                                .height(14.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(brush),
                        )
                        Box(
                            modifier = Modifier
                                .width(120.dp)
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(brush),
                        )
                    }
                }
            }
        }
    }
}

private fun calmHeroColor(raw: Color, floorColor: Color): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(raw.toArgb(), hsv)
    hsv[1] = hsv[1].coerceAtMost(0.38f)
    hsv[2] = hsv[2].coerceAtMost(0.36f)
    return lerp(Color(AndroidColor.HSVToColor(hsv)), floorColor, 0.38f)
}

@Composable
internal fun HeroFeaturedCard(
    item: MusicBrowseItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var palette by remember(item.thumbnailUrl) { mutableStateOf(ArtworkPalette()) }
    LaunchedEffect(item.thumbnailUrl) {
        palette = MusicArtworkLoader.loadPalette(context.cacheDir, item.thumbnailUrl)
    }
    val matteFloor = lerp(Color(0xFF141416), MaterialTheme.colorScheme.primary, 0.16f)
    val gradStart = calmHeroColor(lerp(palette.dominant, palette.deep, 0.16f), matteFloor)
    val gradMid = calmHeroColor(lerp(palette.secondColor, palette.accent, 0.18f), matteFloor)
    val gradEnd = calmHeroColor(palette.deep, matteFloor)

    Surface(
        shape = vaultSheetShape(),
        color = gradEnd,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(vaultSheetShape())
            .clickable(onClick = onClick)
            .testTag("music_hero_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(gradStart, gradMid, gradEnd),
                    ),
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MusicArtwork(
                    url = item.thumbnailUrl,
                    contentDescription = item.title,
                    modifier = Modifier
                        .size(118.dp)
                        .clip(vaultCardShape()),
                    iconSize = 36.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Pill gelap translusen: label jenis selalu terbaca di gradien artwork apa pun
                    // (pengganti teks aksen yang bisa merah-di-atas-merah).
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.32f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = musicKindLabel(item.kind),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.subtitle.isNotBlank()) {
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.music_play_all),
                        tint = gradEnd,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun MusicCarouselCard(
    item: MusicBrowseItem,
    onClick: () -> Unit,
    onDarkBackground: Boolean = false,
) {
    val isArtist = item.kind == MusicItemKind.ARTIST
    val titleColor = if (onDarkBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (onDarkBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .width(152.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(152.dp)) {
            MusicArtwork(
                url = item.thumbnailUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(if (isArtist) CircleShape else vaultCardShape()),
                iconSize = 36.dp,
            )
            if (!isArtist) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = titleColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
        )
        if (item.subtitle.isNotBlank() && !isArtist) {
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
internal fun MusicBrowseRow(
    item: MusicBrowseItem,
    onClick: () -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddQueue: (MusicTrack) -> Unit,
    onAddPlaylist: (MusicTrack) -> Unit,
    onDownloadOffline: (MusicTrack) -> Unit,
    onDarkBackground: Boolean = false,
    trailingExtra: (@Composable () -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val track = item.track
    val titleColor = if (onDarkBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (onDarkBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicArtwork(
            url = item.thumbnailUrl,
            contentDescription = item.title,
            modifier = Modifier
                .size(52.dp)
                .clip(if (item.kind == MusicItemKind.ARTIST) CircleShape else RoundedCornerShape(10.dp)),
            iconSize = 20.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        trailingExtra?.invoke()
        if (track != null) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.music_action_more),
                        tint = subColor,
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_play_next)) },
                        onClick = {
                            menuExpanded = false
                            onPlayNext(track)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_add_to_queue)) },
                        onClick = {
                            menuExpanded = false
                            onAddQueue(track)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_add_to_playlist)) },
                        onClick = {
                            menuExpanded = false
                            onAddPlaylist(track)
                        },
                    )
                    if (track.localUri == null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.music_offline_badge)) },
                            onClick = {
                                menuExpanded = false
                                onDownloadOffline(track)
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MusicDetailBottomSheet(
    detail: MusicBrowseDetail,
    isLoading: Boolean,
    isLoadingMore: Boolean = false,
    error: String?,
    fullscreenAlbumCover: Boolean = false,
    onDismiss: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onPlayAllNext: () -> Unit = {},
    onAddAllPlaylist: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onPlayTrack: (MusicTrack) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddQueue: (MusicTrack) -> Unit,
    onAddPlaylist: (MusicTrack) -> Unit,
    onDownloadOffline: (MusicTrack) -> Unit,
    onItemClick: ((MusicBrowseItem) -> Unit)? = null,
    onRemoveFromLocalPlaylist: ((playlistId: String, videoId: String) -> Unit)? = null,
    onMoveLocalTrack: ((playlistId: String, from: Int, to: Int) -> Unit)? = null,
    onMoveAccountTrack: ((playlistId: String, from: Int, to: Int) -> Unit)? = null,
    onRenameAccountPlaylist: ((playlistId: String, currentTitle: String) -> Unit)? = null,
    onDeleteAccountPlaylist: ((playlistId: String) -> Unit)? = null,
    onRemoveFromAccountPlaylist: ((playlistId: String, videoId: String, setVideoId: String?) -> Unit)? = null,
) {
    val context = LocalContext.current
    val thumbUrl = detail.thumbnailUrl ?: detail.tracks.firstOrNull()?.thumbnailUrl
    // Palet lama dipertahankan selama palet baru dimuat: reset ke default tiap ganti
    // thumb_url bikin background sheet berkedip warna bawaan di setiap detail baru.
    var palette by remember { mutableStateOf(ArtworkPalette()) }
    LaunchedEffect(thumbUrl) {
        palette = MusicArtworkLoader.loadPalette(context.cacheDir, thumbUrl)
    }
    val sheetBg = lerp(palette.deep, palette.dominant, 0.24f)
    val localPid = detail.localPlaylistId

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
        sheetMaxWidth = Dp.Unspecified,
        containerColor = sheetBg,
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (fullscreenAlbumCover && !thumbUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(vaultCardShape()),
                ) {
                    MusicArtwork(
                        url = thumbUrl,
                        contentDescription = detail.title,
                        modifier = Modifier.fillMaxSize(),
                        iconSize = 48.dp,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Color.White,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                                ),
                            )
                            .padding(14.dp),
                    ) {
                        Text(
                            text = musicKindLabel(detail.kind),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            detail.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (detail.subtitle.isNotBlank()) {
                            Text(
                                detail.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MusicArtwork(
                        url = thumbUrl,
                        contentDescription = detail.title,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(vaultSheetShape()),
                        iconSize = 28.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = musicKindLabel(detail.kind),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            detail.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (detail.subtitle.isNotBlank()) {
                            Text(
                                detail.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Color.White,
                        )
                    }
                }
            }

            if (!detail.description.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.music_detail_description_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = detail.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (detail.tracks.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onPlayAll,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.deep),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("music_detail_play_all"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.music_play_all), fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = onShuffle,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("music_detail_shuffle"),
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.music_shuffle))
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TextButton(
                        onClick = onPlayAllNext,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("music_detail_play_all_next"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.music_detail_play_next_all), color = Color.White.copy(alpha = 0.88f))
                    }
                    TextButton(
                        onClick = onAddAllPlaylist,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("music_detail_add_all_playlist"),
                    ) {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.music_detail_add_all_playlist), color = Color.White.copy(alpha = 0.88f))
                    }
                    if (detail.isOwnedAccountPlaylist && onRenameAccountPlaylist != null) {
                        TextButton(
                            onClick = { onRenameAccountPlaylist(detail.browseId, detail.title) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_detail_rename_account_playlist"),
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.music_action_rename), color = Color.White.copy(alpha = 0.88f))
                        }
                    }
                    if (detail.isOwnedAccountPlaylist && onDeleteAccountPlaylist != null) {
                        TextButton(
                            onClick = { onDeleteAccountPlaylist(detail.browseId) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_detail_delete_account_playlist"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color(0xFFFFB4AB), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_delete), color = Color(0xFFFFB4AB))
                        }
                    }
                }
            } else if (detail.isOwnedAccountPlaylist) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (onRenameAccountPlaylist != null) {
                        TextButton(
                            onClick = { onRenameAccountPlaylist(detail.browseId, detail.title) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_detail_rename_account_playlist"),
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.music_action_rename), color = Color.White.copy(alpha = 0.88f))
                        }
                    }
                    if (onDeleteAccountPlaylist != null) {
                        TextButton(
                            onClick = { onDeleteAccountPlaylist(detail.browseId) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_detail_delete_account_playlist"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color(0xFFFFB4AB), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_delete), color = Color(0xFFFFB4AB))
                        }
                    }
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.accent)
                }
            } else if (error != null) {
                Text(error, color = Color(0xFFFFB4AB), style = MaterialTheme.typography.bodySmall)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(detail.tracks, key = { idx, t -> "${t.videoId}_$idx" }) { idx, track ->
                        MusicBrowseRow(
                            item = MusicBrowseItem(
                                id = track.videoId,
                                title = track.title,
                                subtitle = listOfNotNull(track.artist.takeIf { it.isNotBlank() }, track.durationText).joinToString(" · "),
                                thumbnailUrl = track.thumbnailUrl,
                                kind = MusicItemKind.SONG,
                                track = track,
                            ),
                            onClick = { onPlayTrack(track) },
                            onPlayNext = onPlayNext,
                            onAddQueue = onAddQueue,
                            onAddPlaylist = onAddPlaylist,
                            onDownloadOffline = onDownloadOffline,
                            onDarkBackground = true,
                            trailingExtra = if (detail.isLocalPlaylist && localPid != null) {
                                {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (onMoveLocalTrack != null && idx > 0) {
                                            IconButton(onClick = { onMoveLocalTrack(localPid, idx, idx - 1) }) {
                                                Icon(
                                                    Icons.Rounded.KeyboardArrowUp,
                                                    contentDescription = stringResource(R.string.music_playlist_move_up),
                                                    tint = Color.White.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        if (onMoveLocalTrack != null && idx < detail.tracks.lastIndex) {
                                            IconButton(onClick = { onMoveLocalTrack(localPid, idx, idx + 1) }) {
                                                Icon(
                                                    Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = stringResource(R.string.music_playlist_move_down),
                                                    tint = Color.White.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        if (onRemoveFromLocalPlaylist != null) {
                                            IconButton(onClick = { onRemoveFromLocalPlaylist(localPid, track.videoId) }) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = stringResource(R.string.music_action_remove),
                                                    tint = Color.White.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (detail.isOwnedAccountPlaylist && (onMoveAccountTrack != null || onRemoveFromAccountPlaylist != null)) {
                                {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (onMoveAccountTrack != null && idx > 0) {
                                            IconButton(onClick = { onMoveAccountTrack(detail.browseId, idx, idx - 1) }) {
                                                Icon(
                                                    Icons.Rounded.KeyboardArrowUp,
                                                    contentDescription = stringResource(R.string.music_playlist_move_up),
                                                    tint = Color.White.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        if (onMoveAccountTrack != null && idx < detail.tracks.lastIndex) {
                                            IconButton(onClick = { onMoveAccountTrack(detail.browseId, idx, idx + 1) }) {
                                                Icon(
                                                    Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = stringResource(R.string.music_playlist_move_down),
                                                    tint = Color.White.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        if (onRemoveFromAccountPlaylist != null) {
                                            IconButton(
                                                onClick = {
                                                    onRemoveFromAccountPlaylist(detail.browseId, track.videoId, track.setVideoId)
                                                },
                                            ) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = stringResource(R.string.music_action_remove),
                                                    tint = Color.White.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                    if (detail.shelves.isNotEmpty() && onItemClick != null) {
                        itemsIndexed(detail.shelves, key = { sIdx, s -> "dshelf_${s.title}_$sIdx" }) { _, shelf ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = shelf.title.ifBlank { stringResource(R.string.music_detail_more_from) },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(shelf.items, key = { "dsi_${it.kind}_${it.id}" }) { shelfItem ->
                                        MusicCarouselCard(
                                            item = shelfItem,
                                            onClick = { onItemClick(shelfItem) },
                                            onDarkBackground = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (!detail.continuation.isNullOrBlank()) {
                        item(key = "detail_load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isLoadingMore) {
                                    CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(24.dp))
                                } else {
                                    TextButton(
                                        onClick = onLoadMore,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text(stringResource(R.string.music_action_load_more), color = palette.accent, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MusicStatsSheet(
    library: MusicLibrarySnapshot,
    onDismiss: () -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
) {
    val allKnownTracks = remember(library.history, library.likedTracks, library.playlists, library.syncedHistory, library.offlineTrackMetas) {
        (library.history + library.likedTracks + library.syncedHistory + library.offlineTrackMetas.values + library.playlists.flatMap { it.tracks })
            .distinctBy { it.videoId }
    }
    val trackMap = remember(allKnownTracks) { allKnownTracks.associateBy { it.videoId } }
    val totalPlays = remember(library.playCounts) { library.playCounts.values.sum() }
    val uniqueTracks = library.playCounts.size

    val topSongs = remember(library.playCounts, trackMap) {
        library.playCounts.entries
            .sortedByDescending { it.value }
            .mapNotNull { (id, count) -> trackMap[id]?.let { it to count } }
            .take(10)
    }
    val maxSongPlays = remember(topSongs) { topSongs.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1 }
    val estimatedListenMs = remember(library.playCounts, trackMap) {
        library.playCounts.entries.sumOf { (id, count) ->
            val dur = trackMap[id]?.durationMs ?: 0L
            dur.coerceAtLeast(0L) * count.coerceAtLeast(0)
        }
    }
    val topArtists = remember(library.playCounts, trackMap) {
        val counts = mutableMapOf<String, Int>()
        library.playCounts.forEach { (id, c) ->
            val artist = trackMap[id]?.artist?.takeIf { it.isNotBlank() } ?: return@forEach
            counts[artist] = (counts[artist] ?: 0) + c
        }
        counts.entries.sortedByDescending { it.value }.take(8)
    }
    val topTrackList = remember(topSongs) { topSongs.map { it.first } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
        sheetMaxWidth = Dp.Unspecified,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = stringResource(R.string.music_stats_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            if (totalPlays == 0) {
                Surface(
                    shape = vaultCardShape(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.music_stats_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = vaultCardShape(),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "$totalPlays",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.music_stats_total_plays),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = vaultCardShape(),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "$uniqueTracks",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.music_stats_unique_tracks),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (estimatedListenMs > 0L) {
                        Surface(
                            shape = vaultCardShape(),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = Formatters.formatDuration(estimatedListenMs),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                Text(
                                    text = stringResource(R.string.music_stats_est_time),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    if (topSongs.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.music_stats_top_songs),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        itemsIndexed(topSongs, key = { _, pair -> "stat_song_${pair.first.videoId}" }) { idx, (track, count) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .clickable {
                                        onPlayTrack(track, topTrackList)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MonoNumericStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(22.dp),
                                    textAlign = TextAlign.Center,
                                )
                                MusicArtwork(
                                    url = track.thumbnailUrl,
                                    contentDescription = track.title,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    iconSize = 18.dp,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(track.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(vaultTagShape())
                                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((count.toFloat() / maxSongPlays.toFloat()).coerceIn(0.06f, 1f))
                                                .height(4.dp)
                                                .clip(vaultTagShape())
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.music_stats_plays, count),
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (topArtists.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.music_stats_top_artists),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(topArtists, key = { it.key }) { (artist, count) ->
                                    Surface(
                                        shape = vaultControlShape(),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(artist, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "· $count",
                                                style = MonoNumericStyle,
                                                color = MaterialTheme.colorScheme.primary,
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
    }
}
