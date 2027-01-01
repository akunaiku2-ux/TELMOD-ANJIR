# Audit Total Pra-Overhaul Material 3 Expressive — Vaultline

Tanggal: 2027-01-01 · Basis: `main` merge `addeaac` (PR #10) di atas `c8f1ae1` ·
keadaan sebelum satu baris UI pun diubah untuk overhaul ini.

Dokumen ini adalah catatan jujur keadaan desain lama dan kontrak yang harus
dibuktikan lagi setelah rebuild: nol fitur boleh hilang, nol regresi boleh
dibiarkan, dan bahasa desain lama harus pergi sepenuhnya.

## 1. Keadaan desain lama (terukur dari kode)

| Aspek lama | Bukti di kode | Masalahnya |
| --- | --- | --- |
| Radius utilitas dipaksa rapat | `VaultRadii` xs/sm/md/lg = 4/6/10/14.dp; `VaultlineExpressiveShapes` maks 14.dp; `MaterialTheme.shapes` 4/6/10/14/14 | Semua kartu, sheet, dan dialog terasa seperti kotak dokumen, bukan permukaan expressive |
| Border 1.dp di mana-mana | 47 kemunculan `BorderStroke` di `app/` | Hierarki datang dari garis, bukan dari tonal container |
| Dynamic color mati secara bawaan | `VaultlineTheme(dynamicColor = false)`, default model `false` | Wallpaper pengguna tidak pernah ikut bercerita |
| Palet monoton | Kontainer semantik berupa isi transparan + border sewarna | Status terbaca dari garis, bukan dari bidang tonal yang tenang |
| Komponen lama | `PrecisionComponents.kt` (panel berbingkai, chip berbingkai, banner berbingkai) | Satu-satunya bahasa permukaan di seluruh app |
| Dokumen & skill lama | `docs/DESIGN.md`, `docs/UI-AUDIT-MATRIX.md`, skill `vaultline-ui`/`vaultline-ytm`, AGENTS §6 | Semua sesi AI berikutnya dipaksa mewarisi bahasa lama |

Yang sudah benar dan dipertahankan apa adanya: katalog SQLite offline-first,
gerbang tulis read-only, ViewModel dan callback, semua `testTag`, paritas
string EN/ID, angka live `tnum`, lambda draw-phase `() -> Float` pada progress
dan sparkline, serta seluruh logika YTM (resolver, queue, lirik, anti-bocor URL).

## 2. Audit per layar (pra-overhaul)

| Layar | Keadaan lama | Yang harus diperbaiki rebuild |
| --- | --- | --- |
| Shell & navigasi (`MainActivity`) | Bar/rail utilitas dengan radius kecil; tema mengunci dynamic color mati | NavigationBar/Rail expressive dengan kapsul aktif, dynamic color ON, `MotionScheme.expressive()` |
| Beranda (`HomeScreen`) | Hero metrik rapat; breakdown perjenis berkas berupa kotak warna bersarang yang ramai | Kartu hero data Tomato: angka display besar `tnum`, segmented distribution bar tebal membulat, grouped tonal rows |
| Transfers | Sparkline batang kecil; chip protokol berbingkai; progress bar tipis 4.dp | Bar chart kecepatan membulat, progress tebal expressive, chip pill tonal |
| Berkas & SAF | Baris utilitas seragam, radius kecil, tanpa fast-scroll | Search bar membulat, filter pill, grouped tonal rows, A–Z rail bila urutan alfabet |
| Sampah | Panel utilitas generik | Danger zone `errorContainer` yang tenang dan jelas |
| Bot Pool / Sinkron / Impor / Alat | Daftar pengaturan kotak-kotak kecil | Grouped preference cards konsentris 24/4.dp ala Rhythm & Tomato |
| Settings | Studio tema sudah ada (12 palet, 3 style) tetapi dynamic color default mati dan permukaan rapat | Theme Studio expressive: mode, dynamic color ON, seed palettes, grouped cards |
| Galeri & viewers | Grid utilitas; kontrol viewer rapat | Grid membulat, kontrol melayang tonal dengan fallback padat di API lama |
| YTM Home / Library | Bahasa permukaan sama dengan utilitas berkas | Hero artwork, pill filter, grouped library rows, A–Z rail |
| YTM Mini-Player | Dock utilitas datar | Floating dock membulat di atas nav bar, tonal artwork, progress defer |
| YTM Now Playing | Artwork dan transport mengikuti skala lama | Artwork deck 24.dp, tint artwork, transport pill morphing, seekbar wavy defer |
| YTM Lyrics | Hierarki baris sudah ada, skala masih rapat | Tipografi lirik lega, baris aktif menonjol, stepper offset pill |
| YTM EQ / Stats / sumber audio | Kartu kecil berbingkai | Grouped tonal cards, slider lega, `codeMono` untuk codec/ID |

## 3. Temuan referensi (Phase 2, clean-room)

Ketiga referensi berlisensi **GPL-3.0**; Vaultline **Apache-2.0**. Yang
dipelajari hanya bahasa visual dan arsitektur pemakaian API Material 3
Expressive. Tidak ada kode, shader, logo, nama, atau aset yang disalin.

16 screenshot berikut dibuka dan diaudit lewat vision (biner tidak pernah
masuk repository; hanya studi di `/tmp/vaultline-m3e-refs/_visual-board/`):

- Rhythm: Home ponsel, Player tablet, Full Screen Lyrics, Stats tablet,
  Library tablet, Settings tablet, Queue ponsel.
- Tomato: layar fokus (ring progress tebal + angka display), statistik
  mingguan (segmented bar + ratio bar), heatmap tahunan, kartu ringkasan
  harian + bar chart kapsul.
- Levyra: Home (artwork deck + dock melayang), Player deck (transport
  tersegmentasi), Library (search pill + quick picks), Settings (studios +
  grouped rows), skin selector (kartu tema).

Pola yang disintesis (bukan ditiru mentah):
tonal `surfaceContainer*` sebagai hierarki utama, radius konsentris besar di
luar dan rapat di dalam grup, angka display raksasa `tnum`, pill dan kapsul
untuk aksi serta navigasi, segmented distribution bar tebal untuk data,
grouped settings cards, dan artwork-tinted Now Playing dengan fallback padat.

## 4. Kontrak anti-regresi overhaul ini

Baseline terprogram sebelum edit (dihitung ulang di Phase 6):

- testTag literal unik: **250**
- string EN/ID: **1222 = 1222**; `music_*`: **465 = 465**
- `rememberLauncherForActivityResult`: **26**; `BackHandler`: **19**
- Fungsi ViewModel (grep kasar `fun`): VaultlineVM ±139, MusicVM ±165
- Kemunculan `BorderStroke`: **47** (target akhir: nol di komponen permukaan)
- `Color(0xFF…)` di luar `ui/theme/`: **45** kemunculan (target: hanya math
  artwork/scrim yang terverifikasi atau nol)

Rincian per fitur hidup di `docs/UI-FEATURE-PARITY.md` dan
`docs/YTM-FEATURE-PARITY.md`. Setiap elemen yang berpindah wajib berstatus
RELOCATED dengan jalur baru; DROPPED/MISSING wajib nol.

## Hasil pasca-overhaul (terprogram, sebelum PR)

- Referensi istilah sistem lama di `app/`, `docs/`, `.agents/`, `AGENTS.md`: **0**
- `BorderStroke` di seluruh `app/src`: **0** (sebelumnya 47 kemunculan)
- testTag: 250 = baseline (himpunan identik, diff kosong)
- String EN/ID 1222 = 1222; `music_*` 465 = 465; launcher 26; BackHandler 19
- Diff `core/` terhadap basis: hanya default `dynamicColor` (1 baris)
- `Color(0xFF…)` di luar `ui/theme/`: 45 kemunculan, tidak berubah dari
  baseline — seluruhnya math scrim/artwork media dan lirik yang sudah ada
  sebelum overhaul, tidak ada penambahan dari pekerjaan ini.
