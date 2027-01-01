---
name: repo-readme
description: "Vaultline repo-readme skill. Load whenever creating, editing, reviewing, or validating README.md, any .github/assets/*.svg figure, or this skill itself. Mandates identity-from-code (no fabricated claims), the Indonesian non-formal letter voice, paired dark/light animated pure-SVG rules (no script, reduced-motion, security audit), and the readme-guard checks. Runtime app code is out of scope."
allowed-tools: Read, Write, Edit, Glob, Grep
---

# repo-readme — Surat untuk Berkas yang Jauh

> Skill permanen proyek Vaultline. Berlaku untuk `README.md`, figur di
> `.github/assets/`, dan file skill ini sendiri.
> Companion: `.github/workflows/readme-guard.yml` (penjaga non-blocking di CI).

## Kapan skill ini aktif

Aktif begitu tugas menyentuh `README.md`, `.github/assets/*.svg`, atau teks
publik tentang Vaultline. Tidak aktif untuk kode runtime, build script,
skema, logika keamanan, workflow signing, atau secret — semua itu di luar
jangkauan skill ini dan tidak boleh disentuh oleh pekerjaan README.

## Identitas dulu, klaim belakangan

1. **Baca kode hidupnya dulu.** Versi dan version code dari
   `app/build.gradle.kts`; modul dari `settings.gradle.kts`; perintah test
   dari `.github/workflows/ci.yml`; izin dari `AndroidManifest.xml`;
   lisensi dari `LICENSE` dan `NOTICE`.
2. **Claim ledger wajib.** Setiap klaim di README harus bisa ditunjuk ke
   file sumbernya (baris atau berkas). Klaim tanpa sumber = dilarang masuk,
   walau terdengar meyakinkan.
3. **Tidak pernah mengarang** fitur, metrik, bintang, kompatibilitas,
   roadmap, versi, atau janji layanan. Kalau kode tidak membuktikannya,
   kalimatnya dibuang.
4. **Perintah exact.** Test, lint, dan build ditulis persis seperti CI
   (target modul dan flag-nya), bukan versi ringkasnya.

## Suara: surat, bukan brosur

- Bahasa Indonesia non-formal dengan sapaan orang kedua (*kamu*), register
  bucin-poetik-melankolis yang tetap membumi pada mekanik nyata aplikasi:
  potongan berkas, gerbang tulis, katalog offline, jalan pulang. Kata ganti
  orang pertama tunggal dilarang sepenuhnya dalam prosa README.
- Metafora hanya dari dunia Vaultline sendiri (brankas, lapisan, potongan,
  gerbang, pulang). Metafora generik dari aplikasi lain dilarang.
- **Protect list (jangan pernah di-strip):** nama teknis persis apa adanya
  (`DriveEngine`, `readOnlyProvider`, `WriteGate`, MTProto, TL Layer),
  semua perintah shell, nama file, path, URL, dan blok kode. Yang boleh
  ditulis ulang hanya prosa di sekitarnya.
- **Strip list:** calque `yang mana`, `di mana` sebagai kata hubung relati,
  klaster birokrasi (*sehubungan dengan itu, dalam rangka, guna mewujudkan,
  kendati demikian, berkenaan dengan, terlepas dari hal tersebut*), triplet
  staccato, dan buzzword Inggris (*seamless, sleek, delve, robust,
  leverage*). Emoji dekoratif: nol. Satu alert GitHub maksimal, hanya bila
  benar-benar earned (mis. peringatan data safety).
- Baca keras-keras sebelum selesai: kalau kalimatnya hanya bisa ditulis
  mesin, tulis ulang sampai manusia berani mengucapkannya.

## Figur SVG murni di `.github/assets/`

- Pasangan dark/light selalu bersama, direferensikan lewat `<picture>` +
  `prefers-color-scheme` di README. Dilarang fragment `#gh-dark-mode-only`.
- Pure SVG: CSS `@keyframes` saja. Dilarang `<script>`, `foreignObject`,
  handler `on*`, `<image>`, referensi eksternal (`url(http`, href http).
- `@media (prefers-reduced-motion: reduce)` wajib mematikan semua animasi;
  frame statisnya harus tetap terbaca sebagai gambar yang utuh.
- Satu motif per figur, satu cerita per loop, token warna dari tema nyata
  (border Light `#ADB6C9`, Dark `#46506B`, AMOLED `#424C66`).
- Validasi sebelum commit: XML well-formed, audit keamanan di atas lolos,
  ukuran wajar (< 25 KB per berkas), geometri tidak bertabrakan (teks tidak
  menimpa kotak, panah tidak menembus kotak, label tidak keluar kotak).

## Struktur README (Epistolary Letter)

Hero SVG → badge hemat (maks 4, `flat-square`) → surat pembuka → fitur
grounded → diagram arsitektur → diagram alur → platform → build → rilis →
peta modul → verifikasi exact-CI → dokumen → lisensi & NOTICE → penutup
surat. Nol screenshot, nol GIF/video, nol dinding badge pelangi.

## Rubrik penutup (target ≥ 40/50, minimum 38/50)

Nilai lima dimensi ala stop-slop, masing-masing 1–10: *Directness*
(pernyataan, bukan pengumuman), *Rhythm* (variasi panjang kalimat),
*Trust* (klaim bisa diverifikasi), *Authenticity* (suara manusia, bukan
template), *Density* (tidak ada kalimat yang bisa dibuang tanpa kehilangan
makna). Di bawah 38: tulis ulang, jangan diterbitkan.

## Arketipe terkunci (jangan diganti tanpa keputusan sadar)

- **Layout** — *Epistolary Letter* ("Surat untuk Berkas yang Jauh"). Urutan
  hero → badge → surat → fitur → arsitektur → alur → platform → build →
  rilis → peta modul → verifikasi → dokumen → lisensi → penutup surat
  terkunci. Arketipe lain (landing brosur, dinding badge, katalog fitur
  polos, terminal palsu) dilarang.
- **Motif tunggal** — berkas *sobek → kepingan bersidik jari → berangkat →
  dirakit → pulang utuh*, dijaga penjaga gerbang `DriveEngine`, dicatat di
  buku catatan katalog *offline-first*. Semua figur dan metafora prosa
  memutar satu motif ini.
- **Suara** — surat orang kedua (*kamu*), bucin-poetik-melankolis yang
  membumi pada mekanik nyata. Kata ganti orang pertama tunggal
  dilarang sepenuhnya (termasuk bentuk lekatannya). Titik dua dilarang dalam prosa;
  pengecualian hanya perintah exact, URL, dan atribut `<picture>`.
- **Gerak** — napas tenang. Kurva `cubic-bezier(0.37, 0, 0.63, 1)` untuk
  semua easing ambien, siklus lambat 2–12 detik (packet sekali jalan per
  loop, drift waveform 12 detik, ring bernapas), undian tinta (*ink-draw*)
  hanya pada aperture terdalam hero. Setiap selector bergerak wajib
  `transform-box: fill-box` + `transform-origin: center` (keselamatan
  Safari), dan `@media (prefers-reduced-motion: reduce)` wajib mematikan
  semuanya dengan frame statis yang tetap utuh terbaca.
- **Pemicu tiga lapis** — skill ini, pointer di `AGENTS.md`, dan
  `.github/workflows/readme-guard.yml` (non-blocking). Pekerjaan README
  yang menyentuh salah satu lapis wajib memeriksa dua lapis lainnya.

## Cara belajar referensi (clean-room)

Referensi desain luar hanya dipelajari teknik dan bahasanya (komposisi,
kurva gerak, disiplin geometri, struktur surat), lalu ditulis ulang 100%
orisinal. Periksa LICENSE tiap repo sebelum mempelajari; tanpa lisensi yang
jelas, hanya gagasan umum yang boleh diparafrase — tidak ada kode, aset,
atau teks yang disalin. Clone dan hasil studi tinggal di `/tmp`, tidak
pernah masuk repository.

## Gerbang validasi lokal

Sebelum commit selalu periksa — XML well-formed; nol `<script>`, SMIL,
`foreignObject`, `<image>`, handler `on*`, href atau URL eksternal;
pasangan dark/light lengkap; tiap berkas < 25 KB; teks tidak bertabrakan
dengan kotak dan panahnya; prosa nol kata orang pertama tunggal dan nol
titik dua di luar zona pengecualian; versionName README sama dengan
`app/build.gradle.kts`; perintah test persis CI tetap ada.

## Penjaga CI

`.github/workflows/readme-guard.yml` menjalankan audit yang sama secara
non-blocking (warning, bukan gate merah) untuk pull request yang menyentuh
README, aset SVG, atau skill ini. Ia tidak pernah memblokir merge; ia
hanya memastikan drift terlihat. Jangan ubah workflow signing atau CI
utama dari pekerjaan README.
