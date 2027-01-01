# Vaultline Design System — Precision Utility

Status: **kanonis** untuk pekerjaan UI sejak 2026-12-31. Berlaku untuk seluruh lapisan UI
`app/`; `core/*` tidak disentuh oleh dokumen ini. Dokumen ini mengadopsi bahasa desain
*Precision Utility* (presisi utilitas: token sebelum nilai, hierarki tenang, batas tegas
pengganti bayangan) dari referensi BoltTorrent Tablo/Classic dan GPUI Kit,
dengan arsitektur token ala shadcn-compose dan disiplin primitive tanpa gaya ala
compose-unstyled — semuanya diimplementasikan ulang secara clean-room di atas Material 3
Vaultline yang sudah ada. Lihat `docs/UI-AUDIT-MATRIX.md` untuk pemetaan per layar dan
`docs/UI-TOTAL-AUDIT.md` untuk audit bug UI sebelumnya.

## Rekonsiliasi dengan keputusan lama

`docs/DECISIONS.md` #3 menetapkan gaya *flat matte M3 expressive* (kartu grup terhubung
`20.dp` luar / `6.dp` dalam, docked bottom bar, palet editorial, dynamic color). Sistem ini
**tidak mencabut** keputusan itu; ia mempersempitnya:

- **Permukaan utilitas** (Transfers, Files, Settings, Importer, Sync, Bots, Trash):
  radius presisi `VaultRadii` (maks `14.dp`), panel berbingkai `1.dp`, elevation `0.dp`.
- **Permukaan konten/media** (hero Home, pemutar musik/video layar penuh, sampul):
  tetap memakai `VaultlineExpressiveShapes` dan bentuk grup terhubung — konten visual
  boleh bernapas, chrome-nya tetap tokenized.
- Palet aksen editorial (12 palet) dan dynamic color opt-in **dipertahankan**; identitas
  Vaultline adalah matte editoral itu, bukan ungu generik. Aksen hanya untuk aksi utama,
  tab aktif, progress, dan grafik hidup.

## 1. Warna

Sumber kebenaran: `ui/theme/Color.kt` (12 `AccentSwatches` + anak tangga permukaan matte +
AMOLED) yang dirakit oleh `VaultTheme` (`ui/theme/Theme.kt`) menjadi `ColorScheme` Material 3.
Tidak ada `Color(0xFF…)` di luar `ui/theme/` selain scrim media yang terdokumentasi.

| Peran presisi | Token Material yang dipakai | Catatan |
|---|---|---|
| `canvas` | `background` | Latar layar (`F5F6FA` terang / `0E1015` gelap / hitam murni AMOLED) |
| `surface` | `surfaceContainerLow` | Panel/kartu utama |
| `surfaceSubtle` | `surfaceContainer` | Baris, input well, tile metrik |
| `surfaceElevated` | `surfaceContainerHigh`/`Highest`, permukaan dialog | Sheet/menu/dialog |
| `borderSubtle` | `outlineVariant` | Hairline `1.dp` pemisah panel |
| `borderStrong` | `outline` | Outline input fokus, kontrol terpilih |
| `divider` | `outlineVariant` alpha rendah | Garis dalam list |
| `textPrimary/Secondary/Tertiary` | `onSurface` / `onSurfaceVariant` / `onSurfaceVariant` alpha `0.72` | Tiga tingkat teks |
| `textOnAccent` | `onPrimary` / `onPrimaryContainer` | Teks di atas aksen |

Semantic status (sudah ada, WCAG AA ≥5.5:1 untuk varian teks terang/gelap):
`StatusOkColor`/`StatusWarnColor`/`StatusFailColor` + foreground `statusOkForeground()` dsb.
dipakai **hanya** untuk makna status — tidak pernah sebagai dekorasi. Status tidak boleh
disampaikan lewat warna saja (selalu ada label teks).

Token semantik tambahan (Fase 4, di `ui/theme/VaultTokens.kt`):

- `statusReadOnly` / `statusWriteEnabled` — untuk indikator write-gate. **Kejujuran:**
  `core` saat ini selalu melaporkan writable (`readOnlyProvider = { false }` di engine),
  jadi komponen `VaultWriteGateBanner` disediakan tetapi **tidak dipasang** sebagai banner
  persisten sampai core mengekspos state nyata. Memasang indikator palsu dilarang.
- `sourceHttp` / `sourceBt` / `sourceTg` — chip protokol netral transparan di Transfers
  (HTTP = biru tenang, BT = tanah/warning-muted, TG = aksen netral). Bukan blok pelangi.

Dynamic color tetap opt-in pengguna (pengaturan tema existing); default adalah tema presisi
netral Vaultline agar identitas konsisten antar perangkat.

## 2. Tipografi & angka presisi

- Keluarga: **Plus Jakarta Sans** (UI) + **JetBrains Mono** (khusus angka/kode), ter-bundle
  lokal (`res/font`), tanpa unduhan runtime. Didefinisikan di `ui/theme/Type.kt`.
- **Wajib `fontFeatureSettings = "tnum"`** untuk semua kecepatan, ukuran byte, jumlah,
  persentase, ETA, rasio, timestamp, dan metrik bot-pool. Style siap pakai:
  `MonoNumericStyle` (12.5sp mono tnum), `MonoCodeStyle`, dan token metrik baru
  `VaultMetricLarge/Medium/Small` (Fase 4) untuk tile angka besar.
- Mono (`codeMono` = `MonoCodeStyle`) khusus untuk: infohash/hash, connection string SQL
  (rahasia tetap termasker), channel ID, identifier MTProto/diagnostik, path file, log.
- Ukuran minimum teks terbaca `11.sp` (`labelSmall`); tidak ada teks < 11sp.
- Judul memakai tracking rapat negatif sesuai `VaultlineTypography` existing.

## 3. Spacing, radius, border, elevation

Token di `ui/theme/VaultTokens.kt` (objek `@Immutable` ala pola token shadcn):

- `VaultSpacing`: `xs=4`, `sm=8`, `md=12`, `lg=16`, `xl=24`, `2xl=32`, `gutter=16`, `section=24` (dp).
  Grid dasar `4.dp`; jarak label↔kontrol < jarak grup < jarak seksi (GPUI spatial grammar).
- `VaultRadii`: `xs=4` (tag/bar), `sm=6` (input/tombol/chip), `md=10` (baris/kartu/panel),
  `lg=14` (sheet/dialog). Radius bersarang mengikuti `inner ≈ max(0, outer − gap)`.
  `999.dp` hanya untuk pill yang memang disengaja (tab/filter terpilih).
- **Borders over shadows**: default `VaultElevation = 0.dp` + border `1.dp`
  (`matteHairlineBorder` existing). Elevation hanya untuk overlay mengambang
  (sheet/menu/FAB) dan tidak pernah ≥ `4.dp` pada kartu sehari-hari.
- Pengecualian terdokumentasi: bentuk grup terhubung expressive (`20/6.dp`) tetap untuk
  hero media dan daftar Home. Panel utilitas baru wajib `VaultRadii`.

## 4. Ikonografi

Satu keluarga monoline kustom: `VaultIcons` + `VaultFileIcons` (vektor buatan sendiri,
berat goresan konsisten). Dilarang mencampur Material Filled/Rounded/Sharp secara acak
di satu permukaan; ikon bawaan Material Outline hanya untuk aksi sistem standar
(pause/play/retry dsb.) dengan ukuran konsisten. Ikon dekoratif `contentDescription = null`;
ikon aksi wajib berlabel lokal (terverifikasi sapuan mekanis = 0 pelanggaran nyata).

## 5. Ergonomi mobile (adaptasi desktop → sentuh)

- Target sentuh minimum `48.dp` (`heightIn(min = 48.dp)`) meski chrome visualnya ringkas.
- Aman terhadap skala font sistem 1.5×–2.0×: nol `Modifier.height()` kaku pada kontrol
  berteks; label/badge memakai `heightIn(min=…)`, `maxLines` + ellipsis, dan `weight`/`FlowRow`.
- Tanpa interaksi hover-only. Aksi destruktif eksplisit via tombol/`⋮`/sheet dengan
  konfirmasi bernama objeknya (pola GPUI: `Hapus "nama_file"?` + tombol `Hapus`).
- Edge-to-edge penuh: inset status/navigation bar + IME (`imePadding`) + predictive back.
  Konten tidak boleh tertutup gesture bar; input teks tidak boleh tertutup keyboard.
- TalkBack: semua aksi punya `contentDescription` lokal, peran semantik benar, status
  juga dibaca sebagai teks (bukan warna saja).

## 6. Layout adaptif: Tablo di compact, Classic di expanded

| | Compact (telepon potret) | Medium/Expanded (foldable/tablet/landscape) |
|---|---|---|
| Filosofi | **Tablo**: strip metrik ringkas, sparkline kecepatan, baris terstruktur lega, bottom nav, sheet untuk detail | **Classic**: rail navigasi persisten, pane list-detail, kolom metadata lebih rapat |
| Status implementasi | Dipakai sekarang: kolom konten `widthIn(max = 1000.dp)` terpusat + docked bottom nav | Sebagian: lebar maksimum itu adalah fondasi Classic; rail/split-pane penuh adalah pekerjaan lanjutan terdokumentasi di matriks |

Desktop BoltTorrent/GPUI bersifat mouse-first (hover, menu bar, resize region); adaptasi
Android menggantinya dengan target 48dp, bottom sheet alih-alih popover hover, overflow
`⋮`, dan long-press seperlunya — prinsip hierarki dan tokennya yang diadopsi, bukan gesturnya.

## 7. Motion

Sistem existing `ui/theme/Motion.kt` (spring spasial/efek, `pressScale`, entrance
bertahap) dipertahankan dengan prinsip GPUI: motion harus menjelaskan state/transisi
nyata, sekecil mungkin, tanpa gimmick pantulan. `rememberInfiniteTransition` dilarang
untuk dekorasi; hanya untuk pekerjaan berlangsung nyata (mis. indikator transfer aktif)
dengan jalur keluar aksesibilitas. Sistem "reduced motion" OS dihormati lewat durasi
transisi yang sudah pendek pada token existing.

## 8. Katalog komponen

Existing (dipertahankan, jangan diduplikasi):
`SectionHeader`, `StatusPill`, `VaultlineEmptyState`, `EmptyStateCard`,
`VaultlineSegmentedColumn/Item`, `VaultlineFilterChipRow`, `VaultlineTonalBadge`,
`ExpressiveGroupCard`, `VaultPullToRefreshBox`, `VaultlineLoadingIndicator`,
`DiskThumbnail`.

Baru dari overhaul ini (`ui/components/PrecisionComponents.kt`, kontrak slot ala
chrisbanes/skills: `modifier` dari pemanggil diterapkan **sekali** di root):

- `VaultPanel` — permukaan tenang + border `1.dp`, varian klik dengan target ≥48dp.
- `VaultMetricTile` — label + nilai besar `tnum` + sublabel opsional.
- `VaultSpeedSparkline` — Canvas draw-phase, tanpa alokasi di hot path; graceful saat kosong.
- `VaultProgressBar(progress: () -> Float)` — progress dibaca di draw phase.
- `VaultProtocolChip` — chip protokol HTTP/BT/TG.
- `VaultWriteGateBanner` — siap pasang, belum dipasang (lihat §1).
- `VaultEmptyState`/`VaultErrorState`/`VaultLoadingState` tipis di atas komponen existing.

## 9. Bahasa antarmuka (EN/ID)

- Paritas wajib 100%: terverifikasi **1207 = 1207 kunci** EN/ID, nol hilang. String baru
  selalu ditambah di kedua file. Tidak ada copy hardcode di Kotlin.
- Tulis dalam bahasa labelnya sendiri, bukan terjemahan bentuk — kalimat ID boleh lebih
  panjang; kontrol ringkas (badge/tab/chip/metadata baris) wajib tahan panjang:
  `weight`, `FlowRow`, ellipsis, tanpa `width` kaku.
- Dilarang kata buzzword pengisi ("Clean/Modern/Sleek/Premium/Seamless/AI-powered" dan
  padanannya) pada copy UI. Tombol konfirmasi menyebut objek + kata kerja.
- String yang sudah ada tidak diubah maknanya; perubahan redaksi massal di luar cakupan
  (risiko regresi terjemahan) kecuali untuk perbaikan lokal yang terdokumentasi.

## 10. Larangan anti-slop (penegakan)

Audit mandiri wajib sebelum selesai (Fase 6 misi): nol hex di luar tema, nol radius/spacing
liar di permukaan utilitas yang sudah dimigrasi, nol gradien dekoratif ungu→pink/neon,
nol bayangan ≥4dp pada kartu harian, nol shimmer infinit dekoratif, nol campuran keluarga
ikon, nol angka live tanpa `tnum`, nol teks terpotong pada skala font besar. Pengecualian
media (scrim video, gradien sampul musik) dicatat eksplisit di matriks, bukan disembunyikan.
