# STAGE-02-EVALUATION — Ledger Verifikasi Stage 2 (S2-R01..S2-R22)

> **Context-Recovery Quick-Start (5 baris):**
> 1. Baca `docs/chat-stages/STAGE-TRACKER.md` (status tahap + bukti).
> 2. Baca `docs/chat-stages/STAGE-02-MASTER-PROMPT.md` (prompt tahap ini).
> 3. Baca ledger ini — kerjakan hanya baris FAIL/BLOCKED tersisa.
> 4. Jalankan `git status` + `git log --oneline -10` untuk posisi branch.
> 5. Jangan sentuh Stage 3–5 sebelum Stage 2 COMPLETE di tracker.

> Ledger hidup Stage 2. Setiap baris wajib PASS sebelum merge (S2-R21).
> Baris hanya ditandai PASS setelah bukti nyata ada (file/line/test/CI);
> R20–R22 ditandai PASS setelah PR #24 merged, tag `v1.0.19`, dan release APK benar-benar terjadi (2027-01-01).

## Arsip prompt

| Bukti | Nilai |
| --- | --- |
| Path | `docs/chat-stages/STAGE-02-MASTER-PROMPT.md` |
| `wc -l` | 576 |
| `wc -c` | 34584 |
| `sha256sum` | `569ddf41775c8c4d49b2c88a33c0e9ee9a0687624a259df7a4a1bfdb3fe487b6` |
| Marker | `<<<VAULTLINE_STAGE_02_PROMPT_BEGIN>>>` … `<<<VAULTLINE_STAGE_02_PROMPT_END>>>` utuh (head/tail terverifikasi pasca-tulis; tiga slip transkripsi ditangkap & diperbaiki terhadap teks prompt yang diterima) |
| Commit pengarsipan | Commit 1 PR Stage 2 |

## Matriks S2-R01..S2-R22

| Req ID | Requirement | Status | Exact File & Line Evidence | Test / CI Proof | Notes |
| --- | --- | --- | --- | --- | --- |
| S2-R01 | Stage-1 prerequisite verified on live base | PASS | `STAGE-TRACKER.md` Stage 1 `COMPLETE`; audit §1 | Base `80a7aa4` terverifikasi pra-edit | Diverifikasi dari bukti repo sebelum edit |
| S2-R02 | Host isolation (no regression) | PASS | Diff Stage 2 (`f0967a1` + fix lanjutan) | CI penuh 53184501093 hijau | Skema katalog cloud tidak berubah; satu perbaikan baris `getBlob(0)` di jalur chat-index `VaultDatabase` |
| S2-R03 | Scoped WriteGate enforcement (locked OK for local; forward needs DRIVE) | PASS | `ChatSaveService.kt`; `ScopedWriteGate` Stage 1 | `ChatSaveServiceTest` (7) hijau di CI | ChatWriteGate-only ditolak fail-closed; Mode 1 lokal tetap jalan terkunci |
| S2-R04 | Clean-room license hygiene | PASS | Audit §7; refs hanya di `/tmp/vaultline-chat-s2-refs/` (sudah dihapus pasca-rilis) | Diff final bersih | Nol kode GPL tersalin; riset konseptual saja |
| S2-R05 | ToS §1.4 + secret hygiene + FLOOD_WAIT | PASS | `ChatSyncEngine.kt`; `FloodWaitController` reuse | `ChatSyncEngineTest` (6) hijau | Nol Ghost/Anti-Delete; FLOOD_WAIT memakai detik eksak |
| S2-R06 | Design/EN-ID/CI integrity | PASS | Strings `values`=`values-in` 1344=1344 (parity python terverifikasi) | Lint hijau di CI 53184501093 | Format-arg cocok; nol duplikat |
| S2-R07 | No edits before Phase 1 complete | PASS | `STAGE-02-AUDIT.md` commit `58f2986` sebelum implementasi | Git history | Klon + riset TL selesai sebelum kode |
| S2-R08 | Minimal additive TL + mtproto update hook | PASS | `core/tl/.../ChatTl.kt`; hook update di DriveEngine | `ChatTlTest` (8) hijau | Serializer lama tidak diubah; skipper struktural untuk ctor tak dikenal |
| S2-R09 | Dedicated `core/chat` module + `ChatBridge` | PASS | `settings.gradle.kts` include `:core:chat`; `core/chat/` | Compile+test CI hijau | UI hanya bicara via bridge/VM |
| S2-R10 | Per-account SQLite STRICT/WAL/FTS5 schema | PASS | `ChatStore.kt` DDL `vaultline-chat.db` terpisah | `ChatStoreTest` (9) hijau (FTS trigram, isolasi akun, wipe) | Wipe logout hanya akun terkait incl. FTS |
| S2-R11 | Durable pts/qts/seq/channel_pts engine + gap recovery | PASS | `ChatSyncEngine.kt` + `ChatStore.kt` | `ChatSyncEngineTest` (6) hijau | State maju hanya dalam transaksi yang sama; slice mengikuti `updates.state` trailing |
| S2-R12 | Dialogs, folders, categories, topics, offline-first | PASS | `ChatSyncEngine.kt`; klasifikasi di `ChatTl.kt` | `ChatTlTest` + `ChatSyncEngineTest` hijau | Batasan: halaman lama topik via `messages.getHistory` (skema tanpa `top_msg_id`) dapat tidak lengkap untuk topik jarang |
| S2-R13 | Live Chat tab (counts, saved scroll, favorite, rows) | PASS | `app/.../ChatScreen.kt` (live) | Compile+lint CI hijau | Signed-out CTA jujur dipertahankan; testTag Stage 1 utuh |
| S2-R14 | Read-only viewer (UTF-16 entities, prepend anchor, search, media cards) | PASS | `ChatViewerScreen.kt`; `safeEntityRange` | `ChatViewerEntityTest` (3) hijau; compile viewer hijau | Composer = footer baca-saja jujur (tanpa tombol kirim palsu) |
| S2-R15 | Save to Vaultline (indeks lokal + drop_author forward) | PASS | `ChatSaveService.kt` + `DriveEngine` fan-out | `ChatSaveServiceTest` (7) hijau | Mode 1 nol unduh/unggah; Mode 2 ke channel penyimpanan terpilih, tanpa fallback diam-diam |
| S2-R16 | Opt-in Auto-Save rules | PASS | `ChatStore` auto-save rules + dialog viewer | `ChatStoreTest` cursor monoton hijau; save tests hijau | Default OFF; cursor per peer/topik monoton; defer saat terkunci |
| S2-R17 | Skill + AGENTS + README sync | PASS | `.agents/skills/vaultline-chat/SKILL.md`, `AGENTS.md`, `README.md`, `docs/UI-FEATURE-PARITY.md` | README Guard PASS di PR #24 | — |
| S2-R18 | Comprehensive deterministic tests | PASS | `core/chat` tests (22), `ChatTlTest` (8), `ChatViewerEntityTest` (3) | CI 53184501093 hijau (`:core:chat:test` + tl + app + lint) | Deterministik; tanpa jaringan |
| S2-R19 | Verification & archival check | PASS | Tabel arsip prompt (576 baris/34584B/sha256 `569ddf41…87b6`) | Diff-stat final PR #24 | 0 FAIL sebelum merge |
| S2-R20 | Version bump, atomic commits, PR | PASS | `app/build.gradle.kts` vc20/v1.0.19 | PR #24 | PR menyebut "Stage 2 of 5 complete; Stages 3–5 NOT started" |
| S2-R21 | CI green → safe merge → post-merge main CI | PASS | PR #24 checks hijau; merge `9897433…` | PR CI 53184501093 PASS; main CI dispatch 53185498611 success | Merge hanya saat checks sukses + mergeable + 0 FAIL |
| S2-R22 | Release APK, tracker final, cleanup | PASS | Tag `v1.0.19` → `9897433…`; tracker Stage 2 `COMPLETE` | Release run 53186329762 success; APK 11286897 B | Refs `/tmp/vaultline-chat-s2-refs/` dihapus |

## Ringkasan hitungan

- PASS: 22 · FAIL: 0 · BLOCKED: 0 · PENDING: 0.
- Stage 2 dinyatakan COMPLETE setelah merge PR #24 (`9897433…`), CI main hijau
  (53185498611), tag `v1.0.19`, dan release APK (run 53186329762) terverifikasi.

## Hotfix v1.0.20 — kegagalan runtime perangkat nyata (2027-01-01)

> Instalasi v1.0.19 di ponsel nyata (akun TD-FILM, Wi-Fi menyala): tab `Chat`
> macet di pill `Offline` + spinner `Memuat percakapan` abadi, padahal build
> Stage 2 hijau. Penilaian jujur: baris **S2-R13** (live Chat tab) dan sebagian
> **S2-R18** sebelumnya berstatus PASS berbasis bukti compile/mock — perilaku
> live-nya TIDAK terbukti. Hotfix ini menurunkan klaim tersebut lalu
> memverifikasi ulang dengan bukti nyata di bawah. S2-R13/S2-R18 kembali PASS
> hanya setelah bukti hotfix ini ada.

### Akar masalah (terlacak di jalur produksi, bukan mock)

1. `DriveEngine._connectionState` hanya diubah alur login (`startQrLogin`,
   `sendCode`, auth success, `logout`). `DriveEngine.open()` memulihkan sesi
   terautentikasi dari profil tersimpan tanpa menyentuhnya → selamanya
   `DISCONNECTED` sejak cold start. `EngineChatBridge.isOnline()` di
   `VaultlineViewModel.kt` mempercayainya → engine chat permanen offline:
   bootstrap early-return, semua RPC `Offline` dari `rpcLocked`.
2. `ChatScreen.kt` menampilkan spinner saat `syncing || !hasLocalData` —
   setelah percobaan selesai/gagal/offline dengan cache kosong, kondisi itu
   abadi → spinner tanpa akhir, tanpa error, tanpa jalan keluar selain
   pull-refresh yang ikut gagal oleh (1).
3. `ChatSyncEngine.start()` sekali-jalan: pemulihan koneksi tidak pernah
   me-rekick bootstrap; masuk tab Chat lagi adalah no-op.
4. `TimeoutCancellationException` dari `withTimeout` internal
   `MtprotoClient` (30 dtk) adalah `CancellationException` — engine
   melemparnya sebagai pembatalan coroutine sehingga `recordFailure` tidak
   pernah jalan.
5. Badan kartu gerbang chat adalah satu string statis ber-`maxLines=2`
   → terpotong terlihat (`...atau di Keam...`); keadaan padlock terbuka
   tidak terbantahkan secara visual.
6. `messageService` dibuang diam-diam oleh decoder → riwayat berlubang.

### Baris hotfix

| Req ID | Requirement | Status | Exact File & Line Evidence | Test / CI Proof | Notes |
| --- | --- | --- | --- | --- | --- |
| S2-H1 | Online dari sesi terautentikasi, bukan connectionState login; Airplane+Wi-Fi = ONLINE | PASS | `ChatSessionPolicy` + `DriveEngine.isChatSessionOnline()`; `open()` set CONNECTING utk sesi restore; `EngineChatBridge.isOnline()` | `ChatSessionPolicyTest` hijau; tidak ada ConnectivityManager/transport check di jalur chat | Keterjangkauan DC diputuskan MTProto saat RPC |
| S2-H2 | Tidak ada spinner abadi; offline/error = kartu jujur + Coba lagi; cache tampil langsung | PASS | `ChatScreen.kt` cabang empty-state baru + `ChatSyncProblemCard` (`chat_retry_button`) | `ChatSyncEngineTest` offline/error/timeout hijau; compile+lint CI | Spinner hanya saat `syncing` |
| S2-H3 | Bootstrap di-rekick setelah kegagalan/offline; timeout RPC jadi error, mutex bebas | PASS | `ChatSyncEngine.start()` (AtomicBoolean), `rpcLocked` (withTimeoutOrNull + TimeoutCancellationException → ChatSyncException) | Test offline→retry, RPC error, RPC hang 60s→timeout 300ms lalu `refreshDialogs` selesai | — |
| S2-H4 | Lembar diagnostik redaksi dari pill status | PASS | `ChatDiagnosticsSheet` + `ChatSyncEngine.diagnosticsSnapshot()` + `ChatStore.countDialogs/countMessages`; error di-redaksi digit ≥7 | Test diagnostics counts hijau | Tanpa phone/auth_key/access_hash/token |
| S2-H5 | Ikon+copy gerbang dinamis tanpa truncasi (EN+ID) | PASS | `chat_gate_body_locked/active`, tint primer saat Aktif, tanpa maxLines | `ChatStringsGateTest` (kelengkapan kalimat + paritas 1376=1376) | Kunci lama `chat_gate_body` dihapus dari kedua locale |
| S2-H6 | TL Layer 237 payload nyata + messageService tidak dibuang | PASS | `ChatTlDecoder.decodeMessage` cabang messageService; audit bit-level user/channel/dialog/message vs `schemas/telegram.tl` (bot=flags14 benar, bukan bug) | `ChatTlTest` baru: user bot/verified, channel megagroup/forum, dialogsNotModified, messageService, unknown-update skip di difference | Catatan: konstanta `TL_CHAT_PHOTO_EMPTY` kode = photoEmpty Photo #2331b22d (dipakai hanya utk media Photo) — bukan jalur chatPhoto skema #37c1011c yang di-skip struktural |

### Penilaian ulang baris lama

- **S2-R13** (live Chat tab): PASS lama DITURUNKAN (bukti mock/compile saja),
  lalu **PASS ulang** via S2-H1/H2/H3 + CI PR #27 hijau (run 53189944338).
- **S2-R18** (comprehensive tests): PASS lama DITURUNKAN untuk perilaku live,
  lalu **PASS ulang** dengan engine-vs-SQLite-nyata, timeout, policy, dan
  payload TL di atas.
- Baris lain (R01–R12, R14–R17, R19–R22) tidak berubah status; tidak ditemukan
  bukti baru yang membatalkannya. Batasan `messages.getHistory` tanpa
  `top_msg_id` tetap tercatat di S2-R12.
- Rilis hotfix: PR #27 merged `bf6e90d8…`; main CI dispatch 53190863597
  success; tag `v1.0.20` (vc21); release run 53191550041 success;
  `Vaultline-v1.0.20-release.apk` 11317413 bytes (+ sidecar `.sha256` 96B;
  nilai hash tidak dikutip — CDN aset terblokir di sandbox sesi).

## Audit independen total v1.0.21 (12 gate)

Audit penuh: [`STAGE-02-INDEPENDENT-AUDIT.md`](STAGE-02-INDEPENDENT-AUDIT.md).
Verdict awal per gate: G1 FAIL, G2 PASS+B3, G3 PASS+B4, G4 FAIL, G5 PASS+B1,
G6 PASS, G7 PASS+C2, G8 PASS+A3, G9 PASS, G10 FAIL (A3/B1), G11 PASS→diperluas,
G12 FAIL (B2). **Tidak ada P0.** Semua defect di bawah difix di branch audit
dengan test regresi permanen; status FAIL→PASS final mengikuti CI PR hijau
(run + URL dicatat di laporan akhir sesi dan commit bukti pasca-CI — bagian
ini ditulis sebelum CI selesai dan sengaja tidak mengklaim hijau lebih dulu).

| ID | Sev | Fix | Bukti (file & test) |
| --- | --- | --- | --- |
| A1 | P1 | Decoder + model 10 tipe update pts-resmi (`ChatTl.kt`), pts-bearing types ikut antrean engine (`channelIdOrNull`), tipe tanpa pts di-apply langsung, store menerapkan read-outbox/read-channel/dialog-pinned | `ChatUpdateDecodeTest` (9 test byte asli), `ChatSyncEngineTest` (3 test gap/pts), `ChatStoreAuditTest.readMarksAndDialogPinnedApplyFromLiveUpdates` (SQLite asli) |
| A2 | P1 | Enkoder `messages.getReplies#22ddd30c` + `fetchRepliesLocked` untuk `topicId>0`; batasan lama S2-R12 ("getHistory tanpa top_msg_id") **selesai** | `getRepliesSerializerLayout`; `ChatSyncEngine.loadHistory` |
| A3 | P1 | `mergeChatWindow` kunci komposit `(topicId,msgId)` untuk loadOlder + jumpTo | `ChatWindowMergeTest` (app test) |
| B1 | P2 | Bridge VM cek kedua gerbang: `!readOnlyMode && !chatWriteLocked` (transport tetap backstop) | `VaultlineViewModel.kt` EngineChatBridge |
| B2 | P2 | CI menjalankan `:core:engine:test` (sebelumnya terdaftar di settings tapi tak pernah dieksekusi) | `.github/workflows/ci.yml` |
| B3 | P2 | `updatesCombined` seq terakhir ditangkap ke `ChatUpdatesEnvelope.seq` | `decodeUpdatesCombinedCapturesSeqEnd` |
| B4 | P2 | Token FTS <3 char disaring dari MATCH trigram; semua-pendek → LIKE | `ChatStoreAuditTest` (2 test SQLite asli) |
| B5 | P2 | `dialogsSlice` fallback offset ke pesan tertua di vektor bila top-message tak ada | `dialogsSliceFallbackOffsetWhenTopMessageMissing` |
| C1 | P3 | Frame saat bridge offline memberi label step OFFLINE | `ChatSyncEngine.handleFrameLocked` |
| C2 | P3 | Copy `settings_chat_write_desc` jujur Stage 2 (EN+ID, paritas tetap) | `strings.xml` ×2 |
| C4 | P3 | `getChannelDifference` awal kirim pts 0 (+force), bukan 1 | `ChatSyncEngine.syncChannelLocked` |
| C3/C5 | P3 | Diterima & didokumentasikan (fail-safe tooLong; kolom seq state belum dibandingkan) | `STAGE-02-INDEPENDENT-AUDIT.md` §3 |

Arsip prompt audit: `STAGE-02-AUDIT-MASTER-PROMPT.md` — **rekonstruksi berlabel
jujur, bukan byte-identik** (bytes asli hilang saat kompaksi sesi; header arsip
menjelaskan; pengguna dapat menempel ulang teks asli untuk penggantian
verbatim). Statistik file arsip: 135 baris, 7716 byte, sha256
`178f69b650a3d481ac9adf77150d59adcbc566eafcd3a748446e488ab0eb2c2f`.
Risiko yang diketahui sesi ini: edit paralel file yang sama merusak
`ChatTl.kt` di awal Phase 3 — dipulihkan dari HEAD dan diterapkan ulang secara
atomik; pelajaran masuk skill. Riset web `core.telegram.org` kena HTTP 403 di
sandbox; verifikasi schema memakai `schemas/telegram.tl` ter-bundle + konsep
mono-rs (clean-room, nol kode GPL disalin). Stages 3–5 tetap `NOT_STARTED`.
