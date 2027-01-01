/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

import androidx.biometric.BiometricManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresi audit total fitur: kunci biometrik tidak boleh fail-open.
 * Hanya BIOMETRIC_SUCCESS yang berarti autentikator tersedia; semua hasil
 * lain (tidak ada hardware, belum enroll, tidak diketahui) harus dianggap
 * tidak tersedia — baik saat mengaktifkan setting maupun saat membuka kunci.
 */
class BiometricGateTest {

    @Test
    fun onlySuccessMeansAvailable() {
        assertTrue(biometricAvailable(BiometricManager.BIOMETRIC_SUCCESS))
        assertFalse(biometricAvailable(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE))
        assertFalse(biometricAvailable(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE))
        assertFalse(biometricAvailable(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED))
        assertFalse(biometricAvailable(BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED))
        assertFalse(biometricAvailable(BiometricManager.BIOMETRIC_STATUS_UNKNOWN))
    }

    @Test
    fun allowedAuthenticatorsIncludeWeakAndDeviceCredential() {
        val allowed = allowedBiometricAuthenticators()
        assertTrue((allowed and BiometricManager.Authenticators.BIOMETRIC_WEAK) != 0)
        assertTrue((allowed and BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0)
    }
}
