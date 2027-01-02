# Vaultline — Sistem Desain Material 3 Expressive

Sistem desain kanonis Vaultline sejak overhaul total 2027-01-01. Bahasa lama
yang serba kotak rapat dan berbingkai sudah dipensiunkan sepenuhnya; dokumen
ini, skill `vaultline-ui`/`vaultline-ytm`, dan AGENTS §6 adalah satu-satunya
memory desain yang berlaku untuk sesi AI berikutnya.

## Sintesis referensi (clean-room, GPL-3.0 × Apache-2.0)

Rhythm, Tomato, dan Levyra berlisensi GPL-3.0; Vaultline Apache-2.0. Yang
dipelajari dari ketiganya hanya bahasa visual dan cara memakai API publik
Material 3 Expressive (`MaterialExpressiveTheme`, `MotionScheme`). Semua kode
tulis ulang secara orisinal di Vaultline. Nol kode, shader, logo, nama, aset,
atau screenshot pihak ketiga masuk repository ini.

| Prinsip yang diadopsi | Sumber utama | Penerapan di Vaultline |
| --- | --- | --- |
| Hierarki tonal `surfaceContainerLowest→Highest`, bukan garis | Tomato | Semua panel, kartu, dan grup memakai container tonal; border bukan alat hierarki |
| Radius konsentris: luar besar, dalam rapat | Rhythm + Tomato | Grup preferensi luar 24.dp, celah dalam 4.dp; hero 28.dp; kontrol 16.dp; pill untuk aksi |
| Angka display raksasa dengan `tnum` | Tomato | Ukuran katalog di Beranda, kecepatan & ETA di Transfers |
| Segmented distribution bar tebal membulat | Tomato + Rhythm Stats | Breakdown perjenis berkas dan ringkasan transfer |
| Grouped settings cards dengan ikon di tile tonal | Rhythm + Levyra Studios | Settings, Bot Pool, Sinkron, Impor, Alat, EQ YTM |
| Navigasi melayang dengan kapsul aktif | Rhythm + Levyra | Docked bottom bar dan rail tablet dengan indikator kapsul terisi |
| Artwork-driven tint untuk Now Playing | Levyra + Rhythm Player | Scrim/scrim tonal dari artwork dengan fallback padat yang kontras |
| Lirik synced dengan hierarki baris yang lega | Rhythm Lyrics | Baris aktif menonjol, baris lain meredup, stepper offset pill |

Yang sengaja **tidak** dibawa: tema-tema kulit pihak ketiga, glitch/vinyl
dekoratif, blur mahal sebagai default, font baru tanpa lisensi terverifikasi,
dan fitur apa pun yang tidak punya padanan nyata di Vaultline. Font yang
dipakai tetap bundel existing repo (Plus Jakarta Sans + JetBrains Mono).

### Temuan visual (16 screenshot, vision audit Phase 2)

Dipelajari dari: Rhythm Home/Player tablet/Lyrics/Stats/Library/Settings/
Queue; Tomato fokus/stats mingguan/heatmap/ringkasan harian; Levyra Home/
Player/Library/Settings/skin selector. Pola konkret yang dipakai ulang
sebagai spesifikasi (bukan sebagai gambar): kapsul aktif pil pada nav,
kartu now-playing queue berwarna primaryContainer membulat 24.dp, baris
queue tonal dengan celah 4.dp, ikon settings di lingkaran tonal, segmented
bar dengan segmen tebal berujung bulat, dan dock mini-player melayang
di atas nav bar.

## Token warna

- **Dynamic color wallpaper ON secara bawaan** (Android 12+), bisa dimatikan
  pengguna di Settings; di bawah API 26–31 dipakai seed palette terkurasi.
- Mode: System / Light / Dark / AMOLED. AMOLED memakai kanvas `#000000`
  dengan container tonal yang tetap bertingkat dan terbaca.
- 12 `AccentPalette` dan 3 `ColorStyle` existing tetap menjadi sumber seed;
  tidak ada palet baru yang mengarang warna di luar sistem.
- Container semantik tonal untuk status nyata saja: read-only (slate aman),
  write-enabled (amber waspada), error/trash (errorContainer), protokol
  HTTP/BT/TG. Makna status selalu disertai label teks.
- Artwork YTM men-tint scrim Now Playing dan dock; teks di atas artwork
  wajib kontras ≥ 4.5:1, dengan fallback solid bila artwork terang.

## Tipografi

Skala emphasized Material 3 Expressive di atas Plus Jakarta Sans existing:
display untuk angka hero, headline untuk judul layar, title untuk baris,
label untuk chip/pill. `tnum` hanya pada angka hidup (ukuran, kecepatan,
ETA, durasi, persen, hitungan). `codeMono` hanya untuk hash, ID, path,
URL, codec, dan diagnostik yang sudah termasker.

## Bentuk (radius konsentris)

| Token | Nilai | Dipakai untuk |
| --- | --- | --- |
| `groupedOuter` | 24.dp | Kartu grup di luar |
| `groupedInner` | 4.dp | Celah antaritem di dalam grup |
| `heroCard` | 28.dp | Kartu hero metrik / now playing |
| `card` | 20.dp | Kartu standar |
| `control` | 16.dp | Tombol, field, chip besar |
| `pill` | 50% | Aksi utama, filter chip, kapsul nav, badge status |
| `artwork` | 16–24.dp | Sampul album dan thumbnail |
| `sheet` | 28.dp | Sudut atas bottom sheet |

`MaterialTheme.shapes` mengikuti skala yang sama (extraSmall 4, small 12,
medium 20, large 24, extraLarge 28) agar komponen M3 bawaan tidak tampil
dengan lidah desain lain.

## Motion

`MotionScheme.expressive()` memasok spring spasial dan efek untuk seluruh
app. Transisi tab/detail, press, dan morph memakai preset itu. Reduced
motion wajib menghormati: tidak ada animasi dekoratif tak berujung, dan
spinner diganti `LoadingIndicator` M3 Expressive bila tersedia.

## Komponen fondasi (`ui/components/Expressive*`)

Kontrak semua komponen: `modifier` pemanggil diterapkan sekali di root,
target sentuh ≥ 48.dp, `heightIn(min = …)` aman font 1.5×–2.0× dan label
Indonesia yang lebih panjang, progress hidup dibaca dari lambda
`() -> Float` di draw phase.

- `ExpressivePanel`, `ExpressiveMetricTile`, `ExpressiveProgressBar`,
  `ExpressiveSpeedBars` — permukaan tonal, metrik `tnum`, progress tebal,
  bar chart kecepatan membulat.
- `ExpressiveSegmentedBar` — distribution bar ala Tomato untuk breakdown.
- `ExpressiveGroupedList/Item` — grup preferensi konsentris.
- `ExpressiveHeroCard` — kartu metrik display besar.
- `ExpressiveProtocolChip`, `ExpressiveStatusPill`,
  `ExpressiveWriteGateCard` — pill tonal untuk protokol dan status nyata.
- `ExpressivePrimary/Tonal/DangerButton`, `ExpressiveFilterChip`,
  `ExpressiveSearchBar`, `ExpressiveConfirmDialog` — kontrol pill 48.dp.
- `ExpressiveChart` — Canvas bar/sparkline ringan untuk kecepatan transfer.

## Pemetaan layar

| Layar | Sumber rasa |
| --- | --- |
| Beranda | Tomato hero metrik + Rhythm Smart Home |
| Transfers | Tomato charts + Rhythm controls |
| Berkas, Sampah, Galeri | Rhythm Smart Library (grouped tonal, pill filter) |
| Bot Pool, Sinkron, Impor, Alat | Rhythm/Tomato grouped settings |
| Settings / Theme Studio | Levyra Studios + Rhythm grouped cards |
| Viewer media/PDF/teks/arsip | Content-first dengan kontrol melayang tonal |
| YTM Home/Library/Queue | Rhythm Smart Library + Queue |
| YTM Mini-Player & Now Playing | Levyra dock/deck + Rhythm Player |
| YTM Lyrics | Rhythm synced lyrics |
| YTM EQ/Sleep/Stats | Tomato grouped tonal cards |

## DO / DON'T

DO: tonal container dulu, border tidak dipakai untuk hierarki; radius luar
grup besar dan celah dalam 4.dp; angka hero memakai display `tnum`; pill
untuk aksi dan chip; dynamic color hidup kecuali pengguna mematikannya.

DON'T: jangan buat panel berbingkai garis tipis; jangan kunci dynamic
color mati; jangan pakai radius rapat seragam untuk semua permukaan;
jangan tambah toggle tanpa jalur nyata; jangan hardcode string; jangan
tulis hex warna di luar `ui/theme/` selain math artwork/scrim yang
terdokumentasi.

## Aksesibilitas & adaptif

Kontras ≥ 4.5:1 di semua mode termasuk dynamic color dan artwork terang.
Compact memakai bottom bar melayang; expanded/menengah memakai rail atau
dua panel mengikuti pola Rhythm. Edge-to-edge, IME inset, dan predictive
back tidak boleh rusak. Setiap IconButton aksi wajib `contentDescription`.

## Back-stack, scroll, dan gesture aman tepi (kunci 2027-01-01)

- Urutan back deterministik, hanya lapisan teratas yang mengonsumsi:
  dialog konfirmasi → sheet/modal → lirik fullscreen → Now Playing
  (tab antrean/song dulu) → multi-select → pencarian aktif → sub-menu/
  subfolder → sub-tab → tab root → Beranda → OS. Overlay state lokal di
  dalam satu layar (koleksi/playlist lokal Musik) wajib punya
  `BackHandler(enabled = ...)` sendiri sebelum back jatuh ke root.
- `android:enableOnBackInvokedCallback="true"` eksplisit di manifest;
  Now Playing memakai `PredictiveBackHandler` dengan progres
  scale/alpha. Tidak ada `onBackPressed()` legacy.
- Scroll tidak pernah reset ke 0 saat pindah tab/sub-tab/folder/sub-menu:
  `SaveableStateHolder` per destination dan per sub-tab Musik,
  `rememberSaveable(saver = LazyListState.Saver)` ber-key path folder di
  Berkas, dan state eksplisit di Pusat Kontrol. Refresh data tidak boleh
  memancarkan list kosong sesaat.
- Gesture horizontal kustom wajib menghormati zona tepi sistem (drag yang
  mulai di 24dp tepi kiri/kanan tidak pernah mencuri edge-back OS).
- Marquee hanya untuk judul yang benar-benar overflow pada mini-player /
  Now Playing dengan jeda awal dan iterasi; di semua tempat lain
  `maxLines = 1` + `TextOverflow.Ellipsis`. Judul shelf dari server
  distrip dari emoji dekoratif.
- Nama teknis internal (client stream, model perangkat) hanya boleh tampil
  di Stats for Nerds; permukaan utama memakai label manusiawi terlokalisasi.
- Total repair v1.0.17 (docs/TOTAL-REPAIR-AUDIT.md): judul tab memakai
  headlineLarge 24sp/medium 22sp SemiBold; top bar Berkas memakai pola
  kompak TeleDrive (aksi Search/Folder/Sort/View 48dp, pencarian inline
  meluas); filter galeri memakai kapsul tersegmentasi
  `VaultSegmentedFilter` (visual 40dp, sentuh 48dp, segmen aktif
  `primaryContainer`); galeri default 4 kolom rapat 4dp; dock bawah
  setinggi 60dp. Angka hitung/persen memakai grouping locale aktif.

## DesignStyle.APPLE_FLUID — Klasik, Nol Liquid Glass (2027-01-02)

Gaya kedua yang hidup berdampingan dengan Material 3 Expressive di atas.
Bagian M3E di dokumen ini **tidak berubah satu pixel pun**; semua token di
bawah hanya aktif saat `LocalDesignStyle.current == DesignStyle.APPLE_FLUID`
(persist di `DesignStyleStore`, layer app — nol sentuhan `core/*`).
Skill permanen: `.agents/skills/apple-fluid-design/SKILL.md`. Ledger sumber:
`docs/design-refs/APPLE-FLUID-REFERENCES.md`.

### Fisika (ui/motion/FluidMotion.kt)

| Primitive | Nilai |
| --- | --- |
| `responseToStiffness(r)` | `(2π/r)²`, massa 1, clamp r ≥ 0.05s |
| `fluidMoveSpring` | damping 1.0, response 0.40s → stiffness ≈246.74 |
| `fluidSnapSpring` | damping 1.0, response 0.30s → stiffness ≈438.65 |
| `fluidMomentumSpring` | damping 0.80, response 0.35s → ≈322.27 (flick saja) |
| `FluidSheetCurve` | `CubicBezierEasing(0.32, 0.72, 0, 1)`; sheet tepi 500ms, mengambang 200ms |
| `projectMomentum(v, d)` | `(v/1000)·d/(1−d)`, d default 0.998 (snappy 0.99) |
| `rubberbandOffset(x, dim)` | `(x·dim·0.55)/(dim + 0.55·|x|)` |
| Press pointer-down | skala 0.97 (hanya fluid), batal bila bergeser > ~10.dp |
| Push-back modal | parent skala `lerp(1→0.96)`, radius `lerp(0→16.dp)` per progress |

Keputusan release (`decideFluidRelease`): pointercancel → pulang;
diam >50ms → kecepatan 0; flickBack (tanda v ≠ tanda offset) → cancel
menang; proyeksi melewati ambang → commit. TRACK menulis langsung ke
`Animatable.snapTo` (nol state Compose per move), X/Y terpisah untuk 2D.

### Permukaan klasik (ui/theme/AppleFluidTokens.kt)

| Mode | canvas | groupedCard | secondaryWell | hairline | lebar |
| --- | --- | --- | --- | --- | --- |
| Light | `#F2F2F7` | `#FFFFFF` | `#E5E5EA` | `#C8C8CC` | 0.5.dp |
| Dark | `#0A0A0C` | `#1C1C1E` | `#2C2C2E` | `#38383A` | 0.5.dp |
| AMOLED | `#000000` | `#121214` | `#1D1D20` | `#2C2C32` | 1.dp |

Inset-grouped: radius luar 14.dp, gap baris 0.dp, hairline inset mulai
setelah leading container. Fade tepi scroll = gradien solid→transparan,
**tanpa blur apa pun**. Accent user/dynamic tetap seed `primary`.
High-contrast Android menebalkan hairline ke 1.dp.

### Tipografi optik

display -0.02em/leading ~1.14x Bold; headline -0.015em; titleMedium
-0.005em; body 0/~1.47x; labelSmall +0.01em. `tnum` wajib di angka.
Font tetap bundled Vaultline — nol SF Pro/SF Symbols.

### DO / DON'T

```kotlin
// DO — fluid hanya lewat gerbang gaya, M3E tidak disentuh
if (isAppleFluid()) {
    FluidSegmentedControl(labels, selectedIndex, onSelect)
} else {
    VaultlineConnectedButtonGroup(options, selected, onSelect) // lama, utuh
}
Modifier.fluidPressFeedback() // no-op total di MATERIAL_EXPRESSIVE

// DON'T — dilarang di kedua gaya
Modifier.blur(20.dp)              // backdrop blur chains: ditolak pemilik
RenderEffect.createBlurEffect()   // kaca cair: ditolak
Text("...")                       // hardcode: wajib stringResource EN/ID
```

Koreografi: stagger 0ms di permukaan frekuensi tinggi; durasi delta
`clamp(150ms, Δ/500, 270ms)`; `ANIMATOR_DURATION_SCALE == 0` → crossfade
180ms. Edge swipe-back Android, target ≥48.dp, dan TalkBack tetap utuh.

## APPLE_FLUID — Bagian Terpisah (Stage 1, tidak mengubah M3E di atas)

Gaya kedua `DesignStyle.APPLE_FLUID` hidup di belakang `LocalDesignStyle`
dengan kontrak struktural klasik (kanvas solid/satin, grup inset hairline,
dock penuh selebar layar tanpa kapsul, sheet sudut atas 20.dp, kontrol
12.dp, kartu/grup 14.dp, tipografi tracking optik + `tnum`, spring
critically-damped). Nol Liquid Glass, nol aset Apple proprietary.
Audit & perbaikan bertahap ada di `docs/apple-fluid-stages/` (Stage 1 =
UI/UX/layout/aksesibilitas; Stage 2 ikon/animasi dan Stage 3 gesture belum
dimulai). Setiap perubahan fluid wajib bercabang di `isAppleFluid()` dengan
nilai M3E lama persis di cabang else.
