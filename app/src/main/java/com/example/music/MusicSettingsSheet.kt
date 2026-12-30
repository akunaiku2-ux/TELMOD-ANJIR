/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Sheet menu pengaturan rinci klien YouTube Music (akses lewat tombol gear/slider di header tab Musik): mencakup pemutaran/crossfade/autoplay/layout, preferensi provider & tampilan lirik (Unison/BetterLyrics/SimpMusic/LRCLIB/NetEase/KuGou/YTM), perisai bebas iklan/pelacak + kategori SponsorBlock, serta region/bahasa katalog & bersihin riwayat tanpa duplikasi pengaturan sistem/cache di tab Alat Vaultline.
 */

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.VaultlineExpressiveShapes
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MusicSettingsSheet(
    state: MusicUiState,
    vm: MusicViewModel,
    onDismiss: () -> Unit,
    onOpenAudioFx: () -> Unit,
) {
    val lib = state.library
    var confirmResetStats by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = Dp.Unspecified,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 2.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.music_settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.music_settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("music_settings_close_button"),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. Privacy, Ad-Block & SponsorBlock Shield (ON by default)
                item(key = "sec_privacy") {
                    SettingsGroupCard(
                        title = stringResource(R.string.music_settings_sec_privacy),
                        icon = Icons.Outlined.Shield,
                    ) {
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Shield,
                            title = stringResource(R.string.music_settings_adblock_title),
                            subtitle = stringResource(R.string.music_settings_adblock_desc),
                            checked = lib.adBlockEnabled,
                            onCheckedChange = vm::setAdBlockEnabled,
                            testTag = "music_toggle_adblock",
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.VisibilityOff,
                            title = stringResource(R.string.music_settings_tracking_title),
                            subtitle = stringResource(R.string.music_settings_tracking_desc),
                            checked = lib.stripTrackingEnabled,
                            onCheckedChange = vm::setStripTrackingEnabled,
                            testTag = "music_toggle_strip_tracking",
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.FastForward,
                            title = stringResource(R.string.music_settings_sponsorblock_title),
                            subtitle = stringResource(R.string.music_settings_sponsorblock_desc),
                            checked = lib.sponsorBlockEnabled,
                            onCheckedChange = vm::setSponsorBlockEnabled,
                            testTag = "music_toggle_sponsorblock",
                        )
                        if (lib.sponsorBlockEnabled) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val catLabels = listOf(
                                    "sponsor" to R.string.music_sb_sponsor,
                                    "intro" to R.string.music_sb_intro,
                                    "outro" to R.string.music_sb_outro,
                                    "music_offtopic" to R.string.music_sb_offtopic,
                                )
                                catLabels.forEach { (cat, resId) ->
                                    val selected = cat in lib.sponsorBlockCategories
                                    FilterChip(
                                        selected = selected,
                                        onClick = { vm.toggleSponsorBlockCategory(cat) },
                                        label = { Text(stringResource(resId)) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("music_sb_cat_$cat"),
                                    )
                                }
                            }
                        }
                        if (lib.adBlockEnabled && lib.stripTrackingEnabled) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StatusOkColor.copy(alpha = 0.12f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = StatusOkColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.music_settings_shield_active),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusOkColor,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                // 2. Playback & Audio Behavior
                item(key = "sec_playback") {
                    SettingsGroupCard(
                        title = stringResource(R.string.music_settings_sec_playback),
                        icon = Icons.Outlined.PlayCircleOutline,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.music_crossfade_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (lib.crossfadeSec == 0) {
                                        stringResource(R.string.music_crossfade_off)
                                    } else {
                                        stringResource(R.string.music_crossfade_sec, lib.crossfadeSec)
                                    },
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Slider(
                                value = lib.crossfadeSec.toFloat(),
                                onValueChange = { vm.setCrossfadeSeconds(it.roundToInt()) },
                                valueRange = 0f..12f,
                                steps = 11,
                                modifier = Modifier.testTag("music_settings_crossfade_slider"),
                            )
                        }
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.GraphicEq,
                            title = stringResource(R.string.music_gapless_label),
                            subtitle = stringResource(R.string.music_settings_gapless_desc),
                            checked = lib.gaplessEnabled,
                            onCheckedChange = vm::setGaplessEnabled,
                            testTag = "music_toggle_gapless",
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.MusicNote,
                            title = stringResource(R.string.music_normalize_volume),
                            subtitle = stringResource(R.string.music_settings_normalize_desc),
                            checked = lib.normalizeVolumeEnabled,
                            onCheckedChange = vm::setNormalizeVolume,
                            testTag = "music_toggle_normalize",
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.FastForward,
                            title = stringResource(R.string.music_skip_silence),
                            subtitle = stringResource(R.string.music_settings_skip_silence_desc),
                            checked = lib.skipSilenceEnabled,
                            onCheckedChange = vm::setSkipSilence,
                            testTag = "music_toggle_skip_silence",
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.PlayCircleOutline,
                            title = stringResource(R.string.music_settings_autoplay_title),
                            subtitle = stringResource(R.string.music_settings_autoplay_desc),
                            checked = lib.autoplayEnabled,
                            onCheckedChange = vm::setAutoplayEnabled,
                            testTag = "music_toggle_autoplay",
                        )
                        SettingsRowDivider()
                        // Player layout selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.ViewAgenda, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = stringResource(R.string.music_layout_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlayerLayoutStyle.entries.forEach { style ->
                                    val label = if (style == PlayerLayoutStyle.CLASSIC) {
                                        R.string.music_layout_classic
                                    } else {
                                        R.string.music_layout_centered
                                    }
                                    FilterChip(
                                        selected = lib.playerLayout == style,
                                        onClick = { vm.setPlayerLayout(style) },
                                        label = { Text(stringResource(label)) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }
                        SettingsRowDivider()
                        // Radio mode selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.music_settings_radio_mode),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                RadioMode.entries.forEach { mode ->
                                    val labelRes = when (mode) {
                                        RadioMode.NORMAL -> R.string.music_radio_normal
                                        RadioMode.FAMILIAR -> R.string.music_radio_familiar
                                        RadioMode.DISCOVER -> R.string.music_radio_discover
                                        RadioMode.DEEP_CUTS -> R.string.music_radio_deep
                                    }
                                    FilterChip(
                                        selected = state.radioMode == mode,
                                        onClick = { vm.setRadioMode(mode) },
                                        label = { Text(stringResource(labelRes)) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }
                        if (state.currentTrack != null) {
                            SettingsRowDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clickable {
                                        onDismiss()
                                        onOpenAudioFx()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("music_settings_open_fx_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Outlined.Equalizer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = stringResource(R.string.music_fx_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // 3. Lyrics Engine (Aeri x BitChord)
                item(key = "sec_lyrics") {
                    SettingsGroupCard(
                        title = stringResource(R.string.music_settings_sec_lyrics),
                        icon = Icons.Outlined.Lyrics,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.music_settings_lyrics_provider),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.music_settings_lyrics_provider_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LyricsProviderPref.entries.forEach { pref ->
                                    FilterChip(
                                        selected = lib.lyricsProviderPref == pref,
                                        onClick = { vm.setLyricsProviderPref(pref) },
                                        label = {
                                            Text(
                                                if (pref == LyricsProviderPref.AUTO) {
                                                    stringResource(R.string.music_lyrics_provider_auto)
                                                } else {
                                                    pref.displayName
                                                },
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("music_lyrics_provider_${pref.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Translate,
                            title = stringResource(R.string.music_lyrics_romanize),
                            subtitle = stringResource(R.string.music_settings_romanize_desc),
                            checked = lib.romanizeLyrics,
                            onCheckedChange = { vm.toggleRomanizeLyrics() },
                            testTag = "music_toggle_romanize",
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Translate,
                            title = stringResource(R.string.music_settings_lyrics_translation),
                            subtitle = stringResource(R.string.music_settings_lyrics_translation_desc),
                            checked = lib.showLyricsTranslation,
                            onCheckedChange = { vm.toggleShowLyricsTranslation() },
                            testTag = "music_toggle_lyrics_translation",
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Lyrics,
                            title = stringResource(R.string.music_lyrics_blur),
                            subtitle = stringResource(R.string.music_settings_lyrics_blur_desc),
                            checked = lib.blurInactiveLyrics,
                            onCheckedChange = { vm.toggleBlurInactiveLyrics() },
                            testTag = "music_toggle_lyrics_blur",
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.ViewAgenda,
                            title = stringResource(R.string.music_settings_lyrics_center),
                            subtitle = stringResource(R.string.music_settings_lyrics_center_desc),
                            checked = lib.lyricsCenterAlign,
                            onCheckedChange = { vm.toggleLyricsCenterAlign() },
                            testTag = "music_toggle_lyrics_center",
                        )
                        SettingsRowDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.music_settings_lyrics_size),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${(lib.lyricsFontScale * 100).roundToInt()}%",
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Slider(
                                value = lib.lyricsFontScale,
                                onValueChange = vm::setLyricsFontScale,
                                valueRange = 0.85f..1.35f,
                                steps = 4,
                                modifier = Modifier.testTag("music_settings_lyrics_size_slider"),
                            )
                        }
                    }
                }

                // 4. Content, Region & Language
                item(key = "sec_content") {
                    SettingsGroupCard(
                        title = stringResource(R.string.music_settings_sec_content),
                        icon = Icons.Outlined.Public,
                    ) {
                        SettingsSwitchRow(
                            icon = Icons.Outlined.MusicNote,
                            title = stringResource(R.string.music_settings_audio_only_title),
                            subtitle = stringResource(R.string.music_settings_audio_only_desc),
                            checked = lib.preferAudioOnly,
                            onCheckedChange = vm::setPreferAudioOnly,
                            testTag = "music_toggle_audio_only",
                        )
                        SettingsRowDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = stringResource(R.string.music_settings_region),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val regions = listOf(null to R.string.music_quality_auto_label, "ID" to null, "US" to null, "JP" to null, "KR" to null, "GB" to null)
                                regions.forEach { (code, res) ->
                                    FilterChip(
                                        selected = lib.regionOverride == code,
                                        onClick = { vm.setRegionOverride(code) },
                                        label = { Text(if (res != null) stringResource(res) else code.orEmpty()) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }
                        SettingsRowDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = stringResource(R.string.music_settings_language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val langs = listOf(null to R.string.music_quality_auto_label, "id" to null, "en" to null, "ja" to null, "ko" to null)
                                langs.forEach { (code, res) ->
                                    FilterChip(
                                        selected = lib.languageOverride == code,
                                        onClick = { vm.setLanguageOverride(code) },
                                        label = { Text(if (res != null) stringResource(res) else code.orEmpty().uppercase()) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. History & Stats Cleanup + Note about Vaultline Tools Hub
                item(key = "sec_history") {
                    SettingsGroupCard(
                        title = stringResource(R.string.music_settings_sec_history),
                        icon = Icons.Outlined.History,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = vm::clearSearchHistory,
                                enabled = lib.searchHistory.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("music_clear_search_history_btn"),
                            ) {
                                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.music_search_clear_history),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = { confirmResetStats = true },
                                enabled = lib.playCounts.isNotEmpty() || lib.history.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("music_reset_stats_btn"),
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.music_settings_reset_stats),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Subtle pointer so users know Storage / Cache / Google Account / Quality live in Vaultline Tools
                item(key = "tools_pointer") {
                    Surface(
                        shape = RoundedCornerShape(VaultlineExpressiveShapes.cardStandard),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.music_settings_tools_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (confirmResetStats) {
        AlertDialog(
            onDismissRequest = { confirmResetStats = false },
            title = { Text(stringResource(R.string.music_settings_reset_stats)) },
            text = { Text(stringResource(R.string.music_settings_reset_stats_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmResetStats = false
                        vm.resetListeningStats()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.action_delete))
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
private fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Surface(
            shape = RoundedCornerShape(VaultlineExpressiveShapes.cardStandard),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.20f),
        modifier = Modifier.padding(horizontal = 14.dp),
    )
}
