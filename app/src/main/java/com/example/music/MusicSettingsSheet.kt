/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Hub pengaturan utama YTM Client bergaya BitChord di atas komponen Vaultline M3 Expressive: dibungkus Dialog penuh ber-scrim dengan tumpukan pageBackStack biar gestur swipe back kiri/kanan balik mulus ke sub-menu sebelumnya, ScrollState per halaman di-hoist di luar AnimatedContent biar posisi scroll ROOT nggak reset pas balik dari sub-menu, plus pencarian real-time yang di-memoize.
 */

import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultSheetTopRadius
import com.example.ui.components.vaultTagShape
import android.os.SystemClock
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.components.GestureMath
import com.example.ui.components.SectionHeader
import com.example.ui.components.SwipeReleaseOutcome
import com.example.ui.components.VaultHaptics
import com.example.ui.components.VaultlineSegmentedColumn
import com.example.ui.components.VaultlineSegmentedItem
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class MusicSettingsPage {
    ROOT,
    PLAYBACK,
    APPEARANCE,
    LOCK_SCREEN,
    CONTENT,
    LOCAL,
    NETWORK,
    BACKUP,
}

private data class SettingsSearchEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val targetPage: MusicSettingsPage?,
    val openEq: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicSettingsSheet(
    state: MusicUiState,
    vm: MusicViewModel,
    onDismiss: () -> Unit,
    onOpenAudioFx: () -> Unit,
) {
    var activePage by remember { mutableStateOf(MusicSettingsPage.ROOT) }
    val pageBackStack = remember { mutableStateListOf<MusicSettingsPage>() }
    var navigatingForward by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var showWifiQualityDialog by remember { mutableStateOf(false) }
    var showCellularQualityDialog by remember { mutableStateOf(false) }

    fun navigateToPage(dest: MusicSettingsPage) {
        if (dest == activePage) return
        pageBackStack.add(activePage)
        navigatingForward = true
        activePage = dest
    }

    fun popOrDismiss() {
        when {
            showWifiQualityDialog -> showWifiQualityDialog = false
            showCellularQualityDialog -> showCellularQualityDialog = false
            pageBackStack.isNotEmpty() -> {
                navigatingForward = false
                activePage = pageBackStack.removeAt(pageBackStack.lastIndex)
            }
            activePage != MusicSettingsPage.ROOT -> {
                navigatingForward = false
                activePage = MusicSettingsPage.ROOT
            }
            else -> onDismiss()
        }
    }

    val hostContext = LocalContext.current
    val hostConfig = LocalConfiguration.current
    val hostResources = LocalResources.current
    val hostView = LocalView.current
    val sheetScope = rememberCoroutineScope()
    val reducedMotion = state.library.reduceAnimation || rememberReducedMotion()
    val dismissThresholdPx = with(LocalDensity.current) { 88.dp.toPx() }
    val rubberExtentPx = with(LocalDensity.current) { 32.dp.toPx() }
    val sheetOffsetY = remember { Animatable(0f) }
    val backProgressAnim = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = ::popOrDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        CompositionLocalProvider(
            LocalContext provides hostContext,
            LocalConfiguration provides hostConfig,
            LocalResources provides hostResources,
        ) {
            PredictiveBackHandler(enabled = true) { backEvents ->
                try {
                    backEvents.collect { event ->
                        backProgressAnim.snapTo(event.progress)
                    }
                    backProgressAnim.snapTo(0f)
                    popOrDismiss()
                } catch (e: CancellationException) {
                    sheetScope.launch {
                        if (reducedMotion) {
                            backProgressAnim.snapTo(0f)
                        } else {
                            backProgressAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = VaultlineMotion.snappySpring(),
                                initialVelocity = backProgressAnim.velocity,
                            )
                        }
                    }
                    throw e
                }
            }

            val qualityLowLabel = stringResource(R.string.music_settings_quality_low)
            val qualityMedLabel = stringResource(R.string.music_settings_quality_medium)
            val qualityHighLabel = stringResource(R.string.music_settings_quality_high)
            val qualityOptions = remember(qualityLowLabel, qualityMedLabel, qualityHighLabel) {
                listOf(
                    PickerChoice(StreamingQuality.LOW, qualityLowLabel, testTag = "music_quality_low"),
                    PickerChoice(StreamingQuality.MEDIUM, qualityMedLabel, testTag = "music_quality_medium"),
                    PickerChoice(StreamingQuality.HIGH, qualityHighLabel, testTag = "music_quality_high"),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val dragFrac = (sheetOffsetY.value / (dismissThresholdPx * 3.5f)).coerceIn(0f, 1f)
                        val backFrac = backProgressAnim.value.coerceIn(0f, 1f)
                        alpha = 1f - maxOf(dragFrac * 0.72f, backFrac * 0.35f)
                    }
                    .background(Color.Black.copy(alpha = 0.56f))
                    .statusBarsPadding()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
                    color = MaterialTheme.colorScheme.background,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .fillMaxHeight(0.94f)
                        .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                        .graphicsLayer {
                            val p = backProgressAnim.value.coerceIn(0f, 1f)
                            translationY = sheetOffsetY.value
                            scaleX = 1f - 0.04f * p
                            scaleY = 1f - 0.04f * p
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .imePadding(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onDismiss)
                                .pointerInput(dismissThresholdPx, reducedMotion) {
                                    val tracker = VelocityTracker()
                                    var lastMoveMs = 0L
                                    var rawY = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            tracker.resetTracking()
                                            lastMoveMs = SystemClock.uptimeMillis()
                                            rawY = 0f
                                            sheetScope.launch { sheetOffsetY.stop() }
                                        },
                                        onDragCancel = {
                                            sheetScope.launch {
                                                if (reducedMotion) sheetOffsetY.snapTo(0f)
                                                else sheetOffsetY.animateTo(0f, VaultlineMotion.snappySpring())
                                            }
                                        },
                                        onDragEnd = {
                                            val vy = tracker.calculateVelocity().y
                                            val idleMs = (SystemClock.uptimeMillis() - lastMoveMs).coerceAtLeast(0L)
                                            val effectiveVy = GestureMath.effectiveReleaseVelocity(vy, idleMs)
                                            val outcome = GestureMath.resolveReleaseAction(
                                                offsetPx = rawY,
                                                rawVelocityPxPerSec = vy,
                                                timeSinceLastMoveMs = idleMs,
                                                distanceThresholdPx = dismissThresholdPx,
                                                velocityThresholdPxPerSec = 900f,
                                                flickBackThresholdPxPerSec = 480f,
                                            )
                                            if (outcome == SwipeReleaseOutcome.COMMIT_POSITIVE) {
                                                VaultHaptics.confirm(hostView, state.library.hapticFeedbackEnabled)
                                                if (reducedMotion || sheetHeightPx <= 0f) {
                                                    onDismiss()
                                                } else {
                                                    sheetScope.launch {
                                                        sheetOffsetY.animateTo(
                                                            targetValue = sheetHeightPx,
                                                            animationSpec = VaultlineMotion.snappySpring(),
                                                            initialVelocity = effectiveVy,
                                                        )
                                                        onDismiss()
                                                    }
                                                }
                                            } else {
                                                sheetScope.launch {
                                                    if (reducedMotion) {
                                                        sheetOffsetY.snapTo(0f)
                                                    } else {
                                                        sheetOffsetY.animateTo(
                                                            targetValue = 0f,
                                                            animationSpec = VaultlineMotion.snappySpring(),
                                                            initialVelocity = effectiveVy,
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            lastMoveMs = SystemClock.uptimeMillis()
                                            rawY += dragAmount
                                            val visualY = if (rawY < 0f) {
                                                GestureMath.rubberBand(rawY, rubberExtentPx, coefficient = 0.22f)
                                            } else {
                                                rawY
                                            }
                                            sheetScope.launch { sheetOffsetY.snapTo(visualY) }
                                        },
                                    )
                                }
                                .padding(top = 12.dp, bottom = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(vaultTagShape())
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            )
                        }

            val audioQualityLabel = hostResources.getString(R.string.music_settings_sec_audio_quality)
            val playbackLabel = hostResources.getString(R.string.music_settings_cat_playback)
            val appearanceLabel = hostResources.getString(R.string.music_settings_cat_appearance)
            val lockScreenLabel = hostResources.getString(R.string.music_settings_cat_lockscreen)
            val contentLabel = hostResources.getString(R.string.music_settings_cat_content)
            val localLabel = hostResources.getString(R.string.music_settings_cat_local)
            val networkLabel = hostResources.getString(R.string.music_settings_cat_network)
            val backupLabel = hostResources.getString(R.string.music_settings_cat_backup)
            val eqLabel = hostResources.getString(R.string.music_settings_cat_eq)

            val searchEntries = remember(hostResources, hostConfig) {
                listOf(
                    // Root: Audio Quality
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_direct_source),
                        audioQualityLabel,
                        Icons.Outlined.Speed,
                        MusicSettingsPage.ROOT,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_quality_wifi),
                        audioQualityLabel,
                        Icons.Outlined.Wifi,
                        MusicSettingsPage.ROOT,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_quality_cellular),
                        audioQualityLabel,
                        Icons.Outlined.SignalCellularAlt,
                        MusicSettingsPage.ROOT,
                    ),
                    // Playback
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_output_precision),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_prefer_usb_dac),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_bit_perfect),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_normalize_volume),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_disable_loudness_speaker),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_crossfade_title),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_gapless_label),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_skip_silence),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_smart_buffer),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_haptics),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_fade_pause),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_autoplay_bt),
                        playbackLabel,
                        Icons.Outlined.PlayCircleOutline,
                        MusicSettingsPage.PLAYBACK,
                    ),
                    // Appearance & Lyrics
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_font),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_reduce_anim),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_reduce_blur),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_disable_blend),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_fullscreen_cover),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_cover_43),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_fullscreen_album),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_show_total_dur),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_player_theme),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_layout_label),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_appearance_hide_lyrics_preview),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_lyrics_blur),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_lyrics_provider),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_lyrics_karaoke),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_lyrics_romanize),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_lyrics_center),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_lyrics_size),
                        appearanceLabel,
                        Icons.Outlined.Palette,
                        MusicSettingsPage.APPEARANCE,
                    ),
                    // Lock Screen & Notification
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_lockscreen_fav_btn),
                        lockScreenLabel,
                        Icons.Outlined.Lock,
                        MusicSettingsPage.LOCK_SCREEN,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_lockscreen_shuffle_btn),
                        lockScreenLabel,
                        Icons.Outlined.Lock,
                        MusicSettingsPage.LOCK_SCREEN,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_lockscreen_art),
                        lockScreenLabel,
                        Icons.Outlined.Lock,
                        MusicSettingsPage.LOCK_SCREEN,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_lockscreen_seek),
                        lockScreenLabel,
                        Icons.Outlined.Lock,
                        MusicSettingsPage.LOCK_SCREEN,
                    ),
                    // Content Preferences
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_audio_only_title),
                        contentLabel,
                        Icons.Outlined.Tune,
                        MusicSettingsPage.CONTENT,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_autoplay_title),
                        contentLabel,
                        Icons.Outlined.Tune,
                        MusicSettingsPage.CONTENT,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_adblock_title),
                        contentLabel,
                        Icons.Outlined.Tune,
                        MusicSettingsPage.CONTENT,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_sponsorblock_title),
                        contentLabel,
                        Icons.Outlined.Tune,
                        MusicSettingsPage.CONTENT,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_region),
                        contentLabel,
                        Icons.Outlined.Tune,
                        MusicSettingsPage.CONTENT,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_language),
                        contentLabel,
                        Icons.Outlined.Tune,
                        MusicSettingsPage.CONTENT,
                    ),
                    // Local Music
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_local_auto_load),
                        localLabel,
                        Icons.Outlined.FolderOpen,
                        MusicSettingsPage.LOCAL,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_local_scan_now),
                        localLabel,
                        Icons.Outlined.FolderOpen,
                        MusicSettingsPage.LOCAL,
                    ),
                    // Network
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_tools_wifi_only),
                        networkLabel,
                        Icons.Outlined.Wifi,
                        MusicSettingsPage.NETWORK,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_tracking_title),
                        networkLabel,
                        Icons.Outlined.Wifi,
                        MusicSettingsPage.NETWORK,
                    ),
                    // Backup & Restore
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_backup_export),
                        backupLabel,
                        Icons.Outlined.Backup,
                        MusicSettingsPage.BACKUP,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_backup_import),
                        backupLabel,
                        Icons.Outlined.Backup,
                        MusicSettingsPage.BACKUP,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_backup_clear_search),
                        backupLabel,
                        Icons.Outlined.Backup,
                        MusicSettingsPage.BACKUP,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_settings_reset_stats),
                        backupLabel,
                        Icons.Outlined.Backup,
                        MusicSettingsPage.BACKUP,
                    ),
                    // Equalizer & FX
                    SettingsSearchEntry(
                        eqLabel,
                        hostResources.getString(R.string.music_settings_cat_eq_desc),
                        Icons.Outlined.Equalizer,
                        null,
                        openEq = true,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_balance_title),
                        eqLabel,
                        Icons.Outlined.Equalizer,
                        null,
                        openEq = true,
                    ),
                    SettingsSearchEntry(
                        hostResources.getString(R.string.music_playback_spatial_audio),
                        eqLabel,
                        Icons.Outlined.Equalizer,
                        null,
                        openEq = true,
                    ),
                )
            }

            val pageTitle = when (activePage) {
                MusicSettingsPage.ROOT -> stringResource(R.string.music_settings_title)
                MusicSettingsPage.PLAYBACK -> playbackLabel
                MusicSettingsPage.APPEARANCE -> appearanceLabel
                MusicSettingsPage.LOCK_SCREEN -> lockScreenLabel
                MusicSettingsPage.CONTENT -> contentLabel
                MusicSettingsPage.LOCAL -> localLabel
                MusicSettingsPage.NETWORK -> networkLabel
                MusicSettingsPage.BACKUP -> backupLabel
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = ::popOrDismiss,
                    modifier = Modifier.testTag("music_settings_back_button"),
                ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.music_settings_back),
                        )
                    }
                    Text(
                        text = pageTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("music_settings_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                }

                val rootScrollState = rememberScrollState()
                val playbackScrollState = rememberScrollState()
                val appearanceScrollState = rememberScrollState()
                val lockScreenScrollState = rememberScrollState()
                val contentScrollState = rememberScrollState()
                val localScrollState = rememberScrollState()
                val networkScrollState = rememberScrollState()
                val backupScrollState = rememberScrollState()
                val pageScrollStates = mapOf(
                    MusicSettingsPage.ROOT to rootScrollState,
                    MusicSettingsPage.PLAYBACK to playbackScrollState,
                    MusicSettingsPage.APPEARANCE to appearanceScrollState,
                    MusicSettingsPage.LOCK_SCREEN to lockScreenScrollState,
                    MusicSettingsPage.CONTENT to contentScrollState,
                    MusicSettingsPage.LOCAL to localScrollState,
                    MusicSettingsPage.NETWORK to networkScrollState,
                    MusicSettingsPage.BACKUP to backupScrollState,
                )

                AnimatedContent(
                    targetState = activePage,
                    transitionSpec = {
                        val spec = if (reducedMotion) {
                            fadeIn(animationSpec = tween(90)) togetherWith fadeOut(animationSpec = tween(70))
                        } else if (navigatingForward) {
                            VaultlineMotion.detailPushTransition(reducedMotion = false)
                        } else {
                            VaultlineMotion.detailPopTransition(reducedMotion = false)
                        }
                        spec using null
                    },
                    label = "music_settings_page",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clipToBounds(),
                ) { page ->
                    val pageScrollState = pageScrollStates.getValue(page)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(pageScrollState)
                            .padding(bottom = 28.dp),
                    ) {
                        when (page) {
                            MusicSettingsPage.ROOT -> {
                                // Search settings pill bar
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    shape = vaultCardShape(),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.music_settings_search_hint),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            BasicTextField(
                                                value = searchQuery,
                                                onValueChange = { searchQuery = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                ),
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                modifier = Modifier.fillMaxWidth().testTag("music_settings_search_input"),
                                            )
                                        }
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(
                                                onClick = { searchQuery = "" },
                                                modifier = Modifier.testTag("music_settings_clear_search_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = stringResource(R.string.action_close),
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }

                                val trimmed = searchQuery.trim()
                                if (trimmed.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    val matches = searchEntries.filter {
                                        it.title.contains(trimmed, ignoreCase = true) ||
                                            it.subtitle.contains(trimmed, ignoreCase = true)
                                    }
                                    if (matches.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.music_settings_no_matches),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                                        )
                                    } else {
                                        VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                                            matches.forEachIndexed { idx, entry ->
                                                VaultlineSegmentedItem(index = idx, count = matches.size) {
                                                    SettingsActionContent(
                                                        icon = entry.icon,
                                                        title = entry.title,
                                                        subtitle = entry.subtitle,
                                                        onClick = {
                                                            if (entry.openEq) {
                                                                onDismiss()
                                                                onOpenAudioFx()
                                                            } else if (entry.targetPage == MusicSettingsPage.ROOT) {
                                                                searchQuery = ""
                                                                pageBackStack.clear()
                                                                navigatingForward = false
                                                                activePage = MusicSettingsPage.ROOT
                                                            } else if (entry.targetPage != null) {
                                                                navigateToPage(entry.targetPage)
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.height(12.dp))
                                    SectionHeader(stringResource(R.string.music_settings_sec_audio_quality))
                                    val inUseBadge = stringResource(R.string.music_settings_in_use)
                                    val wifiLabel = qualityOptions.firstOrNull { it.value == state.library.streamingQualityWifi }?.label ?: "High"
                                    val cellLabel = qualityOptions.firstOrNull { it.value == state.library.streamingQualityCellular }?.label ?: "Medium"

                                    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        VaultlineSegmentedItem(index = 0, count = 3) {
                                            SettingsSwitchContent(
                                                icon = Icons.Outlined.Speed,
                                                title = stringResource(R.string.music_settings_direct_source),
                                                subtitle = stringResource(R.string.music_settings_direct_source_desc),
                                                checked = state.library.directSourceStream,
                                                onCheckedChange = vm::setDirectSourceStream,
                                                testTag = "music_switch_direct_source",
                                            )
                                        }
                                        VaultlineSegmentedItem(index = 1, count = 3) {
                                            SettingsValueContent(
                                                icon = Icons.Outlined.Wifi,
                                                title = stringResource(R.string.music_settings_quality_wifi),
                                                value = wifiLabel.substringBefore(" ("),
                                                badge = if (state.isOnWifi) inUseBadge else null,
                                                onClick = { showWifiQualityDialog = true },
                                                testTag = "music_picker_quality_wifi",
                                            )
                                        }
                                        VaultlineSegmentedItem(index = 2, count = 3) {
                                            SettingsValueContent(
                                                icon = Icons.Outlined.SignalCellularAlt,
                                                title = stringResource(R.string.music_settings_quality_cellular),
                                                value = cellLabel.substringBefore(" ("),
                                                badge = if (!state.isOnWifi) inUseBadge else null,
                                                onClick = { showCellularQualityDialog = true },
                                                testTag = "music_picker_quality_cellular",
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    SectionHeader(stringResource(R.string.music_settings_sec_categories))
                                    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        val categories = remember {
                                            listOf(
                                                Triple(MusicSettingsPage.PLAYBACK, Icons.Outlined.PlayCircleOutline, R.string.music_settings_cat_playback to R.string.music_settings_cat_playback_desc),
                                                Triple(MusicSettingsPage.APPEARANCE, Icons.Outlined.Palette, R.string.music_settings_cat_appearance to R.string.music_settings_cat_appearance_desc),
                                                Triple(MusicSettingsPage.LOCK_SCREEN, Icons.Outlined.Lock, R.string.music_settings_cat_lockscreen to R.string.music_settings_cat_lockscreen_desc),
                                                Triple(MusicSettingsPage.CONTENT, Icons.Outlined.Tune, R.string.music_settings_cat_content to R.string.music_settings_cat_content_desc),
                                                Triple(MusicSettingsPage.LOCAL, Icons.Outlined.FolderOpen, R.string.music_settings_cat_local to R.string.music_settings_cat_local_desc),
                                                Triple(MusicSettingsPage.NETWORK, Icons.Outlined.Wifi, R.string.music_settings_cat_network to R.string.music_settings_cat_network_desc),
                                                Triple(MusicSettingsPage.BACKUP, Icons.Outlined.Backup, R.string.music_settings_cat_backup to R.string.music_settings_cat_backup_desc),
                                            )
                                        }
                                        categories.forEachIndexed { idx, (dest, icon, labels) ->
                                            VaultlineSegmentedItem(index = idx, count = categories.size + 1) {
                                                SettingsActionContent(
                                                    icon = icon,
                                                    title = stringResource(labels.first),
                                                    subtitle = stringResource(labels.second),
                                                    onClick = { navigateToPage(dest) },
                                                    testTag = "music_settings_cat_${dest.name.lowercase()}",
                                                )
                                            }
                                        }
                                        VaultlineSegmentedItem(index = categories.size, count = categories.size + 1) {
                                            SettingsActionContent(
                                                icon = Icons.Outlined.Equalizer,
                                                title = stringResource(R.string.music_settings_cat_eq),
                                                subtitle = stringResource(R.string.music_settings_cat_eq_desc),
                                                onClick = {
                                                    onDismiss()
                                                    onOpenAudioFx()
                                                },
                                                testTag = "music_settings_cat_eq",
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = stringResource(R.string.music_settings_vaultline_tools_note),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.music_settings_footer_note),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                                    )
                                }
                            }

                            MusicSettingsPage.PLAYBACK -> PlaybackSettingsPage(
                                state = state,
                                vm = vm,
                                onOpenAudioFx = {
                                    onDismiss()
                                    onOpenAudioFx()
                                },
                            )
                            MusicSettingsPage.APPEARANCE -> AppearanceSettingsPage(state = state, vm = vm)
                            MusicSettingsPage.LOCK_SCREEN -> LockScreenSettingsPage(state = state, vm = vm)
                            MusicSettingsPage.CONTENT -> ContentSettingsPage(state = state, vm = vm)
                            MusicSettingsPage.LOCAL -> LocalMusicSettingsPage(state = state, vm = vm)
                            MusicSettingsPage.NETWORK -> NetworkSettingsPage(state = state, vm = vm)
                            MusicSettingsPage.BACKUP -> BackupRestoreSettingsPage(state = state, vm = vm)
                        }
                    }
                }
            }

            if (showWifiQualityDialog) {
                RadioPickerDialog(
                    title = stringResource(R.string.music_settings_quality_wifi),
                    options = qualityOptions,
                    selected = state.library.streamingQualityWifi,
                    onSelect = {
                        vm.setStreamingQualityWifi(it)
                        showWifiQualityDialog = false
                    },
                    onDismiss = { showWifiQualityDialog = false },
                )
            }
            if (showCellularQualityDialog) {
                RadioPickerDialog(
                    title = stringResource(R.string.music_settings_quality_cellular),
                    options = qualityOptions,
                    selected = state.library.streamingQualityCellular,
                    onSelect = {
                        vm.setStreamingQualityCellular(it)
                        showCellularQualityDialog = false
                    },
                    onDismiss = { showCellularQualityDialog = false },
                )
            }
        }
        }
        }
    }
}
