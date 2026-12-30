/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.engine

/**
 * Scanner histori channel khusus user (read-only ke Telegram) buat nemuin dokumen yang belum keindeks, otomatis nge-group kandidat split .001/.002/.003, dan nyimpen hasil impor dengan source_origin='imported_channel'.
 */

import vaultline.db.VaultDatabase
import vaultline.db.hasPartChannelMessage
import vaultline.db.loadChannelScanCursor
import vaultline.db.upsertChannelScanCursor
import vaultline.model.ChannelScanCursorState
import vaultline.model.FileItem
import vaultline.model.FileNames
import vaultline.model.FilePartRecord
import vaultline.model.ScanCandidateGroup
import vaultline.model.ScanCandidateMessage
import vaultline.model.Uuids
import java.util.Locale

data class ChannelHistoryPage(
    val documents: List<ScanCandidateMessage>,
    val rawMessageCount: Int,
    val oldestMessageId: Int?,
    val hasMore: Boolean,
)

interface ChannelHistorySource {
    suspend fun fetchDocumentPage(channelId: Long, offsetId: Int, limit: Int): Pair<List<ScanCandidateMessage>, Boolean>

    suspend fun fetchHistoryPage(channelId: Long, offsetId: Int, limit: Int): ChannelHistoryPage {
        val (docs, hasMore) = fetchDocumentPage(channelId, offsetId, limit)
        return ChannelHistoryPage(
            documents = docs,
            rawMessageCount = docs.size,
            oldestMessageId = docs.minOfOrNull { it.messageId },
            hasMore = hasMore,
        )
    }
}

object SplitCandidateGrouper {
    private val splitSuffixRegex = Regex("""^(.+)\.(\d{3})$""")

    fun group(messages: List<ScanCandidateMessage>): List<ScanCandidateGroup> {
        val buckets = LinkedHashMap<String, MutableList<Pair<Int, ScanCandidateMessage>>>()
        val singles = ArrayList<ScanCandidateMessage>()

        for (msg in messages) {
            val match = splitSuffixRegex.matchEntire(msg.fileName)
            if (match != null) {
                val baseName = match.groupValues[1]
                val partNum = match.groupValues[2].toIntOrNull() ?: 0
                if (partNum >= 1) {
                    val key = "${msg.channelId}:$baseName"
                    buckets.getOrPut(key) { ArrayList() }.add(partNum to msg)
                    continue
                }
            }
            singles.add(msg)
        }

        val out = ArrayList<ScanCandidateGroup>()
        for ((key, pairs) in buckets) {
            val sorted = pairs.sortedBy { it.first }
            val isContiguousMulti = sorted.size > 1 && sorted.first().first == 1
            if (isContiguousMulti) {
                val parts = sorted.map { it.second }
                val baseName = key.substringAfter(':')
                out.add(
                    ScanCandidateGroup(
                        groupId = "split:$key",
                        displayName = baseName,
                        isSplitArchive = true,
                        totalBytes = parts.sumOf { it.sizeBytes.coerceAtLeast(0L) },
                        parts = parts,
                        selected = true,
                    ),
                )
            } else {
                for ((_, msg) in sorted) singles.add(msg)
            }
        }
        for (msg in singles) {
            out.add(
                ScanCandidateGroup(
                    groupId = "single:${msg.channelId}:${msg.messageId}",
                    displayName = msg.fileName,
                    isSplitArchive = false,
                    totalBytes = msg.sizeBytes.coerceAtLeast(0L),
                    parts = listOf(msg),
                    selected = true,
                ),
            )
        }
        return out
    }
}

class ChannelScanner(
    private val database: VaultDatabase,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun scanChannel(
        channelId: Long,
        source: ChannelHistorySource,
        maxPages: Int = 5,
        pageSize: Int = 50,
        scanFromNewest: Boolean = false,
        delayMsBetweenPages: suspend () -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ): Pair<List<ScanCandidateGroup>, ChannelScanCursorState> {
        val existingCursor = database.loadChannelScanCursor(channelId) ?: ChannelScanCursorState(channelId = channelId)
        val stopAtKnownId = if (scanFromNewest) existingCursor.lastMessageId else 0
        var offsetId = if (scanFromNewest) 0 else existingCursor.oldestMessageId
        var scanned = existingCursor.scannedCount
        var found = existingCursor.foundCount
        var lastMsgId = existingCursor.lastMessageId
        var oldestMsgId = existingCursor.oldestMessageId
        var complete = if (scanFromNewest) existingCursor.isComplete else false
        val discovered = ArrayList<ScanCandidateMessage>()

        for (pageIdx in 0 until maxPages.coerceAtLeast(1)) {
            if (isCancelled()) break
            if (pageIdx > 0) delayMsBetweenPages()
            val prevOffsetId = offsetId
            val page = source.fetchHistoryPage(channelId, offsetId, pageSize.coerceIn(1, 100))
            if (page.rawMessageCount <= 0) {
                if (!scanFromNewest) complete = true
                break
            }
            scanned += page.rawMessageCount
            val pageOldest = page.oldestMessageId
            if (pageOldest != null && pageOldest > 0) {
                if (offsetId == 0 || pageOldest < offsetId) offsetId = pageOldest
                if (!scanFromNewest && (oldestMsgId == 0 || pageOldest < oldestMsgId)) oldestMsgId = pageOldest
                if (scanFromNewest && oldestMsgId == 0) oldestMsgId = pageOldest
            }
            var reachedKnown = false
            for (m in page.documents) {
                if (m.messageId > lastMsgId) lastMsgId = m.messageId
                if (!scanFromNewest && (oldestMsgId == 0 || m.messageId < oldestMsgId)) oldestMsgId = m.messageId
                if (stopAtKnownId > 0 && m.messageId <= stopAtKnownId) {
                    reachedKnown = true
                    continue
                }
                if (!database.hasPartChannelMessage(channelId, m.messageId)) {
                    discovered.add(m)
                    found++
                }
            }
            if (reachedKnown) break
            if (!page.hasMore || (prevOffsetId != 0 && offsetId == prevOffsetId)) {
                complete = true
                break
            }
        }
        val updatedCursor = ChannelScanCursorState(
            channelId = channelId,
            lastMessageId = lastMsgId,
            oldestMessageId = oldestMsgId,
            scannedCount = scanned,
            foundCount = found,
            isComplete = complete,
            updatedAtMs = clockMs(),
        )
        database.upsertChannelScanCursor(updatedCursor)
        return SplitCandidateGrouper.group(discovered) to updatedCursor
    }

    suspend fun importSelectedGroups(
        groups: List<ScanCandidateGroup>,
        parentId: String? = null,
    ): Int {
        var imported = 0
        for (group in groups.filter { it.selected && it.parts.isNotEmpty() }) {
            val fileId = Uuids.randomString()
            val first = group.parts.first()
            val mime = if (group.isSplitArchive) "application/octet-stream" else first.mimeType
            val category = FileNames.inferCategory(mime, group.displayName)
            val now = clockMs()
            val item = FileItem(
                id = fileId,
                parentId = parentId,
                name = group.displayName,
                isFolder = false,
                mimeType = mime,
                category = category,
                sizeBytes = group.totalBytes,
                modifiedMs = first.dateEpochSec.toLong() * 1000L,
                createdMs = now,
                sourceOrigin = "imported_channel",
            )
            val parts = group.parts.mapIndexed { idx, msg ->
                FilePartRecord(
                    fileId = fileId,
                    partNo = idx + 1,
                    channelId = msg.channelId,
                    messageId = msg.messageId,
                    tgDocId = msg.docId,
                    tgAccessHash = msg.accessHash,
                    tgDcId = msg.dcId,
                    plainSize = msg.sizeBytes,
                    storedSize = msg.sizeBytes,
                    storedName = msg.fileName,
                )
            }
            database.insertActiveFileWithParts(item, parts, hashAlg = null, hashValue = null)
            imported++
        }
        return imported
    }
}
