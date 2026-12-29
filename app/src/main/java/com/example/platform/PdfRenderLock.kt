/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Mutex tunggal buat ngawal seluruh operasi Android PdfRenderer (openPage/render/close) biar 20 coroutine paralel pun nggak tabrakan dan nggak pernah melempar IllegalStateException.
 */

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object PdfRenderLock {
    val mutex: Mutex = Mutex()

    suspend inline fun <T> withPdfLock(crossinline block: suspend () -> T): T =
        mutex.withLock { block() }
}
