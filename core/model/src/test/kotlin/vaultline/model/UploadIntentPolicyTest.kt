/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadIntentPolicyTest {

    @Test
    fun reusableStatesMatchPersistedLifecycle() {
        // Mirrors VaultDatabase.loadReusableUploadIntent: state IN ('prepared', 'sent').
        assertEquals(setOf("prepared", "sent"), UploadIntentPolicy.REUSABLE_STATES)
        assertTrue(UploadIntentPolicy.isReusable(UploadIntentPolicy.PREPARED))
        assertTrue(UploadIntentPolicy.isReusable(UploadIntentPolicy.SENT))
        assertFalse(UploadIntentPolicy.isReusable(UploadIntentPolicy.COMMITTED))
        assertFalse(UploadIntentPolicy.isReusable(UploadIntentPolicy.ORPHANED))
    }

    @Test
    fun ordinaryFailureKeepsIntentResumableWithSameRandomId() {
        // Stage 5 (M-5): an ordinary RPC failure must never orphan the intent; the
        // resumed job reuses the same random_id for (job, part, channel).
        assertEquals("prepared", UploadIntentPolicy.stateAfterOrdinaryFailure("prepared"))
        assertEquals("sent", UploadIntentPolicy.stateAfterOrdinaryFailure("sent"))
        assertTrue(UploadIntentPolicy.isReusable(UploadIntentPolicy.stateAfterOrdinaryFailure("sent")))
    }

    @Test
    fun missingMessageIdKeepsIntentResumable() {
        assertEquals("sent", UploadIntentPolicy.stateAfterMissingMessageId("sent"))
        assertTrue(UploadIntentPolicy.isReusable(UploadIntentPolicy.stateAfterMissingMessageId("sent")))
    }
}
