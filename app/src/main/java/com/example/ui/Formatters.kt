/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui

/**
 * Utility receh tapi kepake di mana-mana buat ngeformat ukuran byte biner (KiB sampai PiB), angka ribuan & persen locale-aware, tanggal, header hari galeri, sama durasi video mm:ss atau hh:mm:ss biar angka di UI enak dipandang. Dulu semua dipaksa Locale.US jadi angka ID kelihatan Inggris banget, sekarang ikut locale aktif (tapi default-nya tetap aman buat test).
 */

import java.text.DateFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    fun formatBytes(bytes: Long, locale: Locale = Locale.getDefault()): String {
        val v = bytes.coerceAtLeast(0L)
        if (v < 1024L) return "$v B"
        val units = arrayOf("KiB", "MiB", "GiB", "TiB", "PiB")
        var value = v.toDouble()
        var idx = -1
        while (value >= 1024.0 && idx < units.lastIndex) {
            value /= 1024.0
            idx++
        }
        return String.format(locale, if (value >= 100.0) "%.0f %s" else "%.2f %s", value, units[idx])
    }

    /** Angka hitung dengan pemisah ribuan sesuai locale: ID `8.934`, EN `8,934`. */
    fun formatCount(value: Long, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getIntegerInstance(locale).format(value)

    fun formatCount(value: Int, locale: Locale = Locale.getDefault()): String =
        formatCount(value.toLong(), locale)

    /**
     * Persen 1 desimal locale-aware agar kolom persentase tetap sejajar:
     * `70.1%` / `23.0%` (EN) atau `70,1%` / `23,0%` (ID), `0%` & `100%` ringkas,
     * dan `<0.1%` / `<0,1%` untuk nilai mungil positif.
     */
    fun formatPercent(sharePercent: Double, locale: Locale = Locale.getDefault()): String {
        if (sharePercent.isNaN() || sharePercent <= 0.0) return "0%"
        if (sharePercent >= 99.95) return "100%"
        val rounded = kotlin.math.round(sharePercent * 10.0) / 10.0
        if (rounded < 0.1) {
            val tiny = String.format(locale, "%.1f", 0.05)
            return "<$tiny%"
        }
        val formatted = String.format(locale, "%.1f", rounded)
        return "$formatted%"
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
