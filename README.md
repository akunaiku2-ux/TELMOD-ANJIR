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

Woi bujang, cak lah ko tengok ini... aih, jangan palak dulu, ku dah baca omongan ko tadi. ko bilang jan jelasin isi, jan bagus-bagus kali, jan kek laporan, kan? nda lah ku bikin tur fitur lagi, tak usah. judul seksi juga kubuang semua, ko tengok aja gambar sama tabel di bawah, paham sendiri tanpa ku omongin panjang-panjang. cemana? ya gitu lah. kalau nanti ada yang kaco, jangan merepet dulu, baca pelan-pelan.

eh, satu dulu sebelum ko gaskeun. ngeri kali kalau ko anggap Telegram itu harddisk ko sendiri. bukan. retensi, batas ukuran, akun kena apa-apa? itu urusan mereka, bukan kita. jangan taruh satu-satunya salinan di situ, makannya bikin cadangan di tempat lain, nanti ilang ko yang gondok sendiri, nda ada yang gantiin.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/feature-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/feature-light.svg">
  <img alt="Empat kartu fitur Vaultline, Delta Sync, Loopback Stream, Telegram Import, dan Music YTM, semuanya offline-first" src=".github/assets/feature-dark.svg">
</picture>

empat kartu di gambar itu emang cuma empat, jangan ditanya satu-satu, ku tak jelasin. yang sering ditanya orang cuma satu, sinyal putus gimana? nda apa-apa, daftar berkas tetap kelihatan, santuy. katalog sama antarmukanya offline-first, bukan basa-basi.

| catatan sikit | isi teknisnya |
| --- | --- |
| awan | MTProto 2.0, TL Layer 237, pesan di akun sendiri |
| gerbang tulis | `writeGateStateProvider` di `DriveEngine`, Drive & Chat terpisah, gagal-tutup |
| chat | tab Chat kedua, `core/chat`, SQLite per akun, celah urutan ditutup, dialog, topik forum, pencarian lokal, viewer baca-saja, indeks referensi media tanpa unduh ulang / forward tanpa kutip ke channel penyimpanan kalau gerbang Drive kebuka |
| akun | multi-akun, bot-pool, satu tempat |
| iris | HTTP, HTTPS, BitTorrent tracker, Telegram, bawaan 512 MiB per kepingan, hash + ukuran dicek sebelum disusun balik |
| pindah lama | teldrive v2 baca SQL, CSV, JSONL; PostgreSQL & Neon *read-only*, sumber gak diubah |
| buka berkas | media, gambar, PDF, teks, arsip, dokumen Office, galeri di Berkas, trash, cadangan, sinkronisasi, pemindaian channel, penjelajahan dokumen SAF |
| bahasa | Inggris, Indonesia |
| rahasia | Android Keystore + Google Tink, gak pakai Firebase, gak ada analytics |

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/arch-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/arch-light.svg">
  <img alt="Arsitektur Vaultline, pengguna dan Compose UI lewat DriveEngine ke MtprotoClient dan Telegram Cloud, katalog SQLite, transfer dan sync, serta musik YTM" src=".github/assets/arch-dark.svg">
</picture>

cak cari-cari jalur belakang kalau ko ngoprek. UI nda pernah ngomong langsung sama jaringan, katalog juga nda nulis langsung ke awan, semua lewat `DriveEngine`. ada yang aneh? mulai dari situ aja, jangan nebak-nebak, nanti makin kaco. SQLite-nya offline-first juga, sinyal putus? daftar berkas tetap kebaca, gak ikut ngambek, sinkron nyusul pas koneksi balik. musik YTM? jalan sendiri buat lirik karaoke dari InnerTube, aturan *clean-room*-nya juga sendiri, jangan disamain sama urusan berkas.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/sync-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/sync-light.svg">
  <img alt="Sinkronisasi Vaultline, perangkat, katalog SQLite, dan Telegram Cloud dihubungkan oleh paket delta yang naik turun" src=".github/assets/sync-dark.svg">
</picture>

delta dua arah, gantian, nda saling tunggu. ko ubah sikit dari HP, naik duluan, katalog nyatet, baru perubahan dari awan turun lewat paket *sync*. ngapain nunggu satu sesi penuh buat kirim perubahan sikit? pala lah, tak usah.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/flow-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/flow-light.svg">
  <img alt="Alur transfer berkas dalam potongan sampai utuh kembali, dan gerbang tulis yang menahan pemanggilan tulis saat mode read-only aktif" src=".github/assets/flow-dark.svg">
</picture>

baris atas ko baca sendiri — antrean, iris, MTProto, susun balik, hash + ukuran dicek dulu baru ditulis, nda ada yang asal comot. baris bawah? mode *read-only* nyala, tulisan berhenti di gerbang, nda ada yang tembus. aman aja.

cak cek spesifikasi HP ko dulu sebelum ngomong "gak jalan"

| Kebutuhan | Versi atau target |
| --- | --- |
| Minimum SDK Android | API 26 |
| Target dan compile SDK | API 37 |
| ABI CPU | `arm64-v8a` |
| JDK | 21 |
| Gradle Wrapper | 9.3.1 |
| Android build tools (dipasang CI) | 37.0.0 |
| Versi aplikasi | 1.0.22, version code 23 |

`arm64-v8a`, halaman memori 16 KB. kredensial Telegram dijaga lewat Android Keystore, nda ditaruh di file biasa. ya udah, seperlunya aja.

jangan main-main sama kunci. Keystore pegang master key 256-bit, nyegel kredensial pakai AES-GCM, rahasia lokal disegel Tink XChaCha20Poly1305. *WriteGate* gagal-tutup, gerbang belum dibuka? tulisan berhenti, dibujuk juga nda jalan. penasaran detailnya? sana baca [docs/security.md](docs/security.md), jangan nanya ke ku.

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

mau build sendiri? jdk 21, sdk 37, `platform-tools`, `build-tools;37.0.0`. `debug.keystore` nda ikut dibawa, bikin salinan lokal sementara, CI juga gitu, jangan nanya kenapa file itu gadak, emang sengaja. jalankan aja

```bash
./gradlew :app:assembleDebug
```

keluarannya di

```text
app/build/outputs/apk/debug/app-debug.apk
```

mau rilis? isi tiga variabel ini, keystore di alias `upload`, jangan asal comot

```bash
export KEYSTORE_PATH=/absolute/path/to/upload.jks
export STORE_PASSWORD='your-store-password'
export KEY_PASSWORD='your-key-password'
```

terus

```bash
./gradlew :app:assembleRelease
```

`KEYSTORE_PATH` kosong? Gradle nyawang `my-upload-key.jks` di root repo, salah satu harus ada, jangan ditebak-tebak. tag `v*` buat jalanin `.github/workflows/release-apk.yml` — build debug/rilis, cek tanda tangan, checksum, unggah artifact, GitHub Release kalau diminta

```bash
git tag -a v<version> -m "Release Vaultline v<version>"
git push origin v<version>
```

ada skrip pembantu juga buat alur yang sama plus cek tambahan

```bash
./scripts/trigger-release.sh <version> origin
```

awalan `v` ditambahin otomatis, worktree kotor sama tag yang dah ada ditolak, terus branch + tag sekarang dikirim. praktis aja. secret GitHub Actions buat keystore stabil

- `KEYSTORE_BASE64`
- `STORE_PASSWORD`
- `KEY_PASSWORD`

aliasnya wajib `upload`. ketiga secret dikosongin? workflow bikin keystore sementara dan nulis terus terang di catatan rilis, jangan kaget ya.

cek dulu baru percaya, ini perintah yang sama persis sama CI tiap PR ke `main`, jangan diotak-atik

```bash
./gradlew :core:model:test :core:tl:test :core:tl-codegen:test :core:mtproto:test :core:client:test :core:transfer:test :core:botpool:test :core:sync:test :core:importer:test :core:stream:test :app:testDebugUnitTest --no-daemon --stacktrace
./gradlew :app:lintDebug --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```

yang nda di-test? operasi Telegram langsung, kredensial asli, PostgreSQL/Neon beneran, tracker eksternal, biometrik di HP fisik, kebiasaan tiap OEM. butuh kredensial atau HP sendiri, nda bisa dipalsuin. sisanya tergantung jaringan, akun, sama perangkat ko.

bacaan kalau ko nak ribet

- [Arsitektur dan spesifikasi](docs/SPEC.md)
- [Progres pengembangan](docs/PROGRESS.md)
- [Keputusan dan status verifikasi](docs/DECISIONS.md)
- [Audit celah dan paritas](docs/GAP-AUDIT.md)
- [Catatan keamanan](docs/security.md)
- [Format sinkronisasi](docs/sync-format.md)
- [Format impor teldrive](docs/teldrive-import.md)

<details>
<summary>modul Gradle</summary>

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

15 modul, satu aplikasi 14 core, sama persis sama `settings.gradle.kts`, tak usah dihafalin.

</details>

<details>
<summary>izin</summary>

izin diminta seperlunya aja. jaringan + state, `WAKE_LOCK` sama layanan *foreground* biar transfer nda putus pas layar mati, `POST_NOTIFICATIONS`, biometrik, `READ_MEDIA_AUDIO` sama `READ_EXTERNAL_STORAGE` (maks SDK 32). `network_security_config` ngeblok cleartext global kecuali server loopback lokal. konfigurasi rahasia opsional ditarik dari `.env` lewat Secrets Gradle Plugin, contohnya `.env.example`. kredensial Telegram diatur langsung di aplikasi, bukan *build-time* secret. baca kalau perlu, jangan langsung panik.

</details>

<details>
<summary>nyumbang & jaga README</summary>

boleh nyumbang, asal jangan ngarang. kalau perubahan ko nyentuh perilaku, arsitektur, modul, protokol, izin, keamanan, privasi, lisensi, atau perintah build/test, ikut perbarui `README.md` sama figur `.github/assets/*.svg` di PR yang sama. aturannya di `.agents/skills/repo-readme/SKILL.md`, penjaga non-blocking-nya di `.github/workflows/readme-guard.yml`. perubahan kecil? nda usah ganggu README, ko paham kan.

</details>

<details>
<summary>batasan, jangan pura-pura gak tau</summary>

awas kau kalo ngerasa aman terus. telegram bukan backup bergaransi, retensi, batas ukuran, moderasi akun? di luar kendali Vaultline. HP di-root / kena malware, akun diblokir Telegram, juga di luar cakupan. `TDE1` cuma buat unggahan baru yang dipilih pengguna, arsip teldrive lama tetap masuk tanpa enkripsi. impor PostgreSQL/Neon sekali pakai, *read-only*, sumbernya gak diubah. jangan nuntut jaminan yang gadak.

</details>

apache license 2.0, aturannya di [LICENSE](LICENSE) dan [NOTICE](NOTICE). dikerjakan *clean-room* Kotlin/Jetpack Compose, skema TL Telegram (`mtproto.tl`, `api.tl`) + kunci RSA publiknya dari spesifikasi protokol resmi Telegram Desktop, kode dari teldrive, gotd/td, TDLib, Telethon, Pyrogram? gadak, nol, tak usah curiga.

ya udah segitu, tak usah kubungkus lagi. ko mau coba? gas build. kalau masih kerasa aneh, buka issue atau kirim PR, nanti ku tengok.
