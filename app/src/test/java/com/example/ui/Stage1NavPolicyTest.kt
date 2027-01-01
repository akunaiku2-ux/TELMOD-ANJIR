/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 1: kebijakan navigasi murni — urutan lima tab, matriks back Berkas,
 * konsumsi back Chat, dan default state. Semua fungsi di sini tidak
 * menyentuh Android/Compose supaya deterministik di JVM; perilaku layar
 * diikat ke kebijakan yang sama persis.
 */
class Stage1NavPolicyTest {

    @Test
    fun rootTabsAreExactlyHomeChatFilesMusicTools() {
        assertEquals(
            listOf(
                AppDestination.HOME,
                AppDestination.CHAT,
                AppDestination.FILES,
                AppDestination.MUSIC,
                AppDestination.TOOLS,
            ),
            ROOT_TAB_DESTINATIONS,
        )
    }

    @Test
    fun galleryIsNeverARootTab() {
        assertFalse(ROOT_TAB_DESTINATIONS.contains(AppDestination.GALLERY))
        assertFalse(ROOT_TAB_DESTINATIONS.contains(AppDestination.TRANSFERS))
    }

    @Test
    fun folderModeNeverInterceptsBack() {
        assertEquals(
            BerkasBackAction.FALL_THROUGH,
            berkasBackAction(BerkasMode.FOLDER, viaShortcut = false, origin = null),
        )
        assertEquals(
            BerkasBackAction.FALL_THROUGH,
            berkasBackAction(BerkasMode.FOLDER, viaShortcut = true, origin = AppDestination.HOME),
        )
    }

    @Test
    fun galleryViaShortcutReturnsToOriginTab() {
        assertEquals(
            BerkasBackAction.RETURN_TO_ORIGIN,
            berkasBackAction(BerkasMode.GALERI, viaShortcut = true, origin = AppDestination.HOME),
        )
        assertEquals(
            BerkasBackAction.RETURN_TO_ORIGIN,
            berkasBackAction(BerkasMode.GALERI, viaShortcut = true, origin = AppDestination.CHAT),
        )
        assertEquals(
            BerkasBackAction.RETURN_TO_ORIGIN,
            berkasBackAction(BerkasMode.GALERI, viaShortcut = true, origin = AppDestination.MUSIC),
        )
    }

    @Test
    fun galleryWithoutOriginFallsBackToFolderPane() {
        // Dibuka dari dalam Berkas sendiri: turun satu lapis ke Folder.
        assertEquals(
            BerkasBackAction.SWITCH_TO_FOLDER,
            berkasBackAction(BerkasMode.GALERI, viaShortcut = false, origin = null),
        )
        // Shortcut yatim (origin hilang) tidak boleh nyasar ke tab asing.
        assertEquals(
            BerkasBackAction.SWITCH_TO_FOLDER,
            berkasBackAction(BerkasMode.GALERI, viaShortcut = true, origin = null),
        )
        // Origin FILES sendiri bukan "tab asal" — tetap turun ke Folder.
        assertEquals(
            BerkasBackAction.SWITCH_TO_FOLDER,
            berkasBackAction(BerkasMode.GALERI, viaShortcut = true, origin = AppDestination.FILES),
        )
    }

    @Test
    fun chatBackOnlyConsumesNonAllFilters() {
        assertFalse(chatBackConsumes(ChatFilter.ALL))
        ChatFilter.entries.filter { it != ChatFilter.ALL }.forEach { filter ->
            assertTrue("$filter harus mengonsumsi satu back", chatBackConsumes(filter))
        }
    }

    @Test
    fun chatFilterStripHasEightEntriesInPlusOrder() {
        assertEquals(
            listOf(
                ChatFilter.ALL,
                ChatFilter.DM,
                ChatFilter.GROUPS,
                ChatFilter.SUPERGROUPS,
                ChatFilter.CHANNELS,
                ChatFilter.BOTS,
                ChatFilter.UNREAD,
                ChatFilter.FAVORITES,
            ),
            ChatFilter.entries,
        )
    }

    @Test
    fun freshUiStateStartsInFolderPaneAndAllFilter() {
        val state = MainUiState()
        assertEquals(BerkasMode.FOLDER, state.berkasMode)
        assertEquals(ChatFilter.ALL, state.chatFilter)
        assertFalse(state.berkasViaShortcut)
        assertNull(state.berkasShortcutOrigin)
    }
}
