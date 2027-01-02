/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.execSQL
import vaultline.tl.ChatDialogFilterFull
import vaultline.tl.ChatGroupFull
import vaultline.tl.ChatMessageFull
import vaultline.tl.ChatReactionCount
import vaultline.tl.ChatUpdate
import vaultline.tl.ChatUserFull
import vaultline.tl.TgPeerKind
import java.io.File

/** Skema beda file dari Drive catalog — database chat tidak pernah menyentuh Drive schema. */
internal object ChatSchema {
    const val VERSION = 4

    val CREATE_STATEMENTS: List<String> = listOf(
        """
        CREATE TABLE IF NOT EXISTS chat_update_state(
          account_id TEXT NOT NULL,
          pts INTEGER NOT NULL,
          qts INTEGER NOT NULL DEFAULT 0,
          seq INTEGER NOT NULL DEFAULT 0,
          date INTEGER NOT NULL DEFAULT 0,
          PRIMARY KEY(account_id)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_channel_state(
          account_id TEXT NOT NULL,
          channel_id INTEGER NOT NULL,
          pts INTEGER NOT NULL,
          PRIMARY KEY(account_id, channel_id)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_peers(
          account_id TEXT NOT NULL,
          peer_key TEXT NOT NULL,
          kind TEXT NOT NULL,
          access_hash INTEGER,
          user_id INTEGER,
          title TEXT NOT NULL DEFAULT '',
          first_name TEXT NOT NULL DEFAULT '',
          last_name TEXT NOT NULL DEFAULT '',
          username TEXT,
          is_bot INTEGER NOT NULL DEFAULT 0,
          is_verified INTEGER NOT NULL DEFAULT 0,
          is_scam INTEGER NOT NULL DEFAULT 0,
          is_fake INTEGER NOT NULL DEFAULT 0,
          is_megagroup INTEGER NOT NULL DEFAULT 0,
          is_broadcast INTEGER NOT NULL DEFAULT 0,
          is_forum INTEGER NOT NULL DEFAULT 0,
          participants_count INTEGER NOT NULL DEFAULT 0,
          PRIMARY KEY(account_id, peer_key)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_dialogs(
          account_id TEXT NOT NULL,
          peer_key TEXT NOT NULL,
          top_message_id INTEGER NOT NULL DEFAULT 0,
          read_inbox_max_id INTEGER NOT NULL DEFAULT 0,
          read_outbox_max_id INTEGER NOT NULL DEFAULT 0,
          unread_count INTEGER NOT NULL DEFAULT 0,
          unread_mentions_count INTEGER NOT NULL DEFAULT 0,
          unread_reactions_count INTEGER NOT NULL DEFAULT 0,
          is_pinned_remote INTEGER NOT NULL DEFAULT 0,
          folder_id INTEGER NOT NULL DEFAULT 0,
          ttl_period INTEGER NOT NULL DEFAULT 0,
          is_local_favorite INTEGER NOT NULL DEFAULT 0,
          is_local_pinned INTEGER NOT NULL DEFAULT 0,
          is_local_muted INTEGER NOT NULL DEFAULT 0,
          last_message_id INTEGER NOT NULL DEFAULT 0,
          last_message_date INTEGER NOT NULL DEFAULT 0,
          last_message_text TEXT NOT NULL DEFAULT '',
          last_message_from_id TEXT,
          last_message_has_media INTEGER NOT NULL DEFAULT 0,
          PRIMARY KEY(account_id, peer_key)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_dialog_filters(
          account_id TEXT NOT NULL,
          filter_id INTEGER NOT NULL,
          title TEXT NOT NULL DEFAULT '',
          emoticon TEXT,
          include_peers TEXT NOT NULL DEFAULT '[]',
          exclude_peers TEXT NOT NULL DEFAULT '[]',
          pinned_peers TEXT NOT NULL DEFAULT '[]',
          PRIMARY KEY(account_id, filter_id)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_topics(
          account_id TEXT NOT NULL,
          peer_key TEXT NOT NULL,
          topic_id INTEGER NOT NULL,
          title TEXT NOT NULL DEFAULT '',
          unread_count INTEGER NOT NULL DEFAULT 0,
          top_message_id INTEGER NOT NULL DEFAULT 0,
          is_pinned INTEGER NOT NULL DEFAULT 0,
          is_closed INTEGER NOT NULL DEFAULT 0,
          PRIMARY KEY(account_id, peer_key, topic_id)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_messages(
          account_id TEXT NOT NULL,
          peer_key TEXT NOT NULL,
          msg_id INTEGER NOT NULL,
          topic_id INTEGER NOT NULL DEFAULT 0,
          from_key TEXT,
          from_name TEXT,
          date INTEGER NOT NULL DEFAULT 0,
          edit_date INTEGER NOT NULL DEFAULT 0,
          text TEXT NOT NULL DEFAULT '',
          entities_json TEXT NOT NULL DEFAULT '[]',
          media_kind TEXT NOT NULL DEFAULT 'none',
          doc_id INTEGER,
          doc_access_hash INTEGER,
          doc_name TEXT,
          doc_mime TEXT,
          doc_size INTEGER NOT NULL DEFAULT 0,
          doc_dc_id INTEGER NOT NULL DEFAULT 0,
          photo_id INTEGER,
          photo_name TEXT,
          photo_width INTEGER NOT NULL DEFAULT 0,
          photo_height INTEGER NOT NULL DEFAULT 0,
          photo_size INTEGER NOT NULL DEFAULT 0,
          photo_dc_id INTEGER NOT NULL DEFAULT 0,
          grouped_id INTEGER NOT NULL DEFAULT 0,
          reply_to_msg_id INTEGER NOT NULL DEFAULT 0,
          reply_to_top_id INTEGER NOT NULL DEFAULT 0,
          reply_peer_key TEXT,
          quote_text TEXT,
          fwd_peer_key TEXT,
          fwd_name TEXT,
          fwd_date INTEGER NOT NULL DEFAULT 0,
          is_outgoing INTEGER NOT NULL DEFAULT 0,
          is_pinned INTEGER NOT NULL DEFAULT 0,
          views INTEGER NOT NULL DEFAULT 0,
          discussion_count INTEGER NOT NULL DEFAULT 0,
          reactions_json TEXT NOT NULL DEFAULT '[]',
          keyboard_json TEXT NOT NULL DEFAULT '[]',
          saved_to_vaultline_ref TEXT,
          is_deleted INTEGER NOT NULL DEFAULT 0,
          service_kind TEXT,
          doc_file_ref_b64 TEXT,
          photo_file_ref_b64 TEXT,
          PRIMARY KEY(account_id, peer_key, msg_id)
        ) STRICT
        """.trimIndent(),
        """
        CREATE VIRTUAL TABLE IF NOT EXISTS chat_messages_fts
          USING fts5(text, from_name, tokenize='trigram')
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_auto_save_rules(
          account_id TEXT NOT NULL,
          peer_key TEXT NOT NULL,
          topic_id INTEGER NOT NULL DEFAULT 0,
          enabled INTEGER NOT NULL DEFAULT 0,
          media_types TEXT NOT NULL DEFAULT 'photo,document,video,audio,voice,video_note,gif,sticker',
          target_folder_id TEXT,
          mode TEXT NOT NULL DEFAULT 'LOCAL_INDEX_ONLY',
          last_indexed_msg_id INTEGER NOT NULL DEFAULT 0,
          saved_count INTEGER NOT NULL DEFAULT 0,
          PRIMARY KEY(account_id, peer_key, topic_id)
        ) STRICT
        """.trimIndent(),
        """
CREATE TABLE IF NOT EXISTS chat_outbox (
    account_id TEXT NOT NULL,
    local_id INTEGER NOT NULL,
    peer_key TEXT NOT NULL,
    topic_id INTEGER NOT NULL DEFAULT 0,
    reply_to_msg_id INTEGER NOT NULL DEFAULT 0,
    reply_to_top_id INTEGER NOT NULL DEFAULT 0,
    text TEXT NOT NULL DEFAULT '',
    entities_json TEXT NOT NULL DEFAULT '[]',
    random_id INTEGER NOT NULL,
    state TEXT NOT NULL DEFAULT 'PENDING',
    fail_reason TEXT NOT NULL DEFAULT '',
    retry_after_epoch_ms INTEGER NOT NULL DEFAULT 0,
    server_msg_id INTEGER NOT NULL DEFAULT 0,
    created_epoch_ms INTEGER NOT NULL DEFAULT 0,
    updated_epoch_ms INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (account_id, local_id),
    UNIQUE (account_id, random_id)
) STRICT""",
        """
CREATE TABLE IF NOT EXISTS chat_drafts (
    account_id TEXT NOT NULL,
    peer_key TEXT NOT NULL,
    topic_id INTEGER NOT NULL DEFAULT 0,
    text TEXT NOT NULL,
    reply_to_msg_id INTEGER NOT NULL DEFAULT 0,
    updated_epoch_ms INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (account_id, peer_key, topic_id)
) STRICT""",
        """
CREATE TABLE IF NOT EXISTS chat_bot_commands (
    account_id TEXT NOT NULL,
    bot_key TEXT NOT NULL,
    command TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    PRIMARY KEY (account_id, bot_key, command)
) STRICT""",
        """
CREATE TABLE IF NOT EXISTS chat_reply_keyboards (
    account_id TEXT NOT NULL,
    peer_key TEXT NOT NULL,
    msg_id INTEGER NOT NULL,
    kind TEXT NOT NULL DEFAULT 'reply',
    keyboard_json TEXT NOT NULL DEFAULT '[]',
    updated_epoch_ms INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (account_id, peer_key, msg_id)
) STRICT""",
        """
        CREATE TABLE IF NOT EXISTS chat_media_transfers(
          account_id TEXT NOT NULL,
          transfer_id TEXT NOT NULL,
          direction TEXT NOT NULL,
          peer_key TEXT NOT NULL DEFAULT '',
          msg_id INTEGER NOT NULL DEFAULT 0,
          local_outbox_id INTEGER NOT NULL DEFAULT 0,
          file_id INTEGER NOT NULL DEFAULT 0,
          file_key_hash TEXT NOT NULL DEFAULT '',
          part_size INTEGER NOT NULL DEFAULT 0,
          total_parts INTEGER NOT NULL DEFAULT 0,
          completed_parts INTEGER NOT NULL DEFAULT 0,
          bytes_done INTEGER NOT NULL DEFAULT 0,
          total_bytes INTEGER NOT NULL DEFAULT 0,
          temp_path TEXT NOT NULL DEFAULT '',
          final_path TEXT NOT NULL DEFAULT '',
          mime_type TEXT NOT NULL DEFAULT '',
          status TEXT NOT NULL DEFAULT 'QUEUED',
          error_code TEXT NOT NULL DEFAULT '',
          updated_at INTEGER NOT NULL DEFAULT 0,
          payload_json TEXT NOT NULL DEFAULT '',
          PRIMARY KEY(account_id, transfer_id)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_media_cache_index(
          account_id TEXT NOT NULL,
          cache_key TEXT NOT NULL,
          category TEXT NOT NULL,
          local_path TEXT NOT NULL,
          size_bytes INTEGER NOT NULL DEFAULT 0,
          is_protected INTEGER NOT NULL DEFAULT 0,
          last_accessed_at INTEGER NOT NULL DEFAULT 0,
          created_at INTEGER NOT NULL DEFAULT 0,
          PRIMARY KEY(account_id, cache_key)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_sticker_sets(
          account_id TEXT NOT NULL,
          set_id INTEGER NOT NULL,
          access_hash INTEGER NOT NULL DEFAULT 0,
          title TEXT NOT NULL DEFAULT '',
          short_name TEXT NOT NULL DEFAULT '',
          doc_count INTEGER NOT NULL DEFAULT 0,
          hash INTEGER NOT NULL DEFAULT 0,
          official INTEGER NOT NULL DEFAULT 0,
          masks INTEGER NOT NULL DEFAULT 0,
          thumb_document_id INTEGER NOT NULL DEFAULT 0,
          updated_at INTEGER NOT NULL DEFAULT 0,
          PRIMARY KEY(account_id, set_id)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_saved_gifs(
          account_id TEXT NOT NULL,
          doc_id INTEGER NOT NULL,
          access_hash INTEGER NOT NULL DEFAULT 0,
          file_ref_b64 TEXT NOT NULL DEFAULT '',
          mime_type TEXT NOT NULL DEFAULT '',
          size_bytes INTEGER NOT NULL DEFAULT 0,
          dc_id INTEGER NOT NULL DEFAULT 0,
          date INTEGER NOT NULL DEFAULT 0,
          position INTEGER NOT NULL DEFAULT 0,
          PRIMARY KEY(account_id, doc_id)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_push_settings(
          account_id TEXT NOT NULL,
          mode TEXT NOT NULL DEFAULT 'OFF',
          distributor_pkg TEXT NOT NULL DEFAULT '',
          privacy_hide_preview INTEGER NOT NULL DEFAULT 0,
          mute_respect INTEGER NOT NULL DEFAULT 1,
          last_sync_at INTEGER NOT NULL DEFAULT 0,
          status_redacted TEXT NOT NULL DEFAULT '',
          PRIMARY KEY(account_id)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_meta_kv(
          account_id TEXT NOT NULL,
          kv_key TEXT NOT NULL,
          kv_value TEXT NOT NULL,
          PRIMARY KEY(account_id, kv_key)
        ) STRICT
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS chat_schema_meta(
          key TEXT PRIMARY KEY,
          value TEXT NOT NULL
        ) STRICT
        """.trimIndent(),
    )

    val CREATE_INDEXES: List<String> = listOf(
        "CREATE INDEX IF NOT EXISTS idx_chat_messages_peer_date ON chat_messages(account_id, peer_key, msg_id DESC)",
        "CREATE INDEX IF NOT EXISTS idx_chat_dialogs_account ON chat_dialogs(account_id, peer_key)",
        "CREATE INDEX IF NOT EXISTS idx_chat_topics_peer ON chat_topics(account_id, peer_key, topic_id)",
        "CREATE INDEX IF NOT EXISTS idx_chat_outbox_peer ON chat_outbox(account_id, peer_key, created_epoch_ms)",
        "CREATE INDEX IF NOT EXISTS idx_chat_media_transfers_status ON chat_media_transfers(account_id, status, updated_at)",
        "CREATE INDEX IF NOT EXISTS idx_chat_media_cache_lru ON chat_media_cache_index(account_id, is_protected, last_accessed_at)",
    )
}

/**
 * Penyimpanan chat lokal per-akun: SQLite terpisah dari Drive catalog.
 * Semua operasi sinkron kecil dan atomik per transaksi pemanggil.
 */
class ChatStore internal constructor(
    private val driver: SQLiteDriver,
    private val dbPath: String,
) {
    constructor(file: File, driver: SQLiteDriver) : this(driver, file.absolutePath) {
        initSchema()
    }

    private val threadConn = ThreadLocal<SQLiteConnection>()
    private val txDepth = ThreadLocal<Int>()
    private val allConns = java.util.Collections.synchronizedList(ArrayList<SQLiteConnection>())

    // Satu koneksi per thread pemanggil (WAL): engine, save-service, dan
    // snapshot UI tidak pernah berbagi handle SQLite yang sama.
    private val conn: SQLiteConnection
        get() {
            threadConn.get()?.let { return it }
            val created = driver.open(dbPath)
            created.execSQL("PRAGMA synchronous=NORMAL")
            created.execSQL("PRAGMA foreign_keys=ON")
            created.execSQL("PRAGMA busy_timeout=5000")
            synchronized(allConns) { allConns.add(created) }
            threadConn.set(created)
            return created
        }

    private fun initSchema() {
        conn.execSQL("PRAGMA journal_mode=WAL")
        conn.execSQL("PRAGMA synchronous=NORMAL")
        conn.execSQL("PRAGMA foreign_keys=ON")
        inTransaction {
            for (sql in ChatSchema.CREATE_STATEMENTS) conn.execSQL(sql)
            for (sql in ChatSchema.CREATE_INDEXES) conn.execSQL(sql)
            migrateV2ColumnsAndFts()
            conn.prepare("INSERT OR REPLACE INTO chat_schema_meta(key, value) VALUES('version', ?)").use { st ->
                st.bindText(1, ChatSchema.VERSION.toString())
                st.step()
            }
        }
    }

    private fun migrateV2ColumnsAndFts() {
        val columns = HashSet<String>()
        conn.prepare("PRAGMA table_info(chat_messages)").use { st ->
            while (st.step()) columns.add(st.getText(1))
        }
        if ("doc_file_ref_b64" !in columns) {
            conn.execSQL("ALTER TABLE chat_messages ADD COLUMN doc_file_ref_b64 TEXT")
        }
        if ("poll_json" !in columns) {
            conn.execSQL("ALTER TABLE chat_messages ADD COLUMN poll_json TEXT NOT NULL DEFAULT ''")
        }
        if ("markup_kind" !in columns) {
            conn.execSQL("ALTER TABLE chat_messages ADD COLUMN markup_kind TEXT NOT NULL DEFAULT ''")
        }
        if ("photo_file_ref_b64" !in columns) {
            conn.execSQL("ALTER TABLE chat_messages ADD COLUMN photo_file_ref_b64 TEXT")
        }
        if ("photo_access_hash" !in columns) {
            conn.execSQL("ALTER TABLE chat_messages ADD COLUMN photo_access_hash INTEGER")
        }
        if ("doc_waveform_b64" !in columns) {
            conn.execSQL("ALTER TABLE chat_messages ADD COLUMN doc_waveform_b64 TEXT")
        }
        // Stage 4: payload_json pada chat_media_transfers untuk DB v4 lama.
        conn.execSQL(
            "CREATE TABLE IF NOT EXISTS chat_media_transfers (" +
                "transfer_id TEXT NOT NULL, account_id TEXT NOT NULL, " +
                "chat_key TEXT NOT NULL DEFAULT '', msg_id INTEGER NOT NULL DEFAULT 0, " +
                "kind TEXT NOT NULL, direction TEXT NOT NULL, " +
                "remote_doc_id INTEGER NOT NULL DEFAULT 0, remote_access_hash INTEGER, " +
                "remote_file_ref_b64 TEXT, total_size INTEGER NOT NULL DEFAULT 0, " +
                "completed_parts INTEGER NOT NULL DEFAULT 0, state TEXT NOT NULL DEFAULT 'pending', " +
                "error TEXT, created_at INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL DEFAULT 0, " +
                "payload_json TEXT NOT NULL DEFAULT '', " +
                "PRIMARY KEY(account_id, transfer_id)) STRICT",
        )
        val transferColumns = HashSet<String>()
        conn.prepare("PRAGMA table_info(chat_media_transfers)").use { st ->
            while (st.step()) transferColumns.add(st.getText(1))
        }
        if ("payload_json" !in transferColumns) {
            conn.execSQL("ALTER TABLE chat_media_transfers ADD COLUMN payload_json TEXT NOT NULL DEFAULT ''")
        }
        val oldVersion = conn.prepare("SELECT value FROM chat_schema_meta WHERE key = 'version'").use { st ->
            if (st.step()) st.getText(0) else null
        }
        if (oldVersion != ChatSchema.VERSION.toString()) {
            conn.execSQL("DROP TABLE IF EXISTS chat_messages_fts")
            conn.execSQL(
                "CREATE VIRTUAL TABLE chat_messages_fts USING fts5(text, from_name, tokenize='trigram')",
            )
            val rows = ArrayList<Triple<Long, String, String>>()
            conn.prepare("SELECT rowid, text, COALESCE(from_name, '') FROM chat_messages WHERE is_deleted = 0").use { st ->
                while (st.step()) rows.add(Triple(st.getLong(0), st.getText(1), st.getText(2)))
            }
            conn.prepare("INSERT INTO chat_messages_fts(rowid, text, from_name) VALUES(?, ?, ?)").use { st ->
                for ((rowid, text, fromName) in rows) {
                    st.bindLong(1, rowid)
                    st.bindText(2, text)
                    st.bindText(3, fromName)
                    st.step()
                    st.reset()
                }
            }
        }
    }

    fun close() {
        val copy = synchronized(allConns) { allConns.toList() }
        synchronized(allConns) { allConns.clear() }
        threadConn.remove()
        txDepth.remove()
        for (c in copy) runCatching { c.close() }
    }

    internal fun <T> inTransaction(block: () -> T): T {
        val depth = txDepth.get() ?: 0
        if (depth > 0) {
            txDepth.set(depth + 1)
            try {
                return block()
            } finally {
                txDepth.set(depth)
            }
        }
        val c = conn
        c.execSQL("BEGIN IMMEDIATE")
        txDepth.set(1)
        try {
            val result = block()
            c.execSQL("COMMIT")
            return result
        } catch (e: Throwable) {
            runCatching { c.execSQL("ROLLBACK") }
            throw e
        } finally {
            txDepth.remove()
        }
    }

    // ---- update state ----

    data class UpdateState(val pts: Int, val qts: Int, val seq: Int, val date: Int)

    fun loadUpdateState(accountId: String): UpdateState? =
        conn.prepare(
            "SELECT pts, qts, seq, date FROM chat_update_state WHERE account_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            if (!st.step()) return null
            UpdateState(st.getLong(0).toInt(), st.getLong(1).toInt(), st.getLong(2).toInt(), st.getLong(3).toInt())
        }

    fun saveUpdateState(accountId: String, state: UpdateState) {
        conn.prepare(
            """
            INSERT INTO chat_update_state(account_id, pts, qts, seq, date) VALUES(?, ?, ?, ?, ?)
            ON CONFLICT(account_id) DO UPDATE SET pts=excluded.pts, qts=excluded.qts, seq=excluded.seq, date=excluded.date
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindLong(2, state.pts.toLong())
            st.bindLong(3, state.qts.toLong())
            st.bindLong(4, state.seq.toLong())
            st.bindLong(5, state.date.toLong())
            st.step()
        }
    }

    fun loadChannelPts(accountId: String, channelId: Long): Int? =
        conn.prepare(
            "SELECT pts FROM chat_channel_state WHERE account_id = ? AND channel_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindLong(2, channelId)
            if (!st.step()) return null
            st.getLong(0).toInt()
        }

    fun saveChannelPts(accountId: String, channelId: Long, pts: Int) {
        conn.prepare(
            """
            INSERT INTO chat_channel_state(account_id, channel_id, pts) VALUES(?, ?, ?)
            ON CONFLICT(account_id, channel_id) DO UPDATE SET pts=excluded.pts
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindLong(2, channelId)
            st.bindLong(3, pts.toLong())
            st.step()
        }
    }

    // ---- peers ----

    fun upsertUser(accountId: String, user: ChatUserFull) {
        val key = "u${user.id}"
        conn.prepare(
            """
            INSERT INTO chat_peers(account_id, peer_key, kind, access_hash, user_id, first_name, last_name, username, is_bot, is_verified, is_scam, is_fake)
            VALUES(?, ?, 'user', ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, peer_key) DO UPDATE SET
              access_hash=COALESCE(excluded.access_hash, chat_peers.access_hash),
              first_name=CASE WHEN excluded.first_name <> '' THEN excluded.first_name ELSE chat_peers.first_name END,
              last_name=CASE WHEN excluded.last_name <> '' THEN excluded.last_name ELSE chat_peers.last_name END,
              username=COALESCE(excluded.username, chat_peers.username), is_bot=excluded.is_bot, is_verified=excluded.is_verified,
              is_scam=excluded.is_scam, is_fake=excluded.is_fake
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, key)
            user.accessHash?.let { st.bindLong(3, it) } ?: st.bindNull(3)
            st.bindLong(4, user.id)
            st.bindText(5, user.firstName)
            st.bindText(6, user.lastName)
            user.username?.let { st.bindText(7, it) } ?: st.bindNull(7)
            st.bindLong(8, if (user.isBot) 1L else 0L)
            st.bindLong(9, if (user.isVerified) 1L else 0L)
            st.bindLong(10, if (user.isScam) 1L else 0L)
            st.bindLong(11, if (user.isFake) 1L else 0L)
            st.step()
        }
    }

    fun upsertGroup(accountId: String, group: ChatGroupFull) {
        val key = when (group.kind) {
            TgPeerKind.CHANNEL -> "ch${group.id}"
            TgPeerKind.CHAT -> "c${group.id}"
            TgPeerKind.USER -> "u${group.id}"
        }
        val kindText = when (group.kind) {
            TgPeerKind.CHANNEL -> if (group.isMegagroup) "supergroup" else "channel"
            TgPeerKind.CHAT -> "group"
            TgPeerKind.USER -> "user"
        }
        conn.prepare(
            """
            INSERT INTO chat_peers(account_id, peer_key, kind, access_hash, title, username, is_verified, is_scam, is_fake, is_megagroup, is_broadcast, is_forum, participants_count)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, peer_key) DO UPDATE SET
              access_hash=COALESCE(excluded.access_hash, chat_peers.access_hash),
              title=CASE WHEN excluded.title <> '' THEN excluded.title ELSE chat_peers.title END,
              username=COALESCE(excluded.username, chat_peers.username),
              is_verified=excluded.is_verified, is_scam=excluded.is_scam, is_fake=excluded.is_fake,
              is_megagroup=excluded.is_megagroup, is_broadcast=excluded.is_broadcast, is_forum=excluded.is_forum,
              participants_count=excluded.participants_count
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, key)
            st.bindText(3, kindText)
            group.accessHash?.let { st.bindLong(4, it) } ?: st.bindNull(4)
            st.bindText(5, group.title)
            group.username?.let { st.bindText(6, it) } ?: st.bindNull(6)
            st.bindLong(7, if (group.isVerified) 1L else 0L)
            st.bindLong(8, if (group.isScam) 1L else 0L)
            st.bindLong(9, if (group.isFake) 1L else 0L)
            st.bindLong(10, if (group.isMegagroup) 1L else 0L)
            st.bindLong(11, if (group.isBroadcast) 1L else 0L)
            st.bindLong(12, if (group.isForum) 1L else 0L)
            st.bindLong(13, group.participantsCount.toLong())
            st.step()
        }
    }

    fun upsertUsers(accountId: String, users: List<ChatUserFull>) {
        for (u in users) upsertUser(accountId, u)
    }

    fun upsertGroups(accountId: String, groups: List<ChatGroupFull>) {
        for (g in groups) upsertGroup(accountId, g)
    }

    data class PeerRow(
        val peerKey: String,
        val kind: String,
        val accessHash: Long? = null,
        val title: String = "",
        val firstName: String = "",
        val lastName: String = "",
        val username: String? = null,
        val isBot: Boolean = false,
        val isVerified: Boolean = false,
        val isScam: Boolean = false,
        val isFake: Boolean = false,
        val isMegagroup: Boolean = false,
        val isBroadcast: Boolean = false,
        val isForum: Boolean = false,
    ) {
        val displayName: String
            get() = when {
                title.isNotBlank() -> title
                listOf(firstName, lastName).any { it.isNotBlank() } ->
                    listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
                username != null -> "@$username"
                else -> peerKey
            }
    }

    fun loadPeer(accountId: String, peerKey: String): PeerRow? =
        conn.prepare(
            """
            SELECT peer_key, kind, access_hash, title, first_name, last_name, username, is_bot, is_verified, is_scam, is_fake, is_megagroup, is_broadcast, is_forum
            FROM chat_peers WHERE account_id = ? AND peer_key = ?
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            if (!st.step()) return null
            PeerRow(
                peerKey = st.getText(0),
                kind = st.getText(1),
                accessHash = if (st.isNull(2)) null else st.getLong(2),
                title = st.getText(3),
                firstName = st.getText(4),
                lastName = st.getText(5),
                username = if (st.isNull(6)) null else st.getText(6),
                isBot = st.getLong(7) == 1L,
                isVerified = st.getLong(8) == 1L,
                isScam = st.getLong(9) == 1L,
                isFake = st.getLong(10) == 1L,
                isMegagroup = st.getLong(11) == 1L,
                isBroadcast = st.getLong(12) == 1L,
                isForum = st.getLong(13) == 1L,
            )
        }

    fun loadAccessHash(accountId: String, peerKey: String): Long? = loadPeer(accountId, peerKey)?.accessHash

    // ---- dialogs ----

    fun upsertDialog(accountId: String, dialog: ChatDialogRow) {
        conn.prepare(
            """
            INSERT INTO chat_dialogs(account_id, peer_key, top_message_id, read_inbox_max_id, read_outbox_max_id,
              unread_count, unread_mentions_count, unread_reactions_count, is_pinned_remote, folder_id, ttl_period)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, peer_key) DO UPDATE SET
              top_message_id=excluded.top_message_id,
              read_inbox_max_id=excluded.read_inbox_max_id,
              read_outbox_max_id=excluded.read_outbox_max_id,
              unread_count=excluded.unread_count,
              unread_mentions_count=excluded.unread_mentions_count,
              unread_reactions_count=excluded.unread_reactions_count,
              is_pinned_remote=excluded.is_pinned_remote,
              folder_id=excluded.folder_id,
              ttl_period=excluded.ttl_period
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, dialog.peerKey)
            st.bindLong(3, dialog.topMessageId.toLong())
            st.bindLong(4, dialog.readInboxMaxId.toLong())
            st.bindLong(5, dialog.readOutboxMaxId.toLong())
            st.bindLong(6, dialog.unreadCount.toLong())
            st.bindLong(7, dialog.unreadMentionsCount.toLong())
            st.bindLong(8, dialog.unreadReactionsCount.toLong())
            st.bindLong(9, if (dialog.isPinnedRemote) 1L else 0L)
            st.bindLong(10, dialog.folderId.toLong())
            st.bindLong(11, dialog.ttlPeriod.toLong())
            st.step()
        }
    }

    fun setDialogLocalFlags(
        accountId: String,
        peerKey: String,
        favorite: Boolean? = null,
        pinned: Boolean? = null,
        muted: Boolean? = null,
    ) {
        conn.prepare(
            """
            INSERT INTO chat_dialogs(account_id, peer_key, is_local_favorite, is_local_pinned, is_local_muted)
            VALUES(?, ?, COALESCE(?, 0), COALESCE(?, 0), COALESCE(?, 0))
            ON CONFLICT(account_id, peer_key) DO UPDATE SET
              is_local_favorite=COALESCE(?, is_local_favorite),
              is_local_pinned=COALESCE(?, is_local_pinned),
              is_local_muted=COALESCE(?, is_local_muted)
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            if (favorite == null) st.bindNull(3) else st.bindLong(3, if (favorite) 1L else 0L)
            if (pinned == null) st.bindNull(4) else st.bindLong(4, if (pinned) 1L else 0L)
            if (muted == null) st.bindNull(5) else st.bindLong(5, if (muted) 1L else 0L)
            if (favorite == null) st.bindNull(6) else st.bindLong(6, if (favorite) 1L else 0L)
            if (pinned == null) st.bindNull(7) else st.bindLong(7, if (pinned) 1L else 0L)
            if (muted == null) st.bindNull(8) else st.bindLong(8, if (muted) 1L else 0L)
            st.step()
        }
    }

    fun updateDialogLastMessage(accountId: String, peerKey: String, message: ChatMessageRow) {
        conn.prepare(
            """
            INSERT INTO chat_dialogs(account_id, peer_key, last_message_id, last_message_date, last_message_text, last_message_from_id, last_message_has_media)
            VALUES(?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, peer_key) DO UPDATE SET
              last_message_id=excluded.last_message_id,
              last_message_date=excluded.last_message_date,
              last_message_text=excluded.last_message_text,
              last_message_from_id=excluded.last_message_from_id,
              last_message_has_media=excluded.last_message_has_media
            WHERE excluded.last_message_date >= chat_dialogs.last_message_date
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, message.msgId.toLong())
            st.bindLong(4, message.date.toLong())
            st.bindText(5, message.text.take(512))
            message.fromKey?.let { st.bindText(6, it) } ?: st.bindNull(6)
            st.bindLong(7, if (message.mediaKind != "none") 1L else 0L)
            st.step()
        }
    }

    fun loadDialogs(accountId: String): List<ChatDialogRow> {
        val out = ArrayList<ChatDialogRow>()
        conn.prepare(
            """
            SELECT peer_key, top_message_id, read_inbox_max_id, read_outbox_max_id, unread_count,
                   unread_mentions_count, unread_reactions_count, is_pinned_remote, folder_id, ttl_period,
                   is_local_favorite, is_local_pinned, is_local_muted,
                   last_message_id, last_message_date, last_message_text, last_message_from_id, last_message_has_media
            FROM chat_dialogs WHERE account_id = ?
            ORDER BY (is_local_pinned OR is_pinned_remote) DESC, last_message_date DESC, peer_key ASC
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            while (st.step()) {
                out.add(
                    ChatDialogRow(
                        peerKey = st.getText(0),
                        topMessageId = st.getLong(1).toInt(),
                        readInboxMaxId = st.getLong(2).toInt(),
                        readOutboxMaxId = st.getLong(3).toInt(),
                        unreadCount = st.getLong(4).toInt(),
                        unreadMentionsCount = st.getLong(5).toInt(),
                        unreadReactionsCount = st.getLong(6).toInt(),
                        isPinnedRemote = st.getLong(7) == 1L,
                        folderId = st.getLong(8).toInt(),
                        ttlPeriod = st.getLong(9).toInt(),
                        isLocalFavorite = st.getLong(10) == 1L,
                        isLocalPinned = st.getLong(11) == 1L,
                        isLocalMuted = st.getLong(12) == 1L,
                        lastMessageId = st.getLong(13).toInt(),
                        lastMessageDate = st.getLong(14).toInt(),
                        lastMessageText = st.getText(15),
                        lastMessageFromId = if (st.isNull(16)) null else st.getText(16),
                        lastMessageHasMedia = st.getLong(17) == 1L,
                    ),
                )
            }
        }
        return out
    }

    fun loadDialog(accountId: String, peerKey: String): ChatDialogRow? =
        loadDialogs(accountId).firstOrNull { it.peerKey == peerKey }

    fun applyReadOutbox(accountId: String, peerKey: String, maxId: Int) {
        conn.prepare(
            """
            UPDATE chat_dialogs SET read_outbox_max_id = MAX(read_outbox_max_id, ?)
            WHERE account_id = ? AND peer_key = ?
            """.trimIndent(),
        ).use { st ->
            st.bindLong(1, maxId.toLong())
            st.bindText(2, accountId)
            st.bindText(3, peerKey)
            st.step()
        }
    }

    fun applyDialogPinnedRemote(accountId: String, peerKey: String, folderId: Int, pinned: Boolean) {
        conn.prepare(
            """
            UPDATE chat_dialogs SET is_pinned_remote = ?, folder_id = ?
            WHERE account_id = ? AND peer_key = ?
            """.trimIndent(),
        ).use { st ->
            st.bindLong(1, if (pinned) 1L else 0L)
            st.bindLong(2, folderId.toLong())
            st.bindText(3, accountId)
            st.bindText(4, peerKey)
            st.step()
        }
    }

    fun applyReadInbox(accountId: String, peerKey: String, maxId: Int, stillUnread: Int) {
        conn.prepare(
            """
            UPDATE chat_dialogs SET read_inbox_max_id = MAX(read_inbox_max_id, ?),
              unread_count = ?
            WHERE account_id = ? AND peer_key = ?
            """.trimIndent(),
        ).use { st ->
            st.bindLong(1, maxId.toLong())
            st.bindLong(2, stillUnread.toLong())
            st.bindText(3, accountId)
            st.bindText(4, peerKey)
            st.step()
        }
    }

    fun upsertDialogFilters(accountId: String, filters: List<ChatDialogFilterFull>) {
        conn.prepare(
            """
            INSERT INTO chat_dialog_filters(account_id, filter_id, title, emoticon, include_peers, exclude_peers, pinned_peers)
            VALUES(?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, filter_id) DO UPDATE SET
              title=excluded.title, emoticon=excluded.emoticon, include_peers=excluded.include_peers,
              exclude_peers=excluded.exclude_peers, pinned_peers=excluded.pinned_peers
            """.trimIndent(),
        ).use { st ->
            for (f in filters) {
                st.bindText(1, accountId)
                st.bindLong(2, f.id.toLong())
                st.bindText(3, f.title)
                f.emoticon?.let { st.bindText(4, it) } ?: st.bindNull(4)
                st.bindText(5, ChatJson.encodeStringList(f.includePeerKeys))
                st.bindText(6, ChatJson.encodeStringList(f.excludePeerKeys))
                st.bindText(7, ChatJson.encodeStringList(f.pinnedPeerKeys))
                st.step()
                st.reset()
            }
        }
    }

    // ---- topics ----

    fun upsertTopic(accountId: String, peerKey: String, topic: ChatTopicRow) {
        conn.prepare(
            """
            INSERT INTO chat_topics(account_id, peer_key, topic_id, title, unread_count, top_message_id, is_pinned, is_closed)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, peer_key, topic_id) DO UPDATE SET
              title=excluded.title, unread_count=excluded.unread_count,
              top_message_id=excluded.top_message_id, is_pinned=excluded.is_pinned, is_closed=excluded.is_closed
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, topic.topicId.toLong())
            st.bindText(4, topic.title)
            st.bindLong(5, topic.unreadCount.toLong())
            st.bindLong(6, topic.topMessageId.toLong())
            st.bindLong(7, if (topic.isPinned) 1L else 0L)
            st.bindLong(8, if (topic.isClosed) 1L else 0L)
            st.step()
        }
    }

    fun loadTopics(accountId: String, peerKey: String): List<ChatTopicRow> {
        val out = ArrayList<ChatTopicRow>()
        conn.prepare(
            """
            SELECT topic_id, title, unread_count, top_message_id, is_pinned, is_closed
            FROM chat_topics WHERE account_id = ? AND peer_key = ?
            ORDER BY is_pinned DESC, top_message_id DESC, topic_id ASC
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            while (st.step()) {
                out.add(
                    ChatTopicRow(
                        topicId = st.getLong(0).toInt(),
                        title = st.getText(1),
                        unreadCount = st.getLong(2).toInt(),
                        topMessageId = st.getLong(3).toInt(),
                        isPinned = st.getLong(4) == 1L,
                        isClosed = st.getLong(5) == 1L,
                    ),
                )
            }
        }
        return out
    }

    // ---- messages ----

    fun upsertMessage(accountId: String, row: ChatMessageRow) {
        inTransaction { upsertMessageBody(accountId, row) }
    }

    fun upsertMessages(accountId: String, rows: List<ChatMessageRow>) {
        if (rows.isEmpty()) return
        inTransaction {
            for (row in rows) upsertMessageBody(accountId, row)
        }
    }

    private fun upsertMessageBody(accountId: String, row: ChatMessageRow) {
        conn.prepare(
            """
            INSERT INTO chat_messages(
              account_id, peer_key, msg_id, topic_id, from_key, from_name, date, edit_date, text, entities_json,
              media_kind, doc_id, doc_access_hash, doc_name, doc_mime, doc_size, doc_dc_id,
              photo_id, photo_name, photo_width, photo_height, photo_size, photo_dc_id,
              grouped_id, reply_to_msg_id, reply_to_top_id, reply_peer_key, quote_text,
              fwd_peer_key, fwd_name, fwd_date, is_outgoing, is_pinned, views, discussion_count,
              reactions_json, keyboard_json, saved_to_vaultline_ref, is_deleted, service_kind, doc_file_ref_b64, photo_file_ref_b64, poll_json, markup_kind, photo_access_hash, doc_waveform_b64)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, peer_key, msg_id) DO UPDATE SET
              topic_id=excluded.topic_id, from_key=excluded.from_key, from_name=excluded.from_name,
              date=excluded.date, edit_date=excluded.edit_date, text=excluded.text, entities_json=excluded.entities_json,
              media_kind=excluded.media_kind, doc_id=excluded.doc_id, doc_access_hash=excluded.doc_access_hash,
              doc_name=excluded.doc_name, doc_mime=excluded.doc_mime, doc_size=excluded.doc_size, doc_dc_id=excluded.doc_dc_id,
              photo_id=excluded.photo_id, photo_name=excluded.photo_name, photo_width=excluded.photo_width,
              photo_height=excluded.photo_height, photo_size=excluded.photo_size, photo_dc_id=excluded.photo_dc_id,
              grouped_id=excluded.grouped_id, reply_to_msg_id=excluded.reply_to_msg_id,
              reply_to_top_id=excluded.reply_to_top_id, reply_peer_key=excluded.reply_peer_key,
              quote_text=excluded.quote_text, fwd_peer_key=excluded.fwd_peer_key, fwd_name=excluded.fwd_name,
              fwd_date=excluded.fwd_date, is_outgoing=excluded.is_outgoing, is_pinned=excluded.is_pinned,
              views=excluded.views, discussion_count=excluded.discussion_count,
              reactions_json=excluded.reactions_json, keyboard_json=excluded.keyboard_json,
              is_deleted=0, service_kind=excluded.service_kind,
              doc_file_ref_b64=COALESCE(excluded.doc_file_ref_b64, chat_messages.doc_file_ref_b64),
              photo_file_ref_b64=COALESCE(excluded.photo_file_ref_b64, chat_messages.photo_file_ref_b64),
              poll_json=excluded.poll_json, markup_kind=excluded.markup_kind,
              photo_access_hash=COALESCE(excluded.photo_access_hash, chat_messages.photo_access_hash),
              doc_waveform_b64=COALESCE(excluded.doc_waveform_b64, chat_messages.doc_waveform_b64)
            """.trimIndent(),
        ).use { st ->
            bindMessage(st, accountId, row)
            st.step()
        }
        refreshFtsFor(accountId, row.peerKey, row.msgId)
        updateDialogLastMessage(accountId, row.peerKey, row)
    }

    private fun bindMessage(st: SQLiteStatement, accountId: String, row: ChatMessageRow) {
        st.bindText(1, accountId)
        st.bindText(2, row.peerKey)
        st.bindLong(3, row.msgId.toLong())
        st.bindLong(4, row.topicId.toLong())
        row.fromKey?.let { st.bindText(5, it) } ?: st.bindNull(5)
        row.fromName?.let { st.bindText(6, it) } ?: st.bindNull(6)
        st.bindLong(7, row.date.toLong())
        st.bindLong(8, row.editDate.toLong())
        st.bindText(9, row.text)
        st.bindText(10, row.entitiesJson)
        st.bindText(11, row.mediaKind)
        row.docId?.let { st.bindLong(12, it) } ?: st.bindNull(12)
        row.docAccessHash?.let { st.bindLong(13, it) } ?: st.bindNull(13)
        row.docName?.let { st.bindText(14, it) } ?: st.bindNull(14)
        row.docMime?.let { st.bindText(15, it) } ?: st.bindNull(15)
        st.bindLong(16, row.docSize)
        st.bindLong(17, row.docDcId.toLong())
        row.photoId?.let { st.bindLong(18, it) } ?: st.bindNull(18)
        row.photoName?.let { st.bindText(19, it) } ?: st.bindNull(19)
        st.bindLong(20, row.photoWidth.toLong())
        st.bindLong(21, row.photoHeight.toLong())
        st.bindLong(22, row.photoSize)
        st.bindLong(23, row.photoDcId.toLong())
        st.bindLong(24, row.groupedId)
        st.bindLong(25, row.replyToMsgId.toLong())
        st.bindLong(26, row.replyToTopId.toLong())
        row.replyPeerKey?.let { st.bindText(27, it) } ?: st.bindNull(27)
        row.quoteText?.let { st.bindText(28, it) } ?: st.bindNull(28)
        row.fwdPeerKey?.let { st.bindText(29, it) } ?: st.bindNull(29)
        row.fwdName?.let { st.bindText(30, it) } ?: st.bindNull(30)
        st.bindLong(31, row.fwdDate.toLong())
        st.bindLong(32, if (row.isOutgoing) 1L else 0L)
        st.bindLong(33, if (row.isPinned) 1L else 0L)
        st.bindLong(34, row.views.toLong())
        st.bindLong(35, row.discussionCount.toLong())
        st.bindText(36, row.reactionsJson)
        st.bindText(37, row.keyboardJson)
        row.savedToVaultlineRef?.let { st.bindText(38, it) } ?: st.bindNull(38)
        st.bindLong(39, if (row.isDeleted) 1L else 0L)
        row.serviceKind?.let { st.bindText(40, it) } ?: st.bindNull(40)
        row.docFileRefB64?.let { st.bindText(41, it) } ?: st.bindNull(41)
        row.photoFileRefB64?.let { st.bindText(42, it) } ?: st.bindNull(42)
        st.bindText(43, row.pollJson)
        st.bindText(44, row.markupKind)
        row.photoAccessHash?.let { st.bindLong(45, it) } ?: st.bindNull(45)
        row.docWaveformB64?.let { st.bindText(46, it) } ?: st.bindNull(46)
    }

    private fun messageFromRow(st: SQLiteStatement, offset: Int): ChatMessageRow {
        fun txt(i: Int): String? = if (st.isNull(offset + i)) null else st.getText(offset + i)
        return ChatMessageRow(
            peerKey = st.getText(offset),
            msgId = st.getLong(offset + 1).toInt(),
            topicId = st.getLong(offset + 2).toInt(),
            fromKey = txt(3),
            fromName = txt(4),
            date = st.getLong(offset + 5).toInt(),
            editDate = st.getLong(offset + 6).toInt(),
            text = st.getText(offset + 7),
            entitiesJson = st.getText(offset + 8),
            mediaKind = st.getText(offset + 9),
            docId = if (st.isNull(offset + 10)) null else st.getLong(offset + 10),
            docAccessHash = if (st.isNull(offset + 11)) null else st.getLong(offset + 11),
            docName = txt(12),
            docMime = txt(13),
            docSize = st.getLong(offset + 14),
            docDcId = st.getLong(offset + 15).toInt(),
            photoId = if (st.isNull(offset + 16)) null else st.getLong(offset + 16),
            photoName = txt(17),
            photoWidth = st.getLong(offset + 18).toInt(),
            photoHeight = st.getLong(offset + 19).toInt(),
            photoSize = st.getLong(offset + 20),
            photoDcId = st.getLong(offset + 21).toInt(),
            groupedId = st.getLong(offset + 22),
            replyToMsgId = st.getLong(offset + 23).toInt(),
            replyToTopId = st.getLong(offset + 24).toInt(),
            replyPeerKey = txt(25),
            quoteText = txt(26),
            fwdPeerKey = txt(27),
            fwdName = txt(28),
            fwdDate = st.getLong(offset + 29).toInt(),
            isOutgoing = st.getLong(offset + 30) == 1L,
            isPinned = st.getLong(offset + 31) == 1L,
            views = st.getLong(offset + 32).toInt(),
            discussionCount = st.getLong(offset + 33).toInt(),
            reactionsJson = st.getText(offset + 34),
            keyboardJson = st.getText(offset + 35),
            savedToVaultlineRef = txt(36),
            isDeleted = st.getLong(offset + 37) == 1L,
            serviceKind = txt(38),
            docFileRefB64 = txt(39),
            photoFileRefB64 = txt(40),
            pollJson = st.getText(offset + 41),
            markupKind = st.getText(offset + 42),
            photoAccessHash = if (st.isNull(offset + 43)) null else st.getLong(offset + 43),
            docWaveformB64 = txt(44),
        )
    }

    private val messageColumns: String =
        "peer_key, msg_id, topic_id, from_key, from_name, date, edit_date, text, entities_json, " +
            "media_kind, doc_id, doc_access_hash, doc_name, doc_mime, doc_size, doc_dc_id, " +
            "photo_id, photo_name, photo_width, photo_height, photo_size, photo_dc_id, " +
            "grouped_id, reply_to_msg_id, reply_to_top_id, reply_peer_key, quote_text, " +
            "fwd_peer_key, fwd_name, fwd_date, is_outgoing, is_pinned, views, discussion_count, " +
            "reactions_json, keyboard_json, saved_to_vaultline_ref, is_deleted, service_kind, doc_file_ref_b64, photo_file_ref_b64, poll_json, markup_kind, photo_access_hash, doc_waveform_b64"

    fun loadMessage(accountId: String, peerKey: String, msgId: Int): ChatMessageRow? =
        conn.prepare(
            "SELECT $messageColumns FROM chat_messages WHERE account_id = ? AND peer_key = ? AND msg_id = ? AND is_deleted = 0",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, msgId.toLong())
            if (!st.step()) return null
            messageFromRow(st, 0)
        }

    fun loadHistory(accountId: String, peerKey: String, beforeId: Int, limit: Int): List<ChatMessageRow> {
        val out = ArrayList<ChatMessageRow>()
        conn.prepare(
            """
            SELECT $messageColumns FROM chat_messages
            WHERE account_id = ? AND peer_key = ? AND is_deleted = 0 AND (? = 0 OR msg_id < ?)
            ORDER BY msg_id DESC LIMIT ?
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, beforeId.toLong())
            st.bindLong(4, beforeId.toLong())
            st.bindLong(5, limit.coerceIn(1, 500).toLong())
            while (st.step()) out.add(messageFromRow(st, 0))
        }
        return out.sortedBy { it.msgId }
    }

    fun loadHistoryPageDesc(accountId: String, peerKey: String, beforeId: Int, limit: Int): List<ChatMessageRow> {
        val out = ArrayList<ChatMessageRow>()
        conn.prepare(
            """
            SELECT $messageColumns FROM chat_messages
            WHERE account_id = ? AND peer_key = ? AND is_deleted = 0 AND (? = 0 OR msg_id < ?)
            ORDER BY msg_id DESC LIMIT ?
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, beforeId.toLong())
            st.bindLong(4, beforeId.toLong())
            st.bindLong(5, limit.coerceIn(1, 500).toLong())
            while (st.step()) out.add(messageFromRow(st, 0))
        }
        return out
    }

    fun loadHistoryPageDescForTopic(
        accountId: String,
        peerKey: String,
        beforeId: Int,
        limit: Int,
        topicId: Int,
    ): List<ChatMessageRow> {
        val out = ArrayList<ChatMessageRow>()
        conn.prepare(
            """
            SELECT $messageColumns FROM chat_messages
            WHERE account_id = ? AND peer_key = ? AND is_deleted = 0 AND (? = 0 OR msg_id < ?)
              AND (? = 0 OR topic_id = ? OR msg_id = ?)
            ORDER BY msg_id DESC LIMIT ?
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, beforeId.toLong())
            st.bindLong(4, beforeId.toLong())
            st.bindLong(5, topicId.toLong())
            st.bindLong(6, topicId.toLong())
            st.bindLong(7, topicId.toLong())
            st.bindLong(8, limit.coerceIn(1, 1000).toLong())
            while (st.step()) out.add(messageFromRow(st, 0))
        }
        return out
    }

    fun loadMessagesAfter(
        accountId: String,
        peerKey: String,
        afterId: Int,
        topicId: Int = 0,
        limit: Int = 200,
    ): List<ChatMessageRow> {
        val out = ArrayList<ChatMessageRow>()
        conn.prepare(
            """
            SELECT $messageColumns FROM chat_messages
            WHERE account_id = ? AND peer_key = ? AND is_deleted = 0 AND msg_id > ?
              AND (? = 0 OR topic_id = ? OR msg_id = ?)
            ORDER BY msg_id ASC LIMIT ?
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, afterId.toLong())
            st.bindLong(4, topicId.toLong())
            st.bindLong(5, topicId.toLong())
            st.bindLong(6, topicId.toLong())
            st.bindLong(7, limit.coerceIn(1, 1000).toLong())
            while (st.step()) out.add(messageFromRow(st, 0))
        }
        return out
    }

    fun deleteMessages(accountId: String, peerKey: String, ids: List<Int>) {
        if (ids.isEmpty()) return
        inTransaction { deleteMessagesBody(accountId, peerKey, ids) }
    }

    /** Tandai satu pesan terhapus lokal (patch optimis setelah RPC delete sukses). */
    fun markMessageDeleted(accountId: String, peerKey: String, msgId: Int) {
        conn.prepare(
            "UPDATE chat_messages SET is_deleted = 1 WHERE account_id = ? AND peer_key = ? AND msg_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, msgId.toLong())
            st.step()
        }
    }

    internal fun deleteMessagesBody(accountId: String, peerKey: String, ids: List<Int>) {
        if (ids.isEmpty()) return
        val placeholders = ids.joinToString(",") { "?" }
        conn.prepare(
            "UPDATE chat_messages SET is_deleted = 1 WHERE account_id = ? AND peer_key = ? AND msg_id IN ($placeholders)",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            ids.forEachIndexed { index, id -> st.bindLong(3 + index, id.toLong()) }
            st.step()
        }
        for (id in ids) deleteFtsFor(accountId, peerKey, id)
    }

    fun deleteMessagesByIds(accountId: String, ids: List<Int>) {
        if (ids.isEmpty()) return
        inTransaction { deleteMessagesByIdsBody(accountId, ids) }
    }

    internal fun deleteMessagesByIdsBody(accountId: String, ids: List<Int>) {
        if (ids.isEmpty()) return
        val placeholders = ids.joinToString(",") { "?" }
        val rowids = ArrayList<Long>()
        conn.prepare(
            "SELECT rowid FROM chat_messages WHERE account_id = ? AND msg_id IN ($placeholders) AND is_deleted = 0",
        ).use { st ->
            st.bindText(1, accountId)
            ids.forEachIndexed { index, id -> st.bindLong(2 + index, id.toLong()) }
            while (st.step()) rowids.add(st.getLong(0))
        }
        conn.prepare(
            "UPDATE chat_messages SET is_deleted = 1 WHERE account_id = ? AND msg_id IN ($placeholders)",
        ).use { st ->
            st.bindText(1, accountId)
            ids.forEachIndexed { index, id -> st.bindLong(2 + index, id.toLong()) }
            st.step()
        }
        for (rowid in rowids) deleteFtsByRowid(rowid)
    }

    fun markSavedToVaultline(accountId: String, peerKey: String, msgId: Int, ref: String) {
        conn.prepare(
            "UPDATE chat_messages SET saved_to_vaultline_ref = ? WHERE account_id = ? AND peer_key = ? AND msg_id = ?",
        ).use { st ->
            st.bindText(1, ref)
            st.bindText(2, accountId)
            st.bindText(3, peerKey)
            st.bindLong(4, msgId.toLong())
            st.step()
        }
    }

    fun pinnedMessage(accountId: String, peerKey: String): ChatMessageRow? {
        val out = loadHistoryPageDesc(accountId, peerKey, 0, 200).firstOrNull { it.isPinned }
        return out ?: conn.prepare(
            "SELECT $messageColumns FROM chat_messages WHERE account_id = ? AND peer_key = ? AND is_pinned = 1 AND is_deleted = 0 ORDER BY msg_id DESC LIMIT 1",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            if (!st.step()) null else messageFromRow(st, 0)
        }
    }

    // ---- FTS ----

    private fun rowidFor(accountId: String, peerKey: String, msgId: Int): Long =
        conn.prepare(
            "SELECT rowid FROM chat_messages WHERE account_id = ? AND peer_key = ? AND msg_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, msgId.toLong())
            if (!st.step()) 0L else st.getLong(0)
        }

    private fun refreshFtsFor(accountId: String, peerKey: String, msgId: Int) {
        val rowid = rowidFor(accountId, peerKey, msgId)
        if (rowid == 0L) return
        val row = loadMessage(accountId, peerKey, msgId) ?: return
        deleteFtsByRowid(rowid)
        conn.prepare(
            "INSERT INTO chat_messages_fts(rowid, text, from_name) VALUES(?, ?, ?)",
        ).use { st ->
            st.bindLong(1, rowid)
            st.bindText(2, row.text)
            st.bindText(3, row.fromName ?: "")
            st.step()
        }
    }

    private fun deleteFtsFor(accountId: String, peerKey: String, msgId: Int) {
        val rowid = rowidFor(accountId, peerKey, msgId)
        if (rowid == 0L) return
        deleteFtsByRowid(rowid)
    }

    private fun deleteFtsByRowid(rowid: Long) {
        conn.prepare("DELETE FROM chat_messages_fts WHERE rowid = ?").use { st ->
            st.bindLong(1, rowid)
            st.step()
        }
    }

    fun searchMessages(accountId: String, query: String, peerKey: String? = null, limit: Int = 100): List<ChatMessageRow> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        val tokens = trimmed.split(Regex("\\s+")).filter { it.length >= 3 }
        if (trimmed.length < 3 || tokens.isEmpty()) {
            // Tokenizer trigram FTS5 tidak bisa menjawab query <3 karakter;
            // dua karakter tetap dicari lewat LIKE lokal yang jujur.
            val esc = trimmed.replace("!", "!!").replace("%", "!%").replace("_", "!_")
            val like = "%$esc%"
            val out = ArrayList<ChatMessageRow>()
            val sql = buildString {
                append("SELECT $messageColumnsField FROM chat_messages m ")
                append("WHERE (m.text LIKE ? ESCAPE '!' OR m.from_name LIKE ? ESCAPE '!') ")
                append("AND m.account_id = ? AND m.is_deleted = 0 ")
                if (peerKey != null) append("AND m.peer_key = ? ")
                append("ORDER BY m.msg_id DESC LIMIT ?")
            }
            conn.prepare(sql).use { st ->
                st.bindText(1, like)
                st.bindText(2, like)
                st.bindText(3, accountId)
                var idx = 4
                if (peerKey != null) st.bindText(idx++, peerKey)
                st.bindLong(idx, limit.coerceIn(1, 500).toLong())
                while (st.step()) out.add(messageFromRow(st, 0))
            }
            return out.sortedBy { it.msgId }
        }
        val match = tokens.joinToString(" AND ") { "\"${escapeFtsPhrase(it)}\"" }
        val out = ArrayList<ChatMessageRow>()
        val sql = buildString {
            append("SELECT $messageColumnsField FROM chat_messages_fts ")
            append("JOIN chat_messages m ON m.rowid = chat_messages_fts.rowid ")
            append("WHERE chat_messages_fts MATCH ? AND m.account_id = ? AND m.is_deleted = 0 ")
            if (peerKey != null) append("AND m.peer_key = ? ")
            append("ORDER BY m.msg_id DESC LIMIT ?")
        }
        conn.prepare(sql).use { st ->
            st.bindText(1, match)
            st.bindText(2, accountId)
            var idx = 3
            if (peerKey != null) {
                st.bindText(idx++, peerKey)
            }
            st.bindLong(idx, limit.coerceIn(1, 500).toLong())
            while (st.step()) out.add(messageFromRow(st, 0))
        }
        return out.sortedBy { it.msgId }
    }

    private val messageColumnsField: String get() = messageColumns.split(", ").joinToString(", ") { "m.$it" }

    private fun escapeFtsPhrase(token: String): String = token.replace("\"", "\"\"")

    // ---- auto-save rules ----

    fun loadAutoSaveRule(accountId: String, peerKey: String, topicId: Int = 0): ChatAutoSaveRule? =
        conn.prepare(
            """
            SELECT peer_key, topic_id, enabled, media_types, target_folder_id, mode, last_indexed_msg_id, saved_count
            FROM chat_auto_save_rules WHERE account_id = ? AND peer_key = ? AND topic_id = ?
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, topicId.toLong())
            if (!st.step()) return null
            ChatAutoSaveRule(
                peerKey = st.getText(0),
                topicId = st.getLong(1).toInt(),
                enabled = st.getLong(2) == 1L,
                mediaTypes = st.getText(3),
                targetFolderId = if (st.isNull(4)) null else st.getText(4),
                mode = st.getText(5),
                lastIndexedMsgId = st.getLong(6).toInt(),
                savedCount = st.getLong(7).toInt(),
            )
        }

    fun saveAutoSaveRule(accountId: String, rule: ChatAutoSaveRule) {
        conn.prepare(
            """
            INSERT INTO chat_auto_save_rules(account_id, peer_key, topic_id, enabled, media_types, target_folder_id, mode, last_indexed_msg_id, saved_count)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, peer_key, topic_id) DO UPDATE SET
              enabled=excluded.enabled, media_types=excluded.media_types, target_folder_id=excluded.target_folder_id,
              mode=excluded.mode, last_indexed_msg_id=excluded.last_indexed_msg_id, saved_count=excluded.saved_count
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, rule.peerKey)
            st.bindLong(3, rule.topicId.toLong())
            st.bindLong(4, if (rule.enabled) 1L else 0L)
            st.bindText(5, rule.mediaTypes)
            rule.targetFolderId?.let { st.bindText(6, it) } ?: st.bindNull(6)
            st.bindText(7, rule.mode)
            st.bindLong(8, rule.lastIndexedMsgId.toLong())
            st.bindLong(9, rule.savedCount.toLong())
            st.step()
        }
    }

    fun loadAutoSaveRules(accountId: String): List<ChatAutoSaveRule> {
        val out = ArrayList<ChatAutoSaveRule>()
        conn.prepare(
            """
            SELECT peer_key, topic_id, enabled, media_types, target_folder_id, mode, last_indexed_msg_id, saved_count
            FROM chat_auto_save_rules WHERE account_id = ? AND enabled = 1
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            while (st.step()) {
                out.add(
                    ChatAutoSaveRule(
                        peerKey = st.getText(0),
                        topicId = st.getLong(1).toInt(),
                        enabled = true,
                        mediaTypes = st.getText(3),
                        targetFolderId = if (st.isNull(4)) null else st.getText(4),
                        mode = st.getText(5),
                        lastIndexedMsgId = st.getLong(6).toInt(),
                        savedCount = st.getLong(7).toInt(),
                    ),
                )
            }
        }
        return out
    }

    fun advanceAutoSaveCursor(accountId: String, peerKey: String, topicId: Int, msgId: Int, incrementCount: Boolean) {
        conn.prepare(
            """
            UPDATE chat_auto_save_rules
            SET last_indexed_msg_id = MAX(last_indexed_msg_id, ?),
                saved_count = saved_count + ?
            WHERE account_id = ? AND peer_key = ? AND topic_id = ?
            """.trimIndent(),
        ).use { st ->
            st.bindLong(1, msgId.toLong())
            st.bindLong(2, if (incrementCount) 1L else 0L)
            st.bindText(3, accountId)
            st.bindText(4, peerKey)
            st.bindLong(5, topicId.toLong())
            st.step()
        }
    }

    fun countDialogs(accountId: String): Int =
        conn.prepare("SELECT COUNT(*) FROM chat_dialogs WHERE account_id = ?").use { st ->
            st.bindText(1, accountId)
            if (st.step()) st.getLong(0).toInt() else 0
        }

    fun countMessages(accountId: String): Int =
        conn.prepare(
            "SELECT COUNT(*) FROM chat_messages WHERE account_id = ? AND is_deleted = 0",
        ).use { st ->
            st.bindText(1, accountId)
            if (st.step()) st.getLong(0).toInt() else 0
        }

    fun totalUnread(accountId: String): Int =
        conn.prepare("SELECT COALESCE(SUM(unread_count), 0) FROM chat_dialogs WHERE account_id = ?").use { st ->
            st.bindText(1, accountId)
            if (!st.step()) 0 else st.getLong(0).toInt()
        }

    // ------------------------------------------------------------------
    // Stage 4: media transfers / cache index / stickers+GIFs / push settings
    // ------------------------------------------------------------------

    private val mediaTransferColumns =
        "transfer_id, direction, peer_key, msg_id, local_outbox_id, file_id, file_key_hash, " +
            "part_size, total_parts, completed_parts, bytes_done, total_bytes, temp_path, " +
            "final_path, mime_type, status, error_code, updated_at, payload_json"

    fun upsertMediaTransfer(accountId: String, row: ChatMediaTransferRow) {
        conn.prepare(
            """
            INSERT OR REPLACE INTO chat_media_transfers(account_id, transfer_id, direction, peer_key,
              msg_id, local_outbox_id, file_id, file_key_hash, part_size, total_parts,
              completed_parts, bytes_done, total_bytes, temp_path, final_path, mime_type,
              status, error_code, updated_at, payload_json)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, row.transferId)
            st.bindText(3, row.direction)
            st.bindText(4, row.peerKey)
            st.bindLong(5, row.msgId.toLong())
            st.bindLong(6, row.localOutboxId)
            st.bindLong(7, row.fileId)
            st.bindText(8, row.fileKeyHash)
            st.bindLong(9, row.partSize.toLong())
            st.bindLong(10, row.totalParts.toLong())
            st.bindLong(11, row.completedParts.toLong())
            st.bindLong(12, row.bytesDone)
            st.bindLong(13, row.totalBytes)
            st.bindText(14, row.tempPath)
            st.bindText(15, row.finalPath)
            st.bindText(16, row.mimeType)
            st.bindText(17, row.status)
            st.bindText(18, row.errorCode)
            st.bindLong(19, row.updatedAt)
            st.bindText(20, row.payloadJson)
            st.step()
        }
    }

    fun mediaTransfer(accountId: String, transferId: String): ChatMediaTransferRow? =
        conn.prepare(
            "SELECT $mediaTransferColumns FROM chat_media_transfers WHERE account_id = ? AND transfer_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, transferId)
            if (st.step()) mediaTransferFromRow(st) else null
        }

    fun mediaTransfers(accountId: String, status: String? = null): List<ChatMediaTransferRow> {
        val out = ArrayList<ChatMediaTransferRow>()
        val sql = if (status == null) {
            "SELECT $mediaTransferColumns FROM chat_media_transfers WHERE account_id = ? ORDER BY updated_at DESC, transfer_id"
        } else {
            "SELECT $mediaTransferColumns FROM chat_media_transfers WHERE account_id = ? AND status = ? ORDER BY updated_at DESC, transfer_id"
        }
        conn.prepare(sql).use { st ->
            st.bindText(1, accountId)
            if (status != null) st.bindText(2, status)
            while (st.step()) out.add(mediaTransferFromRow(st))
        }
        return out
    }

    fun deleteMediaTransfer(accountId: String, transferId: String) {
        conn.prepare("DELETE FROM chat_media_transfers WHERE account_id = ? AND transfer_id = ?").use { st ->
            st.bindText(1, accountId)
            st.bindText(2, transferId)
            st.step()
        }
    }

    private fun mediaTransferFromRow(st: SQLiteStatement): ChatMediaTransferRow =
        ChatMediaTransferRow(
            transferId = st.getText(0),
            direction = st.getText(1),
            peerKey = st.getText(2),
            msgId = st.getLong(3).toInt(),
            localOutboxId = st.getLong(4),
            fileId = st.getLong(5),
            fileKeyHash = st.getText(6),
            partSize = st.getLong(7).toInt(),
            totalParts = st.getLong(8).toInt(),
            completedParts = st.getLong(9).toInt(),
            bytesDone = st.getLong(10),
            totalBytes = st.getLong(11),
            tempPath = st.getText(12),
            finalPath = st.getText(13),
            mimeType = st.getText(14),
            status = st.getText(15),
            errorCode = st.getText(16),
            updatedAt = st.getLong(17),
            payloadJson = st.getText(18),
        )

    private val mediaCacheColumns =
        "cache_key, category, local_path, size_bytes, is_protected, last_accessed_at, created_at"

    fun upsertMediaCache(accountId: String, row: ChatMediaCacheRow) {
        conn.prepare(
            """
            INSERT OR REPLACE INTO chat_media_cache_index(account_id, cache_key, category,
              local_path, size_bytes, is_protected, last_accessed_at, created_at)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, row.cacheKey)
            st.bindText(3, row.category)
            st.bindText(4, row.localPath)
            st.bindLong(5, row.sizeBytes)
            st.bindLong(6, if (row.isProtected) 1L else 0L)
            st.bindLong(7, row.lastAccessedAt)
            st.bindLong(8, row.createdAt)
            st.step()
        }
    }

    fun mediaCacheEntry(accountId: String, cacheKey: String): ChatMediaCacheRow? =
        conn.prepare(
            "SELECT $mediaCacheColumns FROM chat_media_cache_index WHERE account_id = ? AND cache_key = ?",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, cacheKey)
            if (st.step()) mediaCacheFromRow(st) else null
        }

    fun mediaCacheTotalsByCategory(accountId: String): Map<String, Long> {
        val out = LinkedHashMap<String, Long>()
        conn.prepare(
            "SELECT category, COALESCE(SUM(size_bytes), 0) FROM chat_media_cache_index WHERE account_id = ? GROUP BY category",
        ).use { st ->
            st.bindText(1, accountId)
            while (st.step()) out[st.getText(0)] = st.getLong(1)
        }
        return out
    }

    fun mediaCacheTotalBytes(accountId: String): Long =
        conn.prepare(
            "SELECT COALESCE(SUM(size_bytes), 0) FROM chat_media_cache_index WHERE account_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            if (st.step()) st.getLong(0) else 0L
        }

    /**
     * Baris cache TERLAMA yang boleh dieviktori (belum terproteksi) sampai
     * kelebihan di atas [maxBytes] tertutup. Baris terproteksi tidak pernah
     * dipilih — jaminan keras Cache Manager Stage 4.
     */
    fun mediaCacheEvictableLru(accountId: String, maxBytes: Long): List<ChatMediaCacheRow> {
        if (maxBytes < 0L) return emptyList()
        val total = mediaCacheTotalBytes(accountId)
        if (total <= maxBytes) return emptyList()
        var remainingToFree = total - maxBytes
        val out = ArrayList<ChatMediaCacheRow>()
        conn.prepare(
            "SELECT $mediaCacheColumns FROM chat_media_cache_index " +
                "WHERE account_id = ? AND is_protected = 0 ORDER BY last_accessed_at ASC, created_at ASC, cache_key",
        ).use { st ->
            st.bindText(1, accountId)
            while (remainingToFree > 0L && st.step()) {
                val row = mediaCacheFromRow(st)
                out.add(row)
                remainingToFree -= row.sizeBytes
            }
        }
        return out
    }

    fun deleteMediaCache(accountId: String, cacheKey: String) {
        conn.prepare("DELETE FROM chat_media_cache_index WHERE account_id = ? AND cache_key = ?").use { st ->
            st.bindText(1, accountId)
            st.bindText(2, cacheKey)
            st.step()
        }
    }

    fun touchMediaCache(accountId: String, cacheKey: String, atMs: Long) {
        conn.prepare(
            "UPDATE chat_media_cache_index SET last_accessed_at = ? WHERE account_id = ? AND cache_key = ?",
        ).use { st ->
            st.bindLong(1, atMs)
            st.bindText(2, accountId)
            st.bindText(3, cacheKey)
            st.step()
        }
    }

    private fun mediaCacheFromRow(st: SQLiteStatement): ChatMediaCacheRow =
        ChatMediaCacheRow(
            cacheKey = st.getText(0),
            category = st.getText(1),
            localPath = st.getText(2),
            sizeBytes = st.getLong(3),
            isProtected = st.getLong(4) != 0L,
            lastAccessedAt = st.getLong(5),
            createdAt = st.getLong(6),
        )

    fun upsertStickerSets(accountId: String, sets: List<ChatStickerSetRow>) {
        for (row in sets) {
            conn.prepare(
                """
                INSERT OR REPLACE INTO chat_sticker_sets(account_id, set_id, access_hash, title,
                  short_name, doc_count, hash, official, masks, thumb_document_id, updated_at)
                VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
            ).use { st ->
                st.bindText(1, accountId)
                st.bindLong(2, row.setId)
                st.bindLong(3, row.accessHash)
                st.bindText(4, row.title)
                st.bindText(5, row.shortName)
                st.bindLong(6, row.docCount.toLong())
                st.bindLong(7, row.hash.toLong())
                st.bindLong(8, if (row.official) 1L else 0L)
                st.bindLong(9, if (row.masks) 1L else 0L)
                st.bindLong(10, row.thumbDocumentId)
                st.bindLong(11, row.updatedAt)
                st.step()
            }
        }
    }

    fun stickerSets(accountId: String): List<ChatStickerSetRow> {
        val out = ArrayList<ChatStickerSetRow>()
        conn.prepare(
            "SELECT set_id, access_hash, title, short_name, doc_count, hash, official, masks, " +
                "thumb_document_id, updated_at FROM chat_sticker_sets WHERE account_id = ? ORDER BY title, set_id",
        ).use { st ->
            st.bindText(1, accountId)
            while (st.step()) {
                out.add(
                    ChatStickerSetRow(
                        setId = st.getLong(0),
                        accessHash = st.getLong(1),
                        title = st.getText(2),
                        shortName = st.getText(3),
                        docCount = st.getLong(4).toInt(),
                        hash = st.getLong(5).toInt(),
                        official = st.getLong(6) != 0L,
                        masks = st.getLong(7) != 0L,
                        thumbDocumentId = st.getLong(8),
                        updatedAt = st.getLong(9),
                    ),
                )
            }
        }
        return out
    }

    fun replaceSavedGifs(accountId: String, gifs: List<ChatSavedGifRow>) {
        inTransaction {
            conn.prepare("DELETE FROM chat_saved_gifs WHERE account_id = ?").use { st ->
                st.bindText(1, accountId)
                st.step()
            }
            for (row in gifs) {
                conn.prepare(
                    """
                    INSERT OR REPLACE INTO chat_saved_gifs(account_id, doc_id, access_hash,
                      file_ref_b64, mime_type, size_bytes, dc_id, date, position)
                    VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                ).use { st ->
                    st.bindText(1, accountId)
                    st.bindLong(2, row.docId)
                    st.bindLong(3, row.accessHash)
                    st.bindText(4, row.fileRefB64)
                    st.bindText(5, row.mimeType)
                    st.bindLong(6, row.sizeBytes)
                    st.bindLong(7, row.dcId.toLong())
                    st.bindLong(8, row.date.toLong())
                    st.bindLong(9, row.position.toLong())
                    st.step()
                }
            }
        }
    }

    fun savedGifs(accountId: String): List<ChatSavedGifRow> {
        val out = ArrayList<ChatSavedGifRow>()
        conn.prepare(
            "SELECT doc_id, access_hash, file_ref_b64, mime_type, size_bytes, dc_id, date, position " +
                "FROM chat_saved_gifs WHERE account_id = ? ORDER BY position ASC, doc_id",
        ).use { st ->
            st.bindText(1, accountId)
            while (st.step()) {
                out.add(
                    ChatSavedGifRow(
                        docId = st.getLong(0),
                        accessHash = st.getLong(1),
                        fileRefB64 = st.getText(2),
                        mimeType = st.getText(3),
                        sizeBytes = st.getLong(4),
                        dcId = st.getLong(5).toInt(),
                        date = st.getLong(6).toInt(),
                        position = st.getLong(7).toInt(),
                    ),
                )
            }
        }
        return out
    }

    fun pushSettings(accountId: String): ChatPushSettingsRow? =
        conn.prepare(
            "SELECT mode, distributor_pkg, privacy_hide_preview, mute_respect, last_sync_at, status_redacted " +
                "FROM chat_push_settings WHERE account_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            if (!st.step()) {
                null
            } else {
                ChatPushSettingsRow(
                    mode = st.getText(0),
                    distributorPkg = st.getText(1),
                    privacyHidePreview = st.getLong(2) != 0L,
                    muteRespect = st.getLong(3) != 0L,
                    lastSyncAt = st.getLong(4),
                    statusRedacted = st.getText(5),
                )
            }
        }

    fun upsertPushSettings(accountId: String, row: ChatPushSettingsRow) {
        conn.prepare(
            """
            INSERT OR REPLACE INTO chat_push_settings(account_id, mode, distributor_pkg,
              privacy_hide_preview, mute_respect, last_sync_at, status_redacted)
            VALUES(?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, row.mode)
            st.bindText(3, row.distributorPkg)
            st.bindLong(4, if (row.privacyHidePreview) 1L else 0L)
            st.bindLong(5, if (row.muteRespect) 1L else 0L)
            st.bindLong(6, row.lastSyncAt)
            st.bindText(7, row.statusRedacted)
            st.step()
        }
    }

    // Stage 4: meta KV kecil (endpoint UnifiedPush TIDAK pernah di-log).
    fun chatMetaKvPut(accountId: String, key: String, value: String) {
        ChatMetaKv.put(conn, accountId, key, value)
    }

    fun chatMetaKvGet(accountId: String, key: String): String? =
        ChatMetaKv.get(conn, accountId, key)

    fun chatMetaKvDelete(accountId: String, key: String) {
        ChatMetaKv.delete(conn, accountId, key)
    }

    fun wipeAccount(accountId: String) {
        inTransaction {
            val ftsRowids = ArrayList<Long>()
            conn.prepare("SELECT rowid FROM chat_messages WHERE account_id = ?").use { st ->
                st.bindText(1, accountId)
                while (st.step()) ftsRowids.add(st.getLong(0))
            }
            for (rowid in ftsRowids) deleteFtsByRowid(rowid)
            for (table in listOf(
                "chat_auto_save_rules", "chat_topics", "chat_dialog_filters",
                "chat_messages", "chat_dialogs", "chat_peers", "chat_channel_state", "chat_update_state",
                "chat_outbox", "chat_drafts", "chat_bot_commands", "chat_reply_keyboards",
                "chat_media_transfers", "chat_media_cache_index", "chat_sticker_sets",
                "chat_saved_gifs", "chat_push_settings", "chat_meta_kv",
            )) {
                conn.prepare("DELETE FROM $table WHERE account_id = ?").use { st ->
                    st.bindText(1, accountId)
                    st.step()
                }
            }
        }
    }

    internal fun applyMessages(accountId: String, messages: List<ChatMessageFull>, users: List<ChatUserFull>, groups: List<ChatGroupFull>) {
        inTransaction { applyMessagesInCurrentTransaction(accountId, messages, users, groups) }
    }

    internal fun applyMessagesInCurrentTransaction(accountId: String, messages: List<ChatMessageFull>, users: List<ChatUserFull>, groups: List<ChatGroupFull>) {
        upsertUsers(accountId, users)
        upsertGroups(accountId, groups)
        for (msg in messages) upsertMessageBody(accountId, fullToRow(accountId, msg, users))
    }

    internal fun applyChatUpdatesInCurrentTransaction(
        accountId: String,
        updates: List<ChatUpdate>,
        users: List<ChatUserFull>,
        groups: List<ChatGroupFull>,
    ) {
        upsertUsers(accountId, users)
        upsertGroups(accountId, groups)
        for (update in updates) {
            when (update) {
                is ChatUpdate.NewMessage -> {
                    upsertMessageBody(accountId, fullToRow(accountId, update.message, users))
                    persistMarkup(accountId, update.message)
                }
                is ChatUpdate.EditMessage -> {
                    upsertMessageBody(accountId, fullToRow(accountId, update.message, users))
                    persistMarkup(accountId, update.message)
                }
                is ChatUpdate.DeleteMessages -> {
                    val channelId = update.channelId
                    if (channelId != null) {
                        deleteMessagesBody(accountId, "ch$channelId", update.ids)
                    } else {
                        deleteMessagesByIdsBody(accountId, update.ids)
                    }
                }
                is ChatUpdate.ReadHistoryInbox -> {
                    if (loadDialog(accountId, update.peer.key) == null) {
                        upsertDialog(accountId, ChatDialogRow(peerKey = update.peer.key))
                    }
                    applyReadInbox(accountId, update.peer.key, update.maxId, update.stillUnread)
                }
                is ChatUpdate.ReadHistoryOutbox -> {
                    if (loadDialog(accountId, update.peer.key) == null) {
                        upsertDialog(accountId, ChatDialogRow(peerKey = update.peer.key))
                    }
                    applyReadOutbox(accountId, update.peer.key, update.maxId)
                }
                is ChatUpdate.ReadChannelInbox -> {
                    val peerKey = "ch${update.channelId}"
                    if (loadDialog(accountId, peerKey) == null) {
                        upsertDialog(accountId, ChatDialogRow(peerKey = peerKey))
                    }
                    applyReadInbox(accountId, peerKey, update.maxId, update.stillUnreadCount)
                }
                is ChatUpdate.ReadChannelOutbox -> {
                    val peerKey = "ch${update.channelId}"
                    if (loadDialog(accountId, peerKey) == null) {
                        upsertDialog(accountId, ChatDialogRow(peerKey = peerKey))
                    }
                    applyReadOutbox(accountId, peerKey, update.maxId)
                }
                is ChatUpdate.DialogPinned -> {
                    if (loadDialog(accountId, update.peer.key) == null) {
                        upsertDialog(accountId, ChatDialogRow(peerKey = update.peer.key))
                    }
                    applyDialogPinnedRemote(accountId, update.peer.key, update.folderId, update.pinned)
                }
                is ChatUpdate.ShortSentMessage -> {
                    val entry = findOutboxByServerMsgPlaceholder(accountId, update.serverMsgId)
                    if (entry != null) {
                        updateOutboxState(
                            accountId, entry.localId, "SENT",
                            retryAfterEpochMs = 0L, serverMsgId = update.serverMsgId,
                        )
                    }
                }
                is ChatUpdate.MessageIdPair -> {
                    val entry = findOutboxByRandomId(accountId, update.randomId)
                    if (entry != null) {
                        updateOutboxState(
                            accountId, entry.localId, "SENT",
                            retryAfterEpochMs = 0L, serverMsgId = update.serverMsgId,
                        )
                    }
                }
                is ChatUpdate.PinnedMessages -> Unit
                is ChatUpdate.WebPage -> Unit
                is ChatUpdate.ChannelTooLong -> Unit
                is ChatUpdate.Other -> Unit
            }
        }
    }

    private fun persistMarkup(accountId: String, msg: ChatMessageFull) {
        val kind = msg.markupKind
        if (kind.isBlank()) return
        saveReplyKeyboard(
            accountId = accountId,
            peerKey = msg.peer.key,
            msgId = msg.id,
            kind = kind,
            keyboardJson = ChatJson.keyboardToJson(msg.keyboardRows),
        )
    }

    private fun fullToRow(accountId: String, msg: ChatMessageFull, users: List<ChatUserFull>): ChatMessageRow {
        val fromName = msg.fromId?.let { ref ->
            users.firstOrNull { it.id == ref.id }?.displayName
                ?: loadPeer(accountId, ref.key)?.displayName
        } ?: msg.postAuthor
        return msg.toRow().copy(fromName = fromName)
    }
    // ------------------------------------------------------------------
    // Stage 3: outbox idempotent, drafts, bot commands, reply keyboards,
    // reactions & pins lokal. Semua ter-scope account_id pertama.
    // ------------------------------------------------------------------

    /** ID lokal berikutnya untuk baris outbox (negatif, tak pernah tabrakan msgId server). */
    fun nextOutboxLocalId(accountId: String): Long {
        val row = conn.prepare(
            "SELECT COALESCE(MIN(local_id), 0) FROM chat_outbox WHERE account_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            if (st.step()) st.getLong(0) else 0L
        }
        return (row - 1).coerceAtMost(-1L)
    }

    fun enqueueOutbox(accountId: String, entry: ChatOutboxEntry): Long {
        val now = System.currentTimeMillis()
        conn.prepare(
            """
            INSERT INTO chat_outbox(account_id, local_id, peer_key, topic_id, reply_to_msg_id,
              reply_to_top_id, text, entities_json, random_id, state, fail_reason,
              retry_after_epoch_ms, server_msg_id, created_epoch_ms, updated_epoch_ms)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', '', 0, 0, ?, ?)
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindLong(2, entry.localId)
            st.bindText(3, entry.peerKey)
            st.bindLong(4, entry.topicId.toLong())
            st.bindLong(5, entry.replyToMsgId.toLong())
            st.bindLong(6, entry.replyToTopId.toLong())
            st.bindText(7, entry.text)
            st.bindText(8, entry.entitiesJson)
            st.bindLong(9, entry.randomId)
            st.bindLong(10, now)
            st.bindLong(11, now)
            st.step()
        }
        return entry.localId
    }

    fun findOutboxByServerMsgPlaceholder(accountId: String, serverMsgId: Int): ChatOutboxEntry? =
        conn.prepare(
            "SELECT $outboxColumns FROM chat_outbox WHERE account_id = ? AND server_msg_id = ? AND server_msg_id > 0 LIMIT 1",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindLong(2, serverMsgId.toLong())
            if (st.step()) outboxFromRow(st) else null
        }

    fun outboxPending(accountId: String, peerKey: String? = null): List<ChatOutboxEntry> {
        val out = ArrayList<ChatOutboxEntry>()
        val sql = if (peerKey == null) {
            "SELECT $outboxColumns FROM chat_outbox WHERE account_id = ? AND state IN ('PENDING', 'SENDING') " +
                "ORDER BY local_id DESC"
        } else {
            "SELECT $outboxColumns FROM chat_outbox WHERE account_id = ? AND peer_key = ? AND state IN ('PENDING', 'SENDING') " +
                "ORDER BY local_id DESC"
        }
        conn.prepare(sql).use { st ->
            st.bindText(1, accountId)
            if (peerKey != null) st.bindText(2, peerKey)
            while (st.step()) out.add(outboxFromRow(st))
        }
        return out
    }

    fun outboxFailed(accountId: String): List<ChatOutboxEntry> {
        val out = ArrayList<ChatOutboxEntry>()
        conn.prepare(
            "SELECT $outboxColumns FROM chat_outbox WHERE account_id = ? AND state = 'FAILED' ORDER BY created_epoch_ms, local_id",
        ).use { st ->
            st.bindText(1, accountId)
            while (st.step()) out.add(outboxFromRow(st))
        }
        return out
    }

    fun findOutboxByRandomId(accountId: String, randomId: Long): ChatOutboxEntry? =
        conn.prepare("SELECT $outboxColumns FROM chat_outbox WHERE account_id = ? AND random_id = ?").use { st ->
            st.bindText(1, accountId)
            st.bindLong(2, randomId)
            if (st.step()) outboxFromRow(st) else null
        }

    fun findOutboxByLocalId(accountId: String, localId: Long): ChatOutboxEntry? =
        conn.prepare("SELECT $outboxColumns FROM chat_outbox WHERE account_id = ? AND local_id = ?").use { st ->
            st.bindText(1, accountId)
            st.bindLong(2, localId)
            if (st.step()) outboxFromRow(st) else null
        }

    fun updateOutboxState(
        accountId: String,
        localId: Long,
        state: String,
        failReason: String = "",
        retryAfterEpochMs: Long = 0L,
        serverMsgId: Int = 0,
    ) {
        conn.prepare(
            """
            UPDATE chat_outbox SET state = ?, fail_reason = ?, retry_after_epoch_ms = ?,
              server_msg_id = CASE WHEN ? > 0 THEN ? ELSE server_msg_id END,
              updated_epoch_ms = ?
            WHERE account_id = ? AND local_id = ?
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, state)
            st.bindText(2, failReason)
            st.bindLong(3, retryAfterEpochMs)
            st.bindLong(4, serverMsgId.toLong())
            st.bindLong(5, serverMsgId.toLong())
            st.bindLong(6, System.currentTimeMillis())
            st.bindText(7, accountId)
            st.bindLong(8, localId)
            st.step()
        }
    }

    fun deleteOutbox(accountId: String, localId: Long) {
        conn.prepare("DELETE FROM chat_outbox WHERE account_id = ? AND local_id = ?").use { st ->
            st.bindText(1, accountId)
            st.bindLong(2, localId)
            st.step()
        }
    }

    /** Engine start: SENDING menggantung -> PENDING dengan random_id sama (idempotent). */
    fun resetStuckSending(accountId: String) {
        conn.prepare(
            "UPDATE chat_outbox SET state = 'PENDING', updated_epoch_ms = ? " +
                "WHERE account_id = ? AND state = 'SENDING'",
        ).use { st ->
            st.bindLong(1, System.currentTimeMillis())
            st.bindText(2, accountId)
            st.step()
        }
    }

    private val outboxColumns: String =
        "local_id, peer_key, topic_id, reply_to_msg_id, reply_to_top_id, text, entities_json, " +
            "random_id, state, fail_reason, retry_after_epoch_ms, server_msg_id, created_epoch_ms"

    private fun outboxFromRow(st: SQLiteStatement): ChatOutboxEntry = ChatOutboxEntry(
        localId = st.getLong(0),
        peerKey = st.getText(1),
        topicId = st.getLong(2).toInt(),
        replyToMsgId = st.getLong(3).toInt(),
        replyToTopId = st.getLong(4).toInt(),
        text = st.getText(5),
        entitiesJson = st.getText(6),
        randomId = st.getLong(7),
        state = st.getText(8),
        failReason = st.getText(9),
        retryAfterEpochMs = st.getLong(10),
        serverMsgId = st.getLong(11).toInt(),
        createdEpochMs = st.getLong(12),
    )

    fun saveDraft(accountId: String, peerKey: String, topicId: Int, text: String, replyToMsgId: Int) {
        val now = System.currentTimeMillis()
        conn.prepare(
            """
            INSERT INTO chat_drafts(account_id, peer_key, topic_id, text, reply_to_msg_id, updated_epoch_ms)
            VALUES(?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, peer_key, topic_id) DO UPDATE SET
              text = excluded.text, reply_to_msg_id = excluded.reply_to_msg_id,
              updated_epoch_ms = excluded.updated_epoch_ms
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, topicId.toLong())
            st.bindText(4, text)
            st.bindLong(5, replyToMsgId.toLong())
            st.bindLong(6, now)
            st.step()
        }
    }

    fun loadDraft(accountId: String, peerKey: String, topicId: Int): ChatDraft? =
        conn.prepare(
            "SELECT text, reply_to_msg_id FROM chat_drafts WHERE account_id = ? AND peer_key = ? AND topic_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, topicId.toLong())
            if (st.step()) ChatDraft(st.getText(0), st.getLong(1).toInt()) else null
        }

    fun clearDraft(accountId: String, peerKey: String, topicId: Int) {
        conn.prepare(
            "DELETE FROM chat_drafts WHERE account_id = ? AND peer_key = ? AND topic_id = ?",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, topicId.toLong())
            st.step()
        }
    }

    fun saveBotCommands(accountId: String, botKey: String, commands: List<Pair<String, String>>) {
        conn.prepare(
            "INSERT OR REPLACE INTO chat_bot_commands(account_id, bot_key, command, description) VALUES(?, ?, ?, ?)",
        ).use { st ->
            for ((cmd, desc) in commands) {
                st.bindText(1, accountId)
                st.bindText(2, botKey)
                st.bindText(3, cmd)
                st.bindText(4, desc)
                st.step()
                st.reset()
            }
        }
    }

    fun loadBotCommands(accountId: String, botKey: String): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        conn.prepare(
            "SELECT command, description FROM chat_bot_commands WHERE account_id = ? AND bot_key = ? ORDER BY command",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, botKey)
            while (st.step()) out.add(st.getText(0) to st.getText(1))
        }
        return out
    }

    fun saveReplyKeyboard(
        accountId: String,
        peerKey: String,
        msgId: Int,
        kind: String,
        keyboardJson: String,
    ) {
        conn.prepare(
            """
            INSERT INTO chat_reply_keyboards(account_id, peer_key, msg_id, kind, keyboard_json, updated_epoch_ms)
            VALUES(?, ?, ?, ?, ?, ?)
            ON CONFLICT(account_id, peer_key, msg_id) DO UPDATE SET
              kind = excluded.kind, keyboard_json = excluded.keyboard_json,
              updated_epoch_ms = excluded.updated_epoch_ms
            """.trimIndent(),
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            st.bindLong(3, msgId.toLong())
            st.bindText(4, kind)
            st.bindText(5, keyboardJson)
            st.bindLong(6, System.currentTimeMillis())
            st.step()
        }
    }

    /** Markup keyboard aktif terakhir untuk peer (msg_id terbesar): null bila diminta hide. */
    fun loadActiveReplyKeyboard(accountId: String, peerKey: String): Pair<String, String>? =
        conn.prepare(
            "SELECT kind, keyboard_json FROM chat_reply_keyboards WHERE account_id = ? AND peer_key = ? " +
                "ORDER BY msg_id DESC LIMIT 1",
        ).use { st ->
            st.bindText(1, accountId)
            st.bindText(2, peerKey)
            if (st.step()) st.getText(0) to st.getText(1) else null
        }

    /** Terapkan reaksi server ke satu pesan (toggle lokal untuk label). */
    fun applyReactions(accountId: String, peerKey: String, msgId: Int, reactions: List<ChatReactionCount>) {
        val json = ChatJson.reactionsToJson(reactions)
        conn.prepare(
            "UPDATE chat_messages SET reactions_json = ? WHERE account_id = ? AND peer_key = ? AND msg_id = ?",
        ).use { st ->
            st.bindText(1, json)
            st.bindText(2, accountId)
            st.bindText(3, peerKey)
            st.bindLong(4, msgId.toLong())
            st.step()
        }
    }

    fun applyPinState(accountId: String, peerKey: String, pinnedMsgId: Int) {
        inTransaction {
            conn.prepare(
                "UPDATE chat_messages SET is_pinned = 0 WHERE account_id = ? AND peer_key = ?",
            ).use { st ->
                st.bindText(1, accountId)
                st.bindText(2, peerKey)
                st.step()
            }
            if (pinnedMsgId > 0) {
                conn.prepare(
                    "UPDATE chat_messages SET is_pinned = 1 WHERE account_id = ? AND peer_key = ? AND msg_id = ?",
                ).use { st ->
                    st.bindText(1, accountId)
                    st.bindText(2, peerKey)
                    st.bindLong(3, pinnedMsgId.toLong())
                    st.step()
                }
            }
        }
    }

}

