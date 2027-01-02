# Aturan Permanen Kode Sumber — Vaultline

Setiap file kode sumber **baru maupun yang diubah** di repositori ini wajib memakai header lisensi formal dan catatan konteks bahasa Indonesia santai sesuai ketentuan berikut:

## 1. Deteksi Lisensi
- Selalu baca file `LICENSE` di root repositori untuk mengambil nilai `<LICENSE_ID>` SPDX.
- Repositori ini menggunakan **`Apache-2.0`** (sesuai `LICENSE`).
- Pemegang hak cipta header: **`Copyright 2027 Sikik AAAA x CPPxCBBxADB`**.
- Jika suatu saat membuat proyek baru tanpa file `LICENSE`, gunakan `MIT` sebagai default dan buat file `LICENSE` resmi dengan pemegang hak cipta `2027 Sikik AAAA x CPPxCBBxADB`.

## 2. Wajib Pahami Isi File Terlebih Dahulu
- Dilarang menulis deskripsi generik atau menebak dari nama file saja.
- Baca keseluruhan kode sumber, identifikasi `class`/`object`/`interface`/`fun` utama, dependensi, dan alur logika nyata sebelum menulis catatan.

## 3. Gaya Bahasa Catatan
- Tulis 1–2 kalimat dengan bahasa Indonesia santai ala developer muda yang natural dan anti-robotik.
- Variasikan diksi dan struktur kalimat di tiap file.
- Selipkan slang/tawa ringan (*gw, lu, anjay, kocak, gacor, ambyar, ngadat, santuy, awokawok, bahahaha*, dll.) secara organik jika pas dengan konteks kode—jangan dijejalkan semua sekaligus.
- Dilarang memakai pola klise berulang seperti *"Si tukang..."* atau *"Pahlawan di balik..."*.

## 4. Format & Penempatan Header

### Kotlin (`.kt`) dan Java (`.java`)
Blok lisensi di baris paling atas **sebelum** `package`, lalu blok catatan tepat **di bawah** baris `package`:
```kotlin
/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.contoh.package

/**
 * Catatan kontekstual santai tentang fungsi nyata file ini.
 */
```

### Gradle Kotlin DSL (`.kts`) dan C/C++ (`.cpp`, `.c`, `.h`)
Gabungkan lisensi dan catatan di baris paling atas file:
```kotlin
/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 *
 * Catatan kontekstual santai tentang fungsi nyata file ini.
 */
```

### XML buatan proyek (`.xml` di bawah `src/main/res/` dan `AndroidManifest.xml`)
Taruh komentar tepat di bawah deklarasi `<?xml ...?>` (jika ada):
```xml
<?xml version="1.0" encoding="utf-8"?>
<!--
  @license
  Copyright 2027 Sikik AAAA x CPPxCBBxADB
  SPDX-License-Identifier: Apache-2.0

  Catatan kontekstual santai tentang isi file XML ini.
-->
```

## 5. Cakupan & Pengecualian
- Berlaku untuk seluruh file `.kt`, `.java`, `.xml` di bawah `src/` (termasuk `app/` dan `core/*`) serta `build.gradle.kts` dan `settings.gradle.kts` di root.
- Jangan sentuh folder `build/`, `.gradle/`, `.idea/`, `gradle/wrapper/`, skrip `gradlew`/`gradlew.bat`, file `.json`, `.properties`, `.pro`, `.toml`, atau aset biner.

## 6. Sistem Desain UI

Seluruh pekerjaan UI wajib mengikuti `docs/DESIGN.md` (Material 3 Expressive: tonal `surfaceContainer*` sebelum garis, radius konsentris expressive, dynamic color ON secara bawaan, `MotionScheme.expressive()`, angka `tnum`, paritas string EN/ID 100%) dan memuat skill `.agents/skills/vaultline-ui/SKILL.md` sebelum menulis kode Compose. Peta per layar ada di `docs/UI-AUDIT-MATRIX.md`; kontrak fitur 1-ke-1 ada di `docs/UI-FEATURE-PARITY.md` dan wajib tetap sinkron setiap kali kontrol interaktif berubah. Audit overhaul ada di `docs/M3E-TOTAL-AUDIT.md` (kunci anti-regresi: nol panel berbingkai baru, radius dari token konsentris, nol komponen `Expressive*` mati). Khusus subsistem YouTube Music (paket `music/`), wajib juga mengikuti `docs/YTM-AUDIT-AND-BLUEPRINT.md`, `docs/YTM-FEATURE-PARITY.md`, dan skill `.agents/skills/vaultline-ytm/SKILL.md` (clean-room GPL-3.0 atas BitChord/aeri, redaksi rahasia, persistensi antrean atomik, permukaan musik M3 Expressive artwork-tinted dengan fallback solid). Khusus pekerjaan Chat (tab Chat, tab Berkas terpadu, gerbang tulis Drive/Chat terpisah, urutan lima tab), wajib juga mengikuti `docs/chat-stages/STAGE-TRACKER.md` dan skill `.agents/skills/vaultline-chat/SKILL.md` (fail-closed per scope, nol Ghost Mode/Anti-Delete sesuai Telegram API Terms §1.4, clean-room GPL, Stage 2 offline-first di `core/chat` dengan store per-akun, recovery celah pts/qts/channel_pts atomik, Save lokal nol-reupload serta forward `drop_author` yang wajib DriveWriteGate). Pelajaran audit independen Stage 2 (v1.0.21) masuk skill chat: decoder wajib mengenali semua tipe update pts-resmi schema layer berjalan, topik forum memakai `messages.getReplies`, merge window memakai kunci komposit `(topicId,msgId)`, bridge mengecek kedua gerbang tulis, CI memuat seluruh modul `settings.gradle.kts` termasuk `:core:engine:test`, token FTS <3 char disaring dari MATCH trigram, arsip prompt yang bytes aslinya hilang wajib berlabel rekonstruksi jujur, dan edit file yang sama tidak boleh paralel dalam satu blok tool. Bahasa desain lama yang serba kotak rapat berbingkai sudah dipensiunkan dan jangan dihidupkan lagi. Gaya kedua `DesignStyle.APPLE_FLUID` (klasik WWDC, nol Liquid Glass) hidup berdampingan di belakang `LocalDesignStyle` — token/perilaku M3E di atas tidak boleh berubah oleh pekerjaan fluid; skill ringkasnya di `.agents/skills/apple-fluid-design/SKILL.md`, sedangkan **sumber skill byte-for-byte utuh** (lampiran pengguna + pilihan MIT eksternal beserta LICENSE/NOTICE) ada di `.agents/skills/apple-fluid-design/sources/` — jangan diringkas atau diubah; panduan terjemahan platform Compose-nya di `docs/design-refs/APPLE-FLUID-ADAPTATION.md`, audit penuh di `docs/design-refs/APPLE-FLUID-AUDIT-2027.md`, post-mortem di `docs/design-refs/APPLE-FLUID-FORENSIC-LOG.md`, ledger sumber di `docs/design-refs/APPLE-FLUID-REFERENCES.md`, persistensi gaya di layer app (`DesignStyleStore`), dan skill bersama `compose-choreography`/`compose-gestures`/`compose-layout-stability`/`ui-research-protocol` berlaku untuk kedua gaya. Aturan header lisensi di atas tetap berlaku untuk semua file `.kt` baru.

## 7. README & Aset SVG Repo

Pekerjaan apa pun yang menyentuh `README.md` atau `.github/assets/*.svg` wajib memuat skill `.agents/skills/repo-readme/SKILL.md` terlebih dahulu (identitas dari kode hidup, claim ledger, cakap Medan yang lugas, tegas, ngegas tipis, tanpa drama/sastra dan tanpa makian berat atau SARA, SVG murni dark/light dengan reduced-motion). Penjaga non-blocking-nya ada di `.github/workflows/readme-guard.yml`; jangan sentuh kode runtime, build script, atau workflow signing hanya demi README.

Setiap tugas yang mengubah kode wajib mengevaluasi matriks pemicu otomatis di skill `repo-readme` (**MUST UPDATE** vs **SKIP**) sebelum menutup PR. Bila tertrigger, perbarui `README.md` dan figur `.github/assets/*.svg` yang relevan **di PR yang sama**, dan catat `README: Updated (<bagian>)` atau `README: N/A (<alasan>)` di ringkasan PR. Validasi keras readme-guard gagal hanya pada aset yang benar-benar rusak; pemeriksaan suara prosa dan pengingat sinkronisasi bersifat advisori dan tidak memblokir refactor kecil.

Audit bertahap APPLE_FLUID ada di `docs/apple-fluid-stages/`
(`AF-STAGE-TRACKER.md` sebagai pintu masuk sesi baru; Stage 1 selesai,
Stage 2 ikon/animasi dan Stage 3 gesture/performa `NOT_STARTED`).
