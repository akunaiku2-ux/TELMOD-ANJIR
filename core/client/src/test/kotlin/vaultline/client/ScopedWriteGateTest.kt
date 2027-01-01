/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Test isolasi gerbang tulis Stage 1: dua scope harus default terkunci,
 * buka-kunci satu scope tak pernah menyentuh scope lain, dan penulisan ke
 * Drive selalu ditagih ke DriveWriteGate — kunci chat yang terbuka sendirian
 * wajib gagal-tutup buat operasi drive.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.TL_AUTH_SIGN_IN
import vaultline.tl.TL_CHANNELS_CREATE_CHANNEL
import vaultline.tl.TL_HELP_GET_CONFIG
import vaultline.tl.TL_MESSAGES_FORWARD_MESSAGES
import vaultline.tl.TL_MESSAGES_SEND_MEDIA
import vaultline.tl.TL_UPLOAD_SAVE_BIG_FILE_PART
import vaultline.tl.TL_UPLOAD_SAVE_FILE_PART
import vaultline.tl.TlWriter

class ScopedWriteGateTest {

    private fun intBytes(ctor: Int): ByteArray {
        val w = TlWriter(8)
        w.writeInt(ctor)
        return w.toByteArray()
    }

    @Test
    fun freshStateDefaultsBothScopesLocked() {
        val state = ScopedWriteGateState()
        assertTrue(state.driveLocked)
        assertTrue(state.isLocked(WriteScope.DRIVE))
        assertTrue(state.chatLocked)
        assertTrue(state.isLocked(WriteScope.CHAT))
        assertEquals(ScopedWriteGateState(), ScopedWriteGateState.LOCKED)
    }

    @Test
    fun unlockingChatKeepsDriveLocked() {
        val state = ScopedWriteGateState.LOCKED.unlocked(WriteScope.CHAT)
        assertFalse(state.chatLocked)
        assertTrue(state.driveLocked)
        assertTrue(state.isLocked(WriteScope.DRIVE))
    }

    @Test
    fun unlockingDriveKeepsChatLocked() {
        val state = ScopedWriteGateState.LOCKED.unlocked(WriteScope.DRIVE)
        assertFalse(state.driveLocked)
        assertTrue(state.chatLocked)
        assertTrue(state.isLocked(WriteScope.CHAT))
    }

    @Test
    fun lockingOneScopeLeavesTheOtherUntouched() {
        val opened = ScopedWriteGateState.LOCKED
            .unlocked(WriteScope.DRIVE)
            .unlocked(WriteScope.CHAT)
        val driveRelocked = opened.locked(WriteScope.DRIVE)
        assertTrue(driveRelocked.driveLocked)
        assertFalse(driveRelocked.chatLocked)

        val chatRelocked = opened.locked(WriteScope.CHAT)
        assertFalse(chatRelocked.driveLocked)
        assertTrue(chatRelocked.chatLocked)
    }

    @Test
    fun writeScopeRoutingByConstructorFamily() {
        assertEquals(WriteScope.CHAT, WriteGate.writeScopeOf(intBytes(TL_MESSAGES_SEND_MEDIA)))
        assertEquals(WriteScope.CHAT, WriteGate.writeScopeOf(intBytes(TL_MESSAGES_FORWARD_MESSAGES)))
        assertEquals(WriteScope.DRIVE, WriteGate.writeScopeOf(intBytes(TL_UPLOAD_SAVE_FILE_PART)))
        assertEquals(WriteScope.DRIVE, WriteGate.writeScopeOf(intBytes(TL_UPLOAD_SAVE_BIG_FILE_PART)))
        assertEquals(WriteScope.DRIVE, WriteGate.writeScopeOf(intBytes(TL_CHANNELS_CREATE_CHANNEL)))
    }

    @Test
    fun writeScopeFallsBackToDriveForUnknownAndShortBodies() {
        assertEquals(WriteScope.DRIVE, WriteGate.writeScopeOf(intBytes(0x12345678)))
        assertEquals(WriteScope.DRIVE, WriteGate.writeScopeOf(byteArrayOf(1, 2)))
    }

    @Test
    fun chatWriteNeedsChatUnlockEvenWhenDriveIsOpen() {
        val body = intBytes(TL_MESSAGES_SEND_MEDIA)
        val driveOpenChatLocked = ScopedWriteGateState(driveLocked = false, chatLocked = true)
        assertFalse(ScopedWriteGate.isAllowed(driveOpenChatLocked, body))

        val bothOpen = ScopedWriteGateState(driveLocked = false, chatLocked = false)
        assertTrue(ScopedWriteGate.isAllowed(bothOpen, body))
    }

    @Test
    fun driveWriteNeedsDriveUnlockEvenWhenChatIsOpen() {
        val body = intBytes(TL_UPLOAD_SAVE_FILE_PART)
        val chatOpenDriveLocked = ScopedWriteGateState(driveLocked = true, chatLocked = false)
        assertFalse(ScopedWriteGate.isAllowed(chatOpenDriveLocked, body))
        assertFalse(ScopedWriteGate.isAllowed(chatOpenDriveLocked, WriteScope.DRIVE, body))
    }

    @Test
    fun crossBoundarySaveToDriveRequiresDriveScope() {
        val chatOnly = ScopedWriteGateState(driveLocked = true, chatLocked = false)
        assertFalse(ScopedWriteGate.canWriteToDrive(chatOnly))

        val driveOpen = ScopedWriteGateState(driveLocked = false, chatLocked = true)
        assertTrue(ScopedWriteGate.canWriteToDrive(driveOpen))

        val bothLocked = ScopedWriteGateState.LOCKED
        assertFalse(ScopedWriteGate.canWriteToDrive(bothLocked))
    }

    @Test
    fun readsAndAuthAlwaysPassEvenWhenFullyLocked() {
        val locked = ScopedWriteGateState.LOCKED
        assertTrue(ScopedWriteGate.isAllowed(locked, intBytes(TL_HELP_GET_CONFIG)))
        assertTrue(ScopedWriteGate.isAllowed(locked, intBytes(TL_AUTH_SIGN_IN)))
        assertTrue(ScopedWriteGate.isAllowed(locked, WriteScope.DRIVE, intBytes(TL_HELP_GET_CONFIG)))
        assertTrue(ScopedWriteGate.isAllowed(locked, WriteScope.CHAT, intBytes(TL_AUTH_SIGN_IN)))
    }

    @Test
    fun fullyUnlockedPassesWritesInBothScopes() {
        val open = ScopedWriteGateState(driveLocked = false, chatLocked = false)
        assertTrue(ScopedWriteGate.isAllowed(open, intBytes(TL_UPLOAD_SAVE_FILE_PART)))
        assertTrue(ScopedWriteGate.isAllowed(open, intBytes(TL_MESSAGES_SEND_MEDIA)))
        assertTrue(ScopedWriteGate.isAllowed(open, intBytes(TL_CHANNELS_CREATE_CHANNEL)))
    }
}
