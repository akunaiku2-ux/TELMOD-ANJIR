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

Buat kamu yang berkasnya sudah berkelana terlalu jauh, foto yang tertinggal sendirian di satu sudut ponsel, tugas akhir yang bersembunyi di sudut lain, dan hasil render yang entah sejak kapan hilang dari ingatan, Vaultline datang seperti perahu kecil yang tetap mendayung pelan menembus hujan. Ia tidak berteriak soal kehebatan, tidak banyak janji. Ia memungut potongan-potongan itu satu per satu dengan tangan yang sabar, membawanya menyeberangi awan Telegram yang begitu jauh, lalu merakitnya kembali sampai utuh dan pulang dengan namanya sendiri, seperti surat lama yang akhirnya menemukan alamat rumahnya.

Aplikasi Android ini ditulis dengan Kotlin dan Jetpack Compose, lahir perlahan dari spesifikasi resmi Telegram Desktop lewat kerja *clean-room* yang dijaga dengan kepala dingin. Tidak ada jalan pintas meniru kode proyek lain di sana. Yang ada hanya katalog SQLite yang tetap setia terjaga saat jaringan sedang tidur jauh, perkakas impor dari teldrive dan PostgreSQL yang membawa berkas lama pulang, serta streaming berkas langsung yang membuatmu tidak harus menunggu seluruh isi rumah berpindah tempat sebelum bisa membuka sepucuk halaman di dalamnya.

> [!IMPORTANT]
> Telegram itu awan milik orang lain yang sangat luas, dan luas bukan berarti abadi. Jangan jadikan dia satu-satunya peti untuk berkas yang paling berharga, sebab awan pun bisa berubah cuaca tanpa berpamitan. Simpan salinan kedua untuk hal-hal yang kalau hilang bisa membuat dada sesak berhari-hari. Vaultline menjaga perjalanan pulangmu dengan setia, kepingan demi kepingan, tapi dia tidak bisa berjanji atas nama Telegram.

## Yang dia kerjakan untukmu diam-diam

Vaultline tidak berusaha menjadi segalanya sekaligus. Ia hanya menjaga satu janji kecil, berulang-ulang, sampai setiap kepingan menemukan jalan pulang. Berikut isi rumahnya, apa adanya.

| Kemampuan | Mekanik nyatanya |
| --- | --- |
| Berkas pulang ke awan Telegram | Berbicara lewat MTProto 2.0 pada TL Layer 237, menyimpan berkas sebagai pesan-pesan di akunmu sendiri. Rumahnya tetap milikmu, bukan titipan server orang lain. |
| Gerbang tulis yang bisa dikunci | Secara bawaan *write gate* menahan operasi tulis ke akun Telegram. Drive dan Chat kini dijaga gerbangnya masing-masing lewat `writeGateStateProvider` di `DriveEngine`, dan membuka kunci yang satu tidak pernah membuka yang lain, sehingga panggilan tulis berhenti sebelum sempat mengubah apa pun. |
| Chat yang pulang diam-diam | Tab Chat di urutan kedua dock kini hidup sebagai pembaca riwayat *offline-first*. Mesin sinkron `core/chat` menjaga katalog chat per akun di SQLite sendiri, menutup celah urutan pesan dengan sabar, dan menyerahkan daftar dialog, topik forum, pencarian lokal, serta viewer baca-saja dari data nyata. Media boleh disimpan ke katalog Vaultline sebagai indeks referensi tanpa mengunduh ulang, atau diteruskan tanpa kutip ke channel penyimpanan bila gerbang Drive sedang terbuka. |
| Satu brankas untuk banyak wajah | Multi-akun dan bot-pool dikelola dari satu tempat, jadi perpindahan berkas antaridentitas tidak perlu berubah jadi drama pindah aplikasi. |
| Potongan kecil untuk perjalanan panjang | HTTP, HTTPS, BitTorrent berbasis tracker, dan Telegram sama-sama bisa menemanimu menyeberang. Berkas besar disobek per *part* dengan sabar, secara bawaan 512 MiB per kepingan, lalu setiap kepingan diperiksa sidik jarinya lewat hash dan ukuran sebelum berani dirakit kembali. |
| Pindahan dari rumah lama | Impor teldrive v2 membaca SQL, CSV, dan JSONL. PostgreSQL dan Neon juga bisa diajak pulang secara read-only, tanpa mengubah basis data sumbernya. |
| Mengintip isi tanpa menunggu | Media, gambar, PDF, teks, arsip, dan dokumen Office bisa dibuka langsung dari tempatnya. Galeri di dalam Berkas, trash, cadangan, sinkronisasi, pemindaian channel, dan penjelajahan dokumen SAF ikut menjaga rumah tetap rapi. |
| Dua bahasa, satu napas | Antarmuka tersedia dalam Bahasa Inggris dan Bahasa Indonesia. |
| Rahasia tidur di brankas kecilnya sendiri | Kredensial Telegram disegel dengan Android Keystore dan Google Tink. Vaultline tidak butuh Firebase dan tidak memasang analytics. |

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/feature-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/feature-light.svg">
  <img alt="Enam kartu fitur Vaultline, berkas pulang ke awan MTProto, gerbang tulis, chat yang menanti, brankas bersama, potongan berkas, dan impor rumah lama" src=".github/assets/feature-dark.svg">
</picture>

Enam kemampuan itu berjejer rapi seperti enam kunci di laci, masing-masing mengunci satu janji dan tidak mencampur aduk janji yang lain. Berkas pulang lewat MTProto 2.0 di TL Layer 237, gerbang tulis berdiri gagal-tutup sejak langkah pertama, chat menunggu dengan jujur sampai giliran tiba, banyak wajah berkumpul dalam satu brankas, berkas besar diiris per 512 MiB dan diperiksa sidik jarinya sebelum dirakit, lalu rumah lama dari teldrive v2 dan PostgreSQL diajak pindah tanpa diubah-ubah.

## Penjaga di balik pintu brankas

Semua urusan berkas bermuara pelan di `DriveEngine`, penjaga gerbang yang mencatat siapa datang, siapa pergi, dan berkas apa yang sedang dititipkan ke rumahnya. Antarmuka tidak langsung mengobrol dengan jaringan yang jauh, dan katalog pun tidak menulis ke awan seenaknya. Urutannya dijaga tetap sama dari waktu ke waktu, supaya kepulangan berkasmu tidak berubah jadi teka-teki tengah malam yang dingin.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/arch-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/arch-light.svg">
  <img alt="Arsitektur Vaultline, pengguna dan antarmuka terhubung ke DriveEngine, lalu ke MtprotoClient dan Telegram Cloud, katalog SQLite, transfer dan sync, serta musik YTM" src=".github/assets/arch-dark.svg">
</picture>

Katalog SQLite bekerja *offline-first* seperti buku catatan tua yang tetap bisa dibuka saat sinyal sedang merajuk dan jaringan pergi jauh. Daftar berkasmu tidak ikut lumpuh hanya karena malam sedang sepi dari sambungan. Sinkronisasi menyusul belakangan dengan sabar, tanpa memaksa siapa pun pulang sebelum waktunya. Di ruang sebelah, musik YTM berdiam tenang dengan lirik karaoke dari InnerTube dan aturan *clean-room* yang dijaganya sendiri seperti janji kecil di dalam rumah.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/sync-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/sync-light.svg">
  <img alt="Sinkronisasi Vaultline, perangkat, katalog SQLite, dan Telegram Cloud dihubungkan oleh paket delta yang naik turun" src=".github/assets/sync-dark.svg">
</picture>

Perjalanan delta itu berjalan dua arah dengan tata bahasa yang sama. Perubahan kecil dari perangkat naik satu per satu, disambut katalog yang mencatatnya tanpa menunggu malam menjadi gelap, lalu paket *sync* turun membawa kembali apa yang berubah di rumah jauh sana. Kedua arah bergerak tanpa saling menyela, seperti dua orang yang saling menulis surat tanpa pernah mengintip isi surat yang sedang dibaca lawan.

## Potongan demi potongan, sampai pulang

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/flow-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/flow-light.svg">
  <img alt="Alur transfer berkas dalam potongan sampai utuh kembali, dan gerbang tulis yang menahan pemanggilan tulis saat mode read-only aktif" src=".github/assets/flow-dark.svg">
</picture>

Baris atas bercerita tentang perjalanan pulang yang panjang dan sunyi. Tugas masuk antrean satu per satu, berkas diiris pelan-pelan menjadi kepingan-kepingan utuh, potongan-potongan itu berangkat menyeberangi MTProto seperti surat yang diteruskan dari tangan ke tangan, lalu mereka dirakit kembali dan diperiksa sidik jarinya lewat hash serta ukuran sebelum pintu rumah dibuka untuknya. Baris bawah memikul tugas lain yang sama pentingnya dalam diam yang sama. Begitu mode read-only aktif, panggilan tulis berhenti tepat di gerbang, dan tidak ada satu pun yang menyelinap masuk diam-diam ke dalam rumah.

## Platform yang dibutuhkan

| Kebutuhan | Versi atau target |
| --- | --- |
| Minimum SDK Android | API 26 |
| Target dan compile SDK | API 37 |
| ABI CPU | `arm64-v8a` |
| JDK | 21 |
| Gradle Wrapper | 9.3.1 |
| Android build tools (dipasang CI) | 37.0.0 |
| Versi aplikasi | 1.0.23, version code 24 |

Paketnya berbasis `arm64-v8a` dan disiapkan untuk ukuran halaman 16 KB. Kredensial Telegram dijaga langsung oleh aplikasi lewat Android Keystore, seperti kunci rumah yang tidak ikut dititipkan ke tetangga.

## Posisi keamanan dan privasi

Vaultline menjaga rahasia dengan cara yang sederhana, tanpa hias. Berikut batas-batasnya, apa adanya dan bisa kamu periksa sendiri di [docs/security.md](docs/security.md).

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/security-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/security-light.svg">
  <img alt="Keamanan Vaultline, Android Keystore di kiri, segel XChaCha20Poly1305 di tengah, dan WriteGate yang gagal-tutup di kanan" src=".github/assets/security-dark.svg">
</picture>

Gambar di atas merangkum bagaimana rahasia tidur dan bagaimana gerbang berjaga. Di sebelah kiri, Android Keystore memegang master key 256-bit yang menyegel credensial lewat AES-GCM. Di tengah, segel Tink mengunci rahasia dengan XChaCha20Poly1305, bernapas tenang tanpa pernah lengah. Di sebelah kanan, WriteGate berdiri gagal-tutup, sehingga panggilan tulis berhenti di gerbang dan tidak ada yang menyelinap masuk diam-diam ke rumahmu.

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

## Rakit sendiri kalau penasaran

Pasang JDK 21 dan Android SDK 37 beserta paket `platform-tools` dan `build-tools;37.0.0`. Konfigurasi debug menatap file `debug.keystore` di root repository. File itu memang tidak ikut dibawa, jadi buat salinan ephemeral khusus lokal bila perlu. CI pun berbuat begitu supaya rantai pemeriksaannya tetap utuh.

```bash
./gradlew :app:assembleDebug
```

APK debug akan lahir di

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Lepas ke dunia dengan segel resmi

Atur ketiga variabel penandatanganan ini, lalu simpan keystore-nya di alias `upload`.

```bash
export KEYSTORE_PATH=/absolute/path/to/upload.jks
export STORE_PASSWORD='your-store-password'
export KEY_PASSWORD='your-key-password'
```

Lalu bangun APK rilisnya.

```bash
./gradlew :app:assembleRelease
```

Kalau `KEYSTORE_PATH` tidak diisi, konfigurasi Gradle akan menengok `my-upload-key.jks` di root repository. Build rilis membutuhkan salah satu dari keduanya, tidak bisa hanya berharap pada keberuntungan.

Workflow `.github/workflows/release-apk.yml` adalah lokomotif kecil yang menyalakan build APK debug atau rilis, memverifikasi tanda tangannya, membuat checksum, mengunggah artifact workflow, dan menyiapkan GitHub Release bila diminta. Kirim tag `v*` untuk memulainya.

```bash
git tag -a v<version> -m "Release Vaultline v<version>"
git push origin v<version>
```

Skrip pembantu di repository menjalankan upacara yang sama dengan pemeriksaan tambahan.

```bash
./scripts/trigger-release.sh <version> origin
```

Skrip itu menambahkan awalan `v` secara otomatis, menolak worktree yang kotor dan tag yang sudah ada, lalu mengirim branch serta tag saat ini untuk menyalakan workflow. Ringkasnya, dia penjaga kecil sebelum api rilis benar-benar dinyalakan.

Untuk keystore rilis yang stabil, isi secret GitHub Actions berikut ini.

- `KEYSTORE_BASE64`
- `STORE_PASSWORD`
- `KEY_PASSWORD`

Keystore-nya harus berisi alias bernama `upload`. Kalau ketiga secret penandatanganan dikosongkan, workflow akan membuat keystore sementara dan menuliskannya dengan jujur di catatan rilis.

## Periksa sebelum percaya

Repository ini membawa unit test JVM dan cakupan Robolectric Android untuk modul core serta perilaku aplikasi. Perintah berikut adalah barisan yang sama persis dengan yang dijalankan CI pada setiap pull request ke `main`.

```bash
./gradlew :core:model:test :core:tl:test :core:tl-codegen:test :core:mtproto:test :core:client:test :core:transfer:test :core:botpool:test :core:sync:test :core:importer:test :core:stream:test :app:testDebugUnitTest --no-daemon --stacktrace
./gradlew :app:lintDebug --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```

Operasi Telegram langsung, kredensial Telegram asli, koneksi PostgreSQL atau Neon yang nyata, tracker eksternal, alur biometrik di perangkat fisik, dan perilaku khas tiap OEM berada di luar pagar test ini. Mereka tetap membutuhkan kredensial runtime atau perangkat keras sendiri. Test di atas adalah saksi dari dalam rumah yang membuktikan kodenya bercerita sama dengan perilakunya. Sisanya adalah urusanmu dengan jaringan, akun, dan perangkatmu sendiri.

## Peta kecil di laci docs

- [Arsitektur dan spesifikasi](docs/SPEC.md)
- [Progres pengembangan](docs/PROGRESS.md)
- [Keputusan dan status verifikasi](docs/DECISIONS.md)
- [Audit celah dan paritas](docs/GAP-AUDIT.md)
- [Catatan keamanan](docs/security.md)
- [Format sinkronisasi](docs/sync-format.md)
- [Format impor teldrive](docs/teldrive-import.md)

## Peta rumahnya

<details>
<summary>Buka peta modul Gradle</summary>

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

Ada 15 modul Gradle yang hidup bersama dalam satu rumah. Modul aplikasi berdiri di pusat, sedangkan 14 modul core menjaga fondasi, mesin, dan jalan-jalan kecil di belakang layar. Daftarnya persis seperti yang tertulis di `settings.gradle.kts`.

</details>

<details>
<summary>Buka izin dan konfigurasi aplikasi</summary>

Aplikasi meminta izin seminimal mungkin untuk tugasnya. Izin jaringan dan akses state mengurus perjalanan data, `WAKE_LOCK` dan layanan *foreground* menjaga transfer tetap hidup, `POST_NOTIFICATIONS` untuk pembaruan, biometrik untuk gerbang yang lebih tegas, dan `READ_MEDIA_AUDIO` serta `READ_EXTERNAL_STORAGE` (maks SDK 32) untuk membuka berkas di perangkat. `network_security_config` menutup cleartext secara global, dengan celah sempit hanya untuk server loopback lokal. Konfigurasi rahasia optional ditarik dari `.env` lewat Secrets Gradle Plugin, dengan `.env.example` sebagai cetakannya. Kredensial Telegram dikelola langsung di aplikasi, bukan lewat build-time secret.

</details>

<details>
<summary>Buka kontribusi dan sinkronisasi README</summary>

Kontribusi diterima dengan kepala dingin. Setiap perubahan yang menyentuh perilaku, arsitektur, modul, protokol, izin, keamanan, privasi, lisensi, atau perintah build dan test wajib mencerminkan hal yang sama di `README.md` dan figur `.github/assets/*.svg` yang relevan. Aturan permanennya tercatat di `.agents/skills/repo-readme/SKILL.md`, dan penjaga non-blocking-nya ada di `.github/workflows/readme-guard.yml`. Pekerjaan kecil yang tidak mengubah fakta publik boleh membiarkan README tetap tenang.

</details>

<details>
<summary>Buka batasan dan catatan jujur</summary>

Telegram bukan layanan backup bergaransi. Kebijakan retensi, batas ukuran, dan tindakan moderasi akun berada di luar kendali Vaultline. Perangkat yang di-root atau terinfeksi malware, serta pemblokiran akun oleh Telegram, juga berada di luar pagar ini. Enkripsi `TDE1` hanya berlaku untuk unggahan baru yang dipilih pengguna, sementara arsip teldrive lama tetap masuk tanpa enkripsi. Impor langsung PostgreSQL/Neon berjalan sekali pakai dan read-only, tanpa mengubah basis data sumber.

</details>

## Lisensi dan asal-usul

Vaultline dilisensikan di bawah Apache License 2.0. [LICENSE](LICENSE) dan [NOTICE](NOTICE) menyimpan aturan mainnya dengan rapi.

Asal-usulnya perlu diceritakan dengan kepala dingin. Vaultline adalah implementasi Android Kotlin yang dikerjakan secara *clean-room*. Skema TL Telegram (`mtproto.tl`, `api.tl`) dan kunci RSA publiknya berasal dari spesifikasi protokol resmi Telegram Desktop. Tidak ada kode yang disalin dari teldrive, gotd/td, TDLib, Telethon, atau Pyrogram.

---

Berkasmu boleh jauh, boleh terpotong di tengah jalan, boleh tertinggal di sudut ponsel yang sudah lama tidak dibuka. Selama Vaultline menggandengnya pulang dengan sabar, setiap kepingan akan menemukan namanya lagi, seperti halaman-halaman yang akhirnya kembali ke buku asalnya setelah perjalanan yang panjang. Tidak ada janji megah di sini, hanya kesetiaan kecil yang diulang diam-diam setiap kali potongan terakhir tiba dan pintu rumah terbuka lagi.

| Stage 4 | Parallel chunk-aligned CDN media engine, attachments/albums, zero-reupload, voice/video notes, GIF/stickers, Firebase-free push, cache manager | IMPLEMENTATION_COMPLETE; CI-PENDING |
