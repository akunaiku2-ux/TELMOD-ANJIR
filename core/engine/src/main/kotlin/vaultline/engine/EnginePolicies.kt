/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 */
package vaultline.engine

/**
 * Helper kecil bebas-dependency Android buat rotasi failover proxy deterministik (ketika proxy aktif macet connecting) sekaligus pembatas aman uploadThreads dan bufferBudgetMib biar slider Settings nggak cuma jadi hiasan.
 */

import vaultline.model.ProxyItem

object ProxyFailoverPolicy {
    fun selectNext(proxies: List<ProxyItem>): ProxyItem? {
        if (proxies.size < 2) return null
        val ordered = proxies.sortedBy { it.id }
        val activeIdx = ordered.indexOfFirst { it.isActive }
        val nextIdx = if (activeIdx < 0) 0 else (activeIdx + 1) % ordered.size
        return ordered[nextIdx]
    }
}

object TransferConcurrencyPolicy {
    const val MIN_UPLOAD_THREADS = 1
    const val MAX_UPLOAD_THREADS = 16
    const val MIN_BUFFER_BUDGET_MIB = 16
    const val MAX_BUFFER_BUDGET_MIB = 256

    fun clampUploadThreads(raw: Int): Int = raw.coerceIn(MIN_UPLOAD_THREADS, MAX_UPLOAD_THREADS)

    fun clampBufferBudgetBytes(mib: Int): Long =
        mib.coerceIn(MIN_BUFFER_BUDGET_MIB, MAX_BUFFER_BUDGET_MIB).toLong() * 1024L * 1024L
}
