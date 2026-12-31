/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.model

/**
 * Upload intent lifecycle policy (Stage 5, M-5).
 *
 * An intent row is persisted BEFORE the send RPC with a fresh random_id, then moves
 * prepared -> sent -> committed. The states [PREPARED] and [SENT] are resumable: a
 * resumed job reuses the same random_id for the same (job, part, channel), so a retry
 * after a lost response hits RANDOM_ID_DUPLICATE on the server and the engine recovers
 * the landed message from channel history instead of producing a second copy.
 *
 * Ordinary RPC failures (timeouts, flood waits, 5xx) and responses whose message id
 * cannot be extracted must NEVER orphan the intent: the state stays resumable.
 *
 * NOTE: `VaultDatabase.loadReusableUploadIntent` mirrors [REUSABLE_STATES] in SQL
 * (`state IN ('prepared', 'sent')`); keep the two in sync (locked by unit test).
 */
object UploadIntentPolicy {

    const val PREPARED: String = "prepared"
    const val SENT: String = "sent"
    const val COMMITTED: String = "committed"
    const val ORPHANED: String = "orphaned"

    val REUSABLE_STATES: Set<String> = setOf(PREPARED, SENT)

    fun isReusable(state: String): Boolean = state in REUSABLE_STATES

    /** State after an ordinary RPC failure: unchanged, still resumable with the same random_id. */
    fun stateAfterOrdinaryFailure(currentState: String): String = currentState

    /** State when the send response arrives without an extractable message id: unchanged. */
    fun stateAfterMissingMessageId(currentState: String): String = currentState
}
