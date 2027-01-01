# UI Audit Matrix — Overhaul Precision Utility

Dibuat 2026-12-31 sebagai peta Fase 3 misi overhaul. "Kontrak" = ViewModel/state/callback/
testTag yang **tidak boleh berubah** (guardrail zero-regression). Kolom cacat berbasis
pengukuran kode (radius besar ≥16dp, hex, brush) + baca kode pada sesi audit UI sebelumnya
(`docs/UI-TOTAL-AUDIT.md`). Arketipe: **Tablo Dashboard**, **Precision List / Adaptive
Classic**, **Status Panel**, **Content-First Media/Viewer**, **Precision Form/Settings**.

## Matriks layar

| Layar (file) | Peran | Arketipe | Kontrak yang dijaga | Cacat terukur / UX saat ini | Rencana overhaul | Risiko string EN/ID |
|---|---|---|---|---|---|---|
| `MainActivity.kt` (shell) | Entry, edge-to-edge, nav, lock gate | — (chrome) | Intent filter, BackHandler, biometric gate (F-01), semua testTag | Shell sehat; indikator write-gate tidak ada (state tidak terekspos core) | Wave 1: verifikasi insets/predictive back; **tidak** memasang banner write-gate palsu | Rendah |
| `HomeScreen.kt` (986 baris) | Beranda: metrik katalog, continue watching, recent | Tablo Dashboard | `refreshHome`, `onOpenFile`, navigasi | 6 radius besar; hero expressive (pengecualian media disengaja) | Wave 1/3: metrik memakai token `tnum`; hero dipertahankan | Rendah |
| `TransfersScreen.kt` (896) | Hub transfer + kartu job/HTTP/torrent | **Tablo Dashboard (flagship)** | Callback pause/resume/cancel/retry per lane, `testTag` tab & tombol, sheet file torrent | Progress bergelombang dekoratif; strip metrik tanpa kecepatan agregat; tanpa sparkline; chip protokol belum ada; list di dalam Column non-lazy | Wave 2: strip kecepatan ↓/↑ agregat (data nyata `speedBytesPerSecond`/`speedBytesPerSec`), `VaultSpeedSparkline`, `VaultProgressBar` lambda ganti wavy di 3 kartu, `VaultProtocolChip` HTTP/BT/TG, metrik token `tnum` | Sedang — label kecepatan baru wajib EN+ID; satuan `B/s` universal |
| `FilesScreen.kt` (926) | Katalog file: grid/list, filter, sort, multi-select | Precision List / Adaptive Classic | `selectedIds`, `sortSpec`, quick mode, `SaveableStateProvider` per folder | 6 radius besar; metadata sudah mono `tnum` | Wave 3: adopsi `VaultRadii.md` pada baris panel utilitas baru; seleksi & scroll state tidak diubah | Rendah |
| `GalleryScreen.kt` (533) | Galeri foto/video tergrup hari | Content-First + List | Paging VM, filter, mode grid/list | Sudah diperbaiki di audit UI (U-01..U-03); radius aman | Wave 5: verifikasi saja; tanpa perubahan perilaku | Nihil |
| `MusicScreen.kt` + `MusicPlayerSheet/Panels` | Musik: library, player sheet, lirik, queue | Content-First Media | Mesin playback, scrubber (sudah benar), semua testTag pemutar | Permukaan imersif disengaja (Apple-Music style dari pass sebelumnya); bukan permukaan utilitas | Wave 5: **tidak** dirombak; hanya konsistensi token bila trivial | Tinggi bila disentuh — dihindari |
| `InAppMediaPlayer.kt` | Pemutar video in-app (+native engine) | Content-First Media | Seek, retry, switch engine, save position | 1 hex (scrim), 2 brush (scrim media — sah), scrub bug sudah diperbaiki (U-04) | Wave 5: verifikasi chrome; scrim dibiarkan terdokumentasi | Nihil |
| `InAppImageViewer.kt` | Zoom gambar | Content-First | Gesture zoom/pan | 2 brush (latar viewer) | Verifikasi; tanpa perubahan | Nihil |
| `InAppPdfViewer.kt` | Render PDF | Content-First | `PdfRenderLock`, paging | 1 hex, 2 brush | Verifikasi chrome | Nihil |
| `InAppTextViewer.kt` | Teks/CSV/markdown + edit | Content-First | Save callback, guard discard (U-06) | Mono sudah benar | Wave 5: `codeMono` token = `MonoCodeStyle` existing; tanpa perubahan perilaku | Nihil |
| `InAppArchiveAndDocPreview.kt` | Preview arsip/dokumen | Content-First | Batas ukuran baca | 4 radius besar pada panel info | Wave 5: panel info → `VaultRadii.md` bila trivial | Rendah |
| `AuthScreen.kt` (758) | Login Telegram (OTP/QR/2FA) | Precision Form | Alur auth, password non-saveable (benar) | 8 radius besar pada kartu form | Wave 6: kartu form → radius `lg` token bila trivial; **alur auth tidak disentuh** | Rendah |
| `BotsAndChannelsScreens.kt` (1121) | Akun, bot pool, channel scan | Status Panel | Health bot, scan callbacks | 5 radius besar; status warna-warni berisiko (GPUI: badge netral dulu) | Wave 4: panel `1.dp` + `VaultStatusBadge` netral untuk klasifikasi, semantik hanya untuk state nyata (rate-limited/offline/error) | Sedang |
| `SyncBackupTrashScreens.kt` (857) | Sync, backup rules, trash | Status Panel + List | Merger/tombstone (core), restore/purge callbacks | 5 radius besar; trash destruktif belum dibedakan visual | Wave 3/4: zonasi destruktif trash (ikon/label, bukan warna saja) + konfirmasi bernama objek | Sedang |
| `ImporterScreen.kt` (630) | Import teldrive CSV/JSONL/PostgreSQL | Precision Form / Status | Parser core, redaksi rahasia, read-only PG | 4 radius besar; connection string mono sudah | Wave 4: indikator langkah + `codeMono` untuk path/URI termasker; dry-run/read-only cue eksplisit | Sedang |
| `CleanerSettingsDiagnosticsScreens.kt` (1664) | Settings, cleaner, diagnostik, note editor | Precision Form/Settings | Biometric gate (F-01), note dirty guard (U-05), semua toggle callback | 12 radius besar; 4 brush — **wajib inspeksi** (diduga pratinjau palet; gradien dekoratif dilarang) | Wave 6: grup preferensi dalam `VaultPanel` radius `md`; seksi bahaya terzonasi; brush dekoratif dihapus bila ditemukan | Sedang |
| `ExtensionsScreens.kt` (1350) | Proksi, download manager, tools ekstensi | Status Panel / Form | Callback HTTP/BT/proxy | 11 radius besar | Wave 4/6: adopsi panel+token bertahap, tanpa ubah perilaku | Sedang |
| `MusicToolsScreens`→`MusicToolsScreen.kt` (736) | Tools musik | Status Panel | Tool callbacks | Radius aman | Verifikasi; token bila trivial | Rendah |
| `ToolsHubScreen.kt` (416) | Hub tools | Precision List | Navigasi | Bersih terukur | Verifikasi | Nihil |
| Komponen `Components.kt`/`ExpressiveComponents.kt` | Panel grup, badge, empty state, segmented, progress bergelombang | — | Dipakai luas; jangan rename/hapus | `VaultlineWavyLinearProgressIndicator` dekoratif (wave animasi) di jalur transfer | Wave 2: jalur transfer pindah ke `VaultProgressBar`; komponen wavy **dibiarkan** (mungkin dipakai tempat lain) — grep pemakaian dulu | Nihil |
| `DiskThumbnail.kt` + `ThumbnailPipeline.kt` | Thumbnail cache-first | — | Kontrak cache (F-06) | Terverifikasi bersih (U-07) | Tanpa perubahan | Nihil |

## Cacat lintas layar (terukur)

- Radius ≥16dp: Auth 8, CleanerSettings 12, Extensions 11, Home 6, Files 6, Bots 5,
  Sync/Trash 5, Importer 4, ArchivePreview 4 — permukaan utilitas belum bertoken presisi.
- Hex di luar tema: nyaris nol (MediaPlayer 1, PdfViewer 1 — keduanya scrim media, sah).
- Brush: CleanerSettings 4 (inspeksi Wave 6), viewer media 2+2 (scrim — sah, konten).
- Shadow ≥4dp: **nol** di semua layar. Gradien ungu→pink dekoratif: **nol ditemukan**
  (palet `TROPICAL_DUSK` adalah swatch aksen pengguna, bukan gradien dekoratif).
- String: paritas EN/ID sempurna 1207/1207 — semua string baru wajib pasangan.
- Write-gate: komponen disiapkan, pemasangan persisten **ditolak** sampai core
  mengekspos state (engine saat ini `readOnlyProvider = { false }` permanen).

## Urutan eksekusi (gelombang)

1. **Fondasi** — `VaultTokens` (spacing/radii/elevation/metrik) + warna semantik
   write-gate/sumber + `PrecisionComponents` (panel, metric tile, sparkline, progress
   lambda, protocol chip, write-gate banner, state kosong/error/loading tipis).
2. **Wave 1** — shell: verifikasi insets, Theme root, tanpa banner palsu.
3. **Wave 2** — Transfers flagship Tablo.
4. **Wave 3** — Files/Trash presisi list.
5. **Wave 4** — Bots/Accounts, Sync/Backup, Importer status panel.
6. **Wave 5** — viewer media: verifikasi chrome, token panel info arsip.
7. **Wave 6** — Settings grouping + zonasi bahaya + inspeksi brush.
8. **Wave 7** — paritas string, audit mandiri Fase 6, purge aman (nol penghapusan
   komponen publik berisiko).

## Status implementasi (2026-12-31, commit `af9cca1` + verifikasi CI)

- **Fondasi selesai**: `VaultTokens.kt` (spacing/radii/elevation/metrik `tnum`/nada
  semantik) + `PrecisionComponents.kt` (VaultPanel, VaultMetricTile, VaultSpeedSparkline,
  VaultProgressBar lambda, VaultProtocolChip, VaultWriteGateBanner, state tipis).
- **Wave 2 (Transfers/Tablo) selesai**: strip kecepatan agregat dari field engine nyata,
  sparkline riwayat sampel, progress lambda menggantikan indikator bergelombang di ketiga
  kartu, chip HTTP/BT/TG, teks kecepatan+ETA. Lane BT tidak punya field speed di model —
  tidak dikarang.
- **Wave 3 selesai**: Trash zonasi destruktif (badge error + tanggal trashedAtMs nyata);
  Files memakai token radius (menu `sheet`, tile grid `card`, field dialog `control`).
- **Wave 4 selesai (tokenisasi panel)**: Bots/Channels, Importer, Sync/Backup, Extensions
  memakai `VaultRadii.card/control/sheet`; panel tidak ditulis ulang strukturnya.
- **Wave 5 selesai (verifikasi + token)**: panel info arsip `card`; dua hex viewer
  menjadi token theme (`MediaPosterCanvas`, `PdfViewerCanvas`); chrome media lain
  dipertahankan sebagai pengecualian konten terdokumentasi.
- **Wave 6 selesai**: Settings memakai token radius; dua `Brush.linearGradient` pratinjau
  palet diganti blok solid tegas; import Brush dihapus.
- **Wave 7 selesai**: paritas string terverifikasi ulang **1217 = 1217**; nol testTag
  terhapus di diff; `git diff core/` sejak baseline `c8ee7b6` **kosong**.
- **Sengaja tidak dikerjakan** (dengan alasan): banner write-gate persisten (core belum
  mengekspos state — komponen disiapkan, pemasangan palsu ditolak); perombakan permukaan
  musik (risiko regresi playback, di luar permukaan utilitas); rail/split-pane Classic
  penuh (fondasi `widthIn(max)` sudah ada; pekerjaan lanjutan); migrasi list Transfers
  Column→LazyColumn (konflik nested-scroll di Home; dicatat sebagai utang performa).
- **Pengecualian anti-slop tersisa** (semuanya media/overlay terapung, bukan utilitas):
  hex & 1 gradien di `music/*`, shadow 4–6dp pada FAB/menu existing, 6 radius hero di
  HomeScreen, 3 radius poster/error di pemutar video.
