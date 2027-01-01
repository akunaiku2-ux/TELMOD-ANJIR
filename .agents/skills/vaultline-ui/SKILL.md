---
name: vaultline-ui
description: "Vaultline Precision Utility UI/UX skill. Load whenever creating, modifying, refactoring, or reviewing any Jetpack Compose screen, dialog, sheet, widget, navigation chrome, icon, string resource, or theme file inside app/. Mandates docs/DESIGN.md first, Vault* token/component reuse, anti-slop ban list, bilingual parity, and the pre-delivery checklist."
allowed-tools: Read, Write, Edit, Glob, Grep
---

# vaultline-ui — Vaultline Precision Utility

> Skill permanen proyek Vaultline. Berlaku untuk **semua** pekerjaan UI di `app/`.
> Sumber kebenaran desain: `docs/DESIGN.md`. Kontrak fitur: `docs/UI-FEATURE-PARITY.md`.
> Peta layar: `docs/UI-AUDIT-MATRIX.md`. Aturan header lisensi file: `AGENTS.md` §1–5.

## Wajib sebelum menulis kode UI

1. **Baca `docs/DESIGN.md`** (sistem desain kanonis) — jangan menebak gaya dari ingatan.
2. **Inventaris dulu**: cari token/komponen `Vault*` existing di `ui/theme/VaultTokens.kt`
   dan `ui/components/PrecisionComponents.kt` (+ `Components.kt`, `ExpressiveComponents.kt`).
   Pakai yang ada; buat baru hanya bila perilaku benar-benar baru.
3. **Cek parity**: setiap elemen interaktif yang disentuh harus tetap ada — callback,
   route, `testTag`, launcher, string key. Bila dipindah, catat sebagai RELOCATED di
   `docs/UI-FEATURE-PARITY.md`. Nol elemen boleh DROPPED diam-diam.
4. **Jangan sentuh `core/*`**. Helper presentasi murni (format byte/speed/ETA) hanya di
   lapisan `app/` (mis. `Formatters`).

## Aturan keras

- **Token sebelum nilai.** Warna dari `MaterialTheme.colorScheme` / token `Vault*`;
  spacing dari `VaultSpacing`; radius utilitas dari `VaultRadii` (`card` 10dp, `control`
  6dp, `sheet` 14dp, `tag` 4dp). Nol `Color(0xFF…)` dan nol angka radius/spacing liar di
  layar — kecuali di `ui/theme/` atau pengecualian media terdokumentasi di DESIGN.md §10.
- **Borders over shadows.** Panel utilitas: permukaan tenang + border `1.dp`
  (`outlineVariant`), `shadowElevation = 0.dp`. Elevation hanya untuk overlay terapung.
- **Satu aksen hemat.** Warna primer hanya untuk CTA utama, tab aktif, progress, grafik
  hidup. Status semantik hanya untuk makna status nyata dan selalu disertai label teks.
- **Angka live wajib `tnum`.** Kecepatan/ukuran/ETA/persentase/hitungan memakai
  `MonoNumericStyle` atau `VaultMetric*`. Mono (`MonoCodeStyle`/`codeMono`) khusus
  hash, ID, path, connection string, diagnostik — rahasia tetap termasker.
- **Sentuh ≥48.dp, font aman.** Kontrol interaktif `heightIn(min = 48.dp)`; dilarang
  `Modifier.height()` kaku pada kontrol berteks (font sistem 1.5×–2.0× + label Indonesia
  yang lebih panjang). Badge/chip: padding + `maxLines = 1` + ellipsis, tanpa width kaku.
- **Komponen `Vault*`**: `modifier` pemanggil diterapkan **sekali** di root; isi variabel
  lewat slot; jangan override ukuran dari dalam komponen. Progress/sparkline membaca
  nilai di draw phase (`progress: () -> Float`), bukan recomposition per tick.
- **Tanpa gradien dekoratif, glassmorphism, shimmer infinit, buzzword.** Copy UI menyebut
  objek + kata kerja (mis. `Hapus "nama_file"?` + tombol `Hapus`), bukan "Are you sure?".
- **Ikon satu keluarga.** `VaultIcons`/`VaultFileIcons` monoline; Material Outlined hanya
  untuk aksi sistem standar. Setiap IconButton aksi wajib `contentDescription` lokal.
- **Bilingual paritas 100%.** String baru selalu di `values/` **dan** `values-in/`.
  Tidak ada copy hardcode di Kotlin. Verifikasi hitungan kunci kedua locale seimbang.
- **Edge-to-edge & IME.** Hormati inset sistem (`safeDrawing`/`consumeWindowInsets`,
  `imePadding()` pada editor). Predictive back tidak boleh dirusak.
- **Adaptive.** Compact = Tablo/list + docked bottom bar; expanded ≥600dp = navigation
  rail (sudah ada di `MainActivity`). Jangan buat tabel multi-kolom di telepon.
- **Write-gate jujur.** `VaultWriteGateBanner` hanya dipasang bila ada state nyata dari
  core. Indikator keamanan yang mengarang state dilarang.
- **Header file.** File `.kt` baru wajib header lisensi AGENTS.md §4 (lisensi sebelum
  `package`, catatan Indonesia santai setelah `package`).

## Checklist pra-serah (wajib lulus semua)

- [ ] `docs/DESIGN.md` dibaca; token/komponen existing dipakai ulang (bukan karangan baru)
- [ ] Nol hex/radius/spacing liar baru di layar; nol gradien dekoratif; nol shadow kartu ≥4dp
- [ ] Semua angka live ber-`tnum`; mono hanya untuk identifier/path/diagnostik
- [ ] Semua kontrol ≥48.dp; tidak ada teks terpotong pada font 2.0× (tanpa height kaku)
- [ ] String baru ada di EN **dan** ID; hitungan kunci kedua locale sama
- [ ] testTag/callback/route/launcher yang disentuh tetap terhubung (parity doc sinkron)
- [ ] IconButton berlabel; status tidak warna-saja; kontras terang/gelap masuk akal
- [ ] `git diff -- core/` kosong; tidak ada dependensi baru; tidak ada unduhan font runtime
- [ ] `docs/UI-FEATURE-PARITY.md` diperbarui bila ada kontrol berubah/pindah/tambah

- **Kunci Misi 4 (dual audit):** `dynamicColor` default false terkunci tes; `MaterialTheme.shapes`
  = jembatan `VaultRadii` 4/6/10/14; nol `CircleShape` pada tombol/chip/kartu utilitas (dot/avatar/
  swatch/transport media saja pengecualian); nol kotak pelangi kategori; nol komponen `Vault*` mati
  (wire atau hapus). Detail: `docs/FULL-DUAL-AUDIT-REPORT.md`.
