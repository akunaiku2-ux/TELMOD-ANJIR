---
name: repo-readme
description: "Vaultline repo-readme skill. Load whenever creating, editing, reviewing, or validating README.md, any .github/assets/*.svg figure, or this skill itself. Mandates identity-from-code (no fabricated claims), the Medan tongkrongan voice (blunt, teasing, safe, no heavy profanity or SARA), paired dark/light animated pure-SVG rules (no script, reduced-motion, transform-box, security audit), the locked layout/motif/motion identity, the MUST UPDATE vs SKIP auto-trigger matrix, and the readme-guard checks. Runtime app code is out of scope."
allowed-tools: Read, Write, Edit, Glob, Grep
---

# repo-readme — Tongkrongan Medan buat Berkas yang Balik Utuh

> Skill permanen proyek Vaultline. Berlaku untuk `README.md`, figur di
> `.github/assets/`, dan file skill ini sendiri.
> Companion: `.github/workflows/readme-guard.yml` (penjaga di CI).

## Kapan skill ini aktif

Aktif begitu tugas menyentuh `README.md`, `.github/assets/*.svg`, atau teks
publik tentang Vaultline. Tidak aktif untuk kode runtime, build script,
skema, logika keamanan, workflow signing, atau secret — semua itu di luar
jangkauan skill ini dan tidak boleh disentuh oleh pekerjaan README.

## Identitas dulu, klaim belakangan

1. **Baca kode hidupnya dulu.** Versi dan version code dari
   `app/build.gradle.kts`; modul dari `settings.gradle.kts`; perintah test
   dari `.github/workflows/ci.yml`; izin dari `AndroidManifest.xml`;
   fakta keamanan dari `docs/security.md`; lisensi dari `LICENSE` dan
   `NOTICE`.
2. **Claim ledger wajib.** Setiap klaim di README harus bisa ditunjuk ke
   file sumbernya (baris atau berkas). Klaim tanpa sumber = dilarang masuk,
   walau terdengar meyakinkan.
3. **Tidak pernah mengarang** fitur, metrik, bintang, kompatibilitas,
   roadmap, versi, atau janji layanan. Kalau kode tidak membuktikannya,
   kalimatnya dibuang.
4. **Perintah exact.** Test, lint, dan build ditulis persis seperti CI
   (target modul dan flag-nya), bukan versi ringkasnya.

## Identitas terkunci (jangan diganti tanpa keputusan sadar)

Empat pilar ini membias seluruh README dan figur. Setiap pembaruan
menghormati pilar ini, tidak menerobosnya.

- **Arketipe Layout** — urutan terkunci hero → badge → pembuka → fitur →
  arsitektur → alur → platform → keamanan → build → rilis → verifikasi →
  peta modul → izin → penutup. Struktur, tabel teknis, badge, dan urutan
  `<details>` tidak dirombak saat mengganti suara. Arketipe lain (landing
  brosur, dinding badge, katalog fitur polos, terminal palsu) dilarang.
- **Motif tunggal** — berkas *dirobekin → kepingan bersidik jari → berangkat
  → dirakit → balik utuh*, dijaga gerbang `DriveEngine`, dicatat katalog
  *offline-first*. Semua figur dan canda prosa memutar satu motif ini,
  nyambung langsung ke mekanik asli repo. Motif ink-on-paper dengan inversi
  siang/malam (malam: tinta pucat di atas kertas indigo dengan cahaya hangat
  dari jendela; siang: tinta gelap di atas kertas hangat).
- **Suara** — tongkrongan anak Medan, blak-blakan, agak ngegas tapi akrab,
  tengil tipis, santai, seperti ngobrol di warkop. Orang pertama `awak`,
  orang kedua `kau`, jamak `kelen`. Kata ganti `aku`, `saya`, dan `kami`
  dilarang (termasuk bentuk lekatannya). Titik dua dilarang dalam prosa;
  pengecualian hanya perintah exact, URL, dan atribut `<picture>`.
  **Batas aman keras** — makian kasar/vulgar berat, rasisme, SARA,
  penghinaan fisik/personal, pelecehan, dan ujaran kebencian dilarang total.
- **Gerak** — napas tenang, tenfer-tender. Kurva
  `cubic-bezier(0.37, 0, 0.63, 1)` untuk semua easing ambien. Siklus
  lambat 2–12 detik (paket sekali jalan per loop, *burst* kedatangan 3.4 s,
  *breath* 4.2–4.4 s, *drift* waveform 12 s, *ink-draw* 7 s, *tick* 2.6 s).
  Undian tinta (*ink-draw*) hanya pada aperture terdalam hero. Setiap
  selector bergerak yang memakai `scale()`/`rotate()` wajib
  `transform-box: fill-box` + `transform-origin: center` di dalam wrapper
  `<g>` statis (keselamatan Safari/Chromium). Stagger di-bak di build time
  lewat `animation-delay` eksplisit, bukan CSS custom property.
  `@media (prefers-reduced-motion: reduce)` wajib mematikan semuanya dengan
  frame statis yang tetap utuh terbaca.

## Token warna (dari `app/src/main/java/com/example/ui/theme/Color.kt`)

Palet Nordic Blue (accent default) plus ladder permukaan nyata. Figur
menggunakan maksimal 5 warna, satu aksen tenang.

- **Dark** — kanvas `#0E1015`, permukaan `#1C202A`, garis `#46506B`,
  teks `#ECEFF4`, teks sekunder `#98A0AF`, aksen `#93B4F5`.
- **Light** — kanvas `#F5F6FA`, garis `#ADB6C9`, teks `#12151A`, teks
  sekunder `#5A616E`, aksen `#2356B8`.
- **AMOLED** — kanvas `#000000`, garis `#424C66` (cadangan bila perlu).

Kontras teks dan aksen wajib ≥ 4.5:1 di Dark dan Light (terverifikasi
AA pada semua pasangan).

## Suara: tongkrongan Medan, bukan brosur atau sastra

- Bahasa Indonesia non-formal ala tongkrongan Medan. Ceplas-ceplos, akrab,
  tengil tipis, kalimat pendek-panjang natural. Diksi boleh dipakai kalau
  nyambung, jangan dipaksakan semua sekaligus — `kau`, `kelen`, `awak`,
  `bujang lah`, `sikik aaaa`, `aman lah`, `bah`, `cemana`, `paten kali`,
  `gak kaleng-kaleng`, `cak kau tengok`, `palak kali`, `tak usah ribet`,
  `kek gitu`, `gas lah`, `sikat`, `selow`, `ribet kali`, `jangan cemen`,
  `alamak`. Pola pikirnya tetap mekanik nyata — dirobekin, kepingan,
  gerbang tulis, katalog offline, rakit balik — bukan canda ngawur.
- `awak` menggantikan `aku`/`saya`, `kau` menggantikan `kamu`, `kelen`
  menggantikan `kalian`. `aku`, `saya`, `kami` dilarang di prosa README dan
  teks SVG. Batas aman tetap berlaku — nol makian vulgar berat, rasisme,
  SARA, hinaan fisik/personal, pelecehan, ujaran kebencian.
- **Protect list (jangan pernah di-strip):** nama teknis persis apa adanya
  (`DriveEngine`, `writeGateStateProvider`, `WriteGate`, MTProto, TL Layer
  237, `core/chat`), semua perintah shell, nama file, path, URL, angka
  spesifikasi, tabel teknis, dan blok kode. Yang boleh ditulis ulang hanya
  prosa di sekitarnya.
- **Strip list:** seluruh sisa nada sastra/puitis/melankolis (*perahu kecil,
  menembus hujan, tangan yang sabar, dada sesak, bernapas tenang, halaman
  yang kembali ke buku, teka-teki tengah malam yang dingin*), calque
  `yang mana`, `di mana` sebagai kata hubung relatif, klaster birokrasi
  (*sehubungan dengan itu, dalam rangka, guna mewujudkan, kendati demikian,
  berkenaan dengan, terlepas dari hal tersebut*), promosi kosong
  (*revolusioner, solusi terbaik, modern*), dan buzzword Inggris
  (*seamless, sleek, delve, robust, leverage, blazingly fast*). Emoji
  dekoratif: nol. Satu alert GitHub maksimal, hanya bila benar-benar earned
  (mis. peringatan data safety).
- **DO / DON'T suara**
  - DO — `Cak kau tengok berkas yang tercecer di HP. Bujang lah, Vaultline nyapu satu-satu, kirim lewat awan Telegram, terus rakit balik sampai utuh.`
  - DO — `Bawaan write gate nahan operasi tulis. Bukanya yang satu gak pernah membuka yang lain, jadi panggilan tulis berhenti sebelum ngubah apa pun.`
  - DO — `Katalog SQLite jalan offline-first, tetep bisa dibuka pas sinyal lagi merajuk.`
  - DON'T — `Vaultline datang seperti perahu kecil yang tetap mendayung pelan menembus hujan.`
  - DON'T — `Dia menjaga satu janji kecil dengan tangan yang sabar, seperti surat lama yang menemukan alamat rumahnya.`
  - DON'T — `Solusi revolusioner dan seamless untuk kebutuhan modern kau.`
- Label SVG pendek dan langsung (`Dirobekin`, `Berangkat`, `Balik Utuh`,
  `cuma bagian berubah`, `udah beres`, `gerbang gagal-tutup`) supaya gak
  meluber keluar kotak pada downscale ~0,375× di HP.
- Baca keras-keras sebelum selesai: kalau kalimatnya cuma bisa ditulis mesin
  atau terdengar seperti terjemahan sok gaul, tulis ulang sampai terdengar
  kayak obrolan warkop beneran.

## Figur SVG murni di `.github/assets/`

- Pasangan dark/light selalu bersama, direferensikan lewat `<picture>` +
  `prefers-color-scheme` di README. Dilarang fragment
  `#gh-dark-mode-only`/`#gh-light-mode-only`.
- Pure SVG mandiri: CSS `@keyframes` saja dalam satu `<style>`. Dilarang
  `<script>`, `foreignObject`, handler `on*`, SMIL `<animate*>`, `<image>`,
  referensi eksternal (`url(http`, href http, `@import`).
- `@media (prefers-reduced-motion: reduce)` wajib mematikan semua animasi;
  frame statisnya harus tetap terbaca sebagai gambar yang utuh. Base state
  setiap elemen adalah state akhir yang terlihat.
- Satu motif per figur, satu cerita per loop. Geometri pada grid 4px,
  connector ortogonal, tidak ada garis yang menembus kotak, label tidak
  bertabrakan dengan kotak atau panah, teks tidak keluar viewBox.
- Validasi sebelum commit: XML well-formed, audit keamanan di atas lolos,
  ukuran wajar (target < 45 KB, hard cap 80 KB), ≤ 5 warna, kontras AA,
  `transform-box` pada setiap selector yang memakai scale/rotate.

## Pemicu otomatis — MUST UPDATE vs SKIP

Setiap tugas yang menyentuh kode wajib mengevaluasi matriks ini dan
memperbarui README (dan figur SVG yang relevan) **di PR yang sama** bila
tertrigger. Catat `README: Updated (<bagian>)` atau `README: N/A
(<alasan>)` di ringkasan PR.

**MUST UPDATE** `README.md` dan `.github/assets/*.svg` yang terpengaruh:

- fitur ditambah, dihapus, diubah nama, atau distabilkan.
- arsitektur, modul, protokol, penyimpanan, atau alur data berubah
  (perbarui `arch-*.svg`/`flow-*.svg` juga).
- target SDK/API/runtime/toolchain/platform berubah.
- perubahan API publik, CLI, konfigurasi, izin, atau artefak rilis.
- perubahan keamanan, privasi, enkripsi, telemetri, disclaimer, atau
  lisensi.
- perintah build/test/install yang terverifikasi atau lompatan versi
  utama.

**SKIP** (biarkan README tenang untuk noise kecil):

- refactor internal tanpa perubahan perilaku/API/arsitektur.
- perbaikan bug yang mengembalikan perilaku yang sudah terdokumentasi
  (kecuali menyelesaikan caveat yang tertulis di README).
- format, komentar, penamaan internal, atau test saja.
- perbaikan pixel UI minor.
- penambahan dependensi patch yang tidak mengubah syarat.
- penyesuaian cache CI atau draft WIP.

## Struktur README (urutan terkunci, suara tongkrongan Medan)

Hero SVG → badge hemat (maks 4–5, `flat-square`) → pembuka → fitur
grounded (tabel) → diagram arsitektur → diagram alur → platform → keamanan
→ build → rilis → verifikasi exact-CI → peta modul (`<details>`) → izin &
NOTICE → penutup. Nol screenshot, nol GIF/video, nol dinding badge
pelangi, nol emoji dekoratif.

## Cara belajar referensi (clean-room)

Referensi desain luar hanya dipelajari teknik dan bahasanya (komposisi,
kurva gerak, disiplin geometri, struktur bagian, lapisan anti-slop
Indonesia), lalu ditulis ulang 100% orisinal. Periksa LICENSE tiap repo
sebelum mempelajari; tanpa lisensi yang jelas, hanya gagasan umum yang
boleh diparafrase — tidak ada kode, aset, atau teks yang disalin. Clone dan
hasil studi tinggal di `/tmp`, tidak pernah masuk repository.

Suite referensi modern yang dipelajari (semua MIT/Apache-2.0, teknik saja):
`chanmeng-svg-animation-studio` (kompatibilitas `<img>` GitHub, nesting
statis vs animasi), `line-art-animation` (inversi siang/malam, ink-on-paper),
`motion-design-skill` (emotion-to-motion, ambient breath), `anidiagram`
(disiplin layout, gate kualitas), `SVG-skills` (`transform-box: fill-box`),
`draw-better-svg` (loop plan-draw-animate-render-repair),
`design-engineering` (kontras, easing, SOUL), `animdiagram` (satu `<style>`,
paket sekali jalan, arrival ring), `svg-diagram` (lint geometri), plus
lapisan anti-slop Indonesia (`anti-ai-slop`, `bahasa-skills`,
`rama-copywriting`, `anti-slop`, `stop-slop`).

## Gerbang validasi lokal

Sebelum commit selalu periksa — XML well-formed; nol `<script>`, SMIL,
`foreignObject`, `<image>`, handler `on*`, href atau URL eksternal;
pasangan dark/light lengkap; tiap berkas < 80 KB; teks tidak bertabrakan
dengan kotak dan panahnya; prosa nol `aku`/`saya`/`kami`, nol titik dua di
luar zona pengecualian, nol sisa sastra/melankolis, nol makian berat/SARA;
label SVG masih muat di kotaknya saat dirender ~360px; versionName README
sama dengan `app/build.gradle.kts`; perintah test persis CI tetap ada;
semua path relatif dan aset SVG ada.

## Penjaga CI

`.github/workflows/readme-guard.yml` menjalankan audit yang sama. Validasi
keras gagal hanya pada aset/embed yang benar-benar rusak. Pemeriksaan
suara prosa dan pengingat sinkronisasi bersifat advisori (warning), tidak
pernah memblokir refactor kecil. Jangan ubah workflow signing atau CI utama
dari pekerjaan README.

## Rubrik 6 dimensi (target ≥ 50/60, minimum 46/60)

Nilai masing-masing 1–10, hitung sebelum published:

1. *Nyawa, Karakter & Kedalaman Tongkrongan* — ceplas-ceplos, tengil tipis,
   nyambung ke mekanik asli, nol gombal dan nol sok gaul.
2. *Keterikatan Konteks Proyek* — gagal bila nama repo ditukar.
3. *Kewajaran Tongkrongan Medan* — nol kalke, nol kaku, nol `aku`/`saya`/
   `kami`, nol titik dua prosa, nol makian berat/SARA.
4. *Kejelasan Teknis & Kejujuran Fakta* — claim ledger 100% terverifikasi.
5. *Kualitas Gerak & Seni SVG* — `motion-design-skill` +
   `line-art-animation` + `anidiagram` + `transform-box` + Light/Dark.
6. *Keunikan & Variasi Identitas* — tidak terasa kloningan repo lain.

Di bawah 46: tulis ulang, jangan diterbitkan.
