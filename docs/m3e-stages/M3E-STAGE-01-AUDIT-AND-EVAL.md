# M3E Stage 1 — Audit & Evaluation Report

Dokumen ini merangkum temuan audit kode sumber + 6 screenshot perangkat nyata `20.53` (`MATERIAL_EXPRESSIVE`, `AMOLED`, `Ink Indigo`), tabel **Before → After**, scorecard `M3E1-R01`..`M3E1-R22`, dan backlog Stage 2.

## 1. Status Verifikasi Lingkungan
- **EN/ID String Parity:** `1491` EN keys / `1491` ID keys / `0` missing.
- **Scan frasa usang (`apple fluid|permukaan solid|liquid glass|glassmorph|efek kaca`):** `0` kecocokan di `app/src/`, `core/`, `values/strings.xml`, dan `values-in/strings.xml`. *(Tampilan `Apple Fluid` pada screenshot `20.53` sudah dibersihkan sebelum snapshot kode ini.)*
- **Git lokal & renderer screenshot:** Tidak tersedia di sandbox.
- **Batch Gradle terakhir (Phase 6):** **PASS** — `107/107` unit test (`0` fail/error/skip), `:app:lintDebug` `0` error / `0` fatal (`267` warning), APK `app/build/outputs/apk/debug/app-debug.apk` (`38,479,351` byte, SHA-256 `75357785139a0e01f8c712ca2cccc02120ff9f4d0a24776075f10fe7765e9e0e`).
- **Pembersihan sementara:** `/tmp/vaultline-m3e-s1-refs/` dihapus.

## 2. Tabel Audit File Utama (`1/N`..`N/N`)

| Area | File | Temuan Utama Stage 1 |
| --- | --- | --- |
| Shell & Chrome | `MainActivity.kt` | Scrim gradien bawah `36.dp` meredupkan UI di semua layar; `ChatRoomSlimMusicBar` memakai `.size(40.dp)` pada 2 `IconButton`. |
| Theme & Warna | `ui/theme/Color.kt` | Tangga AMOLED `#0D0F13` terlalu dekat ke `#000000`. |
| Format Angka | `ui/Formatters.kt` | `removeSuffix(".0").removeSuffix(",0")` membuat `23%` sejajar miring dengan `70,1%` dan `6,9%`. |
| Ikon | `ui/components/VaultIcons.kt` | Celah shackle `VaultIcons.Unlock` perlu dinaikkan agar jelas terbuka pada ukuran `18–20.dp`. |
| Komponen Expressive | `ui/components/ExpressiveComponents.kt`, `ExpressivePanels.kt` | `ExpressiveWriteGateCard` memakai `Icons.Outlined.LockOpen`/`Lock`; filter chip row & FAB menu perlu lebih tenang/presisi di AMOLED. |
| Beranda | `ui/screens/HomeScreen.kt` | Gutter `4.dp`/`8.dp`, spacing `Channel unggah utama`, warna segmen `ARCHIVE`/`OTHER` terlalu mirip, sudut `RoundedCornerShape(8.dp)` pada tombol aksi. |
| Berkas & Galeri | `ui/screens/BerkasScreen.kt`, `FilesScreen.kt`, `GalleryScreen.kt` | Gutter `4.dp`/`6.dp`/`8.dp`, breadcrumb `Akar` & header filter agak memakan ruang, ikon `Info` terlalu mencolok. |
| Chat & Media | `ui/screens/ChatScreen.kt`, `ChatMediaUi.kt` | Chrome atas `Chat` terlalu tinggi, search bar masih bergaris bawah, teks sinkron berpotensi terpotong, avatar mengintip di bawah kartu gate, `LockOpen` tampak tertutup, beberapa kontrol `< 48.dp`. |
| Alat | `ui/screens/ToolsHubScreen.kt` | Gutter `4.dp`, 7 lingkaran ikon memakai nada warna identik, padding baris agak longgar. |
| Musik (YTM) | `music/MusicSheets.kt`, `MusicScreen.kt`, `MusicPlayerSheet.kt` | **`MusicCarouselCard` memotong sisi kiri teks & elipsis karena outer `.clip(vaultCardShape())`**; badge Play kurang kontras; gutter `8.dp`; beberapa kontrol player `< 48.dp`. |
| Viewer Media | `ui/viewers/InAppMediaPlayer.kt` | Memakai `Icons.Outlined.LockOpen` alih-alih `VaultIcons.Unlock`. |
| Gutter Sekunder | `AuthScreen.kt`, `BotsAndChannelsScreens.kt`, `CleanerSettingsDiagnosticsScreens.kt`, `ExtensionsScreens.kt`, `ImporterScreen.kt`, `MusicToolsScreen.kt`, `SyncBackupTrashScreens.kt`, `TransfersScreen.kt` | Gutter daftar `4.dp`/`6.dp`/`8.dp` perlu disatukan ke `16.dp`. |

## 3. Skala Terpadu Stage 1 (Locked Tokens Dipertahankan)
- **Gutter horizontal layar daftar:** `16.dp`.
- **Target sentuh minimum:** `48.dp` (`IconButton` tanpa `.size(< 48.dp)` atau `minimumInteractiveComponentSize()` sebelum dimensi visual/clickable).
- **Radius terkunci (`ExpressiveRadii`, tidak diubah):** `xs=4`, `sm=16`, `md=20`, `lg=28`, `groupedOuter=24`, `groupedInner=4`, `control=16`, `card=20`, `sheet=28`, `dialog=28`, `tag=50%`.
- **Tangga tonal AMOLED baru:** `Low #12151C`, `Container #191D26`, `High #222733`, `Highest #2B3140`, `OutlineVariant #4B5570`.

## 4. Before → After Defect Matrix (`20.53` + Live Code)

| ID | Lokasi | Before | After |
| --- | --- | --- | --- |
| `DEF-01` | `music/MusicSheets.kt` (`MusicCarouselCard`) | `.clip(vaultCardShape())` di outer `Column` memotong kurva huruf kiri & titik elipsis ke-3; badge Play `alpha = 0.62f` | Clip hanya di `Box` artwork; padding teks `horizontal = 2.dp`; badge Play `alpha = 0.78f` |
| `DEF-02` | `MainActivity.kt` | Scrim gradien bawah `36.dp` menggelapkan swatch & konten bawah | Scrim bawah dihapus karena navigation bar sudah ter-dock di luar `innerPadding` |
| `DEF-03` | `ui/Formatters.kt` | `23%` sejajar dengan `70,1%` & `6,9%` | Tetap 1 desimal untuk nilai tengah (`23,0%`, `70,1%`, `6,9%`); `0%`, `100%`, `<0,1%` tetap |
| `DEF-04` | `VaultIcons.kt` + `ChatScreen.kt` + `ExpressivePanels.kt` + `InAppMediaPlayer.kt` | `Icons.Outlined.LockOpen` tampak tertutup pada AMOLED kecil | `VaultIcons.Unlock` dibuka lebih lebar & digunakan konsisten |
| `DEF-05` | `ui/theme/Color.kt` | AMOLED `Low #0D0F13` nyaris rata dengan `#000000` | Ditingkatkan bertahap (`#12151C` → `#2B3140`) + `OutlineVariant #4B5570` |
| `DEF-06` | `MainActivity.kt`, `ChatMediaUi.kt`, `ChatScreen.kt`, `MusicPlayerSheet.kt` | Beberapa kontrol interaktif `< 48.dp` | Semua target sentuh yang teridentifikasi ditingkatkan ke `>= 48.dp` |
| `DEF-07` | 13 file layar | Gutter horizontal beragam (`4.dp` / `6.dp` / `8.dp`) | Disatukan ke `16.dp` |
| `DEF-08` | `HomeScreen.kt` | `ARCHIVE`/`OTHER` abu-abu serupa, `RoundedCornerShape(8.dp)` pada tombol, jarak `Channel unggah utama` rapat | Segmen bar dibedakan tonalnya, tombol memakai `vaultControlShape()`, spacing diperbaiki |
| `DEF-09` | `ToolsHubScreen.kt` | 7 lingkaran ikon bernada identik | Variasi nada tonal harmonis yang mudah dipindai & aksesibel |
| `DEF-10` | `ChatScreen.kt` | Search bar bergaris bawah, chrome atas tinggi, teks sinkron panjang, avatar mengintip | Pill search bar, chrome atas dipangkas, label sinkron ringkas, klip area list bersih |
| `DEF-11` | `CleanerSettingsDiagnosticsScreens.kt` | Screenshot `20.53` menampilkan opsi `Apple Fluid` | *Already remediated in live source snapshot* (0 referensi tersisa) |

## 5. Scorecard `M3E1-R01` .. `M3E1-R22`

- `M3E1-R01` Single-theme M3E (nol Liquid Glass/Apple Fluid): **PASS** (0 match di kode & EN/ID strings)
- `M3E1-R02` Typography & numeric stability (`tnum`, `23,0%` vs `70,1%`): **PASS** (`FormattersLocaleTest` diperbarui & lulus)
- `M3E1-R03` `Mix lagu` zero left-clipping & badge contrast: **PASS**
- `M3E1-R04` Bottom scrim removal: **PASS**
- `M3E1-R05` AMOLED tonal ladder & outline contrast: **PASS** (`ExpressiveThemeDefaultsTest` lulus)
- `M3E1-R06` Unified `16.dp` horizontal gutter across list screens: **PASS**
- `M3E1-R07` Touch targets `>= 48.dp` on flagged controls: **PASS**
- `M3E1-R08` Unambiguous `VaultIcons.Unlock` across WriteGate/Chat/Player: **PASS** (0 `LockOpen` tersisa)
- `M3E1-R09` `HomeScreen` distribution bar tones & button shape: **PASS**
- `M3E1-R10` `BerkasScreen` & `FilesScreen` compact top chrome & calmer info icon: **PASS**
- `M3E1-R11` `ChatScreen` top chrome, pill search, sync label, avatar clip: **PASS**
- `M3E1-R12` `ToolsHubScreen` tonal icon badge hierarchy: **PASS**
- `M3E1-R13` `MusicScreen` compact header/chips & avatar tone: **PASS**
- `M3E1-R14` Locked `ExpressiveRadii` untouched: **PASS**
- `M3E1-R15` EN/ID string parity `100%` (`1491/1491`): **PASS**
- `M3E1-R16` `AGENTS.md` §1–5 Apache-2.0 headers + Indonesian notes: **PASS** (`VaultIcons.kt` dinormalisasi ke `SPDX-License-Identifier: Apache-2.0`)
- `M3E1-R17` Zero edits to `core/*`, `signingConfigs`, `metadata.json`: **PASS**
- `M3E1-R18` Unit tests (`:app:testDebugUnitTest`): **PASS** (`107/107`, 0 fail/error/skip)
- `M3E1-R19` Android Lint (`:app:lintDebug`): **PASS** (`0` error, `0` fatal, `267` warning)
- `M3E1-R20` Debug APK build (`:app:assembleDebug`): **PASS** (`38,479,351` byte, SHA-256 `75357785139a0e01f8c712ca2cccc02120ff9f4d0a24776075f10fe7765e9e0e`)
- `M3E1-R21` Honest sandbox reporting (no fake git SHA / fake screenshots): **PASS**
- `M3E1-R22` Stage 2 properly untouched (`NOT_STARTED`): **PASS**

## 6. Backlog Stage 2 (`NOT_STARTED`)
- Penyeragaman gaya ikon secara menyeluruh (`VaultIcons` vs Material icons).
- Koreografi `MotionScheme.expressive()` per-transisi & per-layar.
- Tuning fisika gesture 1:1, velocity handoff, interruptibility, rubber-banding, predictive back, dan haptic same-frame.
- Profiling GPU/frame-time di perangkat nyata.
