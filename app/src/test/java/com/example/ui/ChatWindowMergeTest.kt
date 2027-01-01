/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import vaultline.chat.ChatMessageRow

/**
 * Regresi audit independen Stage 2 (A3): msgId yang sama di topik forum
 * berbeda tidak boleh saling menabrak saat window pesan digabung.
 */
class ChatWindowMergeTest {

    private fun row(topicId: Int, msgId: Int) = ChatMessageRow(
        peerKey = "ch777",
        msgId = msgId,
        topicId = topicId,
    )

    @Test
    fun sameMsgIdAcrossTopicsBothSurvive() {
        val merged = mergeChatWindow(
            existing = listOf(row(0, 5), row(9, 5)),
            page = listOf(row(9, 6), row(0, 5)),
        )
        assertEquals(
            listOf(0 to 5, 9 to 5, 9 to 6),
            merged.map { it.topicId to it.msgId },
        )
    }

    @Test
    fun duplicateWithinSameTopicCollapses() {
        val merged = mergeChatWindow(
            existing = listOf(row(9, 5)),
            page = listOf(row(9, 5), row(9, 4)),
        )
        assertEquals(
            listOf(9 to 4, 9 to 5),
            merged.map { it.topicId to it.msgId },
        )
    }
}
