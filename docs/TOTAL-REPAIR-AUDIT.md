# TOTAL-REPAIR-AUDIT — Vaultline Total Polish: TeleDrive Proportions, Thumbnail Pipeline, BitChord Player, Aeri Lyrics (2027-01-01)

Baseline: `main@02bfe1a`, `versionCode 17`, `versionName 1.0.16` (tag `v1.0.16` terbaru).
Referensi di-clone `--depth 1` ke `/tmp/vaultline-total-fix-refs/` (hanya dibaca, dihapus di cleanup):
TeleDrive (Apache-2.0), Rhythm/Tomato/Levyra-deepsound/BitChord/aeri (GPL-3.0, clean-room:
prinsip & state-machine saja, nol salin verbatim, nol screenshot pihak ketiga).

## Bukti referensi (clean-room notes)

- **TeleDrive** (`android/.../core/media/AndroidThumbnailStore.kt`, `core/telegram/MessageThumbnails.kt`):
  thumbnail per tipe pesan (document/photo/video/audio minithumbnail + preview size ≥512px),
  generation semaphore 3, disk store terenkripsi opsional. Proporsi UI: judul tenang, baris
  file ramping, galeri grid rapat, dock ramping — diadopsi *angkarnya saja* ke token Vaultline.
- **aeri** (`src/lyrics.rs`): NetEase cocok hanya bila `delta <= 4000ms`; LRCLIB word-synced
  hanya bila `off <= 3000ms` dan judul utuh sama; sisanya ranking berdasarkan selisih durasi.
  Vaultline `MAX_DURATION_DELTA_SEC = 10` (`LyricsClient.kt`) jauh lebih longgar → lirik
  versi live/remix/radio-edit bisa menang dan *terasa off-beat*.
- **BitChord**: foreground `MediaSessionService` dengan stop lifecycle eksplisit
  (`stopSelf()` jalur stop). Vaultline sudah punya `MusicPlaybackService.onStop` + bridge
  `syncState(null)` → `stopService` — celahnya ada di *UI mini-player* (tidak ada Close),
  bukan di service.

## Domain 1 — Proporsi, font scale, kontras, defect screenshot

| # | Defect | Root cause (file:line) | Fix |
|---|---|---|---|
| 1.1 | Judul tab raksasa (`Vaultline`/`Berkas`/`Galeri`/`Pusat Kontrol` 28sp Bold) vs TeleDrive ~22sp tenang | `ui/theme/Type.kt` `headlineLarge = 28.sp Bold` | `headlineLarge 24.sp SemiBold`, `headlineMedium 22.sp` |
| 1.2 | `Berkas` search box tinggi memenuhi layar, bukan top-bar ramping ala TeleDrive File | `FilesScreen.kt:225` `OutlinedTextField` selalu tampil + sort/view/trailing di dalamnya | Top-bar ramping: judul + Search/NewFolder/Sort/view (48dp hit), search inline meluas saat diketuk (`searchExpanded`) |
| 1.3 | Baris Berkas ~78dp, ikon `i` 24dp lebih lantang dari nama folder | `FilesScreen.kt` list row `padding(vertical=11.dp)`, `IconButton` info default 24dp | Padding 8dp (baris ~62dp), wadah ikon 44dp@`RoundedCornerShape(12.dp)`, ikon info 20dp `onSurfaceVariant` |
| 1.4 | Filter Galeri chip kotak chunky terpisah vs segmented capsule TeleDrive | `GalleryScreen.kt` memakai `VaultlineFilterChipRow` (pill lepas, visual 48dp) | Segmented capsule menyatu (`VaultSegmentedFilter` baru): satu wadah `surfaceContainerLow`, segmen aktif `primaryContainer/onPrimaryContainer`, tinggi visual 40dp, hit 48dp |
| 1.5 | Galeri default 3 kolom besar; TeleDrive 5 kolom rapat 4dp | `GalleryScreen.kt` `gridColumns = 3`, spacing 6dp, padding 4dp | Default 4, siklus 3→4→5, spacing 4dp, radius ubin rapat 10dp, padding konten 8dp |
| 1.6 | `Mix lagu` subtitle terpotong kiri (`rmada`, `ammy`, `DE'FAMA T`) | `MusicSheets.kt` `MusicCarouselCard` subtitle tanpa jangkar tegas & shelf `LazyRow` padding 8dp; teks bergantung overflow implisit | Subtitle `fillMaxWidth + TextAlign.Start + Ellipsis` eksplisit, nol marquee/offset negatif di feed |
| 1.7 | Label hero `"Lagu"` merah-di-atas-merah tak terbaca | `MusicSheets.kt` `HeroFeaturedCard` label `color = palette.accent` (aksen artwork merah di atas gradien merah) | Pill gelap translusen `Black alpha .30` + teks putih ≥4.5:1 |
| 1.8 | Ikon `Tautan Berbagi` gelap-di-atas-gelap; avatar `TD-FILM` huruf `T` redup | `ToolsHubScreen.kt` rotasi 3 nada termasuk `tertiaryContainer` yang **tidak pernah di-set** di `Theme.kt` (`buildLight/DarkScheme` tak mengisi `tertiaryContainer/onTertiaryContainer` → default M3 tak sepalet); avatar akun `StatusOkColor alpha .14` + teks status | Set `tertiaryContainer/onTertiaryContainer` dari swatch (pairing dijamin); rotasi ToolsHub hanya primary/secondary container; avatar pakai `primaryContainer/onPrimaryContainer` |
| 1.9 | Footer Beranda `"Rincian dihitung..."` tenggelam scrim | `MainActivity.kt:1198` gradasi bawah 72dp alpha .92 menimpa konten | Gradasi 36dp alpha .80; footer Home boleh 2 baris |
| 1.10 | Angka tanpa pemisah ribuan (`8934`, `120/7717`), desimal selalu titik US | `HomeScreen.kt` `totalFiles.toString()`, `GalleryScreen.kt` subtitle interpolasi mentah, `Formatters.kt` semua `Locale.US` hardcoded | `Formatters.formatCount/formatPercent(bytes, locale)` locale-aware; call-site utama (hero, tile kategori, subtitle galeri, header tanggal) memakai locale aktif |
| 1.11 | Pill `FilmKu` abu dengan ikon server merah menyendiri; caption channel menggantung | `HomeScreen.kt` pill `surfaceContainerHigh` + ikon `primary` lepas | Pill `primaryContainer`, ikon+teks `onPrimaryContainer` (pairing palet) |
| 1.12 | FAB `+` Berkas coklat kusam | `ExpressiveComponents.kt` `VaultlineFabMenu` default `primaryContainer/onPrimaryContainer` + ikon 20dp terasa tenggelam di atas scrim konten | Keadaan tertutup: `primary/onPrimary` padat, glyph 26dp Bold-ish |
| 1.13 | Dock bawah 5 tab gemuk (66dp + padding 16dp) | `Components.kt` `DockedBottomNavBar` height 66dp, padding vertikal 8dp + navBars | Tinggi kapsul 60dp, padding vertikal 6dp; label 1 baris tetap |
| 1.14 | Debug leak `VISIONOS_LEGACY`/`M2101K7AG` | Sudah bersih di UI utama (label output manusiawi `music_output_phone_speaker`, `formatAudioSpecLine` hanya codec/kHz/kbps — `MusicPlayerPanels.kt:1893`). Nama client mentah hanya di Stats for Nerds (disengaja). | Test regresi: spec line tak mengandung token client/device |

Verifikasi palet (terprogram, Python atas `Color.kt`): 72 pasangan
`primary/onPrimary`, `primaryContainer/onPrimaryContainer`, `secondary*` untuk 12 palet
× light/dark — **semua ≥ 5.47:1**. Jadi defect 1.8 murni *mispairing* di call-site, bukan swatch.

## Domain 2 — Thumbnail pipeline (kenapa Galeri `120/7717` kotak abu)

Alur nyata: `DiskThumbnail` (`ui/components/DiskThumbnail.kt`) → cache disk `ThumbnailPipeline`
(`<cacheDir>/thumbs/<fileId-no-dash>.jpg`, wajar) → `ensureAutoThumb` → `DriveEngine.fetchRemoteThumbnail`
→ `TelegramOperations.fetchDocumentThumbnail` (refresh metadata `channels.getMessages` →
`upload.getFile` thumb size `m` → fallback stripped). Read-only gate **aman**: `channels.getMessages`
+ `upload.getFile` termasuk `MethodClass.READ` (`core/client/WriteGate.kt`). Decoder dokumen
sudah mem-parsing `strippedThumb` + `thumbSizeType` (`DriveTl.kt:488-580`). Jadi metadata ada.

Root cause blank permanen (kombinasi):

1. **Fetch terikat lifecycle komposisi.** `DiskThumbnail` memanggil `ensureAutoThumb` dari
   `LaunchedEffect(fileId, …, bitmap == null)`. Saat user scroll cepat, tile keluar komposisi →
   effect cancel → download MTProto batal di tengah, hasil tak pernah disimpan. Tile yang sama
   berulang kali batal → kotak abu selamanya. (Semaphore 3 membatasi, tapi tak menyelamatkan
   dari cancel.)
2. **Auth-ready tak memicu ulang.** Guard `engine.authState.step == AUTHENTICATED` dibaca di
   dalam effect, tetapi step **bukan key** effect. Tile yang pertama terkomposisi sebelum sesi
   siap (startup/account switch) tak pernah fetch sampai rekomposisi lain kebetulan terjadi.
3. **Negative cache beracun.** Kegagalan transien apa pun (FloodWait, `FILE_REFERENCE_EXPIRED`,
   DC migration) ditelan `runCatching` lalu `remoteMissCache` 5 menit (`ThumbnailPipeline`)
   mengunci tile kosong — persis gejala screenshot (16+ kotak identik, bukan sebagian).
4. **`FILE_REFERENCE_EXPIRED` tanpa retry terikat.** `fetchDocumentThumbnail` mencoba crisp
   sekali dengan reference hasil refresh; bila reference berputar di antaranya, langsung jatuh
   ke stripped (atau null) — tak ada satu kali refresh+retry terbatas.
5. **Status gagal tak terbedakan.** `DiskThumbnail` menampilkan ikon kategori yang sama untuk
   *loading*, *gagal*, dan *memang tak ada thumbnail* — user tak bisa membedakan.

Fix: fetch dipindah ke scope milik pipeline (`enqueueAutoThumb`, `SupervisorJob + IO`, tak
cancel oleh dispose tile, dedupe in-flight, semaphore 3 tetap); auth state menjadi key effect;
TTL miss remote dipersempit ke 60dtk + retry crisp sekali setelah refresh metadata
(`TelegramOperations.fetchDocumentThumbnail`); `DiskThumbnail` menampilkan state gagal-honest
(redup) lewat `ThumbnailPipeline.isRemoteMissed`; stripped tetap fallback progresif sebelum
crisp bila crisp gagal.

## Domain 3 — Mini-player & player controls

| # | Temuan | Bukti | Fix |
|---|---|---|---|
| 3.1 | **Tidak ada Close di mini-player** — satu-satunya cara berhenti: buka Now Playing lalu stop dari dalam; notifikasi menggantung | `MusicPlayerSheet.kt:143` `DockedMusicMiniPlayer` hanya artwork+title+play+next; `MainActivity` tak memasang onClose | Tombol `X` 48dp (`music_mini_close`) + swipe-down dismiss (haptic) → `MusicViewModel.stopAndClearPlayback()` (sudah: cancel job, `engine.stopAndClear()`, `pushMediaServiceSnapshot(force)` → bridge `syncState(null)` → `stopService` + release fokus) |
| 3.2 | Rapid-skip: lyrics/sponsor dijaga videoId, tapi tak ada generation guard untuk balapan A→B→A | `MusicViewModel.kt` `loadLyricsFor` cek `currentTrack.videoId` saja | `playGeneration` monotonik (`AtomicLong`), di-increment di `playTrackInternal`/`stopAndClearPlayback`, dicapture di `loadLyricsFor`/`loadSponsorSegmentsFor` |
| 3.3 | Progress mini-player | Sudah `ExpressiveProgressBar { () -> Float }` draw-phase + clip kapsul — **benar**, dipertahankan | — |
| 3.4 | Pause-on-noisy, audio focus, MediaSession, crossfade 0–12s, prefetch gapless, EQ, sleep timer, proxy | Sudah ada di engine/service (audit baseline YTM parity) — tidak diubah perilakunya | Verifikasi test redaksi stats saja |

## Domain 4 — Lyrics (kenapa patah-patah & off-beat)

1. **Off-beat struktural — toleransi durasi 10 detik.** `LyricsClient.MAX_DURATION_DELTA_SEC = 10`
   vs aeri ≤3–4dtk. Lirik live/remix (beda ±8dtk) lolos filter NetEase/KuGou/LRCLIB dan
   penalti skornya kecil (0.08/dtk). Fix: hard reject `>5dtk` (`≤2dtk` diprioritaskan via
   penalti skor diperkuat), helper murni `durationAcceptable/candidateScore` teruji.
2. **Patah-patah — anchor direset tiap tick.** `MusicPlayerPanels.kt` `LyricsPane`: loop frame
   mengekstrapolasi dari anchor, tetapi **setiap** update ticker (80ms saat tab lirik terbuka,
   `MusicViewModel.kt:825`) yang `latest != anchorPosMs` langsung me-reset anchor ke posisi
   player. Selisih kecil ticker (keterlambatan baca ExoPlayer) menjadi lompatan maju-mundur
   terlihat di sweep kata — sawtooth. Fix: **`LyricsClock`** — re-anchor hanya bila drift
   >50ms (snap keras saat seek/manual), freeze saat pause/buffering, skala kecepatan dari
   anchor semata. Loop frame tetap, tapi anchor kini stabil.
3. **Parser:** `[offset:±ms]` header LRC diabaikan total (regex waktu tak mengenalinya);
   fraksi 4 digit (`[01:02.3456]`) jatuh ke 0ms; duplikat `(time,text)` tak didedup; kata
   TTML dengan `end` melewati kata berikutnya tak di-clamp. Fix keempatnya + test.
4. **Manual scroll:** follow mati saat drag (sudah benar) tetapi tak ada jalan kembali yang
   terlihat selain tap baris. Fix: pill `"Lanjut ikuti"` saat `!followActive`.
5. **Offset stepper ±500ms** terlalu kasar untuk kalibrasi beat. Fix: langkah 100ms.
6. Cache key lirik belum memuat durasi (prompt: track+duration+version). Tambahkan bucket durasi.

Binary search `activeLyricIndex` sudah O(log n) dan teruji (`MusicPlayerPanels.kt:1939`,
`AuditSeventhPassTest`) — dipertahankan; `LyricsClock` menguji cursor yang sama lewat helper murni.

## Domain 5 — Back stack & predictive back

- Manifest sudah `enableOnBackInvokedCallback="true"`; nol `onBackPressed()` override.
- `MainActivity` `BackHandler` root: `enabled` belum mencakup `activeViewer != null` —
  viewer memang punya `BackHandler` sendiri (semua `ui/viewers/*`), sehingga aman hari ini,
  tetapi rapuh bila satu viewer kehilangan handler. Fix: sertakan `activeViewer` di kondisi.
- Now Playing sudah `PredictiveBackHandler` progresif (lirik→tab→tutup). Sheet/dialog M3
  menangani back sendiri. `MusicScreen` `BackHandler` bersyarat (playlist/collection) benar.
- `VaultlineViewModel.navigateBack()` urutan: viewer → chooser → note-dirty → detail →
  multi-select → clear search → pop folder → backstack → HOME. Dipertahankan & didokumentasikan.

## Domain 6 — Persistensi scroll

- Root: `SaveableStateProvider(destination)` di `MainActivity` + `LazyListState.Saver` bawaan
  `rememberLazyListState` — mayoritas layar aman. **Celah nyata:** `HomeScreen` `LazyColumn`
  tanpa state eksplisit (bergantung saver internal; rapuh saat `AnimatedContent` mengganti
  komposisi) dan `ToolsHubScreen` juga implisit. Fix: state eksplisit `rememberSaveable(Saver)`
  di Home (ToolsHub sudah `rememberLazyListState()` — diselaraskan). Galeri/Berkas/Musik sub-tab
  sudah eksplisit & dipertahankan.
- Refresh tak mengosongkan list (transaksi atomik di VM) — dipertahankan; pull-to-refresh
  Galeri mengganti halaman dengan index saver yang sama.

## Kontrak yang dijaga

String EN/ID 1223=1223 sebelum perubahan (kunci baru ditambah berpasangan);
`core/*` hanya disentuh di `TelegramOperations.fetchDocumentThumbnail` (retry terbatas);
MTProto/sync/importer/skema tak berubah; nol kode GPL-3.0 verbatim; README versi disync
(`1.0.16/17 → 1.0.17/18`) sesuai konvensi repo.
