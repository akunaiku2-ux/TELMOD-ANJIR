/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Pure recovery planning for updates.getDifference (Stage 3, M-3).
 *
 * After each getDifference round the caller asks [nextStep] what to do next:
 * - [Step.Done]: the server tip is reached (differenceEmpty, or a full difference).
 * - [Step.Continue]: more updates are pending (differenceSlice); continue from the
 *   trailing updates.state pts.
 * - [Step.ResyncFromState]: the gap cannot be replayed from the offered payload
 *   (differenceTooLong, or a slice whose trailing state is missing); restart from
 *   updates.getState and let the caller rescan content as needed.
 */
object UpdatesRecovery {

    sealed interface Step {
        data object Done : Step
        data class Continue(val pts: Int) : Step
        data object ResyncFromState : Step
    }

    fun nextStep(difference: TlUpdatesDifference): Step = when {
        difference.isEmpty -> Step.Done
        difference.tooLongPts != null -> Step.ResyncFromState
        difference.isSlice -> difference.state?.let { Step.Continue(it.pts) } ?: Step.ResyncFromState
        else -> Step.Done
    }
}
