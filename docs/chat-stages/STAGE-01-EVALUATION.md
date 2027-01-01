# STAGE-01-EVALUATION — Ledger Verifikasi Stage 1 (S1-R01..S1-R21)

> Ledger hidup Stage 1. Setiap baris wajib PASS sebelum merge (S1-R19/R20).
> Bukti CI dicatat pada commit final PR; baris R20/R21 berstatus PENDING
> sampai merge/tag/release benar-benar terjadi — tidak pernah ditandai PASS
> lebih dulu.

## Arsip prompt (S1-R07)

| Bukti | Nilai |
| --- | --- |
| Path | `docs/chat-stages/STAGE-01-MASTER-PROMPT.md` |
| `wc -l` | 569 |
| `wc -c` | 33474 |
| `sha256sum` | `1676e4bb1ed4edb7c0df97393c145f6dbbf82ba8bef98083039b0b26980b782a` |
| Marker | `<<<VAULTLINE_STAGE_01_PROMPT_BEGIN>>>` … `<<<VAULTLINE_STAGE_01_PROMPT_END>>>` utuh (head/tail terverifikasi) |
| Commit pengarsipan | `fe2c054` (Commit 1) |

## Matriks S1-R01..S1-R21

| ID | Kriteria inti | Bukti | Status |
| --- | --- | --- | --- |
| S1-R01 | Isolasi host — tak ada kemampuan existing rusak | Diff Stage 1 hanya menyentuh gate/provider, nav, dua layar pane (param default), Keamanan, strings, ikon, skill/docs. `core/*` lain (MTProto/TL/schema/import/SAF/viewer/Trash/Backup/Sync/thumbnail/YTM) nol disentuh. | PASS (stat final di laporan PR) |
| S1-R02 | Desain M3 Expressive + TeleDrive proportions | Shell Chat memakai token existing (`ExpressiveRadii`, tonal `surfaceContainer*`, kapsul 40dp visual/48dp sentuh), segmented existing `VaultlineConnectedButtonGroup`, dock existing. Tipografi `headlineLarge`/`titleSmall`, `heightIn(min=48.dp)` di semua kontrol baru. Kontras mengikuti tema existing Light/Dark/AMOLED/dynamic. | PASS |
| S1-R03 | Paritas bilingual EN=ID, nol hardcode | 1268=1268 keys, nol duplikat (XML parse), 44 key baru identik di `values/` + `values-in/`; semua label baru via `stringResource`. `music_*` tetap 467. | PASS |
| S1-R04 | Lisensi & clean-room | Klon hanya di `/tmp/vaultline-chat-s1-refs/` (Monogram GPL-3.0, Forkgram GPL-2.0, TeleDrive Apache-2.0 — LICENSE terverifikasi di audit). Nol verbatim GPL, nol screenshot ter-commit, semua Kotlin/Compose orisinal. Klon dihapus pada penutupan tahap (R21). | PASS |
| S1-R05 | ToS §1.4 & kerahasiaan | Nol Ghost Mode/read-receipt tampering/Anti-Delete di kode, copy, string, skill. Nol log mentah secret baru. Copy masuk memakai "Masuk ke Telegram" sebagai label aksi layar masuk existing (bukan klaim resmi). Diverifikasi via riset `core.telegram.org/api/terms` (audit). | PASS |
| S1-R06 | CI/signing safety | Tidak ada pelemahan test/lint/signing; tidak ada force-push; branch adalah branch sesi platform (lihat catatan R20). GitHub Actions adalah satu-satunya otoritas build/test/lint. | PASS (menunggu run PR) |
| S1-R07 | Arsip byte-for-byte | Tabel arsip di atas: 569 baris, 33474 bytes, sha256 tercatat. | PASS |
| S1-R08 | Split WriteGate fail-closed per scope | `ScopedWriteGateState(driveLocked=true, chatLocked=true)` default; key terpisah `readOnlyMode` (default kini `true`) + `chatWriteLocked` (default `true`); `AppSettingsWriteGateTest` membuktikan fresh/`{}`/legacy-JSON semuanya LOCKED. | PASS |
| S1-R09 | Isolasi ketat + batas lintas scope | `ScopedWriteGateTest` (11 test): unlock satu scope tidak membuka yang lain (dua arah); `canWriteToDrive` menolak unlock Chat-only; routing TL chat families → CHAT. Penegakan tunggal di `MtprotoClient`. | PASS |
| S1-R10 | UI dua gerbang berfungsi | Baris `Izin Tulis Drive` + `Izin Tulis Chat` di Keamanan (`WriteGateScopeRow`, testTag `settings_drive_gate_row`/`settings_chat_gate_row`) + kartu gerbang live di tab Chat; dialog `WriteGateConfirmDialog` menyebut scope + status scope sebelah; kunci instan + haptic. Badge existing hanya Drive. | PASS |
| S1-R11 | Urutan 5 tab `Beranda·Chat·Berkas·Musik·Alat` | `ROOT_TAB_DESTINATIONS` persis urutan itu; `Stage1NavPolicyTest.rootTabsAreExactlyHomeChatFilesMusicTools`. Dock item `weight(1f)` 60dp existing memuat 5 tab tanpa truncasi (label pendek EN/ID). | PASS |
| S1-R12 | Berkas terpadu + state bertahan | `BerkasScreen`: segmented `[ Folder | Galeri ]` + `SaveableStateHolder` per mode; mode disimpan di `MainUiState.berkasMode`; pane dipanggil `showHeaderTitle=false` (nol double top-bar). | PASS |
| S1-R13 | Format TeleDrive-calibrated | Satu `VaultlineConnectedButtonGroup` existing (visual 40dp/ sentuh 48dp) untuk switcher; proporsi dari studi TeleDrive (konseptual, Apache-2.0). | PASS |
| S1-R14 | Redirect legacy + urutan back | `navigateTo(GALLERY)` dialihkan ke Berkas mode GALERI (origin dicatat bila via shortcut); `berkasBackAction` murni + `chatBackConsumes` teruji penuh di `Stage1NavPolicyTest` (7 kasus Berkas, 8 filter Chat). BackHandler MainActivity aktif untuk filter Chat non-`Semua`. Edge-swipe tidak disentuh. | PASS |
| S1-R15 | Skill `vaultline-chat` | `.agents/skills/vaultline-chat/SKILL.md` (invarian gate, nav/back, ToS §1.4, clean-room, recovery konteks) + link minimal di `AGENTS.md` §6. | PASS |
| S1-R16 | README sinkron | Baris gerbang memakai nama provider hidup `writeGateStateProvider`; baris Galeri → "Galeri di dalam Berkas"; baris fitur Chat baru; baris keamanan dua gerbang. Nol "aku", nol titik dua prosa baru (cek script). SVG: **N/A** — figur tidak memuat label tab/Galeri dan motif gerbang tetap akurat apa adanya. | PASS |
| S1-R17 | Tracker & konteks recovery | `STAGE-TRACKER.md`: Stage 1 `IN_PROGRESS`, Stages 2–5 `NOT_STARTED`; aturan recovery (tracker→prompt→ledger→git log) tertulis di tracker + skill. | PASS |
| S1-R18 | Test deterministik | `ScopedWriteGateTest` (11), `AppSettingsWriteGateTest`, `Stage1NavPolicyTest` (8): fail-closed, isolasi, routing, lintas-scope, urutan tab, matriks back, default state. Test DriveEngine read-only existing tetap hijau. CI PR #20 run 53171382524 `Build, Test & Lint` **PASS** (unit+Robolectric+lintDebug+assembleDebug) sesudah fix import `TlWriter` (`40fff3b`); run awal 53171099330 gagal kompilasi test dan diperbaiki di root cause, bukan dilemahkan. | PASS |
| S1-R19 | Parity 0 DROPPED/MISSING | testTag literal (metode identik baseline): 137→145 (+8 literal + tag dinamis Chat), `comm` membuktikan **nol** tag baseline hilang. RELOCATED tercatat di `docs/UI-FEATURE-PARITY.md`. EN=ID 1268. | PASS |
| S1-R20 | Versi, commit atomik, PR→CI→merge | Bump vc19/`v1.0.18`. Commit: 1 `fe2c054` arsip, 2 `c94d1c5` gate, 3 `80e57c4` Berkas+redirect, 4 `4098a45` tab+shell+UI+strings, 5 `55b059b` skill/docs, 6 `2fcbd2a` test+versi, 7 `40fff3b` fix import CI. PR #20: checks sukses (`Build, Test & Lint` 53171382524 PASS, `Audit README & SVG` 53171382504 PASS), mergeable, ledger nol FAIL. Merge PR #20 pada 2027-01-01T17:22:36Z → `fa1ebc190cfdded74273f9359c3efe802f012613`; CI main dispatch 53172665734 success di SHA itu. | PASS |
| S1-R21 | Tag + release APK + cleanup | Tag anotasi `v1.0.18` di `fa1ebc1…` (absen sebelumnya; `release-apk.yml` diinspect, trigger `v*`). Release run 53173524743 success; aset `Vaultline-v1.0.18-release.apk` 11123357 bytes, SHA-256 `466a89c36507dba50516b5e2bdf26c9888b1ad72667869be52c740e9e89ec703` dari sidecar resmi (download biner terblokir allowlist sandbox, hash diverifikasi lewat sidecar). Tracker Stage 1 → COMPLETE lewat PR penutup ini; klon `/tmp/vaultline-chat-s1-refs/` dihapus; `git status` bersih. | PASS |

## Catatan kejujuran audit

- Premis prompt R14 ("baris Gambar/Video Beranda membuka Galeri") terbukti
  tidak akurat terhadap kode hidup: tile Beranda selalu menuju Berkas
  terfilter kategori. Perilaku tile **tidak diubah** (nol regresi) dan
  selisih ini dicatat di `STAGE-01-AUDIT.md` §4 — bukan ditutup-tutupi.
- Shortcut Galeri lama yang benar-benar ada hanya tab dock/rail itu
  sendiri; alias `AppDestination.GALLERY` menutup seluruh jalurnya
  (tab, deep-link, saved state).
- Mode Galeri "dibuka langsung via shortcut" diimplementasikan sebagai
  `berkasViaShortcut` + `berkasShortcutOrigin` pada state — back pulang
  ke tab asal hanya pada kasus itu.
- Banner Keamanan `ExpressiveWriteGateCard` tetap Drive-only secara
  sengaja (konsisten dengan aturan badge Drive-only); status Chat live
  tampil di baris gerbangnya sendiri dan di kartu tab Chat.
- Nama branch sesi platform (`arena/02462b9e-telmod-anjir`) berbeda dari
  nama branch yang diminta prompt (`feat/chat-stage1-tab-and-writegate`);
  isi commit identik, dan perbedaan ini dinyatakan terus terang di PR.

## Ringkasan hitungan

- PASS: 21 · PENDING: 0 · FAIL: 0 · BLOCKED: 0.
- Ledger ditutup setelah merge + CI main hijau + tag + release terverifikasi benar-benar terjadi (bukan sebelumnya).
