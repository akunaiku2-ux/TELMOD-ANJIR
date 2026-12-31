/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Ngetes pagar regresi playback yang rawan ke-skip: request lawas, unduhan kepotong, dan save pustaka yang datangnya nggak berurutan.
 */

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MusicPlaybackRegressionTest {
    @Test
    fun requestGenerationRejectsOlderResultsAfterNewRequestOrSessionChange() {
        val requests = MusicRequestGeneration()
        val first = requests.next()
        val second = requests.next()

        assertFalse(requests.isCurrent(first))
        assertTrue(requests.isCurrent(second))

        requests.invalidate()

        assertFalse(requests.isCurrent(second))
    }

    @Test
    fun knownLengthDownloadsRequireEveryExpectedByte() {
        assertTrue(isDownloadLengthComplete(1_000L, 1_000L))
        assertFalse(isDownloadLengthComplete(999L, 1_000L))
        assertTrue(isDownloadLengthComplete(4_096L, -1L))
    }

    @Test
    fun incompleteAccountSyncPreservesExistingAccountLibrary() {
        val playlist = MusicBrowseItem("playlist", "Playlist", "")
        val album = MusicBrowseItem("album", "Album", "")
        val current = MusicLibrarySnapshot(
            syncedAccountPlaylists = listOf(playlist),
            syncedAlbums = listOf(album),
        )

        val merged = mergeAccountLibrary(current, AccountLibrarySyncResult())

        assertEquals(listOf(playlist), merged.syncedAccountPlaylists)
        assertEquals(listOf(album), merged.syncedAlbums)
    }

    @Test
    fun successfulEmptyAccountSyncClearsRemoteLibraryLists() {
        val current = MusicLibrarySnapshot(
            syncedAccountPlaylists = listOf(MusicBrowseItem("playlist", "Playlist", "")),
        )
        val emptySync = AccountLibrarySyncResult(
            likedTracks = emptyList(),
            playlists = emptyList(),
            albums = emptyList(),
            artists = emptyList(),
            history = emptyList(),
        )

        val merged = mergeAccountLibrary(current, emptySync)

        assertTrue(merged.syncedAccountPlaylists.isEmpty())
    }

    @Test
    fun overlappingLibrarySavesKeepNewestRevision() = runBlocking {
        val root = Files.createTempDirectory("vaultline-music-store").toFile()
        try {
            val store = MusicLibraryStore(root)
            val older = MusicLibrarySnapshot(
                likedTracks = listOf(MusicTrack("older", "Older", "Artist")),
            )
            val newer = MusicLibrarySnapshot(
                likedTracks = listOf(MusicTrack("newer", "Newer", "Artist")),
            )

            listOf(
                async(Dispatchers.IO) { store.save(older, revision = 1L) },
                async(Dispatchers.IO) { store.save(newer, revision = 2L) },
            ).awaitAll()

            assertEquals("newer", store.load().likedTracks.single().videoId)
        } finally {
            withContext(Dispatchers.IO) { root.deleteRecursively() }
        }
    }

    @Test
    fun librarySaveFailuresAreNotSilentlyAccepted() {
        val root = Files.createTempDirectory("vaultline-music-store-invalid").toFile()
        try {
            val blockedParent = File(root, "not-a-directory").apply { writeText("file") }
            val store = MusicLibraryStore(blockedParent)

            assertThrows(Exception::class.java) {
                runBlocking {
                    store.save(MusicLibrarySnapshot(), revision = 1L)
                }
            }
        } finally {
            root.deleteRecursively()
        }
    }
}
