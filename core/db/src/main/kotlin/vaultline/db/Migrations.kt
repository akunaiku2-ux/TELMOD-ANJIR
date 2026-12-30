/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.db

/**
 * Daftar migrasi skema SQLite STRICT V001 sampai V006 (katalog, FTS5 trigram, transfer bitmask, isolasi session test/prod DC, LWW, downloader HTTP/BT, TDE1, kategori cache docs, dan metadata viewer PDF/media) lengkap sama checksum SHA-256 plus auto-backup VACUUM INTO.
 */

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import java.io.File
import java.security.MessageDigest

data class DbMigration(val version: Int, val name: String, val statements: List<String>) {
    val checksumSha256: String by lazy {
        val md = MessageDigest.getInstance("SHA-256")
        md.update("$version:$name:".toByteArray(Charsets.UTF_8))
        for (s in statements) md.update(s.trim().toByteArray(Charsets.UTF_8))
        md.digest().joinToString("") { "%02x".format(it) }
    }
}

object VaultMigrations {
    val all: List<DbMigration> = listOf(
        DbMigration(
            version = 1,
            name = "V001__initial",
            statements = listOf(
                """
                CREATE TABLE IF NOT EXISTS schema_migrations (
                    version         INTEGER PRIMARY KEY,
                    name            TEXT    NOT NULL,
                    checksum_sha256 TEXT    NOT NULL,
                    applied_at_ms   INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS account_profile (
                    id                  TEXT    PRIMARY KEY,
                    tg_user_id          INTEGER UNIQUE,
                    username            TEXT,
                    display_name        TEXT,
                    is_premium          INTEGER NOT NULL DEFAULT 0 CHECK (is_premium IN (0, 1)),
                    home_dc             INTEGER,
                    index_channel_id    INTEGER,
                    index_access_hash   INTEGER,
                    read_only_mode      INTEGER NOT NULL DEFAULT 0 CHECK (read_only_mode IN (0, 1)),
                    updated_at_ms       INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS mtproto_sessions (
                    owner_kind      TEXT    NOT NULL CHECK (owner_kind IN ('user', 'bot')),
                    owner_id        INTEGER NOT NULL,
                    dc_id           INTEGER NOT NULL,
                    auth_key_sealed BLOB    NOT NULL,
                    auth_key_id     BLOB    NOT NULL,
                    server_salt     INTEGER NOT NULL,
                    time_offset_ms  INTEGER NOT NULL DEFAULT 0,
                    updated_at_ms   INTEGER NOT NULL,
                    PRIMARY KEY (owner_kind, owner_id, dc_id)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS channels (
                    channel_id              INTEGER PRIMARY KEY,
                    access_hash             INTEGER,
                    title                   TEXT    NOT NULL,
                    group_prefix            TEXT    NOT NULL DEFAULT 'vaultline',
                    rollover_index          INTEGER NOT NULL DEFAULT 0,
                    is_selected             INTEGER NOT NULL DEFAULT 0 CHECK (is_selected IN (0, 1)),
                    part_limit_threshold    INTEGER NOT NULL DEFAULT 500000,
                    part_count_est          INTEGER NOT NULL DEFAULT 0,
                    admin_count_est         INTEGER NOT NULL DEFAULT 0,
                    auto_rollover           INTEGER NOT NULL DEFAULT 1 CHECK (auto_rollover IN (0, 1)),
                    created_at_ms           INTEGER NOT NULL,
                    updated_at_ms           INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE UNIQUE INDEX IF NOT EXISTS idx_channels_one_selected
                    ON channels(is_selected) WHERE is_selected = 1
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS bots (
                    bot_id                  INTEGER PRIMARY KEY,
                    username                TEXT,
                    token_sealed            BLOB    NOT NULL,
                    status                  TEXT    NOT NULL CHECK (status IN ('healthy','cooldown','revoked','banned','disabled')),
                    cooldown_until_ms       INTEGER,
                    rate_interval_ms        INTEGER NOT NULL DEFAULT 50,
                    rate_burst              INTEGER NOT NULL DEFAULT 10,
                    max_parallel            INTEGER NOT NULL DEFAULT 4,
                    total_uploads           INTEGER NOT NULL DEFAULT 0,
                    total_flood_waits       INTEGER NOT NULL DEFAULT 0,
                    last_error              TEXT,
                    last_health_check_ms    INTEGER,
                    created_at_ms           INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS channel_bot_bindings (
                    channel_id          INTEGER NOT NULL REFERENCES channels(channel_id) ON DELETE CASCADE,
                    bot_id              INTEGER NOT NULL REFERENCES bots(bot_id) ON DELETE CASCADE,
                    is_admin_promoted   INTEGER NOT NULL DEFAULT 0 CHECK (is_admin_promoted IN (0, 1)),
                    added_at_ms         INTEGER NOT NULL,
                    PRIMARY KEY (channel_id, bot_id)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS pending_admin_revokes (
                    channel_id      INTEGER NOT NULL,
                    bot_id          INTEGER NOT NULL,
                    attempts        INTEGER NOT NULL DEFAULT 0,
                    last_error      TEXT,
                    created_at_ms   INTEGER NOT NULL,
                    PRIMARY KEY (channel_id, bot_id)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS files (
                    id                  BLOB    PRIMARY KEY,
                    parent_id           BLOB    REFERENCES files(id) ON DELETE CASCADE,
                    name                TEXT    NOT NULL,
                    kind                TEXT    NOT NULL CHECK (kind IN ('folder', 'file')),
                    mime_type           TEXT    NOT NULL DEFAULT 'application/octet-stream',
                    category            TEXT    NOT NULL DEFAULT 'other',
                    size_bytes          INTEGER NOT NULL DEFAULT 0,
                    hash_alg            TEXT,
                    hash_value          TEXT,
                    is_encrypted        INTEGER NOT NULL DEFAULT 0 CHECK (is_encrypted IN (0, 1)),
                    status              TEXT    NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'trashed', 'deletion_pending')),
                    trashed_at_ms       INTEGER,
                    is_bookmarked       INTEGER NOT NULL DEFAULT 0 CHECK (is_bookmarked IN (0, 1)),
                    is_offline_pinned   INTEGER NOT NULL DEFAULT 0 CHECK (is_offline_pinned IN (0, 1)),
                    view_position_ms    INTEGER NOT NULL DEFAULT 0,
                    view_duration_ms    INTEGER NOT NULL DEFAULT 0,
                    updated_at_ms       INTEGER NOT NULL,
                    created_at_ms       INTEGER NOT NULL,
                    lamport_ts          INTEGER NOT NULL DEFAULT 0,
                    origin_device_id    TEXT    NOT NULL DEFAULT 'local'
                ) STRICT
                """.trimIndent(),
                """
                CREATE UNIQUE INDEX IF NOT EXISTS idx_files_unique_active_name
                    ON files(COALESCE(parent_id, X'00'), name) WHERE status = 'active'
                """.trimIndent(),
                "CREATE INDEX IF NOT EXISTS idx_files_parent_status ON files(parent_id, status, kind, name)",
                "CREATE INDEX IF NOT EXISTS idx_files_recent ON files(status, updated_at_ms DESC)",
                "CREATE INDEX IF NOT EXISTS idx_files_bookmarks ON files(is_bookmarked, updated_at_ms DESC) WHERE is_bookmarked = 1",
                """
                CREATE TABLE IF NOT EXISTS file_parts (
                    file_id         BLOB    NOT NULL REFERENCES files(id) ON DELETE CASCADE,
                    part_no         INTEGER NOT NULL,
                    channel_id      INTEGER NOT NULL,
                    message_id      INTEGER NOT NULL,
                    tg_doc_id       INTEGER,
                    tg_access_hash  INTEGER,
                    tg_dc_id        INTEGER,
                    plain_size      INTEGER,
                    stored_size     INTEGER,
                    checksum        TEXT,
                    salt            TEXT,
                    block_hashes    BLOB,
                    file_ref_blob   BLOB,
                    stored_name     TEXT,
                    PRIMARY KEY (file_id, part_no),
                    UNIQUE (channel_id, message_id)
                ) STRICT
                """.trimIndent(),
                "CREATE INDEX IF NOT EXISTS idx_parts_channel ON file_parts(channel_id)",
                """
                CREATE VIRTUAL TABLE IF NOT EXISTS files_fts USING fts5(
                    file_id UNINDEXED,
                    name,
                    category,
                    tokenize = 'trigram'
                )
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS file_shares (
                    id              BLOB    PRIMARY KEY,
                    file_id         BLOB    NOT NULL REFERENCES files(id) ON DELETE CASCADE,
                    label           TEXT,
                    token_hash      TEXT,
                    expires_at_ms   INTEGER,
                    created_at_ms   INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS transfer_jobs (
                    id              TEXT    PRIMARY KEY,
                    kind            TEXT    NOT NULL CHECK (kind IN ('upload', 'download')),
                    file_id         BLOB,
                    parent_id       BLOB,
                    local_path      TEXT    NOT NULL,
                    file_name       TEXT    NOT NULL,
                    size_bytes      INTEGER NOT NULL,
                    bytes_done      INTEGER NOT NULL DEFAULT 0,
                    state           TEXT    NOT NULL CHECK (state IN ('queued','running','paused','verifying','completed','failed','cancelled')),
                    error_message   TEXT,
                    created_at_ms   INTEGER NOT NULL,
                    updated_at_ms   INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS transfer_part_bitmask (
                    job_id          TEXT    NOT NULL REFERENCES transfer_jobs(id) ON DELETE CASCADE,
                    part_no         INTEGER NOT NULL,
                    tg_file_id      INTEGER NOT NULL,
                    worker_bot_id   INTEGER,
                    slice_count     INTEGER NOT NULL,
                    done_bitmask    BLOB    NOT NULL,
                    PRIMARY KEY (job_id, part_no)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS sync_outbox (
                    op_id           TEXT    PRIMARY KEY,
                    device_id       TEXT    NOT NULL,
                    lamport_ts      INTEGER NOT NULL,
                    op_kind         TEXT    NOT NULL,
                    payload_json    TEXT    NOT NULL,
                    flushed         INTEGER NOT NULL DEFAULT 0 CHECK (flushed IN (0, 1)),
                    created_at_ms   INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS sync_state (
                    id                      INTEGER PRIMARY KEY CHECK (id = 1),
                    device_id               TEXT    NOT NULL,
                    lamport_clock           INTEGER NOT NULL DEFAULT 0,
                    last_snapshot_msg_id    INTEGER,
                    last_delta_msg_id       INTEGER,
                    ops_since_snapshot      INTEGER NOT NULL DEFAULT 0,
                    last_sync_at_ms         INTEGER
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS cache_entries (
                    path            TEXT    PRIMARY KEY,
                    category        TEXT    NOT NULL CHECK (category IN ('media','thumbnail','partial','offline','log')),
                    size_bytes      INTEGER NOT NULL,
                    last_accessed_ms INTEGER NOT NULL,
                    is_pinned       INTEGER NOT NULL DEFAULT 0 CHECK (is_pinned IN (0, 1))
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS backup_rules (
                    id              TEXT    PRIMARY KEY,
                    folder_uri      TEXT    NOT NULL,
                    target_parent_id BLOB,
                    wifi_only       INTEGER NOT NULL DEFAULT 1,
                    charging_only   INTEGER NOT NULL DEFAULT 0,
                    min_battery_pct INTEGER NOT NULL DEFAULT 20,
                    exclusions_json TEXT    NOT NULL DEFAULT '[]',
                    enabled         INTEGER NOT NULL DEFAULT 1
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS pending_tg_deletes (
                    channel_id      INTEGER NOT NULL,
                    message_id      INTEGER NOT NULL,
                    created_at_ms   INTEGER NOT NULL,
                    PRIMARY KEY (channel_id, message_id)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS proxies (
                    id              TEXT    PRIMARY KEY,
                    label           TEXT    NOT NULL,
                    kind            TEXT    NOT NULL CHECK (kind IN ('socks5','http','mtproto')),
                    host            TEXT    NOT NULL,
                    port            INTEGER NOT NULL,
                    username        TEXT,
                    secret_sealed   BLOB,
                    is_active       INTEGER NOT NULL DEFAULT 0,
                    last_latency_ms INTEGER
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS app_settings (
                    key             TEXT    PRIMARY KEY,
                    value_json      TEXT    NOT NULL,
                    updated_at_ms   INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
            ),
        ),
        DbMigration(
            version = 2,
            name = "V002__identity_and_fts",
            statements = listOf(
                """
                CREATE TABLE IF NOT EXISTS peer_access (
                    owner_kind   TEXT    NOT NULL CHECK (owner_kind IN ('user','bot')),
                    owner_id     INTEGER NOT NULL,
                    channel_id   INTEGER NOT NULL REFERENCES channels(channel_id) ON DELETE CASCADE,
                    access_hash  INTEGER NOT NULL,
                    updated_at_ms INTEGER NOT NULL,
                    PRIMARY KEY (owner_kind, owner_id, channel_id)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS part_handles (
                    owner_kind   TEXT    NOT NULL CHECK (owner_kind IN ('user','bot')),
                    owner_id     INTEGER NOT NULL,
                    channel_id   INTEGER NOT NULL,
                    message_id   INTEGER NOT NULL,
                    doc_id       INTEGER NOT NULL,
                    access_hash  INTEGER NOT NULL,
                    dc_id        INTEGER NOT NULL,
                    file_ref     BLOB    NOT NULL,
                    updated_at_ms INTEGER NOT NULL,
                    PRIMARY KEY (owner_kind, owner_id, channel_id, message_id)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS upload_intents (
                    random_id    INTEGER PRIMARY KEY,
                    job_id       TEXT    NOT NULL REFERENCES transfer_jobs(id) ON DELETE CASCADE,
                    part_no      INTEGER NOT NULL,
                    channel_id   INTEGER NOT NULL,
                    message_id   INTEGER,
                    state        TEXT    NOT NULL CHECK (state IN ('prepared','sent','committed','orphaned')),
                    created_at_ms INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS tombstones (
                    file_id      BLOB    PRIMARY KEY,
                    lamport_ts   INTEGER NOT NULL,
                    device_id    TEXT    NOT NULL,
                    purged_at_ms INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS applied_ops (
                    op_id        TEXT    PRIMARY KEY,
                    applied_at_ms INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TRIGGER IF NOT EXISTS files_ai AFTER INSERT ON files BEGIN
                    INSERT INTO files_fts(rowid, file_id, name, category) VALUES (new.rowid, new.id, new.name, new.category);
                END
                """.trimIndent(),
                """
                CREATE TRIGGER IF NOT EXISTS files_ad AFTER DELETE ON files BEGIN
                    DELETE FROM files_fts WHERE rowid = old.rowid;
                END
                """.trimIndent(),
                """
                CREATE TRIGGER IF NOT EXISTS files_au AFTER UPDATE OF name, category ON files BEGIN
                    DELETE FROM files_fts WHERE rowid = old.rowid;
                    INSERT INTO files_fts(rowid, file_id, name, category) VALUES (new.rowid, new.id, new.name, new.category);
                END
                """.trimIndent(),
            ),
        ),
        DbMigration(
            version = 3,
            name = "V003__android",
            statements = listOf(
                "ALTER TABLE transfer_jobs ADD COLUMN priority INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE transfer_jobs ADD COLUMN pause_reason TEXT CHECK (pause_reason IN ('user','system'))",
                "ALTER TABLE transfer_jobs ADD COLUMN source_size INTEGER",
                "ALTER TABLE transfer_jobs ADD COLUMN source_mtime_ms INTEGER",
                "ALTER TABLE transfer_jobs ADD COLUMN source_head_hash BLOB",
                "ALTER TABLE backup_rules ADD COLUMN interval_minutes INTEGER NOT NULL DEFAULT 360",
                """
                CREATE TABLE IF NOT EXISTS download_chunks (
                    job_id       TEXT    NOT NULL REFERENCES transfer_jobs(id) ON DELETE CASCADE,
                    part_no      INTEGER NOT NULL,
                    done_bitmask BLOB    NOT NULL,
                    PRIMARY KEY (job_id, part_no)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS backup_ledger (
                    rule_id       TEXT    NOT NULL REFERENCES backup_rules(id) ON DELETE CASCADE,
                    source_uri    TEXT    NOT NULL,
                    size_bytes    INTEGER NOT NULL,
                    mtime_ms      INTEGER NOT NULL,
                    file_id       BLOB,
                    state         TEXT    NOT NULL CHECK (state IN ('queued','done','failed','skipped')),
                    updated_at_ms INTEGER NOT NULL,
                    PRIMARY KEY (rule_id, source_uri)
                ) STRICT
                """.trimIndent(),
            ),
        ),
        DbMigration(
            version = 4,
            name = "V004__session_env_isolation",
            statements = listOf(
                """
                CREATE TABLE IF NOT EXISTS mtproto_sessions_v4 (
                    owner_kind      TEXT    NOT NULL CHECK (owner_kind IN ('user', 'bot')),
                    owner_id        INTEGER NOT NULL,
                    dc_id           INTEGER NOT NULL,
                    is_test_dc      INTEGER NOT NULL DEFAULT 0 CHECK (is_test_dc IN (0, 1)),
                    auth_key_sealed BLOB    NOT NULL,
                    auth_key_id     BLOB    NOT NULL,
                    server_salt     INTEGER NOT NULL,
                    time_offset_ms  INTEGER NOT NULL DEFAULT 0,
                    updated_at_ms   INTEGER NOT NULL,
                    PRIMARY KEY (owner_kind, owner_id, dc_id, is_test_dc)
                ) STRICT
                """.trimIndent(),
                """
                INSERT INTO mtproto_sessions_v4(owner_kind, owner_id, dc_id, is_test_dc, auth_key_sealed, auth_key_id, server_salt, time_offset_ms, updated_at_ms)
                SELECT owner_kind, owner_id, dc_id, 0, auth_key_sealed, auth_key_id, server_salt, time_offset_ms, updated_at_ms
                FROM mtproto_sessions
                """.trimIndent(),
                "DROP TABLE mtproto_sessions",
                "ALTER TABLE mtproto_sessions_v4 RENAME TO mtproto_sessions",
                "ALTER TABLE channels ADD COLUMN is_index_channel INTEGER NOT NULL DEFAULT 0 CHECK (is_index_channel IN (0, 1))",
            ),
        ),
        DbMigration(
            version = 5,
            name = "V005__extensions_and_lww",
            statements = listOf(
                "ALTER TABLE files ADD COLUMN lamport_meta INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE files ADD COLUMN device_meta TEXT NOT NULL DEFAULT 'local'",
                "ALTER TABLE files ADD COLUMN lamport_status INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE files ADD COLUMN device_status TEXT NOT NULL DEFAULT 'local'",
                "ALTER TABLE files ADD COLUMN lamport_bookmark INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE files ADD COLUMN device_bookmark TEXT NOT NULL DEFAULT 'local'",
                "ALTER TABLE files ADD COLUMN lamport_view INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE files ADD COLUMN device_view TEXT NOT NULL DEFAULT 'local'",
                "ALTER TABLE files ADD COLUMN source_origin TEXT NOT NULL DEFAULT 'app'",
                "ALTER TABLE files ADD COLUMN encryption_format TEXT NOT NULL DEFAULT 'none'",
                "ALTER TABLE files ADD COLUMN encryption_key_id TEXT",
                "ALTER TABLE files ADD COLUMN enc_meta_blob BLOB",
                """
                UPDATE files SET
                    lamport_meta = lamport_ts, device_meta = origin_device_id,
                    lamport_status = lamport_ts, device_status = origin_device_id,
                    lamport_bookmark = lamport_ts, device_bookmark = origin_device_id,
                    lamport_view = lamport_ts, device_view = origin_device_id
                """.trimIndent(),
                "ALTER TABLE backup_rules ADD COLUMN folder_template TEXT NOT NULL DEFAULT 'Backups/{device}/{yyyy}/{mm}'",
                "ALTER TABLE backup_rules ADD COLUMN sort_by_mime INTEGER NOT NULL DEFAULT 0 CHECK (sort_by_mime IN (0, 1))",
                """
                CREATE TABLE IF NOT EXISTS download_tasks (
                    id                  TEXT    PRIMARY KEY,
                    kind                TEXT    NOT NULL CHECK (kind IN ('http', 'torrent')),
                    source_uri          TEXT    NOT NULL,
                    target_file_name    TEXT    NOT NULL,
                    local_path          TEXT    NOT NULL,
                    total_bytes         INTEGER NOT NULL DEFAULT -1,
                    done_bytes          INTEGER NOT NULL DEFAULT 0,
                    connections         INTEGER NOT NULL DEFAULT 4,
                    supports_ranges     INTEGER NOT NULL DEFAULT 0 CHECK (supports_ranges IN (0, 1)),
                    etag                TEXT,
                    last_modified       TEXT,
                    expected_checksum   TEXT,
                    checksum_alg        TEXT,
                    auto_upload         INTEGER NOT NULL DEFAULT 0 CHECK (auto_upload IN (0, 1)),
                    delete_local_after  INTEGER NOT NULL DEFAULT 0 CHECK (delete_local_after IN (0, 1)),
                    encrypt_tde1_key_id TEXT,
                    direct_pipe         INTEGER NOT NULL DEFAULT 0 CHECK (direct_pipe IN (0, 1)),
                    allow_lan           INTEGER NOT NULL DEFAULT 0 CHECK (allow_lan IN (0, 1)),
                    folder_template     TEXT    NOT NULL DEFAULT 'Downloads/HTTP',
                    sort_by_mime        INTEGER NOT NULL DEFAULT 0 CHECK (sort_by_mime IN (0, 1)),
                    target_parent_id    BLOB,
                    speed_limit_bps     INTEGER NOT NULL DEFAULT 0,
                    state               TEXT    NOT NULL CHECK (state IN ('queued','probing','downloading','verifying','encrypting','uploading','paused','completed','failed','cancelled')),
                    error_message       TEXT,
                    created_at_ms       INTEGER NOT NULL,
                    updated_at_ms       INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS download_segments (
                    task_id             TEXT    NOT NULL REFERENCES download_tasks(id) ON DELETE CASCADE,
                    segment_index       INTEGER NOT NULL,
                    start_offset        INTEGER NOT NULL,
                    end_inclusive       INTEGER NOT NULL,
                    downloaded_offset   INTEGER NOT NULL,
                    completed           INTEGER NOT NULL DEFAULT 0 CHECK (completed IN (0, 1)),
                    PRIMARY KEY (task_id, segment_index)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS bt_torrents (
                    id                  TEXT    PRIMARY KEY,
                    info_hash_hex       TEXT    NOT NULL UNIQUE,
                    name                TEXT    NOT NULL,
                    magnet_or_source    TEXT    NOT NULL,
                    metainfo_blob       BLOB,
                    is_private          INTEGER NOT NULL DEFAULT 0 CHECK (is_private IN (0, 1)),
                    sequential          INTEGER NOT NULL DEFAULT 0 CHECK (sequential IN (0, 1)),
                    auto_stop_seeding   INTEGER NOT NULL DEFAULT 1 CHECK (auto_stop_seeding IN (0, 1)),
                    max_peers           INTEGER NOT NULL DEFAULT 24,
                    dl_limit_bps        INTEGER NOT NULL DEFAULT 0,
                    ul_limit_bps        INTEGER NOT NULL DEFAULT 0,
                    piece_length        INTEGER NOT NULL DEFAULT 0,
                    total_pieces        INTEGER NOT NULL DEFAULT 0,
                    piece_bitmask       BLOB    NOT NULL DEFAULT X'',
                    total_bytes         INTEGER NOT NULL DEFAULT 0,
                    done_bytes          INTEGER NOT NULL DEFAULT 0,
                    state               TEXT    NOT NULL CHECK (state IN ('queued','probing','downloading','verifying','encrypting','uploading','paused','completed','failed','cancelled')),
                    auto_upload         INTEGER NOT NULL DEFAULT 0 CHECK (auto_upload IN (0, 1)),
                    delete_local_after  INTEGER NOT NULL DEFAULT 0 CHECK (delete_local_after IN (0, 1)),
                    encrypt_tde1_key_id TEXT,
                    folder_template     TEXT    NOT NULL DEFAULT 'Downloads/Torrents/{name}',
                    sort_by_mime        INTEGER NOT NULL DEFAULT 0 CHECK (sort_by_mime IN (0, 1)),
                    save_dir            TEXT    NOT NULL DEFAULT '',
                    error_message       TEXT,
                    created_at_ms       INTEGER NOT NULL,
                    updated_at_ms       INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS bt_files (
                    torrent_id          TEXT    NOT NULL REFERENCES bt_torrents(id) ON DELETE CASCADE,
                    file_index          INTEGER NOT NULL,
                    relative_path       TEXT    NOT NULL,
                    size_bytes          INTEGER NOT NULL,
                    offset_in_torrent   INTEGER NOT NULL,
                    priority            TEXT    NOT NULL DEFAULT 'normal' CHECK (priority IN ('skip','normal','high')),
                    bytes_done          INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY (torrent_id, file_index)
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS drive_encryption_keys (
                    key_id              TEXT    PRIMARY KEY,
                    label               TEXT    NOT NULL,
                    channel_id          INTEGER,
                    format_version      INTEGER NOT NULL DEFAULT 1,
                    wrapped_key_sealed  BLOB    NOT NULL,
                    hint                TEXT    NOT NULL DEFAULT '',
                    kdf_iterations      INTEGER NOT NULL DEFAULT 600000,
                    has_backup          INTEGER NOT NULL DEFAULT 0 CHECK (has_backup IN (0, 1)),
                    backup_message_id   INTEGER,
                    is_active           INTEGER NOT NULL DEFAULT 0 CHECK (is_active IN (0, 1)),
                    created_at_ms       INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
                """
                CREATE TABLE IF NOT EXISTS channel_scan_cursors (
                    channel_id          INTEGER PRIMARY KEY,
                    last_message_id     INTEGER NOT NULL DEFAULT 0,
                    oldest_message_id   INTEGER NOT NULL DEFAULT 0,
                    scanned_count       INTEGER NOT NULL DEFAULT 0,
                    found_count         INTEGER NOT NULL DEFAULT 0,
                    is_complete         INTEGER NOT NULL DEFAULT 0 CHECK (is_complete IN (0, 1)),
                    updated_at_ms       INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
            ),
        ),
        DbMigration(
            version = 6,
            name = "V006__cache_docs_and_viewer_state",
            statements = listOf(
                """
                CREATE TABLE IF NOT EXISTS cache_entries_v6 (
                    path             TEXT    PRIMARY KEY,
                    category         TEXT    NOT NULL CHECK (category IN ('media','thumbnail','docs','partial','offline','log')),
                    size_bytes       INTEGER NOT NULL,
                    last_accessed_ms INTEGER NOT NULL,
                    is_pinned        INTEGER NOT NULL DEFAULT 0 CHECK (is_pinned IN (0, 1))
                ) STRICT
                """.trimIndent(),
                """
                INSERT INTO cache_entries_v6(path, category, size_bytes, last_accessed_ms, is_pinned)
                SELECT path, category, size_bytes, last_accessed_ms, is_pinned FROM cache_entries
                """.trimIndent(),
                "DROP TABLE cache_entries",
                "ALTER TABLE cache_entries_v6 RENAME TO cache_entries",
                "CREATE INDEX IF NOT EXISTS idx_cache_entries_lru ON cache_entries(category, is_pinned, last_accessed_ms)",
                """
                CREATE TABLE IF NOT EXISTS file_viewer_meta (
                    file_id       BLOB    PRIMARY KEY REFERENCES files(id) ON DELETE CASCADE,
                    last_page     INTEGER NOT NULL DEFAULT 0,
                    page_count    INTEGER NOT NULL DEFAULT 0,
                    rotation_deg  INTEGER NOT NULL DEFAULT 0,
                    width_px      INTEGER NOT NULL DEFAULT 0,
                    height_px     INTEGER NOT NULL DEFAULT 0,
                    duration_ms   INTEGER NOT NULL DEFAULT 0,
                    updated_at_ms INTEGER NOT NULL
                ) STRICT
                """.trimIndent(),
            ),
        ),
    )

    fun migrate(
        conn: SQLiteConnection,
        dbFile: File?,
        backupDir: File?,
        nowMs: Long = System.currentTimeMillis(),
    ): MigrationOutcome {
        conn.execSQL(
            """
            CREATE TABLE IF NOT EXISTS schema_migrations (
                version         INTEGER PRIMARY KEY,
                name            TEXT    NOT NULL,
                checksum_sha256 TEXT    NOT NULL,
                applied_at_ms   INTEGER NOT NULL
            ) STRICT
            """.trimIndent(),
        )
        val applied = LinkedHashMap<Int, String>()
        conn.prepare("SELECT version, checksum_sha256 FROM schema_migrations ORDER BY version").use { stmt ->
            while (stmt.step()) {
                applied[stmt.getLong(0).toInt()] = stmt.getText(1)
            }
        }
        val maxKnown = all.maxOf { it.version }
        val maxApplied = applied.keys.maxOrNull() ?: 0
        if (maxApplied > maxKnown) {
            return MigrationOutcome.NewerSchemaReadOnly(maxApplied, maxKnown)
        }
        for (m in all) {
            val recorded = applied[m.version]
            if (recorded != null && recorded != m.checksumSha256) {
                error("Migration checksum mismatch for v${m.version} ${m.name}")
            }
        }
        val pending = all.filter { it.version !in applied }
        if (pending.isNotEmpty() && maxApplied > 0 && dbFile != null && backupDir != null) {
            backupBeforeMigration(conn, backupDir, maxApplied, nowMs)
        }
        for (m in pending) {
            conn.execSQL("BEGIN IMMEDIATE")
            try {
                for (sql in m.statements) {
                    conn.execSQL(sql)
                }
                conn.prepare(
                    "INSERT INTO schema_migrations(version, name, checksum_sha256, applied_at_ms) VALUES (?, ?, ?, ?)",
                ).use { stmt ->
                    stmt.bindLong(1, m.version.toLong())
                    stmt.bindText(2, m.name)
                    stmt.bindText(3, m.checksumSha256)
                    stmt.bindLong(4, nowMs)
                    stmt.step()
                }
                conn.execSQL("COMMIT")
            } catch (t: Throwable) {
                runCatching { conn.execSQL("ROLLBACK") }
                throw t
            }
        }
        return MigrationOutcome.UpToDate(maxKnown)
    }

    private fun backupBeforeMigration(
        conn: SQLiteConnection,
        backupDir: File,
        fromVersion: Int,
        nowMs: Long,
    ) {
        backupDir.mkdirs()
        val target = File(backupDir, "pre_v${fromVersion}_${nowMs}.db")
        val escaped = target.absolutePath.replace("'", "''")
        conn.execSQL("VACUUM INTO '$escaped'")
        val existing = backupDir.listFiles { f -> f.name.startsWith("pre_v") && f.name.endsWith(".db") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        existing.drop(3).forEach { it.delete() }
    }
}

sealed interface MigrationOutcome {
    data class UpToDate(val version: Int) : MigrationOutcome
    data class NewerSchemaReadOnly(val foundVersion: Int, val supportedVersion: Int) : MigrationOutcome
}
