# STAGE-TRACKER — Telegram Chat Client (5 Stages)

> Bookmark roadmap singkat. Tanpa spesifikasi teknis untuk stage berikutnya —
> detail tiap stage hanya hidup di prompt stage-nya masing-masing.
> **Misi chat client Telegram secara keseluruhan BELUM selesai.**
> Stages 2–5 masih `NOT_STARTED` dan hanya dikerjakan lewat prompt stage khusus.

## Status per stage

| Stage | Scope (judul prompt) | Status |
| --- | --- | --- |
| Stage 1 | Scoped `WriteGate` split + 5-tab layout (`Beranda · Chat · Berkas [Folder \| Galeri] · Musik · Alat`) + honest Stage-1 `Chat` shell | `IN_PROGRESS` |
| Stage 2 | (sesuai prompt Stage 2 — belum dibuka) | `NOT_STARTED` |
| Stage 3 | (sesuai prompt Stage 3 — belum dibuka) | `NOT_STARTED` |
| Stage 4 | (sesuai prompt Stage 4 — belum dibuka) | `NOT_STARTED` |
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
- PR: _(diisi saat PR dibuka)_
- Merge commit SHA: _(diisi setelah merge)_
- CI run (PR): _(diisi setelah hijau)_
- Post-merge main CI: _(diisi setelah merge)_
- Release tag: _(direncanakan `v1.0.18`, diisi setelah rilis)_
- APK: _(diisi setelah `release-apk.yml` selesai)_

## Aturan pemulihan konteks

Sesi AI baru: baca `STAGE-TRACKER.md` ini → `STAGE-01-MASTER-PROMPT.md` →
`STAGE-01-EVALUATION.md`, lalu `git status` + `git log -n 10`. Stage 1 =
`COMPLETE` hanya setelah merge + CI main hijau + APK rilis terverifikasi.
