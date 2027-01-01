# STAGE-02-INDEPENDENT-AUDIT — Audit Total Independen Stage 2 (Chat)

> Dokumen ini adalah hasil **Independent Stage-2 Total Audit & Full Remediation**
> (12 gate), ditulis dari pembacaan kode produksi baris-per-baris + verifikasi
> schema ter-bundle `schemas/telegram.tl` (layer 237) + riset repo referensi.
> Verdict jujur per gate: PASS hanya bila bukti `file:line` mendukungnya.
> Stages 3–5 tetap `NOT_STARTED`.

## Context-Recovery Quick-Start (5 baris)

1. Baca file ini untuk verdict + daftar defect (P0–P3), lalu `STAGE-02-EVALUATION.md` untuk status R-item terakhir.
2. State live: branch `arena/685c4497-telmod-anjir`, vc21/v1.0.20, tag `v1.0.20` sudah rilis (APK 11317413 B).
3. Defect aktif yang harus difix di audit ini: A1 (update pts-type ter-drop), A2 (forum topic pakai getHistory), A3 (merge VM tabrakan topic), B1–B5, C1–C5.
4. Bukti perbaikan wajib: test regresi permanen per defect (TL bytes asli + SQLite asli), CI hijau, lalu rilis vc22/v1.0.21.
5. Larangan tetap: tanpa fitur Stage 3–5, tanpa Ghost Mode/read-receipt tampering, tanpa copy kode GPL (mono-rs/monogram/TelegramAndroid), referensi lokal dihapus sebelum selesai.

---

## 1. Metodologi & sumber bukti

| Sumber | Cara pakai | Catatan kejujuran |
|---|---|---|
| Kode produksi repo (semua modul chat) | Dibaca penuh: `core/chat/**`, `core/tl/.../ChatTl.kt`, `core/tl/.../ApiTl.kt`, `core/client/**`, `core/engine/.../DriveEngine.kt`, `core/mtproto/.../MtprotoSession.kt`, `app/**` jalur chat, `schemas/telegram.tl`, workflow CI | File:line di bawah dari pembacaan langsung sesi audit ini |
| `https://core.telegram.org/api/updates` dan `/api/errors` | `fetch_page` | **HTTP 403** pada kedua URL — tidak bisa dikutip langsung; digantikan schema ter-bundle + kode mono-rs (lihat bawah). Blocker ini dicatat apa adanya. |
| `schemas/telegram.tl` (ter-bundle, layer 237) | Otoritas ctor ID/flags/urutan field untuk semua verdict TL | Inilah yang di-ship aplikasi; encoder memakai layer ini (`TlRuntime.kt:15` `TL_LAYER = 237`) |
| mono-rs (GPL-3.0) `mono-proto-updates/src/rpc.rs`, `recovery.rs` | Konsep: daftar update yang pts-checked secara resmi | Konsep faktual level-schema saja; **nol baris kode disalin** (clean-room, lisensi Apache-2.0 repo) |
| TeleDrive (Apache-2.0), monogram, TelegramAndroid (GPL) | Pembanding konsep dialog/history/difference | Tidak ada kode/screenshot yang masuk repo; direktori referensi `/tmp/vaultline-s2-audit-refs/` dihapus pada cleanup Phase 6 |

Bukti UX lapangan: 5 screenshot Vaultline + 4 screenshot TeleDrive dari sesi hotfix
sebelumnya (tersimpan di `/tmp/arena-coding-uploads/`, tidak pernah di-commit).

## 2. Verdict 12 Gate

### Gate 1 — Updates, PTS, Gaps, Recovery → **FAIL (A1)** → difix Phase 3

Yang sudah benar (bukti):
- Matematika pts+ptsCount, duplikat/stale di-drop, gap di-buffer lalu di-drain berurutan: `ChatSyncEngine.kt:695-770` (`handleFrameLocked`), `drainBufferedUserLocked`/`drainBufferedChannelsLocked`.
- Invariant "state maju hanya dalam transaksi yang menerapkan slice" dijaga + dibuktikan test `sliceFollowsTrailingStateNotBlindIncrement`.
- `updatesTooLong` → resync state server (`resyncFromStateLocked`, `ChatSyncEngine.kt:497-505`); channel tooLong terjadwal (`scheduleChannelSyncLocked`, L768).
- Frame pra-handshake/pra-login aman: `handleFrameLocked` keluar cepat bila `currentAccountLocked() == null` (L696) atau bridge offline (L697-700).
- `gzip_packed` di-unwrap dengan batas kedalaman + fatal pada payload jahat: `MtprotoSession.kt:692-718` (bukan bypass).

Defect A1 (P1): `decodeUpdate` (`ChatTl.kt:1158-1212`) hanya mengenal 6 famili
(new/edit/delete/read-inbox user+channel/channelTooLong). Update resmi lain
**ter-drop diam-diam di decoder** (`else -> skipValue + null`), padahal sebagian
membawa pts sehingga pts server lompat → gap palsu berulang → `getDifference`/
`getChannelDifference` terus-menerus; sisanya (read-outbox, pinned) tidak pernah
ter-apply live. Daftar schema yang hilang (semua diverifikasi ke
`schemas/telegram.tl`): `updateReadHistoryOutbox#2f2f21bf` (L350),
`updateWebPage#7f891213` (L351), `updateReadChannelInbox#922e6e10` (L356, pts
tanpa pts_count), `updateReadChannelOutbox#b75f99a9` (L370, tanpa pts),
`updateChannelWebPage#2f2ba99f` (L376), `updatePinnedMessages#ed85eab5` (L411),
`updatePinnedChannelMessages#5bb98608` (L412), `updateDialogPinned#6e6fe51c`
(L377, seq-based), `updateChannelMessageViews#f226ac08` (L358, tanpa pts),
`updateChannelReadMessagesContents#25f324f7` (L387, tanpa pts).
Pembanding mono-rs `rpc.rs` pts-checked list menegaskan famili yang sama
(updateReadHistoryOutbox, updateWebPage, pinned, channel variants) memang
anggota keluarga pts resmi. `updateMessageViews` user **tidak ada** di schema
layer ini (hanya channel, tanpa pts) — jadi tidak dibuat-buat.

### Gate 2 — TL Serialization (layer 237) → **PASS dengan fix B3**

- `user#…flags.14 bot, .17 verified, .24 scam, .26 fake` + urutan field
  (`bot_info_version:flags.14?int` dst) cocok persis: schema L91 vs
  `ChatTl.kt` `decodeUser` (~L367-402). Test `decodeUserBotVerifiedFlagsMatchSchemaLayer237` hijau.
- `chat#41cbf256` (schema L104) dan `channel#7ad15240` (L106) field-order cocok dengan `decodeChatOrChannel`.
- `updatesCombined#725b04c3`: `updates users chats date seq_start seq` (schema L523) vs decoder `ChatTl.kt:1224-1231` — urutan benar, tapi **B3 (P2)**: `seq` dibuang (`runCatching { r.readInt() } // seq_start`, lalu berhenti) sehingga `ChatUpdatesEnvelope.seq` selalu 0 dan gap seq-tacked updates tidak terdeteksi. Fix: tangkap seq terakhir ke envelope.
- `messages.forwardMessages#13704a7c` `drop_author:flags.11` (schema L2717) vs encoder `ApiTl.kt:846` `(1 shl 11)` ✔; urutan `from_peer id random_id to_peer` ✔.
- Ctor tak dikenal di-skip aman per item (`TlStructuralSkipper`), dibuktikan `decodeDifferenceSkipsUnhandledUpdateKindWithoutLosingNewMessage`.

### Gate 3 — SQLite STRICT + FTS5 → **PASS dengan fix B4**

- 9 tabel STRICT, `account_id` selalu kolom pertama PK: `ChatStore.kt:26-190`.
- FTS5 trigram; query <3 char sudah fallback ke LIKE ber-escape jujur (`ChatStore.kt:1087-1111`), dibuktikan `ftsFindsSubstringFromNameAndShortQuery` di SQLite asli (bukan mock).
- **B4 (P2)**: query multi-token ≥3 char yang mengandung token 1–2 char tetap masuk jalur MATCH (`ChatStore.kt:~1113`); trigram tidak bisa menjawab token <3 char → error/kosong diam-diam. Fix: buang token <3 char dari ekspresi MATCH; bila habis semua → jalur LIKE.
- `wipeAccount` (`ChatStore.kt:1249`) menghapus baris FTS dulu lalu semua tabel akun; isolasi antar akun dibuktikan `accountsAreIsolatedAndWipeOnlyRemovesOne`. Transaksi rollback dibuktikan `transactionRollsBackOnFailure`.

### Gate 4 — Telegram Chat API Usage → **FAIL (A2)** → difix Phase 3

- `updates.getDifference` limit wajar (ptsLimit 1000, total 10000): `ChatSyncEngine.kt:452-458`; slice mengikuti state trailing (L470-486).
- `updates.getChannelDifference` limit=100 (rentang resmi 10–100 untuk user): L614-620; loop sampai final/max rounds (L611-652). **C4 (P3)**: dikirim `pts = maxOf(currentPts, 1)` — untuk channel belum dikenal resmi sebaiknya `pts = 0` (+`force`); fix kecil tanpa perubahan perilaku lain.
- `channelDifferenceTooLong`: payload (dialog+messages) diterapkan dulu (L622-633) — sesuai resmi; fallback `getHistory` hanya saat pts tidak maju sama sekali (L644) dan pts tetap diselaraskan dari `page.pts` (L671-673). Catatan resmi "getHistory tidak mengisi gap channel_pts" dihormati: pts tidak pernah dimajukan oleh history halaman biasa.
- **A2 (P1)**: `loadHistory(topicId>0)` tetap memanggil `messages.getHistory#4423e6c5` (schema L2708 — ctor ini **tidak punya** `top_msg_id`), lalu memfilter lokal per topik (`localHistoryLocked` L675-693). Dampak: backfill online topik forum mengambil pesan general-topic; topik hanya terisi dari cache difference/live. Fix resmi: `messages.getReplies#22ddd30c` (schema L2827) untuk `topicId > 0`.

### Gate 5 — Scoped Write Gate → **PASS sistem, fix UX B1 (P2)**

Rantai enforcement terverifikasi utuh:
1. `ChatSaveService.forwardLocked` menolak dengan `DriveLocked` sebelum RPC bila gerbang tulis tertutup (`ChatSaveService.kt:262`).
2. Transport menolak sebagai backstop: `MtprotoClient.kt:211` `ScopedWriteGate.isAllowed(...)` → `EngineError.ReadOnly()`; `forwardMessages` terklasifikasi scope-CHAT (`WriteGate.kt:131,143-149`) sehingga wajib ChatWriteGate terbuka **dan** bridge wajib DriveWriteGate terbuka — keduanya, bukan salah satu. ChatWriteGate terbuka sendiri tetap gagal-tutup untuk penulisan Drive (`ScopedWriteGate.kt:68-74`) sesuai S2-R03.
3. Mode 1 (indeks lokal) tetap jalan saat terkunci, tanpa fallback diam-diam dari forward yang ditolak — dibuktikan `localIndexWorksWhileDriveLockedAndIsIdempotent`, `forwardDeniedWhileDriveLockedWithoutLocalFallback`, `forwardWithoutStorageChannelIsDeniedHonestly`.

**B1 (P2)**: `EngineChatBridge.isDriveWriteUnlocked()` (`VaultlineViewModel.kt:2226`) hanya mengecek `!readOnlyMode`. Penolakan karena ChatWriteGate terkunci baru muncul di transport sebagai error generik, bukan `DriveLocked` yang jujur di UI. Fix: bridge mengecek **kedua** gerbang (`!readOnlyMode && !chatWriteLocked`) agar pesan penolakan selalu jalur yang benar; transport tetap backstop.

### Gate 6 — Session / Network Policy → **PASS**

- `ChatSessionPolicy.isOnline = userId != null && homeDc != null` (`DriveEngine.kt:406-408`) — berbasis sesi tersimpan, **tidak ada** `ConnectivityManager`/`TRANSPORT_CELLULAR` di jalur chat (grep nol hasil di `core/chat`, VM, ChatScreen). Airplane ON + Wi-Fi ON = ONLINE terbukti di lapangan (hotfix).
- `open()` memulihkan state CONNECTING (fix hotfix `d8e6816`); tidak ada spinner abadi: timeout RPC 45s → `ChatSyncException` (`rpcHangTimesOutAsErrorAndReleasesMutex`), `isLoading` dibersihkan di `finally`.
- Handshake resmi: `TL_LAYER = 237` (`TlRuntime.kt:15`); `InvokeWithLayer(237, InitConnection(… helpGetConfig))` (`MtprotoClient.kt:619-636`) — persis pola resmi, bukan layer karangan.

### Gate 7 — UI/UX Chat → **PASS dengan catatan C2**

- State jujur offline/error/flood dengan retry bekerja + diagnostics terisi & teredaksi: `ChatScreen.kt` (gate card L364-406, lock/lock_open dinamis per `Aktif`/`Hanya-baca`, body dinamis EN+ID tanpa truncation — string `chat_gate_body_locked/active` L1317-1318).
- Dialog ditampilkan pinned-first lalu tanggal terbaru (`dialogComparator`, `ChatSyncEngine.kt:1149-1152`); tab filter DM/Group/Supergroup/Channel/Bot/Unread/Favorite berfungsi (bukti lapangan hotfix).
- Settings gear membuka Pengaturan (`ChatScreen.kt:660` → `AppDestination.SETTINGS`, `MainActivity.kt:1133`); gerbang chat ada di section keamanan (`CleanerSettingsDiagnosticsScreens.kt:1081-1084`, string `settings_chat_write_title/desc`).
- **C2 (P3)**: deskripsi `settings_chat_write_desc` ("Allow sending messages in Chat when sync arrives") berbau Stage 3; Stage 2 belum bisa mengirim pesan apa pun dari chat. Copy diperbaiki agar jujur pada Stage 2 (EN+ID, parity dijaga).

### Gate 8 — Chat Viewer → **PASS dengan fix A3**

- Album grouping per `groupedId` + hari, urutan desc untuk `reverseLayout` (`ChatViewerScreen.kt:165-210, 680`); load-older saat mendekati ujung atas (`snapshotFlow` L339-347); highlight lompat-ke-pesan (L321-337); predictive back (`BackHandler` L288, L1568; dispatcher owner `MainActivity.kt:339`).
- Service message dirender sebagai baris service (`messageService` + `serviceKind`, string `chat_service_message`).
- **A3 (P1)**: penggabungan window di VM memakai `distinctBy { it.msgId }` polos (`VaultlineViewModel.kt:2009` loadOlder, `:2024` jumpToChatMessage) — msgId yang sama di topik forum berbeda/general akan saling menabrak dan salah satu hilang. Fix: kunci komposit `(topicId,msgId)`; logika diekstrak ke helper murni + test.

### Gate 9 — Save to Vaultline & Auto-Save → **PASS**

Dibaca penuh (`ChatSaveService.kt:1-423`):
- Mode 1 lokal: nol byte jaringan, ID deterministik (`deterministicId`), bekerja terkunci, idempoten via `savedToVaultlineRef`.
- Mode 2: hanya `messages.forwardMessages(drop_author=true)` ke channel penyimpanan terpilih; tanpa hasil pesan dari server → `RpcFailed` jujur, tidak pernah fallback ke indeks lokal (L300-312).
- Auto-Save: cursor monoton maju dalam transaksi yang sama dengan penyimpanan (`advanceAutoSaveCursor`), penolakan gate menunda tanpa fallback (L163-168), FLOOD_WAIT berhenti rapi. Detail foto tanpa dokumen diindeks tanpa `FilePartRecord` palsu ✔.

### Gate 10 — ViewModel / Bridge / Wiring → **FAIL (A3, B1)** → difix Phase 3

- Transisi akun: engine chat lama di-`logoutAndWipe` (wipe cache akun lama: `ChatSyncEngine.kt:374-390` → `store.wipeAccount`), lalu engine+store lama ditutup, state UI di-reset (`VaultlineViewModel.kt:1776-1800`). Urutan benar; kegagalan wipe saat ini ditelan `runCatching` diam-diam — diterima sebagai fail-soft dengan catatan (store lama tetap ditutup; wipe dicoba lagi saat akun sama login lagi). **P3 dicatat, tidak diubah** agar tidak menyentuh perilaku logout non-chat.
- Bridge RPC memetakan `MtprotoRpcException` → `ChatRpcException` (+FLOOD_WAIT detik persis) (`VaultlineViewModel.kt:2206-2214`) ✔.
- Defect: A3 (merge window) dan B1 (bridge satu gerbang) seperti di atas.

### Gate 11 — Tests → **PASS, diperluas Phase 4**

Kondisi awal terverifikasi jujur (bukan mock-only):
- `ChatStoreTest` memakai **SQLite asli** `sqlite-bundled` (STRICT+FTS5 sungguhan): round-trip media/fileRef, FTS substring+short query, isolasi+wipe akun, delete, rollback transaksi, cursor auto-save.
- `ChatSyncEngineTest` memakai `FakeChatBridge` yang meng-dispatch **byte TL asli** dari `ChatTlTestEncoder` (encode→decode sungguhan): bootstrap seed state, buffer+drain gap user & channel, slice-trailing-state, tooLong resync, FLOOD_WAIT, offline→retry, timeout hang.
- `ChatTlTest` fixture byte manual diverifikasi terhadap schema (antara lain `decodeDialogsSliceDerivesNextOffset`, `decodeChannelMegagroupForumFlagsMatchSchema`, `decodeUserBotVerifiedFlagsMatchSchemaLayer237`).
- Celah sebelum audit: tidak ada test untuk decoder update baru (A1), `getReplies` topik (A2), merge window VM (A3), token FTS <3 char dalam query panjang (B4). Semua ditambahkan Phase 3/4 sebagai regresi permanen.

### Gate 12 — CI / Release → **FAIL (B2)** → difix Phase 3

- `ci.yml`: JDK 21, Android SDK 37, unit test 12 modul + lint + assembleDebug, `permissions: contents: read`, concurrency cancel-in-progress — rapi.
- **B2 (P2)**: langkah test tidak memuat `:core:engine:test`, padahal modulnya terdaftar (`settings.gradle.kts:51`) dan berisi `ChatSessionPolicyTest` — test engine tidak pernah dieksekusi CI. Fix: tambahkan `:core:engine:test` ke daftar gradle CI.
- Release terpisah di `release-apk.yml` (signing tidak tersentuh jalur CI) ✔ sesuai konvensi repo.

## 3. Daftar defect final (sebelum fix)

| ID | Sev | Gate | Ringkasan | Bukti kunci |
|---|---|---|---|---|
| A1 | P1 | 1 | 10 tipe update resmi ter-drop di decoder; pts lompat → recovery churn; read-outbox/pinned tidak pernah live | `ChatTl.kt:1158-1212` vs `schemas/telegram.tl` L350-412 |
| A2 | P1 | 4 | Backfill online topik forum memakai getHistory (tanpa top_msg_id); topik hanya dari cache | `ChatSyncEngine.kt:653-673` vs schema L2708, L2827 |
| A3 | P1 | 8/10 | Merge window VM `distinctBy{msgId}` menabrakkan msgId lintas topik forum | `VaultlineViewModel.kt:2009, 2024` |
| B1 | P2 | 5/10 | Bridge hanya cek DriveWriteGate; penolakan ChatWriteGate tampil generik | `VaultlineViewModel.kt:2226`; transport `MtprotoClient.kt:211` |
| B2 | P2 | 12 | CI tidak menjalankan `:core:engine:test` | `.github/workflows/ci.yml` (langkah Run unit tests) vs `settings.gradle.kts:51` |
| B3 | P2 | 2 | `updatesCombined.seq` dibuang; gap seq tidak terdeteksi | `ChatTl.kt:1229` vs schema L523 |
| B4 | P2 | 3 | Token FTS <3 char dalam query multi-token masuk MATCH trigram | `ChatStore.kt:~1113` |
| B5 | P2 | 4 | dialogsSlice tanpa dialog cocok → offset 0 → sisa dialog tak terunduh diam-diam | `ChatTl.kt:1414-1419`; guard `ChatSyncEngine.kt:~560` |
| C1 | P3 | 1 | Frame offline: publish tanpa label step OFFLINE | `ChatSyncEngine.kt:697-700` |
| C2 | P3 | 7 | Copy settings berbau Stage 3 | `strings.xml` `settings_chat_write_desc` |
| C3 | P3 | 2 | decodeChannelDifference gagal → tooLong kosong diam-diam (fail-safe, diterima) | `ChatTl.kt:1353, 1369` |
| C4 | P3 | 4 | getChannelDifference kirim pts=1 untuk channel baru (resmi: 0+force) | `ChatSyncEngine.kt:616` |
| C5 | P3 | 1 | Kolom `seq` state tersimpan tapi tak pernah dibandingkan (dokumentasi saja) | `ChatStore.kt:30` |

Tidak ditemukan P0: tidak ada jalur kehilangan data permanen, kebocoran secret
pada diagnostics (redaksi dipertahankan dari hotfix; grep permukaan rawan tidak
menemukan `accessHash`/telepon yang di-log di jalur chat), atau pelanggaran
write-gate sistemik — enforcement transport terbukti utuh.

## 4. Rencana remediation (Phase 3) — bukti sesudah fix menyusul

1. **A1**: tambah decoder + model untuk 10 tipe di atas (ctor dari schema apa
   adanya); tipe pts ikut antrean pts engine (`channelIdOrNull` diperluas);
   tipe tanpa pts (readChannelOutbox, dialogPinned, channelMessageViews,
   channelReadMessagesContents) di-apply langsung tanpa sentuh state;
   store menerapkan read-outbox/pinned/dialog-pinned (views = advance saja).
2. **A2**: enkoder `messages.getReplies` + jalur `topicId > 0` di `loadHistory`.
3. **A3**: helper murni `mergeChatWindow` (kunci komposit topicId+msgId, urut
   topicId lalu msgId) dipakai loadOlder & jumpTo; test unit app.
4. **B1**: bridge cek kedua gerbang. **B2**: CI + `:core:engine:test`.
   **B3**: envelope.seq diisi dari field terakhir updatesCombined.
   **B4**: saring token <3 char dari MATCH, fallback LIKE.
   **B5**: fallback offset dialogsSlice ke pesan terakhir di vektor.
   **C1/C2/C4**: label OFFLINE, copy jujur EN+ID, pts awal 0.
5. Test regresi per defect (Phase 4): byte TL asli untuk decoder baru +
   getReplies; SQLite asli untuk B4; engine test pts-advance untuk views/
   readChannelInbox; helper merge untuk A3.

## 5. Status arsip master prompt audit

Arsip verbatim prompt audit ini (`STAGE-02-AUDIT-MASTER-PROMPT.md`) adalah
**blocker kepatuhan yang dicatat jujur**: bytes asli prompt hanya ada di pesan
pengguna sebelum kompaksi sesi dan tidak ditemukan di mana pun di sandbox
(grep rekursif `/home/user` + `/tmp` atas marker
`VAULTLINE_STAGE_02_AUDIT_PROMPT_BEGIN` — nol hasil). Yang tersisa adalah
ringkasan sesi. Karena itu arsip dibuat sebagai **rekonstruksi setia dari
catatan sesi dan diberi label eksplisit bukan byte-identik**, menunggu pengguna
menempel ulang teks asli untuk diganti verbatim pada commit susulan. Mengklaim
byte-for-byte tanpa bytes-nya adalah kebohongan; dokumen ini menolaknya.

## 6. Bukti remediation (Phase 3/4 selesai di branch audit; CI = gerbang final)

Arsip prompt audit (rekonstruksi berlabel, lihat §5): `wc -l` 135, `wc -c` 7716,
sha256 `178f69b650a3d481ac9adf77150d59adcbc566eafcd3a748446e488ab0eb2c2f` atas
file arsip itu sendiri (`docs/chat-stages/STAGE-02-AUDIT-MASTER-PROMPT.md`).

Test regresi permanen yang ditambahkan sesi audit ini (byte TL asli / SQLite asli):

| Defect | Test | Lokasi |
|---|---|---|
| A1 | `decodeReadHistoryOutboxCarriesPts`, `decodeReadChannelInboxPtsWithoutCount`, `decodeReadChannelOutboxIsUnsequenced`, `decodePinnedChannelMessagesCarriesPts`, `decodePinnedMessagesUserPeer`, `decodeWebPageUserAndChannelAdvancePts`, `decodeDialogPinnedUnsequenced`, `decodeReadMessagesContentsYieldsPtsOther`, `channelMessageViewsDoesNotMisalignVector` | `ChatUpdateDecodeTest.kt` |
| A1 | `readChannelInboxAdvancesChannelPtsWithoutGap`, `pinnedMessagesAdvancesUserPtsWithoutGap`, `dialogPinnedAppliesImmediatelyWithoutPts` | `ChatSyncEngineTest.kt` |
| A1 | `readMarksAndDialogPinnedApplyFromLiveUpdates` | `ChatStoreAuditTest.kt` (SQLite asli) |
| A2 | `getRepliesSerializerLayout` + jalur `fetchRepliesLocked` di `loadHistory(topicId>0)` | `ChatUpdateDecodeTest.kt`, `ChatSyncEngine.kt` |
| A3 | `sameMsgIdAcrossTopicsBothSurvive`, `duplicateWithinSameTopicCollapses` | `ChatWindowMergeTest.kt` |
| B3 | `decodeUpdatesCombinedCapturesSeqEnd` | `ChatUpdateDecodeTest.kt` |
| B4 | `ftsLongQueryWithShortTokenStillFindsLongToken`, `ftsAllShortTokensFallBackToLike` | `ChatStoreAuditTest.kt` (SQLite asli) |
| B5 | `dialogsSliceFallbackOffsetWhenTopMessageMissing` | `ChatUpdateDecodeTest.kt` |
| B1/B2/C1/C2/C4 | perbaikan kode langsung (bridge dua gerbang, CI `:core:engine:test`, label OFFLINE, copy jujur EN+ID, pts awal channel 0) | `VaultlineViewModel.kt`, `ci.yml`, `ChatSyncEngine.kt`, `strings.xml` |

Status CI: PR #30 CI run 53194373444 **success** di `42dd56f` (termasuk
`:core:engine:test` yang baru diikutkan CI). Commit bukti sesudahnya mencatat
run ini di EVALUATION + TRACKER dan head tersebut wajib hijau ulang sebelum
merge; merge/tag/rilis mengikuti gerbang yang sama (URL di laporan akhir).
