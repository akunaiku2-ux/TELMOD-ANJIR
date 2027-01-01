<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/hero-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/hero-light.svg">
  <img alt="Vaultline — berkas disobek, disimpan, dirakit balik jadi utuh" src=".github/assets/hero-dark.svg">
</picture>

![Versi](https://img.shields.io/github/v/release/akunaiku2-ux/TELMOD-ANJIR?style=flat-square)
![CI](https://img.shields.io/github/actions/workflow/status/akunaiku2-ux/TELMOD-ANJIR/ci.yml?style=flat-square)
![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?style=flat-square)
![Lisensi](https://img.shields.io/github/license/akunaiku2-ux/TELMOD-ANJIR?style=flat-square)

# Vaultline

Foto nyangkut di satu folder, skripsi ketemu di folder lain, hasil render ilang entah ke mana. Ribet kali ya kalau ko cari satu-satu. Vaultline nyederhanain urusan ini. Berkas disobek jadi kepingan kecil, ditaruh di akun Telegram sendiri, terus disusun balik pas mau dibuka. Nama file tetep sama, gak diubah-ubah.

Ditulis pakai Kotlin dan Jetpack Compose, dikerjain *clean-room* dari spesifikasi resmi Telegram Desktop, jadi gak ada kode salinan dari proyek lain. Katalog SQLite jalan *offline-first*, daftar berkas tetep kebaca walau sinyal putus. Ada impor dari teldrive dan PostgreSQL buat mindahin data lama, plus *streaming* range jadi bisa langsung buka tengah file tanpa nunggu satu berkas selesai turun.

> [!IMPORTANT]
> Telegram itu penitipan di orang lain, bukan penyimpanan sendiri. Batas ukuran, retensi, dan kebijakan akun ada di tangan mereka, jadi tak usah taruh satu-satunya salinan di situ. Simpan cadangan di tempat lain buat berkas yang gak boleh ilang. Vaultline ngatur pengiriman dan perakitan berkas, tapi gak bisa jamin apa pun atas nama Telegram.

## Apa yang dikerjain, tanpa basa-basi

Satu aplikasi buat satu urusan, nyimpen dan mindahin berkas lewat Telegram. Ini daftar fungsinya, apa adanya.

| Fungsi | Cara kerjanya |
| --- | --- |
| Berkas ditaruh di akun Telegram sendiri | Ngobrol lewat MTProto 2.0 di TL Layer 237, berkas dikirim sebagai pesan ke akun sendiri. Datanya tetep di akun itu, bukan di server pihak ketiga. |
| Gerbang tulis yang bisa dikunci | Bawaan *write gate* nahan operasi tulis ke akun Telegram. Drive dan Chat punya gerbang masing-masing lewat `writeGateStateProvider` di `DriveEngine`, jadi buka yang satu gak ngebuka yang lain. Kalau gerbangnya tutup, panggilan tulis berhenti duluan sebelum ngubah apa pun. |
| Tab Chat baca riwayat *offline* | Tab Chat di urutan kedua dock jadi pembaca riwayat *offline-first*. Mesin sinkron `core/chat` nyimpen katalog chat per akun di SQLite sendiri, nutup celah urutan pesan, dan nyediain daftar dialog, topik forum, pencarian lokal, serta viewer baca-saja dari data nyata. Media bisa disimpan ke katalog Vaultline sebagai indeks referensi tanpa unduh ulang, atau diteruskan tanpa kutip ke channel penyimpanan kalau gerbang Drive lagi kebuka. |
| Multi-akun dan bot-pool | Semua akun dan bot-pool diatur dari satu tempat, jadi mindahin berkas antaridentitas gak perlu pindah aplikasi. |
| Berkas besar dipecah dulu | HTTP, HTTPS, BitTorrent berbasis tracker, dan Telegram didukung. Berkas gede diiris per *part*, bawaan 512 MiB per kepingan, makannya gak ketemu file rusak di ujung. Tiap kepingan dicek hash dan ukurannya sebelum dirakit balik. |
| Impor dari teldrive dan PostgreSQL | Impor teldrive v2 baca SQL, CSV, dan JSONL. PostgreSQL dan Neon juga bisa ditarik secara read-only, tanpa ngubah basis data sumber. |
| Buka berkas langsung | Media, gambar, PDF, teks, arsip, dan dokumen Office kebuka langsung dari tempatnya. Ada galeri di dalam Berkas, trash, cadangan, sinkronisasi, pemindaian channel, dan penjelajahan dokumen SAF. |
| Dua bahasa | Antarmuka tersedia dalam Bahasa Inggris dan Bahasa Indonesia. |
| Kredensial disegel | Kredensial Telegram disegel pakai Android Keystore dan Google Tink. Gak pakai Firebase, gak ada analytics. |

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/feature-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/feature-light.svg">
  <img alt="Empat kartu fitur Vaultline, Delta Sync, Loopback Stream, Telegram Import, dan Music YTM, semuanya offline-first" src=".github/assets/feature-dark.svg">
</picture>

Empat fungsi utama itu berdiri sendiri-sendiri, gak saling campur. Berkas lewat MTProto 2.0 di TL Layer 237, gerbang tulis gagal-tutup dari awal, chat baca riwayat dari katalog lokal, banyak akun di satu aplikasi, berkas gede diiris per 512 MiB dan dicek hash-nya, lalu data lama dari teldrive v2 dan PostgreSQL bisa ditarik tanpa diubah. Katalog dan antarmukanya *offline-first*, jadi daftar berkas tetep kelihatan pas sinyal putus.

## DriveEngine, pusat urusannya

Semua operasi berkas lewat `DriveEngine`. Antarmuka gak langsung nyambung ke jaringan, katalog juga gak nulis langsung ke awan. Urutannya ditetapin supaya gampang dilacak kalau ada yang salah.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/arch-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/arch-light.svg">
  <img alt="Arsitektur Vaultline, pengguna dan Compose UI lewat DriveEngine ke MtprotoClient dan Telegram Cloud, katalog SQLite, transfer dan sync, serta musik YTM" src=".github/assets/arch-dark.svg">
</picture>

Katalog SQLite jalan *offline-first*, jadi daftar berkas tetep kebaca pas sinyal putus. Sinkronnya nyusul pas koneksi balik, gak dipaksain. Musik YTM jalan terpisah buat lirik karaoke dari InnerTube dengan aturan *clean-room* sendiri.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/sync-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/sync-light.svg">
  <img alt="Sinkronisasi Vaultline, perangkat, katalog SQLite, dan Telegram Cloud dihubungkan oleh paket delta yang naik turun" src=".github/assets/sync-dark.svg">
</picture>

Sinkron delta jalan dua arah. Perubahan dari perangkat naik satu-satu, katalog nyatet, lalu perubahan dari awan turun lewat paket *sync*. Dua arah ini gak saling nunggu, jadi perubahan kecil gak perlu nunggu satu sesi penuh kelar.

## Diiris, dikirim, disusun balik

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/flow-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/flow-light.svg">
  <img alt="Alur transfer berkas dalam potongan sampai utuh kembali, dan gerbang tulis yang menahan pemanggilan tulis saat mode read-only aktif" src=".github/assets/flow-dark.svg">
</picture>

Baris atas urutan transfer. Tugas masuk antrean, berkas diiris jadi kepingan, dikirim lewat MTProto, lalu disusun balik dan dicek hash serta ukuran sebelum ditulis ke penyimpanan. Baris bawah soal gerbang tulis. Pas mode *read-only* aktif, panggilan tulis berhenti di gerbang dan gak ada yang tembus.

## Syarat biar jalan

| Kebutuhan | Versi atau target |
| --- | --- |
| Minimum SDK Android | API 26 |
| Target dan compile SDK | API 37 |
| ABI CPU | `arm64-v8a` |
| JDK | 21 |
| Gradle Wrapper | 9.3.1 |
| Android build tools (dipasang CI) | 37.0.0 |
| Versi aplikasi | 1.0.22, version code 23 |

Paketnya `arm64-v8a` dan disiapkan buat halaman memori 16 KB. Kredensial Telegram dijaga aplikasi lewat Android Keystore, gak ditaruh di file biasa.

## Kunci, enkripsi, dan batasnya

Urusan kredensial dan enkripsi ditulis terus terang, tanpa dibungkus kata-kata manis. Detail lengkapnya ada di [docs/security.md](docs/security.md).

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/security-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/security-light.svg">
  <img alt="Keamanan Vaultline, Android Keystore di kiri, segel XChaCha20Poly1305 di tengah, dan WriteGate yang gagal-tutup di kanan" src=".github/assets/security-dark.svg">
</picture>

Android Keystore nyimpen master key 256-bit buat nyegel kredensial lewat AES-GCM. Segel Tink pakai XChaCha20Poly1305 buat rahasia lokal. *WriteGate* berdiri gagal-tutup, jadi panggilan tulis berhenti pas gerbangnya belum dibuka.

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

## Rakit sendiri

Pasang JDK 21 dan Android SDK 37 plus paket `platform-tools` dan `build-tools;37.0.0`. Konfigurasi debug nyawang `debug.keystore` di root repository. File itu gak ikut dibawa, jadi bikin salinan lokal sementara kalau perlu. CI ngelakuin hal yang sama biar pemeriksaannya jalan.

```bash
./gradlew :app:assembleDebug
```

APK debug akan keluar di

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Build rilis dan paketnya

Isi tiga variabel penandatanganan ini, simpen keystore-nya di alias `upload`.

```bash
export KEYSTORE_PATH=/absolute/path/to/upload.jks
export STORE_PASSWORD='your-store-password'
export KEY_PASSWORD='your-key-password'
```

Terus jalankan build rilis.

```bash
./gradlew :app:assembleRelease
```

Kalau `KEYSTORE_PATH` kosong, Gradle nyawang `my-upload-key.jks` di root repository. Build rilis butuh salah satunya, gak bisa ditebak-tebak.

Workflow `.github/workflows/release-apk.yml` ngurus build APK debug atau rilis, verifikasi tanda tangan, checksum, unggah artifact, dan GitHub Release kalau diminta. Kirim tag `v*` buat jalanin.

```bash
git tag -a v<version> -m "Release Vaultline v<version>"
git push origin v<version>
```

Skrip pembantu di repo jalanin alur yang sama plus cek tambahan.

```bash
./scripts/trigger-release.sh <version> origin
```

Skrip itu nambahin awalan `v` otomatis, nolak worktree kotor dan tag yang udah ada, lalu ngirim branch dan tag sekarang buat nyalain workflow.

Buat keystore rilis yang stabil, isi secret GitHub Actions ini.

- `KEYSTORE_BASE64`
- `STORE_PASSWORD`
- `KEY_PASSWORD`

Keystore-nya harus punya alias `upload`. Kalau ketiga secret dikosongin, workflow bikin keystore sementara dan nulisnya terus terang di catatan rilis.

## Cek dulu sebelum dipakai

Repo ini punya unit test JVM dan cakupan Robolectric Android buat modul core serta perilaku aplikasi. Perintah di bawah persis yang dijalanin CI di tiap pull request ke `main`.

```bash
./gradlew :core:model:test :core:tl:test :core:tl-codegen:test :core:mtproto:test :core:client:test :core:transfer:test :core:botpool:test :core:sync:test :core:importer:test :core:stream:test :app:testDebugUnitTest --no-daemon --stacktrace
./gradlew :app:lintDebug --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```

Operasi Telegram langsung, kredensial asli, koneksi PostgreSQL atau Neon beneran, tracker eksternal, biometrik di perangkat fisik, dan kebiasaan tiap OEM gak masuk dalam test ini. Semua itu butuh kredensial atau perangkat sendiri. Test di atas mastiin kode modul sesuai perilaku yang ditulis. Sisanya tergantung jaringan, akun, dan perangkat ko sendiri.

## Dokumen pendukung

- [Arsitektur dan spesifikasi](docs/SPEC.md)
- [Progres pengembangan](docs/PROGRESS.md)
- [Keputusan dan status verifikasi](docs/DECISIONS.md)
- [Audit celah dan paritas](docs/GAP-AUDIT.md)
- [Catatan keamanan](docs/security.md)
- [Format sinkronisasi](docs/sync-format.md)
- [Format impor teldrive](docs/teldrive-import.md)

## Isi repo

<details>
<summary>Lihat peta modul Gradle</summary>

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

Ada 15 modul Gradle di sini. Satu modul aplikasi dan 14 modul core. Daftarnya persis sesuai `settings.gradle.kts`.

</details>

<details>
<summary>Lihat izin dan konfigurasi aplikasi</summary>

Aplikasi minta izin seperlunya. Izin jaringan dan state buat jalannya data, `WAKE_LOCK` dan layanan *foreground* biar transfer gak putus pas layar mati, `POST_NOTIFICATIONS` buat notifikasi, biometrik buat kunci tambahan, dan `READ_MEDIA_AUDIO` serta `READ_EXTERNAL_STORAGE` (maks SDK 32) buat buka berkas di perangkat. `network_security_config` ngeblok cleartext secara global, kecuali server loopback lokal. Konfigurasi rahasia opsional ditarik dari `.env` lewat Secrets Gradle Plugin, contohnya ada di `.env.example`. Kredensial Telegram diatur langsung di aplikasi, bukan lewat build-time secret.

</details>

<details>
<summary>Lihat kontribusi dan sinkronisasi README</summary>

Kontribusi dibuka. Kalau perubahan nyentuh perilaku, arsitektur, modul, protokol, izin, keamanan, privasi, lisensi, atau perintah build dan test, ikut perbarui `README.md` dan figur `.github/assets/*.svg` yang terkait di PR yang sama. Aturan lengkapnya ada di `.agents/skills/repo-readme/SKILL.md`, penjaga non-blocking-nya di `.github/workflows/readme-guard.yml`. Perubahan kecil yang gak ngubah fakta publik gak perlu menyentuh README.

</details>

<details>
<summary>Lihat batasan dan catatan jujur</summary>

Telegram bukan layanan backup bergaransi. Retensi, batas ukuran, dan moderasi akun di luar kendali Vaultline. HP yang di-root atau kena malware, juga pemblokiran akun oleh Telegram, sama-sama di luar cakupan ini. Enkripsi `TDE1` cuma buat unggahan baru yang dipilih pengguna, arsip teldrive lama tetap masuk tanpa enkripsi. Impor PostgreSQL/Neon jalan sekali pakai dan read-only, tanpa ngubah basis data sumber.

</details>

## Lisensi dan asal usul

Vaultline memakai Apache License 2.0. Aturannya ada di [LICENSE](LICENSE) dan [NOTICE](NOTICE).

Implementasi Android Kotlin ini dikerjakan secara *clean-room*. Skema TL Telegram (`mtproto.tl`, `api.tl`) dan kunci RSA publiknya berasal dari spesifikasi protokol resmi Telegram Desktop. Gak ada kode yang disalin dari teldrive, gotd/td, TDLib, Telethon, atau Pyrogram.

---

Segitu dulu. Semua bisa dicek langsung di kode dan perintah di atas. Mau nyoba, gas build. Ketemu masalah, buka issue atau kirim PR.
