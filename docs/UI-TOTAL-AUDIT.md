# UI TOTAL AUDIT — Pemutar, Galeri, Thumbnail & Fitur Lainnya

Tanggal: 2026-12-31 · Basis: `773c950` (branch `arena/a6d18972-telmod-anjir`, PR #4)
Cakupan: seluruh permukaan UI aplikasi — pemutar video (`InAppMediaPlayer`), pemutar musik
(`music/*`), galeri, thumbnail (`DiskThumbnail`/`ThumbnailPipeline`), viewer gambar/PDF/
teks/arsip, Files, Home, Transfers, Note Editor, Auth, Settings, navigasi/drawer/bottom bar.
Metode: baca kode penuh per layar + sapuan mekanis (grep terstruktur) + rujukan
`.agents/skills/material-design-3` (implementation-compose) & `antislop-ui`.
Semua temuan di bawah diverifikasi dari kode sumber, bukan dugaan. Perilaku yang hanya
bisa dibuktikan di perangkat fisik ditandai **UNVERIFIED** (tidak diklaim berfungsi).

## Ringkasan hasil

| ID | Area | Temuan | Tingkat | Status |
|----|------|--------|---------|--------|
| U-01 | Galeri | Pagination berhenti prematur saat satu halaman penuh duplikat | Sedang | **FIXED** |
| U-02 | Galeri | Posisi scroll hilang saat rotasi / proses dibuat ulang | Rendah | **FIXED** |
| U-03 | Galeri/Files/Home | Empty-state berkedip saat pemuatan awal (tidak ada flag loading) | Rendah | **FIXED** |
| U-04 | Pemutar video | Polling posisi 500ms melawan jari saat drag seekbar | Sedang | **FIXED** |
| U-05 | Note Editor | Back membuang suntingan senyap-senyap (tanpa konfirmasi) | Sedang | **FIXED** |
| U-06 | Text Viewer | Tombol Batal di mode edit membuang suntingan senyap-senyap | Rendah | **FIXED** |
| U-07 | Thumbnail | Pipeline cache-first + auto-fetch terverifikasi benar | — | Bersih |
| U-08 | Pemutar musik | Scrubber (`AppleMusicScrubber`) terverifikasi benar | — | Bersih |
| U-09 | Aksesibilitas | IconButton tanpa contentDescription: 0 kasus nyata | — | Bersih |
| U-10 | Lazy list | `items` tanpa key: 4 tersangka, semua false-positive | — | Bersih |
| U-11 | State | `collectAsState()` non-lifecycle: 0; password tidak saveable: benar | — | Bersih |

## Detail temuan & perbaikan

### U-01 — Pagination galeri berhenti prematur (Sedang) — FIXED
`VaultlineViewModel.loadMoreGallery()` dulu menetapkan
`galleryHasMore = page.nextCursor != null && appended.isNotEmpty()`.
Engine galeri memakai paging berbasis offset (`DriveEngine.gallery(offset, limit)`),
sehingga bila media baru masuk saat pengguna men-scroll, satu halaman bisa berisi
item yang sudah tampil (duplikat) → `appended` kosong → pagination berhenti selamanya
padahal masih ada item berikutnya.

Perbaikan:
- Offset kini dilacak dari jumlah baris mentah yang sudah diambil
  (`galleryFetchedCount`), bukan dari `galleryItems.size` yang ter-deduplikasi —
  halaman duplikat tetap memajukan offset.
- `galleryHasMore` hanya bergantung pada `page.items.isNotEmpty() && page.nextCursor != null`.
- `refreshGallery()` mereset `galleryFetchedCount = page.items.size`.

### U-02 — Posisi scroll galeri hilang (Rendah) — FIXED
`GalleryScreen` memakai `rememberLazyGridState()` / `rememberLazyListState()`
(non-saveable), jadi rotasi layar atau recreasi proses me-reset posisi scroll
(mode grid/list dan jumlah kolom sebenarnya sudah `rememberSaveable`).
Kedua state kini memakai `rememberSaveable(saver = …)` berbasis
`firstVisibleItemIndex` karena `rememberSaveableLazyGridState` maupun
`rememberSaveableLazyListState` tidak tersedia pada versi Compose yang dipakai
(dibuktikan kegagalan kompilasi CI run 53108541367 & 53109037098).

### U-03 — Empty-state berkedip saat loading awal (Rendah) — FIXED
`MainUiState` tidak punya flag loading awal untuk Files/Home/Gallery
(`isLoading` hanya dipakai alur import), sehingga layar menampilkan
"folder kosong / galeri kosong" sesaat sebelum data pertama tiba.

Perbaikan: flag baru `filesInitialLoading`, `homeInitialLoading`,
`galleryInitialLoading` (di-set `true` hanya saat daftar masih kosong — refresh
berikutnya tidak memicu spinner — dan selalu di-reset lewat `finally`).
Ketiga layar kini menampilkan `VaultlineLoadingIndicator` pada pemuatan awal.

### U-04 — Seekbar pemutar video melawan jari (Sedang) — FIXED
Loop polling 500ms di `InAppMediaPlayer` tanpa syarat menimpa `currentPosMs`
dari player, sementara `Slider.onValueChange` juga menulis `currentPosMs`
selama drag → jempol slider berkedip-kedip melawan jari pengguna.

Perbaikan: state `isScrubbing` — di-set `true` pada `onValueChange`,
`false` pada `onValueChangeFinished`; polling melewatkan penulisan posisi
selama scrubbing (jalur ExoPlayer dan native engine sama-sama dijaga).

### U-05 — Note Editor membuang suntingan tanpa konfirmasi (Sedang) — FIXED
Tidak ada penjaga dirty sama sekali: tombol Back aplikasi (appbar) maupun
Back sistem sama-sama lewat `VaultlineViewModel.navigateBack()` yang langsung
keluar, menghanguskan draf yang belum disimpan.

Perbaikan (single intercept point di `navigateBack()`):
- `MainUiState` menyimpan snapshot `noteOriginalName`/`noteOriginalContent`
  saat editor dibuka (baru maupun existing) dan setelah `saveActiveNote()`.
- `navigateBack()` pada destinasi NOTE_EDITOR dengan isi berbeda dari snapshot
  → men-set `noteDiscardConfirmPending = true` dan tidak berpindah.
- `NoteEditorScreen` menampilkan `AlertDialog` buang-perubahan
  (Buang / Lanjut mengedit) berbasis flag tersebut.
- `confirmDiscardNoteAndBack()` menyamakan snapshot lalu melanjutkan `navigateBack()`;
  `dismissNoteDiscardConfirm()` menutup dialog.
- String baru EN+ID: `note_discard_title/body/confirm`, `note_keep_editing`.

### U-06 — Text Viewer: Batal tanpa konfirmasi (Rendah) — FIXED
Mode edit markdown mempunyai baseline implisit (`textBuffer` saat masuk edit),
tetapi tombol "Batal" langsung keluar membuang suntingan.

Perbaikan: `editBaseline` dicatat saat masuk mode edit; Batal memeriksa
`textBuffer == editBaseline` — sama → keluar langsung; berbeda → dialog
`text_edit_discard_title/body` (EN+ID) dengan pilihan Buang/Lanjut mengedit.

## Area yang diaudit dan BERSIH (terverifikasi dari kode)

- **Thumbnail (`DiskThumbnail`, `ThumbnailPipeline`)**: cache-first via
  `produceState(initialValue = cached, key1 = fileId, …)` restart benar per file;
  auto-fetch hanya saat bitmap null & sink tersedia; `Crossfade` 160ms;
  bounds decode dibatasi; `_thumbUpdated.tryEmit` tidak memblokir pemanggil.
- **Pemutar musik (`AppleMusicScrubber`)**: pola benar — `isDragging` lokal,
  posisi tampil dari `dragFraction` selama drag, seek hanya dikirim saat
  `onDragEnd` (bukan pergerakan), label `rememberUpdatedState` aman dari
  recomposition. Slider volume hardware `STREAM_MUSIC` real-time dengan
  guard `coerceAtLeast(1)`.
- **Files**: selection & sort hidup di ViewModel (`selectedIds`, `sortSpec`),
  bukan state lokal yang hilang; `SaveableStateProvider` per folder/mode/grid
  menjaga scroll berbagai konteks folder.
- **Transfers**: progress dihitung aman (`sizeBytes > 0` guard + `coerceIn(0f,1f)`)
  untuk job maupun task torrent.
- **MediaPlayerLogic** (`MediaPlayerState.kt`): `clampSeek`, `formatDurationMs`,
  `computeDisplayDimensions` (rotasi + PAR pixel-aspect-ratio), deteksi codec —
  semua terjaga dari pembagian nol/overflow.
- **Error/retry pemutar**: UI error + retry + ganti engine terpasang dan terhubung
  (`retryNonce`/`autoRetryCount` direset benar).
- **Sapuan mekanis**: IconButton tanpa label = 0 nyata; lazy `items` tanpa key =
  4 tersangka, keempatnya daftar statis/ter-key; `collectAsState()` telanjang = 0
  (semua lifecycle-aware); field password Auth memakai `remember` polos — benar
  sesuai panduan M3 (jangan saveable).

## UNVERIFIED (butuh perangkat fisik)

- Kelancaran animasi scrubbing & crossfade thumbnail pada hardware nyata.
- Perilaku `rememberSaveableLazyGridState` saat rotasi pada daftar besar
  (restore posisi bergantung ukuran saved-state proses).
- Waktu nyata antara engine selesai memuat halaman pertama galeri dan hilangnya
  spinner (tergantung kecepatan DB/layak jaringan lokal).

## Berkas yang diubah

- `ui/VaultlineViewModel.kt` — flag loading awal, snapshot catatan + guard
  `navigateBack()`, helper discard, paging galeri berbasis fetched-count.
- `ui/screens/GalleryScreen.kt` — scroll state saveable, cabang loading awal.
- `ui/screens/FilesScreen.kt`, `ui/screens/HomeScreen.kt` — cabang loading awal.
- `ui/screens/CleanerSettingsDiagnosticsScreens.kt` — dialog discard Note Editor.
- `ui/viewers/InAppMediaPlayer.kt` — penjaga `isScrubbing`.
- `ui/viewers/InAppTextViewer.kt` — baseline edit + dialog discard.
- `MainActivity.kt` — wiring callback discard ke Note Editor.
- `values/strings.xml`, `values-in/strings.xml` — 6 string baru (EN/ID).
