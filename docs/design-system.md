> Dokumen ini sudah dipensiunkan dan digantikan oleh `docs/DESIGN.md` (Material 3 Expressive).
> Isinya dipertahankan hanya sebagai arsip sejarah; jangan jadikan acuan desain.

# Sistem Desain Vaultline

Sistem desain Vaultline memakai bahasa visual **flat matte Material 3** tanpa efek blur, kaca transparan, atau warna mentah di dalam layar. Seluruh token terpusat di `app/src/main/java/com/example/ui/theme/`.

## 1. Warna (`Color.kt`, `Theme.kt`)
- **Mode permukaan:** Terang, Gelap, dan **AMOLED** hitam pekat.
- **Palet aksen matte (7 pilihan):** Nordic Blue (`BLUE`), Alpine Teal (`TEAL`), Ink Indigo (`INDIGO`), Dusk Plum (`VIOLET`), Moss Green (`EMERALD`), Warm Sand (`AMBER`), dan Rose Clay (`ROSE`).
- **Dynamic Color:** Mendukung Material You pada Android 12+ saat diaktifkan pengguna.
- **Aturan penggunaan:** Semua komponen mengambil warna dari `MaterialTheme.colorScheme` agar kontras tetap konsisten di ketiga mode permukaan.

## 2. Tipografi (`Type.kt`)
- **Font UI utama:** `Plus Jakarta Sans` (bundled lokal di `res/font/plus_jakarta_sans.ttf`) untuk judul, isi, label, dan navigasi.
- **Font teknis:** `JetBrains Mono` (bundled lokal di `res/font/jetbrains_mono.ttf`) dengan `fontFeatureSettings = "tnum"` khusus angka byte, kecepatan transfer, pola glob, ID teknis, dan log.
- **Skala utama:** `displayMedium` (40 sp), `displaySmall` (34 sp), `headlineLarge` (28 sp), `headlineMedium` (24 sp), `headlineSmall` (20 sp), `titleLarge` (18 sp), `titleMedium` (15.5 sp), `titleSmall` (13.5 sp), `bodyLarge` (15 sp), `bodyMedium` (13.5 sp), `bodySmall` (12 sp), `labelLarge` (13 sp), `labelMedium` (12 sp), `labelSmall`.

## 3. Gerak (`Motion.kt`)
- **Spring spasial:** `spatialSpring` (damping 0.72, stiffness 380), `fastSpatialSpring` (0.68, 800), `slowSpatialSpring` (0.80, 220), `snappySpring` (0.66, Medium).
- **Spring efek:** `effectsSpring` dan `fastEffectsSpring` tanpa pantulan (`DampingRatioNoBouncy`).
- **Transisi navigasi:** `tabTransition(direction)`, `detailPushTransition()`, dan `detailPopTransition()`.
- **Umpan balik sentuh:** `pressScale` (default 0.968) dan `staggeredEntrance`.

## 4. Tata Letak dan Aksesibilitas
- **Grid spasi:** Kelipatan `8.dp` dengan kartu terkelompok (sudut luar besar, sudut dalam rapat) dan pemisah garis tipis.
- **Target sentuh:** Minimum `48.dp x 48.dp` pada kontrol interaktif.
- **Edge-to-edge:** `enableEdgeToEdge()` aktif dengan konsumsi `WindowInsets.safeDrawing` dan padding IME di layar form.
- **Adaptif:** `DockedBottomNavBar` untuk layar kompak, `NavigationRail` untuk layar lebar.
- **Lokalisasi:** Seluruh teks pengguna disimpan di `values/strings.xml` (EN) dan `values-in/strings.xml` (ID) dengan paritas 100%.
