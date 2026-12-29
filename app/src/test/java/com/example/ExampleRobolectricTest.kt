/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example

/**
 * Test Robolectric singkat buat mastiin string app_name tetep "Vaultline" tanpa perlu nyalain emulator berat.
 */

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {
    @Test
    fun `app name matches Vaultline brand`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Vaultline", context.getString(R.string.app_name))
    }
}
