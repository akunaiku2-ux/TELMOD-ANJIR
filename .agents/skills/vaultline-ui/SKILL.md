---
name: vaultline-ui
description: "Vaultline Material 3 Expressive UI/UX skill. Load whenever creating, modifying, refactoring, or reviewing any Jetpack Compose screen, dialog, sheet, widget, navigation chrome, icon, string resource, or theme file inside app/. Mandates docs/DESIGN.md first, expressive token/component reuse, dynamic color default ON, concentric radii, bilingual parity, and the pre-delivery checklist. Never revert to the retired rigid bordered-box design language."
allowed-tools: Read, Write, Edit, Glob, Grep
---

# vaultline-ui — Material 3 Expressive

> Skill permanen proyek Vaultline. Berlaku untuk **semua** pekerjaan UI di `app/`.
> Sumber kebenaran desain: `docs/DESIGN.md`. Kontrak fitur: `docs/UI-FEATURE-PARITY.md`.
> Peta layar: `docs/UI-AUDIT-MATRIX.md`. Audit overhaul: `docs/M3E-TOTAL-AUDIT.md`.
> Aturan header lisensi file: `AGENTS.md` §1–5.

## Wajib sebelum menulis kode UI

1. **Baca `docs/DESIGN.md`** — jangan menebak gaya dari ingatan.
2. **Inventaris dulu**: cari token/komponen `Expressive*` existing di
   `ui/theme/VaultTokens.kt`, `ui/components/ExpressivePanels.kt`,
   `ExpressiveFoundation.kt`, `ExpressiveComponents.kt`, `Components.kt`.
   Pakai yang ada; buat baru hanya bila perilaku benar-benar baru.
3. **Cek parity**: setiap elemen interaktif yang disentuh harus tetap ada —
   callback, route, `testTag`, launcher, string key. Bila dipindah, catat
   sebagai RELOCATED di `docs/UI-FEATURE-PARITY.md`. Nol DROPPED diam-diam.
4. **Jangan sentuh `core/*`** kecuali default preferensi tema yang disengaja
   dan dicatat. Helper presentasi murni hanya di lapisan `app/`.

## Aturan keras

- **Tonal sebelum garis.** Hierarki datang dari `surfaceContainer*` dan
  radius konsentris, bukan border. Permukaan utilitas: container tonal
  tenang, elevation untuk overlay terapung saja.
- **Radius konsentris.** Grup luar 24.dp, celah dalam 4.dp, hero 28.dp,
  kartu 20.dp, kontrol 16.dp, pill untuk aksi/chip/kapsul nav, sheet 28.dp.
  Semua dari token `ExpressiveRadii`/`VaultlineExpressiveShapes`.
- **Dynamic color ON secara bawaan** (Android 12+), bisa dimatikan pengguna.
  Mode System/Light/Dark/AMOLED + seed palettes dari Settings.
- **Satu aksen hemat**, status semantik hanya untuk makna status nyata dan
  selalu disertai label teks.
- **Angka live wajib `tnum`** (kecepatan/ukuran/ETA/persentase/hitungan).
  Mono khusus hash, ID, path, connection string, diagnostik termasker.
- **Sentuh ≥48.dp, font aman.** Kontrol interaktif `heightIn(min = 48.dp)`;
  dilarang height kaku pada kontrol berteks (font 1.5×–2.0× + label ID panjang).
- **Komponen**: `modifier` pemanggil diterapkan sekali di root; isi variabel
  lewat slot. Progress/sparkline/chart membaca nilai di draw phase
  (`progress: () -> Float`), bukan recomposition per tick.
- **Tanpa gradien dekoratif, glassmorphism murahan, shimmer infinit, atau
  buzzword.** Copy UI menyebut objek + kata kerja nyata.
- **Ikon satu keluarga.** Vector existing/`VaultIcons` monoline; Material
  Outlined hanya untuk aksi sistem standar. IconButton aksi wajib
  `contentDescription` lokal.
- **Bilingual paritas 100%.** String baru selalu di `values/` dan
  `values-in/`. Tidak ada copy hardcode di Kotlin.
- **Edge-to-edge & IME.** Hormati inset sistem (`safeDrawing`,
  `consumeWindowInsets`, `imePadding()` pada editor). Predictive back utuh.
- **Adaptive.** Compact = docked bottom bar melayang; expanded = rail dan
  dua panel mengikuti pola Rhythm. Jangan buat tabel multi-kolom di telepon.
- **Write-gate jujur.** Banner gerbang hanya dipasang bila ada state nyata
  dari core. Indikator keamanan yang mengarang state dilarang.
- **Header file.** File `.kt` baru wajib header lisensi AGENTS §4.

## Checklist pra-serah (wajib lulus semua)

- [ ] DESIGN.md + parity dibaca; komponen expressive existing dipakai ulang
- [ ] Tidak ada BorderStroke/panel berbingkai baru; radius dari token
- [ ] Callback/route/launcher/testTag utuh; RELOCATED dicatat bila berpindah
- [ ] String EN/ID seimbang; tidak ada hardcode user-facing
- [ ] Target ≥48.dp; aman font 1.5×–2.0×; kontras ≥4.5:1 semua mode
- [ ] Progress hidup memakai lambda draw-phase; Lazy memakai key/contentType
- [ ] CI hijau (unit test + lint + assembleDebug)

- [ ] Back topmost-first dicek: dialog → sheet → NP/lirik → seleksi →
      pencarian → sub-menu/folder → sub-tab → root; overlay state lokal
      punya `BackHandler(enabled = ...)` sendiri
- [ ] Scroll semua tab/sub-tab/folder/sub-menu tidak reset ke 0;
      `SaveableStateHolder`/`rememberSaveable` ber-key eksplisit
- [ ] Gesture horizontal kustom tidak mencuri edge-back sistem
      (zona aman tepi); tidak ada marquee global di kartu feed
- [ ] Total repair v1.0.17: top bar Berkas kompak (search inline meluas,
      sort tetap dropdown, testTag lama dipertahankan); filter segmented
      memakai `VaultSegmentedFilter`; fetch thumbnail detached dari
      komposisi tile (`ThumbnailPipeline.enqueueAutoThumb`), state gagal
      thumbnail tampil redup jujur; format angka locale-aware lewat
      `Formatters.formatCount/formatPercent`

## Gaya kedua: APPLE_FLUID (2027-01-02)

- Bila `LocalDesignStyle.current == APPLE_FLUID`, permukaan/tipografi/
  shapes memakai token klasik di `ui/theme/AppleFluidTokens.kt` dan gerak
  memakai `ui/motion/FluidMotion.kt`. Skill lengkap:
  `.agents/skills/apple-fluid-design/SKILL.md`.
- **Isolasi keras:** jangan ubah token/komponen M3E demi gaya fluid.
  Perilaku fluid wajib di belakang `isAppleFluid()`/`LocalDesignStyle`;
  di `MATERIAL_EXPRESSIVE` modifier fluid adalah no-op.
- **Nol Liquid Glass** di kedua gaya: tanpa backdrop blur/`RenderEffect`
  kaca/refraction. Lihat ledger `docs/design-refs/APPLE-FLUID-REFERENCES.md`.
- Skill bersama yang berlaku untuk kedua gaya:
  `compose-choreography`, `compose-gestures`,
  `compose-layout-stability` (+CATALOG), `ui-research-protocol`.

- Audit bertahap APPLE_FLUID: `docs/apple-fluid-stages/AF-STAGE-TRACKER.md`
  (Stage 1 UI/UX/layout selesai; Stage 2 ikon/animasi dan Stage 3
  gesture/performa masih `NOT_STARTED`).
