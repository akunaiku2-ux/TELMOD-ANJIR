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

Foto nyangkut di satu folder. Skripsi ketemu di folder lain. Hasil render? Ilang, gak tau kapan. Ribet kali ya kalau ko cari satu-satu, buka sana-sini, capek. Nah ini Vaultline. Berkas disobek ke kepingan kecil, ditaruh di akun Telegram sendiri, pas mau dibuka disusun lagi. Nama file tetep, gak diacak.

Ditulis Kotlin sama Jetpack Compose, dikerjain *clean-room* dari spesifikasi Telegram Desktop. Gak ada kode nyontek dari proyek lain, jangan khawatir. Katalog SQLite jalan *offline-first* — sinyal putus pun daftar berkas masih kebaca, jadi gak perlu panik. Ada impor teldrive dan PostgreSQL buat mindahin data lama. Terus ada *streaming* range, makannya bisa buka tengah file tanpa nunggu satu berkas kelar turun. Paten sih.

> [!IMPORTANT]
> Ini serius sikit. Telegram itu punya orang lain, bukan harddisk sendiri. Batas ukuran, retensi, kebijakan akun? Di tangan mereka, bukan di tangan ko. Jangan taruh satu-satunya salinan di situ. Bikin cadangan di tempat lain buat berkas yang kalau ilang bisa bikin gondok seminggu. Vaultline ngurus kirim sama rakit berkas, tapi soal jaminan dari Telegram, tak usah nanya ke aplikasi ini.

## Apa aja sih yang dikerjain

Gak banyak basa-basi, ini daftarnya.

| Fungsi | Gimana jadinya |
| --- | --- |
| Berkas ditaruh di akun Telegram sendiri | Lewat MTProto 2.0, TL Layer 237. Berkas dikirim jadi pesan di akun sendiri, jadi datanya nongkrong di akun itu, bukan di server orang lain. |
| Gerbang tulis yang bisa dikunci | Bawaan *write gate* nahan tulis ke Telegram. Drive sama Chat punya gerbang masing-masing lewat `writeGateStateProvider` di `DriveEngine` — buka yang satu gak ngebuka yang lain lah. Kalau tutup, panggilan tulis berhenti duluan, belum sempat ngubah apa-apa. |
| Tab Chat, baca riwayat *offline* | Tab Chat di urutan kedua dock, jadi pembaca riwayat *offline-first*. `core/chat` nyimpen katalog chat per akun di SQLite sendiri, celah urutan pesan ditutup, terus keluar daftar dialog, topik forum, pencarian lokal, sama viewer baca-saja dari data nyata. Media? Boleh disimpen ke katalog Vaultline jadi indeks referensi tanpa unduh ulang, atau diterusin tanpa kutip ke channel penyimpanan kalau gerbang Drive lagi kebuka. |
| Multi-akun, bot-pool | Semua akun sama bot-pool diatur di satu tempat. Mindahin berkas antaridentitas? Gak perlu pindah aplikasi, ribet kali kalau harus gitu. |
| Berkas gede? Iris dulu | HTTP, HTTPS, BitTorrent tracker, Telegram — semua didukung. Berkas diiris per *part*, bawaan 512 MiB per kepingan. Tiap kepingan dicek hash sama ukurannya sebelum disusun balik, makannya gak ketemu file rusak di ujung. |
| Pindah dari teldrive / PostgreSQL | Impor teldrive v2 baca SQL, CSV, JSONL. PostgreSQL sama Neon juga bisa ditarik *read-only*, sumbernya gak diubah sama sekali. |
| Buka berkas tanpa nunggu | Media, gambar, PDF, teks, arsip, dokumen Office — kebuka langsung dari tempatnya. Galeri di dalam Berkas, trash, cadangan, sinkronisasi, pemindaian channel, penjelajahan dokumen SAF, ada semua. |
| Dua bahasa | Inggris sama Indonesia. Pilih aja. |
| Kredensial disegel | Android Keystore + Google Tink. Firebase? Gak. Analytics? Juga gak. |

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/feature-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/feature-light.svg">
  <img alt="Empat kartu fitur Vaultline, Delta Sync, Loopback Stream, Telegram Import, dan Music YTM, semuanya offline-first" src=".github/assets/feature-dark.svg">
</picture>

Empat kartu di atas tuh empat fungsi utama, gak nyampur satu sama lain. Kirim berkas lewat MTProto 2.0 di TL Layer 237, gerbang tulis gagal-tutup dari awal, chat baca dari katalog lokal, banyak akun dalam satu aplikasi, berkas gede diiris per 512 MiB + dicek hash, data lama dari teldrive v2 sama PostgreSQL ditarik tanpa diubah. Katalog dan antarmukanya *offline-first* — sinyal putus? Daftar berkas masih kelihatan kok, santuy aja.

## Urusan lewat DriveEngine

Cak tengok diagramnya. Antarmuka gak pernah nyambung langsung ke jaringan, katalog juga gak nulis langsung ke awan. Semua lewat `DriveEngine`. Kenapa ribet-ribet begini? Biar urutannya jelas, kalau ada yang salah gak perlu nebak-nebak dari mana mulainya.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/arch-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/arch-light.svg">
  <img alt="Arsitektur Vaultline, pengguna dan Compose UI lewat DriveEngine ke MtprotoClient dan Telegram Cloud, katalog SQLite, transfer dan sync, serta musik YTM" src=".github/assets/arch-dark.svg">
</picture>

Katalog SQLite *offline-first*. Sinyal putus? Daftar berkas tetap kebaca, gak ikut ngambek. Sinkronnya nyusul pas koneksi balik, gak dipaksain. Musik YTM jalan sendiri buat lirik karaoke dari InnerTube, aturan *clean-room*-nya juga sendiri.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/sync-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/sync-light.svg">
  <img alt="Sinkronisasi Vaultline, perangkat, katalog SQLite, dan Telegram Cloud dihubungkan oleh paket delta yang naik turun" src=".github/assets/sync-dark.svg">
</picture>

Sinkron delta jalan dua arah, gantian, gak saling tunggu. Perubahan kecil dari perangkat naik satu-satu, katalog langsung nyatet, terus perubahan dari awan turun lewat paket *sync*. Ngapain nunggu satu sesi penuh kelar buat kirim sikit perubahan? Tak usah.

## Iris, kirim, susun lagi

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/flow-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/flow-light.svg">
  <img alt="Alur transfer berkas dalam potongan sampai utuh kembali, dan gerbang tulis yang menahan pemanggilan tulis saat mode read-only aktif" src=".github/assets/flow-dark.svg">
</picture>

Baris atas — alur kirim. Tugas masuk antrean, berkas diiris jadi kepingan, lewat MTProto, disusun balik, hash sama ukuran dicek dulu baru ditulis ke penyimpanan. Gak ada yang asal comot.

Baris bawah — gerbang tulis. Mode *read-only* nyala? Panggilan tulis berhenti tepat di gerbang. Gak ada yang tembus, aman lah.

## Syarat biar bisa jalan

| Kebutuhan | Versi atau target |
| --- | --- |
| Minimum SDK Android | API 26 |
| Target dan compile SDK | API 37 |
| ABI CPU | `arm64-v8a` |
| JDK | 21 |
| Gradle Wrapper | 9.3.1 |
| Android build tools (dipasang CI) | 37.0.0 |
| Versi aplikasi | 1.0.22, version code 23 |

Paket `arm64-v8a`, disiapin buat halaman memori 16 KB. Kredensial Telegram dijaga aplikasi lewat Android Keystore — gak ditaruh di file biasa yang gampang ketemu.

## Kunci, enkripsi, dan batasnya

Ini bagian yang gak boleh asal-asalan. Android Keystore pegang master key 256-bit buat nyegel kredensial lewat AES-GCM. Rahasia lokal disegel Tink pakai XChaCha20Poly1305. *WriteGate* gagal-tutup — gerbang belum dibuka? Tulisan berhenti, gak usah dibujuk. Detail lengkapnya cek di [docs/security.md](docs/security.md).

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/security-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/security-light.svg">
  <img alt="Keamanan Vaultline, Android Keystore di kiri, segel XChaCha20Poly1305 di tengah, dan WriteGate yang gagal-tutup di kanan" src=".github/assets/security-dark.svg">
</picture>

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

## Bangun sendiri

JDK 21, Android SDK 37, paket `platform-tools` sama `build-tools;37.0.0`. Konfigurasi debug nyawang `debug.keystore` di root repo. File itu gak ikut dibawa, jadi bikin salinan lokal sementara kalau butuh. CI juga gitu kok.

```bash
./gradlew :app:assembleDebug
```

APK debug keluar di

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Bikin APK rilis

Isi tiga variabel ini, keystore-nya taruh di alias `upload`.

```bash
export KEYSTORE_PATH=/absolute/path/to/upload.jks
export STORE_PASSWORD='your-store-password'
export KEY_PASSWORD='your-key-password'
```

Terus jalankan

```bash
./gradlew :app:assembleRelease
```

Kalau `KEYSTORE_PATH` kosong, Gradle nyawang `my-upload-key.jks` di root repo. Salah satu harus ada, gak bisa ditebak-tebak.

Workflow `.github/workflows/release-apk.yml` yang ngurus build debug/rilis, cek tanda tangan, bikin checksum, unggah artifact, dan GitHub Release kalau diminta. Mau jalanin? Kirim tag `v*`.

```bash
git tag -a v<version> -m "Release Vaultline v<version>"
git push origin v<version>
```

Ada juga skrip pembantu buat alur yang sama plus cek tambahan.

```bash
./scripts/trigger-release.sh <version> origin
```

Skrip itu nambahin awalan `v` otomatis, nolak worktree kotor sama tag yang udah ada, terus ngirim branch + tag sekarang buat nyalain workflow. Praktis lah.

Buat keystore rilis yang stabil, isi secret GitHub Actions ini.

- `KEYSTORE_BASE64`
- `STORE_PASSWORD`
- `KEY_PASSWORD`

Alias keystore-nya wajib `upload`. Kalau ketiga secret dikosongin, workflow bikin keystore sementara dan nulis terus terang di catatan rilis.

## Cek dulu, baru pakai

Ada unit test JVM + cakupan Robolectric Android buat modul core dan perilaku aplikasi. Perintah di bawah persis yang dijalanin CI tiap PR ke `main`, jadi jangan diotak-atik.

```bash
./gradlew :core:model:test :core:tl:test :core:tl-codegen:test :core:mtproto:test :core:client:test :core:transfer:test :core:botpool:test :core:sync:test :core:importer:test :core:stream:test :app:testDebugUnitTest --no-daemon --stacktrace
./gradlew :app:lintDebug --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```

Yang gak tercakup? Operasi Telegram langsung, kredensial asli, koneksi PostgreSQL/Neon beneran, tracker eksternal, biometrik di perangkat fisik, sama kebiasaan tiap OEM. Semua itu butuh kredensial atau HP sendiri. Test di atas cuma mastiin kode modul sesuai perilakunya. Sisanya tergantung jaringan, akun, dan perangkat ko.

## Bacaan lain

- [Arsitektur dan spesifikasi](docs/SPEC.md)
- [Progres pengembangan](docs/PROGRESS.md)
- [Keputusan dan status verifikasi](docs/DECISIONS.md)
- [Audit celah dan paritas](docs/GAP-AUDIT.md)
- [Catatan keamanan](docs/security.md)
- [Format sinkronisasi](docs/sync-format.md)
- [Format impor teldrive](docs/teldrive-import.md)

## Isi repo

<details>
<summary>Modul Gradle</summary>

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

15 modul Gradle di sini. Satu aplikasi, 14 modul core. Sama persis dengan `settings.gradle.kts`.

</details>

<details>
<summary>Izin dan konfigurasi</summary>

Izin diminta seperlunya aja. Jaringan + state buat jalannya data, `WAKE_LOCK` sama layanan *foreground* biar transfer gak putus pas layar mati, `POST_NOTIFICATIONS` buat notifikasi, biometrik buat kunci tambahan, `READ_MEDIA_AUDIO` sama `READ_EXTERNAL_STORAGE` (maks SDK 32) buat buka berkas di perangkat. `network_security_config` ngeblok cleartext global, kecuali server loopback lokal. Konfigurasi rahasia opsional ditarik dari `.env` lewat Secrets Gradle Plugin, contohnya `.env.example`. Kredensial Telegram diatur langsung di aplikasi, bukan *build-time* secret.

</details>

<details>
<summary>Kontribusi dan sinkron README</summary>

Silakan kontribusi, asal gak ngarang fakta. Kalau perubahan nyentuh perilaku, arsitektur, modul, protokol, izin, keamanan, privasi, lisensi, atau perintah build/test, ikut perbarui `README.md` dan figur `.github/assets/*.svg` terkait di PR yang sama. Aturannya di `.agents/skills/repo-readme/SKILL.md`, penjaga non-blocking-nya di `.github/workflows/readme-guard.yml`. Perubahan kecil yang gak ngubah fakta publik? Gak usah ganggu README.

</details>

<details>
<summary>Batasan yang perlu tau</summary>

Telegram bukan layanan backup bergaransi. Retensi, batas ukuran, moderasi akun — di luar kendali Vaultline. HP di-root atau kena malware, akun diblokir Telegram, juga di luar cakupan. Enkripsi `TDE1` cuma buat unggahan baru yang dipilih pengguna, arsip teldrive lama tetap masuk tanpa enkripsi. Impor PostgreSQL/Neon sekali pakai, *read-only*, sumbernya gak diubah.

</details>

## Lisensi dan asal usul

Apache License 2.0. Aturannya di [LICENSE](LICENSE) dan [NOTICE](NOTICE).

Dikerjakan *clean-room* dalam Kotlin/Jetpack Compose. Skema TL Telegram (`mtproto.tl`, `api.tl`) dan kunci RSA publiknya diambil dari spesifikasi protokol resmi Telegram Desktop. Kode dari teldrive, gotd/td, TDLib, Telethon, Pyrogram? Gak ada. Nol.

---

Selesai. Mau coba? Gas build. Ketemu masalah? Buka issue atau kirim PR.
