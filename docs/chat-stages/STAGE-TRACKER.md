# STAGE-TRACKER — Telegram Chat Client (5 Stages)

> Bookmark roadmap singkat. Tanpa spesifikasi teknis untuk stage berikutnya —
> detail tiap stage hanya hidup di prompt stage-nya masing-masing.
> **Misi chat client Telegram secara keseluruhan BELUM selesai.**
> Stage 4 sedang berjalan; Stage 5 masih `NOT_STARTED` dan hanya dikerjakan lewat prompt stage khusus.

## Status per stage

| Stage | Scope (judul prompt) | Status |
| --- | --- | --- |
| Stage 1 | Scoped `WriteGate` split + 5-tab layout (`Beranda · Chat · Berkas [Folder \| Galeri] · Musik · Alat`) + honest Stage-1 `Chat` shell | `COMPLETE` |
| Stage 2 | Standalone `core/chat` sync engine (`pts`/`qts`/`seq`/`channel_pts`) + per-account SQLite/FTS5 + live dialog tabs + read-only viewer + Save to Vaultline/Auto-Save | `COMPLETE` |
| Stage 3 | Interactive text messaging + idempotent outbox + total Telegram-authentic chat UI overhaul (bubbles bersih, composer, bot interactions, multi-account switcher) | `COMPLETE` |
| Stage 4 | Parallel chunk-aligned hash-verified CDN media engine, rich attachments & albums, zero-reupload Vaultline→Chat, voice notes, video notes, GIFs & stickers, Firebase-free notifications, Chat Media Cache Manager | `COMPLETE` |
| Stage 5 | (sesuai prompt Stage 5 — belum dibuka) | `NOT_STARTED` |

## Stage 1 — bukti & tautan

- Prompt arsip (byte-for-byte): [`STAGE-01-MASTER-PROMPT.md`](STAGE-01-MASTER-PROMPT.md)
  — 569 baris, 33474 byte, sha256 `1676e4bb1ed4edb7c0df97393c145f6dbbf82ba8bef98083039b0b26980b782a`
- Audit pra-perubahan: [`STAGE-01-AUDIT.md`](STAGE-01-AUDIT.md)
- Ledger evaluasi: [`STAGE-01-EVALUATION.md`](STAGE-01-EVALUATION.md)
- Skill permanen: `.agents/skills/vaultline-chat/SKILL.md`
- Working branch: `arena/02462b9e-telmod-anjir`
  (prompt menamai `feat/chat-stage1-tab-and-writegate`; sesi Arena mengunci
  nama branch per sesi — isi PR identik, deviasi dicatat jujur di PR)
- Base: `12468391f61d13377e7439eac91bd0a1db3febd1` (`main`, v1.0.17 / versionCode 18)
- PR: #20 — https://github.com/akunaiku2-ux/TELMOD-ANJIR/pull/20 (merged 2027-01-01T17:22:36Z)
- Merge commit SHA (main): `fa1ebc190cfdded74273f9359c3efe802f012613`
- CI run (PR): `Build, Test & Lint` 53171997572 PASS + `Audit README & SVG` 53171997581 PASS di HEAD `abbb142` (run awal 53171099330 gagal import test, diperbaiki `40fff3b`)
- Post-merge main CI: dispatch run 53172665734 di `fa1ebc1` **success** (CI workflow hanya berjalan via PR/dispatch, bukan push ke main); README Guard main 53172618532 success
- Release tag: `v1.0.18` (annotated, menunjuk merge commit `fa1ebc1…`; tag sebelumnya terkonfirmasi absen sebelum dibuat)
- APK: `Vaultline-v1.0.18-release.apk` — 11123357 bytes, SHA-256 `466a89c36507dba50516b5e2bdf26c9888b1ad72667869be52c740e9e89ec703` (sidecar `.sha256` resmi), signed release, v1.0.18 (vc19). Release: https://github.com/akunaiku2-ux/TELMOD-ANJIR/releases/tag/v1.0.18 · Run: https://github.com/akunaiku2-ux/TELMOD-ANJIR/actions/runs/53173524743
- Catatan main lanjutan: setelah merge Stage 1, main maju ke `0e06f89` via PR #21 (chore font SVG oleh pemilik repo, tidak terkait Stage 1). Tag rilis sengaja tetap di `fa1ebc1`.

## Stage 4 — bukti & tautan

- Prompt arsip (byte-for-byte): [`STAGE-04-MASTER-PROMPT.md`](STAGE-04-MASTER-PROMPT.md)
  — 474 baris, 30243 byte, sha256 `8639269ed252c497b6ea29222f8fdefb7918bf7954459fdb5d4fb26cce409a1d`
- Audit pra-perubahan: [`STAGE-04-AUDIT.md`](STAGE-04-AUDIT.md)
- Ledger evaluasi: [`STAGE-04-EVALUATION.md`](STAGE-04-EVALUATION.md)
- Working branch: `arena/685c4497-telmod-anjir`
  (prompt menamai `feat/chat-stage4-media-cdn-voice-push`; sesi Arena mengunci
  nama branch per sesi — isi PR identik, deviasi dicatat jujur di PR, sama seperti Stage 3)
- Base: `91d45ac7e6dfd0d2d5bfcc32f477dafcc01e0a0f` (`main`, Stage 3 COMPLETE, v1.0.22 / vc23)
- Status: `COMPLETE` — PR #36 merged `e85ab7a6ea56f94c88dbeee319ad5bac5599b067`; CI PR hijau (run 53225319660); CI main post-merge hijau (dispatch run 53227596661 di `e85ab7a`); tag `v1.0.23` di merge SHA; Release workflow sukses (run 53226165829).
- APK rilis: `Vaultline-v1.0.23-release.apk` **11.598.325 B** (+ sidecar `.sha256` 96 B) — https://github.com/akunaiku2-ux/TELMOD-ANJIR/releases/tag/v1.0.23
- Implementasi: vc24/v1.0.23; ChatMediaEngine (planner 4KB/1KB, CDN AES-CTR+SHA-256, resumable upload), composer lampiran + preview album, voice notes (API 29+ OGG/Opus, fallback AAC), video notes playback-first, GIF/stiker, UnifiedPush opsional (default OFF), ChatSyncWorker + MessagingStyle, Cache Manager LRU.
- Stage 5: `NOT_STARTED` (tidak ada panggilan/WebRTC/Secret Chat pada stage ini).
- Stage 5 tetap `NOT_STARTED` (opsional: WebRTC calls & Secret Chats — tidak dimulai di sesi ini).

## Stage 3 — bukti & tautan

- Prompt arsip (byte-for-byte): [`STAGE-03-MASTER-PROMPT.md`](STAGE-03-MASTER-PROMPT.md)
  — 561 baris, 40547 byte, sha256 `3321b37a91e40164e543eeb83ab81d6abfbc620fb8c3c48b3af9e59fccfc21f0`
- Audit pra-perubahan: [`STAGE-03-AUDIT.md`](STAGE-03-AUDIT.md)
- Ledger evaluasi: [`STAGE-03-EVALUATION.md`](STAGE-03-EVALUATION.md) (dibuat di Phase 5)
- Working branch: `arena/685c4497-telmod-anjir`
  (prompt menamai `feat/chat-stage3-messaging-bots-full-ui`; branch sesi
  platform terkunci — deviasi dicatat jujur di PR)
- Base: `630e6a0` (`main`, PR #31 owner; di atas merge audit Stage 2 `47fc942`, v1.0.21 / vc22)
- Status: `COMPLETE` — lihat `STAGE-03-EVALUATION.md`. Stages 4–5 tetap `NOT_STARTED`.

## Stage 2 — bukti & tautan

- Prompt arsip (byte-for-byte): [`STAGE-02-MASTER-PROMPT.md`](STAGE-02-MASTER-PROMPT.md)
  — 576 baris, 34584 byte, sha256 `569ddf41775c8c4d49b2c88a33c0e9ee9a0687624a259df7a4a1bfdb3fe487b6`
- Audit pra-perubahan: [`STAGE-02-AUDIT.md`](STAGE-02-AUDIT.md)
- Ledger evaluasi: [`STAGE-02-EVALUATION.md`](STAGE-02-EVALUATION.md)
- Working branch: `arena/685c4497-telmod-anjir`
  (prompt menamai `feat/chat-stage2-sync-reader-and-save`; branch sesi
  platform terkunci — deviasi dicatat jujur di PR)
- Base: `80a7aa47dd3d85e3542c3d79da0b012db6bdf522` (`main`, Stage 1 COMPLETE, v1.0.18 / vc19)
- PR: #24 — https://github.com/akunaiku2-ux/TELMOD-ANJIR/pull/24 (merged 2027-01-01T19:07:19Z)
- Merge commit SHA (main): `9897433657d33f1030ce3f99f4f0850ee740a4ef`
- CI run (PR): `Build, Test & Lint` 53184501093 PASS di HEAD `691a700` + `Audit README & SVG` PASS.
  (Beberapa run antara gagal compile/test dan diperbaiki berturut-turut di branch:
  ChatTl literal/`msgId`, `ChatTlTest`, target JVM modul chat, `ChannelResult.isFailure`,
  JUnit4 chat, prefix kolom FTS `m.m.`, `this@MainActivity`, `LazyColumn` testTag,
  `senderName` nullable, theme-capture di `remember` — semua kini hijau.)
- Post-merge main CI: dispatch run 53185498611 di `9897433` **success** (CI workflow hanya
  berjalan via PR/dispatch, bukan push ke main)
- Release tag: `v1.0.19` (annotated, menunjuk merge commit `9897433…`)
- APK: `Vaultline-v1.0.19-release.apk` — 11286897 bytes, v1.0.19 (vc20); sidecar resmi
  `Vaultline-v1.0.19-release.apk.sha256` (96 bytes) terbit bersama APK (nilai SHA tidak
  dikutip di sini karena CDN unduhan aset terblokir di sandbox sesi ini; ukuran aset
  terverifikasi via API release). Release: https://github.com/akunaiku2-ux/TELMOD-ANJIR/releases/tag/v1.0.19 · Run: https://github.com/akunaiku2-ux/TELMOD-ANJIR/actions/runs/53186329762
- Hotfix runtime v1.0.20 (PR #27, merged `bf6e90d8c917875cd40721e071d96b64e0d9a557`):
  tab Chat di ponsel nyata macet `Offline` + spinner abadi. Akar: `_connectionState`
  DriveEngine tak pernah ter-set pada restore sesi cold-start sehingga bridge chat
  permanen offline; empty-state ChatScreen menganggap `!hasLocalData` sebagai loading
  selamanya; `start()` engine sekali-jalan; `TimeoutCancellationException` MTProto
  tertelan sebagai cancellation. Perbaikan: online berbasis sesi + `syncStep` +
  timeout RPC + re-kick bootstrap + kartu error/offline jujur + lembar diagnostik
  redaksi + copy/ikon gerbang dinamis + messageService disimpan. Detail & penilaian
  ulang jujur: lihat bagian Hotfix di `STAGE-02-EVALUATION.md`.
  Main CI 53190863597 success · tag `v1.0.20` (vc21) · release run 53191550041 ·
  APK `Vaultline-v1.0.20-release.apk` 11317413 bytes (+ sidecar `.sha256`).
- Audit independen total v1.0.21 (12 gate, lihat `STAGE-02-INDEPENDENT-AUDIT.md`):
  defect A1 (10 tipe update pts-resmi ter-drop di decoder), A2 (backfill topik forum
  kini via `messages.getReplies`, bukan `getHistory` tanpa `top_msg_id`), A3 (merge
  window VM kunci komposit topicId+msgId), B1 (bridge cek kedua gerbang tulis),
  B2 (CI kini menjalankan `:core:engine:test`), B3 (seq `updatesCombined` ditangkap),
  B4 (token FTS <3 char disaring dari MATCH), B5 (fallback offset dialogsSlice),
  C1/C2/C4 (label OFFLINE, copy settings jujur EN+ID, pts awal channel 0) — semua
  difix + test regresi permanen (byte TL asli + SQLite asli). Arsip prompt audit:
  `STAGE-02-AUDIT-MASTER-PROMPT.md` adalah **rekonstruksi berlabel jujur** (bytes
  asli hilang saat kompaksi sesi; lihat header arsip + §5 audit) — 135 baris,
  7716 byte, sha256 `178f69b650a3d481ac9adf77150d59adcbc566eafcd3a748446e488ab0eb2c2f`.
  Batasan lama "getHistory tanpa top_msg_id" **selesai** lewat A2.
  PR: #30 — https://github.com/akunaiku2-ux/TELMOD-ANJIR/pull/30
  (CI run 53194373444 success di `42dd56f`; merge commit + tag v1.0.21 dicatat
  di laporan akhir sesi audit).
- Batasan diketahui: pagination halaman lama topik forum kini lewat `getReplies`
  (A2 di atas); thread-of-thread (balasan di dalam topik) tetap di luar scope Stage 2.

## Aturan pemulihan konteks

Sesi AI baru: baca `STAGE-TRACKER.md` ini → arsip prompt tahap aktif (`STAGE-01-MASTER-PROMPT.md`/`STAGE-02-MASTER-PROMPT.md`) → ledger evaluasi tahap aktif →
`STAGE-02-EVALUATION.md`, lalu `git status` + `git log -n 10`. Stage 1 =
`COMPLETE` hanya setelah merge + CI main hijau + APK rilis terverifikasi.
