<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/hero-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/hero-light.svg">
  <img alt="Vaultline — sobek-sobek disimpan, utuh dikembalikan" src=".github/assets/hero-dark.svg">
</picture>

![Versi](https://img.shields.io/github/v/release/akunaiku2-ux/TELMOD-ANJIR?style=flat-square)
![CI](https://img.shields.io/github/actions/workflow/status/akunaiku2-ux/TELMOD-ANJIR/ci.yml?style=flat-square)
![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?style=flat-square)
![Lisensi](https://img.shields.io/github/license/akunaiku2-ux/TELMOD-ANJIR?style=flat-square)

# Vaultline

Buat kamu yang berkasnya sudah tercecer ke mana-mana — foto di satu folder, skripsi di folder lain, hasil render hilang entah kapan terakhir dibuka — Vaultline adalah surat cinta yang ditulis dengan cara paling tidak romantis yang bisa kubayangkan: berkasnya disobek jadi potongan-potongan kecil, dikirim satu-satu ke awan Telegram, lalu dirakit lagi pelan-pelan sampai utuh seperti semula. Aku tidak akan bilang dia canggih. Dia cuma setia. Setiap potongan dijaga, setiap kepulangan dicatat, dan tidak ada satu pun yang dibiarkan pulang tanpa nama.

Aplikasi Android ini ditulis dengan Kotlin dan Jetpack Compose. Di baliknya ada implementasi MTProto 2.0 *clean-room* — ditulis dari spesifikasi resmi, bukan menyalin kode proyek lain — lengkap dengan katalog SQLite yang bekerja offline, alat impor dari teldrive dan PostgreSQL, dan pemutar berkas langsung tanpa perlu mengunduh semuanya dulu.

## Yang dia kerjakan buat kamu

- **Berkas pulang ke awan Telegram.** Vaultline berbicara ke Telegram lewat MTProto 2.0 pada TL Layer 237, dan menyimpan berkasmu sebagai pesan-pesan di akunmu sendiri. Akun yang dipakai tetap akunmu, bukan titipan server siapa-siapa.
- **Gerbang tulis yang bisa kamu kunci.** Secara bawaan ada *write gate* yang menahan operasi tulis ke akun Telegram. Kamu juga bisa menyalakan mode read-only di Settings — provider-nya (`readOnlyProvider` di `DriveEngine`) mematikan panggilan tulis sebelum sempat mengubah apa pun di akunmu.
- **Banyak akun, satu brankas.** Multi-akun dan bot-pool dikelola dari satu tempat, jadi kamu tidak perlu berpindah-pindah aplikasi hanya untuk memindahkan berkas antaridentitas.
- **Transfer lewat jalur mana pun yang sedang hidup.** HTTP, HTTPS, BitTorrent berbasis tracker, dan Telegram sama-sama didukung. Berkas besar dipecah per potongan (*part*) — secara bawaan 512 MiB per potongan — lalu dirakit kembali dan diverifikasi hash serta ukurannya sebelum dinyatakan utuh.
- **Pindahan dari rumah lama.** Impor teldrive v2 bisa membaca SQL, CSV, dan JSONL. Kamu juga bisa mengimpor langsung dari PostgreSQL atau Neon secara read-only, tanpa mengubah basis data sumbernya.
- **Pratinjau tanpa unduh panjang.** Media, gambar, PDF, teks, arsip, dan dokumen Office bisa diintip langsung. Ada juga galeri, sampah (trash), cadangan, sinkronisasi, pemindaian channel, dan penjelajahan dokumen SAF.
- **Dua bahasa, satu aplikasi.** Antarmuka tersedia dalam Bahasa Inggris dan Bahasa Indonesia.
- **Rahasia dijaga di brankas kecilnya sendiri.** Kredensial Telegram disegel memakai Android Keystore dan Google Tink. Vaultline tidak butuh Firebase dan tidak memasang analytics.

> [!IMPORTANT]
> Telegram bukan layanan cadangan yang bisa kamu andalkan selamanya. Simpan salinan kedua untuk berkas yang benar-benar tidak tergantikan. Vaultline menjaga berkasmu dengan rapi, tapi dia tidak bisa berjanji atas nama Telegram.

## Satu engine di tengah

Semua urusan berkas lewat `DriveEngine`. Antarmuka tidak berbicara langsung ke jaringan, dan katalog tidak menulis ke awan seenaknya. Urutannya selalu sama, dan itu hal yang baik — hal yang bisa diprediksi tidak pernah membuatmu cemas setengah mati.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/arch-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/arch-light.svg">
  <img alt="Arsitektur Vaultline: pengguna dan antarmuka terhubung ke DriveEngine, lalu ke MtprotoClient dan Telegram Cloud, katalog SQLite, transfer dan sync, serta musik YTM" src=".github/assets/arch-dark.svg">
</picture>

Katalog SQLite bekerja *offline-first*: daftar berkasmu tetap bisa dibuka saat jaringan sedang merajuk, dan sinkronisasi menyusul belakangan. Musik YTM (InnerTube, lengkap dengan lirik karaoke) tinggal di sisi antarmuka sebagai subsistem tersendiri, dengan aturan clean-room-nya sendiri.

## Potongan demi potongan, sampai pulang

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/flow-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/flow-light.svg">
  <img alt="Alur transfer berkas dalam potongan sampai utuh kembali, dan gerbang tulis yang menahan pemanggilan tulis saat mode read-only aktif" src=".github/assets/flow-dark.svg">
</picture>

Baris atas adalah perjalanan pulang: tugas masuk antrean, berkas dipotong-potong, potongan dikirim lewat MTProto, lalu semuanya dirakit dan diverifikasi. Baris bawah adalah penjaganya: begitu mode read-only aktif, panggilan tulis berhenti di gerbang. Tidak ada yang lolos dengan diam-diam.

## Platform yang dibutuhkan

| Kebutuhan | Versi atau target |
| --- | --- |
| Minimum SDK Android | API 26 |
| Target dan compile SDK | API 37 |
| ABI CPU | `arm64-v8a` |
| JDK | 21 |
| Gradle Wrapper | 9.3.1 |
| Android build tools (dipasang CI) | 37.0.0 |
| Versi aplikasi | 1.0.14, version code 15 |

Paketnya berbasis `arm64-v8a` dan disiapkan untuk ukuran halaman 16 KB. Kredensial Telegram dikelola langsung oleh aplikasi lewat Android Keystore.

## Bangun sendiri kalau mau

Pasang JDK 21 dan Android SDK 37 dengan paket `platform-tools` dan `build-tools;37.0.0`. Konfigurasi debug menunjuk file `debug.keystore` di root repository — file itu memang tidak disertakan, jadi buat ephemeral khusus lokal bila perlu (CI melakukan hal yang sama).

```bash
./gradlew :app:assembleDebug
```

APK debug dihasilkan di:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Rilis resmi

Atur ketiga variabel penandatanganan ini, dengan kunci tersimpan di alias `upload`:

```bash
export KEYSTORE_PATH=/absolute/path/to/upload.jks
export STORE_PASSWORD='your-store-password'
export KEY_PASSWORD='your-key-password'
```

Lalu bangun APK rilis bertanda tangan:

```bash
./gradlew :app:assembleRelease
```

Kalau `KEYSTORE_PATH` tidak diisi, konfigurasi Gradle memakai `my-upload-key.jks` di root repository. Build rilis membutuhkan salah satu dari keduanya.

Workflow `.github/workflows/release-apk.yml` membangun APK debug atau rilis, memverifikasi tanda tangan APK, membuat checksum, mengunggah artifact workflow, dan bisa membuat atau memperbarui GitHub Release. Kirim tag `v*` untuk memulainya:

```bash
git tag -a v<version> -m "Release Vaultline v<version>"
git push origin v<version>
```

Skrip pembantu di repository melakukan alur yang sama dengan pemeriksaan tambahan:

```bash
./scripts/trigger-release.sh <version> origin
```

Skrip itu menambahkan awalan `v` secara otomatis, menolak worktree yang kotor dan tag yang sudah ada, lalu mengirim branch dan tag saat ini untuk memulai workflow.

Untuk keystore rilis yang stabil, isi secret GitHub Actions berikut:

- `KEYSTORE_BASE64`
- `STORE_PASSWORD`
- `KEY_PASSWORD`

Keystore-nya harus berisi alias bernama `upload`. Kalau ketiga secret penandatanganan dikosongkan, workflow membuat keystore sementara dan mencantumkan mode penandatanganan sementara itu di catatan rilis.

## Peta rumahnya

```text
app/                     Aplikasi Android dan UI Jetpack Compose
core/model/              Model domain dan error bersama
core/tl/                 Definisi TL Telegram
core/mtproto/            Framing MTProto dan primitif kriptografi
core/client/             Klien Telegram dan dukungan proxy
core/db/                 Database SQLite tanpa Room dan migrasinya
core/importer/           Impor SQL, CSV, JSONL, dan PostgreSQL
core/engine/             Operasi akun dan drive
core/transfer/           Hashing dan penjadwalan transfer
core/botpool/            Koordinasi bot pool
core/downloader-http/    Dukungan unduh HTTP tersegmentasi
core/downloader-bt/      Dukungan BitTorrent tracker dan peer-wire
core/sync/               Mesin sinkronisasi
core/stream/             Streaming range dan respons HTTP range
core/tl-codegen/         Perkakas pembuatan kode TL
docs/                    Spesifikasi, keputusan, audit, dan format
scripts/                 Otomatisasi repository
```

Ada 15 modul Gradle: `:app` ditambah 14 modul di bawah `core/`, persis seperti yang didaftarkan di `settings.gradle.kts`.

## Periksa sebelum percaya

Repository ini membawa unit test JVM dan cakupan test Robolectric Android untuk modul core dan perilaku aplikasi. Perintah di bawah ini persis yang dijalankan CI pada setiap pull request ke `main`:

```bash
./gradlew :core:model:test :core:tl:test :core:tl-codegen:test :core:mtproto:test :core:client:test :core:transfer:test :core:botpool:test :core:sync:test :core:importer:test :core:stream:test :app:testDebugUnitTest --no-daemon --stacktrace
./gradlew :app:lintDebug --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```

Operasi Telegram langsung, kredensial Telegram asli, koneksi PostgreSQL atau Neon yang nyata, tracker eksternal, alur biometrik di perangkat fisik, dan perilaku khas tiap OEM tetap membutuhkan kredensial runtime atau perangkat keras tersendiri. Test di atas membuktikan kode di repository ini berperilaku seperti yang tertulis — sisanya adalah urusanmu dengan perangkatmu sendiri.

## Baca-baca dulu

- [Arsitektur dan spesifikasi](docs/SPEC.md)
- [Progres pengembangan](docs/PROGRESS.md)
- [Keputusan dan status verifikasi](docs/DECISIONS.md)
- [Audit celah dan paritas](docs/GAP-AUDIT.md)
- [Catatan keamanan](docs/security.md)
- [Format sinkronisasi](docs/sync-format.md)
- [Format impor teldrive](docs/teldrive-import.md)

## Lisensi dan asal-usul

Vaultline dilisensikan di bawah Apache License 2.0. Lihat [LICENSE](LICENSE) dan [NOTICE](NOTICE).

Catatan asal-usulnya penting, jadi kutulis apa adanya: ini implementasi Android Kotlin yang dikerjakan secara *clean-room*. Skema TL Telegram (`mtproto.tl`, `api.tl`) dan kunci RSA publiknya berasal dari spesifikasi protokol resmi Telegram Desktop. Tidak ada kode yang disalin dari teldrive, gotd/td, TDLib, Telethon, atau Pyrogram.

---

Berkasmu mungkin jauh, bentuknya mungkin sudah jadi potongan-potongan kecil, tapi selama Vaultline yang membawa, dia selalu tahu jalan pulang. Itu saja janji yang bisa dia tepati — dan dia menepatinya setiap kali.
