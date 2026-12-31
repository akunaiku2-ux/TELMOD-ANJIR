/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Matcher used to recover an upload intent after RANDOM_ID_DUPLICATE (Stage 5, M-5):
 * the previous send actually landed on the server but its response was lost, so the
 * retried send is rejected as a duplicate. The engine searches the channel history for
 * the message that carries the part document and commits the intent against it.
 *
 * Matching is strict-first: our uploads always carry a filename document attribute, so
 * name + size + mime must match exactly. When the filename attribute is absent (or the
 * server normalized it), a size + mime match is accepted only if it is unique.
 */
object PartMessageMatcher {

    data class Criteria(
        val storedName: String,
        val sizeBytes: Long,
        val mimeType: String,
    )

    /** Returns the id of the matching history message, or null when there is no safe match. */
    fun findMessageId(messages: List<TgMessageInfo>, criteria: Criteria): Int? {
        val exact = messages.firstOrNull { matches(it, criteria, requireName = true) }
        if (exact != null) return exact.id
        val loose = messages.filter { matches(it, criteria, requireName = false) }
        return if (loose.size == 1) loose[0].id else null
    }

    private fun matches(message: TgMessageInfo, criteria: Criteria, requireName: Boolean): Boolean {
        val doc = message.document ?: return false
        if (doc.size != criteria.sizeBytes) return false
        if (!doc.mimeType.equals(criteria.mimeType, ignoreCase = true)) return false
        if (requireName && doc.fileName != criteria.storedName) return false
        return true
    }
}
