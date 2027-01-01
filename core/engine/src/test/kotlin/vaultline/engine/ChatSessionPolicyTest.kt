/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hotfix v1.0.20: kebijakan online chat berbasis sesi terautentikasi.
 *
 * Mode Pesawat + Wi-Fi menyala harus terhitung ONLINE: kebijakan ini tidak
 * mengenal ConnectivityManager/transport sama sekali (tidak ada parameter
 * transport), sehingga tidak mungkin mensyaratkan TRANSPORT_CELLULAR atau
 * menuduh Airplane Mode sebagai offline. Keterjangkauan DC diputuskan
 * lapisan MTProto saat RPC benar-benar dijalankan.
 */
class ChatSessionPolicyTest {
    @Test
    fun authenticatedSessionIsOnline() {
        assertTrue(ChatSessionPolicy.isOnline(userId = 123L, homeDc = 2))
    }

    @Test
    fun signedOutSessionIsOffline() {
        assertFalse(ChatSessionPolicy.isOnline(userId = null, homeDc = null))
        assertFalse(ChatSessionPolicy.isOnline(userId = null, homeDc = 2))
    }

    @Test
    fun missingHomeDcIsOffline() {
        assertFalse(ChatSessionPolicy.isOnline(userId = 123L, homeDc = null))
    }
}
