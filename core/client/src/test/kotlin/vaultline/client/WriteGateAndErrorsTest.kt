/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.client

/**
 * Ngetes WriteGate biar mode read-only lolos buat constructor baca, ngeblokir constructor tulis,
 * bisa buka bungkus InvokeWithLayer, dan fail-closed pas ketemu constructor asing.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.TL_CHANNELS_GET_ADMINED_PUBLIC_CHANNELS
import vaultline.tl.TL_HELP_GET_CONFIG
import vaultline.tl.TL_INVOKE_WITH_LAYER
import vaultline.tl.TL_LAYER
import vaultline.tl.TL_MESSAGES_DELETE_MESSAGES
import vaultline.tl.TL_MESSAGES_GET_DIALOGS
import vaultline.tl.TL_MESSAGES_SEND_MEDIA
import vaultline.tl.TL_UPLOAD_GET_FILE
import vaultline.tl.TL_UPLOAD_SAVE_FILE_PART
import vaultline.tl.TlWriter

class WriteGateAndErrorsTest {
    @Test
    fun `read only mode permits read constructors and blocks write constructors`() {
        val getFile = TlWriter().apply { writeInt(TL_UPLOAD_GET_FILE) }.toByteArray()
        val getConfig = TlWriter().apply { writeInt(TL_HELP_GET_CONFIG) }.toByteArray()
        val sendMedia = TlWriter().apply { writeInt(TL_MESSAGES_SEND_MEDIA) }.toByteArray()
        val savePart = TlWriter().apply { writeInt(TL_UPLOAD_SAVE_FILE_PART) }.toByteArray()
        val deleteMsgs = TlWriter().apply { writeInt(TL_MESSAGES_DELETE_MESSAGES) }.toByteArray()

        val getDialogs = TlWriter().apply { writeInt(TL_MESSAGES_GET_DIALOGS) }.toByteArray()
        val getAdmined = TlWriter().apply { writeInt(TL_CHANNELS_GET_ADMINED_PUBLIC_CHANNELS) }.toByteArray()

        assertTrue(WriteGate.isAllowed(getFile, readOnlyMode = true))
        assertTrue(WriteGate.isAllowed(getConfig, readOnlyMode = true))
        assertTrue(WriteGate.isAllowed(getDialogs, readOnlyMode = true))
        assertTrue(WriteGate.isAllowed(getAdmined, readOnlyMode = true))
        assertEquals(MethodClass.READ, WriteGate.classify(getDialogs))
        assertEquals(MethodClass.READ, WriteGate.classify(getAdmined))
        assertFalse(WriteGate.isAllowed(sendMedia, readOnlyMode = true))
        assertFalse(WriteGate.isAllowed(savePart, readOnlyMode = true))
        assertFalse(WriteGate.isAllowed(deleteMsgs, readOnlyMode = true))
        assertTrue(WriteGate.isAllowed(sendMedia, readOnlyMode = false))
    }

    @Test
    fun `write gate unwraps invokeWithLayer and fails closed on unknown constructors`() {
        val wrappedRead = TlWriter().apply {
            writeInt(TL_INVOKE_WITH_LAYER)
            writeInt(TL_LAYER)
            writeInt(TL_HELP_GET_CONFIG)
        }.toByteArray()
        val wrappedWrite = TlWriter().apply {
            writeInt(TL_INVOKE_WITH_LAYER)
            writeInt(TL_LAYER)
            writeInt(TL_MESSAGES_SEND_MEDIA)
        }.toByteArray()
        val unknown = TlWriter().apply { writeInt(0x12345678) }.toByteArray()

        assertEquals(MethodClass.READ, WriteGate.classify(wrappedRead))
        assertEquals(MethodClass.WRITE, WriteGate.classify(wrappedWrite))
        assertEquals(MethodClass.WRITE, WriteGate.classify(unknown))
        assertFalse(WriteGate.isAllowed(unknown, readOnlyMode = true))
    }
}
