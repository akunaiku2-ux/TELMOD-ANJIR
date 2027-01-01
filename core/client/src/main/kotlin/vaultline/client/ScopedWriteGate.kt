/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Dua kunci tulis yang hidup terpisah buat Drive sama Chat: buka kunci chat nggak bakalan ikut ngebuka brankas drive, dan nyimpen media chat ke channel drive tetap ditagih kunci drive — invasi antar-scope ditolak mentah-mentah di file ini biar nggak ada yang nyelonong.
 */

/** Scope kewenangan tulis di gerbang MTProto: penyimpanan cloud Vaultline vs percakapan chat. */
enum class WriteScope {
    DRIVE,
    CHAT,
}

/**
 * Keadaan kedua gerbang tulis. Default **terkunci dua-duanya** (fail-closed):
 * instalasi baru, akun baru, impor, preferensi hilang, atau state korup
 * semuanya mulai dari read-only sampai pengguna membuka scope tertentu
 * secara sadar lewat UI Keamanan.
 */
data class ScopedWriteGateState(
    val driveLocked: Boolean = true,
    val chatLocked: Boolean = true,
) {
    fun isLocked(scope: WriteScope): Boolean = when (scope) {
        WriteScope.DRIVE -> driveLocked
        WriteScope.CHAT -> chatLocked
    }

    /** Kunci satu scope; scope lain tidak berubah sama sekali. */
    fun locked(scope: WriteScope): ScopedWriteGateState = when (scope) {
        WriteScope.DRIVE -> copy(driveLocked = true)
        WriteScope.CHAT -> copy(chatLocked = true)
    }

    /** Buka satu scope; scope lain tidak berubah sama sekali. */
    fun unlocked(scope: WriteScope): ScopedWriteGateState = when (scope) {
        WriteScope.DRIVE -> copy(driveLocked = false)
        WriteScope.CHAT -> copy(chatLocked = false)
    }

    companion object {
        /** Keadaan paling aman: kedua scope terkunci. */
        val LOCKED: ScopedWriteGateState = ScopedWriteGateState()
    }
}

object ScopedWriteGate {
    /**
     * Bolehkan [serializedBody] di bawah [scope] hanya bila scope itu terbuka,
     * atau metodenya bukan WRITE (READ/AUTH selalu lewat seperti gerbang lama).
     */
    fun isAllowed(state: ScopedWriteGateState, scope: WriteScope, serializedBody: ByteArray): Boolean {
        if (!state.isLocked(scope)) return true
        return WriteGate.classify(serializedBody) != MethodClass.WRITE
    }

    /**
     * Penilaian transport penuh: scope dipilih dari famili constructor
     * ([WriteGate.writeScopeOf]), lalu aturan scope-nya diterapkan.
     */
    fun isAllowed(state: ScopedWriteGateState, serializedBody: ByteArray): Boolean =
        isAllowed(state, WriteGate.writeScopeOf(serializedBody), serializedBody)

    /**
     * Aturan lintas-batas (cross-boundary): menyimpan / meneruskan / menyalin
     * media dari scope Chat ke channel penyimpanan Drive adalah penulisan
     * **Drive**. `ChatWriteGate` yang terbuka sendiri tidak pernah cukup —
     * tanpa `WriteScope.DRIVE` terbuka, operasi ini gagal-tutup (ditolak).
     */
    fun canWriteToDrive(state: ScopedWriteGateState): Boolean = !state.isLocked(WriteScope.DRIVE)
}
