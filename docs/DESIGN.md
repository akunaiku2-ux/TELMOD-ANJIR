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

## 15. Zone B — Calm Music-First Surface (musik & playback imersif)

Permukaan musik Vaultline dibagi dua zona yang tidak saling menabrak:

- **Zone A — Precision Utility** (semua §1–14 di atas): Home/Explore/Search YTM, Library,
  Downloads, Queue sheet, Settings/Audio Sources/EQ/Stats. Permukaan tenang, border 1.dp,
  radius 4/6/10/14.dp, satu aksen hemat, `tnum` untuk durasi/bitrate/hitungan, `codeMono`
  untuk codec/MIME/videoId. Stats for Nerds = panel key-value presisi; **nol URL stream
  bertanda tangan** yang pernah tampil di layar mana pun.
- **Zone B — Calm Music-First**: Mini-Player dock, Now Playing, dan Synced Lyrics layar penuh.
  Artwork memimpin, teks dijamin terbaca: scrim artwork-derived yang **sangat teredam**
  (bukan blur bertumpuk mahal) sehingga kontras teks ≥4.5:1 pada art terang maupun gelap;
  radius artwork 10–14.dp; baris aktif putih penuh lawan baris tidak-aktif yang diredam tenang
  (tanpa box-di-dalam-box); sapuan kata-per-kata halus di atas garis aktif; sub-line vokal latar
  lebih kecil dan lebih redup; target sentuh ≥48.dp; progress dibaca tertunda
  (`progress: () -> Float` / derivedState) — nol recompose pohon per tick.

Aturan Zone B yang mengikat kode `music/` ada di `.agents/skills/vaultline-ytm/SKILL.md`;
kontrak fitur ada di `docs/YTM-FEATURE-PARITY.md`; audit & blueprint di
`docs/YTM-AUDIT-AND-BLUEPRINT.md`.

## 16. Visual Reference Findings — BitChord & Aeri (multimodal)

12 gambar dibuka dengan vision dari clone lokal `/tmp/vaultline-ytm-refs/_visual-board/`
(semuanya **dihapus** setelah analisis; nol gambar pihak ketiga masuk git). Semua tangkapan
aeri adalah build desktop/web (Rust) — prinsipnya dipetakan ke mobile, bukan layout-nya disalin.
Repo BitChord tidak membundel screenshot UI; CDN gambar eksternalnya terblokir proxy sandbox
(curl SSL error) — dicatat jujur, tidak ada observasi karangan.

| # | File sumber (clone) | Jenis | Observasi visual konkret | Keputusan Vaultline |
|---|---|---|---|---|
| 1 | `aeri/site/img/app/now-playing-1600.webp` | UI desktop asli | Scrim merah-cokelat teredam dari artwork; artwork kotak radius ~12dp kiri; lirik kanan, baris aktif putih tebal, kata terucap tersapu sebagian pada garis aktif; bar bawah hitam dengan hairline progress merah di tepi atas; transport tengah lingkaran putih | Mini-player: hairline progress di tepi atas dock + transport tengah yang tenang; Now Playing: scrim teredam, bukan blur berat |
| 2 | `aeri/site/img/app/colorful-vocals-1600.webp` | UI desktop asli | Scrim navy dalam; sapuan karaoke kata-per-kata jelas (kata terucap putih penuh, sisanya abu); sub-line vokal latar lebih kecil/redup; spasi baris lega, tanpa border per-baris | Lirik Zone B: sapuan kata wajib efisien (cursor binary search + derivedState), sub-line latar diperkecil — kita sudah punya fondasinya (`LyricWord`) |
| 3 | `aeri/docs/readme/home.jpg` | UI desktop asli | Sidebar Home/Explore/Library; search pill atas; chip mood (Sleep/Relax/Workout…); grid Quick picks 4 kolom dengan jumlah putar muted; carousel kartu kotak; bar mini bawah | Zone A: mood chips + quick picks berbingkai hairline; jumlah putar `tnum` muted — pola yang sudah dipakai kartu musik Vaultline |
| 4 | `aeri/docs/readme/search.jpg` | UI desktop asli | Kartu Top result (art lingkaran + audience + tombol play); daftar Songs dengan plays & durasi rata-kanan; baris Artists lingkaran; grid Albums. Latar tint teal kuat dari artwork | Pelajaran negatif parsial: tint latar terlalu kuat berisiko kontras — Vaultline menahan tint (Zone B scrim teredam, teks tetap ≥4.5:1) |
| 5 | `aeri/docs/readme/artist.jpg` | UI desktop asli | Hero banner nama artis di atas gambar + subscriber; pill Play/Shuffle/Radio; Top songs: judul, album muted huruf besar, plays rata-kanan, menu ⋮ per baris | Halaman detail Zone A: pill aksi + kolom plays `tnum`; tanpa shadow kartu |
| 6 | `aeri/docs/readme/hero.jpg` | Komposit promosi | Tiga jendela aplikasi bertumpuk (art promosi); jendela tengah memperlihatkan Now Playing + lirik + segmented Lyrics/Up next | Dicatat sebagai promosi, bukan bukti UI murni; hanya pola segmented Lyrics/Up next yang diadopsi |
| 7 | `aeri/site/img/app/expressive-1600.webp` | UI desktop asli | Scrim nyaris hitam; artwork kotak; judul/artist tengah di bawah artwork; baris aktif putih vs tidak-aktif abu ~40% | Validasi: scrim gelap-netral paling aman untuk kontras; baris tidak-aktif diredam tanpa hilang keterbacaan |
| 8 | `aeri/site/img/app/spinning-record-1600.webp` | UI desktop asli | Artwork dipotong lingkaran besar (metafora vinyl); sapuan kata "Stop the wedding" sebagian terang; scrim cokelat-plum | Artwork lingkaran = varian tema opsional; default Vaultline tetap kotak radius 10–14dp (konsisten VaultRadii) |
| 9 | `aeri/docs/readme/settings-themes.jpg` | UI desktop asli | Galeri tema komunitas: grid kartu pratinjau + nama + author, satu terpilih bercentang; termasuk tema "Glassy Blur" | Penolakan eksplisit: tema blur bertumpuk mahal di perangkat menengah — Vaultline tidak mengadopsi glassmorphism blur; kedalaman cukup hairline + scrim |
| 10 | `aeri/site/img/app/material3-1600.webp` | UI desktop asli | Artwork pastel terang (putih/pink) tetap terbaca karena scrim gelap menahannya; badge **E** eksplisit di judul lagu dan di mini-bar; sapuan kata pada baris aktif | Badge `E` mungil netral untuk lagu eksplisit (Zone A detail, bukan aksen warna); scrim wajib menahan art terang |
| 11 | `BitChord/Banner.png` | Art promosi (bukan UI) | Tiga ponsel di latar bokeh bintang: tengah Now Playing full-bleed artwork oranye, judul kiri-bawah, cuplikan lirik + progress tipis dengan waktu `tnum` `0:30 / -2:49`, transport glif besar; kiri lirik besar; kanan kartu artis | **Ditolak sebagai bukti UI** — hanya arah artistik (artwork full-bleed + waktu `tnum`) yang dicatat; screenshot UI BitChord tidak tersedia di repo/proxy sandbox |
| 12 | `aeri/site/img/app/home-tall-1440.webp` | UI desktop asli | Beranda penuh: kartu playlist kolase 2×2, Song mixes 3 kolom baris lagu dengan plays, baris terpilih ber-fill lebih terang, carousel Throwbacks; mini-bar bawah dengan badge E | Zone A library: baris terpilih = fill surface kontras (bukan glow); badge E kecil; grid 3-kolom desktop **tidak** dipindah ke telepon (1 kolom + rail adaptif) |

## 17. Contoh Kotlin DO / DON'T — YTM

```kotlin
// ✅ DO — mini-player: hairline + progress draw-phase, nol recompose per tick.
VaultProgressBar(progress = { positionMsProvider() / durationMs.toFloat() })

// ✅ DO — lirik aktif via binary search + derivedStateOf (pola MusicPlayerPanels).
val activeIdx by remember(lines, offsetMs) {
    derivedStateOf { activeLyricIndex(lines, framePosState.longValue + offsetMs) }
}

// ❌ DON'T — seluruh state diganti tiap tick lalu dibaca setara pohon penuh.
// _state.update { it.copy(positionMs = pos) } // hanya untuk pemilik state di VM;
// UI membaca lewat flow posisi terpisah / lambda baca-tunda, bukan collect menyeluruh.

// ✅ DO — sensor rahasia: Stats menampilkan codec/sumber, tidak pernah URL stream.
// Text("Sumber: androidsdk · opus · 128 kbps", style = MonoNumericStyle)

// ❌ DON'T — menampilkan URL bertanda tangan / cookie di diagnostics.
// Text(streamUrl) // JANGAN: URL kedaluwarsa + token di dalamnya bukan untuk layar pengguna.

// ✅ DO — simpan antrean atomik QueueSnapshot (store), restore tanpa autoplay di init VM.

// ❌ DON'T — toggle tanpa jalur nyata.
Switch(checked = proxyEnabled, onCheckedChange = { /* tidak meng-wire OkHttp/Engine */ })
```

## 18. Siklus hidup dokumen YTM

Clone referensi dan `_visual-board/` di `/tmp/vaultline-ytm-refs/` bersifat sementara dan
**dihapus** di akhir misi. Sesi berikutnya bekerja dari `docs/YTM-AUDIT-AND-BLUEPRINT.md`,
`docs/YTM-FEATURE-PARITY.md`, `.agents/skills/vaultline-ytm/SKILL.md`, dan §15–17 dokumen ini —
tanpa perlu menebak ulang dari ingatan model.

## 19. Kunci Misi 4 — Dual Audit (2026-12-31, permanen)

Bukti dan angka pasca-remediasi hidup di `docs/FULL-DUAL-AUDIT-REPORT.md` §6. Larangan yang
tidak boleh regresi lagi:

- `dynamicColor` default **harus tetap false** (opt-in pengguna saja); terkunci oleh
  `PrecisionThemeDefaultsTest`. Jangan pernah memasang dynamic scheme sebagai default.
- `MaterialTheme.shapes` wajib tetap jembatan `VaultRadii` 4/6/10/14/14.dp; tidak ada
  radius utilitas >14.dp yang baru, dan `VaultlineExpressiveShapes` tidak boleh membengkak
  melebihi 14.dp.
- Tombol/chip/kartu/badge utilitas **dilarang** `CircleShape`/pil penuh; yang lingkaran hanya
  dot status, avatar, swatch, lencana centang kecil, dan kontrol transport media.
- Kotak pelangi per kategori dan `Category*Color` dilarang kembali; komposisi dibaca dari
  label + tangga monokrom satu aksen.
- Komponen `Vault*` tanpa call-site produksi dilarang ditambahkan; komponen tak terpakai
  dihapus (bukti: census grep di laporan misi 4).
- Mini-player YTM wajib berborder 1.dp dan progress draw-phase (`VaultProgressBar {}`);
  scrim Now Playing DEFAULT tidak boleh kembali ke lerp <0.5.
- Toggle YTM tanpa jalur nyata (proxy/Songs-Video/Smart Shuffle) tetap terlarang sebagai
  stub — blueprint-only sampai benar-benar ter-wire.
