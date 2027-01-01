/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example.ui

/**
 * Utility receh tapi kepake di mana-mana buat ngeformat ukuran byte biner (KiB sampai PiB), tanggal, header hari galeri, sama durasi video mm:ss atau hh:mm:ss biar angka di UI enak dipandang.
 */

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    fun formatBytes(bytes: Long): String {
        val v = bytes.coerceAtLeast(0L)
        if (v < 1024L) return "$v B"
        val units = arrayOf("KiB", "MiB", "GiB", "TiB", "PiB")
        var value = v.toDouble()
        var idx = -1
        while (value >= 1024.0 && idx < units.lastIndex) {
            value /= 1024.0
            idx++
        }
        return String.format(Locale.US, if (value >= 100.0) "%.0f %s" else "%.2f %s", value, units[idx])
    }

    fun formatDateTime(epochMs: Long): String {
        if (epochMs <= 0L) return "-"
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMs))
    }

    fun formatDayHeader(epochMs: Long): String {
        if (epochMs <= 0L) return "-"
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMs))
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatSpeed(bytesPerSec: Long): String = formatBytes(bytesPerSec.coerceAtLeast(0L)) + "/s"
}
