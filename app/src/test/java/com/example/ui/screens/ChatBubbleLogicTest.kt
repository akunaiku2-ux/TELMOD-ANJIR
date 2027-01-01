/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.chat.ChatMessageRow
import java.util.Locale

/** Stage 3: logika murni bubble — grouping, nama pengirim, HH.mm, avatar, menu. */
class ChatBubbleLogicTest {

    private val locale = Locale.US

    private fun row(
        msgId: Int,
        date: Int,
        outgoing: Boolean = false,
        fromKey: String? = "u7",
        text: String = "x",
    ) = ChatMessageRow(
        peerKey = if (outgoing) "self" else "u7",
        msgId = msgId,
        date = date,
        text = text,
        isOutgoing = outgoing,
        fromKey = fromKey,
    )

    @Test
    fun groupingSameSenderWithinWindow() {
        val msgs = listOf(
            row(1, 1_700_000_000),
            row(2, 1_700_000_060),
            row(3, 1_700_000_120),
        )
        assertFalse(isGroupedWithPrev(msgs, 0))
        assertTrue(isGroupedWithPrev(msgs, 1))
        assertTrue(isGroupedWithPrev(msgs, 2))
    }

    @Test
    fun groupingBreaksOnSenderChangeOrGap() {
        val msgs = listOf(
            row(1, 1_700_000_000, fromKey = "u7"),
            row(2, 1_700_000_030, fromKey = "u8"),
            row(3, 1_700_000_900, fromKey = "u8"),
        )
        assertFalse(isGroupedWithPrev(msgs, 1))
        assertFalse(isGroupedWithPrev(msgs, 2))
    }

    @Test
    fun dmNeverShowsSenderNameGroupsShowOnHead() {
        val incoming = row(1, 1_700_000_000)
        assertFalse(shouldShowSenderName(incoming, "user", isGroupHead = true))
        assertTrue(shouldShowSenderName(incoming, "chat", isGroupHead = true))
        assertFalse(shouldShowSenderName(incoming, "chat", isGroupHead = false))
        val outgoing = row(2, 1_700_000_010, outgoing = true)
        assertFalse(shouldShowSenderName(outgoing, "chat", isGroupHead = true))
    }

    @Test
    fun avatarInitialFallsBackToIconForNonLetters() {
        assertEquals("", avatarInitial("...", locale))
        assertEquals("", avatarInitial("", locale))
        assertEquals("", avatarInitial("123", locale))
        assertEquals("B", avatarInitial("budi", locale))
        assertEquals("S", avatarInitial("  sari", locale))
    }

    @Test
    fun bubbleTimeUsesDotSeparator24h() {
        // 1_700_000_000 = 2023-11-14T22:13:20Z; locale US (UTC offset test host dapat
        // berbeda) — assert pola titik + panjang 5, bukan jam absolut.
        val label = formatBubbleTime(1_700_000_000, locale)
        assertEquals(5, label.length)
        assertEquals('.', label[2])
        assertEquals("", formatBubbleTime(0, locale))
    }

    @Test
    fun menuOptionsRespectDirectionAndGate() {
        val locked = buildMessageOptions(outgoing = true, hasMedia = true, isPinned = false, locked = true)
        assertFalse(locked.canEdit)
        assertFalse(locked.canDelete)
        assertFalse(locked.canReply)
        assertTrue(locked.canSaveLocal)

        val outgoing = buildMessageOptions(outgoing = true, hasMedia = false, isPinned = false, locked = false)
        assertTrue(outgoing.canEdit)
        assertTrue(outgoing.canDelete)
        assertFalse(outgoing.canSaveLocal)

        val incoming = buildMessageOptions(outgoing = false, hasMedia = true, isPinned = true, locked = false)
        assertFalse(incoming.canEdit)
        assertFalse(incoming.canDelete)
        assertTrue(incoming.canPin)
        assertTrue(incoming.canForward)
    }

    @Test
    fun composerMarkupAndSelectionWrap() {
        val (plain, ents) = extractComposerEntities("halo **tebal** dan `kode`", null)
        assertEquals("halo tebal dan kode", plain)
        assertEquals(listOf("bold", "code"), ents.map { it.type })
        assertEquals(5, ents[0].offset)

        val untouched = extractComposerEntities("biasa saja", null)
        assertEquals("biasa saja", untouched.first)
        assertTrue(untouched.second.isEmpty())

        val wrapped = wrapSelection(
            androidx.compose.ui.text.input.TextFieldValue("teks", androidx.compose.ui.text.input.TextRange(0, 4)),
            "**", "**", "bold",
        )
        assertEquals("**teks**", wrapped.text)
    }
}
