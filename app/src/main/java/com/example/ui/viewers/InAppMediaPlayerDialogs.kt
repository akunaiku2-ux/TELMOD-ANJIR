/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * Dialog modular buat pemutar media: pemilih engine pemutar (ExoPlayer vs Vaultline Native MediaCodec), info teknis stream/decoder resolusi penuh yang jujur soal batas codec perangkat, dan helper pemilihan decoder hardware/software Media3.
 */

import androidx.annotation.OptIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.example.R
import com.example.ui.theme.MonoNumericStyle

/**
 * Real MediaCodecSelector honoring hardware-first vs software-first preference using platform codecs.
 */
@OptIn(UnstableApi::class)
internal fun createPreferredCodecSelector(preferSoftware: Boolean): MediaCodecSelector =
    MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
        val all = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
        if (all.size <= 1) {
            all
        } else {
            val (software, hardware) = all.partition { MediaPlayerLogic.isSoftwareCodecName(it.name) }
            if (preferSoftware) software + hardware else hardware + software
        }
    }

@Composable
internal fun PlayerEngineDialog(
    currentEngine: VideoEngineMode,
    preferSoftwareDecoder: Boolean,
    onSelectEngine: (VideoEngineMode) -> Unit,
    onToggleSoftwareDecoder: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        title = { Text(stringResource(R.string.player_engine_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EngineChoiceRow(
                    title = stringResource(R.string.player_engine_exo),
                    subtitle = stringResource(R.string.player_engine_exo_desc),
                    selected = currentEngine == VideoEngineMode.EXO_PLAYER,
                    testTag = "player_engine_exo_option",
                    onClick = {
                        onSelectEngine(VideoEngineMode.EXO_PLAYER)
                        onDismiss()
                    },
                )
                EngineChoiceRow(
                    title = stringResource(R.string.player_engine_native),
                    subtitle = stringResource(R.string.player_engine_native_desc),
                    selected = currentEngine == VideoEngineMode.VAULTLINE_NATIVE,
                    testTag = "player_engine_native_option",
                    onClick = {
                        onSelectEngine(VideoEngineMode.VAULTLINE_NATIVE)
                        onDismiss()
                    },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onToggleSoftwareDecoder(!preferSoftwareDecoder)
                            onDismiss()
                        }
                        .padding(vertical = 10.dp, horizontal = 8.dp)
                        .testTag("player_toggle_sw_decoder"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.player_decoder_pref_title),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(
                                if (preferSoftwareDecoder) R.string.player_decoder_sw_active
                                else R.string.player_decoder_hw_active,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (preferSoftwareDecoder) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.player_native_honest_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}

@Composable
private fun EngineChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun PlayerTechInfoDialog(
    info: StreamTechInfo,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        title = { Text(stringResource(R.string.player_stream_info_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TechInfoLine(
                    label = stringResource(R.string.player_info_engine),
                    value = if (info.engineMode == VideoEngineMode.VAULTLINE_NATIVE) {
                        stringResource(R.string.player_engine_native)
                    } else {
                        stringResource(R.string.player_engine_exo)
                    },
                )
                if (info.width > 0 && info.height > 0) {
                    val fpsLabel = if (info.fps > 1f) " @ %.2f fps".format(info.fps) else ""
                    val rotLabel = if (info.rotationDeg != 0) " (${info.rotationDeg}°)" else ""
                    val rawNote = if (info.rawWidth > 0 && info.rawHeight > 0 &&
                        (info.rawWidth != info.width || info.rawHeight != info.height)
                    ) {
                        " [coded ${info.rawWidth}×${info.rawHeight}]"
                    } else ""
                    TechInfoLine(
                        label = stringResource(R.string.player_info_resolution),
                        value = "${info.width}×${info.height}$fpsLabel$rotLabel$rawNote",
                    )
                }
                if (info.colorInfo.isNotBlank()) {
                    TechInfoLine(
                        label = stringResource(R.string.player_info_color),
                        value = info.colorInfo,
                    )
                }
                if (info.videoMime.isNotBlank()) {
                    TechInfoLine(label = stringResource(R.string.player_info_video_codec), value = info.videoMime)
                }
                if (info.videoDecoderName.isNotBlank()) {
                    val modeTag = when (info.videoIsHardware) {
                        true -> "HW"
                        false -> "SW"
                        null -> ""
                    }
                    TechInfoLine(
                        label = stringResource(R.string.player_info_decoder),
                        value = listOf(info.videoDecoderName, modeTag).filter { it.isNotBlank() }.joinToString(" · "),
                    )
                }
                if (info.videoBitrateBps > 0) {
                    TechInfoLine(
                        label = stringResource(R.string.player_info_bitrate),
                        value = MediaPlayerLogic.formatBitrate(info.videoBitrateBps),
                    )
                }
                if (info.audioMime.isNotBlank()) {
                    val details = buildString {
                        append(info.audioMime)
                        if (info.audioChannels > 0) append(" · ${info.audioChannels}ch")
                        if (info.audioSampleRateHz > 0) append(" · ${info.audioSampleRateHz} Hz")
                    }
                    TechInfoLine(label = stringResource(R.string.player_info_audio), value = details)
                }
                if (info.audioDecoderName.isNotBlank()) {
                    TechInfoLine(label = stringResource(R.string.player_info_audio_decoder), value = info.audioDecoderName)
                }
                info.warningNote?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.player_native_honest_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}

@Composable
private fun TechInfoLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoNumericStyle.copy(fontWeight = FontWeight.Medium))
    }
}
