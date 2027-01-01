/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import vaultline.chat.ChatMessageRow

/**
 * Logika murni bubble chat Stage 3 — tanpa Compose/Android runtime agar bisa
 * diuji unit di JVM: grouping, aturan nama pengirim, waktu HH.mm inline,
 * inisial avatar, dan menu opsi per pesan.
 */

/** Satu pesan dalam kelompok visual (pengirim sama, berdekatan, hari sama). */
internal fun isGroupedWithPrev(messages: List<ChatMessageRow>, index: Int): Boolean {
    if (index <= 0 || index >= messages.size) return false
    val prev = messages[index - 1]
    val cur = messages[index]
    if (prev.isOutgoing != cur.isOutgoing) return false
    if (!cur.isOutgoing) {
        val prevSender = prev.fromKey ?: prev.fromName ?: prev.peerKey
        val curSender = cur.fromKey ?: cur.fromName ?: cur.peerKey
        if (prevSender != curSender) return false
    }
    val gap = cur.date - prev.date
    if (gap < 0 || gap > GROUP_WINDOW_SECONDS) return false
    return true
}

internal const val GROUP_WINDOW_SECONDS: Int = 5 * 60

/**
 * Aturan nama pengirim (S3-R16.5): DM tidak pernah menampilkan nama;
 * grup/channels menampilkan hanya pada kepala kelompok.
 */
internal fun shouldShowSenderName(
    row: ChatMessageRow,
    peerKind: String,
    isGroupHead: Boolean,
): Boolean {
    if (row.serviceKind != null) return false
    val forwarded = !row.fwdName.isNullOrBlank() || !row.fwdPeerKey.isNullOrBlank()
    if (row.isOutgoing) return forwarded && isGroupHead
    return when (peerKind.lowercase()) {
        "user", "u" -> false
        "chat", "c" -> isGroupHead
        "channel", "ch" -> isGroupHead && !row.fromName.isNullOrBlank()
        else -> isGroupHead
    }
}

/** Inisial avatar: huruf pertama yang huruf; nama non-huruf → ikon (kosong). */
internal fun avatarInitial(name: String, locale: Locale): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return ""
    val first = trimmed.firstOrNull { it.isLetter() } ?: return ""
    return first.uppercase(locale)
}

/** Waktu bubble inline `HH.mm` (24 jam, titik pemisah) dalam locale aktif. */
internal fun formatBubbleTime(epochSeconds: Int, locale: Locale): String {
    if (epochSeconds <= 0) return ""
    val cal = Calendar.getInstance(locale).apply { time = Date(epochSeconds * 1000L) }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val minute = cal.get(Calendar.MINUTE)
    return hour.toString().padStart(2, '0') + "." + minute.toString().padStart(2, '0')
}

/** Label tanggal penuh pendek untuk divider/pill (mis. “12 Jan 2027”). */
internal fun formatBubbleDate(epochSeconds: Int, locale: Locale): String {
    if (epochSeconds <= 0) return ""
    val fmt = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
    return fmt.format(Date(epochSeconds * 1000L))
}

/** Opsi menu konteks per pesan (tergantung arah, media, pin, dan gate). */
internal data class MessageOptions(
    val canReply: Boolean,
    val canEdit: Boolean,
    val canDelete: Boolean,
    val canPin: Boolean,
    val canForward: Boolean,
    val canSaveLocal: Boolean,
    val canSelect: Boolean,
    val canReact: Boolean,
)

internal fun buildMessageOptions(
    outgoing: Boolean,
    hasMedia: Boolean,
    isPinned: Boolean,
    locked: Boolean,
): MessageOptions {
    val write = !locked
    return MessageOptions(
        canReply = write,
        canEdit = write && outgoing,
        canDelete = write && outgoing,
        canPin = write,
        canForward = write,
        canSaveLocal = hasMedia,
        canSelect = hasMedia,
        canReact = write,
    )
}

/** Bentuk sudut bubble: ekor kecil hanya di pojok bawah pesan terakhir kelompok. */
internal object BubbleShapes {
    fun tail(outgoing: Boolean, isTail: Boolean, isHead: Boolean): androidx.compose.foundation.shape.RoundedCornerShape {
        val outer = 18f
        val inner = 18f
        val tailCorner = if (isTail) 6f else inner
        return if (outgoing) {
            androidx.compose.foundation.shape.RoundedCornerShape(
                topStart = outer,
                topEnd = outer,
                bottomStart = inner,
                bottomEnd = tailCorner,
            )
        } else {
            androidx.compose.foundation.shape.RoundedCornerShape(
                topStart = outer,
                topEnd = outer,
                bottomStart = tailCorner,
                bottomEnd = inner,
            )
        }
    }
}
