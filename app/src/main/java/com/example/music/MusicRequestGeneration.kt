/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Penanda versi buat request async musik; kalau pencarian atau sesi akun berganti, hasil lama langsung ketahuan basi dan nggak nimpa state baru.
 */

import java.util.concurrent.atomic.AtomicLong

internal class MusicRequestGeneration {
    private val generation = AtomicLong()

    fun next(): Long = generation.incrementAndGet()

    fun invalidate(): Long = generation.incrementAndGet()

    fun current(): Long = generation.get()

    fun isCurrent(requestGeneration: Long): Boolean =
        generation.get() == requestGeneration
}
