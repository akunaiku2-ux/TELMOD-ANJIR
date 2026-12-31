/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Otak kecil buat urutan shuffle antrean yang beneran stabil ala BitChord: bikin permutasi indeks sekali, jangkar di lagu yang lagi jalan, terus next/previous tinggal ngikutin urutan itu bukan lempar dadu tiap pencet skip sampe lagu yang baru aja diputar bisa kepilih lagi, awokawok.
 */
object MusicQueueMath {

    /** Satu langkah reorder playlist akun: entri [setVideoId] dipindah tepat sebelum [beforeSetVideoId] (null = ke paling akhir). */
    data class PlaylistMove(val setVideoId: String, val beforeSetVideoId: String?)

    /**
     * Hitung satu aksi ACTION_MOVE_VIDEO_BEFORE buat geser entri dari [fromIndex] ke [toIndex]
     * dari daftar set-video-id [current]. Null kalau indeks tak valid, no-op, ada id kosong,
     * atau id ganda (server menuntut setVideoId unik per entri buat move yang aman).
     */
    fun adjacentPlaylistMove(current: List<String>, fromIndex: Int, toIndex: Int): PlaylistMove? {
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return null
        if (current.any { it.isBlank() } || current.toSet().size != current.size) return null
        val before = if (toIndex < fromIndex) current[toIndex] else current.getOrNull(toIndex + 1)
        return PlaylistMove(setVideoId = current[fromIndex], beforeSetVideoId = before)
    }

    /**
     * Bikin urutan putar shuffle: [anchorIndex] (lagu yang sedang jalan) selalu di depan,
     * sisanya diacak. Hasilnya permutasi lengkap 0 until size.
     */
    fun generateOrder(size: Int, anchorIndex: Int, random: kotlin.random.Random): List<Int> {
        if (size <= 0) return emptyList()
        val anchor = anchorIndex.coerceIn(0, size - 1)
        if (size == 1) return listOf(anchor)
        val rest = (0 until size).filter { it != anchor }.shuffled(random)
        return listOf(anchor) + rest
    }

    /**
     * Urutan yang tersimpan masih valid buat antrean sekarang? Valid kalau ukurannya cocok,
     * isinya permutasi penuh 0 until size, dan jangkarnya memang lagu yang lagi jalan.
     */
    fun isValidOrder(order: List<Int>, size: Int, currentIndex: Int): Boolean {
        if (size <= 0) return order.isEmpty()
        if (order.size != size) return false
        if (order.toSet().size != size) return false
        if (order.any { it !in 0 until size }) return false
        val pos = order.indexOf(currentIndex)
        return pos >= 0
    }

    /**
     * Indeks antrean berikutnya dalam urutan shuffle. Null kalau sudah di ujung dan
     * repeat bukan ALL (pemutar berhenti, bukan loncat ngawur).
     */
    fun nextInOrder(order: List<Int>, currentIndex: Int, repeatAll: Boolean): Int? {
        val pos = order.indexOf(currentIndex)
        if (pos < 0) return null
        return when {
            pos + 1 < order.size -> order[pos + 1]
            repeatAll && order.isNotEmpty() -> order.first()
            else -> null
        }
    }

    /**
     * Indeks antrean sebelumnya dalam urutan shuffle (balik ke lagu yang terakhir diputar,
     * bukan asal index-1). Null di posisi pertama tanpa repeat ALL; pemanggil boleh restart lagu.
     */
    fun previousInOrder(order: List<Int>, currentIndex: Int, repeatAll: Boolean): Int? {
        val pos = order.indexOf(currentIndex)
        if (pos < 0) return null
        return when {
            pos > 0 -> order[pos - 1]
            repeatAll && order.isNotEmpty() -> order.last()
            else -> null
        }
    }
}
