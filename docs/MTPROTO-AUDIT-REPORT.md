# Laporan Audit Forensik Level-1 MTProto 2.0 (`grammers` & `gotd/td`)

Audit clean-room dilakukan terhadap seluruh modul Level-1 MTProto 2.0 di workspace Kotlin Android (`core/tl`, `core/tl-codegen`, `core/mtproto`, `core/client`, `core/botpool`, `core/transfer`, `core/sync`, `core/stream`, serta alur auth/transfer terkait di `core/engine`), dibandingkan secara read-only terhadap benchmark sementara di `/tmp/audit-mtproto/`:
- `grammers` (`https://codeberg.org/Lonami/grammers.git`)
- `gotd/td` (`https://github.com/gotd/td.git`)
- Spesifikasi lokal `schemas/mtproto.tl`, `schemas/telegram.tl`, `schemas/telegram_rsa_keys.json` & `core.telegram.org`.

**Status kepatuhan aturan mutlak:** 100% Kotlin murni — tidak ada `grammers`, `gotd`, `tdlib`, `ferogram`, Rust, C++, atau JNI pihak ketiga yang disalin/dibundel ke proyek. Direktori sementara `/tmp/audit-mtproto/` dihapus setelah audit selesai.

---

## Ringkasan Temuan & Perbaikan

| ID | Tingkat | Ringkasan | Status |
| :--- | :--- | :--- | :--- |
| F-01 | CRITICAL | `MtprotoClient.kt:210` mengirim local counter `reqId` (bukan 64-bit wire `msg_id`) di `rpc_drop_answer` | **FIXED & TESTED** |
| F-02 | HIGH | `MtprotoSession.kt` `TL_MSG_CONTAINER` belum cek parity inner `msg_id`, anti-replay/dedup inner message, dan tidak pernah meng-ACK inner message ber-`seq_no` ganjil | **FIXED & TESTED** |
| F-03 | HIGH | `MtprotoSession.kt` `isClockSkewBadMsgForInflight` tidak membongkar `TL_MSG_CONTAINER` / `TL_GZIP_PACKED` sehingga `bad_msg_notification` 16/17 dalam container ditolak fatal | **FIXED & TESTED** |
| F-04 | HIGH | `MtprotoClient.kt` belum menangani `RpcAction.AuthKeyDuplicated` (hapus auth key duplikat & tutup koneksi) | **FIXED** |
| F-05 | HIGH | `TelegramOperations.kt` fallback bot→user di tengah part mencampur dua identitas pada satu `tgFileId` (serta race saat paralel batch) | **FIXED** |
| F-06 | HIGH | `TransportFraming.kt` belum membatasi ukuran unframed RX buffer (`MAX_RX_BUFFER_BYTES`) pada `ObfuscatedTransport` & `AbridgedCodec` | **FIXED & TESTED** |
| F-07 | MEDIUM | `ProxySupport.kt` memakai `firstLine.contains(" 200")` (mengabaikan `HTTP_CONNECT_OK_REGEX`) dan tidak memverifikasi terminator `\r\n\r\n` dalam 4096 byte | **FIXED & TESTED** |
| F-08 | MEDIUM | `MtprotoSession.kt` membocorkan service messages (`msgs_ack`, `future_salts`, `msg_detailed_info`, `msg_new_detailed_info`, `rpc_answer_*`, `destroy_session_*`) sebagai `Output.Update` | **FIXED & TESTED** |
| F-09 | MEDIUM | `MtprotoSession.kt` `bad_msg_notification` kode `34` & `35` (parity `seq_no` salah) di-retry berulang alih-alih fail-closed | **FIXED & TESTED** |
| F-10 | MEDIUM | `MtprotoSession.kt` `onResPq` belum menolak `pq > 2^63 - 1`, `sendClientDhParams` belum zeroize `dhBBytes` lama saat retry, dan `encryptMessage`/`decryptAndDispatch` belum zeroize `plain`/`pad` | **FIXED & TESTED** |
| F-11 | MEDIUM | `MtprotoSession.kt` `TL_NEW_SESSION_CREATED` tidak mengirim ulang request inflight dengan `msg_id < first_msg_id` | **FIXED & TESTED** |
| F-12 | MEDIUM | `MtprotoSession.kt` padding pesan keluar deterministik `12..27B` (belum menyertakan blok acak tambahan sesuai MTProto 2.0 `12..1024B`) | **FIXED & TESTED** |
| F-13 | MEDIUM | `MtprotoSession.kt` `recordIncomingMsgId` membandingkan `recentIncomingMsgIds.first()` padahal urutan kedatangan bisa tidak terurut | **FIXED & TESTED** |
| F-14 | MEDIUM | `TransportFraming.kt` belum memvalidasi panjang `mtProxySecret` (`<16` / `dd != 17`) & `ProxySupport.kt` belum menolak `ee` FakeTLS lebih awal; `isTransportErrorCode` dibatasi `-999..-100` dibanding `< 0` | **FIXED & TESTED** |
| F-15 | MEDIUM | `DriveEngine.kt` menjalankan `Srp6a.computeProof` (100.000 ronde PBKDF2-HMAC-SHA512) langsung pada thread pemanggil (tanpa `Dispatchers.Default`) | **FIXED** |
| F-16 | LOW | `ApiTl.kt:472` komentar `// nosound_video` keliru untuk bit `1 shl 4` (`force_file` di `schemas/telegram.tl:36`; `nosound_video` adalah bit 3) | **FIXED** (komentar diperbaiki, bit `force_file` dipertahankan agar unggahan lossless) |
| F-17 | MEDIUM | `TransportFraming.kt` `readPaddedIntermediate` belum mendeteksi error transport negatif dengan padding acak `0..15B` (`len in 4..19`) | **FIXED & TESTED** |
| F-18 | HIGH | `MtprotoSession.kt` `TL_MSG_CONTAINER` belum menegakkan aturan `entry.msgId < container.msgId` | **FIXED & TESTED** |
| F-19 | MEDIUM | `MtprotoSession.kt` `TL_NEW_SESSION_CREATED` tidak selalu di-ACK eksplisit bila `seq_no` genap | **FIXED & TESTED** |
| F-20 | MEDIUM | `MtprotoSession.kt` belum menangani `TL_MSG_RESEND_REQ` (`0x7d861a08`) — berpotensi bocor ke `Output.Update` | **FIXED & TESTED** |
| G-01 | GAP→FIXED | `updates.getChannelDifference#03173d78` (+ `Empty`/`Diff`/`TooLong` decoder, `WriteGate` READ, dan `TelegramDriveOps.fetchChannelDifference`) | **FIXED & TESTED** |
| G-02 | GAP→FIXED | `help.getAppConfig#61e3f854` (+ `TlJsonValue` depth-capped, cache hash, `refreshAppConfig`, limit part dinamis `upload_max_fileparts_default/premium` di `uploadJob`) | **FIXED & TESTED** |
| G-03 | GAP→FIXED | Persistensi `upload_intents.random_id` (`prepared` → `sent` → `committed`/`orphaned` + reuse saat retry & cleanup saat selesai) di `VaultDatabase` & `TelegramOperations` | **FIXED & TESTED** |
| G-04 | GAP→FIXED | `ProxyProbe` di `ProxySupport.kt` kini menjalankan handshake nyata SOCKS5, HTTP CONNECT, dan MTProxy (`Obfuscated2` + `req_pq_multi` → `resPQ`) + validasi secret ketat | **FIXED & TESTED** |

---

## Matriks Audit 8 Pilar

### Pilar 1 — Transport, Framing, Obfuscated2 & Jaringan

| Item Protokol | Referensi (`grammers`/`gotd`/spec) | Lokasi Kode Kita (`file:line`) | Status | Risiko | Perbaikan & Test Bukti |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Abridged framing (`0xEF`, `<127` vs `0x7F`+3B LE) | `grammers/grammers-mtproto/src/transport/abridged.rs:51-108`, `gotd/proto/codec/abridged.go:81-145` | `core/mtproto/src/main/kotlin/vaultline/mtproto/TransportFraming.kt:103-189,264-322` | PASS | — | Teruji fragmentasi 1-byte (`MtprotoAuditRegressionTest`) |
| Negative 4-byte transport errors (`-404`, `-429`, `-444`, `-403`) | `grammers/.../abridged.rs:92-99`, `gotd/proto/codec/errors.go:67-76` | `TransportFraming.kt:184-189,200-205,225` | BUG → FIXED | MEDIUM | `isTransportErrorCode` disamakan ke `code < 0`; `readPaddedIntermediate` juga mengenali error dengan padding `0..15B` (`len in 4..19`); teruji `MtprotoProtocolVectorsTest` & `MtprotoAuditExtrasTest` |
| Padded Intermediate (`0xDDDDDDDD`) & trailer stripping | `gotd/proto/codec/padded_intermediate.go:15-106` | `TransportFraming.kt:58-62,89-102,193-223` | PASS | — | Teruji `padLen 0..15` (`MtprotoProtocolVectorsTest`, `MtprotoAuditExtrasTest`) & vektor Obfuscated2 (`MtprotoHardeningAuditTest`) |
| Obfuscated2 64B header, prefix terlarang, `dc_id` LE (+10000 Test DC) | `grammers/.../obfuscated.rs:60-85`, `gotd/mtproto/wire_tracer.go:68`, `gotd/mtproxy/obfuscated2/keys.go:54-75` | `TransportFraming.kt:52-86,227-242`, `core/client/src/main/kotlin/vaultline/client/MtprotoClient.kt:273` | PASS | — | Teruji vektor deterministik `MtprotoHardeningAuditTest` & live Test DC2 |
| `mtProxySecret` validasi panjang & penolakan FakeTLS `ee` | `gotd/mtproxy/obfuscated2/keys.go:30-38` | `TransportFraming.kt:40-52`, `ProxySupport.kt:66-72` | BUG → FIXED | MEDIUM | Menolak `<16`, `dd != 17`, dan `ee` lebih awal; teruji `MtprotoAuditExtrasTest` |
| Zeroize kunci `txKey`/`rxKey`/`iv` & batas `MAX_RX_BUFFER_BYTES` | Defense-in-depth DoS & memory hygiene | `TransportFraming.kt:81-82,131-134,252,277-280` | BUG → FIXED | HIGH | Cap `MAX_PACKET_BYTES + 1024`; teruji `MtprotoHardeningAuditTest` |
| 2 instance `Cipher("AES/CTR/NoPadding")` terpisah & hanya `.update()` | `grammers/.../obfuscated.rs:70-85`, `gotd/mtproxy/obfuscated2/keys.go:41-50` | `TransportFraming.kt:34-35,79-85,127,135` | PASS | — | `txCipher` hanya di actor, `rxCipher` hanya di `readLoop` |
| Tabel IP DC1–DC5 produksi & DC1–DC3 Test DC | `schemas/telegram_rsa_keys.json` | `ProxySupport.kt:27-41` | PASS | — | Cocok 100% dengan `schemas/telegram_rsa_keys.json` |
| HTTP CONNECT header terminator & `HTTP_CONNECT_OK_REGEX` | RFC 9110 §9.3.6 | `ProxySupport.kt:55,154-168` | BUG → FIXED | MEDIUM | Pakai `terminated` + regex strict; teruji `ClientAuditRegressionTest` |
| SOCKS5 (auth/no-auth) & CRLF injection guard | RFC 1928 / RFC 1929 | `ProxySupport.kt:94-142` | PASS | — | Teruji CRLF `ClientAuditRegressionTest` |
| `ProxyProbe` handshake SOCKS5/HTTP/MTProxy nyata | RFC 1928, RFC 9110, `core.telegram.org/mtproto/mtproto-transports` | `ProxySupport.kt:176-302`, `DriveEngine.kt:1958-1980`, `VaultDatabase.kt:2239-2262` | GAP → FIXED | MEDIUM | Reuse `performSocks5Handshake`/`performHttpConnect`, validasi ketat secret MTProxy (`ee`/`<16`/`dd != 17`), kirim `Obfuscated2` + `req_pq_multi` & verifikasi `resPQ`; teruji `ClientAuditRegressionTest` |

### Pilar 2 — Handshake `auth_key` 2048-bit

| Item Protokol | Referensi (`grammers`/`gotd`/spec) | Lokasi Kode Kita (`file:line`) | Status | Risiko | Perbaikan & Test Bukti |
| :--- | :--- | :--- | :--- | :--- | :--- |
| RSA public key resmi (prod + test) & fingerprint SHA-1 | `schemas/telegram_rsa_keys.json`, `gotd/mtproto/_data/public_keys.pem` | `core/mtproto/src/main/kotlin/vaultline/mtproto/RsaKeys.kt:22-33,95-123` | PASS | — | Teruji `0xd09d1d85de64fd85` (`MtprotoProtocolVectorsTest`) & live Test DC2 |
| `pq <= 2^63 - 1` bounds check | `gotd/exchange/client_flow.go:62-67` | `core/mtproto/src/main/kotlin/vaultline/mtproto/MtprotoSession.kt:287-290,866` | BUG → FIXED | MEDIUM | Tolak `pq > Long.MAX_VALUE`; teruji `MtprotoAuditExtrasTest` |
| Faktorisasi `pq` Brent-Pollard Rho tanpa `Math.multiplyHigh` | `grammers/grammers-crypto/src/factorize.rs:44-60` | `core/mtproto/src/main/kotlin/vaultline/mtproto/PrimeAndFactor.kt:28-91` | PASS | — | Pakai `BigInteger`, aman `minSdk 26`; teruji 25 semiprime + vektor resmi |
| `RSA_PAD` MTProto 2.0 (144B, 192B rev, tempKey, IGE iv=0, `m < n`) | `grammers/grammers-crypto/src/rsa.rs:51`, `gotd/crypto/rsa_pad.go:34-118` | `RsaKeys.kt:35-55` | PASS | — | Terbukti diterima live Telegram Test DC2 |
| Safe-prime DH 2048-bit (Miller-Rabin 40 ronde `SecureRandom`, residu `g∈{2..7}`, `g_a/g_b` bounds) | `gotd/crypto/check_dh.go:26-60` | `PrimeAndFactor.kt:93-152` | PASS | — | Teruji `MtprotoCryptoTest` & live Test DC2 |
| `server_DH_params_ok` constant-time SHA-1 & nonce check | `core.telegram.org/mtproto/auth_key` | `MtprotoSession.kt:305-345` | PASS | — | `MessageDigest.isEqual` via `constantTimeEquals` |
| Zeroize `dhBBytes` lama saat `dh_gen_retry` | Defense-in-depth | `MtprotoSession.kt:355` | BUG → FIXED | LOW | Zeroize sebelum regenerasi |
| `dh_gen_ok/retry/fail` (`0x01/0x02/0x03`, maks 5× retry, `aux_hash`, `auth_key_id`, `initialSalt`) | `core.telegram.org/mtproto/auth_key` | `MtprotoSession.kt:384-445` | PASS | — | Terbukti `TEST_DC2_LIVE_OK` |

### Pilar 3 — Enkripsi, Framing Pesan, ACK, Replay & Error Handling

| Item Protokol | Referensi (`grammers`/`gotd`/spec) | Lokasi Kode Kita (`file:line`) | Status | Risiko | Perbaikan & Test Bukti |
| :--- | :--- | :--- | :--- | :--- | :--- |
| AES-256-IGE, KDF2, `msg_key` 128-bit & constant-time check | `core.telegram.org/mtproto/description` | `core/mtproto/src/main/kotlin/vaultline/mtproto/MtprotoCrypto.kt:56-137`, `MtprotoSession.kt:460-520` | PASS | — | Teruji round-trip, bit-flip, & live Test DC2 |
| Random padding pesan keluar (`12..1024B`, kelipatan 16) | MTProto 2.0 spec | `MtprotoSession.kt:471-485` | BUG → FIXED | MEDIUM | Tambah `0..MAX_RANDOM_PAD_BLOCKS` blok acak; teruji `MtprotoHardeningAuditTest` |
| Zeroize `plain` dan `pad` setelah enkripsi/dekripsi | Defense-in-depth | `MtprotoSession.kt:483,533` | BUG → FIXED | LOW | Di-zeroize setelah `aes256IgeEncrypt` / `readRaw` |
| `TL_MSG_CONTAINER` anti-replay, parity inner `msg_id`, `entry.msgId < container.msgId`, & ACK inner `seq_no` ganjil | `gotd/mtproto/handle_container.go:37-53`, `core.telegram.org/mtproto/service_messages_about_messages` | `MtprotoSession.kt:588-615` | BUG → FIXED | HIGH | Deduplikasi + parity check + strict ordering `entry.msgId < msgId` + ACK selalu dikirim; teruji `MtprotoHardeningAuditTest` & `MtprotoAuditExtrasTest` |
| `isClockSkewBadMsgForInflight` bongkar `TL_MSG_CONTAINER` & `TL_GZIP_PACKED` | `gotd/mtproto/handle_bad_msg.go:60-74` | `MtprotoSession.kt:545-566` | BUG → FIXED | HIGH | Rekursif terbatas `MAX_GZIP_DEPTH`; teruji `MtprotoHardeningAuditTest` |
| `rpc_drop_answer` kirim 64-bit wire `msg_id` (bukan local `reqId`) | `schemas/mtproto.tl:121` | `MtprotoSession.kt:82,155,166-175`, `MtprotoClient.kt:208-212` | BUG → FIXED | CRITICAL | Routed via `Input.DropRequest(reqId)`; teruji `MtprotoHardeningAuditTest` |
| Service messages & `msg_resend_req` tidak bocor ke `Output.Update` | `gotd/mtproto/handle_message.go:23-42`, `schemas/mtproto.tl:58-86` | `core/tl/src/main/kotlin/vaultline/tl/MtprotoTl.kt:45-54`, `MtprotoSession.kt:660-688` | BUG → FIXED | MEDIUM | 9 ctor layanan ditangani internal + `TL_MSG_RESEND_REQ` resend request inflight; teruji `MtprotoAuditExtrasTest` |
| `bad_msg_notification` kode `16,17,18,19,20,32,33,34,35,48,64` | `gotd/mtproto/handle_bad_msg.go:26-75` | `MtprotoSession.kt:678-724` | BUG → FIXED | MEDIUM | Kode `34,35` kini fail-closed tanpa retry loop; teruji `MtprotoHardeningAuditTest` |
| `new_session_created` resend request inflight `< first_msg_id` & wajib ACK | `gotd/mtproto/handle_session_created.go:44-46`, `core.telegram.org/mtproto/service_messages_about_messages` | `MtprotoSession.kt:645-660` | BUG → FIXED | MEDIUM | Resend request lama + selalu enqueue ACK meski `seq_no` genap; teruji `MtprotoAuditExtrasTest` |
| Window replay `recentIncomingMsgIds` minimum aktual | Defense-in-depth out-of-order | `MtprotoSession.kt:805-808` | BUG → FIXED | MEDIUM | Pakai `minOrNull()` saat penuh; teruji `MtprotoAuditExtrasTest` |
| Batas dekompresi `gzip_packed` (32 MiB) & nested depth (2) | DoS mitigation | `MtprotoTl.kt:55-71`, `MtprotoSession.kt:574-586,863` | PASS | — | Teruji `MtprotoAuditRegressionTest` & `MtprotoProtocolVectorsTest` |

### Pilar 4 — TL Layer 237 (`core/tl` & `core/tl-codegen`)

| Item Protokol | Referensi | Lokasi Kode Kita (`file:line`) | Status | Risiko | Perbaikan & Test Bukti |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Padding string/bytes TL (`253` vs `254` & 4B align) | `core.telegram.org/mtproto/serialize` | `core/tl/src/main/kotlin/vaultline/tl/TlRuntime.kt` | PASS | — | Teruji `TlRoundTripTest` |
| `auth.authorization#2ea2c0d4` flag bits (`setup_password_required` & `otherwise_relogin_days` di bit 1) | `schemas/telegram.tl:246` | `core/tl/src/main/kotlin/vaultline/tl/AuthTl.kt:122-134` | PASS | — | Sesuai Layer 237; teruji `AuthTlTest` |
| `inputMediaUploadedDocument#37c9330` bit 4 (`force_file` vs `nosound_video`) | `schemas/telegram.tl:36` | `core/tl/src/main/kotlin/vaultline/tl/ApiTl.kt:458` | BUG → FIXED | LOW | Komentar diperbaiki ke `force_file` (bit 4 tepat untuk unggahan byte eksak) |
| `auth.sendCode` `CodeSettings` flags = 0 (tanpa Play/Firebase) | `schemas/telegram.tl` | `ApiTl.kt:264-271` | PASS | — | — |
| `DriveTl` partial scanner (skip `messageReplyHeader` bit 7/8/14) | `schemas/telegram.tl:1448` | `core/tl/src/main/kotlin/vaultline/tl/DriveTl.kt:645-671` | GAP | LOW | Skip aman (return `false` untuk media/quote kompleks); teruji `DriveTlTest` |

### Pilar 5 — Auth, QR, SRP-6a, Multi-DC, Session Isolation

| Item Protokol | Referensi | Lokasi Kode Kita (`file:line`) | Status | Risiko | Perbaikan & Test Bukti |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `InvokeWithLayer(237, InitConnection(help.getConfig))` | `core.telegram.org/api/invoking` | `MtprotoClient.kt:521-539` | PASS | — | Terbukti live Test DC2 (`layer=237`) |
| `auth.exportAuthorization` / `importAuthorization` migrasi DC | `core.telegram.org/api/datacenter` | `MtprotoClient.kt:760-780` | PASS | — | Teruji `MtprotoDcConnectionTest` |
| `AUTH_KEY_DUPLICATED` cleanup & disconnect | `gotd` / spec | `MtprotoClient.kt:220-231` | BUG → FIXED | HIGH | Hapus auth key duplikat dari `sessionStore` & tutup socket |
| SRP-6a `PBKDF2-HMAC-SHA512` 100k iterasi + off-main-thread | `gotd/crypto/srp/srp.go:1-63` | `core/mtproto/src/main/kotlin/vaultline/mtproto/Srp6a.kt:34-84`, `core/engine/src/main/kotlin/vaultline/engine/DriveEngine.kt:1046` | BUG → FIXED | MEDIUM | Dibungkus `withContext(Dispatchers.Default)` |
| QR `tg://login?token=` Base64URL tanpa padding | `core.telegram.org/api/qr-login` | `AuthTl.kt:15-21` | PASS | — | Teruji `AuthTlTest` |

### Pilar 6 — Media Upload/Download, `FILE_REFERENCE_EXPIRED`, `FLOOD_WAIT`, Update Sync

| Item Protokol | Referensi | Lokasi Kode Kita (`file:line`) | Status | Risiko | Perbaikan & Test Bukti |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Upload part identity consistency (1 `file_id` = 1 identitas) | `core.telegram.org/api/files` | `core/engine/src/main/kotlin/vaultline/engine/TelegramOperations.kt:638-655,702-708`, `core/db/src/main/kotlin/vaultline/db/VaultDatabase.kt:2640-2646` | BUG → FIXED | HIGH | Fallback in-place hanya saat `batch.size == 1 && idx == 0 && completedCount() == 0`; gagal tengah part/sendMedia hapus bitmask part agar resume mulai bersih |
| `upload.getFile` alignment (`4096`/`1024`, `blockStart == blockEnd`) | `core.telegram.org/api/files` | `core/stream/src/main/kotlin/vaultline/stream/RangeStreaming.kt:33-55` | PASS | — | Teruji `UploadGetFileAlignmentPropertyTest` |
| `FILE_REFERENCE_EXPIRED` refresh 1× & `CdnRedirect` fail-clean | `core.telegram.org/api/file-reference` | `TelegramOperations.kt:921-967` | PASS | — | `cdn_supported = false` ditangani jujur |
| `help.getAppConfig()` limit part dinamis | `schemas/telegram.tl:1711-1712,3011`, `core.telegram.org/api/config` | `ApiTl.kt:72-80,628-699`, `TelegramOperations.kt:116-148,179-183,618-620` | GAP → FIXED | MEDIUM | Decode `JSONValue` depth-capped (16), cache hash, pakai `upload_max_fileparts_default`/`premium` sesuai `isPremium`; teruji `AppConfigAndChannelDiffTlTest` |
| Persistensi `upload_intents.random_id` sebelum `messages.sendMedia` | `core/db/.../Migrations.kt:323` | `VaultDatabase.kt:2661-2770`, `TelegramOperations.kt:744-792,838` | GAP → FIXED | MEDIUM | Persist `prepared` → `sent` → `committed`/`orphaned`, reuse saat retry, cleanup saat selesai; teruji `UploadIntentsTest` |
| `updates.getChannelDifference` | `schemas/telegram.tl:782-784,2983`, `core.telegram.org/api/updates` | `ApiTl.kt:81-85,604-615,701-763`, `WriteGate.kt:76`, `TelegramOperations.kt:150-177` | GAP → FIXED | MEDIUM | Klasifikasi `READ` di `WriteGate`, decode `Empty`/`Diff`/`TooLong`; teruji `AppConfigAndChannelDiffTlTest` & `ClientAuditRegressionTest` |

### Pilar 7 — Concurrency, Coroutine, Secret Redaction & Read-Only Gate

| Item Protokol | Referensi | Lokasi Kode Kita (`file:line`) | Status | Risiko | Perbaikan & Test Bukti |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `WriteGate` fail-closed (unwrap `InvokeWithLayer`/`InitConnection`) | `docs/SPEC.md` | `core/client/src/main/kotlin/vaultline/client/WriteGate.kt:60-146` | PASS | — | Teruji `ClientAuditRegressionTest` & `WriteGateAndErrorsTest` |
| `CancellationException` tidak ditelan | Kotlin Coroutines contract | `MtprotoClient.kt:208-212`, `DriveEngine.kt:1066` | PASS | — | Rethrow `CancellationException` + kirim `Input.DropRequest` |
| Redaksi rahasia (`toString()` & `Redactor`) | `docs/security.md` | `MtprotoSession.kt:48`, `MtprotoCrypto.kt:113`, `Srp6a.kt:20`, `ProxySupport.kt:51`, `core/model/.../Redactor.kt` | PASS | — | Semua mencetak `[REDACTED]` |

### Pilar 8 — Uji Diferensial & Live Test DC

- **Unit & Regression Tests (Putaran 2):** Seluruh modul diuji (`:app`, `:core:botpool`, `:core:client`, `:core:db`, `:core:downloader-bt`, `:core:downloader-http`, `:core:engine`, `:core:importer`, `:core:mtproto`, `:core:stream`, `:core:sync`, `:core:tl`) — **141 passed, 0 failed, 0 errors, 0 skipped**.
- **Live Non-Account Handshake Probe (Telegram Test DC2 `149.154.167.40:443`):**
  - `TEST_DC2_LIVE_OK: authKeyLen=256 authKeyIdLen=8 testMode=true thisDc=2 dcOptions=9 layer=237` (5,015 detik).
  - Membuktikan interop wire nyata untuk Obfuscated2 Abridged + `req_pq_multi` + Brent-Pollard Rho + `RSA_PAD` + DH 2048-bit + AES-256-IGE/KDF2 + `InvokeWithLayer(237, InitConnection(help.getConfig))`.
- **Build, Lint & Pemeriksaan Statis APK:**
  - `:app:compileReleaseKotlin`, `:app:minifyReleaseWithR8`, `:app:lintVitalRelease`, dan `:app:compileReleaseArtProfile`: **PASS**.
  - `:app:packageRelease`: gagal hanya karena file keystore eksternal `/app/applet/my-upload-key.jks` tidak tersedia di container (konfigurasi `signingConfigs` tidak diubah).
  - `:app:assembleDebug` (`app/build/outputs/apk/debug/app-debug.apk`, 34 MB): **BUILD SUCCESSFUL**.
    - Native libs hanya `arm64-v8a` (`libandroidx.graphics.path.so`, `libsqliteJni.so`), tanpa library asing Rust/C++/TDLib/grammers/gotd.
    - ELF `PT_LOAD` alignment kedua `.so`: **`0x4000` (16 KB aligned = OK)**.
    - `zipalign -c -P 16 -v 4`: **Verification successful**.
    - `apksigner verify --print-certs`: **V2 Signer verified**.
- **Hal yang masih memerlukan verifikasi live akun / perangkat fisik:** penandatanganan release dengan `my-upload-key.jks` resmi, login SMS/QR/2FA SRP-6a ke server produksi, upload/download file besar multi-GB & rollover channel, `FILE_REFERENCE_EXPIRED` nyata, `FLOOD_WAIT` nyata, MTProxy `dd` & SOCKS5/HTTP proxy eksternal, serta `AUTH_KEY_DUPLICATED` dari dua perangkat berbeda.
