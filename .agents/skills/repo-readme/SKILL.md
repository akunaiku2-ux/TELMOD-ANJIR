---
name: repo-readme
description: "Vaultline repo-readme skill. Load whenever creating, editing, reviewing, or validating README.md, any .github/assets/*.svg figure, or this skill itself. Mandates identity-from-code (no fabricated claims), the plain-spoken Medan voice and non-formal sentence structure (no literary drama, no stiff report patterns, no heavy profanity or SARA), paired dark/light animated pure-SVG rules (no script, reduced-motion, transform-box, security audit), the locked layout/motif/motion identity, the MUST UPDATE vs SKIP auto-trigger matrix, and the readme-guard checks. Runtime app code is out of scope."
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
- **Suara** — cakap Medan lugas, tegas, ngegas tipis tapi akrab, kayak
  orang ngobrol di warkop soal kerjaan, bukan curhat puitis. Kalimat
  pendek, konkret, berisi fakta dan keluhan praktis. Kata ganti dipakai
  secukupnya, diulang sesukanya (bukan ditempel di tiap kalimat). `aku`,
  `saya`, dan `kami` dilarang (termasuk bentuk lekatannya). Titik dua
  dilarang dalam prosa; pengecualian hanya perintah exact, URL, dan atribut
  `<picture>`. **Batas aman keras** — makian kasar/vulgar berat, rasisme,
  SARA, penghinaan fisik/personal, pelecehan, dan ujaran kebencian
  dilarang total.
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

## Suara: cakap Medan yang lugas, bukan brosur atau sastra

Cakap Medan itu bahasa Indonesia dialek Medan yang dibentuk Melayu Deli,
Batak, dan campuran etnis kota itu. Ciri utamanya **lugas, tegas, agak
ngegas, tapi nggak baperan** — orangnya males muter-muter, jadi kalimatnya
pendek dan langsung ke pokok urusan. Emosinya ada di sikap praktis dan
celoteh kering, bukan di majas sedih atau janji muluk. Rujukan lapangan
untuk ritme dan kosakata: obrolan warkop Medan di TikTok
(`#bahasamedan`, `#cakapmedan`, `#anakmedan`, akun kamus bahasa Medan),
Terminal Mojok *"Mengenal Bahasa Medan Sehari-hari"*, Indozone tentang
warganet TikTok, serta kamus cakap Medan (tehsusu, Kamus Melayu Medan,
kamus-medan.blogspot.com).

- **JANGAN menjelaskan atau mempromosikan fitur (aturan paling penting).**
  Tidak boleh ada tur fitur, tabel fitur, paparan mekanisme, atau ajakan
  pakai — `Aplikasi ini menyediakan…`, `nah lo pake ini aja, disobek
  sikit-sikit…`, `Fitur X bekerja dengan…` — itu semua kerasa kayak jualan
  ikan walau diksinya sudah Medan. Prosa cuma obrolan: reaksi, sindiran,
  teguran, tanya-jawab sendiri, arahan sambil nunjuk (`empat kartu itu ko
  tengok aja, jangan nanya, pala lah kau`, `cak cari-cari jalur belakang`,
  `jangan merepet dulu, baca terus`). Yang boleh tetap ada sebagai data
  mentah: tabel spesifikasi, tabel keamanan, perintah build/test,
  daftar modul, izin, batasan, lisensi/attribusi, dan link docs — semua
  harus akurat dan bisa di-copy, tapi **bukan daftar keunggulan**.
- **Pembuka dan register chat, huruf kecil, ala orang ngetik ke teman.**
  Mulai langsung dengan sapaan Medan, bukan pengantar: `Woi bujang, cak lah
  ko tengok ini... aih, jangan palak dulu, ku dah baca omongan ko tadi.`
  Ritme selanjutnya kek obrolan kita — `nda lah ku bikin tur fitur lagi`,
  `cemana? ya gitu lah`, `makannya bikin cadangan di tempat lain`, `pala
  lah, tak usah`, `awas kau kalo…`, `ya udah segitu`. Hampir semua awal
  baris huruf kecil (kecuali pembuka yang memang disapa tegas), tanda baca
  minim, koma beruntun, pengulangan kasar untuk penekanan, akhir paragraf
  yang nggak dipoles. **Wujud dokumennya juga ikut berubah** — nol `##`
  heading seksi, prosa ngalir terus dari satu gambar ke gambar berikutnya
  dengan pivot ngobrol (`eh, satu dulu sebelum…`, `mau build sendiri?`,
  `cek dulu baru percaya`), tabel teknis jadi catatan sikit / data mentah.
  Dilarang pengantar "kenalin aplikasi", penutup bermoral, atau CTA promosi.
- **JANGAN masukin isi percakapan atau riwayat suntingan ke README.** Nggak
  boleh ada `ko bilang jan…`, `ku dah baca omongan ko tadi`, `tak ada tur
  fitur di sini`, `tak ada yang ku jual`, `jangan suruh ku bacain`, atau
  komentar meta soal cara README ditulis. Register obrolan itu dipakai
  buat ngomongin **repo dan pemakaiannya**, bukan buat ngulang instruksi
  atau drama proses edit.
- **Kata ganti alami, bukan ditempel.** `lo` dan `ko` jadi tulang punggung
  obrolan, `kau` cuma di seruan tegas sesekali (`awas kau kalo…`), `mu`
  kalau memang nyambung, `we`/`kelen` buat sapaan kelompok sekali-kali.
  `awak` dihindari (maknanya gampang bergeser dan sering terasa cringe).
  `aku`, `saya`, `kami` dilarang total. Batas aman tetap berlaku — nol
  makian vulgar berat (`pukimbek`, dll.), rasisme, SARA, hinaan fisik,
  pelecehan, ujaran kebencian. **Kata agak kasar ala Medan justru dipakai
  supaya nggak kerasa manis** — `bodat lah kau`, `bapakmu lah`, `dasar`,
  `palak`, `merepet`, `kaco`, `semak`, `loak`, `kekeh`, `ngarang`,
  `sok tau` / `sok aman` / `sok pinter`, `gila kali`, `ngeri`, `ngomong
  kosong`, `bujang`, `we` — sebagai celoteh bercanda/teguran, bukan
  serangan pribadi yang sesungguhnya.
- **Kosakata luas, dipilih sesuai konteks, bukan ditempel bertumpuk.**
  Penguat `kali` (bukan `banget` tiap kalimat), penegas akhir `lah`/`bah`/`we`,
  penyambung `makannya`, `cak` (coba), `tengok` (lihat), `sikit`, `pala`
  (gak seberapa), `siap` (beres), `paten` / `main kali` (bagus), `gak
  kaleng-kaleng`, `tak usah`, `kek gitu` / `cemana`, `rupanya`, `palak`
  (kesal), `litak` (capek), `kaco` / `semak` / `loak` (berantakan),
  `cengkunek` (omong kosong), `deking` (andalan), `gaskeun`, `santuy`,
  `aman aja`. Satu dua kata per paragraf sudah cukup. **Dilarang** memakai
  seruan stiker (`bujang lah`, `sikik aaaa`, `cak kau tengok`, `gas lah`)
  berulang-ulang atau menaruh slang di setiap awal kalimat — itu yang bikin
  terasa dipaksakan dan cringe. Pengecualian: sapaan pembuka `Woi bujang,
  cak lah ko tengok ini...` dipakai sekali saja, jangan diulang jadi stiker.
- **Sintaksis non-baku (ini yang paling sering terlewat).** Mengganti
  kosakata saja tidak cukup kalau pola kalimatnya tetap rapi seperti laporan.
  Tulis seperti orang ngomong langsung — fragmen, kalimat terpotong, tanya
  jawab sendiri, sisipan pakai `—` atau `(...)`, koma panjang, dan lompatan
  kecil antar ide. Contoh pola yang dipakai `Hasil render? Ilang, gak tau
  kapan.`, `Sinyal putus? Daftar berkas masih kebaca kok.`, `Firebase? Gak.
  Analytics? Juga gak.`, `Kenapa ribet-ribet begini? Biar gak perlu nebak.`,
  `Ngapain nunggu satu sesi penuh? Tak usah.`, `Gak ada yang tembus, aman
  lah.`.Variasikan panjang kalimat secara kasar: ada potongan tiga kata, ada
  kalimat ngomel panjang. Dilarang pola baku `Subjek + predikat + keterangan
  lengkap` berulang, kalimat topik yang terlalu rapi, ringkasan paralel
  `A lewat X, B lewat Y, C lewat Z`, dan transisi tulisan `Berikut ini`,
  `Selain itu`, `Dengan demikian`, `Yang ada hanya`, `Secara bawaan` di
  prosa. Judul bagian juga ngobrol (`Apa aja sih yang dikerjain`, `Bangun
  sendiri`), bukan `Fitur Utama` / `Persyaratan Sistem`.
- **Nada emosional:** tenang, pragmatis, sedikit ngeyel. Humor kering yang
  nyambung ke fungsi nyata (`makannya gak ketemu file rusak di ujung`,
  `bikin gondok seminggu`, `gak ikut ngambek`, `gak usah dibujuk`), bukan
  curhat. Dilarang mengubah mekanik jadi kisah sedih — tak usah ada `perahu`,
  `hujan`, `surat lama`, `tangan sabar`, `janji setia`, `pintu yang terbuka`,
  `dada sesak`, `pulang utuh`, atau meta-comentar soal `kata-kata manis`.
  Kata `sobek`, `kepingan`, `gerbang tulis`, dan `katalog` boleh dipakai
  karena istilah mekanik repo, tapi dibahas seperti spesifikasi, bukan syair.
- **Protect list (jangan pernah di-strip):** nama teknis persis apa adanya
  (`DriveEngine`, `writeGateStateProvider`, `WriteGate`, MTProto, TL Layer
  237, `core/chat`), semua perintah shell, nama file, path, URL, angka
  spesifikasi, tabel teknis, dan blok kode. Yang boleh ditulis ulang hanya
  prosa di sekitarnya.
- **Strip list:** seluruh sisa nada dramatis/puitis/melankolis (*perahu kecil,
  menembus hujan, tangan yang sabar, bernapas tenang, halaman kembali ke
  buku, teka-teki tengah malam, janji muluk*), calque `yang mana`, `di mana`
  sebagai kata hubung relatif, klaster birokrasi (*sehubungan dengan itu,
  dalam rangka, guna mewujudkan, kendati demikian, berkenaan dengan,
  terlepas dari hal tersebut*), promosi kosong (*revolusioner, solusi
  terbaik, modern*), buzzword Inggris (*seamless, sleek, delve, robust,
  leverage, blazingly fast*), serta slang Medan yang diulang-ulang tanpa
  fungsi. Emoji dekoratif: nol. Satu alert GitHub maksimal, hanya bila
  benar-benar earned (mis. peringatan data safety).
- **DO / DON'T suara & struktur**
  - DO — `we, ini Vaultline. ko tau lah ribetnya nyari berkas di HP, satu di folder ini satu di folder itu, hasil render ilang lagi, capek kali. nah lo pake ini aja, gak usah kujelasin panjang-panjang, cak ko coba sendiri dah paham.`
  - DO — `gambarnya ko tengok aja, gak usah kubacain. sinyal putus? daftar berkas tetap kebaca, gak ngambek.`
  - DO — `baris atas ko baca sendiri — antrean, iris, MTProto, susun balik, hash + ukuran dicek dulu baru ditulis. gak ada yang asal comot.`
  - DON'T (menjelaskan isi aplikasi, walau pakai slang) — `Vaultline menyediakan fitur penyimpanan berkas di akun Telegram dengan mekanisme pemecahan 512 MiB dan verifikasi hash.`
  - DON'T (baku, rapi, berjarak) — `Aplikasi ini ditulis menggunakan Kotlin dan Jetpack Compose dengan arsitektur offline-first yang handal.`
  - DON'T (dramatis) — `Vaultline datang seperti perahu kecil yang tetap mendayung pelan menembus hujan.`
  - DON'T (stiker slang) — `Bujang lah, cak kau tengok berkas yang tercecer, sikik aaaa, awak nyapu sampai pulang utuh!`
- Label SVG pendek dan lugas (`Iris`, `Kirim`, `Susun Balik`, `cuma bagian
  berubah`, `udah beres`, `kredensial disegel`) supaya gak meluber keluar
  kotak pada downscale ~0,375× di HP.
- Baca keras-keras sebelum selesai: kalau ada kalimat yang terdengar kayak
  syair, brosur, atau orang luar yang sok pakai slang Medan, hapus majasnya
  dan tulis ulang pakai kalimat kerja yang terus terang.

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
luar zona pengecualian, nol sisa drama/sastra/melankolis, nol pola laporan
baku, nol makian berat/SARA;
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

1. *Nyawa, Karakter & Ketegasan Cakap Medan* — lugas, ngegas tipis, humor
   kering nyambung ke mekanik asli, nol drama dan nol sok gaul.
2. *Keterikatan Konteks Proyek* — gagal bila nama repo ditukar.
3. *Register Chat & Anti-Penjelasan* — prosa ngobrol huruf kecil, bukan
   tur fitur; fakta teknis hidup di tabel/kode, nol pola laporan baku,
   nol diksi dipaksakan, nol `aku`/`saya`/`awak`/`kami`, nol titik dua
   prosa, nol makian berat/SARA.
4. *Kejelasan Teknis & Kejujuran Fakta* — claim ledger 100% terverifikasi.
5. *Kualitas Gerak & Seni SVG* — `motion-design-skill` +
   `line-art-animation` + `anidiagram` + `transform-box` + Light/Dark.
6. *Keunikan & Variasi Identitas* — tidak terasa kloningan repo lain.

Di bawah 46: tulis ulang, jangan diterbitkan.
