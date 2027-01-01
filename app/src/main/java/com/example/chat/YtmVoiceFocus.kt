/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.chat

import com.example.music.MusicViewModel

/**
 * Handoff `AudioFocus` antara catatan suara chat dan pemutar YTM Vaultline:
 * rekam/putar voice note mem-pause YTM; selesai, YTM dilanjutkan HANYA bila
 * pause dilakukan oleh kita (pengguna tidak menekan pause manual di tengah).
 */
object YtmVoiceFocus {

    @Volatile
    private var musicViewModel: MusicViewModel? = null

    fun attach(viewModel: MusicViewModel?) {
        musicViewModel = viewModel
    }

    /** Pause YTM bila sedang bunyi. Kembalikan true bila kita yang mem-pause. */
    fun pauseForVoiceNote(): Boolean {
        val vm = musicViewModel ?: return false
        val playing = runCatching { vm.state.value.isPlaying }.getOrDefault(false)
        if (!playing) return false
        runCatching { vm.togglePlayPause() }
        return true
    }

    /** Kembalikan YTM hanya bila [wasPlayingByUs] true dan belum bunyi lagi. */
    fun restoreAfterVoiceNote(wasPlayingByUs: Boolean) {
        if (!wasPlayingByUs) return
        val vm = musicViewModel ?: return
        val playing = runCatching { vm.state.value.isPlaying }.getOrDefault(false)
        if (!playing) {
            runCatching { vm.togglePlayPause() }
        }
    }
}
