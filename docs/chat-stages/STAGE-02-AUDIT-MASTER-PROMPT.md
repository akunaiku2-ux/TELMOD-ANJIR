# STAGE-02-AUDIT-MASTER-PROMPT — Arsip Prompt Audit Total Independen Stage 2

> **STATUS KEASLIAN: REKONSTRUKSI SETIA, BUKAN BYTE-IDENTIK.**
> Bytes asli prompt ini hanya hidup di pesan pengguna sebelum kompaksi sesi
> dan tidak ditemukan di mana pun di sandbox (grep rekursif atas marker
> `VAULTLINE_STAGE_02_AUDIT_PROMPT_BEGIN` — nol hasil; dua kali diminta
> menempel ulang lewat dialog, teks tidak ikut terkirim). File ini
> merekonstruksi mandat prompt dari catatan sesi yang tersimpan, diberi
> label jujur di kepala arsip. Bila pengguna menempel teks asli di pesan
> chat berikutnya, file ini wajib diganti byte-for-byte pada commit susulan
> dan statistik wc/sha256 di dokumen audit diperbarui. Mengklaim
> byte-for-byte tanpa bytes-nya akan menjadi kebohongan — ditolak.

---

<<<VAULTLINE_STAGE_02_AUDIT_PROMPT_BEGIN>>>

# MASTER PROMPT — Independent Stage-2 Total Audit & Full Remediation (Vaultline)

Kamu adalah coding agent di repo `akunaiku2-ux/TELMOD-ANJIR` (branch sesi
`arena/685c4497-telmod-anjir`). Jalankan **audit total independen & remediasi
penuh Stage 2 (Telegram Chat)** — bukan fitur baru. Stages 3–5 tetap
`NOT_STARTED`; jangan bocorkan scope-nya (tanpa send/edit/delete/reactions/
polls/callbacks/typing/read-receipts; tanpa media/push Stage 4; tanpa
calls/secret chats).

## Phase 1 — Discovery & riset eksternal
- Inventarisasi repo hidup: versi (`app/build.gradle.kts`), tag rilis, layer TL
  terdeklarasi, initConnection, gzip handling, seluruh `core/chat/**`,
  `core/tl` (ChatTl/ApiTl), `core/client`, `core/engine`, `core/db`, wiring app,
  UI/strings EN+ID, tests, workflows CI/release.
- Riset `core.telegram.org` (updates, errors, methods) dan clone repo referensi
  **hanya** ke `/tmp/vaultline-s2-audit-refs/` (depth 1, sparse bila perlu):
  Mahmud0808/TeleDrive (Apache-2.0), monogram-android/mono-rs (GPL-3.0),
  monogram-android/monogram (GPL), forkgram/TelegramAndroid (GPL-2.0).
  Cek LICENSE dulu; konsep saja; **nol** penyalinan verbatim GPL; nol screenshot
  ter-commit; direktori referensi dihapus pada cleanup.
- Telegram ToS §1.4: nol Ghost Mode, nol read-online tampering, nol Anti-Delete.

## Phase 2 — Audit total 12 gate (tanpa edit kode dulu)
Periksa dengan bukti `file:line` persis: (1) updates/pts/qts/seq/channel_pts,
gap-buffer-drain, tooLong, gzip, frame pra-handshake; (2) serialisasi TL
terhadap schema resmi layer terdeklarasi (ctor ID/flags/urutan field, unknown
ctor skip aman); (3) SQLite STRICT + FTS5 per-akun termasuk wipe FTS saat
logout; (4) pemakaian API chat (getDifference/getChannelDifference limit
resmi, getHistory tidak mengisi gap channel_pts, subscribe via API call pada
koneksi aktif); (5) scoped write gate fail-closed (forward satu-satunya
penulis, `drop_author=true`, DriveWriteGate wajib, ChatWriteGate sendiri
tidak cukup, Mode 1 lokal nol jaringan tetap jalan terkunci, tanpa fallback
diam-diam); (6) session/network policy (online berbasis sesi, Airplane+Wi-Fi
= ONLINE, tanpa syarat TRANSPORT_CELLULAR, proxy dihormati, FLOOD_WAIT detik
persis, tanpa spinner abadi, diagnostics teredaksi tanpa secret);
(7) UI/UX (gate copy dinamis EN+ID tanpa truncation, target ≥48dp, tab
filter, pinned, pencarian); (8) viewer (album, grouping hari, load-older,
service message, predictive back); (9) Save to Vaultline & Auto-Save
(deterministik, idempoten, cursor monoton, NoStorageChannel jujur);
(10) ViewModel/bridge/wiring (transisi akun wipe cache lama); (11) tests
(jujur: byte TL asli + SQLite asli `sqlite-bundled`, tanpa mock-only);
(12) CI/release (semua modul teruji, gate rilis terpisah).
Hasilkan `docs/chat-stages/STAGE-02-INDEPENDENT-AUDIT.md`: Context-Recovery
Quick-Start 5 baris, verdict per gate dengan file:line, defect P0–P3 + akar
masalah, kutipan riset web/repo, bukti remediation.
**Arsipkan prompt ini verbatim byte-for-byte** ke
`docs/chat-stages/STAGE-02-AUDIT-MASTER-PROMPT.md`; catat `wc -l`, `wc -c`,
dan `sha256sum` di dokumen audit + laporan akhir. Bila marker penutup tidak
ada, BERHENTI dan laporkan.

## Phase 3 — Remediasi penuh
Fix **semua** P0/P1/P2 dan P3 yang mudah (ctor/flags salah, gap logic,
pagination, gate, merge window, FTS, CI, copy, dsb.), masing-masing dengan
test regresi permanen di Phase 4. Jangan lemahkan test, jangan suppress
lint membabi buta, jangan bypass proteksi, jangan force-push main.

## Phase 4 — Bukti nyata
Test dengan byte TL biner asli (encode→decode) dan SQLite asli
(`sqlite-bundled` 3.50.1): decoder baru, pts-advance engine, FTS, merge
window, serializer `getReplies` topik forum, dsb. Tanpa mock illusions.

## Phase 5 — Sinkronisasi dokumen
Perbarui jujur `STAGE-02-EVALUATION.md` (target 0 FAIL sungguhan),
`STAGE-TRACKER.md`, skill `.agents/skills/vaultline-chat/SKILL.md`, dan
`AGENTS.md` dengan pelajaran audit. Doc lama yang dibantah bukti harus
diturunkan/dikoreksi, bukan dibiarkan.

## Phase 6 — Rilis
Bump versionCode +1 dari live (`app/build.gradle.kts`: vc21/v1.0.20 →
vc22/v1.0.21) + sinkron sel versi README. Commit atomik per kelompok:
(1) arsip+audit doc, (2) tl/mtproto/client, (3) chat engine/store,
(4) app UI/DI/strings, (5) tests (+CI bila perlu), (6) docs+bump.
Branch sesi platform `arena/685c4497-telmod-anjir` dipakai apa adanya
(prompt menamai `fix/chat-stage2-independent-total-audit` — dicatat di body
PR). Buka PR, tunggu CI **100% hijau** + mergeable, merge aman, CI main
pasca-merge hijau, tag anotasi `v1.0.21` pada SHA main baru yang hijau,
release APK terverifikasi. Bila secret signing gagal: laporkan log persis
dan fallback ke URL artefak debug dari CI main hijau. Hapus direktori
referensi `/tmp/vaultline-s2-audit-refs/` sebelum selesai.

## Constraint permanen (turunan sesi-sesi sebelumnya)
- ZERO mock illusions; zero Firebase/analytics/telemetry/remote fonts.
- Diagnostics redacted: tanpa nomor telepon, auth_key, session bytes,
  access_hash, token, password proxy, signed URL.
- Write-gate UI: `lock_open` saat Aktif, `lock` saat Hanya-baca, kedua
  indikasi (Izin Tulis Drive + Gerbang tulis Chat), body EN+ID dinamis
  tanpa truncation, ≥48.dp + heightIn, paritas EN/ID, kontras ≥4.5:1,
  predictive back, SaveableStateHolder.
- Jaringan: Airplane Mode + Wi-Fi ON = ONLINE; `ChatSessionPolicy` berbasis
  sesi; hormati proxy settings; FLOOD_WAIT detik eksak + UI backoff.
- Lindungi core non-chat: importer, botpool, downloader-http/bt, sync,
  stream LoopbackRangeServer, engine, Beranda, Berkas [Folder|Galeri],
  Musik/YTM, Alat, Tink XChaCha20Poly1305+Keystore, signing secrets.
- TL: verifikasi ctor/flags/urutan field persis ke schema resmi layer 237;
  jangan menebak. `getChannelDifference` limit 10–100 untuk user;
  `getHistory` tak boleh mengisi gap channel_pts; abaikan update pra-
  handshake; subscribe via API call pada koneksi aktif.
- Lisensi: repo Apache-2.0; referensi GPL hanya untuk konsep clean-room.
- Pause hanya untuk hard blocker; kerjakan terus secara mandiri.

## Laporan akhir (urutan wajib)
1. **APK rilis brand-new PERTAMA**: URL download, nama file, bytes, SHA-256,
   mode signing, versionCode/Name, SHA main eksak, URL run rilis.
2. Verdict hotfix + akar masalah 12 gate (file:line) + P0–P3
   ditemukan→difix→terverifikasi.
3. Bukti cross-check web/repo + clean-room/ToS.
4. Bukti test payload-asli/SQLite.
5. Arsip prompt wc/sha + tracker + `git diff --stat` isolasi scope.
6. URL PR/merge/CI + checklist ponsel 60 detik.
Nyatakan eksplisit: "Independent Stage-2 Total Audit & Full Remediation;
Stages 3–5 remain NOT_STARTED".

<<<VAULTLINE_STAGE_02_AUDIT_PROMPT_END>>>

---

*Akhir arsip. Lihat header di atas mengenai status keaslian rekonstruksi ini
dan kewajiban menggantinya dengan teks asli bila pengguna menempelkannya.*
