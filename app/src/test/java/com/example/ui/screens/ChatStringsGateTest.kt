/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Hotfix v1.0.20: copy gerbang tulis chat harus lengkap (tidak terpotong)
 * dan punya varian terkunci/aktif di EN + ID; kunci diagnostik paritas.
 */
class ChatStringsGateTest {
    private fun strings(localeDir: String): Map<String, String> {
        val candidates = listOf(
            File("src/main/res/$localeDir/strings.xml"),
            File("app/src/main/res/$localeDir/strings.xml"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("strings.xml not found for $localeDir")
        val text = file.readText()
        return Regex("""<string name="([^"]+)">([^<]*)</string>""")
            .findAll(text)
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test
    fun gateBodyVariantsAreCompleteInBothLocales() {
        for ((dir, _) in listOf("values" to "en", "values-in" to "id")) {
            val strings = strings(dir)
            for (key in listOf("chat_gate_body_locked", "chat_gate_body_active")) {
                val value = strings[key].orEmpty()
                assertTrue("$dir $key missing", value.isNotBlank())
                assertFalse("$dir $key truncated with ellipsis", value.contains("…") || value.contains("..."))
                assertTrue("$dir $key should be a complete sentence", value.endsWith("."))
            }
            assertFalse("$dir old static chat_gate_body must be gone", strings.containsKey("chat_gate_body"))
        }
    }

    @Test
    fun diagnosticsKeysHaveEnIdParity() {
        val en = strings("values").keys.filter { it.startsWith("chat_diag_") }.toSet()
        val id = strings("values-in").keys.filter { it.startsWith("chat_diag_") }.toSet()
        assertTrue("diag keys EN=$en ID=$id", en == id && en.isNotEmpty())
        for (key in listOf("chat_retry", "chat_sync_error_title", "chat_offline_title", "chat_service_message")) {
            assertTrue("values missing $key", strings("values").containsKey(key))
            assertTrue("values-in missing $key", strings("values-in").containsKey(key))
        }
    }
}
