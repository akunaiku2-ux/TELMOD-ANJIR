/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Persistensi DesignStyle lewat SharedPreferences layer app: roundtrip
 * Apple Fluid, fallback aman ke Material Expressive untuk nilai rusak, dan
 * reset antar-test supaya singleton tidak bocor antar kasus.
 */

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric maks SDK 36, app target 37
class DesignStyleStoreTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        DesignStyleStore.resetForTest()
        context.getSharedPreferences("vaultline_design_style", Context.MODE_PRIVATE)
            .edit().clear().commit()
        DesignStyleStore.resetForTest()
    }

    @After
    fun tearDown() {
        DesignStyleStore.resetForTest()
    }

    @Test
    fun defaultsToMaterialExpressive() {
        DesignStyleStore.init(context)
        assertEquals(DesignStyle.MATERIAL_EXPRESSIVE, DesignStyleStore.current())
    }

    @Test
    fun appleFluidRoundTripsThroughPreferences() {
        DesignStyleStore.init(context)
        DesignStyleStore.set(context, DesignStyle.APPLE_FLUID)
        assertEquals(DesignStyle.APPLE_FLUID, DesignStyleStore.current())
        val raw = context.getSharedPreferences("vaultline_design_style", Context.MODE_PRIVATE)
            .getString("design_style", null)
        assertEquals("APPLE_FLUID", raw)
        // Simulate cold start.
        DesignStyleStore.resetForTest()
        DesignStyleStore.init(context)
        assertEquals(DesignStyle.APPLE_FLUID, DesignStyleStore.current())
    }

    @Test
    fun corruptStoredValueFallsBackToMaterialExpressive() {
        context.getSharedPreferences("vaultline_design_style", Context.MODE_PRIVATE)
            .edit().putString("design_style", "LIQUID_GLASS_3000").commit()
        DesignStyleStore.init(context)
        assertEquals(DesignStyle.MATERIAL_EXPRESSIVE, DesignStyleStore.current())
    }
}
