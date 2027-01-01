# UI/UX Audit Report — Vaultline (Total, Evidence-Backed)

Tanggal: 2026-12-31 · Baseline ukur: `c8ee7b6` (pra-overhaul) & `46a5c3e` (`main`) ·
Keadaan diaudit: `4807c95` · Metode: baca kode penuh per layar + sapuan mekanis
terprogram + audit visual multimodal 10 gambar referensi (lihat `docs/DESIGN.md` §Visual).

## Ringkasan eksekutif

Overhaul Precision Utility sesi sebelumnya sudah menutup fondasi desain, Wave 2 Transfers,
tokenisasi panel utilitas, dan nol gradien/hex liar di permukaan utilitas. Audit ini
memverifikasi klaim itu dari kode (bukan dari pesan commit) dan menemukan sisanya:
**0 temuan P0**, dan gap yang tersisa didominasi keputusan arsitektur yang disengaja
(gerbang tulis tanpa state dari core, list Transfers non-lazy karena konflik nested-scroll,
pane list-detail yang belum dibangun, pengecualian permukaan media). Semua gap yang dapat
diperbaiki secara aman di lapisan UI diperbaiki pada sesi ini; sisanya tercatat eksplisit.

## Skor kepatuhan First Master Prompt (sebelum → sesudah sesi ini)

| # | Persyaratan | Sebelum | Sesudah | Bukti (file) |
|---|---|---|---|---|
| 1 | Branch overhaul khusus | PARTIAL | PARTIAL | Branch `ui/precision-utility-overhaul` tidak dapat dibuat — sesi Arena terkunci ke `arena/a6d18972-telmod-anjir` (PR #4). Didokumentasikan, bukan pelanggaran diam-diam |
| 2 | `core/*` & keamanan utuh | DONE | DONE | `git diff c8ee7b6..HEAD -- core/` kosong; WriteGate/Tink/SQLite tidak disentuh |
| 3 | Tanpa dependensi UI pihak ketiga | DONE | DONE | `gradle/libs.versions.toml` tidak berubah; clean-room native |
| 4 | `docs/DESIGN.md` lengkap (tabel referensi + visual + DO/DON'T) | PARTIAL | DONE | §Reference Audit Table, §Visual Reference Findings, §DO/DON'T di DESIGN.md |
| 5 | `docs/UI-AUDIT-MATRIX.md` semua layar | PARTIAL | PARTIAL | 19 layar + komponen ter-petakan; dialog/sheet individual belum per-baris (lihat §Temuan layar) |
| 6 | `.agents/skills/vaultline-ui/SKILL.md` | MISSING | DONE | File baru, frontmatter mengikuti konvensi `.agents/skills/` |
| 7 | `AGENTS.md` menautkan DESIGN + skill | DONE | DONE | §6 AGENTS.md (diperluas sesi ini) |
| 8 | Layer token lengkap (VaultColors local, VaultTypography, Radii/Shapes, Spacing, Motion, Elevation) | PARTIAL | DONE | `LocalVaultColors` terpasang di `VaultlineTheme`; alias `VaultTypography`/`VaultMotion` di `VaultTokens.kt` |
| 9 | Library komponen lengkap | PARTIAL | DONE* | Tambahan: VaultSectionHeader, VaultStatusBadge, VaultListRow, VaultButton suite, VaultIconButton, VaultFilterChip, VaultConfirmDialog, VaultSearchBar/TextField minimal. *VaultTopBar/VaultNavigationChrome/VaultModalSheet tetap PARTIAL by-design: wrapper M3 existing (`TopAppBar` per-layar, `DockedBottomNavBar`, `ModalBottomSheet`) sudah melayani; duplikasi wrapper dinilai slop |
| 10 | Wave 1 shell + rail adaptif + insets | DONE | DONE | Rail `maxWidth>=600.dp` sudah ada di `MainActivity.kt:795-888` sejak pass lama; predictive back via `AnimatedContent` transisi |
| 11 | Banner Read-Only/Write-Enabled | PARTIAL | PARTIAL | Komponen `VaultWriteGateBanner` ada + dipasang kontekstual di Settings. Banner persisten di shell **ditolak**: engine selalu `readOnlyProvider={false}` (`DriveEngine.kt:482`) — indikator keamanan yang mengarang state lebih berbahaya daripada absen |
| 12 | Wave 2 Transfers flagship | DONE | DONE | Strip kecepatan, sparkline, chip protokol; sesi ini menambah tab hitungan + filter Active/Queued/Errors + sparkline batang |
| 13 | Wave 3 Files/Trash/adaptive | PARTIAL | PARTIAL | Rail DONE; pane list-detail expanded belum ada (fondasi `widthIn(max=1000.dp)`); Trash zonasi destruktif DONE |
| 14 | Wave 4 Status Panels | DONE | DONE | Panel token `VaultRadii`; status semantik via `StatusPill`; secret termasker (core redactor) |
| 15 | Wave 5 Content-First | DONE | DONE | Viewer token kanvas; scrim media pengecualian terdokumentasi |
| 16 | Wave 6 Settings/danger zone | DONE | DONE | Grup token; konfirmasi cache/purge; banner gerbang sesi ini |
| 17 | Wave 7 paritas & cleanup | DONE | DONE | Paritas terprogram: testTag 250=250, VM 142=142, string 1217=1217, launcher 26=26, BackHandler 19=19 (vs `c8ee7b6` dan vs `main`); `TransferMetricTile` mati terhapus sesi lalu |
| 18 | Anti-slop (hex/gradien/shadow/buzzword) | DONE | DONE | Utilitas: 0 hex, 0 gradien dekoratif, 0 shadow ≥4dp. Pengecualian media/overlay tercatat di DESIGN.md §10 |
| 19 | Recomposition (key/contentType/fase) | PARTIAL | PARTIAL | Key stabil terverifikasi; `contentType` ditambah sesi ini; list Transfers tetap Column non-lazy (konflik nested-scroll di Home — lihat temuan P2-1) |
| 20 | Aksesibilitas | PARTIAL | PARTIAL | 0 IconButton tanpa label (sapuan mekanis); kontras token diklaim AA ≥5.5:1 untuk teks status; TalkBack/device tetap UNVERIFIED |

## Audit 12 dimensi — temuan

Severity: P0 Critical · P1 High · P2 Medium · P3 Polish. **P0: 0 temuan.**

### Visual Craft & Anti-Slop
- Hex di luar `ui/theme/`: **0** di screens/viewers/components (2 kanvas viewer kini token
  `MediaPosterCanvas`/`PdfViewerCanvas`). Tersisa hanya di `music/*` (permukaan media).
- Gradien dekoratif di utilitas: **0** (dua brush pratinjau palet Settings → blok solid).
- Shadow ≥4dp: hanya FAB/menu existing (`ExpressiveComponents.kt:503,578`) — overlay terapung yang diizinkan misi.
- Radius ≥16dp di utilitas: **0 tersisa**; tersisa di Home hero (6) & pemutar video (3) = pengecualian konten.

### Information Hierarchy & Scannability
- **P2** Tab filter Transfers tanpa hitungan (referensi BoltTorrent Tablo memakai "All 8 / Active 3"). → **Diperbaiki sesi ini** (hitungan ditempel ke label tab existing + tab baru).
- Angka live sudah `tnum` (`MonoNumericStyle` JetBrains Mono + `VaultMetric*`) di seluruh metrik transfer/katalog.

### Task Flow Friction & Discoverability
- Aksi transfer inline ≤3 ikon per kartu (Pause/Resume/Retry/Cancel) — eksplisit, sesuai referensi Classic (aksi inline pada baris terpilih). Tidak ada aksi yang dikubur.
- **P3** Confirm dialog generik "Are you sure?" ala shadcn ditolak (GPUI: namai objek+verb). `VaultConfirmDialog` sesi ini mewajibkan title dari pemanggil.

### Security & Safety UX
- **P2** Postur write-gate tidak terlihat di shell (state tidak terekspos core). Mitigasi sesi ini: banner kontekstual di Settings dengan framing jujur + komponen siap pasang.
- Secret masking Importer (redactor core) utuh; dialog purge Trash menyebut nama file (`dialog_purge_single_body`, %s) + peringatan imported-channel merah — sudah sesuai pola objek+verb.

### Real-Time Transfer UX
- Kecepatan/ETA/peers/verifying sudah tampil `tnum`; chip protokol HTTP/BT/TG (sesi lalu).
- **P2** Sparkline garis vs idiom referensi batang vertikal (kedua mode BoltTorrent). → **Diperbaiki sesi ini** (`VaultSpeedSparkline` kini batang, batang terakhir aksen).
- **P3** TorrentItem tidak mengekspos speed di model — strip kecepatan jujur hanya dari lane TG/HTTP.

### Adaptive Layout
- Rail expanded + docked bar compact: DONE sejak awal (`MainActivity.kt:795`).
- **P2** Pane list-detail untuk tablet belum ada; konten kini kolom terpusat `widthIn(max=1000.dp)`. Ditunda: perubahan layout besar berisiko tanpa perangkat uji.

### Mobile Touch & Edge-to-Edge
- Splash insets: `contentWindowInsets = WindowInsets.safeDrawing` + `consumeWindowInsets` (MainActivity). IME: `imePadding()` di editor teks/catatan.
- Target sentuh: sapuan sesi lalu menemukan kontrol utama ≥48dp (`heightIn(min=48.dp)` pada chip/tombol kartu).

### Bilingual EN/ID
- Paritas sempurna 1217=1217 (terverifikasi ulang sesi ini); nol string hilang di kedua baseline.
- **P3** Label tab baru (Active/Queued/Errors) ditambahkan berpasangan EN/ID; hitungan ditempel sebagai angka agar tidak menghitung kata.

### Empty/Loading/Error/Offline States
- Loading awal Files/Home/Gallery sudah diperbaiki sesi audit UI (U-03) dengan flag `*InitialLoading`.
- Error pemutar punya retry + ganti engine; error teks punya open-external.

### Accessibility & Outdoor Readability
- **P3** OutlineVariant terang (`DCE0E8` di atas `F5F6FA`) adalah border sangat tipis — di luar ruang dapat tak terlihat vs referensi 1px tegas. Token `borderSubtle` utilitas baru memakai `outlineVariant` yang sama demi konsistensi tema pengguna; risiko outdoor dicatat untuk QA perangkat (bukan diubah sepihak karena mengubah palet matte = keputusan DECISIONS #3).
- TalkBack: semua IconButton berlabel (0 pelanggaran mekanis); heading semantics via M3.

### Media/Gallery/Viewer UX
- Content-first terverifikasi: viewer gambar tanpa bingkai berlebih; PDF kanvas token; teks mono.
- **P3** Permukaan musik mempertahankan gradien sampul + hex chrome gelap — pengecualian media yang disadari (pass Apple-Music-style), bukan utilitas.

### Compose Performance
- **P2-1** `HomeTransfersHub` merender daftar dengan `Column`+`forEachIndexed` (bukan lazy) karena dipakai di dalam `LazyColumn` Home maupun Transfers — lazy bersarang akan crash. Dampak: antrean sangat besar mengomposisi semua kartu. Mitigasi yang benar (lazy dengan pengukuran tinggi) adalah refactor berisiko tanpa perangkat uji → ditunda eksplisit.
- `contentType` ditambah pada grid Files & item galeri sesi ini; key stabil sudah ada di semua lazy list utama.
- Progress/sparkline kini draw-phase (lambda) — sesuai pedoman android/skills.

## Temuan per layar (ringkas)

18 layar + viewer terverifikasi di `docs/UI-AUDIT-MATRIX.md`; dialog/sheet kunci:
`TorrentFilesBottomSheet` (Transfers), `FilePropertiesSheet`, dialog purge Trash,
dialog discard Note/Text editor (U-05/U-06 sesi lalu), menu sort Files — semuanya
PRESERVED dengan pemetaan di `docs/UI-FEATURE-PARITY.md`. Tidak ditemukan elemen yang hilang.

## Rencana remediasi (yang dieksekusi sesi ini)

| Temuan | Gelombang | Aksi | Status |
|---|---|---|---|
| Tab Transfers tanpa hitungan; filter Active/Queued/Errors absen | 2 | Hitungan pada label tab + 3 tab filter murni-UI | FIXED |
| Sparkline garis ≠ referensi batang | 2/6 | `VaultSpeedSparkline` digambar batang | FIXED |
| Postur write-gate tak terlihat | 1/6 | Banner kontekstual Settings (jujur) + komponen siap | FIXED (kontekstual) |
| `contentType` lazy belum ada | 6/8 | Files grid + Gallery items | FIXED |
| Library komponen belum lengkap (badge/header/surface/button/dialog) | 6 | Primitif baru sesi ini | FIXED |
| `LocalVaultColors` belum terpasang | 6 | Data class + provider di `VaultlineTheme` | FIXED |
| PR tanpa CI otomatis | 9 | Workflow `ci.yml` minimal (test+lint+assembleDebug) | FIXED |
| Postur outlineVariant outdoor | 7 | Dicatat untuk QA perangkat (keputusan palet) | DEFERRED w/ rationale |
| List Transfers non-lazy | — | Konflik nested-scroll; butuh refactor + uji perangkat | DEFERRED w/ rationale |
| Pane list-detail tablet | 3 | Rail sudah ada; pane penuh pekerjaan lanjutan | DEFERRED w/ rationale |

## Verifikasi akhir sesi 2 (2026-12-31)

Seluruh baris FIXED pada tabel remediasi di atas kini terimplementasi di kode:
`LocalVaultColors` terpasang di `VaultlineTheme`, suite `Vault*` lengkap di
`PrecisionComponents.kt` (sparkline kini batang vertikal), tab Transfers membawa
hitungan + filter Active/Queued/Errors murni-UI, banner gerbang tulis kontekstual
di Settings (tanpa banner shell persisten), `contentType` pada Files/Gallery,
dialog purge Trash memakai `VaultConfirmDialog`, dan workflow `ci.yml` memberi
check otomatis pada setiap pull request ke `main` (test + lint + assembleDebug)
tanpa menyentuh jalur release/signing/secrets. Gerbang merge diputuskan dari
status check pada HEAD PR terbaru — bukan dari klaim dokumen ini.
