# M3E Stage 1 — Adaptation & Research Notes

Dokumen ini mencatat referensi skill yang diarsipkan di repo, translasi konsep web ke Jetpack Compose (Material 3 Expressive), serta sumber desain resmi yang dipakai sebagai dasar audit & perbaikan Stage 1 pada `akunaiku2-ux/TELMOD-ANJIR` (Vaultline).

> **Catatan Kejujuran:** Semua referensi yang disimpan bersifat clean-room (tanpa menyalin kode GPL). Versi stack yang terpasang pada repo saat audit: AGP `9.1.1`, Kotlin `2.4.21`, Material 3 `1.5.0`, Compose BOM `2026.06.01`, `compileSdk = 37`, `minSdk = 26`, `targetSdk = 37`.

## 1. Inventaris Skill & Referensi Arsip (SHA-256 Terverifikasi)

| Path Repo | SHA-256 | Peran di Stage 1 |
| --- | --- | --- |
| `.agents/skills/choreograph/SKILL.md` | `a6aa24d7cfa40a08582fc4cbb8273754175c5a7ac6e36b2e4ccac80c4574369b` | Referensi bookmark Stage 2 (di Stage 1 hanya dipakai bila animasi/clipping memutus keterbacaan visual) |
| `.agents/skills/gestures/SKILL.md` | `d665df23f1b3e3d3452e3ac3fc87054b867b3872cc78c6bc66da58124feef7bb` | Referensi bookmark Stage 2 + guard zona tepi & target sentuh minimum `48.dp` |
| `.agents/skills/fix-layout-shift/SKILL.md` | `a158b4a10ef721f646b755c0e6255d278751c87b706a8c988e273898a21aa635` | Translasi aturan anti-CLS ke Jetpack Compose (`heightIn(min=...)`, `tnum`, reservasi slot thumbnail) |
| `.agents/skills/fix-layout-shift/CATALOG.md` | `7e676942d22d80ad57035b56b9c243e553d577497a9b5a2960f44b8055180075` | Katalog pola pergeseran layout: angka dinamis, badge/chip async, gambar tanpa dimensi tetap, teks terpotong |
| `.agents/skills/ui-research/SKILL.md` | `1b1694284005af7a90751904d1e2710964b83d8694d67c64b89e5eb13499bb89` | Protokol audit berbasis bukti layar nyata + inspeksi kode baris-per-baris |
| `.agents/skills/m3e-skills-ref/expressive-design-tactics.md` | `776c4b393cfa0e66d0e358c4828ff5e213d69d8240663001aac67a7c1568d1eb` | Apache-2.0 — taktik tonal surface hierarchy, radius konsentris, dan kepadatan M3 Expressive |
| `.agents/skills/m3e-skills-ref/m3-vs-m3e-diff.md` | `e3c30fd2830e8a2980403acd111aec1b99199666bb0e1b9e9b035fa7d988448b` | Apache-2.0 — perbedaan visual & komponen M3 klasik vs M3 Expressive |
| `.agents/skills/compose-performance-ref/optimizing-lazy-layouts.md` | `b905f03a2961c4b6129c624312ad1682848c4e95873d45249ca00060fa7c57a9` | Apache-2.0 — penggunaan `key`/`contentType` stabil dan pengurangan nested clip/box |
| `.agents/skills/compose-performance-ref/ordering-modifier-chains.md` | `57b72424fb4f25e33b8a4144e9eaaae01b11fff2d375514e00b56e5fa0934c8a` | Apache-2.0 — urutan `Modifier` (`minimumInteractiveComponentSize` → padding/clip → clickable) |
| `.agents/skills/android-testing-ref/asserting-bounds-and-dimensions.md` | `795430d3327fea42020b727a992227197e8c68fb5064f8f0bcfdae9766ae75fc` | Apache-2.0 — pola asersi dimensi, bounds, dan kontras JVM/Robolectric |

## 2. Translasi Konsep Web → Jetpack Compose (Material 3 Expressive)

| Pola Sumber (Web / Reference) | Risiko di Vaultline | Penerapan Asli di Compose Stage 1 |
| --- | --- | --- |
| `CLS: unsized media / font metrics jump` (`fix-layout-shift`) | Baris metrik & persen melonjak horizontal (`23%` vs `70,1%`) dan kartu carousel terpotong di kiri | `tnum` konsisten, `Formatters.formatPercent` tetap 1 desimal untuk nilai tengah (`23,0%`, `70,1%`, `6,9%`), mempertahankan `0%`, `100%`, dan `<0,1%`; clip hanya pada `Box` artwork, bukan `Column` teks |
| `Box clipping text descenders / overflow` (`CATALOG.md`) | `MusicCarouselCard` memotong kurva huruf kiri `Armada` / `Sammy Simorangkir` / `DE'FAMA TR` & elipsis | Hapus `.clip(vaultCardShape())` dari container teks luar; tambahkan padding horizontal `2.dp` pada label judul/subjudul |
| `Hit-target inflation without visual bloat` (`ordering-modifier-chains.md` + M3E) | `IconButton` `.size(40.dp)` / `.size(44.dp)` dan pill `24.dp` / `32.dp` melanggar standar `48.dp` | Hapus override `.size(< 48.dp)` pada `IconButton` (perkecil `Icon` dalam saja), atau tempatkan `Modifier.minimumInteractiveComponentSize()` sebelum dimensi visual/clickable |
| `Single-gutter vertical rhythm` (`m3e-skills-ref`) | Layar mencampur `4.dp`, `6.dp`, `8.dp`, `12.dp`, `16.dp` untuk padding tepi daftar | Standarkan gutter horizontal layar daftar ke `16.dp` (sambil tetap mempertahankan token radius terkunci `ExpressiveRadii`) |
| `Tonal ladder legibility on OLED` (`expressive-design-tactics.md`) | `AmoledSurfaceContainerLow = #0D0F13` nyaris menyatu dengan `#000000`, plus scrim bawah `36.dp` meredupkan swatch | Naikkan tangga tonal AMOLED secara lembut (`Low #12151C`, `Container #191D26`, `High #222733`, `Highest #2B3140`, `OutlineVariant #4B5570`) sambil menjaga kontras garis & teks WCAG AA, dan hapus scrim bawah `36.dp` yang tidak perlu |
| `Unambiguous semantic lock icon` (`ui-research`) | `Icons.Outlined.LockOpen` tampak tertutup pada ukuran `18–20.dp` AMOLED | Naikkan bukaan shackle `VaultIcons.Unlock` dan ganti semua `Icons.Outlined.LockOpen`/`Lock` di `ChatScreen`, `ExpressivePanels`, dan `InAppMediaPlayer` ke `VaultIcons.Unlock`/`Lock` |

## 3. Ruang Lingkup Yang Sengaja Ditunda ke Stage 2

- Desain ulang keluarga ikon secara menyeluruh di luar perbaikan visibilitas `VaultIcons.Unlock`/`Lock`.
- Penyetelan koreografi `MotionScheme.expressive()` antar-layar, spring handoff, interruptibility gesture 1:1, rubber-banding, predictive back physics, dan haptics per-frame.
- Profiling frame-level GPU/recomposition.

## 4. Sumber Dokumentasi Resmi yang Menjadi Rujukan

- Material 3 Expressive Guidelines (Surface Containers, Concentric Corner Radii, Component Sizing & Touch Targets).
- Android Developers — Jetpack Compose Accessibility (`48.dp` minimum touch targets, `contentDescription`, dynamic font scale).
- WCAG 2.1 Level AA Contrast Ratio (>= `4.5:1` teks normal, >= `3.0:1` UI besar / komponen interaktif).
- Clean-room referensi lisensi Apache-2.0 (`m3e-skills-ref`, `compose-performance-ref`, `android-testing-ref`); tidak ada kode GPL pihak ketiga yang disalin.
