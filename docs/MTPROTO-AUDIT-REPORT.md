

---

## Audit Forensik Total Putaran 5 (Perbandingan Penuh `tdlib`, `grammers`, & `gotd/td`)

### Commit Referensi (Read-Only di `/tmp/audit-mtproto-r5/`, Sudah Dihapus)
- **`tdlib`:** `61f2c63ee8aa0020f00d1d937b3eefb47a466767` (`https://github.com/tdlib/td.git`)
- **`grammers`:** `e6d80fc016a5808ee30f47ce33cf75a009a45afd` (`https://codeberg.org/Lonami/grammers.git`)
- **`gotd/td`:** `2e906c2bf70a63564b61b421497b5eba81177c6a` (`https://github.com/gotd/td.git`)
- Status pembersihan: `rm -rf /tmp/audit-mtproto-r5` selesai (`TMP_CLEAN`). Tidak ada kode/library asing yang disalin ke proyek atau dibundel ke APK.

### Daftar File yang Dibaca pada Putaran 5

**Proyek Vaultline (Kotlin murni, `core/` total 27.984 baris):**
- `core/mtproto`: `MtprotoCrypto.kt` (183), `PrimeAndFactor.kt` (154), `RsaKeys.kt` (124), `Srp6a.kt` (110), `TransportFraming.kt` (322), `MtprotoSession.kt` (1.148) — penuh.
- `core/tl` & `core/tl-codegen`: `MtprotoTl.kt` (480), `TlRuntime.kt` (300), `AuthTl.kt` (422), `ApiTl.kt` (764), `DriveTl.kt` (784), `core/tl-codegen/Main.kt` (198) — penuh.
- `core/client`: `MtprotoClient.kt` (913), `ProxySupport.kt` (338), `SntpClock.kt` (68), `FloodWaitController.kt` (58), `RpcErrorClassifier.kt` (89), `WriteGate.kt` (150) — penuh.
- `core/botpool`, `core/transfer`, `core/sync`, `core/stream`: `BotPoolScheduler.kt` (143), `TransferCore.kt` (125), `Blake3Tree.kt` (52), `SyncEngine.kt` (235), `RangeStreaming.kt` (489) — penuh.
- `core/engine`: `AccountEngineManager.kt` (211), `AuthErrorFormatter.kt` (189), `ChannelScanner.kt` (208), `EnginePolicies.kt` (35), `Tde1Crypto.kt` (395), `TelegramOperations.kt` (1.519), `DriveEngine.kt` (2.832) — penuh.
- `core/db`: `SecretSealer.kt` (38), `AccountsRegistry.kt` (303), serta bagian sesi/profil/proxy di `VaultDatabase.kt` (baris 175–395, 1740–1815, 2225–2265).

**Referensi `tdlib` (`61f2c63`):**
- Penuh: `td/mtproto/Handshake.cpp` (374), `DhHandshake.cpp` (233), `KDF.cpp` (107), `RSA.cpp` (158), `ProxySecret.cpp` (56), `TcpTransport.cpp` (221), `Transport.cpp` (469), `AuthData.cpp` (178), `td/telegram/net/PublicRsaKeySharedMain.cpp` (69).
- Hampir penuh: `td/mtproto/SessionConnection.cpp` (1–1.166 penuh termasuk chunk 801–1.000), `td/telegram/net/DcAuthManager.cpp` (43–251).

**Referensi `grammers` (`e6d80fc`):**
- Penuh: `grammers-crypto/src/{factorize.rs (137), rsa.rs (142), aes.rs (88), auth_key.rs (162)}`, `grammers-mtproto/src/transport/{obfuscated.rs (104), intermediate.rs (181)}`, `grammers-mtproto/src/authentication.rs` (796).
- Parsial/terfokus: `grammers-crypto/src/two_factor_auth.rs` (1–180), `grammers-mtproto/src/transport/abridged.rs` (1–130), `grammers-mtproto/src/mtp/encrypted.rs` (25–230, 337–480, 605–760, 879–1040, 1109–1260).

**Referensi `gotd/td` (`2e906c2b`):**
- Penuh: `mtproxy/obfuscated2/{keys.go (75), obfuscated2.go (59)}`, `proto/codec/{abridged.go (145), padded_intermediate.go (106)}`, `crypto/{rsa_pad.go (161), check_dh.go (102), check_gp.go (61), pq.go (123), keys.go (129)}`, `crypto/srp/{srp.go (63), hash.go, new_hash.go, pad.go}`, `exchange/client_flow.go` (310), `mtproto/{handle_ack.go (23), handle_bad_msg.go (100), handle_container.go (53), handle_future_salts.go (26), handle_gzip.go (27), handle_message.go (53), handle_result.go (81), handle_session_created.go (60), salt.go (90), ack.go (74), read.go (298), write.go (129)}`.
- Terfokus: `mtproto/ping.go` (1–180).

### Temuan & Perbaikan Putaran 5

| ID | Tingkat | Temuan & Bukti Pembanding | Lokasi Kode Kita | Status |
| :--- | :--- | :--- | :--- | :--- |
| R5-01 | HIGH | **`TL_NEW_SESSION_CREATED` tidak menghapus `futureSalts` basi:** `rotateSaltFromCache` pada `encryptMessage` berikutnya berisiko menimpa `created.serverSalt` dengan salt lama pra-sesi. Acuan: `grammers/grammers-mtproto/src/mtp/encrypted.rs:1031-1036` (`self.salts.clear()`). | `core/mtproto/src/main/kotlin/vaultline/mtproto/MtprotoSession.kt` (`TL_NEW_SESSION_CREATED`) | **FIXED & TESTED** |
| R5-02 | HIGH/MED | **`TL_BAD_SERVER_SALT` tanpa batas retry:** `resendInflight(saltMsg.badMsgId, out)` memanggil dengan `badMsgCode = null`, sehingga loop `bad_server_salt` berulang untuk request yang sama tidak pernah berhenti. Kini memakai `badMsgCode = saltMsg.errorCode` (dibatasi `MAX_BAD_MSG_RETRIES = 3`; rotasi normal 1×/jam tetap aman karena counter di-reset saat respons diterima). *(Catatan: `futureSalts.clear()` pada `TL_BAD_SERVER_SALT` sudah ada.)* | `core/mtproto/src/main/kotlin/vaultline/mtproto/MtprotoSession.kt` (`TL_BAD_SERVER_SALT`) | **FIXED & TESTED** |
| R5-03 | MEDIUM | **Risiko `TlException` tak tertangkap di `dispatchBody`:** decode payload `TL_GZIP_PACKED`, `TL_RPC_RESULT` (`rpc_error` & `gzip_packed`), `TL_BAD_SERVER_SALT`, `TL_BAD_MSG_NOTIFICATION`, dan `TL_NEW_SESSION_CREATED` belum dibungkus `try/catch`. Kini seluruhnya mengembalikan `Output.Fatal(ProtocolError(INVALID_RECORD, ...))`. | `core/mtproto/src/main/kotlin/vaultline/mtproto/MtprotoSession.kt` (`dispatchBody`) | **FIXED & TESTED** |
| R5-04 | HIGH | **`resendAllInflight` meninggalkan request sisa tanpa `RpcFailure`:** saat `consumeBadMsgRetry` mengembalikan `false` pada salah satu item, `return false` dini membiarkan request yang belum di-retry hilang dari `inflightByMsgId` tanpa event kegagalan untuk pemanggil sans-IO. Kini seluruh request dari indeks gagal hingga akhir menerima `Output.RpcFailure(..., -420, "MTPROTO_BAD_MSG_$badMsgCode")` dan counter retry dibersihkan. | `core/mtproto/src/main/kotlin/vaultline/mtproto/MtprotoSession.kt` (`resendAllInflight`) | **FIXED & TESTED** |
| R5-05 | LOW-MED | **`minSeenIncomingMsgId` tidak dihitung ulang saat eviction:** setelah `recentIncomingMsgIds.removeFirst()`, `computeMsgsStateBytes` dapat mengembalikan `2` (dalam window, hilang) alih-alih `1` (terlalu rendah/terlupakan) untuk ID yang sudah dievikt. Kini `minSeenIncomingMsgId` dihitung ulang bila elemen minimum dievikt. | `core/mtproto/src/main/kotlin/vaultline/mtproto/MtprotoSession.kt` (`recordIncomingMsgId`) | **FIXED & TESTED** |
| R5-06 | MEDIUM | **Verifikasi `server_DH_params_fail` belum memeriksa `nonce`/`server_nonce`/`new_nonce_hash`:** acuan `grammers/grammers-mtproto/src/authentication.rs:422-441` memvalidasi `nonce`, `server_nonce`, dan `SHA1(new_nonce)[4..20]`. Kini ketiganya diverifikasi dan detail mismatch dilaporkan di `Output.Fatal`. | `core/mtproto/src/main/kotlin/vaultline/mtproto/MtprotoSession.kt` (`onServerDhParams`) | **FIXED & TESTED** |
| R5-07 | LOW | **Zeroization artefak handshake:** `innerBytes` (`pq_inner_data_dc`), `keyHash`, `data`, `withHash`, `padded` (`client_DH_inner_data`), dan `saltBytes` kini di-zeroize setelah dipakai (`try/finally`). | `core/mtproto/src/main/kotlin/vaultline/mtproto/MtprotoSession.kt` (`onResPq`, `sendClientDhParams`, `onSetClientDhParamsAnswer`) | **FIXED** |
| R5-08 | MED-HIGH | **Race multi-waiter `initRpcFailure` di `awaitReady`:** bila dua coroutine menunggu `invoke()` lalu `initConnection` gagal RPC, coroutine pertama dulu membaca dan langsung mengosongkan `initRpcFailure = null`, sehingga waiter kedua tidak menerima error dan menggantung sampai timeout. Kini memakai generasi monotonik `initRpcFailureGen` tanpa mengosongkan error oleh waiter. | `core/client/src/main/kotlin/vaultline/client/MtprotoClient.kt` (`awaitReady`, `runActor`) | **FIXED & TESTED** |
| R5-09 | MEDIUM | **Tik `initConnection` timeout tetap diteruskan ke `proto.handle`:** setelah `transportClosed = true` di-set pada timeout `initConnection`, loop tidak melakukan `break` sehingga event tick tetap diproses dan berisiko flush write ke koneksi mati. Kini langsung `break`. | `core/client/src/main/kotlin/vaultline/client/MtprotoClient.kt` (`runActor`) | **FIXED** |
| R5-10 | MEDIUM | **Guard migrasi `sourceDc != targetDc`:** pada `FILE_MIGRATE`/`USER_MIGRATE`/`STATS_MIGRATE`, bila `authHomeDc == targetDc` (mis. `currentDc = 2`, `authHomeDc = 4`, error `FILE_MIGRATE_4`), kode sebelumnya tetap mencoba `auth.exportAuthorization(4)` dari DC4 ke DC4. Kini dijaga `sourceDc != targetDc`. | `core/client/src/main/kotlin/vaultline/client/MtprotoClient.kt` (`invokeWithMigrationDetailed`) | **FIXED & TESTED** |
| R5-12 | MEDIUM | **Validasi byte versi SOCKS5 & RFC 1929:** `authResp[0]` (`0x01`) dan `hdr[0]` (`0x05`) sebelumnya tidak diperiksa. Kini ditolak dengan `IOException` bila tidak cocok. | `core/client/src/main/kotlin/vaultline/client/ProxySupport.kt` (`performSocks5Handshake`) | **FIXED & TESTED** |
| R5-13 | MEDIUM | **Sanitasi kredensial HTTP CONNECT Basic Auth:** menolak `\r`/`\n` pada username & password serta `:` pada username (RFC 7617). | `core/client/src/main/kotlin/vaultline/client/ProxySupport.kt` (`performHttpConnect`) | **FIXED & TESTED** |
| R5-14 | MEDIUM | **Celah DNS rebinding di `LoopbackRangeServer`:** pengecekan `host.startsWith("localhost")` sebelumnya meloloskan `localhost.evil.com` dan `127.0.0.1.evil.com`. Diganti `isAllowedLoopbackHostHeader` ketat yang hanya menerima `127.0.0.1`, `localhost`, atau `[::1]` (opsional `:port` `1..65535` tanpa leading zero). | `core/stream/src/main/kotlin/vaultline/stream/RangeStreaming.kt` (`handleClient`, `isAllowedLoopbackHostHeader`) | **FIXED & TESTED** |

### Perbandingan Jujur & Divergensi Sengaja
- **`bad_msg_notification` kode `17` (`msg_id` too high):** `gotd/mtproto/handle_bad_msg.go:60-73` dan `tdlib` (`AuthData.cpp` / `SessionConnection.cpp`) mereset time offset lalu membuat sesi baru. Vaultline mereset time offset dan `lastOutgoingMsgId = 0L` tanpa merotasi `sessionId` agar tidak memutus request lain yang berjalan paralel (kontrak diuji di `MtprotoAuditRegressionTest`).
- **Keepalive `ping_delay_disconnect` & korelasi `pong`:** `gotd/mtproto/ping.go:108-124` mencocokkan `pong.PingID` pada map channel, sekaligus mereset timer tunggu saat ada data masuk (`onReceivedSome`). Vaultline mengirim ping dengan `contentRelated = false` sehingga korelasi `pong` menggunakan `serverFrameSeq > pingBaselineFrameSeq` (setara liveness `onReceivedSome` Telegram Desktop), bukan pencocokan eksplisit `pong.pingId`.
- **`QuickAck` (`1u << 31`):** `tdlib/td/mtproto/TcpTransport.cpp:20-48` mendukung QuickAck; Vaultline sengaja tidak menyetel flag QuickAck pada frame keluar.
- **Upload 0-byte:** `TelegramOperations.kt:652,683,702` tetap mengirim `ByteArray(0)` ke `upload.saveFilePart` (Telegram dapat menolak dengan `FILE_PART_EMPTY`).
- **`WriteGate.kt:140-142`:** berhenti meng-unwrap `TL_INIT_CONNECTION` bila flag `proxy` (bit 0) atau `params` (bit 1) aktif (fail-closed sebagai `WRITE`).
- **`DriveTl.kt:560`:** membatasi `dcId in 1..5` saat ekstraksi dokumen.
- **Flake tes non-MTProto tercatat jujur:** pada run pertama batch kedua, `core:downloader-bt` `loopbackTcpPeerDownloadVerifiesSha1Piece` sempat gagal `SocketException` satu kali; pada re-run `--rerun-tasks` langsung lolos.

### Hasil Verifikasi Putaran 5
- **Unit & Regression Tests (Seluruh 12 Modul):** **180 passed, 0 failed, 0 errors, 0 skipped** (**11 test baru Putaran 5**):
  - `app`: 20, `core:botpool`: 1, `core:client`: 29 (+4 `ClientRound5AuditTest`), `core:db`: 5, `core:downloader-bt`: 5, `core:downloader-http`: 2, `core:engine`: 14, `core:importer`: 8, `core:mtproto`: 57 (+6 `MtprotoRound5AuditTest`), `core:stream`: 9 (+1 `LoopbackHostHeaderTest`), `core:sync`: 3, `core:tl`: 27.
- **Live Non-Account Handshake Probe (Telegram Test DC2):**
  `TEST_DC2_LIVE_OK: authKeyLen=256 authKeyIdLen=8 testMode=true thisDc=2 dcOptions=9 layer=237`
- **Build & Static APK Check:**
  - `:app:assembleDebug` **OK** (`app/build/outputs/apk/debug/app-debug.apk`, 33M).
  - ABI native libs: hanya `lib/arm64-v8a/libandroidx.graphics.path.so` dan `lib/arm64-v8a/libsqliteJni.so` (keduanya `PT_LOAD p_align=0x4000` / 16 KB). Tanpa JNI MTProto/Rust/C++ asing.
  - `zipalign -c -P 16 -v 4`: **Verification successful**.
  - `apksigner verify --verbose`: **Verifies** (V2 `true`).
  - `:app:compileReleaseKotlin`: **OK** (hanya deprecation warning UI Compose yang sudah ada).
- **Keterbatasan verifikasi yang belum dijalankan di lingkungan cloud tanpa perangkat/akun:** login produksi nyata (SMS/QR/2FA SRP-6a), upload/download multi-GB & rollover channel, `FILE_REFERENCE_EXPIRED` nyata, `FLOOD_WAIT` nyata, koneksi MTProxy `dd` & SOCKS5/HTTP eksternal nyata, `AUTH_KEY_DUPLICATED` lintas perangkat, serta signing release dengan `my-upload-key.jks`.
