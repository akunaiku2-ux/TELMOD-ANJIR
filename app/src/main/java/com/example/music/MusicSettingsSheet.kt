/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Sheet pengaturan rinci klien YouTube Music yang sudah dirombak rapi pakai bahasa desain Vaultline M3 Expressive: segmented item tanpa border, ikon netral seragam, slider tipis minimalis tanpa titik-titik berisik, grid 2x2 rata, dialog radio untuk provider lirik/wilayah/bahasa, plus penguncian locale agar isi ModalBottomSheet & AlertDialog selalu sinkron sama bahasa aplikasi.
 */

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.R
import com.example.ui.components.ConnectedOption
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultlineConnectedButtonGroup
import com.example.ui.components.VaultlineSegmentedColumn
import com.example.ui.components.VaultlineSegmentedItem
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusFailColor
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.theme.statusForegroundFor
import kotlin.math.roundToInt

private data class PickerChoice<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
    val testTag: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicSettingsSheet(
    state: MusicUiState,
    vm: MusicViewModel,
    onDismiss: () -> Unit,
    onOpenAudioFx: () -> Unit,
) {
    val lib = state.library
    var confirmResetStats by remember { mutableStateOf(false) }
    var showLyricsProviderDialog by remember { mutableStateOf(false) }
    var showRegionDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    // Capture localized context/resources before entering ModalBottomSheet's separate Dialog window
    val hostContext = LocalContext.current
    val hostConfig = LocalConfiguration.current
    val hostResources = LocalResources.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 600.dp,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            )
        },
    ) {
        CompositionLocalProvider(
            LocalContext provides hostContext,
            LocalConfiguration provides hostConfig,
            LocalResources provides hostResources,
        ) {
            val lyricsProviderOptions = listOf(
                PickerChoice(
                    value = LyricsProviderPref.AUTO,
                    label = stringResource(R.string.music_lyrics_provider_auto),
                    subtitle = stringResource(R.string.music_lyrics_desc_auto),
                    testTag = "music_lyrics_provider_auto",
                ),
                PickerChoice(
                    value = LyricsProviderPref.UNISON,
                    label = LyricsProviderPref.UNISON.displayName,
                    subtitle = stringResource(R.string.music_lyrics_desc_unison),
                    testTag = "music_lyrics_provider_unison",
                ),
                PickerChoice(
                    value = LyricsProviderPref.BETTER_LYRICS,
                    label = LyricsProviderPref.BETTER_LYRICS.displayName,
                    subtitle = stringResource(R.string.music_lyrics_desc_better),
                    testTag = "music_lyrics_provider_better_lyrics",
                ),
                PickerChoice(
                    value = LyricsProviderPref.SIMP_MUSIC,
                    label = LyricsProviderPref.SIMP_MUSIC.displayName,
                    subtitle = stringResource(R.string.music_lyrics_desc_simp),
                    testTag = "music_lyrics_provider_simp_music",
                ),
                PickerChoice(
                    value = LyricsProviderPref.LRCLIB,
                    label = LyricsProviderPref.LRCLIB.displayName,
                    subtitle = stringResource(R.string.music_lyrics_desc_lrclib),
                    testTag = "music_lyrics_provider_lrclib",
                ),
                PickerChoice(
                    value = LyricsProviderPref.NETEASE,
                    label = LyricsProviderPref.NETEASE.displayName,
                    subtitle = stringResource(R.string.music_lyrics_desc_netease),
                    testTag = "music_lyrics_provider_netease",
                ),
                PickerChoice(
                    value = LyricsProviderPref.KUGOU,
                    label = LyricsProviderPref.KUGOU.displayName,
                    subtitle = stringResource(R.string.music_lyrics_desc_kugou),
                    testTag = "music_lyrics_provider_kugou",
                ),
                PickerChoice(
                    value = LyricsProviderPref.YTM,
                    label = LyricsProviderPref.YTM.displayName,
                    subtitle = stringResource(R.string.music_lyrics_desc_ytm),
                    testTag = "music_lyrics_provider_ytm",
                ),
            )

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

            val activeLyricsLabel = lyricsProviderOptions.firstOrNull { it.value == lib.lyricsProviderPref }?.label
                ?: lib.lyricsProviderPref.displayName
            val activeRegionLabel = regionOptions.firstOrNull { it.value == lib.regionOverride }?.label
                ?: lib.regionOverride.orEmpty()
            val activeLanguageLabel = languageOptions.firstOrNull { it.value == lib.languageOverride }?.label
                ?: lib.languageOverride.orEmpty().uppercase()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.music_settings_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.music_settings_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("music_settings_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // 1. Privacy, Ad-Block & SponsorBlock
                    item(key = "sec_privacy") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeader(title = stringResource(R.string.music_settings_sec_privacy))
                            VaultlineSegmentedColumn {
                                VaultlineSegmentedItem(
                                    index = 0,
                                    count = 3,
                                    onClick = { vm.setAdBlockEnabled(!lib.adBlockEnabled) },
                                    modifier = Modifier.testTag("music_toggle_adblock"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.Shield,
                                        title = stringResource(R.string.music_settings_adblock_title),
                                        subtitle = stringResource(R.string.music_settings_adblock_desc),
                                        checked = lib.adBlockEnabled,
                                        onCheckedChange = vm::setAdBlockEnabled,
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 1,
                                    count = 3,
                                    onClick = { vm.setStripTrackingEnabled(!lib.stripTrackingEnabled) },
                                    modifier = Modifier.testTag("music_toggle_strip_tracking"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.VisibilityOff,
                                        title = stringResource(R.string.music_settings_tracking_title),
                                        subtitle = stringResource(R.string.music_settings_tracking_desc),
                                        checked = lib.stripTrackingEnabled,
                                        onCheckedChange = vm::setStripTrackingEnabled,
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 2,
                                    count = 3,
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { vm.setSponsorBlockEnabled(!lib.sponsorBlockEnabled) }
                                                .testTag("music_toggle_sponsorblock"),
                                        ) {
                                            SettingsSwitchContent(
                                                icon = Icons.Outlined.FastForward,
                                                title = stringResource(R.string.music_settings_sponsorblock_title),
                                                subtitle = stringResource(R.string.music_settings_sponsorblock_desc),
                                                checked = lib.sponsorBlockEnabled,
                                                onCheckedChange = vm::setSponsorBlockEnabled,
                                            )
                                        }
                                        AnimatedVisibility(
                                            visible = lib.sponsorBlockEnabled,
                                            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                                            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                                        ) {
                                            val row1 = listOf(
                                                "sponsor" to R.string.music_sb_sponsor,
                                                "intro" to R.string.music_sb_intro,
                                            )
                                            val row2 = listOf(
                                                "outro" to R.string.music_sb_outro,
                                                "music_offtopic" to R.string.music_sb_offtopic,
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                listOf(row1, row2).forEach { pair ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        pair.forEach { (cat, resId) ->
                                                            TonalToggleTile(
                                                                label = stringResource(resId),
                                                                selected = cat in lib.sponsorBlockCategories,
                                                                onClick = { vm.toggleSponsorBlockCategory(cat) },
                                                                showCheck = true,
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .testTag("music_sb_cat_$cat"),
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

                    // 2. Playback & Audio Behavior
                    item(key = "sec_playback") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeader(title = stringResource(R.string.music_settings_sec_playback))
                            VaultlineSegmentedColumn {
                                VaultlineSegmentedItem(index = 0, count = 8) {
                                    SettingsSliderContent(
                                        title = stringResource(R.string.music_crossfade_title),
                                        valueLabel = if (lib.crossfadeSec == 0) {
                                            stringResource(R.string.music_crossfade_off)
                                        } else {
                                            stringResource(R.string.music_crossfade_sec, lib.crossfadeSec)
                                        },
                                        value = lib.crossfadeSec.toFloat(),
                                        valueRange = 0f..12f,
                                        stepSize = 1f,
                                        onValueChange = { vm.setCrossfadeSeconds(it.roundToInt()) },
                                        testTag = "music_settings_crossfade_slider",
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 1,
                                    count = 8,
                                    onClick = { vm.setGaplessEnabled(!lib.gaplessEnabled) },
                                    modifier = Modifier.testTag("music_toggle_gapless"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.GraphicEq,
                                        title = stringResource(R.string.music_gapless_label),
                                        subtitle = stringResource(R.string.music_settings_gapless_desc),
                                        checked = lib.gaplessEnabled,
                                        onCheckedChange = vm::setGaplessEnabled,
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 2,
                                    count = 8,
                                    onClick = { vm.setNormalizeVolume(!lib.normalizeVolumeEnabled) },
                                    modifier = Modifier.testTag("music_toggle_normalize"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.Tune,
                                        title = stringResource(R.string.music_normalize_volume),
                                        subtitle = stringResource(R.string.music_settings_normalize_desc),
                                        checked = lib.normalizeVolumeEnabled,
                                        onCheckedChange = vm::setNormalizeVolume,
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 3,
                                    count = 8,
                                    onClick = { vm.setSkipSilence(!lib.skipSilenceEnabled) },
                                    modifier = Modifier.testTag("music_toggle_skip_silence"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.SkipNext,
                                        title = stringResource(R.string.music_skip_silence),
                                        subtitle = stringResource(R.string.music_settings_skip_silence_desc),
                                        checked = lib.skipSilenceEnabled,
                                        onCheckedChange = vm::setSkipSilence,
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 4,
                                    count = 8,
                                    onClick = { vm.setAutoplayEnabled(!lib.autoplayEnabled) },
                                    modifier = Modifier.testTag("music_toggle_autoplay"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.Radio,
                                        title = stringResource(R.string.music_settings_autoplay_title),
                                        subtitle = stringResource(R.string.music_settings_autoplay_desc),
                                        checked = lib.autoplayEnabled,
                                        onCheckedChange = vm::setAutoplayEnabled,
                                    )
                                }
                                VaultlineSegmentedItem(index = 5, count = 8) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            ExpressiveIconBadge(
                                                icon = Icons.Outlined.ViewAgenda,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            )
                                            Text(
                                                text = stringResource(R.string.music_layout_label),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        VaultlineConnectedButtonGroup(
                                            options = listOf(
                                                ConnectedOption(
                                                    value = PlayerLayoutStyle.CLASSIC,
                                                    label = stringResource(R.string.music_layout_classic),
                                                    testTag = "music_layout_classic",
                                                ),
                                                ConnectedOption(
                                                    value = PlayerLayoutStyle.CENTERED,
                                                    label = stringResource(R.string.music_layout_centered),
                                                    testTag = "music_layout_centered",
                                                ),
                                            ),
                                            selected = lib.playerLayout,
                                            onSelect = vm::setPlayerLayout,
                                        )
                                    }
                                }
                                VaultlineSegmentedItem(index = 6, count = 8) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.music_settings_radio_mode),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        val row1 = listOf(
                                            RadioMode.NORMAL to R.string.music_radio_normal,
                                            RadioMode.FAMILIAR to R.string.music_radio_familiar,
                                        )
                                        val row2 = listOf(
                                            RadioMode.DISCOVER to R.string.music_radio_discover,
                                            RadioMode.DEEP_CUTS to R.string.music_radio_deep,
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(row1, row2).forEach { pair ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    pair.forEach { (mode, resId) ->
                                                        TonalToggleTile(
                                                            label = stringResource(resId),
                                                            selected = state.radioMode == mode,
                                                            onClick = { vm.setRadioMode(mode) },
                                                            showCheck = false,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .testTag("music_radio_mode_${mode.name.lowercase()}"),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                VaultlineSegmentedItem(
                                    index = 7,
                                    count = 8,
                                    onClick = {
                                        onDismiss()
                                        onOpenAudioFx()
                                    },
                                    modifier = Modifier.testTag("music_settings_open_fx_btn"),
                                ) {
                                    SettingsValueContent(
                                        icon = Icons.Outlined.Equalizer,
                                        title = stringResource(R.string.music_fx_title),
                                        value = null,
                                    )
                                }
                            }
                        }
                    }

                    // 3. Lyrics Engine
                    item(key = "sec_lyrics") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeader(title = stringResource(R.string.music_settings_sec_lyrics))
                            VaultlineSegmentedColumn {
                                VaultlineSegmentedItem(
                                    index = 0,
                                    count = 6,
                                    onClick = { showLyricsProviderDialog = true },
                                    modifier = Modifier.testTag("music_lyrics_provider_row"),
                                ) {
                                    SettingsValueContent(
                                        icon = Icons.Outlined.Lyrics,
                                        title = stringResource(R.string.music_settings_lyrics_provider),
                                        subtitle = stringResource(R.string.music_settings_lyrics_provider_desc),
                                        value = activeLyricsLabel,
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 1,
                                    count = 6,
                                    onClick = vm::toggleRomanizeLyrics,
                                    modifier = Modifier.testTag("music_toggle_romanize"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.Spellcheck,
                                        title = stringResource(R.string.music_lyrics_romanize),
                                        subtitle = stringResource(R.string.music_settings_romanize_desc),
                                        checked = lib.romanizeLyrics,
                                        onCheckedChange = { vm.toggleRomanizeLyrics() },
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 2,
                                    count = 6,
                                    onClick = vm::toggleShowLyricsTranslation,
                                    modifier = Modifier.testTag("music_toggle_lyrics_translation"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.Translate,
                                        title = stringResource(R.string.music_settings_lyrics_translation),
                                        subtitle = stringResource(R.string.music_settings_lyrics_translation_desc),
                                        checked = lib.showLyricsTranslation,
                                        onCheckedChange = { vm.toggleShowLyricsTranslation() },
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 3,
                                    count = 6,
                                    onClick = vm::toggleBlurInactiveLyrics,
                                    modifier = Modifier.testTag("music_toggle_lyrics_blur"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.BlurOn,
                                        title = stringResource(R.string.music_lyrics_blur),
                                        subtitle = stringResource(R.string.music_settings_lyrics_blur_desc),
                                        checked = lib.blurInactiveLyrics,
                                        onCheckedChange = { vm.toggleBlurInactiveLyrics() },
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 4,
                                    count = 6,
                                    onClick = vm::toggleLyricsCenterAlign,
                                    modifier = Modifier.testTag("music_toggle_lyrics_center"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.FormatAlignCenter,
                                        title = stringResource(R.string.music_settings_lyrics_center),
                                        subtitle = stringResource(R.string.music_settings_lyrics_center_desc),
                                        checked = lib.lyricsCenterAlign,
                                        onCheckedChange = { vm.toggleLyricsCenterAlign() },
                                    )
                                }
                                VaultlineSegmentedItem(index = 5, count = 6) {
                                    SettingsSliderContent(
                                        title = stringResource(R.string.music_settings_lyrics_size),
                                        valueLabel = "${(lib.lyricsFontScale * 100).roundToInt()}%",
                                        value = lib.lyricsFontScale,
                                        valueRange = 0.85f..1.35f,
                                        stepSize = 0.05f,
                                        onValueChange = vm::setLyricsFontScale,
                                        testTag = "music_settings_lyrics_size_slider",
                                    )
                                }
                            }
                        }
                    }

                    // 4. Content, Region & Language
                    item(key = "sec_content") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeader(title = stringResource(R.string.music_settings_sec_content))
                            VaultlineSegmentedColumn {
                                VaultlineSegmentedItem(
                                    index = 0,
                                    count = 3,
                                    onClick = { vm.setPreferAudioOnly(!lib.preferAudioOnly) },
                                    modifier = Modifier.testTag("music_toggle_audio_only"),
                                ) {
                                    SettingsSwitchContent(
                                        icon = Icons.Outlined.MusicNote,
                                        title = stringResource(R.string.music_settings_audio_only_title),
                                        subtitle = stringResource(R.string.music_settings_audio_only_desc),
                                        checked = lib.preferAudioOnly,
                                        onCheckedChange = vm::setPreferAudioOnly,
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 1,
                                    count = 3,
                                    onClick = { showRegionDialog = true },
                                    modifier = Modifier.testTag("music_region_row"),
                                ) {
                                    SettingsValueContent(
                                        icon = Icons.Outlined.Public,
                                        title = stringResource(R.string.music_settings_region),
                                        value = activeRegionLabel,
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 2,
                                    count = 3,
                                    onClick = { showLanguageDialog = true },
                                    modifier = Modifier.testTag("music_language_row"),
                                ) {
                                    SettingsValueContent(
                                        icon = Icons.Outlined.Language,
                                        title = stringResource(R.string.music_settings_language),
                                        value = activeLanguageLabel,
                                    )
                                }
                            }
                        }
                    }

                    // 5. History & Data (full-width rows — zero truncation!)
                    item(key = "sec_history") {
                        val hasHistory = lib.searchHistory.isNotEmpty()
                        val hasStats = lib.playCounts.isNotEmpty() || lib.history.isNotEmpty()
                        val trackCount = maxOf(lib.playCounts.size, lib.history.size)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionHeader(title = stringResource(R.string.music_settings_sec_history))
                            VaultlineSegmentedColumn {
                                VaultlineSegmentedItem(
                                    index = 0,
                                    count = 2,
                                    onClick = if (hasHistory) vm::clearSearchHistory else null,
                                    modifier = Modifier
                                        .alpha(if (hasHistory) 1f else 0.5f)
                                        .testTag("music_clear_search_history_btn"),
                                ) {
                                    SettingsActionRowContent(
                                        icon = Icons.Outlined.History,
                                        title = stringResource(R.string.music_search_clear_history),
                                        trailingBadge = stringResource(R.string.music_settings_history_count, lib.searchHistory.size),
                                        destructive = false,
                                    )
                                }
                                VaultlineSegmentedItem(
                                    index = 1,
                                    count = 2,
                                    onClick = if (hasStats) ({ confirmResetStats = true }) else null,
                                    modifier = Modifier
                                        .alpha(if (hasStats) 1f else 0.5f)
                                        .testTag("music_reset_stats_btn"),
                                ) {
                                    SettingsActionRowContent(
                                        icon = Icons.Outlined.DeleteOutline,
                                        title = stringResource(R.string.music_settings_reset_stats),
                                        trailingBadge = stringResource(R.string.music_settings_stats_count, trackCount),
                                        destructive = hasStats,
                                    )
                                }
                            }
                        }
                    }

                    // Quiet canvas note pointing to Vaultline Tools (no nested box)
                    item(key = "tools_pointer") {
                        Text(
                            text = stringResource(R.string.music_settings_tools_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            if (showLyricsProviderDialog) {
                RadioPickerDialog(
                    title = stringResource(R.string.music_settings_lyrics_provider),
                    options = lyricsProviderOptions,
                    selected = lib.lyricsProviderPref,
                    onSelect = {
                        vm.setLyricsProviderPref(it)
                        showLyricsProviderDialog = false
                    },
                    onDismiss = { showLyricsProviderDialog = false },
                )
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

            if (confirmResetStats) {
                AlertDialog(
                    onDismissRequest = { confirmResetStats = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    shape = RoundedCornerShape(VaultlineExpressiveShapes.dialog),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    title = { Text(stringResource(R.string.music_settings_reset_stats)) },
                    text = { Text(stringResource(R.string.music_settings_reset_stats_confirm)) },
                    confirmButton = {
                        Button(
                            onClick = {
                                confirmResetStats = false
                                vm.resetListeningStats()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.action_delete))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { confirmResetStats = false },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchContent(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveIconBadge(
            icon = icon,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsValueContent(
    icon: ImageVector,
    title: String,
    value: String? = null,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveIconBadge(
            icon = icon,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsActionRowContent(
    icon: ImageVector,
    title: String,
    trailingBadge: String,
    destructive: Boolean,
) {
    val accent = if (destructive) statusForegroundFor(StatusFailColor) else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveIconBadge(
            icon = icon,
            tint = if (destructive) statusForegroundFor(StatusFailColor) else MaterialTheme.colorScheme.onSurfaceVariant,
            containerColor = if (destructive) StatusFailColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = trailingBadge,
            style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun TonalToggleTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    showCheck: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(160),
        label = "tile_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "tile_fg",
    )
    val radius by animateDpAsState(
        targetValue = if (selected) 14.dp else 10.dp,
        animationSpec = tween(160),
        label = "tile_radius",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(radius),
        color = bg,
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (showCheck && selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Clean minimalist thin-track slider matching Vaultline's calm design language
 * (no bulky vertical-bar M3 thumb, no noisy step dots, crisp 48dp touch target).
 */
@Composable
private fun SettingsSliderContent(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepSize: Float,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val thumbColor = MaterialTheme.colorScheme.primary
    val thumbHaloColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    var isDragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableStateOf(1) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 9.5.dp else 8.dp,
        animationSpec = tween(120),
        label = "slider_thumb",
    )

    fun mapOffsetToValue(xPx: Float): Float {
        val ratio = (xPx / trackWidthPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val raw = valueRange.start + ratio * span
        val snapped = if (stepSize > 0f) {
            val steps = ((raw - valueRange.start) / stepSize).roundToInt()
            valueRange.start + steps * stepSize
        } else {
            raw
        }
        return snapped.coerceIn(valueRange.start, valueRange.endInclusive)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = valueLabel,
                style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .onSizeChanged { trackWidthPx = it.width }
                .pointerInput(valueRange, stepSize) {
                    detectTapGestures { offset ->
                        onValueChange(mapOffsetToValue(offset.x))
                    }
                }
                .pointerInput(valueRange, stepSize) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            onValueChange(mapOffsetToValue(offset.x))
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            onValueChange(mapOffsetToValue(change.position.x))
                        },
                    )
                }
                .testTag(testTag),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
            ) {
                val trackH = 4.dp.toPx()
                val cy = size.height / 2f
                val pad = 9.dp.toPx()
                val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                val activeW = usableW * fraction
                val r = CornerRadius(trackH / 2f, trackH / 2f)

                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(pad, cy - trackH / 2f),
                    size = Size(usableW, trackH),
                    cornerRadius = r,
                )
                if (activeW > 0f) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(pad, cy - trackH / 2f),
                        size = Size(activeW, trackH),
                        cornerRadius = r,
                    )
                }
                val cx = pad + activeW
                if (isDragging) {
                    drawCircle(
                        color = thumbHaloColor,
                        radius = 16.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                }
                drawCircle(
                    color = thumbColor,
                    radius = thumbRadius.toPx(),
                    center = Offset(cx, cy),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> RadioPickerDialog(
    title: String,
    options: List<PickerChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val hostContext = LocalContext.current
    val hostConfig = LocalConfiguration.current
    val hostResources = LocalResources.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 600.dp,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            )
        },
    ) {
        CompositionLocalProvider(
            LocalContext provides hostContext,
            LocalConfiguration provides hostConfig,
            LocalResources provides hostResources,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    VaultlineSegmentedColumn {
                        options.forEachIndexed { idx, opt ->
                            val isSelected = opt.value == selected
                            VaultlineSegmentedItem(
                                index = idx,
                                count = options.size,
                                onClick = { onSelect(opt.value) },
                                modifier = if (opt.testTag != null) Modifier.testTag(opt.testTag) else Modifier,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            else Color.Transparent,
                                        )
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = null,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = opt.label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (!opt.subtitle.isNullOrBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = opt.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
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
