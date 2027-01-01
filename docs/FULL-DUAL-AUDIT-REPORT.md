# FULL DUAL AUDIT REPORT — Vaultline UI Umum + Embedded YTM Client

Tanggal: 2026-12-31 · Sifat: audit read-only berbasis kode aktual, grep terprogram, dan provenans git/CI.
Prinsip misi ini: klaim commit/PR/dokumen sesi sebelumnya **tidak dipercaya** — hanya kode, diff, hitungan call-site, dan log CI.

## 0. Provenans (exact SHA)

| Fakta | Nilai |
|---|---|
| HEAD branch sesi ini | `1fa6f04` (setelah PR #6) |
| `main` remote saat audit mulai | `46aa35f` (merge PR #6) |
| Rilis terpasang terakhir yang dipublikasikan | **v1.0.12** — tag `v1.0.12` → `a32b1b8` (merge PR #5), APK `Vaultline-v1.0.12-release.apk` |
| Tag sebelumnya | `v1.0.11` → `9c53a26` |
| PR overhaul UI umum | **PR #4 MERGED** (`7fc84a3`) — tetapi lihat §2: segmen overhaul-nya tidak menyentuh Beranda/nav/tema-bentuk |
| PR YTM | **PR #6 MERGED** (`46aa35f`) — persistensi antrean masuk `main` **setelah** v1.0.12 terbit, jadi APK v1.0.12 **tidak** memuatnya |
| PR rilis v1.0.12 | PR #5 MERGED (`a32b1b8`) |
| Versi di `app/build.gradle.kts` saat audit | `versionCode 13`, `versionName "1.0.12"` |
| Pre-overhaul baseline | `c8ee7b6` |
| Basis bersih Phase 2 | `main` terbaru di atas branch sesi ini (kedua PR sudah merged; tidak ada PR terbuka yang bertabrakan) |

**Diagnosis forensik APK "tidak berubah":** APK v1.0.12 memang memuat commit overhaul
PR #4 — tetapi diff segmen overhaul (`git diff --name-only c8ee7b6..82359e2`) **tidak
memuat `HomeScreen.kt`, `MainActivity.kt`, maupun `Components.kt` sama sekali**; `Theme.kt`
hanya bertambah 1 baris (provider `LocalVaultColors`). Overhaul menokenisasi layar sekunder
(Transfers/Files/Bots/Importer/Sync/Settings/dll.) dan membangun library `Vault*`, tetapi
Beranda, bottom-nav, dan default bentuk/warna tema tidak pernah diubah. Screenshot pengguna
konsisten persis dengan kode Beranda saat ini (§2).

## 1. Baseline grep terprogram (sebelum perbaikan)

Dihitung dari `app/src/main/java` (Kotlin), dipisah non-YTM vs `music/`:

| Pola | Total | Non-YTM | YTM |
|---|---|---|---|
| `dynamicDark/LightColorScheme` | 3 | 3 | 0 |
| `CircleShape` | 179 | 135 | 44 |
| `RoundedCornerShape(50…)` | 0 | 0 | 0 |
| `RoundedCornerShape(20–32.dp)` | 11 | 7 | 4 |
| Raw M3 (`Button/Card/chip/NavigationBar/ModalBottomSheet(`) | 144 | 114 | 30 |
| `Color(0x…)` | 313 | 268* | 45 |
| `shadowElevation >= 4.dp` | 4 | 2 | 2 |
| `rememberInfiniteTransition` | 5 | 3 | 2 |

\*268 termasuk file `ui/theme/` (12 palet terdefinisi sah). Di luar `ui/theme/`, hasil audit
misi sebelumnya tetap berlaku: hex hanya pada pengecualian media terdokumentasi.

**Call-site `Vault*` di luar file definisinya** (2026-12-31, terprogram):
`VaultRadii` 66 · `VaultMetricTile` 4 · `VaultProgressBar` 4 · `VaultProtocolChip` 4 ·
`VaultFilterChip` 2 (≈1 call-site) · `VaultConfirmDialog` 2 (≈1) · `VaultWriteGateBanner` 2 (≈1) ·
`VaultSpeedSparkline` 2 (≈1) · `VaultSpacing` 2 ·
**`VaultColors`, `VaultTypography`, `VaultMotion`, `VaultElevation`, `VaultSectionHeader`,
`VaultStatusBadge`, `VaultListRow`, `VaultPrimary/Secondary/Ghost/DangerButton`,
`VaultIconButton`, `VaultTextField`, `VaultSearchBar`, `VaultPanel`, `VaultLoadingState`,
`VaultErrorState` = 0 call-site produksi.** → Ini akar "tokens written without wiring":
library dibangun, layar utama tidak pernah memakainya.

## 2. Audit A — UI Umum Vaultline (per layar rendering)

Rantai render: `MainActivity` → `VaultlineTheme` (Theme.kt:258) → `MaterialTheme(shapes = VaultlineShapes)` (Theme.kt:301).

### A-1. Tema root — P1

- **Bentuk M3 lunak masih jadi default material:** `VaultlineShapes` (Theme.kt:83) =
  `extraSmall 6 / small 12 / medium 16 / large 22 / extraLarge 28.dp`. Komponen M3 tanpa
  shape eksplisit mewarisi ini; bentuk presisi 4/6/10/14 tidak pernah di-bridge.
  `MaterialTheme.shapes` tidak direferensikan eksplisit (0 call-site) — nilainya hanya bekerja
  lewat default internal M3, persis celah yang membuat layar lama tampak "vanilla".
- **Dynamic color:** `VaultlineTheme(dynamicColor = false)` (Theme.kt:262) dan model
  `AppSettingsSnapshot.dynamicColor = false` (`core/model/.../DomainModels.kt:548`) — default
  kode memang OFF, dan toggle opt-in ada di Settings. Jalur dynamic (`Theme.kt:273-274`)
  tetap hidup; pengguna dengan nilai tersimpan `true` dari build lama tetap menerima skema
  pastel sistem. Klasifikasi: **PARTIAL** (default benar, migrasi nilai tersimpan tidak ada;
  dibuktikan dengan test default, bukan dengan menghapus jalur opt-in).
- **Palet pastel:** palet default BLUE: `lightPrimary #2356B8` dalam, tetapi tombol terisi
  (`primary`) di mode gelap memakai `darkPrimary #93B4F5` (Color.kt:48) — biru muda pastel
  persis yang terlihat pada tombol "Impor Teldrive" screenshot. Bukan `#A8C7FA` dynamic,
  tetapi efek visualnya sama: pil biru pastel. Perbaikan sesi ini pada bentuk + indikator
  nav + pemakaian warna peran yang benar di Beranda, bukan mengganti palet pilihan pengguna.

### A-2. Beranda (`HomeScreen.kt`, 986 baris) — P1 (persis screenshot)

Overhaul tidak pernah menyentuh file ini. Defek terkonfirmasi per baris:

| Defek screenshot | Bukti kode |
|---|---|
| Pill akun `Masuk`/`Belum diatur` (lingkaran penuh) | `Surface(shape = CircleShape)` HomeScreen:227 + `.clip(CircleShape)`:236; pill kanal `CircleShape`:324 |
| Tombol Refresh lingkaran | `Surface(shape = CircleShape)` :264 membungkus `IconButton` |
| Kartu `Ukuran Katalog` bantal besar tanpa border 1.dp | `shape = RoundedCornerShape(VaultlineExpressiveShapes.cardHero)` :292 (28.dp); `Surface` tanpa `border=` |
| Kotak-kotak `0 Berkas/0 Folder/0 Bagian` bersarang | `HeroStatTile` :697 — `Surface` 16.dp terpisah per statistik (:705) |
| `Perjenis berkas` 6 warna pelangi bersarang | `StorageCategoryTile` :733/:776 (16.dp), dot+tint `accentColor` per kategori (:790); warna dari `CategoryVideoColor #4A7FE6` dst. (Color.kt:336-340); 2-kolom `chunked(2)` di :405 |
| `Impor Teldrive` pil biru pastel | `ExpressiveActionPill` :838 — `clip(CircleShape)`:852, `shape = CircleShape`:859, `bg = primary` :844 |
| `Hubungkan` pil gelap | `ExpressiveActionPill(isPrimary=false)` :880an, `surfaceContainerHigh` pil yang sama |
| Chip `Bot 0`/`Sinkron 0`/`Sampah 0` pil penuh | `PulseChip` :880 — `clip(CircleShape)`:893, `shape = CircleShape`:900, highlight `primaryContainer.copy(alpha=0.72)` |
| (Positif) angka sudah `tnum` di tile | `HeroStatTile` memuat `fontFeatureSettings="tnum"` :710; tile kategori memakai `MonoNumericStyle` — dipertahankan |

### A-3. Bottom navigation — P1

`DockedBottomNavBar` (Components.kt:188) adalah nav kustom, tetapi indikator aktifnya adalah
**pil `CircleShape` selebar 52.dp berwarna `primaryContainer`** (Components.kt:266-270) —
persis pil biru pada screenshot. `Surface` luar tanpa garis atas 1.dp; ikon aktif bertinta
`onPrimaryContainer` di atas pil. Tidak ada `NavigationBar` M3 di jalur ini (nav rail tablet
di MainActivity terpisah dan sudah presisi).

### A-4. Layar utilitas lain — P2 (sampel terverifikasi)

Tokenisasi overhaul memang nyata di layar sekunder (`VaultRadii` 66 call-site non-YTM;
Transfers memakai metric tile/progress/sparkline/chip protokol), tetapi sisa default M3 besar:
`CircleShape` non-YTM tersebar (CleanerSettingsDiagnostics 26 kemunculan, ExtensionsScreens 15,
BotsAndChannels 13, Auth 11, SyncBackupTrash 11 — campuran dot/swatch sah vs tombol utilitas
yang harus ditokenisasi), raw M3 114 kemunculan non-YTM, dan `VaultlineExpressiveShapes`
(22–28.dp) masih menjadi bahasa permukaan banyak kartu. `shadowElevation >= 4.dp` non-YTM
hanya 2 (FAB/menu terapung — pengecualian terdokumentasi). Klasifikasi per layar ada di
map remediasi §4; target sesi ini: Beranda + nav + tema (P1) tuntas, sisa `CircleShape`
utilitas pada tombol/chip/kartu layar non-YTM dikonversi, dan sisanya (avatar/dot/swatch/
spinner/FAB) dicatat sebagai pengecualian sah.

## 3. Audit B — YTM Client (full-stack + Hybrid 2-Zone reality check)

Verifikasi ulang atas klaim blueprint misi YTM terhadap kode saat ini (bukan kepercayaan dokumen):

### B-1. Engineering — SOLID dengan dua PARTIAL lama (bukan regresi baru)

Terkonfirmasi ulang: resolver fallback chain + diagnostics tanpa URL (`InnerTubeClient`),
preload/crossfade/gapless (`MusicViewModel:837,913`), SponsorBlock, EQ/speed/skip-silence/
normalization/sleep-timer ter-wire ke engine, `MediaSessionService` manifest `mediaPlayback`
+ izin FGS, audio-focus via atribut engine, queue math berjangkar + drag reorder,
lirik multi-provider (BetterLyrics/KuGou/LRCLIB) dengan **binary search** (`MusicPlayerPanels:1938`),
offset persisten, download `.part`→rename, auth tersegel Keystore (`MusicAuthManager:153`),
Stats nyata tanpa URL. Tidak ada fake toggle (satu `onClick={}` = konsumsi klik scrim Settings).
Gap lama tetap: **proxy MISSING, toggle Songs/Video MISSING, Smart Shuffle MISSING** (blueprint),
tick posisi global PARTIAL (P2-4 lama). Persistensi antrean (fix misi YTM) terverifikasi ada di kode.

### B-2. Zone A YTM — PARTIAL (temuan baru sesi ini)

Seluruh `music/` memakai **0** komponen/token `Vault*` (call-site 0 di semua nama `Vault*`).
Permukaan utilitas YTM masih bahasa expressive lama: `RoundedCornerShape(16/18.dp)` bertebaran
di `MusicScreen` (≥10 titik), `VaultlineExpressiveShapes.dialog` untuk dialog musik
(MusicScreen:611,660), `CircleShape` 44 kemunculan (avatar/dots sah bercampur chip/tombol).
Secara visual ini berarti Home/Search/Library YTM **bukan** Precision Utility — temuan ini
sejalan dengan keluhan screenshot untuk mini-player.

### B-3. Zone B YTM — PARTIAL

- **Mini-Player** (`DockedMusicMiniPlayer`, MusicPlayerSheet:140): belum ada border 1.dp
  (Surface gradien tanpa `border`), wadah `RoundedCornerShape(14.dp)` mengambang (:177),
  artwork `34→44.dp` clip 9.dp, progress dihitung dari `state.positionMs` pada level komposisi
  (:168) sehingga seluruh dock recompose per tick — belum memakai `VaultProgressBar`/draw-phase.
  Scrim gradien artwork-teredam (`lerp` 0.58/0.62) sudah benar arahnya.
- **Now Playing**: scrim palette `lerp` nyata ada (PlayerSheet:339, DEFAULT 0.36) — lebih
  bertintakan daripada mini-player; tidak ada blur bertumpuk. Seekbar sudah memakai pola
  `rememberUpdatedState` lokal (:1361). Kontras art terang belum terverifikasi perangkat.
- **Synced Lyrics**: sudah kuat — binary search + `derivedStateOf`, sapuan kata via `LyricWord`,
  sub-line romanisasi, offset persisten, tanpa border per-baris. Tidak diubah perilakunya sesi ini
  selain konsistensi radius/angka bila tersentuh.

## 4. Ledger P0–P3 & peta remediasi (Phase 2)

| ID | Temuan | Prioritas | Perbaikan sesi ini |
|---|---|---|---|
| A-1a | `MaterialTheme.shapes` lunak 6/12/16/22/28 | P1 | Bridge ke `VaultRadii` 4/6/10/14/14 (Theme.kt) |
| A-1b | Jalur dynamic-color hidup (default kode OFF; nilai tersimpan lama bisa ON) | P2 | Pertahankan opt-in; buktikan default OFF via test model+tema; dokumentasikan |
| A-2 | Beranda: semua pil/kotak/pelangi di atas | **P1** | Tulis ulang presentasi Beranda: status tag 6.dp berborder, refresh kotak 6.dp, panel katalog 10.dp+1.dp, strip statistik hairline, Perjenis hairline-rows tanpa warna pelangi, CTA `VaultPrimary/SecondaryButton`, chip `VaultStatusBadge`/`VaultFilterChip`-style 6.dp |
| A-3 | Nav: indikator pil `primaryContainer` | **P1** | Indikator top-hairline 2.dp + label/ikon tegas; `Surface` berborder atas 1.dp |
| A-4 | Sisa `CircleShape` utilitas layar sekunder | P2 | Konversi tombol/chip/kartu (bukan avatar/dot/swatch/spinner/FAB) ke `VaultRadii.control/card` |
| A-5 | Library `Vault*` mati (14 nama, 0 call-site) | P1 | Wire ke Beranda/nav/Settings/Files/dialog internal; yang tetap tak terpakai dihapus |
| B-2 | Zone A YTM 0 `Vault*`, radius expressive 16–28 | P2 | Chip/tombol utilitas YTM → `VaultRadii.control`, panel → `card` berborder |
| B-3a | Mini-player tanpa border, radius 14, progress per-tick | P1 | Border 1.dp + radius `card`, artwork `control`, progress via `VaultProgressBar {}` |
| B-3b | Scrim Now Playing DEFAULT terlalu bertinta (0.36) | P3 | Naikkan redaman ke ±0.55 (satu konstanta lerp) |
| B-1 | Proxy/Songs-Video/SmartShuffle/eksplisit/scrobble | P3 | Tetap blueprint — tidak ada toggle palsu |
| B-1 | Tick posisi global | P2 | Blueprint P2-4 lama; mini-player dikurangi recompose-nya via draw-phase progress |

### Bukti yang akan diverifikasi ulang di Phase 3 (target terukur)

dynamic scheme tak aktif-by-default (test) · `CircleShape` pada tombol/chip/kartu/nav utilitas
= 0 (avatar/dot/swatch/spinner/FAB didokumentasikan) · hex di luar `ui/theme/` = 0 ·
rainbow `Perjenis` = 0 · `Vault*` mati = 0 · orphan testTag/route/string = 0 di kedua parity ·
diff `core/*` sesi = kosong.

## 5. Kontrak paritas

`docs/UI-FEATURE-PARITY.md` dan `docs/YTM-FEATURE-PARITY.md` diverifikasi sebagai baseline
sebelum edit (angka Fase 1 misi sebelumnya masih berlaku untuk testTag/string; entri
RELOCATED/FIXED baru ditambahkan pada Phase 3 mengikuti perubahan nyata). Migrasi teks:
tidak ada string key baru yang direncanakan — semua label memakai key existing EN/ID.


## 6. Hasil Pasca-Remediasi (Fase 3, terprogram)

| Bukti | Sebelum | Sesudah |
|---|---|---|
| `MaterialTheme.shapes` | 6/12/16/22/28.dp | **4/6/10/14/14.dp** (jembatan `VaultRadii`, Theme.kt) |
| `VaultlineExpressiveShapes` maks | 28.dp (+`pill` 999) | **14.dp**, `pill` dihapus |
| `CircleShape` tombol/chip/kartu utilitas (non-YTM) | ~67 titik `shape = CircleShape` | **0** (sisa hanya pengecualian terdokumentasi: dot status 7–10.dp, avatar 48.dp, swatch palet ≤22.dp, lencana centang galeri, indikator pull-refresh 44.dp, bar komposisi 6.dp, kontrol transport media) |
| `RoundedCornerShape(20–32.dp)` non-YTM | 7 | **1** (poster audio 188.dp di pemutar media — media hero, pengecualian terdokumentasi) |
| Warna kategori pelangi | 5 nilai `Category*Color` + pemakaian Beranda/Cleaner/ikon | **0 referensi** (dihapus dari Color.kt) |
| `Color(0x…)` di luar `ui/theme/` (non-YTM) | 0 (sudah bersih) | **0** |
| Komponen `Vault*` mati | 8 nama 0 call-site | **0** (7 dihapus, sisanya di-wire: `VaultPanel` katalog, `VaultSearchBar` Kanal, `VaultDangerButton`, `VaultSecondaryButton`, `VaultStatusBadge`, `VaultTextField`, `VaultIconButton`, `VaultLoadingState`) |
| testTag literal | 250 | **250 = 250, himpunan identik** vs `1fa6f04` (DROPPED 0, ADDED 0) |
| String EN/ID · `music_*` | 1221 · 465 | **1221 = 1221 · 465 = 465** |
| Diff `core/*` sesi ini | — | **kosong** (`git diff 1fa6f04..HEAD -- core/`) |
| Default dynamic color | kode false, tak teruji | false + terkunci `PrecisionThemeDefaultsTest` (model + radii + `tnum`) |
| YTM Zone A radius 16–24.dp | 41 titik | **0** (ke `VaultRadii.card/sheet/control`) |
| Mini-player | tanpa border, progress per-tick komposisi | border 1.dp + `VaultProgressBar {}` draw-phase |
| Scrim Now Playing DEFAULT | lerp 0.36 | **0.55** (mid 0.58, bottom 0.70) |

Render visual: sandbox tanpa JDK/emulator — kebenaran visual dititipkan ke CI (Robolectric/lint)
+ smoke test fisik pengguna (daftar di laporan akhir PR). Tidak ada klaim screenshot palsu.

## 7. Audit Ulang Total + Remediasi v1.0.14 (2027-01-01, pasca-rilis v1.0.13)

Audit ulang baris-per-baris sebelum instalasi membuktikan sebagian klaim absolut \u00a76
tidak bertahan pada definisi ketat. Temuan dan perbaikan v1.0.14:

| Temuan audit ulang | Perbaikan v1.0.14 |
|---|---|
| Radius >14.dp definitif di 8 situs (sheet YTM 28, FileProperties 18x3, FAB Files 28/18, QR 16, galeri 16, HUD media 18) | Semua ke token `VaultRadii` (maks 14.dp). Satu-satunya >14 tersisa: poster audio 32.dp, pengecualian hero media terdokumentasi |
| Shadow nonzero di 9 situs (maks 18.dp cover YTM) | Semua `shadowElevation = 0.dp`; `.shadow(...)` YTM dihapus; permukaan pengganti diberi border 1.dp |
| Bentuk persen (emblem blob, squircle 32%, thumbnail 30%, loader 36%) | `SoftEmblemShape`/`VaultlineEmblemShape`/`VaultlineSquircleShape` dihapus; call-site memakai token tetap `card/sheet/control/tag` |
| Fill tonal terpilih `primaryContainer` (connected group, filter chip, baris Files, tile, FAB, loader, swatch, panel notice secondary/tertiary) | State terpilih kini netral (`surfaceContainerHighest/High`) + border aksen 1.dp; panel notice netral ber-border; peringatan memakai nada semantik `vaultWriteEnabledTone()` |
| Border `outlineVariant` hanya ~1,1-1,3:1 terhadap permukaan tetangga | Light `#ADB6C9` (~2,0:1), Dark `#46506B` (~2,0:1), AMOLED `#424C66` (~2,1:1); dikunci `hairlineBordersStayVisibleOnAdjacentSurfaces` (>=1,6:1) |
| Kode mati tersisa (`VaultlineAnimatedCount`, `EmptyStateCard`, `matteHairlineBorder`) | Dihapus |
| Progress determinate palsu 0,52/0,55 saat sibuk (Importer/Bots/Extensions) | Parameter `indeterminate` baru pada `VaultlineWavyLinearProgressIndicator` (sweep animasi + semantics indeterminate); call-site sibuk memakainya |
| Toggle lirik lingkaran 40.dp; drag-handle & bar tipis `CircleShape` di luar kategori sah | Toggle ke `VaultRadii.control`, handle/bar ke `VaultRadii.tag`. `CircleShape` tersisa hanya kategori terdokumentasi: avatar, dot status/badge, swatch aksen, lencana media, transport tengah, ujung track 3.dp |
| `tnum` hanya di display + mono | `tnum` ditambahkan ke seluruh skala tipografi `VaultlineTypography` + label waktu seekbar YTM (alpha 0,58 -> 0,75) |
| Tombol Impor/Hubungkan Beranda 6.dp (spek lama 8.dp) | Parameter `shape` pada `VaultPrimary/SecondaryButton`; Beranda memakai 8.dp |
| Rail tablet: indikator pill pastel default M3 | Rail kustom netral (garis indikator 24x2dp seperti docked nav, hairline tepi, dot badge + semantics berhitung, testTag `rail_*` dipertahankan) |
| Layar boot selalu tema gelap default | Boot memakai `ThemeMode.SYSTEM` |
| Banner write-gate selalu `readOnly=false` hardcode | **Di-wire sungguhan**: field `AppSettingsSnapshot.readOnlyMode` (default false, JSON lama tetap ter-decode) + toggle Settings + `DriveEngine.readOnlyProvider` membaca settings yang sama sehingga pemanggilan tulis benar-benar diblokir WriteGate saat aktif. Ini pengecualian disengaja-terdokumentasi terhadap lock \u00a76 \u201cdiff core kosong\u201d (2 berkas, perilaku default identik) |
| Search Beranda/Berkas borderless transparan | `unfocusedBorderColor = outlineVariant` |

Sisa yang jujur diakui (bukan disembunyikan): poster audio 32.dp (hero media);
cakupan `MonoCodeStyle` belum menyeluruh; terjemahan lirik tidak ada (keputusan
desain bahasa-utama); kontras label waktu YTM di atas artwork terang bergantung
cover; tidak ada bukti visual lokal (sandbox tanpa JDK/emulator) \u2014 smoke fisik
tetap wajib.
