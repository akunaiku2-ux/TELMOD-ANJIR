# STAGE-02-EVALUATION — Ledger Verifikasi Stage 2 (S2-R01..S2-R22)

> **Context-Recovery Quick-Start (5 baris):**
> 1. Baca `docs/chat-stages/STAGE-TRACKER.md` (status tahap + bukti).
> 2. Baca `docs/chat-stages/STAGE-02-MASTER-PROMPT.md` (prompt tahap ini).
> 3. Baca ledger ini — kerjakan hanya baris FAIL/BLOCKED tersisa.
> 4. Jalankan `git status` + `git log --oneline -10` untuk posisi branch.
> 5. Jangan sentuh Stage 3–5 sebelum Stage 2 COMPLETE di tracker.

> Ledger hidup Stage 2. Setiap baris wajib PASS sebelum merge (S2-R21).
> Baris hanya ditandai PASS setelah bukti nyata ada (file/line/test/CI);
> R20–R22 tetap PENDING sampai PR/merge/release benar-benar terjadi.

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
| S2-R01 | Stage-1 prerequisite verified on live base | PENDING | `STAGE-TRACKER.md` Stage 1 `COMPLETE`; audit §1 | — | Diverifikasi dari bukti repo (`80a7aa4`) sebelum edit |
| S2-R02 | Host isolation (no regression) | PENDING | Diff Stage 2 (final) | CI penuh | `core/db` schema katalog & YTM tidak disentuh |
| S2-R03 | Scoped WriteGate enforcement (locked OK for local; forward needs DRIVE) | PENDING | `core/chat` save/auto-save + `ScopedWriteGate` Stage 1 | Unit tests save/forward | ChatWriteGate-only ditolak fail-closed |
| S2-R04 | Clean-room license hygiene | PENDING | Audit §7; refs only in `/tmp/vaultline-chat-s2-refs/` | Grep diff final | LICENSE GPL-3.0/GPL-2.0 terverifikasi; nol verbatim |
| S2-R05 | ToS §1.4 + secret hygiene + FLOOD_WAIT | PENDING | Engine delete/edit reflection; `FloodWaitController` reuse | Engine tests | Nol Ghost/Anti-Delete; nol log mentah |
| S2-R06 | Design/EN-ID/CI integrity | PENDING | `docs/DESIGN.md` tokens; strings EN=ID | Lint + parity script | — |
| S2-R07 | No edits before Phase 1 complete | PENDING | Audit ini ditulis sebelum edit implementasi | Git history | Klon + riset TL selesai sebelum kode |
| S2-R08 | Minimal additive TL + mtproto update hook | PENDING | `core/tl/ChatTl.kt`; hook di DriveEngine | TL tests | Serializer lama tidak diubah |
| S2-R09 | Dedicated `core/chat` module + `ChatBridge` | PENDING | `settings.gradle.kts`, `core/chat/` | Compile CI | UI tidak menyentuh paket TL mentah |
| S2-R10 | Per-account SQLite STRICT/WAL/FTS5 schema | PENDING | `core/chat` schema DDL | Robolectric/JVM DB tests | File DB terpisah; katalog cloud utuh |
| S2-R11 | Durable pts/qts/seq/channel_pts engine + gap recovery | PENDING | `core/chat` engine | Engine unit tests (match/dup/gap/slice/tooLong/crash) | Satu transaksi per batch |
| S2-R12 | Dialogs, folders, categories, topics, offline-first | PENDING | Engine dialog sync + klasifikasi | Classification tests | 8 tab Plus + Telegram dialogFilters |
| S2-R13 | Live Chat tab (counts, saved scroll, favorite, rows) | PENDING | `app/.../ChatScreen.kt` (baru) | Compile/lint CI | Signed-out CTA jujur dipertahankan |
| S2-R14 | Read-only viewer (UTF-16 entities, prepend anchor, search, media cards) | PENDING | Viewer + entity mapper | Entity safety tests | Composer = footer baca-saja jujur (tanpa tombol kirim palsu) |
| S2-R15 | Save to Vaultline (indeks lokal + drop_author forward) | PENDING | Save engine + catalog mapping (audit §6) | Save tests (locked OK; chat-only denied) | 0 byte unduh/unggah untuk Mode 1 |
| S2-R16 | Opt-in Auto-Save rules | PENDING | Rules engine + UI | Auto-save tests | Default OFF; mode default indeks lokal; idempotent |
| S2-R17 | Skill + AGENTS + README sync | PENDING | `.agents/skills/vaultline-chat/SKILL.md`, `AGENTS.md`, `README.md` | readme-guard | Nol "aku"/titik dua prosa; SVG hanya bila diagram berubah |
| S2-R18 | Comprehensive deterministic tests | PENDING | `core/chat` tests + app tests | CI run hijau | Engine/FTS/isolation/entity/save/parity |
| S2-R19 | Verification & archival check | PENDING | Tabel arsip di atas; parity doc | Diff-stat final | 0 FAIL sebelum merge |
| S2-R20 | Version bump, atomic commits, PR | PENDING | `app/build.gradle.kts` vc20 | PR Stage 2 | PR menyebut "Stage 2 of 5 complete; Stages 3–5 NOT started" |
| S2-R21 | CI green → safe merge → post-merge main CI | PENDING | PR checks | Run URLs (diisi) | Merge hanya saat checks sukses + mergeable + 0 FAIL |
| S2-R22 | Release APK, tracker final, cleanup | PENDING | Tag `v1.0.19` (direncanakan) | Release run URL (diisi) | Refs `/tmp` dihapus; status bersih |

## Ringkasan hitungan

- PASS: 0 · FAIL: 0 · BLOCKED: 0 · PENDING: 22.
- Ledger hanya boleh mencapai 22 PASS setelah merge + tag + release
  terverifikasi benar-benar terjadi.
