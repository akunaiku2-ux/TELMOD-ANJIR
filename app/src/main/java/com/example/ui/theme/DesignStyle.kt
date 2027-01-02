/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Gerbang gaya desain Vaultline: `MATERIAL_EXPRESSIVE` adalah default yang
 * tidak pernah disentuh pixel-nya, `APPLE_FLUID` hidup berdampingan di
 * belakang enum ini. Persistensi sengaja di layer app (SharedPreferences),
 * bukan di `core/model`, supaya nol perubahan menyentuh modul core — awokawok
 * tapi rapi, kan.
 */

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DesignStyle {
    MATERIAL_EXPRESSIVE,
    APPLE_FLUID,
}

val LocalDesignStyle = compositionLocalOf { DesignStyle.MATERIAL_EXPRESSIVE }

/** Parse toleran: nilai asing/kosong/rusak selalu jatuh aman ke M3E. */
fun parseDesignStyle(raw: String?): DesignStyle = when (raw) {
    DesignStyle.APPLE_FLUID.name -> DesignStyle.APPLE_FLUID
    else -> DesignStyle.MATERIAL_EXPRESSIVE
}

/**
 * Store gaya desain berbasis SharedPreferences. Sengaja tidak memakai
 * `AppSettingsSnapshot` agar perubahan ini nol sentuhan ke modul core;
 * urusan tema (mode/palette) tetap di snapshot seperti sebelumnya.
 */
object DesignStyleStore {
    private const val PREFS_NAME = "vaultline_design_style"
    private const val KEY_STYLE = "design_style"

    private val _style = MutableStateFlow(DesignStyle.MATERIAL_EXPRESSIVE)
    val style: StateFlow<DesignStyle> = _style.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _style.value = parseDesignStyle(prefs.getString(KEY_STYLE, null))
    }

    fun current(): DesignStyle = _style.value

    fun set(context: Context, style: DesignStyle) {
        _style.value = style
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STYLE, style.name)
            .apply()
    }

    /** Dipakai test (Robolectric) untuk me-reset singleton antar kasus. */
    fun resetForTest() {
        initialized = false
        _style.value = DesignStyle.MATERIAL_EXPRESSIVE
    }
}
