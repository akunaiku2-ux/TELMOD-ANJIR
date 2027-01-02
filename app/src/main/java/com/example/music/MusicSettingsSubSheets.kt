/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Kumpulan sub-halaman pengaturan YTM Client adaptasi BitChord (Playback, Appearance, Lock Screen & Notification, Content Preferences, Local Music, Network, dan Backup & Restore) lengkap dengan pratinjau kartu notifikasi 5-slot langsung serta aksi SAF backup/restore JSON tanpa lib tambahan.
 */

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BluetoothAudio
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CropOriginal
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatColorReset
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.components.ConnectedOption
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultlineConnectedButtonGroup
import com.example.ui.components.VaultlineSegmentedColumn
import com.example.ui.components.VaultlineSegmentedItem
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.fluidTagShape
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusFailColor
import com.example.ui.theme.statusForegroundFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

internal data class PickerChoice<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
    val testTag: String? = null,
)

@Composable
internal fun PlaybackSettingsPage(
    state: MusicUiState,
    vm: MusicViewModel,
    onOpenAudioFx: () -> Unit,
) {
    val lib = state.library
    var showBitPerfectDialog by remember { mutableStateOf(false) }

    SectionHeader(stringResource(R.string.music_settings_cat_playback))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 4) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExpressiveIconBadge(icon = Icons.Outlined.GraphicEq, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.music_playback_output_precision),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = state.audioOutputInfo.ifBlank { "AudioTrack · 48.0 kHz · 16-bit PCM" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                VaultlineConnectedButtonGroup(
                    options = listOf(
                        ConnectedOption(
                            value = false,
                            label = stringResource(R.string.music_playback_pcm_16),
                            testTag = "music_precision_pcm16",
                        ),
                        ConnectedOption(
                            value = true,
                            label = stringResource(R.string.music_playback_float_32),
                            testTag = "music_precision_float32",
                        ),
                    ),
                    selected = lib.outputPrecisionFloat,
                    onSelect = vm::setOutputPrecisionFloat,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        VaultlineSegmentedItem(index = 1, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Usb,
                title = stringResource(R.string.music_playback_prefer_usb_dac),
                subtitle = if (state.isUsbDacConnected) {
                    stringResource(R.string.music_playback_prefer_usb_dac_connected)
                } else {
                    stringResource(R.string.music_playback_prefer_usb_dac_idle)
                },
                checked = lib.preferUsbDac,
                onCheckedChange = vm::setPreferUsbDac,
                testTag = "music_switch_usb_dac",
            )
        }
        VaultlineSegmentedItem(index = 2, count = 4) {
            SettingsValueContent(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.music_playback_bit_perfect),
                subtitle = stringResource(R.string.music_playback_bit_perfect_desc),
                value = stringResource(R.string.music_playback_bit_perfect_badge),
                onClick = { showBitPerfectDialog = true },
                testTag = "music_btn_bit_perfect_info",
            )
        }
        VaultlineSegmentedItem(index = 3, count = 4) {
            SettingsActionContent(
                icon = Icons.Outlined.Equalizer,
                title = stringResource(R.string.music_settings_cat_eq),
                subtitle = stringResource(R.string.music_playback_eq_row_desc),
                onClick = onOpenAudioFx,
                testTag = "music_btn_open_eq_from_playback",
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 5) {
            SettingsSwitchContent(
                icon = Icons.Outlined.VolumeUp,
                title = stringResource(R.string.music_normalize_volume),
                subtitle = stringResource(R.string.music_settings_normalize_desc),
                checked = lib.normalizeVolumeEnabled,
                onCheckedChange = vm::setNormalizeVolume,
                testTag = "music_switch_normalize",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 5) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Speaker,
                title = stringResource(R.string.music_playback_disable_loudness_speaker),
                subtitle = stringResource(R.string.music_playback_disable_loudness_speaker_desc),
                checked = lib.disableLoudnessOnSpeaker,
                onCheckedChange = vm::setDisableLoudnessOnSpeaker,
                enabled = lib.normalizeVolumeEnabled,
                testTag = "music_switch_disable_loudness_speaker",
            )
        }
        VaultlineSegmentedItem(index = 2, count = 5) {
            SettingsSliderContent(
                icon = Icons.Outlined.GraphicEq,
                title = stringResource(R.string.music_crossfade_title),
                valueLabel = if (lib.crossfadeSec == 0) {
                    stringResource(R.string.music_settings_off)
                } else {
                    "${lib.crossfadeSec}s"
                },
                value = lib.crossfadeSec.toFloat(),
                range = 0f..12f,
                steps = 11,
                onValueChange = { vm.setCrossfadeSeconds(it.roundToInt()) },
                testTag = "music_slider_crossfade",
            )
        }
        VaultlineSegmentedItem(index = 3, count = 5) {
            SettingsSwitchContent(
                icon = Icons.Outlined.SkipNext,
                title = stringResource(R.string.music_gapless_label),
                subtitle = stringResource(R.string.music_settings_gapless_desc),
                checked = lib.gaplessEnabled,
                onCheckedChange = vm::setGaplessEnabled,
                testTag = "music_switch_gapless",
            )
        }
        VaultlineSegmentedItem(index = 4, count = 5) {
            SettingsSwitchContent(
                icon = Icons.Outlined.FastForward,
                title = stringResource(R.string.music_skip_silence),
                subtitle = stringResource(R.string.music_settings_skip_silence_desc),
                checked = lib.skipSilenceEnabled,
                onCheckedChange = vm::setSkipSilence,
                testTag = "music_switch_skip_silence",
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Storage,
                title = stringResource(R.string.music_playback_smart_buffer),
                subtitle = stringResource(R.string.music_playback_smart_buffer_desc),
                checked = lib.smartTrackBuffering,
                onCheckedChange = vm::setSmartTrackBuffering,
                testTag = "music_switch_smart_buffer",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Vibration,
                title = stringResource(R.string.music_playback_haptics),
                subtitle = stringResource(R.string.music_playback_haptics_desc),
                checked = lib.hapticFeedbackEnabled,
                onCheckedChange = vm::setHapticFeedbackEnabled,
                testTag = "music_switch_haptics",
            )
        }
        VaultlineSegmentedItem(index = 2, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.PauseCircle,
                title = stringResource(R.string.music_playback_fade_pause),
                subtitle = stringResource(R.string.music_playback_fade_pause_desc),
                checked = lib.fadeOutBeforePause,
                onCheckedChange = vm::setFadeOutBeforePause,
                testTag = "music_switch_fade_pause",
            )
        }
        VaultlineSegmentedItem(index = 3, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.BluetoothAudio,
                title = stringResource(R.string.music_playback_autoplay_bt),
                subtitle = stringResource(R.string.music_playback_autoplay_bt_desc),
                checked = lib.autoPlayOnBluetooth,
                onCheckedChange = vm::setAutoPlayOnBluetooth,
                testTag = "music_switch_autoplay_bt",
            )
        }
    }

    if (showBitPerfectDialog) {
        LocaleLockedAlertDialog(
            onDismissRequest = { showBitPerfectDialog = false },
            title = { Text(stringResource(R.string.music_playback_bit_perfect)) },
            text = { Text(stringResource(R.string.music_playback_bit_perfect_info)) },
            confirmButton = {
                TextButton(onClick = { showBitPerfectDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
internal fun AppearanceSettingsPage(
    state: MusicUiState,
    vm: MusicViewModel,
) {
    val lib = state.library
    var showFontDialog by remember { mutableStateOf(false) }
    var showLyricsSourceDialog by remember { mutableStateOf(false) }

    val fontOptions = listOf(
        PickerChoice(LyricsFontStyle.DEFAULT, stringResource(R.string.music_appearance_font_default), testTag = "music_font_default"),
        PickerChoice(LyricsFontStyle.SERIF, stringResource(R.string.music_appearance_font_serif), testTag = "music_font_serif"),
        PickerChoice(LyricsFontStyle.MONO, stringResource(R.string.music_appearance_font_mono), testTag = "music_font_mono"),
    )
    val lyricsOptions = rememberLyricsProviderChoices()
    val activeFontLabel = fontOptions.firstOrNull { it.value == lib.lyricsFontStyle }?.label ?: "Default"
    val activeLyricsLabel = lyricsOptions.firstOrNull { it.value == lib.lyricsProviderPref }?.label ?: lib.lyricsProviderPref.displayName

    SectionHeader(stringResource(R.string.music_settings_cat_appearance))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 4) {
            SettingsValueContent(
                icon = Icons.Outlined.FormatSize,
                title = stringResource(R.string.music_appearance_font),
                subtitle = stringResource(R.string.music_appearance_font_desc),
                value = activeFontLabel,
                onClick = { showFontDialog = true },
                testTag = "music_picker_font",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Animation,
                title = stringResource(R.string.music_appearance_reduce_anim),
                subtitle = stringResource(R.string.music_appearance_reduce_anim_desc),
                checked = lib.reduceAnimation,
                onCheckedChange = vm::setReduceAnimation,
                testTag = "music_switch_reduce_anim",
            )
        }
        VaultlineSegmentedItem(index = 2, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.BlurOn,
                title = stringResource(R.string.music_appearance_reduce_blur),
                subtitle = stringResource(R.string.music_appearance_reduce_blur_desc),
                checked = lib.reduceDynamicBlur,
                onCheckedChange = vm::setReduceDynamicBlur,
                testTag = "music_switch_reduce_blur",
            )
        }
        VaultlineSegmentedItem(index = 3, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.FormatColorReset,
                title = stringResource(R.string.music_appearance_disable_blend),
                subtitle = stringResource(R.string.music_appearance_disable_blend_desc),
                checked = lib.disableBlendEffects,
                onCheckedChange = vm::setDisableBlendEffects,
                testTag = "music_switch_disable_blend",
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 6) {
            SettingsSwitchContent(
                icon = Icons.Outlined.CropOriginal,
                title = stringResource(R.string.music_appearance_fullscreen_cover),
                subtitle = stringResource(R.string.music_appearance_fullscreen_cover_desc),
                checked = lib.fullscreenCoverArt,
                onCheckedChange = vm::setFullscreenCoverArt,
                testTag = "music_switch_fullscreen_cover",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 6) {
            SettingsSwitchContent(
                icon = Icons.Outlined.AspectRatio,
                title = stringResource(R.string.music_appearance_cover_43),
                subtitle = stringResource(R.string.music_appearance_cover_43_desc),
                checked = lib.coverArt4By3,
                onCheckedChange = vm::setCoverArt4By3,
                testTag = "music_switch_cover_43",
            )
        }
        VaultlineSegmentedItem(index = 2, count = 6) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Image,
                title = stringResource(R.string.music_appearance_fullscreen_album),
                subtitle = stringResource(R.string.music_appearance_fullscreen_album_desc),
                checked = lib.fullscreenAlbumCover,
                onCheckedChange = vm::setFullscreenAlbumCover,
                testTag = "music_switch_fullscreen_album",
            )
        }
        VaultlineSegmentedItem(index = 3, count = 6) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Schedule,
                title = stringResource(R.string.music_appearance_show_total_dur),
                subtitle = stringResource(R.string.music_appearance_show_total_dur_desc),
                checked = lib.showTotalDuration,
                onCheckedChange = vm::setShowTotalDuration,
                testTag = "music_switch_total_duration",
            )
        }
        VaultlineSegmentedItem(index = 4, count = 6) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExpressiveIconBadge(icon = Icons.Outlined.Palette, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.music_appearance_player_theme),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(R.string.music_appearance_player_theme_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                VaultlineConnectedButtonGroup(
                    options = listOf(
                        ConnectedOption(PlayerThemeMode.DEFAULT, stringResource(R.string.music_appearance_theme_default), testTag = "music_theme_default"),
                        ConnectedOption(PlayerThemeMode.LEGACY, stringResource(R.string.music_appearance_theme_legacy), testTag = "music_theme_legacy"),
                        ConnectedOption(PlayerThemeMode.SIMPLE, stringResource(R.string.music_appearance_theme_simple), testTag = "music_theme_simple"),
                    ),
                    selected = lib.playerThemeMode,
                    onSelect = vm::setPlayerThemeMode,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        VaultlineSegmentedItem(index = 5, count = 6) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExpressiveIconBadge(icon = Icons.Outlined.ViewAgenda, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = stringResource(R.string.music_layout_label),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.height(12.dp))
                VaultlineConnectedButtonGroup(
                    options = listOf(
                        ConnectedOption(PlayerLayoutStyle.CLASSIC, stringResource(R.string.music_layout_classic), testTag = "music_layout_classic"),
                        ConnectedOption(PlayerLayoutStyle.CENTERED, stringResource(R.string.music_layout_centered), testTag = "music_layout_centered"),
                    ),
                    selected = lib.playerLayout,
                    onSelect = vm::setPlayerLayout,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    SectionHeader(stringResource(R.string.music_settings_sec_lyrics))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 7) {
            SettingsSwitchContent(
                icon = Icons.Outlined.VisibilityOff,
                title = stringResource(R.string.music_appearance_hide_lyrics_preview),
                subtitle = stringResource(R.string.music_appearance_hide_lyrics_preview_desc),
                checked = lib.hideLyricsPreview,
                onCheckedChange = vm::setHideLyricsPreview,
                testTag = "music_switch_hide_lyrics_preview",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 7) {
            SettingsSwitchContent(
                icon = Icons.Outlined.BlurOn,
                title = stringResource(R.string.music_lyrics_blur),
                subtitle = stringResource(R.string.music_settings_lyrics_blur_desc),
                checked = lib.blurInactiveLyrics,
                onCheckedChange = { vm.toggleBlurInactiveLyrics() },
                testTag = "music_switch_lyrics_blur",
            )
        }
        VaultlineSegmentedItem(index = 2, count = 7) {
            SettingsValueContent(
                icon = Icons.Outlined.Lyrics,
                title = stringResource(R.string.music_settings_lyrics_provider),
                value = activeLyricsLabel,
                onClick = { showLyricsSourceDialog = true },
                testTag = "music_picker_lyrics_provider",
            )
        }
        VaultlineSegmentedItem(index = 3, count = 7) {
            SettingsSwitchContent(
                icon = Icons.Outlined.GraphicEq,
                title = stringResource(R.string.music_settings_lyrics_karaoke),
                subtitle = stringResource(R.string.music_settings_lyrics_karaoke_desc),
                checked = lib.karaokeLyricsEnabled,
                onCheckedChange = { vm.toggleKaraokeLyrics() },
                testTag = "music_switch_lyrics_karaoke",
            )
        }
        VaultlineSegmentedItem(index = 4, count = 7) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Spellcheck,
                title = stringResource(R.string.music_lyrics_romanize),
                subtitle = stringResource(R.string.music_settings_romanize_desc),
                checked = lib.romanizeLyrics,
                onCheckedChange = { vm.toggleRomanizeLyrics() },
                testTag = "music_switch_lyrics_romanize",
            )
        }
        VaultlineSegmentedItem(index = 5, count = 7) {
            SettingsSwitchContent(
                icon = Icons.Outlined.FormatAlignCenter,
                title = stringResource(R.string.music_settings_lyrics_center),
                subtitle = stringResource(R.string.music_settings_lyrics_center_desc),
                checked = lib.lyricsCenterAlign,
                onCheckedChange = { vm.toggleLyricsCenterAlign() },
                testTag = "music_switch_lyrics_center",
            )
        }
        VaultlineSegmentedItem(index = 6, count = 7) {
            SettingsSliderContent(
                icon = Icons.Outlined.FormatSize,
                title = stringResource(R.string.music_settings_lyrics_size),
                valueLabel = "${(lib.lyricsFontScale * 100f).roundToInt()}%",
                value = lib.lyricsFontScale,
                range = 0.85f..1.35f,
                steps = 9,
                onValueChange = vm::setLyricsFontScale,
                testTag = "music_slider_lyrics_scale",
            )
        }
    }

    if (showFontDialog) {
        RadioPickerDialog(
            title = stringResource(R.string.music_appearance_font),
            options = fontOptions,
            selected = lib.lyricsFontStyle,
            onSelect = {
                vm.setLyricsFontStyle(it)
                showFontDialog = false
            },
            onDismiss = { showFontDialog = false },
        )
    }
    if (showLyricsSourceDialog) {
        RadioPickerDialog(
            title = stringResource(R.string.music_settings_lyrics_provider),
            options = lyricsOptions,
            selected = lib.lyricsProviderPref,
            onSelect = {
                vm.setLyricsProviderPref(it)
                showLyricsSourceDialog = false
            },
            onDismiss = { showLyricsSourceDialog = false },
        )
    }
}

@Composable
internal fun LockScreenSettingsPage(
    state: MusicUiState,
    vm: MusicViewModel,
) {
    val lib = state.library
    val isLiked = state.currentTrack?.let { cur -> lib.likedTracks.any { it.videoId == cur.videoId } } ?: false

    SectionHeader(stringResource(R.string.music_lockscreen_preview_title))
    // Live preview card mirroring Android 13–16 5-slot media notification
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = fluidSheetShape(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (lib.showLockScreenArt) 0.55f else 0.15f),
                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                        ),
                    ),
                )
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (lib.showLockScreenArt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.MusicNote,
                                contentDescription = null,
                                tint = if (lib.showLockScreenArt) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.currentTrack?.title ?: "Vaultline Music",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = state.currentTrack?.artist ?: stringResource(R.string.music_lockscreen_preview_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (lib.notifSeekEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(fluidTagShape())
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.42f)
                                .height(4.dp)
                                .clip(fluidTagShape())
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (lib.showNotifFavorite) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(24.dp))
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = fluidControlShape(),
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(24.dp))
                    if (lib.showNotifShuffle) {
                        Icon(
                            imageVector = Icons.Outlined.Shuffle,
                            contentDescription = null,
                            tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.StarOutline,
                title = stringResource(R.string.music_lockscreen_fav_btn),
                subtitle = stringResource(R.string.music_lockscreen_fav_btn_desc),
                checked = lib.showNotifFavorite,
                onCheckedChange = vm::setShowNotifFavorite,
                testTag = "music_switch_notif_fav",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Shuffle,
                title = stringResource(R.string.music_lockscreen_shuffle_btn),
                subtitle = stringResource(R.string.music_lockscreen_shuffle_btn_desc),
                checked = lib.showNotifShuffle,
                onCheckedChange = vm::setShowNotifShuffle,
                testTag = "music_switch_notif_shuffle",
            )
        }
        VaultlineSegmentedItem(index = 2, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Image,
                title = stringResource(R.string.music_lockscreen_art),
                subtitle = stringResource(R.string.music_lockscreen_art_desc),
                checked = lib.showLockScreenArt,
                onCheckedChange = vm::setShowLockScreenArt,
                testTag = "music_switch_lockscreen_art",
            )
        }
        VaultlineSegmentedItem(index = 3, count = 4) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Tune,
                title = stringResource(R.string.music_lockscreen_seek),
                subtitle = stringResource(R.string.music_lockscreen_seek_desc),
                checked = lib.notifSeekEnabled,
                onCheckedChange = vm::setNotifSeekEnabled,
                testTag = "music_switch_notif_seek",
            )
        }
    }
}

@Composable
internal fun ContentSettingsPage(
    state: MusicUiState,
    vm: MusicViewModel,
) {
    val lib = state.library
    var showRegionDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    val regionOptions = listOf<PickerChoice<String?>>(
        PickerChoice(null, stringResource(R.string.music_quality_auto_label), testTag = "music_region_auto"),
        PickerChoice("ID", stringResource(R.string.music_region_id), testTag = "music_region_id"),
        PickerChoice("US", stringResource(R.string.music_region_us), testTag = "music_region_us"),
        PickerChoice("JP", stringResource(R.string.music_region_jp), testTag = "music_region_jp"),
        PickerChoice("KR", stringResource(R.string.music_region_kr), testTag = "music_region_kr"),
        PickerChoice("GB", stringResource(R.string.music_region_gb), testTag = "music_region_gb"),
    )
    val languageOptions = listOf<PickerChoice<String?>>(
        PickerChoice(null, stringResource(R.string.music_quality_auto_label), testTag = "music_lang_auto"),
        PickerChoice("id", stringResource(R.string.music_lang_id), testTag = "music_lang_id"),
        PickerChoice("en", stringResource(R.string.music_lang_en), testTag = "music_lang_en"),
        PickerChoice("ja", stringResource(R.string.music_lang_ja), testTag = "music_lang_ja"),
        PickerChoice("ko", stringResource(R.string.music_lang_ko), testTag = "music_lang_ko"),
    )

    val activeRegionLabel = regionOptions.firstOrNull { it.value == lib.regionOverride }?.label ?: lib.regionOverride.orEmpty()
    val activeLangLabel = languageOptions.firstOrNull { it.value == lib.languageOverride }?.label ?: lib.languageOverride.orEmpty()

    SectionHeader(stringResource(R.string.music_settings_cat_content))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 6) {
            SettingsSwitchContent(
                icon = Icons.Outlined.MusicNote,
                title = stringResource(R.string.music_settings_audio_only_title),
                subtitle = stringResource(R.string.music_settings_audio_only_desc),
                checked = lib.preferAudioOnly,
                onCheckedChange = vm::setPreferAudioOnly,
                testTag = "music_switch_audio_only",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 6) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Radio,
                title = stringResource(R.string.music_settings_autoplay_title),
                subtitle = stringResource(R.string.music_settings_autoplay_desc),
                checked = lib.autoplayEnabled,
                onCheckedChange = vm::setAutoplayEnabled,
                testTag = "music_switch_autoplay",
            )
        }
        VaultlineSegmentedItem(index = 2, count = 6) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Shield,
                title = stringResource(R.string.music_settings_adblock_title),
                subtitle = stringResource(R.string.music_settings_adblock_desc),
                checked = lib.adBlockEnabled,
                onCheckedChange = vm::setAdBlockEnabled,
                testTag = "music_switch_adblock",
            )
        }
        VaultlineSegmentedItem(index = 3, count = 6) {
            SettingsSwitchContent(
                icon = Icons.Outlined.FastForward,
                title = stringResource(R.string.music_settings_sponsorblock_title),
                subtitle = stringResource(R.string.music_settings_sponsorblock_desc),
                checked = lib.sponsorBlockEnabled,
                onCheckedChange = vm::setSponsorBlockEnabled,
                testTag = "music_switch_sponsorblock",
            )
        }
        VaultlineSegmentedItem(index = 4, count = 6) {
            SettingsValueContent(
                icon = Icons.Outlined.Public,
                title = stringResource(R.string.music_settings_region),
                value = activeRegionLabel,
                onClick = { showRegionDialog = true },
                testTag = "music_picker_region",
            )
        }
        VaultlineSegmentedItem(index = 5, count = 6) {
            SettingsValueContent(
                icon = Icons.Outlined.Language,
                title = stringResource(R.string.music_settings_language),
                value = activeLangLabel,
                onClick = { showLanguageDialog = true },
                testTag = "music_picker_language",
            )
        }
    }

    AnimatedVisibility(
        visible = lib.sponsorBlockEnabled,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Column(modifier = Modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp)) {
            val cats = listOf(
                "sponsor" to stringResource(R.string.music_sb_sponsor),
                "intro" to stringResource(R.string.music_sb_intro),
                "outro" to stringResource(R.string.music_sb_outro),
                "music_offtopic" to stringResource(R.string.music_sb_offtopic),
            )
            VaultlineSegmentedColumn {
                cats.forEachIndexed { idx, (key, label) ->
                    VaultlineSegmentedItem(index = idx, count = cats.size) {
                        SettingsSwitchContent(
                            icon = Icons.Outlined.SkipNext,
                            title = label,
                            subtitle = null,
                            checked = key in lib.sponsorBlockCategories,
                            onCheckedChange = { vm.toggleSponsorBlockCategory(key) },
                            testTag = "music_sb_cat_$key",
                        )
                    }
                }
            }
        }
    }

    if (showRegionDialog) {
        RadioPickerDialog(
            title = stringResource(R.string.music_settings_region),
            options = regionOptions,
            selected = lib.regionOverride,
            onSelect = {
                vm.setRegionOverride(it)
                showRegionDialog = false
            },
            onDismiss = { showRegionDialog = false },
        )
    }
    if (showLanguageDialog) {
        RadioPickerDialog(
            title = stringResource(R.string.music_settings_language),
            options = languageOptions,
            selected = lib.languageOverride,
            onSelect = {
                vm.setLanguageOverride(it)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
        )
    }
}

@Composable
internal fun LocalMusicSettingsPage(
    state: MusicUiState,
    vm: MusicViewModel,
) {
    val context = LocalContext.current
    val lib = state.library

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            vm.scanLocalDeviceAudio()
        } else {
            vm.setLocalAudioPermissionDenied(true)
        }
    }

    SectionHeader(stringResource(R.string.music_settings_cat_local))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 2) {
            SettingsSwitchContent(
                icon = Icons.Outlined.FolderOpen,
                title = stringResource(R.string.music_local_auto_load),
                subtitle = stringResource(R.string.music_local_auto_load_desc),
                checked = lib.autoLoadLocalAudio,
                onCheckedChange = vm::setAutoLoadLocalAudio,
                testTag = "music_switch_auto_load_local",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 2) {
            SettingsActionContent(
                icon = Icons.Outlined.LibraryMusic,
                title = stringResource(R.string.music_local_scan_now),
                subtitle = stringResource(R.string.music_local_scan_count, state.localAudioTracks.size),
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
                    if (granted) vm.scanLocalDeviceAudio() else permissionLauncher.launch(audioPermission)
                },
                testTag = "music_btn_scan_local_now",
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    Text(
        text = stringResource(R.string.music_settings_vaultline_tools_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

@Composable
internal fun NetworkSettingsPage(
    state: MusicUiState,
    vm: MusicViewModel,
) {
    val lib = state.library
    SectionHeader(stringResource(R.string.music_settings_cat_network))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 2) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Wifi,
                title = stringResource(R.string.music_tools_wifi_only),
                subtitle = stringResource(R.string.music_tools_wifi_only_desc),
                checked = lib.streamWifiOnly,
                onCheckedChange = vm::setStreamWifiOnly,
                testTag = "music_switch_wifi_only",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 2) {
            SettingsSwitchContent(
                icon = Icons.Outlined.Shield,
                title = stringResource(R.string.music_settings_tracking_title),
                subtitle = stringResource(R.string.music_settings_tracking_desc),
                checked = lib.stripTrackingEnabled,
                onCheckedChange = vm::setStripTrackingEnabled,
                testTag = "music_switch_strip_tracking",
            )
        }
    }
}

@Composable
internal fun BackupRestoreSettingsPage(
    state: MusicUiState,
    vm: MusicViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmResetStats by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val payload = vm.exportFullBackupJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("Null stream")
                }.isSuccess
            }
            if (ok) vm.notifySnack(R.string.music_backup_export_done)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (raw.isNullOrBlank()) {
                vm.notifySnack(R.string.music_backup_restore_failed)
            } else {
                vm.importFullBackupRaw(raw)
            }
        }
    }

    SectionHeader(stringResource(R.string.music_settings_cat_backup))
    VaultlineSegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
        VaultlineSegmentedItem(index = 0, count = 4) {
            SettingsActionContent(
                icon = Icons.Outlined.Backup,
                title = stringResource(R.string.music_backup_export),
                subtitle = stringResource(R.string.music_backup_export_desc),
                onClick = { exportLauncher.launch("vaultline_music_backup.json") },
                testTag = "music_btn_export_backup",
            )
        }
        VaultlineSegmentedItem(index = 1, count = 4) {
            SettingsActionContent(
                icon = Icons.Outlined.Restore,
                title = stringResource(R.string.music_backup_import),
                subtitle = stringResource(R.string.music_backup_import_desc),
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                testTag = "music_btn_import_backup",
            )
        }
        VaultlineSegmentedItem(index = 2, count = 4) {
            SettingsActionContent(
                icon = Icons.Outlined.History,
                title = stringResource(R.string.music_backup_clear_search),
                subtitle = stringResource(R.string.music_settings_history_count, state.library.searchHistory.size),
                onClick = {
                    vm.clearSearchHistory()
                    vm.notifySnack(R.string.music_backup_clear_search_done)
                },
                testTag = "music_btn_clear_search_history",
            )
        }
        VaultlineSegmentedItem(index = 3, count = 4) {
            SettingsActionContent(
                icon = Icons.Outlined.DeleteOutline,
                title = stringResource(R.string.music_settings_reset_stats),
                subtitle = stringResource(R.string.music_settings_stats_count, state.library.playCounts.size),
                onClick = { confirmResetStats = true },
                destructive = state.library.playCounts.isNotEmpty(),
                testTag = "music_btn_reset_stats",
            )
        }
    }

    if (confirmResetStats) {
        LocaleLockedAlertDialog(
            onDismissRequest = { confirmResetStats = false },
            title = { Text(stringResource(R.string.music_settings_reset_stats)) },
            text = { Text(stringResource(R.string.music_settings_reset_stats_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmResetStats = false
                        vm.resetListeningStats()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusFailColor),
                ) {
                    Text(stringResource(R.string.music_tools_delete_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetStats = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
internal fun rememberLyricsProviderChoices(): List<PickerChoice<LyricsProviderPref>> = listOf(
    PickerChoice(LyricsProviderPref.AUTO, stringResource(R.string.music_lyrics_provider_auto), stringResource(R.string.music_lyrics_desc_auto), "music_lyrics_provider_auto"),
    PickerChoice(LyricsProviderPref.UNISON, LyricsProviderPref.UNISON.displayName, stringResource(R.string.music_lyrics_desc_unison), "music_lyrics_provider_unison"),
    PickerChoice(LyricsProviderPref.BETTER_LYRICS, LyricsProviderPref.BETTER_LYRICS.displayName, stringResource(R.string.music_lyrics_desc_better), "music_lyrics_provider_better_lyrics"),
    PickerChoice(LyricsProviderPref.SIMP_MUSIC, LyricsProviderPref.SIMP_MUSIC.displayName, stringResource(R.string.music_lyrics_desc_simp), "music_lyrics_provider_simp_music"),
    PickerChoice(LyricsProviderPref.LRCLIB, LyricsProviderPref.LRCLIB.displayName, stringResource(R.string.music_lyrics_desc_lrclib), "music_lyrics_provider_lrclib"),
    PickerChoice(LyricsProviderPref.NETEASE, LyricsProviderPref.NETEASE.displayName, stringResource(R.string.music_lyrics_desc_netease), "music_lyrics_provider_netease"),
    PickerChoice(LyricsProviderPref.KUGOU, LyricsProviderPref.KUGOU.displayName, stringResource(R.string.music_lyrics_desc_kugou), "music_lyrics_provider_kugou"),
    PickerChoice(LyricsProviderPref.YTM, LyricsProviderPref.YTM.displayName, stringResource(R.string.music_lyrics_desc_ytm), "music_lyrics_provider_ytm"),
)

@Composable
internal fun SettingsSwitchContent(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExpressiveIconBadge(icon = icon, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                )
            }
        }
        // onCheckedChange null: baris luar sudah toggle, Switch sendiri jadi target
        // kedua yang bikin sakelar nge-toggle dua kali (balik ke nilai semula).
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
        )
    }
}

@Composable
internal fun SettingsValueContent(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String,
    badge: String? = null,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExpressiveIconBadge(icon = icon, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!badge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun SettingsActionContent(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    destructive: Boolean = false,
    testTag: String? = null,
) {
    val titleColor = if (destructive) statusForegroundFor(StatusFailColor) else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExpressiveIconBadge(icon = icon, tint = if (destructive) statusForegroundFor(StatusFailColor) else MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun SettingsSliderContent(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    testTag: String? = null,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveIconBadge(icon = icon, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                style = MonoNumericStyle,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(range, steps) {
                    detectTapGestures { offset ->
                        val norm = (offset.x / widthPx).coerceIn(0f, 1f)
                        val raw = range.start + norm * (range.endInclusive - range.start)
                        currentOnValueChange(snapValue(raw, range, steps))
                    }
                }
                .pointerInput(range, steps) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val norm = (change.position.x / widthPx).coerceIn(0f, 1f)
                        val raw = range.start + norm * (range.endInclusive - range.start)
                        currentOnValueChange(snapValue(raw, range, steps))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                val trackH = 5.dp.toPx()
                val cy = size.height / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                )
                val activeW = (size.width * fraction).coerceIn(0f, size.width)
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(activeW, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                )
                drawCircle(
                    color = activeColor,
                    radius = 7.dp.toPx(),
                    center = Offset(activeW.coerceIn(7.dp.toPx(), size.width - 7.dp.toPx()), cy),
                )
            }
        }
    }
}

private fun snapValue(raw: Float, range: ClosedFloatingPointRange<Float>, steps: Int): Float {
    if (steps <= 0) return raw.coerceIn(range.start, range.endInclusive)
    val interval = (range.endInclusive - range.start) / (steps + 1)
    val idx = ((raw - range.start) / interval).roundToInt().coerceIn(0, steps + 1)
    return (range.start + idx * interval).coerceIn(range.start, range.endInclusive)
}

@Composable
internal fun LocaleLockedAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    val hostContext = LocalContext.current
    val hostConfig = LocalConfiguration.current
    val hostResources = LocalResources.current
    AlertDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = true),
        title = {
            CompositionLocalProvider(
                LocalContext provides hostContext,
                LocalConfiguration provides hostConfig,
                LocalResources provides hostResources,
            ) { title() }
        },
        text = {
            CompositionLocalProvider(
                LocalContext provides hostContext,
                LocalConfiguration provides hostConfig,
                LocalResources provides hostResources,
            ) { text() }
        },
        confirmButton = {
            CompositionLocalProvider(
                LocalContext provides hostContext,
                LocalConfiguration provides hostConfig,
                LocalResources provides hostResources,
            ) { confirmButton() }
        },
        dismissButton = dismissButton?.let { btn ->
            {
                CompositionLocalProvider(
                    LocalContext provides hostContext,
                    LocalConfiguration provides hostConfig,
                    LocalResources provides hostResources,
                ) { btn() }
            }
        },
    )
}

@Composable
internal fun <T> RadioPickerDialog(
    title: String,
    options: List<PickerChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    LocaleLockedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                options.forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (opt.testTag != null) Modifier.testTag(opt.testTag) else Modifier)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(opt.value) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = opt.value == selected, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(opt.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            if (!opt.subtitle.isNullOrBlank()) {
                                Text(
                                    opt.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (opt != options.last()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}
