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

## 11. Reference Audit Table (kode + arsitektur)

| Repo sumber | Lisensi terverifikasi | Prinsip yang diadopsi | Adaptasi desktop → Android | Yang secara eksplisit **ditolak** |
|---|---|---|---|---|
| BoltTorrent (`Piwqust/BoltTorrent`) | GPL-3.0 | Tablo (tile metrik + sparkline + list) vs Classic (sidebar+table+pane); token palettes + bridge; `sizes`/`density`; `tnum` diekspor sebagai font feature | Menu bar → bottom nav/rail; pane detail → bottom sheet; target 48dp | **Seluruh kode Rust** (GPL — hanya konsep geometri/hierarki yang diambil); branding & nama; art promosi kuning/lime sebagai warna UI |
| gpui-kit (`longbridge/gpui-kit`) | Apache-2.0 (`LICENSE-APACHE`) | Design thesis: token sebelum nilai; peran semantik; badge kebanyakan netral; radius konsentris `inner≈outer−gap`; skala spacing 2/4/8/12/16/24/32; copy objek+verb; checklist aksesibilitas & design-review | Hover/focus/keyboard → sentuh + TalkBack; jendela resize → WindowSizeClass via BoxWithConstraints | Density desktop ekstrim (teks 11px rapat) untuk konten baca; konvensi macOS/Windows |
| shadcn-compose (`ronjunevaldoz/shadcn-compose`) | Apache-2.0 | Token `@Immutable` (radius/tema); anatomi tombol Default/Secondary/Outline/Ghost/Destructive/Link; dialog berbingkai hairline | Varian tombol dipetakan ke `VaultButton` suite di atas M3 yang sudah ada | Dependensi Gradle-nya (clean-room native); copy dialog generik "Are you absolutely sure?" |
| RikkaUi (`rainxchzed/RikkaUi`) | Apache-2.0 | Skala netral Zinc; kartu hairline lapang; badge semantik langka; secret termasker + ikon salin | Kartu status mobile sepadan dengan Status Panel Vaultline | Palet Zinc mentah sebagai tema (Vaultline punya 12 palet matte sendiri) |
| compose-unstyled (`composablehorizons/compose-unstyled`) | MIT | Primitive renderless per komponen; theming token propagation; focus ring & escape handler sebagai pola perilaku | Prinsip separation perilaku/tampilan; slot API ala chrisbanes | Library-nya sebagai dependensi; screenshot fixture regresinya terbukti nyaris kosong (bukan bukti desain) |
| ui-design-skills (`rshzrh/ui-design-skills`) | MIT | Workflow dua fase token-dulu + self-audit wajib; daftar ban pola slop | Self-audit Fase 6/8 misi diterapkan | Batasan skill minSdk≥34 (repo ini minSdk 26 — adaptasi sadar); template kode apa adanya |
| chrisbanes/skills | Apache-2.0 | Kontrak komponen: `modifier` pemanggil sekali di root, slot untuk konten variabel, primitif untuk kontrak tetap | Diterapkan verbatim sebagai konvensi API komponen `Vault*` | — |
| android/skills (`android/skills`) | Apache-2.0 | Audit performa Compose per kategori (state/stability, lazy, graphics); edge-to-edge; adaptive | Fase deferral lambda untuk progress/sparkline; rail via lebar jendela | Baseline Profiles/benchmark sebagai kewajiban sesi ini (di luar cakupan tanpa perangkat) |

## 12. Visual Reference Findings (audit multimodal)

10 gambar dibuka dengan vision dari clone lokal `/tmp/vaultline-design-refs/_visual-board/`
(semuanya **dihapus** setelah analisis; nol gambar pihak ketiga pernah masuk git).
Tidak ada unduhan URL eksternal yang diperlukan — seluruhnya dari bundel repo.

| # | File sumber (di clone) | Jenis | Observasi visual konkret | Keputusan desain Vaultline |
|---|---|---|---|---|
| 1 | `BoltTorrent/docs/media/releases/2.9.4/cover.png` | Art promosi (bukan UI) | Blok kuning/biru kontras tinggi + motif bar chart | **Ditolak sebagai bukti UI** — hanya dicatat bahwa idiom bar-chart adalah identitas visual BoltTorrent |
| 2 | `BoltTorrent/.../2.9.4/classic.webp` | UI Classic (gelap) asli | Canvas nyaris hitam; panel dipisah hairline+langkah tonal, nol shadow; aksen lime hemat (tombol Add, angka up) + biru untuk down/progress; kolom rata kanan tabular; status = ikon kecil + teks (tanpa pill warna-warni); baris terpilih = fill halus + bar kiri aksen; pane detail: % raksasa + piece-map + sparkline batang + statistik dua kolom | Memvalidasi: strip metrik + sparkline batang + chip protokol hemat warna; status tetap berlabel teks (`StatusPill`) agar tak bertumpu pada warna |
| 3 | `BoltTorrent/.../2.4.0/chart.webp` | UI Tablo (terang) | Angka kecepatan raksasa + unit kecil + titik live; sparkline **batang padat** di atas rel abu; pill range waktu; pill filter dengan hitungan ("All 8" terisi solid, "Active 3" outline hairline) | Sparkline diganti batang (Fase 7); label tab Transfers kini membawa hitungan; pill terpilih solid (perilaku FilterChip M3 existing sejalan) |
| 4 | `BoltTorrent/.../2.4.0/table.png` | UI Classic (terang, lama) | Header grup state + hitungan ("Downloading 4"); glyph status lingkaran terisi; ETA teks polos; bar tipis 4px + % rata kanan; aksi inline monokrom (pause/folder/`…`) pada baris fokus; fuel hairline antar baris | Aksi inline kartu transfer dipertahankan (bukan dipindah ke menu) — sesuai referensi; grup per-state dicatat sebagai evolusi lanjutan |
| 5 | `gpui-kit/examples/tig/screenshots/split-dark.png` | App desktop GPUI (gelap) | Layout 3-pane hairline; diff merah/hijau **muted transparan**, bukan blok garang; teks mono 12px; metadata sekunder abu kecil; nol shadow | Mono untuk diagnostik/path (sudah `codeMono`); warna semantik selalu versi muted+border, bukan fill pekat |
| 6 | `gpui-kit/website/public/og-dark.png` | Branding OG (bukan UI) | Logo + tagline di atas hitam | Dicatat non-bukti UI; tidak ada keputusan diambil |
| 7 | `shadcn-compose/docs/previews/button_variants_dark.png` | Lembar komponen | Default putih, Secondary abu gelap, Outline hairline transparan, Ghost polos, Destructive merah **lembut**, Link bergaris bawah; radius kecil ±8px | Suite `VaultButton` (Primary/Secondary/Outline/Ghost/Danger) memetakan 1:1; destructive = `error` container lembut, bukan merah neon |
| 8 | `shadcn-compose/docs/previews/alert_dialog_states_dark.png` | Lembar komponen | Dialog tengah: border hairline, judul bold, isi abu 2 baris, Cancel outline + Continue soft-red; radius ±8px; scrim abu rata | `VaultConfirmDialog`: hairline + Cancel outline + tombol destruktif soft; title wajib menyebut objek (menolak copy generik gambar ini) |
| 9 | `RikkaUi/docs/preview.png` | Landing + kartu komponen (Zinc terang) | Kartu putih hairline radius ±12px, padding lapang; badge langka ("3 active" hitam, "High" merah, "Live"); switch hitam/putih; secret termasker `sk-…` + ikon salin; banner "Rate Limited" merah lembut | Memvalidasi Status Panel: badge netral dulu, semantik hanya untuk state nyata (rate-limited/cooldown); pola secret termasker + salin sejalan Importer |
| 10 | `compose-unstyled/visual-regressions/.../bottom-sheet-demo.png` | Fixture regresi | **Nyaris kosong**: hanya outline sheet putih + drag handle — konten tidak ter-render | Dicatat sebagai tidak informatif; tidak ada observasi yang dikarang dari gambar ini. Pola sheet diambil dari kode library, bukan gambar ini |

Tambahan dari kode (bukan gambar): BoltTorrent `settings.png` (Classic, terang) menunjukkan
grup pengaturan berbingkai hairline, label+deskripsi+kontrol kanan, field path belum-terpilih
digambar **border putus-putus** — diadopsi sebagai catatan pola untuk field path Importer/
Backup di masa depan (belum diterapkan; mekanisme M3 tidak punya varian dashed bawaan).

## 13. Contoh Kotlin DO / DON'T

```kotlin
// ✅ DO — panel presisi: permukaan tenang, border 1.dp, radius token, angka tnum.
VaultPanel(modifier = Modifier.fillMaxWidth()) {
    Text("5.9 MB/s", style = VaultMetricLarge) // fontFeatureSettings = "tnum" bawaan
    VaultProgressBar(progress = { job.doneBytes.toFloat() / job.sizeBytes.coerceAtLeast(1) })
}

// ❌ DON'T — kartu bayangan berat, radius liar, angka tanpa tnum, hex berserakan.
Card(shadowElevation = 8.dp, shape = RoundedCornerShape(26.dp)) {
    Text("5.9 MB/s", color = Color(0xFF5B8CFF))
}

// ✅ DO — target sentuh ≥48.dp tanpa height kaku (aman font 2.0x + label ID panjang).
Button(
    onClick = onSave,
    shape = VaultRadii.control,
    modifier = Modifier.heightIn(min = 48.dp).testTag("note_save_button"),
) { Text(stringResource(R.string.action_save)) }

// ❌ DON'T — height tetap memotong teks Indonesia yang panjang.
Button(onClick = onSave, modifier = Modifier.height(40.dp)) { Text("Simpan") }

// ✅ DO — konfirmasi destruktif menyebut objeknya (pola GPUI), bukan "Are you sure?".
VaultConfirmDialog(
    title = stringResource(R.string.dialog_purge_title),
    body = stringResource(R.string.dialog_purge_single_body, item.name),
    confirmLabel = stringResource(R.string.action_purge),
    destructive = true,
    onConfirm = { onPurge(item.id) },
    onDismiss = { pendingPurgeItem = null },
)

// ✅ DO — gerbang tulis: komponen jujur menunggu state nyata dari core.
// VaultWriteGateBanner(readOnly = writeGateReadOnly) — hanya pasang bila state ada.
```

## 14. Siklus hidup dokumen ini

`/tmp/vaultline-design-refs/` dan `_visual-board/` bersifat sementara dan **tidak pernah
diperlukan lagi**: sesi AI berikutnya wajib bekerja dari `docs/DESIGN.md`,
`.agents/skills/vaultline-ui/SKILL.md`, `docs/UI-FEATURE-PARITY.md`, dan token/komponen
`Vault*` di `app/` — bukan dari tebakan atau ingatan model.
