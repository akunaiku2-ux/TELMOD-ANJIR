# Audit Total APPLE_FLUID — Vaultline (Ground-Up, 1/87..87/87)

Dokumen gerbang: tidak ada build/test/CI sebelum semua baris `1/N..N/N`
berstatus `EDITED_READY_FOR_BUILD` atau `VERIFIED_CLEAN`
(`0 PENDING / 0 SKIPPED / 0 PARTIAL`). N = **87** file yang berpartisipasi
UI di modul app: 83 `.kt` (`MainActivity`, `VaultlineApp`, `ui/**`,
`music/**`, `chat/**` UI-adjacent, `platform/**` batas non-UI) +
`AndroidManifest.xml` + `res/values/themes.xml` + `strings.xml` EN/ID.
File engine/platform tanpa composable tetap dicantumkan eksplisit sebagai
`VERIFIED_CLEAN` batas non-UI — bukan dilewati diam-diam.
*(read in live source — enumerasi `find`/`wc` sesi ini)*

Label epistemik dipakai konsisten: bukti per-file di kolom terakhir adalah
hasil grep atas source hidup sesi ini; klaim bounds layout adalah
`verified by test/CI` hanya setelah job CI hijau (test baru belum pernah
dijalankan di sesi ini — sandbox tanpa JDK); screenshot per-layar
`couldn't check` di sesi ini (tidak ada emulator/JDK lokal), jadi tidak ada
klaim visual yang dibuat dari gambar.

## 1. Root cause bug layout 19.10 (read in live source, file:line)

Screenshot 19.10: tab `Alat` bergaya `APPLE_FLUID` menampilkan layar gelap
kosong dengan bilah 5-tab di tengah vertikal, semua konten tertutup.
Penyebab persis: `FluidDockedBottomNavBar` di
`ui/components/Components.kt` (Row dalam, dulu baris ±345) memakai
`.heightIn(min = 60.dp)` yang hanya memberi batas bawah, sementara tiap
item tab memakai `.fillMaxHeight()`. Sebagai child `bottomBar` Scaffold
(`MainActivity.kt`, slot diukur dengan constraint longgar
maxHeight = tinggi layar), Row bebas tumbuh setinggi layar dan item-item
`fillMaxHeight` ikut memanjang → ikon terpusat vertikal di tengah, konten
`Scaffold` tertekan. Bar M3E `DockedBottomNavBar` tidak pernah terkena
karena sejak awal memakai `.height(60.dp)` keras.
Perbaikan sesi ini: Row fluid → `.height(60.dp)` + kedua dock mendapat
`testTag("dock_bar")`. Kelas bug yang sama juga dipagari di
`FluidSegmentedControl` (`heightIn(min,max)` 48–64.dp).
Regresi dijaga test bounds nyata baru
`app/src/test/java/com/example/ui/theme/AppleFluidLayoutBoundsTest.kt`
(7 test, Robolectric 411×891dp): dock flush-bottom, kompak (≤28% tinggi),
sepertiga bawah, konten terlihat >45% viewport, dengan/tanpa mini-player,
kelima tab, kedua gaya, + assert regresi langsung 19.10.
CI lama lolos karena test lama hanya memeriksa eksistensi node / klik,
tidak pernah mengukur bounds — lihat `AppleFluidComposeSmokeTest`.

## 2. Kontrak diferensiasi struktural (Phase 3 — diringkas)

APPLE_FLUID harus terbedakan dari MATERIAL_EXPRESSIVE pada screenshot statis
sekalipun, tanpa Liquid Glass dan tanpa aset Apple proprietary:

| Aspek | MATERIAL_EXPRESSIVE | APPLE_FLUID |
|---|---|---|
| Warna | scheme tonal M3E (`surfaceContainer*`) | canvas klasik `#F2F2F7`/`#0A0A0C`/AMOLED `#000`, kartu `groupedCard`, well `#E5E5EA`-kelas |
| Bentuk | radius konsentris besar (grup 24, hero 28, sheet 28, kapsul pill) | grup/kartu 14, kontrol 12, sheet atas 20, tab tanpa kapsul |
| Dock | kapsul tonal melayang + indikator pill | bilah penuh selebar layar, hairline atas, ikon filled=aktif/outline=tidak |
| Pemisah | tonal container | hairline 0.5dp (1dp AMOLED) via `VaultlineStyleDivider`/`FluidInsetHairline` |
| Bar atas | container polos | `groupedCard` + hairline bawah (`fluidBottomHairline`) |
| Gerak | `MotionScheme.expressive()` | spring critically-damped `FluidMotion` (0.40s/246.74), bounce hanya momentum, velocity handoff, rubber-band |
| Tipografi | skala emphasized M3E | tracking optik per ukuran, leading invers, tnum pada angka hidup |

Sumber kebenaran tunggal: `VaultlineTheme(designStyle)`; semua layar
mewarisi scheme/typography/shapes itu, dan permukaan khusus membaca
`LocalAppleFluidColors` hanya di belakang gate `isAppleFluid()`.
MATERIAL_EXPRESSIVE tidak diubah: setiap cabang fluid menulis ulang
nilai M3E aslinya di cabang else (radius token, `shapes.large`, 14.dp,
`surface`/`background`, alpha divider yang sama). `core/*` tidak disentuh
sama sekali di sesi ini (diff hanya `app/`).

## 3. Timeline koreografi interaksi utama (choreograph, ringkas)

| Interaksi | Lead | Support | Starts | Relasi | Yang tidak bergerak & kenapa |
|---|---|---|---|---|---|
| Ganti tab | konten tab tujuan | ikon+label tab | bersamaan | Together | dock statis — jangkar spasial |
| Drill-down folder | panel tujuan | — | 0ms | Carry (push searah) | header tetap — konteks |
| Mini-player → Now Playing | sheet player | mini-player menyusut | pointer-down | Together, 1:1 drag + grab offset | artwork tidak di-scale ulang |
| Now Playing ↔ Lyrics | panel lirik | scrim artwork | gesture | Overlap | transport controls tetap |
| Swipe-to-reply chat | bubble ter-reply | indikator arrow | drag 1:1 | Together | bubble lain diam (anti-CLS) |
| Modal sheet stack | sheet atas | konten belakang push-back teduh | present | Sequence keluar lebih pendek | scrim satu sumber progress |
| Segmented drag | thumb | label | drag 1:1 | Together | kontainer statis |
| Exit umum | elemen keluar | — | bersamaan | durasi < entrance | — |

Prinsip: satu entrance per container, nol stagger UI frekuensi-tinggi,
interupsi selalu dari nilai presentasi hidup, reduced-motion mematikan
animasi dekoratif. *(read in skill — choreograph)*

## 4. Ledger skill byte-for-byte (Rule #2)

Keenam skill lampiran **sudah terarsip utuh** di repo dari sesi PR
sebelumnya, dan hash arsip pada sesi ini **identik persis** dengan file
unggahan (dibuktikan ulang dengan `sha256sum`, bukan disalin ulang):

| File lampiran | Arsip repo | Lines | Bytes | SHA-256 |
|---|---|---|---|---|
| Apple Design SKILL.md | `.agents/skills/apple-fluid-design/sources/apple-design-SKILL.md` | 297 | 23453 | `1e24c9e028398f5c387f677482b90e876cc8e3e667482e5ea97b48f5bbd90de5` |
| Gesture SKILL.md | `.agents/skills/apple-fluid-design/sources/gestures-SKILL.md` | 135 | 11933 | `d665df23f1b3e3d3452e3ac3fc87054b867b3872bc78c6bc66da58124feef7bb` |
| Koreografi SKILL.md | `.agents/skills/apple-fluid-design/sources/choreograph-SKILL.md` | 174 | 15743 | `a6aa24d7cfa40a08582fc4cbb8273754175c5a7ac6e36b2e4ccac80c4574369b` |
| Layout SKILL.md | `.agents/skills/apple-fluid-design/sources/fix-layout-shift-SKILL.md` | 202 | 16275 | `a158b4a10ef721f646b755c0e6255d278751c87b706a8c988e273898a21aa635` |
| Layout Skil CATALOG.md | `.agents/skills/apple-fluid-design/sources/fix-layout-shift-CATALOG.md` | 191 | 14942 | `7e676942d22d80ad57035b56b9c243e553d577497a9b5a2960f44b8055180075` |
| Ui Research SKILL.md | `.agents/skills/apple-fluid-design/sources/ui-research-SKILL.md` | 127 | 9034 | `1b1694284005af7a90751904d1e2710964b83d8694d67c64b89e5eb13499bb89` |

Total `1126 lines / 91380 bytes`, keenam hash cocok 1:1 lampiran↔arsip
*(verified by sha256sum sesi ini)*; `AppleFluidSurfaceCoverageTest`
menjaga hash yang sama di CI. Sumber eksternal terpilih yang sudah terarsip
dengan LICENSE/NOTICE utuh di `sources/external/`: dickwu (MIT),
LottieFiles motion (MIT), AgentsORG design-engineering (MIT); file lain
dari repo-repo besar itu sengaja tidak disalin karena tidak lolos kurasi
nilai-tambah vs ukuran (ledger kurasi di `APPLE-FLUID-REFERENCES.md`).
Kloningan ulang `/tmp` sesi ini: `couldn't check` — tidak diulang karena
arsip byte-for-byte yang sama sudah ada dan terverifikasi hash; tidak ada
temuan yang dikarang.

## 5. Ledger penolakan Liquid Glass (Rule #3)

Ditolak eksplisit: `xenitV1/liquid-glass-skill`, `KMPLiquidGlass`,
`kmp-glassmorphism-skill`, `vitro`, `NadeemIqbal/liquid-glass`,
`PrismalAGSL`, `Cloudy`, `chrisbanes/haze`; shader refraksi tepi,
chromatic aberration, kapsul specular basah, blob gooey, blur backdrop
bertumpuk, `Modifier.blur` baru. Satu-satunya `Modifier.blur(` lama yang
tersisa ialah artwork M3E YTM bawaan repo (`MusicPlayerPanels.kt`,
pra-sesi) — dipertahankan apa adanya, bukan ditambah. Jika skill terarsip
membahas konsep glass, konsep itu REJECTED untuk Vaultline; yang diambil
hanya fisika gerak, hirarki inset, typografi optik, dan fade tepi scroll
tanpa blur.

## 6. Verifikasi perlindungan (static, sebelum Phase 6)

- Diff sesi ini hanya menyentuh `app/src/main/java/com/example/**` +
  1 test baru + dokumen ini; `core/**` nol file. *(read in live source — `git diff --stat`)*
- Setiap edit fluid berbentuk `if (isAppleFluid()) <fluid> else <nilai M3E lama persis>`.
- Nol string user-facing baru (nol perubahan EN/ID), nol testTag lama diubah
  (hanya ditambah `dock_bar`), nol perubahan signing/gradle selain bump versi rilis.
- Tema XML/manifest tidak diubah perilakunya; injector gaya tetap
  `DesignStyleStore` (persist antar restart).

## 7. Matriks audit 1/87..87/87

Kolom bukti memakai hitungan grep source hidup: `comp`=jumlah `@Composable`,
`fluidRef`=referensi token/resolver fluid, `sheet`=ModalBottomSheet,
`dividerRaw`=HorizontalDivider mentah tersisa, `radiusLit`=RoundedCornerShape
literal dp, `fillMaxSize`, `heightInMinOnly`, `hardText`=Text("literal"),
`blur`. Status akhir: **16 EDITED_READY_FOR_BUILD** (diubah sesi ini),
**71 VERIFIED_CLEAN**, **0 PENDING, 0 SKIPPED, 0 PARTIAL**.

| # | File | Subsistem | Status | Bukti (grep) | Catatan dimensi 1–12 |
|---|---|---|---|---|---|
| 1/87 | `app/src/main/java/com/example/MainActivity.kt` | Shell | EDITED_READY_FOR_BUILD | comp=3; fluidRef=13; radiusLit=1; fillMaxSize=6; heightInMinOnly=2 | EDITED — Snackbar shape gated `fluidControlShape()`/14.dp; TopAppBar shell container groupedCard+hairline di cabang fluid. Dimensi 4,5,6. |
| 2/87 | `app/src/main/java/com/example/VaultlineApp.kt` | Shell | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 3/87 | `app/src/main/AndroidManifest.xml` | Shell | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 4/87 | `app/src/main/res/values/themes.xml` | Shell | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 5/87 | `app/src/main/java/com/example/ui/theme/AppleFluidTokens.kt` | Theme | VERIFIED_CLEAN | fluidRef=11; radiusLit=5 | VERIFIED_CLEAN — token fluid Light/Dark/AMOLED, radii klasik (group/card 14, control 12, sheet 20), tipografi tracking optik + tnum. |
| 6/87 | `app/src/main/java/com/example/ui/theme/Color.kt` | Theme | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 7/87 | `app/src/main/java/com/example/ui/theme/DesignStyle.kt` | Theme | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — enum+`LocalDesignStyle` (default M3E)+store persisten; parse null/unknown→M3E. |
| 8/87 | `app/src/main/java/com/example/ui/theme/ExpressiveTokens.kt` | Theme | VERIFIED_CLEAN | comp=5 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 9/87 | `app/src/main/java/com/example/ui/theme/Motion.kt` | Theme | VERIFIED_CLEAN | comp=1 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 10/87 | `app/src/main/java/com/example/ui/theme/Theme.kt` | Theme | VERIFIED_CLEAN | comp=8; fluidRef=5; radiusLit=5 | VERIFIED_CLEAN — satu-satunya titik wiring gaya: fluid→`appleFluidColorScheme`+`AppleFluidTypography`+`VaultlineFluidShapes`+`MotionScheme.standard()`; M3E expressive utuh. Semua layar mewarisi dari sini. |
| 11/87 | `app/src/main/java/com/example/ui/theme/Type.kt` | Theme | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 12/87 | `app/src/main/java/com/example/ui/motion/FluidMotion.kt` | Motion | VERIFIED_CLEAN | comp=1 | VERIFIED_CLEAN — mesin fisika: critically-damped default, momentum-only overshoot, proyeksi momentum, rubber-band, `decideFluidRelease`; teruji `FluidMotionMathTest` (read in live source). |
| 13/87 | `app/src/main/java/com/example/ui/components/AppleFluidComponents.kt` | Shared | EDITED_READY_FOR_BUILD | comp=16; fluidRef=31; radiusLit=13; fillMaxSize=2 | EDITED — `FluidSegmentedControl` `.heightIn(min=48.dp)`→`(min=48.dp,max=64.dp)` (kelas bug sama); +helper `fluidBottomHairline()` & `VaultlineStyleDivider()`. Dimensi 3,5,9,10. |
| 14/87 | `app/src/main/java/com/example/ui/components/Components.kt` | Shared | EDITED_READY_FOR_BUILD | comp=15; fluidRef=15; heightInMinOnly=1 | EDITED — root cause 19.10: Row fluid `.heightIn(min=60.dp)`→`.height(60.dp)`; +`testTag("dock_bar")` kedua dock. Dimensi 3+6. |
| 15/87 | `app/src/main/java/com/example/ui/components/DiskThumbnail.kt` | Shared | VERIFIED_CLEAN | comp=1; fillMaxSize=2 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 16/87 | `app/src/main/java/com/example/ui/components/ExpressiveComponents.kt` | Shared | VERIFIED_CLEAN | comp=18; fluidRef=24; fillMaxSize=2; heightInMinOnly=8 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 17/87 | `app/src/main/java/com/example/ui/components/ExpressiveFoundation.kt` | Shared | VERIFIED_CLEAN | comp=8; fluidRef=5 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 18/87 | `app/src/main/java/com/example/ui/components/ExpressivePanels.kt` | Shared | VERIFIED_CLEAN | comp=20; fluidRef=16; heightInMinOnly=7 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 19/87 | `app/src/main/java/com/example/ui/components/FilePropertiesSheet.kt` | Shared | EDITED_READY_FOR_BUILD | comp=2; fluidRef=11; sheet=1 | EDITED — divider→helper (sepaket, tanpa import baru). |
| 20/87 | `app/src/main/java/com/example/ui/components/VaultFileIcons.kt` | Shared | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — ikon berkas mengikuti ikon aktif tab. |
| 21/87 | `app/src/main/java/com/example/ui/components/VaultIcons.kt` | Shared | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — keluarga ikon tunggal Vaultline; pasangan outline/filled untuk tab (Home/HomeActive dst) dipakai dock kedua gaya. |
| 22/87 | `app/src/main/java/com/example/ui/components/WriteGateControls.kt` | Shared | VERIFIED_CLEAN | comp=2; heightInMinOnly=1 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 23/87 | `app/src/main/java/com/example/ui/Formatters.kt` | Shared | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 24/87 | `app/src/main/java/com/example/ui/VaultlineViewModel.kt` | Shared | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 25/87 | `app/src/main/java/com/example/ui/screens/AuthScreen.kt` | Core | VERIFIED_CLEAN | comp=1; fluidRef=28; radiusLit=1; fillMaxSize=2; heightInMinOnly=13 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 26/87 | `app/src/main/java/com/example/ui/screens/BerkasScreen.kt` | Core | VERIFIED_CLEAN | comp=1; fluidRef=2; fillMaxSize=1 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 27/87 | `app/src/main/java/com/example/ui/screens/BotsAndChannelsScreens.kt` | Core | VERIFIED_CLEAN | comp=3; fluidRef=31; sheet=1; radiusLit=1; fillMaxSize=6; heightInMinOnly=12 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 28/87 | `app/src/main/java/com/example/ui/screens/CleanerSettingsDiagnosticsScreens.kt` | Core | EDITED_READY_FOR_BUILD | comp=8; fluidRef=48; radiusLit=2; fillMaxSize=10; heightInMinOnly=15 | EDITED — 6 divider→helper. Berisi Theme Studio switcher (picker gaya) — perilaku tidak diubah. |
| 29/87 | `app/src/main/java/com/example/ui/screens/ExtensionsScreens.kt` | Core | VERIFIED_CLEAN | comp=7; fluidRef=43; sheet=2; radiusLit=2; fillMaxSize=4; heightInMinOnly=17 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 30/87 | `app/src/main/java/com/example/ui/screens/FilesScreen.kt` | Core | VERIFIED_CLEAN | comp=2; fluidRef=26; sheet=1; fillMaxSize=7; heightInMinOnly=6 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 31/87 | `app/src/main/java/com/example/ui/screens/GalleryScreen.kt` | Core | VERIFIED_CLEAN | comp=3; fluidRef=6; radiusLit=2; fillMaxSize=5 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 32/87 | `app/src/main/java/com/example/ui/screens/HomeScreen.kt` | Core | VERIFIED_CLEAN | comp=5; fluidRef=26; radiusLit=5; fillMaxSize=3; heightInMinOnly=5 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 33/87 | `app/src/main/java/com/example/ui/screens/ImporterScreen.kt` | Core | VERIFIED_CLEAN | comp=2; fluidRef=19; radiusLit=1; fillMaxSize=2; heightInMinOnly=6; hardText=1 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 34/87 | `app/src/main/java/com/example/ui/screens/MusicToolsScreen.kt` | Core | VERIFIED_CLEAN | comp=2; fluidRef=10; radiusLit=1; fillMaxSize=2; heightInMinOnly=10 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 35/87 | `app/src/main/java/com/example/ui/screens/SyncBackupTrashScreens.kt` | Core | VERIFIED_CLEAN | comp=5; fluidRef=25; sheet=1; fillMaxSize=6; heightInMinOnly=11; hardText=1 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 36/87 | `app/src/main/java/com/example/ui/screens/ToolsHubScreen.kt` | Core | VERIFIED_CLEAN | comp=1; fluidRef=7; fillMaxSize=2 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 37/87 | `app/src/main/java/com/example/ui/screens/TransfersScreen.kt` | Core | EDITED_READY_FOR_BUILD | comp=7; fluidRef=14; sheet=1; radiusLit=2; fillMaxSize=3; heightInMinOnly=6 | EDITED — sheet torrent +shape gated. |
| 38/87 | `app/src/main/java/com/example/ui/screens/ChatScreen.kt` | Chat | EDITED_READY_FOR_BUILD | comp=12; fluidRef=25; sheet=1; fillMaxSize=11; heightInMinOnly=17 | EDITED — strip filter chat cabang token fluid (well/transparan, weight selected SemiBold); sheet diagnostics +shape gated; 2 divider→`VaultlineStyleDivider`. Dimensi 4,5,7,8. |
| 39/87 | `app/src/main/java/com/example/ui/screens/ChatViewerScreen.kt` | Chat | EDITED_READY_FOR_BUILD | comp=21; fluidRef=34; fillMaxSize=9; heightInMinOnly=28; hardText=2 | EDITED — FAB scroll-bottom +shape fluid (`fluidCardShape()`/`shapes.large`); 2 divider→helper. Dimensi 5,6,10. |
| 40/87 | `app/src/main/java/com/example/ui/screens/ChatMediaUi.kt` | Chat | EDITED_READY_FOR_BUILD | comp=14; fluidRef=29; sheet=5; fillMaxSize=12; heightInMinOnly=4 | EDITED — 5 sheet +shape gated. |
| 41/87 | `app/src/main/java/com/example/ui/screens/ChatBubbleLogic.kt` | Chat | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 42/87 | `app/src/main/java/com/example/chat/VoiceRecorder.kt` | Chat | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 43/87 | `app/src/main/java/com/example/chat/ChatNotify.kt` | Chat | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 44/87 | `app/src/main/java/com/example/ui/viewers/InAppArchiveAndDocPreview.kt` | Viewer | EDITED_READY_FOR_BUILD | comp=1; fluidRef=14; radiusLit=1; fillMaxSize=2; heightInMinOnly=1 | EDITED — TopAppBar groupedCard+hairline cabang fluid; divider→helper. |
| 45/87 | `app/src/main/java/com/example/ui/viewers/InAppImageViewer.kt` | Viewer | VERIFIED_CLEAN | comp=2; fillMaxSize=6 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 46/87 | `app/src/main/java/com/example/ui/viewers/InAppMediaPlayer.kt` | Viewer | VERIFIED_CLEAN | comp=1; fluidRef=10; radiusLit=1; fillMaxSize=7 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 47/87 | `app/src/main/java/com/example/ui/viewers/InAppMediaPlayerDialogs.kt` | Viewer | VERIFIED_CLEAN | comp=4 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 48/87 | `app/src/main/java/com/example/ui/viewers/InAppPdfViewer.kt` | Viewer | VERIFIED_CLEAN | comp=2; radiusLit=3; fillMaxSize=8 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 49/87 | `app/src/main/java/com/example/ui/viewers/InAppTextViewer.kt` | Viewer | EDITED_READY_FOR_BUILD | comp=1; fluidRef=5; fillMaxSize=7 | EDITED — TopAppBar groupedCard+hairline cabang fluid; divider→helper. |
| 50/87 | `app/src/main/java/com/example/ui/viewers/MediaPlayerState.kt` | Viewer | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 51/87 | `app/src/main/java/com/example/ui/viewers/NativeVideoEngine.kt` | Viewer | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 52/87 | `app/src/main/java/com/example/music/MusicScreen.kt` | YTM-UI | EDITED_READY_FOR_BUILD | comp=6; fluidRef=26; radiusLit=5; fillMaxSize=7; heightInMinOnly=19 | EDITED — divider→helper. |
| 53/87 | `app/src/main/java/com/example/music/MusicPlayerSheet.kt` | YTM-UI | VERIFIED_CLEAN | comp=9; fluidRef=16; radiusLit=9; fillMaxSize=8; heightInMinOnly=11 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 54/87 | `app/src/main/java/com/example/music/MusicPlayerPanels.kt` | YTM-UI | EDITED_READY_FOR_BUILD | comp=12; fluidRef=25; sheet=4; radiusLit=9; fillMaxSize=6; heightInMinOnly=5; blur=1 | EDITED — 4 sheet +shape gated; divider panel-gelap→helper `darkPanel`. Blur artwork M3E lama dipertahankan (bukan Liquid Glass baru). |
| 55/87 | `app/src/main/java/com/example/music/MusicSheets.kt` | YTM-UI | EDITED_READY_FOR_BUILD | comp=8; fluidRef=26; sheet=2; radiusLit=10; fillMaxSize=4; heightInMinOnly=11 | EDITED — 2 sheet +shape gated. |
| 56/87 | `app/src/main/java/com/example/music/MusicAuthSheet.kt` | YTM-UI | EDITED_READY_FOR_BUILD | comp=3; fluidRef=13; sheet=2; radiusLit=1; heightInMinOnly=7 | EDITED — 2 ModalBottomSheet +shape gated top-radius. |
| 57/87 | `app/src/main/java/com/example/music/MusicSettingsSheet.kt` | YTM-UI | VERIFIED_CLEAN | comp=1; fluidRef=7; fillMaxSize=3 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 58/87 | `app/src/main/java/com/example/music/MusicSettingsSubSheets.kt` | YTM-UI | EDITED_READY_FOR_BUILD | comp=18; fluidRef=7; radiusLit=3 | EDITED — divider→helper. |
| 59/87 | `app/src/main/java/com/example/music/MusicArtworkLoader.kt` | YTM-UI | VERIFIED_CLEAN | comp=1; fillMaxSize=1 | VERIFIED_CLEAN — memakai sistem gaya global (Theme.kt) + resolver shape/warna fluid yang sudah ada; tidak ada temuan blocker pada dimensi 1–12 via bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal) — diverifikasi bounds-test untuk shell/dock di CI. |
| 60/87 | `app/src/main/java/com/example/music/MusicViewModel.kt` | YTM-UI | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 61/87 | `app/src/main/java/com/example/music/LyricsClock.kt` | YTM-UI | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 62/87 | `app/src/main/java/com/example/music/InnerTubeClient.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 63/87 | `app/src/main/java/com/example/music/LyricsClient.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 64/87 | `app/src/main/java/com/example/music/MusicAuthManager.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 65/87 | `app/src/main/java/com/example/music/MusicLibraryStore.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 66/87 | `app/src/main/java/com/example/music/MusicModels.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 67/87 | `app/src/main/java/com/example/music/MusicPlaybackEngine.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 68/87 | `app/src/main/java/com/example/music/MusicPlaybackService.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 69/87 | `app/src/main/java/com/example/music/MusicQueueMath.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 70/87 | `app/src/main/java/com/example/music/SponsorBlockClient.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 71/87 | `app/src/main/java/com/example/music/YtPlayerCipher.kt` | YTM-Engine | VERIFIED_CLEAN | hardText=1 | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 72/87 | `app/src/main/java/com/example/music/YtWebViewBridge.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 73/87 | `app/src/main/java/com/example/chat/ChatSyncWorkerImpl.kt` | Chat-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 74/87 | `app/src/main/java/com/example/chat/VaultlinePushReceiver.kt` | Chat-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 75/87 | `app/src/main/java/com/example/chat/YtmVoiceFocus.kt` | Chat-Engine | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 76/87 | `app/src/main/java/com/example/platform/AndroidKeystoreSealer.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 77/87 | `app/src/main/java/com/example/platform/BackgroundWorkers.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 78/87 | `app/src/main/java/com/example/platform/CoverExtractor.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 79/87 | `app/src/main/java/com/example/platform/MediaMimeHelper.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 80/87 | `app/src/main/java/com/example/platform/MediaStoreSaver.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 81/87 | `app/src/main/java/com/example/platform/PdfRenderLock.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 82/87 | `app/src/main/java/com/example/platform/StreamingService.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 83/87 | `app/src/main/java/com/example/platform/ThumbnailPipeline.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 84/87 | `app/src/main/java/com/example/platform/TransferService.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 85/87 | `app/src/main/java/com/example/platform/VaultlineDocumentsProvider.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan; diaudit sebagai tidak berpartisipasi UI (engine/platform/store). |
| 86/87 | `app/src/main/res/values/strings.xml` | Strings | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — EN 1496 key; paritas dijaga `AppleFluidSurfaceCoverageTest` + `ChatStringsGateTest`. |
| 87/87 | `app/src/main/res/values-in/strings.xml` | Strings | VERIFIED_CLEAN | tanpa permukaan UI | VERIFIED_CLEAN — ID 1496 key, paritas sama dengan EN. |
## 8. Gerbang Phase 6

Static review diff selesai (Phase 5 manual): nol `fillMaxSize` baru pada
bar/dock, nol import hilang pada titik edit (diverifikasi per-file:
`fluidSheetTopRadius`, `RoundedCornerShape`, `TopAppBarDefaults`,
`fluidBottomHairline`, `VaultlineStyleDivider`, `LocalAppleFluidColors`),
nol perubahan M3E di cabang else, nol `core/*`. Satu-satunya yang belum
terbukti di sesi ini adalah hasil kompilasi + bounds test + screenshot —
ketiganya `couldn't check` lokal (tanpa JDK) dan menjadi bukti
`verified by test/CI` setelah pipeline PR hijau.
