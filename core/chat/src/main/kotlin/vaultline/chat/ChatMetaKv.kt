package vaultline.chat

/**
 * Stage 4: pasangan kunci-nilai kecil untuk endpoint push &amp; meta sesi.
 *
 * Tabel `chat_meta_kv` dibuat saat migrasi v3-&gt;v4 (dan CREATE IF NOT EXISTS
 * di jalur segar). Semua kunci adalah literal kode, bukan input pengguna,
 * sehingga prepareLiteral aman. Nilai (khususnya endpoint UnifiedPush)
 * TIDAK PERNAH ditulis ke log.
 */
internal object ChatMetaKv {

    /** Nama tabel meta KV. */
    const val TABLE: String = "chat_meta_kv"

    fun ensure(conn: VaultlineDatabaseConnection): Unit = conn.use { c ->
        c.executeUpdate(
            "CREATE TABLE IF NOT EXISTS chat_meta_kv (" +
                "account_id TEXT NOT NULL, " +
                "kv_key TEXT NOT NULL, " +
                "kv_value TEXT NOT NULL, " +
                "PRIMARY KEY(account_id, kv_key)) STRICT",
        )
    }

    fun put(conn: VaultlineDatabaseConnection, accountId: String, key: String, value: String): Unit =
        conn.use { c ->
            c.prepare(
                "INSERT INTO chat_meta_kv(account_id, kv_key, kv_value) VALUES (?, ?, ?) " +
                    "ON CONFLICT(account_id, kv_key) DO UPDATE SET kv_value = excluded.kv_value",
            ).use { st ->
                st.bindText(1, accountId)
                st.bindText(2, key)
                st.bindText(3, value)
                st.executeUpdate()
            }
        }

    fun get(conn: VaultlineDatabaseConnection, accountId: String, key: String): String? =
        conn.use { c ->
            c.prepare("SELECT kv_value FROM chat_meta_kv WHERE account_id = ? AND kv_key = ?")
                .use { st ->
                    st.bindText(1, accountId)
                    st.bindText(2, key)
                    if (st.step()) st.getText(0) else null
                }
        }

    fun delete(conn: VaultlineDatabaseConnection, accountId: String, key: String): Unit =
        conn.use { c ->
            c.prepare("DELETE FROM chat_meta_kv WHERE account_id = ? AND kv_key = ?").use { st ->
                st.bindText(1, accountId)
                st.bindText(2, key)
                st.executeUpdate()
            }
        }
}
