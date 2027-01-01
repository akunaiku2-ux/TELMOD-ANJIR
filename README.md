<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/hero-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/hero-light.svg">
  <img alt="Vaultline — berkas dirobekin, disimpan, balik utuh" src=".github/assets/hero-dark.svg">
</picture>

![Versi](https://img.shields.io/github/v/release/akunaiku2-ux/TELMOD-ANJIR?style=flat-square)
![CI](https://img.shields.io/github/actions/workflow/status/akunaiku2-ux/TELMOD-ANJIR/ci.yml?style=flat-square)
![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?style=flat-square)
![Lisensi](https://img.shields.io/github/license/akunaiku2-ux/TELMOD-ANJIR?style=flat-square)

# Vaultline

Cak kau tengok berkas yang tercecer di HP, foto yang nyangkut di satu sudut, tugas akhir yang ilang di sudut lain, hasil render yang gak ketauan ke mana. Bujang lah, Vaultline nyapu satu-satu, kirim lewat awan Telegram, terus rakit balik sampai utuh dengan nama aslinya. Gak banyak janji manis, yang ada kerja beneran.

Aplikasi Android ini ditulis pakai Kotlin dan Jetpack Compose, dibangun *clean-room* dari spesifikasi resmi Telegram Desktop. Gak ada kode curi-curi dari proyek lain. Yang ada katalog SQLite yang tetep jalan pas sinyal putus, perkakas impor teldrive dan PostgreSQL buat bawa berkas lama pulang, plus streaming langsung jadi kau gak perlu nunggu seluruh berkas pindah baru bisa buka isinya.

> [!IMPORTANT]
> Telegram itu awan punya orang lain, gede tapi bukan abadi. Jangan jadikan dia satu-satunya tempat buat berkas yang kalau ilang bikin kau pusing berhari-hari. Bikin salinan kedua, titip di tempat lain. Vaultline jagain perjalanan berkas kau, tapi soal jaminan dari Telegram, itu bukan urusan awak.

## Apa yang dikerjain tanpa ribet

Vaultline gak mau jadi segalanya. Dia pegang satu janji doang, diulang terus sampai tiap kepingan balik utuh. Ini isinya, apa adanya.

| Kemampuan | Cara kerjanya |
| --- | --- |
| Berkas balik ke awan Telegram | Ngobrol lewat MTProto 2.0 di TL Layer 237, berkas disimpan sebagai pesan di akun kau sendiri. Rumahnya tetep punya kau, bukan titipan server orang lain. |
| Gerbang tulis yang bisa dikunci | Secara bawaan *write gate* nahan operasi tulis ke akun Telegram. Drive dan Chat kini dijaga gerbangnya masing-masing lewat `writeGateStateProvider` di `DriveEngine`, dan buka yang satu gak pernah membuka yang lain, jadi panggilan tulis berhenti sebelum sempat ngubah apa pun. |
| Chat yang nyusul belakangan | Tab Chat di urutan kedua dock kini jadi pembaca riwayat *offline-first*. Mesin sinkron `core/chat` jagain katalog chat per akun di SQLite sendiri, nutup celah urutan pesan, dan kasih daftar dialog, topik forum, pencarian lokal, serta viewer baca-saja dari data nyata. Media boleh disimpan ke katalog Vaultline sebagai indeks referensi tanpa unduh ulang, atau diteruskan tanpa kutip ke channel penyimpanan bila gerbang Drive lagi kebuka. |
| Satu brankas, banyak akun | Multi-akun dan bot-pool diurus dari satu tempat, jadi pindah berkas antaridentitas gak perlu drama pindah aplikasi. |
| Dirobekin biar enteng dikirim | HTTP, HTTPS, BitTorrent berbasis tracker, dan Telegram sama-sama bisa dipakai. Berkas gede diiris per *part*, bawaan 512 MiB per kepingan, lalu tiap kepingan dicek hash dan ukurannya sebelum dirakit balik. |
| Pindahan dari tempat lama | Impor teldrive v2 baca SQL, CSV, dan JSONL. PostgreSQL dan Neon juga bisa diajak pulang secara read-only, tanpa ngubah basis data sumbernya. |
| Intip isi tanpa nunggu kelar | Media, gambar, PDF, teks, arsip, dan dokumen Office bisa dibuka langsung dari tempatnya. Galeri di dalam Berkas, trash, cadangan, sinkronisasi, pemindaian channel, dan penjelajahan dokumen SAF ikut jaga berkas tetap rapi. |
| Dua bahasa | Antarmuka tersedia dalam Bahasa Inggris dan Bahasa Indonesia. |
| Rahasia disegel sendiri | Kredensial Telegram disegel pakai Android Keystore dan Google Tink. Vaultline gak butuh Firebase dan gak pasang analytics. |

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/feature-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/feature-light.svg">
  <img alt="Empat kartu fitur Vaultline, Delta Sync, Loopback Stream, Telegram Import, dan Music YTM, semuanya offline-first" src=".github/assets/feature-dark.svg">
</picture>

Empat andalan itu berjejer rapi, masing-masing pegang tugas sendiri tanpa campur aduk. Berkas balik lewat MTProto 2.0 di TL Layer 237, gerbang tulis gagal-tutup dari langkah pertama, chat nunggu data nyata, banyak akun kumpul dalam satu brankas, berkas gede diiris per 512 MiB dan dicek sidik jarinya sebelum dirakit, lalu tempat lama dari teldrive v2 dan PostgreSQL diajak pindah tanpa diubah-ubah. Katalog dan antarmukanya offline-first, jadi kau masih bisa intip daftar berkas walau sinyal lagi ngadat.

## Si penjaga gerbang

Semua urusan berkas muara ke `DriveEngine`, penjaga gerbang yang nyatet siapa masuk, siapa keluar, dan berkas apa yang lagi dititipin. Antarmuka gak langsung ngobrol sama jaringan, katalog juga gak nulis ke awan seenaknya. Urutannya tetep sama tiap kali, jadi berkas kau gak bakal jadi teka-teki pas lagi buru-buru.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/arch-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/arch-light.svg">
  <img alt="Arsitektur Vaultline, kau dan Compose UI lewat DriveEngine ke MtprotoClient dan Telegram Cloud, katalog SQLite, transfer dan sync, serta musik YTM" src=".github/assets/arch-dark.svg">
</picture>

Katalog SQLite jalan *offline-first*, tetep bisa dibuka pas sinyal lagi merajuk. Daftar berkas kau gak ikut mati cuma karena jaringan putus. Sinkron nyusul belakangan, gak memaksa siapa pun balik sebelum waktunya. Di sebelahnya, musik YTM jalanin lirik karaoke dari InnerTube dengan aturan *clean-room* sendiri.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/sync-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/sync-light.svg">
  <img alt="Sinkronisasi Vaultline, perangkat, katalog SQLite, dan Telegram Cloud dihubungkan oleh paket delta yang naik turun" src=".github/assets/sync-dark.svg">
</picture>

Sinkron delta jalan dua arah pakai aturan yang sama. Perubahan kecil dari perangkat naik satu-satu, katalog nyatet langsung tanpa nunggu malam, terus paket *sync* turun bawa perubahan dari awan. Dua arah jalan bareng tanpa saling tabrak, masing-masing bawa catatan sendiri.

## Dirobekin, dikirim, dirakit balik

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/flow-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/flow-light.svg">
  <img alt="Alur transfer berkas dalam potongan sampai utuh kembali, dan gerbang tulis yang menahan pemanggilan tulis saat mode read-only aktif" src=".github/assets/flow-dark.svg">
</picture>

Baris atas nunjukin perjalanan berkas dari awal sampai utuh. Tugas masuk antrean satu-satu, berkas diiris jadi kepingan, kepingan berangkat lewat MTProto, terus dirakit balik dan dicek hash serta ukuran sebelum pintu dibuka. Baris bawah urusan lain yang sama pentingnya. Begitu mode read-only aktif, panggilan tulis berhenti tepat di gerbang, gak ada yang nyelip masuk diam-diam.

## Syarat biar jalan

| Kebutuhan | Versi atau target |
| --- | --- |
| Minimum SDK Android | API 26 |
| Target dan compile SDK | API 37 |
| ABI CPU | `arm64-v8a` |
| JDK | 21 |
| Gradle Wrapper | 9.3.1 |
| Android build tools (dipasang CI) | 37.0.0 |
| Versi aplikasi | 1.0.23, version code 24 |

Paketnya berbasis `arm64-v8a` dan disiapkan buat ukuran halaman 16 KB. Kredensial Telegram dijaga langsung sama aplikasi lewat Android Keystore, gak dititipin ke tetangga.

## Urusan kunci dan rahasia

Vaultline jagain rahasia dengan cara yang lugas, tanpa hiasan. Ini batas-batasnya, cek sendiri di [docs/security.md](docs/security.md).

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/security-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/security-light.svg">
  <img alt="Keamanan Vaultline, Android Keystore di kiri, segel XChaCha20Poly1305 di tengah, dan WriteGate yang gagal-tutup di kanan" src=".github/assets/security-dark.svg">
</picture>

Gambar di atas ringkas cara rahasia disegel dan cara gerbang berjaga. Di kiri, Android Keystore pegang master key 256-bit buat segel kredensial lewat AES-GCM. Di tengah, segel Tink ngunci rahasia pakai XChaCha20Poly1305. Di kanan, WriteGate berdiri gagal-tutup, jadi panggilan tulis berhenti di gerbang dan gak ada yang nyelip masuk.

| Aspek | Faktanya |
| --- | --- |
| Enkripsi rahasia | Rahasia lokal (`auth_key`, sesi, token bot, kunci proxy, kunci `TDE1`) disegel Google Tink `XChaCha20Poly1305` dengan master key 256-bit yang dibungkus Android Keystore AES-GCM, StrongBox bila tersedia. |
| Backup | `android:allowBackup="false"` aktif, agar rahasia dan katalog tidak ikut tersalin otomatis. |
| Redaksi log | Nomor telepon, `api_hash`, token bot, `auth_key`, token stream, dan URI PostgreSQL disamarkan sebelum masuk log. |
| Mode aman | Setelah impor, *read-only* aktif bawaan. Kedua gerbang tulis gagal-tutup (*fail-closed*) sejak awal, dan membuka tulis butuh frasa konfirmasi serta sampel yang lulus dalam 7 hari terakhir. |
| Jaringan | `network_security_config` melarang cleartext global, kecuali `127.0.0.1` dan `localhost` untuk `LoopbackRangeServer`. Validasi TLS tidak pernah dimatikan. |
| Impor basis data | PostgreSQL/Neon berjalan sekali pakai read-only via TLS. Connection string tidak ditulis ke disk atau log, dan password `CharArray` dinolkan di blok `finally`. |
| SQLite | Driver `androidx.sqlite:sqlite-bundled` melaporkan `sqlite_version() = 3.50.1`, mendukung `STRICT`, WAL, dan FTS5 `trigram`. Kueri selalu terparameterisasi. |
| Telemetri | Tidak memakai Firebase. Tidak memasang analytics. |
| Lisensi | Apache License 2.0. |

## Rakit sendiri, gas lah

Pasang JDK 21 dan Android SDK 37 plus paket `platform-tools` dan `build-tools;37.0.0`. Konfigurasi debug nyawang file `debug.keystore` di root repository. File itu memang gak ikut dibawa, jadi bikin salinan ephemeral khusus lokal kalau perlu. CI juga berbuat gitu supaya rantai pemeriksaan tetap utuh.

```bash
./gradlew :app:assembleDebug
```

APK debug akan lahir di

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Bikin rilis yang sah

Isi ketiga variabel penandatanganan ini, terus simpen keystore-nya di alias `upload`.

```bash
export KEYSTORE_PATH=/absolute/path/to/upload.jks
export STORE_PASSWORD='your-store-password'
export KEY_PASSWORD='your-key-password'
```

Terus bangun APK rilisnya.

```bash
./gradlew :app:assembleRelease
```

Kalau `KEYSTORE_PATH` gak diisi, konfigurasi Gradle nyawang `my-upload-key.jks` di root repository. Build rilis butuh salah satu dari keduanya, gak bisa cuma berharap keberuntungan.

Workflow `.github/workflows/release-apk.yml` itu yang nyalain build APK debug atau rilis, verifikasi tanda tangan, bikin checksum, unggah artifact workflow, dan siapin GitHub Release kalau diminta. Kirim tag `v*` buat mulaiin.

```bash
git tag -a v<version> -m "Release Vaultline v<version>"
git push origin v<version>
```

Skrip pembantu di repository jalanin alur yang sama plus pemeriksaan tambahan.

```bash
./scripts/trigger-release.sh <version> origin
```

Skrip itu nambahin awalan `v` otomatis, nolak worktree kotor dan tag yang udah ada, terus kirim branch serta tag sekarang buat nyalain workflow. Ringkasnya, dia penjaga sebelum api rilis dinyalain.

Untuk keystore rilis yang stabil, isi secret GitHub Actions ini.

- `KEYSTORE_BASE64`
- `STORE_PASSWORD`
- `KEY_PASSWORD`

Keystore-nya wajib punya alias bernama `upload`. Kalau ketiga secret dikosongin, workflow bikin keystore sementara dan jujur nulisnya di catatan rilis.

## Cek dulu, baru percaya

Repository ini bawa unit test JVM dan cakupan Robolectric Android buat modul core serta perilaku aplikasi. Perintah di bawah ini persis yang dijalankan CI di tiap pull request ke `main`.

```bash
./gradlew :core:model:test :core:tl:test :core:tl-codegen:test :core:mtproto:test :core:client:test :core:transfer:test :core:botpool:test :core:sync:test :core:importer:test :core:stream:test :app:testDebugUnitTest --no-daemon --stacktrace
./gradlew :app:lintDebug --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```

Operasi Telegram langsung, kredensial Telegram asli, koneksi PostgreSQL atau Neon beneran, tracker eksternal, alur biometrik di perangkat fisik, dan tingkah khas tiap OEM ada di luar pagar test ini. Semua itu butuh kredensial runtime atau perangkat sendiri. Test di atas saksi dari dalam rumah yang mastiin kode ngomong sama dengan perilakunya. Sisanya urusan kau sama jaringan, akun, dan HP kau sendiri.

## Peta berkas di docs

- [Arsitektur dan spesifikasi](docs/SPEC.md)
- [Progres pengembangan](docs/PROGRESS.md)
- [Keputusan dan status verifikasi](docs/DECISIONS.md)
- [Audit celah dan paritas](docs/GAP-AUDIT.md)
- [Catatan keamanan](docs/security.md)
- [Format sinkronisasi](docs/sync-format.md)
- [Format impor teldrive](docs/teldrive-import.md)

## Peta repo

<details>
<summary>Intip peta modul Gradle</summary>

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

Ada 15 modul Gradle yang hidup bareng dalam satu repo. Modul aplikasi di tengah, 14 modul core jagain fondasi, mesin, dan jalan-jalan di belakang layar. Daftarnya persis seperti yang tertulis di `settings.gradle.kts`.

</details>

<details>
<summary>Intip izin dan konfigurasi aplikasi</summary>

Aplikasi minta izin seminimal mungkin buat tugasnya. Izin jaringan dan akses state ngurus perjalanan data, `WAKE_LOCK` dan layanan *foreground* jaga transfer tetap hidup, `POST_NOTIFICATIONS` buat pembaruan, biometrik buat gerbang yang lebih tegas, dan `READ_MEDIA_AUDIO` serta `READ_EXTERNAL_STORAGE` (maks SDK 32) buat buka berkas di perangkat. `network_security_config` nutup cleartext secara global, celah sempit cuma buat server loopback lokal. Konfigurasi rahasia optional ditarik dari `.env` lewat Secrets Gradle Plugin, dengan `.env.example` sebagai cetakannya. Kredensial Telegram diurus langsung di aplikasi, bukan lewat build-time secret.

</details>

<details>
<summary>Intip kontribusi dan sinkronisasi README</summary>

Kontribusi dibuka lebar, asal gak ngarang fakta. Setiap perubahan yang nyentuh perilaku, arsitektur, modul, protokol, izin, keamanan, privasi, lisensi, atau perintah build dan test wajib kecermin juga di `README.md` dan figur `.github/assets/*.svg` yang relevan. Aturan permanennya ada di `.agents/skills/repo-readme/SKILL.md`, penjaga non-blocking-nya di `.github/workflows/readme-guard.yml`. Perubahan kecil yang gak ngubah fakta publik boleh bikin README tetap tenang.

</details>

<details>
<summary>Intip batasan dan catatan jujur</summary>

Telegram bukan layanan backup bergaransi. Kebijakan retensi, batas ukuran, dan moderasi akun ada di luar kendali Vaultline. HP yang di-root atau kena malware, serta akun yang diblokir Telegram, juga di luar pagar ini. Enkripsi `TDE1` cuma berlaku buat unggahan baru yang dipilih pengguna, sementara arsip teldrive lama tetep masuk tanpa enkripsi. Impor langsung PostgreSQL/Neon jalan sekali pakai dan read-only, tanpa ngubah basis data sumber.

</details>

## Lisensi dan asal usulnya

Vaultline dilisensikan di bawah Apache License 2.0. [LICENSE](LICENSE) dan [NOTICE](NOTICE) nyimpen aturannya dengan rapi.

Soal asal usul, bicara terus terang. Vaultline itu implementasi Android Kotlin yang dikerjakan secara *clean-room*. Skema TL Telegram (`mtproto.tl`, `api.tl`) dan kunci RSA publiknya berasal dari spesifikasi protokol resmi Telegram Desktop. Gak ada kode yang disalin dari teldrive, gotd/td, TDLib, Telethon, atau Pyrogram.

---

Bujang lah, berkas kau boleh tercecer, boleh putus di tengah jalan, boleh nyangkut di sudut HP yang udah lama gak dibuka. Selama Vaultline nyapu balik kepingannya satu-satu, tiap bagian bakal ketemu nama aslinya lagi. Gak ada janji gede di sini, cuma kerja yang diulang terus tiap kali potongan terakhir tiba. Gas lah cek sendiri, sikik aaaa.

| Stage 4 | Parallel chunk-aligned CDN media engine, attachments/albums, zero-reupload, voice/video notes, GIF/stickers, Firebase-free push, cache manager | IMPLEMENTATION_COMPLETE; CI-PENDING |
