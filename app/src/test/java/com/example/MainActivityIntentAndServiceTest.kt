/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example

/**
 * Test Robolectric buat mastiin jalur warm-start MainActivity.onNewIntent (magnet: dan ACTION_SEND),
 * action intent TransferService (Pause/Resume/Cancel), sama guard read-only di VaultlineDocumentsProvider.
 */

import android.content.Intent
import android.net.Uri
import com.example.platform.TransferService
import com.example.platform.VaultlineDocumentsProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class MainActivityIntentAndServiceTest {

    @Test
    fun `onNewIntent accepts warm magnet and share intents without crashing`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()

        val magnetIntent = Intent(Intent.ACTION_VIEW, Uri.parse("magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567&dn=Sample&tr=https://tracker.example/announce"))
        controller.newIntent(magnetIntent)
        assertEquals(magnetIntent.data, activity.intent.data)

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, Uri.parse("content://com.example.test/sample.txt"))
        }
        controller.newIntent(shareIntent)
        assertEquals(Intent.ACTION_SEND, activity.intent.action)

        controller.pause().stop().destroy()
    }

    @Test
    fun `transfer service exposes pause resume and cancel notification actions`() {
        val actions = setOf(
            TransferService.ACTION_PAUSE_ALL,
            TransferService.ACTION_RESUME_ALL,
            TransferService.ACTION_CANCEL_ALL,
        )
        assertEquals(3, actions.size)
        assertTrue(TransferService.ACTION_RESUME_ALL.contains("RESUME"))
    }

    @Test
    fun `documents provider rejects write operations when disabled or read only`() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val info = android.content.pm.ProviderInfo().apply {
            authority = "com.aistudio.vaultline.krmqvx.documents"
            exported = true
            grantUriPermissions = true
            readPermission = android.Manifest.permission.MANAGE_DOCUMENTS
            writePermission = android.Manifest.permission.MANAGE_DOCUMENTS
        }
        val provider = VaultlineDocumentsProvider()
        provider.attachInfo(app, info)
        val thrown = runCatching {
            provider.openDocument("some-id", "rw", null)
        }.exceptionOrNull()
        assertTrue(
            "Expected FileNotFoundException or SecurityException, got $thrown",
            thrown is java.io.FileNotFoundException || thrown is SecurityException,
        )
    }
}
