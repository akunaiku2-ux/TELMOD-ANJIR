/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresi audit UI-UX: Beranda dan Pusat Kontrol pernah berpotensi tidak
 * sepakat soal status masuk. Sekarang keduanya membaca satu predikat yang
 * sama, [AuthState.isSignedIn], dan test ini mengunci semantiknya.
 */
class AuthStateSingleSourceTest {

    @Test
    fun authenticatedStepIsTheOnlySignedInState() {
        assertTrue(AuthState(step = AuthStep.AUTHENTICATED).isSignedIn)
        assertFalse(AuthState().isSignedIn)
        assertFalse(AuthState(step = AuthStep.UNCONFIGURED).isSignedIn)
        assertFalse(AuthState(step = AuthStep.SIGNED_OUT).isSignedIn)
        assertFalse(AuthState(step = AuthStep.CODE_SENT).isSignedIn)
        assertFalse(AuthState(step = AuthStep.PASSWORD_REQUIRED).isSignedIn)
        assertFalse(AuthState(step = AuthStep.QR_WAITING).isSignedIn)
        assertFalse(AuthState(step = AuthStep.CHANNEL_SETUP).isSignedIn)
    }

    @Test
    fun cachedIdentityAloneNeverCountsAsSignedIn() {
        val stale = AuthState(
            step = AuthStep.SIGNED_OUT,
            userId = 42L,
            username = "sikik",
            displayName = "Sikik AAAA",
        )
        assertFalse(stale.isSignedIn)
    }
}
