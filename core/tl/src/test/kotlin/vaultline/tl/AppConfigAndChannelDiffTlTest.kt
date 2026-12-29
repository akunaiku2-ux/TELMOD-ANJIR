/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Tes decoding `help.appConfig` (beserta nested `JSONValue` dan batas kedalaman) serta serialisasi/decode
 * `updates.getChannelDifference` buat varian `Empty`, `Diff`, dan `TooLong`.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppConfigAndChannelDiffTlTest {

    @Test
    fun `decodes help appConfig upload_max_fileparts and notModified`() {
        val configBytes = TlWriter(256).apply {
            writeInt(TL_HELP_APP_CONFIG)
            writeInt(4242)
            writeInt(TL_JSON_OBJECT)
            writeVector(
                listOf(
                    "upload_max_fileparts_default" to 4000.0,
                    "upload_max_fileparts_premium" to 8000.0,
                ),
            ) { w, (k, v) ->
                w.writeInt(TL_JSON_OBJECT_VALUE)
                w.writeString(k)
                w.writeInt(TL_JSON_NUMBER)
                w.writeDouble(v)
            }
        }.toByteArray()

        val decoded = TgAppConfigResult.decode(configBytes) as TgAppConfigResult.Config
        assertEquals(4242, decoded.hash)
        assertEquals(4000, decoded.uploadMaxFilePartsDefault)
        assertEquals(8000, decoded.uploadMaxFilePartsPremium)

        val notModBytes = TlWriter(8).apply { writeInt(TL_HELP_APP_CONFIG_NOT_MODIFIED) }.toByteArray()
        assertEquals(TgAppConfigResult.NotModified, TgAppConfigResult.decode(notModBytes))
    }

    @Test(expected = TlException.LengthOutOfRange::class)
    fun `jsonValue decoder rejects excessive nesting depth`() {
        val deep = TlWriter(256).apply {
            repeat(20) {
                writeInt(TL_JSON_ARRAY)
                writeInt(TL_VECTOR)
                writeInt(1)
            }
            writeInt(TL_JSON_NULL)
        }.toByteArray()
        TlJsonValue.decode(TlReader(deep))
    }

    @Test
    fun `serializes getChannelDifference and decodes Empty Diff and TooLong`() {
        val fn = ApiFunctions.updatesGetChannelDifference(
            channel = InputChannel(123456L, 789012L),
            pts = 77,
            limit = 50,
            force = true,
        )
        val reqBytes = TlWriter(64).apply { fn.serialize(this) }.toByteArray()
        val r = TlReader(reqBytes)
        assertEquals(TL_UPDATES_GET_CHANNEL_DIFFERENCE, r.readInt())
        assertEquals(1, r.readInt()) // force flag
        assertEquals(TL_INPUT_CHANNEL, r.readInt())
        assertEquals(123456L, r.readLong())
        assertEquals(789012L, r.readLong())
        assertEquals(TL_CHANNEL_MESSAGES_FILTER_EMPTY, r.readInt())
        assertEquals(77, r.readInt())
        assertEquals(50, r.readInt())

        val emptyBytes = TlWriter(32).apply {
            writeInt(TL_UPDATES_CHANNEL_DIFFERENCE_EMPTY)
            writeInt(1 or 2) // final + timeout
            writeInt(88)
            writeInt(30)
        }.toByteArray()
        val empty = ChannelDifferenceResult.decode(emptyBytes) as ChannelDifferenceResult.Empty
        assertTrue(empty.isFinal)
        assertEquals(88, empty.pts)
        assertEquals(30, empty.timeoutSeconds)

        val diffBytes = TlWriter(32).apply {
            writeInt(TL_UPDATES_CHANNEL_DIFFERENCE)
            writeInt(2) // timeout only
            writeInt(99)
            writeInt(15)
        }.toByteArray()
        val diff = ChannelDifferenceResult.decode(diffBytes) as ChannelDifferenceResult.Diff
        assertEquals(false, diff.isFinal)
        assertEquals(99, diff.pts)
        assertEquals(15, diff.timeoutSeconds)

        val tooLongBytes = TlWriter(32).apply {
            writeInt(TL_UPDATES_CHANNEL_DIFFERENCE_TOO_LONG)
            writeInt(1 or 2)
            writeInt(60)
        }.toByteArray()
        val tooLong = ChannelDifferenceResult.decode(tooLongBytes) as ChannelDifferenceResult.TooLong
        assertTrue(tooLong.isFinal)
        assertEquals(60, tooLong.timeoutSeconds)
    }
}
