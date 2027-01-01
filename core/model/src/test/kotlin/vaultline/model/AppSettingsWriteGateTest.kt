/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.model

/**
 * Test persistensi gerbang tulis Stage 1 di lapisan snapshot: instalasi baru,
 * payload lama tanpa field chat, dan payload kosong semuanya harus bermuara
 * ke DriveWriteGate + ChatWriteGate terkunci — kecuali pilihan drive eksplisit
 * yang sudah tersimpan di instalasi lama, yang tidak boleh berubah diam-diam.
 */

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsWriteGateTest {

    // Cerminkan konfigurasi Json store produksi (VaultDatabase).
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun freshSnapshotDefaultsBothWriteGatesLocked() {
        val snapshot = AppSettingsSnapshot()
        assertTrue(snapshot.readOnlyMode)
        assertTrue(snapshot.chatWriteLocked)
    }

    @Test
    fun emptyStoredPayloadDecodesToFullyLocked() {
        val decoded = json.decodeFromString<AppSettingsSnapshot>("{}")
        assertTrue(decoded.readOnlyMode)
        assertTrue(decoded.chatWriteLocked)
    }

    @Test
    fun legacyPayloadKeepsExplicitDriveChoiceAndLocksChatByDefault() {
        // Payload pra-Stage-1: hanya readOnlyMode yang pernah ada.
        val decoded = json.decodeFromString<AppSettingsSnapshot>("""{"readOnlyMode":false}""")
        assertFalse(decoded.readOnlyMode)
        assertTrue(decoded.chatWriteLocked)
    }

    @Test
    fun scopeStatesSurviveEncodeDecodeRoundTripIndependently() {
        val driveOpenChatLocked = AppSettingsSnapshot(readOnlyMode = false, chatWriteLocked = true)
        val restoredDrive = json.decodeFromString<AppSettingsSnapshot>(json.encodeToString(driveOpenChatLocked))
        assertEquals(driveOpenChatLocked, restoredDrive)

        val driveLockedChatOpen = AppSettingsSnapshot(readOnlyMode = true, chatWriteLocked = false)
        val restoredChat = json.decodeFromString<AppSettingsSnapshot>(json.encodeToString(driveLockedChatOpen))
        assertEquals(driveLockedChatOpen, restoredChat)
        assertTrue(restoredChat.readOnlyMode)
        assertFalse(restoredChat.chatWriteLocked)
    }
}
