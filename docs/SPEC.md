# MASTER PROMPT — APLIKASI CLOUD DRIVE TELEGRAM SERVERLESS
## Android `arm64-v8a` · 100% Kotlin Native · MTProto 2.0 Dari Nol · Arsip ±200 TB `teldrive v2.0.21`
### Mode Eksekusi: ONE-SHOT, seluruh kode ditulis langsung di sandbox/workspace

> **Hasil akhir yang diminta:** satu APK Android `arm64-v8a` yang lengkap dan dapat dipasang, beserta seluruh kode sumber proyek. Bukan prototipe, bukan kerangka, bukan rencana.
> **Lisensi target:** Apache-2.0, clean-room.

---

## DAFTAR ISI

- **BAB 0** Cara Kerja One-Shot
- **BAB 1** Konteks Produk, Data Nyata, dan Kejujuran Teknis
- **BAB 2** Prioritas Konflik dan Sumber Kebenaran
- **BAB 3** Hard Constraints
- **BAB 4** Aturan Penulisan Kode dan Larangan Jejak/Tag AI
- **BAB 5** Persiapan Lingkungan, Referensi, dan Input
- **BAB 6** Arsitektur Proyek
- **BAB 7** TL Parser dan Code Generator
- **BAB 8** Protokol MTProto 2.0 (Sans-IO)
- **BAB 9** Klien Jaringan MTProto
- **BAB 10** Database SQLite
- **BAB 11** Importer `teldrive v2.0.21`
- **BAB 12** Multi-Bot Pool
- **BAB 13** Mesin Transfer
- **BAB 14** Sinkronisasi Antar Perangkat
- **BAB 15** Streaming, Range Server, dan Pemutar
- **BAB 16** Drive Sistem Android (`DocumentsProvider`)
- **BAB 17** Facade Engine dan Kontrak Internal
- **BAB 18** Konkurensi, Lifecycle, dan Kerja Latar Android
- **BAB 19** Matriks Error RPC
- **BAB 20** Design System, Interaksi, Aksesibilitas, Bahasa
- **BAB 21** Spesifikasi Layar dan Kriteria Penerimaan
- **BAB 22** Izin, Manifest, Keamanan, Privasi
- **BAB 23** Kinerja dan Skalabilitas
- **BAB 24** Taksonomi Error dan Recovery
- **BAB 25** Alur End-to-End
- **BAB 26** Pengujian Tanpa Perangkat Fisik
- **BAB 27** Build, Signing, dan Verifikasi APK
- **BAB 28** Lisensi, Clean-Room, dan Dokumentasi
- **BAB 29** Urutan Pengerjaan, Definition of Done, dan Laporan Akhir

---

## BAB 0. CARA KERJA ONE-SHOT

### 0.1 Mandat
1. Kerjakan seluruh spesifikasi ini dari awal sampai APK jadi dalam **satu eksekusi berkelanjutan**.
2. Seluruh kode ditulis, dikompilasi, diuji, dan dipaketkan **di sandbox/workspace Anda sendiri**. Tidak ada eksekusi jarak jauh dalam bentuk apa pun.
3. Jangan berhenti di akhir tahap untuk meminta persetujuan. Urutan di BAB 29 adalah urutan kerja internal, bukan titik henti.
4. Ambil keputusan teknis sendiri, pilih opsi paling aman, lalu catat di `docs/DECISIONS.md` (konteks → alternatif → keputusan → bukti).
5. Boleh berhenti dan bertanya **hanya** bila: (a) input wajib di BAB 5.4 tidak dapat diperoleh dengan cara apa pun; (b) tindakan akan menyentuh atau merusak data nyata pengguna; (c) dua aturan mutlak benar-benar bertentangan. Selama menunggu, kerjakan semua hal lain yang tidak terblokir.
6. Dilarang menyerahkan hasil berisi stub, `TODO`, `FIXME`, layar kosong, tombol tanpa fungsi, atau data tiruan pada jalur rilis.

### 0.2 Yang Tidak Dilakukan
- Tidak memakai repositori jarak jauh, pipeline CI/CD, pull request, commit, branch, tag, issue, atau label.
- Tidak menulis file workflow apa pun.
- Tidak meminta, menunggu, atau mensyaratkan pengujian di perangkat fisik maupun emulator.
- Mengunduh dependensi, SDK, skema resmi, dan membaca kode referensi dari internet **diperbolehkan**, karena itu hanya pengambilan bahan.

### 0.3 Catatan Kerja Berkelanjutan
Konteks dapat hilang di tengah pekerjaan panjang. Simpan prompt ini sebagai `docs/SPEC.md` (salin file aslinya dengan `cp` bila tersedia; jangan diketik ulang) dan pertahankan `docs/PROGRESS.md` (maksimum ±150 baris): tahap aktif, modul selesai/sebagian/belum, perintah verifikasi terakhir dan hasilnya, blocker, tiga langkah berikutnya. Setiap kali melanjutkan, baca kedua file ini lebih dulu, lalu periksa isi workspace yang sebenarnya. Jangan menulis ulang modul yang sudah selesai.

### 0.4 Ritme Kerja
- Kerjakan per modul utuh beserta testnya, lalu jalankan verifikasi sekali. Jangan mengompilasi setelah setiap suntingan kecil.
- Laporan antara dibuat singkat. Tidak perlu menjelaskan setiap file yang ditulis.
- Bila build gagal, baca error pertama, cari akar masalah, perbaiki, lalu lanjutkan. Dilarang "memperbaiki" dengan menghapus fitur, menonaktifkan test, atau menekan peringatan tanpa alasan tertulis.

---

## BAB 1. KONTEKS PRODUK, DATA NYATA, DAN KEJUJURAN TEKNIS

### 1.1 Fakta Data Pengguna
- Arsip **±200 TB** berada di channel Telegram, diunggah dengan `tgdrive/teldrive v2.0.21`.
- **0% terenkripsi**: seluruh part adalah byte biner murni. Tidak perlu dekripsi `scrypt`/`XSalsa20-Poly1305` milik `teldrive` atau format `TDE1`/`TDKB`. Kolom `is_encrypted` tetap ada sebagai penjaga bila muncul data tak terduga.
- Basis data PostgreSQL (Neon) hanya **puluhan MB**. Katalog hasil impor disimpan di SQLite dalam HP.

### 1.2 Tujuan
- **Tanpa server**: tanpa Neon, tanpa PostgreSQL, tanpa layanan pihak ketiga selain Telegram.
- HP Android **100% mandiri**; perangkat lain boleh mati total.
- Beberapa perangkat Android tetap sinkron melalui channel indeks privat.
- Arsip dapat dibuka oleh aplikasi lain di Android sebagai "drive" sistem (BAB 16).
- UI mengikuti struktur dan pengalaman `Mahmud0808/TeleDrive`, ditambah layar kontrol bergaya konsisten untuk Bot Pool, Channel, Share Links, Importer, dan Delta Sync.
- Lapisan Telegram adalah **MTProto 2.0 yang ditulis sendiri dalam Kotlin**.

### 1.3 Keselamatan Mutlak Arsip 200 TB
Karena protokol ditulis dari nol, berlaku prinsip **Read-Only First**:
- `read_only_mode` aktif secara default pada setiap basis data baru maupun hasil impor.
- Saat aktif, semua operasi tulis ke Telegram ditolak di lapisan terendah (17.4).
- Operasi tulis baru dapat diaktifkan setelah **verifikasi sampel** lulus (17.5) dan pengguna mengetik frasa konfirmasi.

### 1.4 Perhitungan Skala (Dasar Desain)

| Besaran | Part 512 MiB | Part 2.000 MiB |
| :--- | :--- | :--- |
| Jumlah part untuk 200 TB | ±372.500 | ±95.400 |
| Panggilan `channels.getMessages` untuk backfill (100 ID) | ±3.730 | ±960 |

- Bila seluruh 200 TB memiliki hash BLAKE3 per 16 MiB: ±11,9 juta blok × 32 byte ≈ **380 MB**. Ukur isi dump nyata, jangan berasumsi. `block_hashes` tidak boleh ikut dimuat saat listing dan tidak ikut snapshot rutin.
- Mengunduh ulang 200 TB pada 100 MB/s memerlukan ±23 hari, sehingga verifikasi penuh tidak realistis; dipakai sampel berstrata dan verifikasi metadata.
- Listing, pencarian, dan sinkronisasi harus tetap responsif pada **500.000 baris `file_parts`** di HP kelas menengah.

### 1.5 Model Kepercayaan

| Aset | Dampak bila hilang/bocor | Perlindungan |
| :--- | :--- | :--- |
| Pesan di channel penyimpanan | Data hilang permanen | Read-only default, konfirmasi hapus, antrean hapus tertunda |
| Sesi user (`auth_key`) | Akun diambil alih | Disegel XChaCha20-Poly1305, master key dilindungi Android Keystore |
| Token bot | Hak admin disalahgunakan | Disegel, hak admin minimal, auto-demote |
| Katalog SQLite | Peta file → part hilang | Snapshot, delta log, backup lokal sebelum migrasi |
| Nama file di snapshot/delta | Kebocoran metadata | Channel indeks privat, enkripsi payload opsional |

Di luar cakupan: perangkat yang di-root atau terinfeksi malware, dan penindakan akun oleh Telegram. Wajib ditulis jujur di `docs/security.md` dan layar About: **Telegram bukan layanan backup bergaransi**; simpan salinan kedua untuk data yang tidak tergantikan.

### 1.6 Bukan Tujuan Versi 1.0
- Server publik, multi-tenant, atau share link yang dapat diakses orang lain lewat internet.
- Fitur chat, secret chat, dan panggilan.
- Dekripsi file terenkripsi (hanya deteksi dan penolakan).
- Sinkronisasi dua arah folder lokal (backup hanya satu arah).
- CDN DC: kirim `cdn_supported = false`; bila `upload.fileCdnRedirect` tetap diterima, kembalikan error bertipe.
- Transport WebSocket dan FakeTLS. Secret MTProxy berawalan `ee` ditolak dengan pesan jelas.
- Target selain Android `arm64-v8a`.

### 1.7 Kejujuran Teknis
- "Teruji" hanya boleh ditulis bila ada keluaran perintah nyata yang membuktikannya.
- Test terhadap mock server membuktikan konsistensi internal, **bukan** kompatibilitas dengan Telegram. Bedakan keduanya di setiap laporan.
- API, versi, atau perilaku yang tidak dapat diverifikasi ditandai `UNVERIFIED:` di `docs/DECISIONS.md` beserta cara pengguna mengujinya.
- Jangan membuat test vector sendiri lalu menyebutnya resmi. Setiap vektor mencantumkan asal-usulnya.
- Jangan mengarang ukuran APK, hasil test, hash, atau tautan. Yang belum ada ditulis `NOT AVAILABLE` atau `NOT VERIFIED`.

---

## BAB 2. PRIORITAS KONFLIK DAN SUMBER KEBENARAN

Bila dua hal bertentangan, jangan memilih diam-diam. Urutannya:

1. Keselamatan data pengguna dan arsip 200 TB.
2. Instruksi eksplisit terbaru dari pengguna.
3. Dokumentasi resmi `core.telegram.org` (perilaku protokol).
4. Skema nyata `teldrive 2.0.21` dan isi dump pengguna (importer).
5. Hard Constraints BAB 3.
6. Bagian lain spesifikasi ini.
7. Paritas pengalaman dengan referensi UI.
8. Preferensi estetika dan optimasi tambahan.
9. Pengetahuan bawaan model (terendah, selalu diverifikasi).

Bila sumber 3 atau 4 bertentangan dengan spesifikasi ini, ikuti sumber resmi dan catat selisihnya. Informasi yang tidak tersedia ditandai `UNKNOWN`; jangan mengarang field, endpoint, constructor, atau perilaku yang hanya "terasa masuk akal".

---

## BAB 3. HARD CONSTRAINTS

| ID | Aturan Mutlak |
| :--- | :--- |
| **HC-01** | **Kotlin saja.** Seluruh kode aplikasi, protokol, generator, dan skrip build ditulis dalam Kotlin (`.kt`, `.kts`). XML hanya untuk resource/manifest Android; SQL hanya untuk skema; `.tl` hanya skema resmi. Tidak ada Rust, Go, C/C++, JNI buatan sendiri, atau Java tulisan tangan. |
| **HC-02** | **Native.** UI memakai Jetpack Compose. Dilarang `WebView`, Custom Tabs sebagai UI aplikasi, HTML/JS/CSS, Flutter, React Native, Capacitor, atau framework hibrida lain. |
| **HC-03** | **Satu target:** APK Android `arm64-v8a`. Tidak ada modul, kode, dependensi, atau dokumentasi untuk platform desktop. |
| **HC-04** | **MTProto 2.0 ditulis sendiri.** Dilarang TDLib, tdlib-android, Telethon/grammers/ferogram/gotd port, kotlogram, atau pustaka klien Telegram pihak ketiga apa pun. |
| **HC-05** | **Primitif kripto teraudit saja** (JCA/`javax.crypto`, Bouncy Castle, Google Tink). Dilarang menulis sendiri AES, SHA, HMAC, PBKDF2, BLAKE3, XChaCha20-Poly1305, atau CSPRNG. Yang boleh ditulis sendiri hanya konstruksi protokol di atasnya: mode IGE, KDF MTProto, `RSA_PAD`, rumus SRP, faktorisasi. |
| **HC-06** | **Tanpa server eksternal.** Tanpa PostgreSQL, Neon, Firebase, backend sendiri. |
| **HC-07** | **Read-only gate** berlapis untuk arsip produksi (1.3, 17.4). |
| **HC-08** | **Importer read-only dan tanpa jaringan.** Hanya membaca file lokal; tidak pernah terhubung ke database sumber; berhenti memberi status sukses bila ada `encryption = true`. |
| **HC-09** | **Ukuran part aktual.** Offset lintas part dihitung dari prefix sum `plain_size` nyata, bukan asumsi ukuran seragam. |
| **HC-10** | **Auto-demote** bot yang dihapus dan batas 50 admin; tidak boleh ada "ghost admin". |
| **HC-11** | **Loopback saja** (`127.0.0.1`) untuk server HTTP internal, dengan token acak dan TTL. |
| **HC-12** | **Delta log ter-batch**; dilarang mengunggah ulang seluruh database setiap ada perubahan. |
| **HC-13** | **Identity-scoped handles.** `access_hash` dan `file_reference` berlaku per akun/bot; dilarang dipakai silang. |
| **HC-14** | **Tidak ada tindakan destruktif tanpa niat eksplisit.** Penghapusan pesan hanya lewat `purge`, melalui antrean bermasa tunggu. Importer, merge sync, dan pembersih cache tidak boleh menghapus pesan. |
| **HC-15** | **Semua dibatasi:** channel, antrean, buffer, rekursi, dan panjang data dari jaringan punya batas atas eksplisit. Dilarang `Channel.UNLIMITED`. |
| **HC-16** | **Aman dibatalkan dan aman crash.** Android dapat membunuh proses kapan saja; setiap transfer dan sync dapat dilanjutkan dari SQLite tanpa duplikasi atau korupsi. |
| **HC-17** | **Tidak ada kerja blocking di Main thread** atau di dispatcher yang salah. |
| **HC-18** | **SQL 100% berparameter.** Migrasi forward-only dengan checksum dan backup otomatis. |
| **HC-19** | **Tanpa rahasia ter-hardcode** (`api_id`, `api_hash`, token, dump, sesi). Semua diberikan pengguna saat runtime. |
| **HC-20** | **Tanpa telemetry, analytics, iklan, atau crash reporter jarak jauh.** Koneksi keluar hanya ke Telegram, proxy pilihan pengguna, dan SNTP yang dapat dimatikan. |
| **HC-21** | **Cleartext global dilarang**; pengecualian hanya `127.0.0.1` dan `localhost`. |
| **HC-22** | **Material 3 Expressive**; dilarang mengimpor `androidx.compose.material.*` selain `material3` dan `icons`. |
| **HC-23** | **Paritas bahasa Indonesia dan Inggris 100%**; tidak ada teks UI ter-hardcode. |
| **HC-24** | **Siap 16 KB page size** untuk semua pustaka `.so` bawaan dependensi, `useLegacyPackaging = false`. |
| **HC-25** | **Tanpa stub dan tanpa mock di rilis.** |
| **HC-26** | **Test DC lebih dulu** untuk uji jaringan nyata. Dilarang menulis apa pun ke channel produksi pengguna. |

---

## BAB 4. ATURAN PENULISAN KODE DAN LARANGAN JEJAK/TAG AI

Kode yang dihasilkan harus terlihat seperti karya insinyur yang merawat proyeknya, bukan keluaran chatbot.

### 4.1 Dilarang Muncul di File Mana Pun (Kode, Resource, Script, Dokumen)
- Header atau footer atribusi AI: `Generated by AI`, `Created with Claude/ChatGPT/Gemini/Copilot`, `AI-assisted`, `Co-Authored-By`, `@author AI`, tanggal pembuatan otomatis.
- Sisa format percakapan: pagar markdown (```` ``` ````) di dalam file sumber, tag `<thinking>`, `<answer>`, `<artifact>`, `<file>`, `<code>`, penanda sitasi, atau catatan "berikut kodenya".
- Komentar riwayat suntingan: `// NEW`, `// UPDATED`, `// FIXED`, `// CHANGED`, `// Added this`, `// revised version`, `// v2`.
- Komentar pemotongan: `// ... rest of code`, `// existing code here`, `// same as before`, `// implementasi lainnya di sini`. Setiap file ditulis utuh.
- Komentar narasi: `// Step 1:`, `// Now we...`, `// Here we...`, `// Let's...`, `// Note: in production you should...`, `// For simplicity`, `// This is a placeholder`, `// Example usage`.
- Emoji di komentar, log, nama identifier, atau string teknis.
- Banner dekoratif (`// ========== SECTION ==========`) dan KDoc yang hanya mengulang nama fungsi atau parameter.
- Kode yang dikomentari (dead code), `println` debug, dan `printStackTrace()`.

### 4.2 Komentar yang Diperbolehkan
Hanya komentar yang menjelaskan **mengapa**: aturan protokol beserta rujukan dokumen resmi, jebakan JVM/Android, invarian keselamatan data, dan alasan keputusan yang tidak jelas dari kodenya. Komentar dan identifier berbahasa Inggris; dokumen untuk pengguna berbahasa Indonesia.

### 4.3 Kode Ramping
- Satu konsep satu tempat: aturan alignment, redaksi, backoff, dan parsing error RPC masing-masing punya satu implementasi.
- `interface` dibuat hanya bila ada ≥ 2 implementasi nyata (test double terhitung) atau menjadi batas modul yang disebut di BAB 6.
- Tidak ada lapisan `Manager`/`Helper`/`Util`/`UseCase` yang hanya meneruskan panggilan.
- Dilarang `!!`, `GlobalScope`, `runBlocking` di kode produksi, `catch (e: Exception)` yang menelan error, dan menelan `CancellationException`.
- File > 500 baris atau fungsi > 80 baris ditinjau untuk dipecah (kecuali kode hasil generate).
- Dependensi yang dapat diganti ±30 baris kode jelas tidak ditambahkan (kecuali primitif kripto).
- Audit akhir: nol peringatan compiler, nol deklarasi tak terpakai, nol dependensi tak terpakai, nol duplikasi.

---

## BAB 5. PERSIAPAN LINGKUNGAN, REFERENSI, DAN INPUT

### 5.1 Toolchain Sandbox
- Pasang JDK (17 atau versi yang diwajibkan AGP), Android command-line tools, `platforms;android-<compileSdk>`, `build-tools`, `platform-tools`, dan Gradle Wrapper. NDK tidak diperlukan karena tidak ada kode native buatan sendiri.
- `minSdk = 26`. `compileSdk`/`targetSdk` = API stabil terbaru yang tersedia.
- Uji lingkungan lebih dulu dengan membangun APK Compose kosong sebelum menulis kode besar. Bila SDK tidak dapat dipasang atau repositori Maven tidak terjangkau, laporkan persis apa yang diblokir, tetap tulis seluruh kode, dan **jangan** mengklaim APK sudah dibuat.

### 5.2 Verifikasi Versi
Titik awal yang dipilih pengguna: Compose Material 3 `1.5.0`, Media3 `1.11.0`, Coil `3.x`, WorkManager dan Biometric versi stabil terbaru. Periksa ketersediaan, lisensi, dan advisori tiap versi di Google Maven/Maven Central. Bila sebuah angka tidak tersedia, pakai versi terdekat yang ada (utamakan stabil; API Expressive boleh memakai alpha/beta bila hanya ada di sana) dan catat alasannya. Semua versi terpusat di `gradle/libs.versions.toml`.

### 5.3 Referensi
| Referensi | Yang dipelajari | Batasan |
| :--- | :--- | :--- |
| `core.telegram.org` | Protokol, batas, error, skema | Sumber utama perilaku |
| `core.telegram.org/mtproto/samples-auth_key` | Byte handshake nyata | Fixture decoding dengan penyebutan sumber |
| `tgdrive/teldrive` tag `2.0.21` | Nama tabel/kolom, arti nilai, aturan hash, penamaan part | Tanpa file `LICENSE`: dilarang menyalin/menerjemahkan kode atau SQL |
| `Mahmud0808/TeleDrive` | Seluruh layar, navigasi, komponen, alur UX | Clean-room, tulis ulang |
| `RookieEnough/Orion-Store` | Kualitas visual saja: hierarki surface, spring motion, shape morphing, kejelasan Storage Cleaner | GPL-3.0: nol kode disalin |
| `obra/superpowers`, `addyosmani/agent-skills`, `anthropics/skills` (`frontend-design`), `dinoy-raj/material-3-expressive-skill` | Metode TDD, debugging, keamanan, desain | Panduan kerja, bukan dependensi |

Referensi di-clone ke direktori sementara di luar proyek. Bila tidak terjangkau, gunakan inventaris layar BAB 21 sebagai sumber kebenaran dan catat.

Urutan membaca spesifikasi: `mtproto-transports` → `auth_key` → `description` (2.0, bukan 1.0) → `service_messages` → `service_messages_about_messages` → `security_guidelines` → `api/srp` → `api/files` → `api/file_reference` → `api/datacenter` → `api/errors` → `api/updates` → `api/pfs` (PFS/temp key tidak wajib di v1.0; catat).

### 5.4 Input Wajib
Ambil sendiri dari sumber resmi; bila jaringan memblokir, minta pengguna melampirkan:
1. Skema TL resmi layer terbaru (`mtproto` dan `api`).
2. Kunci publik RSA resmi Telegram (produksi dan Test DC) beserta fingerprint.

**Skema dan kunci tidak boleh dikarang atau direkonstruksi dari ingatan.** Input opsional: `api_id`/`api_hash` pengguna untuk uji Test DC (tidak pernah ditulis ke file proyek) dan keystore rilis.

---

## BAB 6. ARSITEKTUR PROYEK

### 6.1 Struktur Gradle Multi-Modul
```text
project/
├── settings.gradle.kts, build.gradle.kts, gradle.properties, gradlew
├── gradle/libs.versions.toml
├── build-logic/            # convention plugins + task generator TL
├── schemas/                # telegram.tl, mtproto.tl, telegram_rsa_keys.json, required_symbols.txt, test_vectors/
├── core/
│   ├── tl-codegen/         # JVM: parser .tl -> sumber Kotlin + validator CRC32
│   ├── tl/                 # JVM: runtime TlReader/TlWriter + kode hasil generate
│   ├── mtproto/            # JVM murni, sans-IO: framing, obfuscation, handshake, record layer, SRP
│   ├── client/             # JVM: TCP, proxy, multi-DC, auth, RPC mux, flood wait, write gate
│   ├── model/              # JVM: DTO domain murni
│   ├── db/                 # JVM: skema, migrasi, DAO, penyegelan kolom (driver & sealer disuntikkan)
│   ├── importer/           # JVM: pg_dump/CSV/JSONL + ImportReport
│   ├── botpool/            # JVM: bot, token bucket, scorer, promote/demote
│   ├── transfer/           # JVM: upload/download, bitmask, rollover, BLAKE3
│   ├── sync/               # JVM: snapshot + delta log + merge
│   ├── stream/             # JVM: RangeReader + server HTTP loopback
│   └── engine/             # JVM: facade DriveEngine, event bus, logger redaksi, aturan backup, cache
└── app/                    # Android: Compose UI, platform, work, media, DocumentsProvider
```

### 6.2 Arah Dependensi (Acyclic)
```text
tl-codegen (build saja) -> tl -> mtproto -> client ─┐
model -> db -> importer                             │
db + client -> botpool -> transfer -> stream        │
db + client -> sync                                 │
semua modul core -> engine -> app
```
- `model` tidak bergantung pada modul internal lain.
- `mtproto` tidak mengenal konsep drive dan tidak melakukan I/O. `db` tidak mengenal jaringan.
- `importer` **tidak boleh** bergantung pada `tl`, `mtproto`, atau `client`. Buktikan dengan task `dependencies`.
- Modul `core/*` tidak mengimpor `android.*`. Implementasi platform (driver SQLite, sealer, pembuka file, jam, jaringan) disuntikkan dari `app`. Test JVM memakai artefak JVM; pastikan tidak ada kelas ganda di APK.
- UI hanya berbicara dengan `DriveEngine` lewat `DriveGateway`. UI tidak berisi logika protokol, transfer, SQL, atau sync.

### 6.3 Dependensi yang Diizinkan

| Kebutuhan | Pustaka | Catatan |
| :--- | :--- | :--- |
| Konkurensi | `kotlinx-coroutines` | |
| Serialisasi | `kotlinx-serialization-json` | JSONL, snapshot, laporan |
| Kripto | JCA, Bouncy Castle, Google Tink | HC-05 |
| Database | `androidx.sqlite` + `sqlite-bundled` | Pustaka resmi AndroidX; diperlukan untuk FTS5 trigram |
| Kompresi | `java.util.zip` (GZIP/Inflater) | Bawaan platform |
| UI | Compose BOM, Material 3, Navigation, Lifecycle | |
| Media | Media3 (ExoPlayer, UI, Session) | |
| Gambar | Coil 3 | |
| Latar | WorkManager | |
| Keamanan | AndroidX Biometric | Keystore memakai API platform |
| Test | JUnit, kotlinx-coroutines-test, Turbine, Robolectric | |

Dependensi di luar tabel memerlukan justifikasi tertulis (lisensi, ukuran, status pemeliharaan, advisori). CSV diparse sendiri dengan ketat; server HTTP loopback ditulis di atas `ServerSocket`.

### 6.4 Konfigurasi Build
- `abiFilters += "arm64-v8a"`; `useLegacyPackaging = false`.
- Rilis: R8 + resource shrinking. Keep rules minimal dan berbasis kebutuhan nyata; jangan mematikan obfuscation secara menyeluruh.
- Konfigurasi `explicitApi()` pada modul `core/*`, `allWarningsAsErrors` aktif.
- `applicationId` dan nama brand orisinal (hindari `Teldrive`, `TeleDrive`, `Orion`, dan kesan aplikasi resmi Telegram).

---

## BAB 7. TL PARSER DAN CODE GENERATOR (`core/tl-codegen`, `core/tl`)

### 7.1 Aturan Serialisasi Biner
1. **Little-endian** untuk `int` (`Int`), `long` (`Long`), `double`, `int128` (`ByteArray(16)`), `int256` (`ByteArray(32)`).
2. **Constructor ID** 4 byte LE, diverifikasi terhadap CRC32 deklarasi ternormalisasi.
3. `Bool`: `boolTrue#997275b5`, `boolFalse#bc799737`.
4. `bytes`/`string`:
   - `L <= 253`: 1 byte `L`, data, padding nol sampai `(1 + L + pad) % 4 == 0`.
   - `L >= 254`: `0xFE`, 3 byte LE `L`, data, padding nol sampai `(4 + L + pad) % 4 == 0`.
   - `L` tidak boleh melebihi sisa buffer.
5. `Vector<T>` boxed (`#1cb5c415`) maupun bare (`vector<long>` pada `msgs_ack`).
6. `flags.N?type` dan `flags2.N?type`: bitmask dihitung sebelum serialisasi; field bertipe `true` tidak menulis payload.
7. **Guard anti-DoS:** `MAX_DEPTH = 64`, tolak `count < 0`, tolak pra-alokasi melebihi sisa buffer.

### 7.2 Subset Skema Wajib
Catat `const val TL_LAYER` dari layer resmi terbaru.
- **Core & service:** `req_pq_multi`, `resPQ`, `p_q_inner_data`, `p_q_inner_data_dc`, `req_DH_params`, `server_DH_params_ok`, `server_DH_params_fail`, `server_DH_inner_data`, `set_client_DH_params`, `client_DH_inner_data`, `dh_gen_ok`, `dh_gen_retry`, `dh_gen_fail`, `ping`, `ping_delay_disconnect`, `pong`, `msgs_ack`, `bad_msg_notification`, `bad_server_salt`, `msg_container`, `gzip_packed`, `rpc_result`, `rpc_error`, `new_session_created`, `destroy_session`, `get_future_salts`, `rpc_drop_answer`.
- **Init & system:** `invokeWithLayer`, `initConnection`, `help.getConfig`, `help.getNearestDc`, `help.getAppConfig`.
- **Auth & 2FA:** `auth.sendCode`, `auth.signIn`, `auth.resendCode`, `auth.cancelCode`, `auth.checkPassword`, `auth.exportLoginToken`, `auth.importLoginToken`, `auth.acceptLoginToken`, `auth.importBotAuthorization`, `auth.exportAuthorization`, `auth.importAuthorization`, `auth.logOut`, `account.getPassword`.
- **Users, channels, admin:** `users.getFullUser`, `users.getUsers`, `contacts.resolveUsername`, `messages.getDialogs`, `channels.createChannel`, `channels.editTitle`, `channels.editAbout`, `channels.deleteChannel`, `channels.getChannels`, `channels.getFullChannel`, `channels.getParticipants`, `channels.getParticipant`, `channels.editAdmin`, `channels.inviteToChannel`, `channels.leaveChannel`, `channelAdminRights`, `channelParticipantsBots`, `channelParticipantsAdmins`, `inputPeerSelf`, `inputPeerChannel`, `inputChannel`, `inputUser`.
- **Messages, files, updates:** `messages.getHistory`, `messages.getMessages`, `messages.search`, `messages.sendMedia`, `messages.editMessage`, `messages.deleteMessages`, `messages.forwardMessages`, `messages.uploadMedia`, `channels.getMessages`, `channels.deleteMessages`, `inputMediaUploadedDocument`, `inputMediaDocument`, `inputFileBig`, `inputFile`, `inputDocument`, `inputDocumentFileLocation`, `documentAttributeFilename`, `documentAttributeVideo`, `documentAttributeAudio`, `documentAttributeImageSize`, `upload.saveBigFilePart`, `upload.saveFilePart`, `upload.getFile`, `upload.getFileHashes`, `upload.file`, `upload.fileCdnRedirect`, `updates.getState`, `updates.getDifference`, `updates.getChannelDifference`, `updates.channelDifference`, `updates.channelDifferenceTooLong`, `updates.channelDifferenceEmpty`.
- **Sering terlupa:** `inputCheckPasswordSRP`, `inputCheckPasswordEmpty`, `inputMessageID`, `messages.channelMessages`, `dc_option`, `config`, `auth.loginTokenMigrateTo`, `auth.sentCode*`, `updatesTooLong`, `updateShort`, `updateMessageID`, `updateNewChannelMessage`.

Method tambahan yang ternyata diperlukan boleh ditambahkan ke daftar.

### 7.3 Penjagaan Kelengkapan
- `schemas/required_symbols.txt` memuat seluruh nama di atas; build gagal bila ada yang tidak ditemukan.
- **Closure transitif otomatis** dari skema penuh: setiap tipe yang dapat muncul di respons (`User`, `Chat`, `Message`, `Updates`, `MessageMedia`, `Document`, dan varian kosong/terlarangnya) harus ikut. Satu constructor tak dikenal membuat sisa buffer tidak dapat di-parse.
- Constructor tak dikenal pada `Updates` yang tidak diminta: buang pesan dengan log, picu `getDifference`, jangan putuskan koneksi.

### 7.4 Arsitektur Generator
1. Lexer → parser → AST: `name#crc {X:Type} field:type ... = ResultType;`, pemisah `---types---`/`---functions---`, komentar, namespace bertitik.
2. Validator: tipe tak dikenal, ID duplikat, `flags` belum dideklarasikan, CRC32 tidak cocok = build gagal.
3. Emitter: `data class` per constructor, `sealed interface` per tipe boxed, `interface TlFunction<R>` agar respons bertipe statis.
4. Deterministik: dua kali generate menghasilkan byte identik (diuji).
5. Keluaran ke `build/generated/`, terhubung sebagai source set lewat task Gradle dengan input/output terdeklarasi. Tidak disunting tangan.

**Normalisasi CRC32:** buang `#id` dan `;`, buang field `flags.N?true`, ganti `<` `>` dengan spasi, hapus `{` `}`, perlakukan `bytes` sebagai `string`, rapikan spasi, CRC32 IEEE (`java.util.zip.CRC32`). Constructor resmi yang ID-nya tidak mengikuti CRC dimasukkan ke daftar pengecualian eksplisit dengan alasan. ID skema resmi selalu menang.

**Jebakan JVM:** satu method dibatasi 64 KB bytecode. Jangan menghasilkan satu `when` raksasa untuk seluruh constructor; pecah dispatch per tipe boxed atau per kelompok. ID constructor ≥ `0x80000000` ditulis `0x....L.toInt()`.

### 7.5 API Runtime
```kotlin
interface TlObject { val constructorId: Int; fun serialize(writer: TlWriter) }
fun interface TlDecoder<T> { fun decode(reader: TlReader): T }
interface TlFunction<R> : TlObject { val responseDecoder: TlDecoder<R> }

sealed class TlException(message: String) : Exception(message) {
    class UnexpectedEof(val need: Int, val have: Int) : TlException("unexpected eof")
    class UnknownConstructor(val id: Int, val typeName: String) : TlException("unknown constructor")
    class DepthExceeded : TlException("depth exceeded")
    class LengthOutOfRange(val value: Long) : TlException("length out of range")
    class TrailingBytes(val count: Int) : TlException("trailing bytes")
}
```
- Decoder respons didaftarkan saat request dikirim karena TL tidak membawa nama tipe.
- `string` yang bukan UTF-8 valid (nama file lama rusak): decode lossy hanya untuk tampilan; simpan byte asli bila perlu dikirim balik.

---

## BAB 8. PROTOKOL MTPROTO 2.0 (`core/mtproto`, 100% SANS-IO)

Modul ini tidak boleh mengimpor socket, coroutine I/O, atau database. State machine menerima byte/event dan mengeluarkan byte/event sehingga deterministik dalam test. Waktu dan RNG disuntikkan; RNG produksi adalah `SecureRandom`.

### 8.1 Framing dan Obfuscated2
- **Abridged:** 1 byte `0xEF` sekali di awal; tiap paket `words = len / 4` (`< 127` → 1 byte; selain itu `0x7F` + 3 byte LE).
- Error transport 4 byte (`-404`, `-429`, `-444`) menjadi `TransportError.Code`.
- **Obfuscated2 (header 64 byte):**
  - Bangkitkan 64 byte acak; ulangi bila `buf[0] == 0xEF`, `buf[0..4]` ∈ {`HEAD`, `POST`, `GET `, `OPTI`, `0xEEEEEEEE`, `0xDDDDDDDD`, `16 03 01 02`}, atau `buf[4..8]` seluruhnya nol.
  - `buf[56..60] = EF EF EF EF` (abridged). Dengan obfuscation, byte `0xEF` tidak dikirim terpisah.
  - `rev = reverse(buf[8..56])`; `txKey = buf[8..40]`, `txIv = buf[40..56]`, `rxKey = rev[0..32]`, `rxIv = rev[32..48]`.
  - MTProxy: `txKey = SHA256(txKey || secret)`, `rxKey = SHA256(rxKey || secret)`, `buf[60..62]` = ID DC (`Int16` LE) sesuai dokumentasi transport untuk DC media/test.
  - Enkripsi 64 byte dengan cipher tx, kirim `buf[0..56] || enc[56..64]`. Semua byte berikutnya lewat stream `AES/CTR/NoPadding` kontinu (instance `Cipher` terpisah untuk tx dan rx, hanya `update`, tidak `doFinal`).
  - Secret `dd…`: buang prefix, pakai 16 byte sisanya, gunakan **padded intermediate** (tag `0xDDDDDDDD`, panjang 4 byte LE + padding acak 0–15).
- Paket TCP dapat terpecah di mana saja; decoder diuji dengan input 1 byte per panggilan. Panjang paket maksimum 16 MiB; lebih dari itu putus.

### 8.2 Handshake `auth_key` 2048-bit
1. Paket tak terenkripsi: `auth_key_id(8 = 0) || msg_id(8) || len(4) || body`.
2. `req_pq_multi` → `resPQ`: cocokkan `nonce` 16 byte acak; pilih kunci RSA resmi berdasarkan fingerprint.
3. Faktorisasi `pq = p × q` (`p < q`) dengan **Pollard's rho varian Brent**, aritmetika anti-overflow (`BigInteger` atau `Math.multiplyHigh`; `Long` Kotlin bertanda), batas iterasi, fallback seed; verifikasi `p > 1`, `q > 1`, `p < q`, `p·q == pq`.
4. **`RSA_PAD`** (bukan PKCS#1 v1.5):
   - Serialisasi `p_q_inner_data_dc`, panjang ≤ 144.
   - `dataWithPadding = data || rand(192 − data.size)`.
   - `dataPadReversed = reverse(dataWithPadding)`.
   - `tempKey = rand(32)`.
   - `dataWithHash = dataPadReversed || SHA256(tempKey || dataWithPadding)` (224).
   - `aesEncrypted = AES256_IGE_encrypt(tempKey, iv = 0^32, dataWithHash)`.
   - `tempKeyXor = tempKey XOR SHA256(aesEncrypted)`.
   - `keyAesEncrypted = tempKeyXor || aesEncrypted` (256). Ulangi dengan `tempKey` baru bila integernya ≥ modulus RSA.
   - `encryptedData = m^e mod n`, 256 byte big-endian berpadding nol.
5. `req_DH_params` → `server_DH_params_ok`:
   - `tmpAesKey = SHA1(newNonce || serverNonce) || SHA1(serverNonce || newNonce)[0..12]`
   - `tmpAesIv = SHA1(serverNonce || newNonce)[12..20] || SHA1(newNonce || newNonce) || newNonce[0..4]`
   - Dekripsi IGE; verifikasi 20 byte pertama = `SHA1(answer)` secara constant-time; cocokkan `nonce` dan `serverNonce`; catat `server_time`.
6. **Validasi DH wajib:**
   - `2^2047 < p < 2^2048`; `p` dan `(p−1)/2` keduanya prima: trial division + **Miller-Rabin ≥ 40 ronde basis acak yang Anda jalankan sendiri**. `BigInteger.isProbablePrime` di JDK memangkas jumlah ronde untuk bilangan besar, sehingga tidak cukup dipakai sebagai satu-satunya pemeriksaan.
   - `g ∈ {2..7}` dengan syarat residu: `g=2`: `p mod 8 = 7`; `g=3`: `p mod 3 = 2`; `g=4`: tanpa syarat; `g=5`: `p mod 5 ∈ {1,4}`; `g=6`: `p mod 24 ∈ {19,23}`; `g=7`: `p mod 7 ∈ {3,5,6}`.
   - `1 < g_a < p−1` dan `2^1984 ≤ g_a ≤ p − 2^1984`.
   - Cache hasil validasi `(g, p)` agar koneksi ulang tidak mengulang komputasi berat.
7. `b` 256 byte acak, `g_b = g^b mod p` dengan validasi rentang yang sama; serialisasi `client_DH_inner_data`, prepend `SHA1(data)`, padding acak 0–15 ke kelipatan 16, enkripsi IGE, kirim `set_client_DH_params`.
8. `authKey = pad256(g_a^b mod p)`:
   - `authKeyAuxHash = SHA1(authKey)[0..8]`; `authKeyId = SHA1(authKey)[12..20]`.
   - Verifikasi `new_nonce_hash1 = SHA1(newNonce || 0x01 || authKeyAuxHash)[4..20]` (constant-time). Tangani `dh_gen_retry` (`0x02`) dan `dh_gen_fail` (`0x03`).
   - `initialServerSalt = newNonce[0..8] XOR serverNonce[0..8]`.
   - Hapus (`fill(0)`) `b` byte array, `newNonce`, `tempKey`, `tmpAesKey`, `tmpAesIv`.

### 8.3 Record Layer
- **AES-256-IGE** (IV = `C0 || P0`): `C_i = E_K(P_i ⊕ C_{i−1}) ⊕ P_{i−1}`; `P_i = D_K(C_i ⊕ P_{i−1}) ⊕ C_{i−1}`. Dibangun di atas `AES/ECB/NoPadding`. Panjang bukan kelipatan 16 adalah error, bukan di-padding diam-diam.
- Plaintext: `salt(8) || session_id(8) || msg_id(8) || seq_no(4) || len(4) || data`.
- Padding acak `12..1024`, total kelipatan 16.
- KDF (`x = 0` klien→server, `x = 8` server→klien):
  - `msgKeyLarge = SHA256(authKey[88+x, 120+x) || plaintext || padding)`; `msgKey = msgKeyLarge[8..24]`.
  - `a = SHA256(msgKey || authKey[x, x+36))`; `b = SHA256(authKey[40+x, 76+x) || msgKey)`.
  - `aesKey = a[0..8] || b[8..24] || a[24..32]`; `aesIv = b[0..8] || a[8..24] || b[24..32]`.
- Validasi penerimaan: `auth_key_id`, `msg_key` (`MessageDigest.isEqual`), `session_id`, `msg_id` ganjil, anti-replay, `len % 4 == 0`, padding 12–1024, jendela waktu. Kegagalan apa pun: buang paket, tutup koneksi, tanpa membocorkan alasan.
- Layanan: `gzip_packed` (dekompresi ≤ 32 MiB), `msg_container`, batch `msgs_ack`, `bad_server_salt` (perbarui salt, kirim ulang), `bad_msg_notification`.

### 8.4 `msg_id`, `seq_no`, Acknowledgement
```text
msg_id = (server_unix_seconds << 32) | (fraction << 2)
if msg_id <= last: msg_id = last + 4
seq_no(content-related) = 2n + 1, lalu n += 1
seq_no(lainnya)         = 2n
```
- Tolak pesan server dengan `msg_id` lebih tua dari 300 detik atau lebih maju dari 30 detik.
- Simpan ≥ 500 `msg_id` terakhir; yang lebih kecil dari isi terkecil ikut ditolak.
- Container ≤ 1.020 pesan dan ±1 MiB, tanpa container bersarang, `msg_id` container lebih besar dari seluruh isinya.
- Kirim `msgs_ack` bila antrean ≥ 16 atau berumur ≥ 2 detik, menumpang paket keluar bila ada.
- Kirim ulang memakai `msg_id` baru; perbarui pemetaan ke request.
- Request tulis non-idempoten (`sendMedia`, `forwardMessages`) memakai `random_id` yang **disimpan sebelum dikirim** dan dipakai ulang saat retry; pada `RANDOM_ID_DUPLICATE`, cari hasilnya.

### 8.5 Matriks `bad_msg_notification`

| Kode | Arti | Tindakan |
| :--- | :--- | :--- |
| 16/17 | `msg_id` terlalu rendah/tinggi | Hitung ulang offset dari `msg_id` server, kirim ulang |
| 18/19 | Bit rendah salah / duplikat container | Log bug, sesi baru |
| 20 | Pesan terlalu tua | Kirim ulang |
| 32/33 | `seq_no` terlalu rendah/tinggi | `session_id` baru, reset counter |
| 34/35 | Paritas `seq_no` salah | Log bug, perbaiki klasifikasi |
| 48 | Salt salah | Pakai salt dari `bad_server_salt`, kirim ulang |
| 64 | Container tidak valid | Pecah dan kirim ulang sekali |

### 8.6 SRP-6a (2FA)
Algoritma `passwordKdfAlgoSHA256SHA256PBKDF2HMACSHA512iter100000SHA256ModPow`:
- `H(d) = SHA256(d)`; `SH(d, s) = H(s || d || s)`.
- `PH1 = SH(SH(password, salt1), salt2)`.
- `PH2 = SH(PBKDF2_HMAC_SHA512(PH1, salt1, 100000, 64), salt2)`.
- Validasi safe prime `p`, `g`, `0 < B < p`, `u ≠ 0`.
- `k = H(pad(p) || pad(g))`, `x = PH2` (big-endian), `v = g^x`, `a` 256 byte acak, `A = g^a`, `u = H(pad(A) || pad(B))`, `S = ((B − k·v) mod p)^(a + u·x)`, `K = H(pad(S))`, `M1 = H((H(pad(p)) XOR H(pad(g))) || H(salt1) || H(salt2) || pad(A) || pad(B) || K)`.
- Alur: `account.getPassword` → algoritma dikenal (bila tidak: minta pembaruan aplikasi) → `auth.checkPassword(inputCheckPasswordSRP(srp_id, A, M1))`. `SRP_ID_INVALID`: ambil parameter baru, hitung ulang. `PASSWORD_HASH_INVALID`: laporkan, tanpa retry otomatis.

**Jebakan JCA:** `PBEKeySpec` menerima `CharArray`, sedangkan `PH1` adalah byte biner. Memaksakannya ke `char` merusak hasil. Pakai `PKCS5S2ParametersGenerator(SHA512Digest())` milik Bouncy Castle yang menerima byte.

### 8.7 Antarmuka Sans-IO
```kotlin
sealed interface Input {
    data class Bytes(val data: ByteArray) : Input
    data class Send(val request: OutgoingRequest) : Input
    data class Tick(val nowMs: Long) : Input
    data object TransportClosed : Input
}
sealed interface Output {
    data class Write(val data: ByteArray) : Output
    data class Response(val requestId: Long, val body: ByteArray) : Output
    data class RpcFailure(val requestId: Long, val code: Int, val message: String) : Output
    data class Update(val body: ByteArray) : Output
    data class AuthKeyCreated(val record: AuthKeyRecord) : Output
    data class SaltChanged(val salt: Long) : Output
    data class Fatal(val error: ProtocolError) : Output
}
interface Session { fun handle(input: Input): List<Output> }
```
`Session` tidak thread-safe dan dimiliki tepat satu coroutine aktor.

### 8.8 State Machine Handshake

| State | Masuk | Sukses | Gagal |
| :--- | :--- | :--- | :--- |
| `Idle` | mulai | `WaitResPq` | — |
| `WaitResPq` | `resPQ` | `WaitDhParams` | nonce beda / fingerprint tak dikenal → `Failed` |
| `WaitDhParams` | `server_DH_params_ok` | `WaitDhGen` | hash/nonce/prima salah → `Failed` |
| `WaitDhGen` | `dh_gen_ok` | `Ready` | `retry` → `b` baru (maks. 5, `retry_id = authKeyAuxHash`); `fail` → `Failed` |

`Failed` tidak pernah dilanjutkan: buang semua nonce, koneksi baru dengan backoff. Batas total 30 detik.

### 8.9 Jebakan Kripto di JVM
- DH/SRP big-endian; integer TL little-endian. `authKey` selalu 256 byte.
- `BigInteger.toByteArray()` dapat menambah byte tanda `0x00` atau menghasilkan hasil lebih pendek; semua konversi lewat satu fungsi `toUnsignedBytes(length)` dan `BigInteger(1, bytes)`.
- `Byte` bertanda; gunakan `and 0xFF`.
- `BigInteger` tidak constant-time dan tidak bisa di-zeroize; `String` immutable. Simpan rahasia sebagai `ByteArray`/`CharArray` dan hapus setelah dipakai. Catat keterbatasan ini sebagai risiko yang diterima.
- `Cipher`, `MessageDigest`, `Mac` tidak thread-safe.
- Override `toString()` pada semua tipe rahasia menjadi `[REDACTED]`; jangan menaruh rahasia di `data class` tanpa override.

---

## BAB 9. KLIEN JARINGAN MTPROTO (`core/client`)

- **Pool multi-DC** (DC1–DC5 + Test DC): socket control terpisah dari socket media sehingga transfer besar tidak memblokir `ping`, `msgs_ack`, atau sync.
- **Migrasi DC:** `FILE_MIGRATE_X`, `PHONE_MIGRATE_X`, `USER_MIGRATE_X`, `NETWORK_MIGRATE_X`. Akun user: `auth.exportAuthorization` di home DC → `auth.importAuthorization` di DC tujuan. Bot: sesi bot tersendiri di DC tujuan (`importBotAuthorization`).
- **`FILE_REFERENCE_EXPIRED/INVALID`:** `channels.getMessages(channel, [id])` → simpan `file_ref` baru → ulangi request secara transparan di tengah download maupun streaming.
- **SNTP:** satu respons `pool.ntp.org` (timeout 3 detik) hanya sebagai tebakan awal; `msg_id` server adalah otoritas. Dapat dimatikan. Selisih > 30 detik memunculkan peringatan.
- **RPC multiplexer:** request → `CompletableDeferred`, pembatalan coroutine mengirim `rpc_drop_answer` bila relevan.
- **Proxy:** SOCKS5, HTTP CONNECT, MTProxy; `ProxyProbe` mengukur latensi tanpa login (timeout 8 detik).
- **Sesi tersegel atomik:** `auth_key`, salt, time offset, status premium, peer `access_hash` disegel di SQLite.
- **Update minimal:** lacak `pts` hanya untuk channel indeks dan channel penyimpanan aktif lewat `updates.getChannelDifference`.

### 9.1 State Koneksi
`Disconnected → Connecting → Handshaking → Initializing → Ready → Draining → Disconnected`
- `Initializing` mengirim `invokeWithLayer(initConnection(api_id, device_model, system_version, app_version, lang_code, …, help.getConfig))`.
- Backoff: 0,5 s × 2ⁿ, maksimum 30 s, jitter ±20%; reset setelah 60 s stabil.
- `ping_delay_disconnect` tiap 60 s dengan `disconnect_delay = 75`; tanpa balasan 15 s → reconnect.
- Perpindahan Wi-Fi ↔ seluler (`ConnectivityManager` disuntikkan) memicu reconnect. Request idempoten dikirim ulang; request tulis mengikuti aturan `random_id`.
- Socket per DC aktif (profil HP): 1 control + 1 media download + 1 upload, dapat dinaikkan sampai 2 + 2 lewat pengaturan; socket media ditutup setelah idle 120 s.

### 9.2 Alur Login
1. **Nomor telepon (utama di HP):** `auth.sendCode` → `auth.signIn` → bila `SESSION_PASSWORD_NEEDED`, jalankan SRP.
2. **QR (untuk dipindai dari perangkat lain yang sudah login):** `auth.exportLoginToken` → QR `tg://login?token=<base64url>` → perbarui sebelum kedaluwarsa → tangani `loginTokenMigrateTo`.
3. **Bot:** `auth.importBotAuthorization`.
4. **Logout:** `auth.logOut`, hapus sesi, bersihkan memori.
OTP dan password tidak pernah disimpan atau dicatat.

### 9.3 Cakupan Handle
- Setiap identitas me-resolve peer sendiri: bot lewat `channels.getChannels` setelah menjadi anggota; user lewat `messages.getDialogs`.
- `Document.access_hash` dan `file_reference` diperoleh per identitas dari `channels.getMessages`.
- Cache di `peer_access` dan `part_handles`; cache kosong = resolve dulu.

### 9.4 Keterbatasan Bot
`messages.getHistory`, `messages.search`, `messages.getDialogs`, dan `channels.createChannel` hanya untuk akun user. Maka pembacaan channel indeks, pembuatan channel rollover, dan `channels.editAdmin` selalu memakai sesi user. Verifikasi bagian "who can use" tiap method.

### 9.5 `FLOOD_WAIT` Terpusat
- Parse `FLOOD_WAIT_X` dan `FLOOD_PREMIUM_WAIT_X` menjadi error bertipe.
- Cooldown per kunci `(identitas, keluarga method, DC)`; request berkunci sama ditahan.
- ≤ 5 detik: tunggu otomatis; lebih lama: kembalikan ke scheduler untuk pindah worker atau tampilkan hitung mundur.
- Tidak pernah retry sebelum waktu habis.

---

## BAB 10. DATABASE SQLITE (`core/db`)

Pragma wajib: `journal_mode = WAL`, `synchronous = NORMAL`, `foreign_keys = ON`, `busy_timeout = 5000`, `secure_delete = ON`. UUID = `BLOB` 16 byte; waktu = `INTEGER` epoch-ms UTC; rahasia = `BLOB` tersegel.

Driver: `BundledSQLiteDriver` (AndroidX), karena SQLite bawaan Android tidak menjamin FTS5 trigram. Test JVM memakai varian JVM driver yang sama. Saat build, pastikan FTS5 `tokenize='trigram'` dan tabel `STRICT` berjalan, lalu catat `sqlite_version()`. Gunakan rilis stabil terbaru; targetkan SQLite ≥ 3.54.1 (batas keamanan yang dipilih pengguna). Bila versi bawaan lebih rendah, verifikasi advisori SQLite yang berlaku dan catat di `docs/security.md`.

### 10.1 Migrasi `V001__initial.sql`

```sql
CREATE TABLE IF NOT EXISTS schema_migrations (
    version         INTEGER PRIMARY KEY,
    name            TEXT    NOT NULL,
    checksum_sha256 TEXT    NOT NULL,
    applied_at_ms   INTEGER NOT NULL
) STRICT;

-- 1. Profil akun & sesi MTProto terenkripsi (per DC!)
CREATE TABLE IF NOT EXISTS account_profile (
    id                  TEXT    PRIMARY KEY,
    tg_user_id          INTEGER UNIQUE,
    username            TEXT,
    display_name        TEXT,
    is_premium          INTEGER NOT NULL DEFAULT 0 CHECK (is_premium IN (0, 1)),
    home_dc             INTEGER,
    index_channel_id    INTEGER,                          -- channel privat khusus Snapshot GZIP + Delta Log!
    index_access_hash   INTEGER,
    read_only_mode      INTEGER NOT NULL DEFAULT 1 CHECK (read_only_mode IN (0, 1)), -- DEFAULT 1 demi keamanan 200 TB!
    updated_at_ms       INTEGER NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS mtproto_sessions (
    owner_kind      TEXT    NOT NULL CHECK (owner_kind IN ('user', 'bot')),
    owner_id        INTEGER NOT NULL,                     -- tg_user_id atau bot_id
    dc_id           INTEGER NOT NULL,
    auth_key_sealed BLOB    NOT NULL,                     -- XChaCha20-Poly1305(256B auth_key)
    auth_key_id     BLOB    NOT NULL,                     -- 8B
    server_salt     INTEGER NOT NULL,
    time_offset_ms  INTEGER NOT NULL DEFAULT 0,
    updated_at_ms   INTEGER NOT NULL,
    PRIMARY KEY (owner_kind, owner_id, dc_id)
) STRICT;

-- 2. Storage Channels (auto-rollover 500.000 part seperti teldrive v2!)
CREATE TABLE IF NOT EXISTS channels (
    channel_id              INTEGER PRIMARY KEY,
    access_hash             INTEGER,                      -- di-refresh via MTProto bila NULL pasca impor
    title                   TEXT    NOT NULL,
    group_prefix            TEXT    NOT NULL DEFAULT 'teldrive',
    rollover_index          INTEGER NOT NULL DEFAULT 0,
    is_selected             INTEGER NOT NULL DEFAULT 0 CHECK (is_selected IN (0, 1)),
    part_limit_threshold    INTEGER NOT NULL DEFAULT 500000,
    part_count_est          INTEGER NOT NULL DEFAULT 0,
    admin_count_est         INTEGER NOT NULL DEFAULT 0,
    auto_rollover           INTEGER NOT NULL DEFAULT 1 CHECK (auto_rollover IN (0, 1)),
    created_at_ms           INTEGER NOT NULL,
    updated_at_ms           INTEGER NOT NULL
) STRICT;
CREATE UNIQUE INDEX IF NOT EXISTS idx_channels_one_selected ON channels(is_selected) WHERE is_selected = 1;

-- 3. Multi-Bot Workers + Ikatan + Antrean Auto-Demote (Tutup Bug Ghost Admin!)
CREATE TABLE IF NOT EXISTS bots (
    bot_id                  INTEGER PRIMARY KEY,
    username                TEXT,
    token_sealed            BLOB    NOT NULL,             -- XChaCha20-Poly1305!
    status                  TEXT    NOT NULL CHECK (status IN ('healthy','cooldown','revoked','banned','disabled')),
    cooldown_until_ms       INTEGER,
    rate_interval_ms        INTEGER NOT NULL DEFAULT 50,
    rate_burst              INTEGER NOT NULL DEFAULT 10,
    max_parallel            INTEGER NOT NULL DEFAULT 4,
    total_uploads           INTEGER NOT NULL DEFAULT 0,
    total_flood_waits       INTEGER NOT NULL DEFAULT 0,
    last_error              TEXT,
    last_health_check_ms    INTEGER,
    created_at_ms           INTEGER NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS channel_bot_bindings (
    channel_id          INTEGER NOT NULL REFERENCES channels(channel_id) ON DELETE CASCADE,
    bot_id              INTEGER NOT NULL REFERENCES bots(bot_id) ON DELETE CASCADE,
    is_admin_promoted   INTEGER NOT NULL DEFAULT 0 CHECK (is_admin_promoted IN (0, 1)),
    added_at_ms         INTEGER NOT NULL,
    PRIMARY KEY (channel_id, bot_id)
) STRICT;

CREATE TABLE IF NOT EXISTS pending_admin_revokes (
    channel_id      INTEGER NOT NULL,
    bot_id          INTEGER NOT NULL,
    attempts        INTEGER NOT NULL DEFAULT 0,
    last_error      TEXT,
    created_at_ms   INTEGER NOT NULL,
    PRIMARY KEY (channel_id, bot_id)
) STRICT;

-- 4. Katalog File & Folder Relasional (konsep inti teldrive v2.0.21 — bersih!)
CREATE TABLE IF NOT EXISTS files (
    id                  BLOB    PRIMARY KEY,              -- UUID 16B
    parent_id           BLOB    REFERENCES files(id) ON DELETE CASCADE,
    name                TEXT    NOT NULL,
    kind                TEXT    NOT NULL CHECK (kind IN ('folder', 'file')),
    mime_type           TEXT    NOT NULL DEFAULT 'application/octet-stream',
    category            TEXT    NOT NULL DEFAULT 'other', -- 'video'|'audio'|'image'|'document'|'archive'|'other'
    size_bytes          INTEGER NOT NULL DEFAULT 0,
    hash_alg            TEXT,                             -- 'blake3-tree' (impor juga menerima 'blake3', lihat 12.5)
    hash_value          TEXT,
    is_encrypted        INTEGER NOT NULL DEFAULT 0 CHECK (is_encrypted IN (0, 1)),
    status              TEXT    NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'trashed', 'deletion_pending')),
    trashed_at_ms       INTEGER,
    is_bookmarked       INTEGER NOT NULL DEFAULT 0 CHECK (is_bookmarked IN (0, 1)),
    is_offline_pinned   INTEGER NOT NULL DEFAULT 0 CHECK (is_offline_pinned IN (0, 1)),
    view_position_ms    INTEGER NOT NULL DEFAULT 0,
    view_duration_ms    INTEGER NOT NULL DEFAULT 0,
    updated_at_ms       INTEGER NOT NULL,
    created_at_ms       INTEGER NOT NULL,
    lamport_ts          INTEGER NOT NULL DEFAULT 0,
    origin_device_id    TEXT    NOT NULL DEFAULT 'local'
) STRICT;
CREATE UNIQUE INDEX IF NOT EXISTS idx_files_unique_active_name
    ON files(COALESCE(parent_id, X'00'), name) WHERE status = 'active';
CREATE INDEX IF NOT EXISTS idx_files_parent_status ON files(parent_id, status, kind, name);
CREATE INDEX IF NOT EXISTS idx_files_recent ON files(status, updated_at_ms DESC);
CREATE INDEX IF NOT EXISTS idx_files_bookmarks ON files(is_bookmarked, updated_at_ms DESC) WHERE is_bookmarked = 1;

-- 5. Parts Telegram Ternormalisasi (inti arsip 200 TB!)
CREATE TABLE IF NOT EXISTS file_parts (
    file_id         BLOB    NOT NULL REFERENCES files(id) ON DELETE CASCADE,
    part_no         INTEGER NOT NULL,
    channel_id      INTEGER NOT NULL,
    message_id      INTEGER NOT NULL,
    tg_doc_id       INTEGER,                              -- di-cache saat refresh file_ref
    tg_access_hash  INTEGER,
    tg_dc_id        INTEGER,
    plain_size      INTEGER,                              -- WAJIB untuk actual Range seek!
    stored_size     INTEGER,
    checksum        TEXT,
    salt            TEXT,                                 -- NULL untuk file 0% unencrypted
    block_hashes    BLOB,                                 -- BLAKE3 32B per 16 MiB blok
    file_ref_blob   BLOB,
    stored_name     TEXT,
    PRIMARY KEY (file_id, part_no),
    UNIQUE (channel_id, message_id)
) STRICT;
CREATE INDEX IF NOT EXISTS idx_parts_channel ON file_parts(channel_id);

-- 6. FTS5 Substring Search (pengganti pg_trgm GIN!)
CREATE VIRTUAL TABLE IF NOT EXISTS files_fts USING fts5(
    file_id UNINDEXED,
    name,
    category,
    tokenize = 'trigram'
);

-- 7. Shares, Transfer Bitmask 512 KiB, Sync Delta Log, Cache, Backup, Deletes, Proxies, Settings
CREATE TABLE IF NOT EXISTS file_shares (
    id              BLOB    PRIMARY KEY,
    file_id         BLOB    NOT NULL REFERENCES files(id) ON DELETE CASCADE,
    label           TEXT,
    token_hash      TEXT,
    expires_at_ms   INTEGER,
    created_at_ms   INTEGER NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS transfer_jobs (
    id              TEXT    PRIMARY KEY,
    kind            TEXT    NOT NULL CHECK (kind IN ('upload', 'download')),
    file_id         BLOB,
    parent_id       BLOB,
    local_path      TEXT    NOT NULL,
    file_name       TEXT    NOT NULL,
    size_bytes      INTEGER NOT NULL,
    bytes_done      INTEGER NOT NULL DEFAULT 0,
    state           TEXT    NOT NULL CHECK (state IN ('queued','running','paused','verifying','completed','failed','cancelled')),
    error_message   TEXT,
    created_at_ms   INTEGER NOT NULL,
    updated_at_ms   INTEGER NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS transfer_part_bitmask (
    job_id          TEXT    NOT NULL REFERENCES transfer_jobs(id) ON DELETE CASCADE,
    part_no         INTEGER NOT NULL,
    tg_file_id      INTEGER NOT NULL,
    worker_bot_id   INTEGER,                              -- WAJIB identitas sama untuk 1 part!
    slice_count     INTEGER NOT NULL,
    done_bitmask    BLOB    NOT NULL,                     -- 1 bit per 512 KiB
    PRIMARY KEY (job_id, part_no)
) STRICT;

CREATE TABLE IF NOT EXISTS sync_outbox (
    op_id           TEXT    PRIMARY KEY,
    device_id       TEXT    NOT NULL,
    lamport_ts      INTEGER NOT NULL,
    op_kind         TEXT    NOT NULL,
    payload_json    TEXT    NOT NULL,
    flushed         INTEGER NOT NULL DEFAULT 0 CHECK (flushed IN (0, 1)),
    created_at_ms   INTEGER NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS sync_state (
    id                      INTEGER PRIMARY KEY CHECK (id = 1),
    device_id               TEXT    NOT NULL,
    lamport_clock           INTEGER NOT NULL DEFAULT 0,
    last_snapshot_msg_id    INTEGER,
    last_delta_msg_id       INTEGER,
    ops_since_snapshot      INTEGER NOT NULL DEFAULT 0,
    last_sync_at_ms         INTEGER
) STRICT;

CREATE TABLE IF NOT EXISTS cache_entries (
    path            TEXT    PRIMARY KEY,
    category        TEXT    NOT NULL CHECK (category IN ('media','thumbnail','partial','offline','log')),
    size_bytes      INTEGER NOT NULL,
    last_accessed_ms INTEGER NOT NULL,
    is_pinned       INTEGER NOT NULL DEFAULT 0 CHECK (is_pinned IN (0, 1))
) STRICT;

CREATE TABLE IF NOT EXISTS backup_rules (
    id              TEXT    PRIMARY KEY,
    folder_uri      TEXT    NOT NULL,
    target_parent_id BLOB,
    wifi_only       INTEGER NOT NULL DEFAULT 1,
    charging_only   INTEGER NOT NULL DEFAULT 0,
    min_battery_pct INTEGER NOT NULL DEFAULT 20,
    exclusions_json TEXT    NOT NULL DEFAULT '[]',
    enabled         INTEGER NOT NULL DEFAULT 1
) STRICT;

CREATE TABLE IF NOT EXISTS pending_tg_deletes (
    channel_id      INTEGER NOT NULL,
    message_id      INTEGER NOT NULL,
    created_at_ms   INTEGER NOT NULL,
    PRIMARY KEY (channel_id, message_id)
) STRICT;

CREATE TABLE IF NOT EXISTS proxies (
    id              TEXT    PRIMARY KEY,
    label           TEXT    NOT NULL,
    kind            TEXT    NOT NULL CHECK (kind IN ('socks5','http','mtproto')),
    host            TEXT    NOT NULL,
    port            INTEGER NOT NULL,
    username        TEXT,
    secret_sealed   BLOB,
    is_active       INTEGER NOT NULL DEFAULT 0,
    last_latency_ms INTEGER
) STRICT;

CREATE TABLE IF NOT EXISTS app_settings (
    key             TEXT    PRIMARY KEY,
    value_json      TEXT    NOT NULL,
    updated_at_ms   INTEGER NOT NULL
) STRICT;
```

### 10.2 Migrasi `V002__identity_and_fts.sql`

```sql
CREATE TABLE IF NOT EXISTS peer_access (
    owner_kind   TEXT    NOT NULL CHECK (owner_kind IN ('user','bot')),
    owner_id     INTEGER NOT NULL,
    channel_id   INTEGER NOT NULL REFERENCES channels(channel_id) ON DELETE CASCADE,
    access_hash  INTEGER NOT NULL,
    updated_at_ms INTEGER NOT NULL,
    PRIMARY KEY (owner_kind, owner_id, channel_id)
) STRICT;

CREATE TABLE IF NOT EXISTS part_handles (
    owner_kind   TEXT    NOT NULL CHECK (owner_kind IN ('user','bot')),
    owner_id     INTEGER NOT NULL,
    channel_id   INTEGER NOT NULL,
    message_id   INTEGER NOT NULL,
    doc_id       INTEGER NOT NULL,
    access_hash  INTEGER NOT NULL,
    dc_id        INTEGER NOT NULL,
    file_ref     BLOB    NOT NULL,
    updated_at_ms INTEGER NOT NULL,
    PRIMARY KEY (owner_kind, owner_id, channel_id, message_id)
) STRICT;

CREATE TABLE IF NOT EXISTS upload_intents (
    random_id    INTEGER PRIMARY KEY,
    job_id       TEXT    NOT NULL REFERENCES transfer_jobs(id) ON DELETE CASCADE,
    part_no      INTEGER NOT NULL,
    channel_id   INTEGER NOT NULL,
    message_id   INTEGER,
    state        TEXT    NOT NULL CHECK (state IN ('prepared','sent','committed','orphaned')),
    created_at_ms INTEGER NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS tombstones (
    file_id      BLOB    PRIMARY KEY,
    lamport_ts   INTEGER NOT NULL,
    device_id    TEXT    NOT NULL,
    purged_at_ms INTEGER NOT NULL
) STRICT;

CREATE TABLE IF NOT EXISTS applied_ops (
    op_id        TEXT    PRIMARY KEY,
    applied_at_ms INTEGER NOT NULL
) STRICT;

CREATE TRIGGER IF NOT EXISTS files_ai AFTER INSERT ON files BEGIN
    INSERT INTO files_fts(rowid, file_id, name, category) VALUES (new.rowid, new.id, new.name, new.category);
END;
CREATE TRIGGER IF NOT EXISTS files_ad AFTER DELETE ON files BEGIN
    DELETE FROM files_fts WHERE rowid = old.rowid;
END;
CREATE TRIGGER IF NOT EXISTS files_au AFTER UPDATE OF name, category ON files BEGIN
    DELETE FROM files_fts WHERE rowid = old.rowid;
    INSERT INTO files_fts(rowid, file_id, name, category) VALUES (new.rowid, new.id, new.name, new.category);
END;
```

`files` memakai `rowid` implisit yang dapat berubah saat `VACUUM`. Setelah `VACUUM` atau pemulihan, bangun ulang `files_fts` dalam transaksi bersama pemeriksaan jumlah baris. Kolom `file_parts.tg_doc_id`, `tg_access_hash`, `tg_dc_id`, `file_ref_blob` adalah cache milik **akun user**; bot selalu memakai `part_handles`.

### 10.3 Migrasi `V003__android.sql`
Melengkapi kebutuhan yang tidak tertampung V001/V002: prioritas dan alasan jeda transfer, identitas file sumber, resume download, serta buku catatan backup.

```sql
ALTER TABLE transfer_jobs ADD COLUMN priority INTEGER NOT NULL DEFAULT 0;
ALTER TABLE transfer_jobs ADD COLUMN pause_reason TEXT CHECK (pause_reason IN ('user','system'));
ALTER TABLE transfer_jobs ADD COLUMN source_size INTEGER;
ALTER TABLE transfer_jobs ADD COLUMN source_mtime_ms INTEGER;
ALTER TABLE transfer_jobs ADD COLUMN source_head_hash BLOB;
ALTER TABLE backup_rules ADD COLUMN interval_minutes INTEGER NOT NULL DEFAULT 360;

CREATE TABLE IF NOT EXISTS download_chunks (
    job_id       TEXT    NOT NULL REFERENCES transfer_jobs(id) ON DELETE CASCADE,
    part_no      INTEGER NOT NULL,
    done_bitmask BLOB    NOT NULL,
    PRIMARY KEY (job_id, part_no)
) STRICT;

CREATE TABLE IF NOT EXISTS backup_ledger (
    rule_id       TEXT    NOT NULL REFERENCES backup_rules(id) ON DELETE CASCADE,
    source_uri    TEXT    NOT NULL,
    size_bytes    INTEGER NOT NULL,
    mtime_ms      INTEGER NOT NULL,
    file_id       BLOB,
    state         TEXT    NOT NULL CHECK (state IN ('queued','done','failed','skipped')),
    updated_at_ms INTEGER NOT NULL,
    PRIMARY KEY (rule_id, source_uri)
) STRICT;
```

Untuk transfer, `local_path` menyimpan URI SAF/MediaStore (bukan path mentah atau file descriptor, yang tidak bertahan saat proses mati).

### 10.4 Aturan Akses
- Satu writer (`Dispatchers.IO.limitedParallelism(1)` dengan koneksi khusus) dan 2–4 koneksi baca. Statement dan koneksi tidak dibagi antar thread serta tidak melewati titik suspend dalam transaksi.
- Transaksi tulis `BEGIN IMMEDIATE`.
- Listing memakai keyset pagination `(kind, name, id) > (?, ?, ?)` dengan urutan sesuai sort yang dipilih, bukan `OFFSET`.
- Saat buka: checksum migrasi dan `PRAGMA quick_check`. DB berskema lebih baru dibuka **read-only**.
- Backup sebelum migrasi dengan `VACUUM INTO`; simpan 3 salinan.

### 10.5 Nama File
- 1–255 byte UTF-8, tanpa `/` dan NUL, bukan `.` atau `..`. NFC hanya untuk nama baru; nama impor dipertahankan apa adanya.
- Bentrok saat merge: yang kalah menjadi `nama (conflict <device-pendek>).ext`, tidak pernah dibuang.
- Saat menyimpan ke penyimpanan HP, karakter yang ditolak filesystem tujuan diganti pada nama lokal saja.

### 10.6 Invarian (Diperiksa `selfCheck`)
1. File berukuran > 0 memiliki part `1..N` tanpa celah.
2. Bila seluruh `plain_size` terisi, `SUM(plain_size) = size_bytes`.
3. Folder tidak punya part.
4. `parent_id` menunjuk folder dan tidak membentuk siklus (periksa ancestor sebelum pindah).
5. `purge` memasukkan `(channel_id, message_id)` ke `pending_tg_deletes` dalam transaksi yang sama **sebelum** baris part terhapus. Cascade tidak boleh menjadi jalur hapus pesan.

### 10.7 Pencarian
Trigram butuh ≥ 3 karakter; 1–2 karakter memakai `LIKE ? ESCAPE '\'` pada folder aktif, maksimum 200 hasil. Input FTS selalu dibungkus frasa berkutip (kutip ganda digandakan).

### 10.8 Penyegelan Kolom
Format: `0x01 || nonce(24) || ciphertext || tag(16)`, XChaCha20-Poly1305 (Tink). AAD = `tabel || kolom || primary_key` dengan pemisah tak ambigu. Nonce acak baru tiap segel. Rotasi master key: segel ulang dalam satu transaksi.

---

## BAB 11. IMPORTER `teldrive v2.0.21` (`core/importer`)

### 11.1 Input (Dipilih Lewat SAF, Tanpa Koneksi ke Database Sumber)
1. `pg_dump` plain text: `COPY [schema.]tabel (kolom…) FROM stdin; … \.`, juga bentuk `INSERT INTO … VALUES (…);`, dengan atau tanpa prefix skema.
2. CSV per tabel: `channels`, `files`, `file_parts`, `file_bookmarks`, `file_view_states`, `file_shares`.
3. JSONL streaming.

### 11.2 Parser `COPY` Streaming
- Baca per baris; batas 64 MiB per baris; memori datar.
- Escape: `\b \f \n \r \t \v \\`, oktal `\ooo`, heksa `\xhh`. `\N` berarti NULL hanya bila mengisi seluruh field. `bytea` `\\x41` → `\x41` → decode heksa.
- UUID teks → 16 byte; boolean `t`/`f`; JSONB; `TIMESTAMPTZ` → epoch-ms.
- Blok berakhir pada baris tepat `\.`; file terpotong = gagal.
- Urutan tabel tidak dijamin: muat ke staging tanpa FK, validasi, pindahkan (folder diurutkan topologis).
- Format `pg_dump -Fc`/`-Ft` ditolak dengan instruksi memakai `--format=plain` atau `pg_restore -f out.sql`.

Perintah untuk pengguna (di `docs/teldrive-import.md` dan di layar importer; dijalankan di komputer mana pun atau Termux):
```bash
pg_dump --format=plain --no-owner --no-privileges --schema=teldrive "$DATABASE_URL" > teldrive_dump.sql
sha256sum teldrive_dump.sql
```
Hentikan server `teldrive` atau pastikan tidak ada upload berjalan. Dump memuat sesi dan token terenkripsi: simpan aman.

### 11.3 Pemetaan Skema
Deteksi kolom **berdasarkan nama dari header**, bukan posisi.

| Sumber | Tujuan | Aturan |
| :--- | :--- | :--- |
| `users(user_id, display_name, username, premium)` | `account_profile` | > 1 user: pengguna wajib memilih; jangan digabung |
| `channels(channel_id, user_id, name, selected)` | `channels(channel_id, title, is_selected)` | PK sumber `(user_id, channel_id)` |
| `files.kind` | `files.kind` | enum → teks |
| `files.size` | `size_bytes` | Folder berisi ukuran kumulatif/NULL → simpan 0 |
| `files.encryption`, `encryption_key_version` | `is_encrypted` | Kolom boolean bernama `encryption` |
| `files.status` | `status` | `active`/`trashed`/`deletion_pending` dipertahankan |
| `files.hash_algorithm`, `hash_value` | `hash_alg`, `hash_value` | Terima `blake3` dan `blake3-tree`; normalisasi `blake3-tree` |
| `files.mod_time` | `updated_at_ms` | |
| `files.deleted_at` | `trashed_at_ms` | |
| `files.mime_type` NULL | `application/octet-stream` | `category` dari MIME/ekstensi |
| `file_parts(part_no, channel_id, message_id, plain_size, stored_size, checksum, salt, block_hashes)` | `file_parts` | `part_no` mulai 1; `bytea` → BLOB |
| `file_bookmarks` | `is_bookmarked` | |
| `file_view_states(viewer_kind, position)` | `view_position_ms`, `view_duration_ms` | Hanya video/audio; periksa bentuk JSON dari data nyata; kunci tak dikenal dihitung |
| `file_shares` | `file_shares` | Lewati `revoked_at` terisi; `password_hash` tidak diimpor (laporkan) |
| `bots` | — | Dilewati tanpa meminta kunci dekripsi; laporkan `username` |
| `sessions`, `api_keys`, `upload_*`, `audit_events`, `idempotency_keys`, `telegram_login_flows`, tabel RiverPro | — | Diabaikan |

Periksa ulang folder `db/migrations` tag `2.0.21` sebelum menulis parser. Bila dump berskema v1 (kolom `parts` JSON di `files`), hentikan dengan pesan: jalankan migrasi resmi v2 dahulu.

### 11.4 Atomik dan Verifikasi
Selalu impor ke `import_staging.db` (batch 10.000 baris/commit) → bangun ulang `files_fts` → `PRAGMA integrity_check` → assert:
- jumlah channel, folder, file (aktif dan sampah), dan part sumber = SQLite;
- `SUM(size)` **hanya `kind='file'`** di kedua sisi, selisih tepat 0 byte;
- tanpa part yatim dan tanpa duplikat `(channel_id, message_id)`.

Hanya bila lulus, staging dipromosikan dengan `read_only_mode = 1`. Impor ulang menampilkan perbandingan (bertambah/berkurang/berubah), meminta konfirmasi, mengarsipkan DB lama, checkpoint WAL, lalu rename atomik. Impor berjalan sebagai kerja latar yang bertahan saat layar ditutup; ruang penyimpanan diperiksa sebelum mulai.

### 11.5 `ImportReport`
`sourceSha256, sourceFormat, userId, channels, folders, files, parts (masing-masing sumber/hasil), bytesSource, bytesImported, encryptedRows, partsMissingSize, orphanParts, filesWithPartGaps, sizeMismatchFiles, duplicateMessages, botsSkipped, ignoredTables, warnings, errors, durationMs, verdict`.
- `FAILED`: hitungan tidak cocok, selisih byte, `encryptedRows > 0` (tampilkan jumlah dan ID), orphan, duplikat, atau dump terpotong. Staging tidak pernah dipromosikan.
- `PASSED_WITH_WARNINGS`: `plain_size` kosong (arahkan ke backfill), celah hanya pada `deletion_pending`, atau kunci view state tak dikenal.
- `PASSED`: selain itu.

---

## BAB 12. MULTI-BOT POOL (`core/botpool`)

### 12.1 Tambah dan Hapus
- Tambah: `importBotAuthorization` (sesi disegel) → periksa jumlah admin (batas **50**, peringatan ≥ 48) → `channels.editAdmin` hak minimal (`post_messages`, `edit_messages`, `delete_messages`; **tanpa** `add_admins`, `ban_users`).
- Hapus: **otomatis cabut hak admin** di semua channel terikat; bila offline, masuk `pending_admin_revokes`.
- Bot tidak pernah dijadikan admin channel indeks.

### 12.2 Siklus Hidup
```text
Added -> Authorizing -> Joining -> Promoting -> Healthy <-> Cooldown
Healthy -> Revoked | Banned | Disabled -> Demoting -> Removed
```
`Joining`/`Promoting` idempoten (cek `channels.getParticipant` dulu). Penambahan banyak bot berurutan dengan jeda. Tangani `USER_NOT_MUTUAL_CONTACT`, `ADMINS_TOO_MUCH`, `BOT_GROUPS_BLOCKED`, `CHAT_ADMIN_REQUIRED` secara spesifik.

### 12.3 Kesehatan Senyap
- `ACCESS_TOKEN_EXPIRED/INVALID`, `AUTH_KEY_UNREGISTERED` → `revoked` sekali, satu event, hentikan polling.
- `CHAT_WRITE_FORBIDDEN`, `USER_BANNED_IN_CHANNEL` → `banned`, tanpa retry terus-menerus.
- Saran lembut bila bot aktif > 10 (RAM dan socket).
- `cooldown_until_ms` dipersistenkan; health check ≤ sekali per 10 menit per bot idle.

### 12.4 Sumber Kebenaran Admin
`admin_count_est` hanya cache. Sebelum promote, ambil `channels.getParticipants(channelParticipantsAdmins)` (cache 10 menit); hitungan mencakup pemilik dan admin manusia.

### 12.5 Antrean Demote
Proses saat start, saat online, dan berkala (≥ 15 menit, lewat WorkManager bila aplikasi tidak aktif); backoff eksponensial; setelah 10 kegagalan tampilkan petunjuk cabut manual di aplikasi Telegram. Revoke ditolak saat read-only, tetapi tetap tercatat.

### 12.6 Penjadwal Worker
- Token bucket per worker; preset `Gentle` 200 ms/burst 4/paralel 2, `Balanced` 80/8/4, `Fast` 40/12/8; default 50 ms/10/4.
- Skor = `inFlight*10 + ewmaLatencyMs/100 − tokens*2 + jitterKecil`, pilih terendah.
- Buang yang tidak sehat, cooldown, belum anggota channel, atau penuh.
- Part yang sudah punya `worker_bot_id` wajib memakai bot itu; bila hilang permanen, reset bitmask dan `tg_file_id`.
- Tanpa bot: pakai akun user dengan batas konservatif hanya bila diizinkan pengguna.
- `FLOOD_WAIT`: `cooldown = X + jitter(1..4)`, alihkan; semua cooldown → event `AllWorkersCooldown(retryInSeconds)`.
- **Aturan keras:** bot selalu ≤ **2.000 MiB** per part; semua slice 512 KiB dalam satu `tg_file_id` dikirim lewat **identitas yang sama**. Paralel lintas bot hanya antar file dan antar part.

---

## BAB 13. MESIN TRANSFER (`core/transfer`)

Upload, hapus, edit, dan buat channel mensyaratkan `read_only_mode = 0`.

### 13.1 Parameter
- Part default **512 MiB** (64–1900 MiB, dipangkas batas identitas).
- Slice **512 KiB**: `upload.saveBigFilePart` untuk > 10 MiB, `saveFilePart` untuk ≤ 10 MiB.
- `upload-threads` default 8 (1–32), dibatasi token bucket.
- Download: chunk ≤ 1 MiB, read buffers 32, paralel 4, dengan reorder window berurutan.
- `randomize-part-names` default aktif.
- Semaphore byte global: **64 MiB** (dapat diatur 32–256) membatasi seluruh buffer dalam penerbangan.
- File paralel default 2 (1–8).

```text
partSize  = min(pilihan, batasIdentitas)
batas     = upload_max_fileparts_* (help.getAppConfig) × 512 KiB
partCount = ceil(size / partSize); sliceCount = ceil(partSizeAktual / 524288)
```
Nilai tipikal 4.000 slice (±2.000 MiB) non-premium dan 8.000 (±4.000 MiB) premium; ambil dari app config. File 0 byte: entri katalog tanpa part. `inputFile` memiliki `md5_checksum` (checksum protokol; verifikasi di Test DC apakah boleh kosong). Nama dokumen: acak → 32 heksa; selain itu `nama` atau `nama.part.003`. Kirim `force_file = true`. Untuk foto/video, buat thumbnail lokal dan lampirkan sebagai `thumb` agar Gallery tidak perlu mengunduh file asli.

### 13.2 State Job
`queued → running ⇄ paused → verifying → completed`, cabang `failed` (dapat retry) dan `cancelled` (final). Satu fungsi transisi menolak perpindahan tidak sah. Saat start, `running`/`verifying` tertinggal kembali ke `queued`. Jeda pengguna dan jeda sistem dibedakan (`pause_reason`); jeda pengguna tidak dilanjutkan otomatis.

### 13.3 Commit Upload (Aman terhadap Crash di Titik Mana Pun)
1. Catat ukuran, `mtime`, hash blok pertama sumber.
2. Buat `random_id`, simpan `upload_intents('prepared')`.
3. Unggah slice; set bitmask setelah respons `true`.
4. `messages.sendMedia` → `'sent'` → ambil `message_id` dari `updateMessageID`/`updateNewChannelMessage`.
5. Verifikasi ukuran dokumen terkirim = ukuran part.
6. Satu transaksi: `file_parts`, `sync_outbox`, `intent='committed'`. `files` menjadi `active` hanya setelah semua part selesai.
7. Recovery intent `sent` tanpa commit: kirim ulang dengan `random_id` sama atau cari pesan berdasarkan `stored_name`; yang tak bertuan ditandai `orphaned` dan ditampilkan.

Sumber berubah di tengah upload → `failed: SOURCE_CHANGED`. Bitmask: 4.000 MiB = 8.000 bit ≈ 1 KB; commit ringan per beberapa slice. `tg_file_id` kedaluwarsa → reset bitmask part itu.

**Sumber Android:** ambil izin URI persisten; baca posisi acak lewat `FileChannel` dari `ParcelFileDescriptor`. Bila provider hanya memberi stream yang tidak dapat di-seek (termasuk share sheet), salin ke `spool/` lebih dulu setelah memeriksa ruang.

### 13.4 Rollover Channel
Bila `part_count_est >= part_limit_threshold` (default **500.000**, konfigurasi produk, bukan batas resmi Telegram) dan `auto_rollover = 1`: buat `<prefix>-XX` (`channels.createChannel`, akun user), promote seluruh bot aktif, pilih sebagai utama, lanjutkan upload. Kegagalan dapat dipulihkan dan channel lama tetap tampil.

### 13.5 Download
- Tujuan publik: MediaStore dengan `IS_PENDING = 1`, atau dokumen SAF `nama.tdpart` yang di-rename setelah verifikasi; tujuan internal: `.tdpart` lalu rename atomik.
- Periksa ruang: ukuran + margin 256 MiB.
- Progres chunk di `download_chunks`; tiap chunk diminta ke DC dokumen.
- Bila ada `block_hashes`, verifikasi per blok 16 MiB, unduh ulang hanya blok salah (maks. 3), akhiri dengan root. Tanpa hash, cocokkan panjang per part dan total; status `VERIFIED_SIZE_ONLY`.

### 13.6 Definisi Hash (Wajib Identik dengan `teldrive`)
```text
blockHashes(part) = BLAKE3(blok_0) || BLAKE3(blok_1) || ...   (blok 16 MiB, mulai dari nol di tiap part)
root(file)        = BLAKE3(blockHashes(part 1) || ... || blockHashes(part N))
file kosong       = BLAKE3(input kosong)
hash_value        = heksa huruf kecil root
```
Ini **bukan** `BLAKE3(seluruh file)`. Blok pendek di akhir part dipertahankan. Gunakan `Blake3Digest` Bouncy Castle, hitung secara streaming.

### 13.7 Prioritas dan Progres
Stream interaktif > download manual > upload manual > backup otomatis. Progres menghitung byte yang **dikonfirmasi**; ETA EWMA 10 detik, kosong bila laju belum stabil. Identitas item stabil (job ID).

### 13.8 Trash, Purge, Copy, Move
- `trash`/`restore`/`move`/`rename`: metadata saja.
- `purge`: antre ke `pending_tg_deletes`, masa tunggu default **24 jam** (dapat dibatalkan), eksekusi ≤ 100 ID per batch, lalu tombstone.
- `copy`: **tidak boleh** menyalin baris part. Gunakan `messages.forwardMessages` dengan `drop_author` untuk membuat pesan baru tanpa upload ulang.

---

## BAB 14. SINKRONISASI ANTAR PERANGKAT (`core/sync`)

Channel privat khusus indeks (`account_profile.index_channel_id`), terpisah dari channel penyimpanan.

### 14.1 Dua Jenis Pesan
- **Snapshot** `#td-snap-v1`: `channels`, `files`, `file_parts` (tanpa kolom cache), `file_shares`, `tombstones`, jam Lamport; JSONL → GZIP. Dibuat saat bootstrap, manual, atau otomatis saat `ops_since_snapshot >= 500` atau umur ≥ 7 hari. Simpan 2 terbaru.
- **Delta** `#td-delta-v1`: mutasi ditulis ke `sync_outbox`, flusher menggabungkannya tiap **5–10 detik atau 100–500 op** menjadi satu dokumen.

```text
#td-snap-v1 dev=<uuid> lamport=<n> covers=<msg_id> seq=<i>/<n> sha256=<hex>
#td-delta-v1 dev=<uuid> from=<lamport> to=<lamport> ops=<n> sha256=<hex>
payload: magic "TDSY" | format u16 | flags u16 (bit codec, bit terenkripsi) | rawLength u64 | data
```
Batas dekompresi 1 GiB dan rasio 200×; SHA-256 tidak cocok → tolak pesan. `block_hashes` berada di berkas snapshot terpisah, diunduh sekali saat bootstrap atau saat verifikasi diminta. Snapshot besar dipecah `seq=i/n` dan hanya sah bila lengkap.

### 14.2 `SyncOp`
`{ opId: UUIDv7, deviceId, lamportTs, kind, payload }` dengan kind: `CreateFolder`, `PutFile` (beserta part), `Rename`, `Move`, `Trash`, `Restore`, `Purge`, `SetBookmark`, `SetViewState`, `AddChannel`, `SelectChannel`, `PutShare`, `RevokeShare`. Payload merujuk UUID. `access_hash`, `file_reference`, sesi, dan token **tidak pernah** disinkronkan. `SetViewState` digabung (nilai terakhir per file per batch). Jenis tak dikenal: berhenti menerapkan dan minta pembaruan aplikasi.

### 14.3 Merge Deterministik
```text
untuk tiap pesan berurutan message_id naik:
  verifikasi header, hash, pengirim
  dalam satu transaksi, untuk tiap op:
    lewati bila opId ada di applied_ops atau berasal dari outbox sendiri
    lewati bila target memiliki tombstone
    terapkan bila (lamport, deviceId) > versi kelompok field
    nama bentrok -> sufiks conflict
    siklus folder -> pindahkan ke root + peringatan
  lamport = max(lokal, op) + 1; majukan cursor
```
- LWW per kelompok field (nama/induk, status, bookmark, posisi tonton) agar perubahan berbeda tidak saling menimpa. Simpan versi per kelompok lewat migrasi tambahan bila kolom yang ada tidak cukup.
- Precedence: `purge` > `trash` > `active`.
- `covers` = ID delta terakhir yang sudah termasuk snapshot; replay dimulai dari sana, bukan dari ID pesan snapshot.
- Uji properti: urutan penerapan acak dari himpunan op yang sama menghasilkan DB identik.
- Membaca riwayat memakai sesi user. Saat read-only: hanya pull.

### 14.4 Privasi dan Ketahanan
- Enkripsi payload opsional (XChaCha20-Poly1305, kunci dari passphrase dengan KDF terdokumentasi). Jelaskan bahwa passphrase hilang = indeks tidak terbaca.
- Pangkas delta lama hanya setelah dua snapshot lebih baru terverifikasi dapat diunduh.
- Ekspor/impor lokal `backup.tdsnap` lewat SAF sebagai cadangan di luar Telegram.

---

## BAB 15. STREAMING, RANGE SERVER, DAN PEMUTAR (`core/stream`, `app`)

### 15.1 `RangeReader` (Satu Implementasi untuk Semua Pembaca)
Dipakai oleh server loopback, pemutar internal, penampil PDF/gambar, `DocumentsProvider`, dan verifikasi.
```text
prefix[0]=0; prefix[i]=prefix[i-1]+plainSize[i]
part   = indeks terakhir dengan prefix <= pos   (binary search)
inPart = pos - prefix[part]
reqOff = inPart - (inPart % 1048576)
skip   = inPart - reqOff
```
Aritmetika `Long` dengan `Math.addExact`/`subtractExact`. Sambungan antar part tanpa celah. `plain_size` NULL → `MISSING_PART_SIZE` (arahkan ke backfill). LRU chunk 32 MiB per file (header/indeks MKV/MP4 tidak diunduh berulang), read-ahead mulai 2 chunk naik ke 8 saat sekuensial, batalkan seketika saat seek/penutupan, refresh `FILE_REFERENCE_EXPIRED` otomatis.

### 15.2 Aturan `upload.getFile`

| Mode | `offset` | `limit` | Tambahan |
| :--- | :--- | :--- | :--- |
| Normal | kelipatan 4 KiB | kelipatan 4 KiB, 1 MiB habis dibagi `limit` | permintaan tidak melintasi blok 1 MiB |
| `precise` | kelipatan 1 KiB | kelipatan 1 KiB, ≤ 1 MiB | tetap dalam satu blok 1 MiB |

Default: normal, `limit = 1 MiB`, offset diselaraskan 1 MiB, kelebihan awal dibuang di memori. Diuji dengan property test terhadap validator yang meniru aturan server.

### 15.3 Server HTTP Loopback
- Bind eksklusif `127.0.0.1:0`; URL `http://127.0.0.1:<port>/<token>/<nama-ter-encode>`; token 32 heksa dari `SecureRandom`, dibandingkan constant-time, terikat satu `file_id`, TTL default 6 jam (60 s–24 jam), diperpanjang selama koneksi aktif, dapat dicabut.
- HTTP/1.1 `GET`/`HEAD`; `200`, `206`, `403`, `404`, `416` (`Content-Range: bytes */total`); range closed, open, suffix; multi-range dijawab `200` penuh.
- `Accept-Ranges: bytes`, `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`, `ETag` kuat + `If-Range`.
- Periksa header `Host`; tanpa CORS; maksimum 8 koneksi; batas ukuran header dan timeout baca.
- Server hidup hanya selama ada URL aktif, di bawah foreground service bila pemutar eksternal sedang memakainya.

### 15.4 Pemutar
- **Internal Media3:** video/audio, gestur (geser posisi, volume, kecerahan, ketuk ganda), kontrol yang dapat diakses, PiP, `MediaSession` untuk audio latar, resume dari `view_position_ms` dan simpan berkala, pilihan track dan subtitle yang didukung.
- **Eksternal:** VLC, MPV, MX Player, atau pemutar default lewat `ACTION_VIEW` dengan URL TTL. URL tidak pernah dicatat. Tangani pemutar tidak ada.
- Error codec, file rusak, dan format tak didukung dijelaskan spesifik dengan tawaran pemutar eksternal.

---

## BAB 16. DRIVE SISTEM ANDROID (`DocumentsProvider`)

Arsip muncul sebagai lokasi penyimpanan di aplikasi Files dan pemilih dokumen sistem, sehingga aplikasi lain dapat membukanya secara native.

- `documentId` = UUID katalog. `queryRoots`, `queryDocument`, `queryChildDocuments`, `querySearchDocuments`, `queryRecentDocuments`, `isChildDocument` hanya membaca SQLite (tanpa jaringan).
- `openDocument` mode baca: `StorageManager.openProxyFileDescriptor` + `ProxyFileDescriptorCallback` di `HandlerThread` khusus, dapat di-seek, ditopang `RangeReader`. `onGetSize` harus sama persis dengan byte yang disajikan.
- Tulis (hanya saat bukan read-only): spool ke disk → saat ditutup tanpa error, unggah dan commit. Overwrite: versi lama ke sampah **setelah** versi baru sukses.
- `createDocument` (folder/file), `renameDocument`, `moveDocument`, `copyDocument` (forward), `deleteDocument` → **pindah ke sampah, bukan purge**.
- Saat read-only, jangan iklankan flag tulis dan tolak pemanggilan tulis.
- Pemindai thumbnail atau indeks aplikasi lain tidak boleh memicu unduhan massal: thumbnail hanya dari cache/thumbnail Telegram.
- Default **nonaktif**; diaktifkan di Settings. Bila app lock aktif, provider menolak akses selama aplikasi terkunci.
- Dilindungi permission `android.permission.MANAGE_DOCUMENTS` sesuai kontrak provider.

---

## BAB 17. FACADE ENGINE DAN KONTRAK INTERNAL (`core/engine`)

### 17.1 `DriveEngine`

| Kelompok | Fungsi |
| :--- | :--- |
| Sesi | `authState`, `startQrLogin`, `sendCode`, `submitCode`, `submitPassword`, `logout` |
| Browse | `list(parent, sort, cursor, limit)`, `get`, `search(query, filter, cursor)`, `recent`, `bookmarks`, `trashList`, `gallery(cursor)` |
| Mutasi | `createFolder`, `rename`, `moveItems`, `copyItems`, `trash`, `restore`, `purge`, `cancelPurge`, `setBookmark`, `setOfflinePin`, `setViewState`, `saveNote` |
| Transfer | `enqueueUpload`, `enqueueDownload`, `pause`, `resume`, `cancel`, `retry`, `jobs` |
| Stream | `createStreamUrl(fileId, ttl)`, `revokeStreamUrl`, `openReader(fileId)` |
| Bot | `addBot`, `removeBot`, `bots`, `setBotPreset`, `healthCheck` |
| Channel | `channels`, `createChannel`, `selectChannel`, `setAutoRollover`, `checkChannels` |
| Sync | `syncNow`, `syncStatus`, `createSnapshot`, `exportSnapshot`, `importSnapshot` |
| Impor | `importDump`, `verifySample(count, full)`, `backfillPartSizes` |
| Sistem | `setReadOnlyMode`, `proxies`, `probeProxy`, `settings`, `cacheStats`, `clearCache`, `selfCheck`, `exportLogs` |
| Backup | `backupRules`, `upsertBackupRule`, `evaluateBackup(candidates)` |

- Siklus: `open(config, platform, listener) → start() → pauseNetwork()/resumeNetwork() → shutdown()`. `open` tidak menyentuh jaringan. `shutdown` dibatasi 10 detik. Satu engine per file DB dalam satu proses.
- Operasi panjang mengembalikan `JobId` segera, melaporkan lewat event, dan dapat dibatalkan.
- Daftar besar selalu berhalaman (≤ 500 item).

### 17.2 DTO dan Event
```kotlin
data class FileItem(
    val id: String, val parentId: String?, val name: String, val isFolder: Boolean,
    val mimeType: String, val category: FileCategory, val sizeBytes: Long, val modifiedMs: Long,
    val status: FileStatus, val bookmarked: Boolean, val offline: Boolean,
    val viewPositionMs: Long, val viewDurationMs: Long,
)
data class Page<T>(val items: List<T>, val nextCursor: String?)
data class TransferJob(
    val id: String, val kind: TransferKind, val name: String, val sizeBytes: Long,
    val doneBytes: Long, val speedBytesPerSecond: Long?, val state: JobState, val error: ErrorInfo?,
)
```

| Event | Sifat |
| :--- | :--- |
| `AuthStateChanged`, `JobStateChanged`, `AllWorkersCooldown` | Wajib sampai |
| `ConnectionStateChanged`, `CatalogChanged(parentIds)`, `SyncStatusChanged` | Digabung |
| `JobProgress(list)` | Tiap 150–250 ms, boleh dibuang |
| `BotStatusChanged` | Sekali per perubahan |
| `ClockSkewWarning`, `LowDiskSpace`, `UpdateRequired` | Sekali |

State saat ini diekspos sebagai `StateFlow`; antrean event penuh tidak memblokir engine.

### 17.3 Kode Error Stabil
`AUTH_REQUIRED`, `READ_ONLY`, `FLOOD_WAIT` (membawa `retryAfterSeconds`), `NETWORK_UNAVAILABLE`, `NOT_FOUND`, `NAME_CONFLICT`, `MISSING_PART_SIZE`, `INTEGRITY_FAILED`, `SOURCE_CHANGED`, `DISK_FULL`, `PERMISSION_DENIED`, `ENCRYPTED_UNSUPPORTED`, `ALREADY_RUNNING`, `INTERNAL` (dengan ID korelasi). Direpresentasikan sebagai `sealed class`; UI menerjemahkan berdasarkan kode; teks internal tidak boleh memuat rahasia.

### 17.4 Read-Only Gate Berlapis
- Titik tegak di `core/client`: setiap method diklasifikasikan `Read | Auth | Write` setelah membuka pembungkus `invokeWithLayer`. **Method tak terklasifikasi dianggap `Write`.** `upload.saveFilePart`, `channels.editAdmin`, `createChannel`, `sendMedia`, `editMessage`, `deleteMessages`, `forwardMessages` adalah `Write`. `Auth` tetap diizinkan.
- Test memanggil seluruh method `Write` saat read-only dan memastikan **0 byte** terkirim ke mock server.
- Lapisan engine dan UI memberi pesan ramah di atasnya; tombol nonaktif bukan kontrol keamanan.
- Mematikan read-only mensyaratkan laporan `verifySample` **lulus**, berumur ≤ 7 hari, untuk DB yang sama, ditambah frasa konfirmasi. Tidak ada jalur pintas. Pengecualian: katalog benar-benar kosong (belum pernah impor, 0 file dan 0 part) cukup frasa konfirmasi.
- Perangkat baru hasil bootstrap sync juga mulai dalam read-only.

### 17.5 `verifySample`
1. Prasyarat: `plain_size` sampel sudah terisi.
2. Sampel berstrata: ≥ 1 file kecil, ≥ 1 single-part besar, ≥ 3 multi-part > 2 GB (bila ada), tiap channel terwakili, file tertua dan terbaru. Jumlah default 10. Seed ditampilkan agar dapat diulang.
3. File kecil diunduh penuh; file besar: range awal, akhir, tiap batas part (±1 MiB), 3 posisi acak; opsi unduh penuh. Tidak perlu disimpan ke disk.
4. Cocokkan panjang dan hash blok bila tersedia.
5. Laporan: hash DB, seed, daftar sampel, byte dibaca, hasil per file, kategori error, durasi; dapat diekspor. Katalog tanpa kategori tertentu dicatat, bukan dianggap lulus diam-diam untuk kategori itu.
6. UI wajib menyatakan bahwa sampel **tidak** membuktikan integritas seluruh 200 TB.

### 17.6 `backfillPartSizes` dan `selfCheck`
- Backfill membaca ukuran `Document` lewat `getMessages` tanpa mengunduh isi; dapat dilanjutkan; pesan hilang dilaporkan.
- `selfCheck` mengembalikan `OK/WARN/FAIL` per butir: versi SQLite, integritas, invarian 10.6, master key, sesi, jangkauan channel, ruang disk, selisih jam, izin, optimasi baterai. Tidak mengubah arsip.

### 17.7 Konfigurasi

| Kunci | Default | Rentang |
| :--- | :--- | :--- |
| `transfer.part_size_mib` | 512 | 64–1900 |
| `transfer.upload_threads` | 8 | 1–32 |
| `transfer.parallel_files` | 2 | 1–8 |
| `transfer.buffer_budget_mib` | 64 | 32–256 |
| `transfer.randomize_names` | true | |
| `transfer.allow_user_as_worker` | false | |
| `stream.token_ttl_s` | 21600 | 60–86400 |
| `sync.flush_ops` | 200 | 100–500 |
| `sync.flush_interval_s` | 10 | 5–10 |
| `sync.snapshot_every_ops` | 500 | ≥ 500 |
| `cache.max_mib` | 2048 | ≥ 0 |
| `purge.grace_hours` | 24 | 1–720 |
| `net.sntp_enabled` | true | |
| `drive.provider_enabled` | false | |

Rahasia tidak disimpan di `app_settings`.

### 17.8 Master Key dan Direktori Data
- Master key 32 byte acak, dibungkus kunci AES-GCM **Android Keystore** (StrongBox bila tersedia, fallback TEE). Kegagalan dekripsi **tidak boleh** menimpa ciphertext.
- Kehilangan master key = login ulang dan isi ulang token; katalog tetap terbaca. Jelaskan ke pengguna.
- Direktori: `index.db`, `backups/`, `cache/`, `spool/`, `logs/`, `engine.lock` di penyimpanan internal aplikasi. Pembersih cache hanya menyentuh `cache/` dan `spool/` yang tidak dipakai job aktif; entri `is_pinned` tidak dihapus.

---

## BAB 18. KONKURENSI, LIFECYCLE, DAN KERJA LATAR

### 18.1 Model

| Unit | Jumlah | Tugas |
| :--- | :--- | :--- |
| Engine scope (`SupervisorJob`) | 1 | Induk seluruh kerja |
| DB writer dispatcher | 1 | Semua tulis |
| Dispatcher CPU | `Dispatchers.Default` | Hash, prima, PBKDF2 |
| Connection actor | 1 per socket | Memiliki `Session` sans-IO |
| Scheduler transfer | 1 | Antrean, prioritas, budget byte |
| Sync flusher | 1 | Outbox dan pull |

- Komunikasi lewat `Channel` terbatas; tidak memegang lock melintasi suspend tanpa alasan.
- Hierarki pembatalan: engine → job → part → request. `CancellationException` selalu diteruskan.
- Kegagalan satu task menjadikan job `failed`, engine tetap hidup.
- Shutdown: tolak request baru → batalkan stream → hentikan transfer di batas slice → simpan bitmask → flush outbox (bila diizinkan) → checkpoint WAL → tutup socket → bersihkan rahasia.
- `pauseNetwork` saat offline atau batasan baterai; bukan kegagalan job.
- Operasi layar mengikuti `viewModelScope`; transfer, backup, dan sync tidak bergantung pada lifecycle layar.

### 18.2 Kerja Latar Android
- **Transfer yang dimulai pengguna, API 34+:** *User-Initiated Data Transfer job* (`RUN_USER_INITIATED_JOBS`).
- **API < 34:** foreground service `dataSync` dengan notifikasi progres, `WakeLock` dan `WifiLock` hanya selama transfer aktif.
- Android 15 membatasi FGS `dataSync` (sekitar 6 jam per 24 jam): tangani `onTimeout`, simpan state, hentikan dengan bersih, jadwalkan lanjutan. Jangan memulai FGS `dataSync` dari `BOOT_COMPLETED`.
- **WorkManager:** antrean transfer otomatis, backup terjadwal, delta sync, antrean demote dan purge; unique work agar tidak berjalan ganda; constraint Wi-Fi, charging, baterai.
- Verifikasi batasan ini terhadap dokumentasi `targetSdk` yang dipakai.
- UI tidak menjanjikan jadwal tepat menit; jelaskan batasan OEM.
- Notifikasi menyediakan Pause/Resume/Cancel dengan `PendingIntent` immutable; aksinya diperiksa ulang terhadap state dan read-only.

---

## BAB 19. MATRIKS ERROR RPC TELEGRAM

| Error | Tindakan |
| :--- | :--- |
| `*_MIGRATE_X` | Pindah DC, ulangi sekali |
| `FLOOD_WAIT_X`, `FLOOD_PREMIUM_WAIT_X` | Cooldown (9.5) |
| `SLOWMODE_WAIT_X` | Seperti flood, per channel |
| `AUTH_KEY_UNREGISTERED`, `SESSION_REVOKED`, `SESSION_EXPIRED`, `USER_DEACTIVATED` | Tandai identitas mati, hapus sesi tidak valid, minta login; jangan loop; katalog lokal tetap utuh |
| `AUTH_KEY_DUPLICATED` | Hapus sesi, login ulang; jangan menyalin sesi antar perangkat |
| `FILE_REFERENCE_*` | Refresh handle, maks. 2 kali |
| `FILE_PART_X_MISSING` | Unggah ulang slice X saja |
| `FILE_PARTS_INVALID`, `FILE_PART_SIZE_CHANGED` | Reset part, log |
| `OFFSET_INVALID`, `LIMIT_INVALID` | Bug aturan 15.2; tambahkan kasus test |
| `CHANNEL_PRIVATE`, `CHANNEL_INVALID` | Resolve ulang sekali (periksa identitas dan format ID), lalu `PERMISSION_DENIED` |
| `CHAT_ADMIN_REQUIRED`, `CHAT_WRITE_FORBIDDEN` | Tandai binding, pilih worker lain |
| `MESSAGE_ID_INVALID` / pesan kosong | Tandai part hilang; **jangan** hapus baris katalog |
| `PEER_FLOOD` | Hentikan operasi admin, beri tahu |
| `FROZEN_METHOD_INVALID` / akun dibekukan | Hentikan semua tulis, tampilkan jelas |
| `-404` transport | Handshake ulang pada DC itu |
| `-500`, `-503`, timeout | Retry backoff maks. 5 untuk method idempoten |
| Tak dikenal | Teruskan apa adanya, tanpa retry otomatis |

---

## BAB 20. DESIGN SYSTEM, INTERAKSI, AKSESIBILITAS, BAHASA

### 20.1 Arah Desain
Struktur navigasi, tata letak, kartu, grid/list, dialog, detail sheet, gallery, trash, transfers, backup, settings, dan alur UX mengikuti `Mahmud0808/TeleDrive` sepenuhnya, ditulis ulang secara clean-room. Kualitas visual mengambil pelajaran dari Orion-Store. Audit referensi menghasilkan `docs/ui-inventory.md` (nama layar, tujuan, entry point, navigasi keluar, komponen, data, state, aksi, perilaku read-only, perilaku error, status).

### 20.2 Token dan Tema
`docs/design-system.md` dan `ui/theme/` mendefinisikan token semantik: color roles, hierarki surface, skala tipografi (weight, line height, letter spacing), shape, elevation, border, spacing, ukuran ikon, tinggi kontrol, focus ring, durasi dan easing motion, opacity disabled, lebar konten, window size class, density. Tidak ada warna mentah di layar.
- Tema **Light, Dark, Pure AMOLED (`#000000`), Dynamic Monet** (Android 12+).
- AMOLED hitam murni hanya untuk background utama; pemisahan surface tetap terlihat; teks sekunder terbaca.
- Ganti tema tidak menghapus state atau membatalkan operasi.
- Angka (ukuran, kecepatan, durasi, kuota, part, ETA) memakai `tnum`; unit konsisten (KiB/MiB/GiB/TiB untuk biner; bedakan bit dan byte); format dilokalkan.

### 20.3 Komponen Bersama
Button (primary/secondary/tertiary/destructive), icon button, search field, filter chip, sort sheet, segmented control, file/folder row dan card, thumbnail, selection indicator, progress, status badge, empty/error/loading/offline state, read-only banner, dialog konfirmasi, bottom sheet, snackbar, detail sheet, contextual action bar, penjelasan izin, item transfer, ringkasan storage, baris log. Fungsi sama = perilaku dan tampilan sama.

Layout adaptif: bottom bar pada lebar compact, navigation rail/detail pane pada tablet dan foldable; dukung edge-to-edge, predictive back, rotasi.

### 20.4 Motion
Expressive spring dan shape morphing untuk perpindahan halaman, detail, grid/list, seleksi, FAB, dan progres. Tidak ada animasi dekoratif yang memperlambat kerja file. Hormati pengaturan kurangi animasi. Animasi bukan satu-satunya pembawa status.

### 20.5 Gerbang Anti "AI Slop"
Nol gradasi neon generik, blur berat, kartu berlapis tanpa hierarki, semua elemen berbentuk kapsul, bayangan dekoratif, emoji sebagai ikon, teks placeholder, ruang kosong tanpa tujuan, daftar terlalu padat untuk dipindai, gaya tombol berbeda tanpa alasan, warna status tidak konsisten, atau layout yang hanya bagus di satu ukuran.

### 20.6 Hierarki dan Status
Urutan: identitas halaman → status yang memengaruhi tindakan → kontrol utama → konten → metadata → aksi sekunder → diagnostik. Pengguna selalu tahu: profil aktif, koneksi dan sync, lokasi, kesegaran data, operasi berjalan dan hasilnya, apakah dapat dibatalkan/dilanjutkan, `READ-ONLY`/`READ-WRITE`, apakah file di cloud/cache/pin, dan apakah tindakan mengubah lokal atau remote.

Bedakan status: belum mulai, antre, menunggu koneksi, berjalan, retry, dijeda pengguna, dijeda sistem, cooldown, selesai, gagal, dibatalkan, perlu tindakan, tidak diketahui. Progres determinate bila total diketahui; dilarang persentase rekayasa. Nilai yang belum diketahui tidak ditampilkan sebagai nol. Data stale ditandai dan dapat di-refresh.

### 20.7 Dialog dan Aksi Ganda
Dialog menjelaskan objek dan jumlahnya, lokal atau remote, dapat dibatalkan atau tidak, dampak ke arsip, blokir read-only, dan alternatif aman. Label spesifik (`Pindahkan ke Sampah`, `Hapus Permanen`, `Buka Mode Tulis`), bukan `OK`. Tombol pemicu dinonaktifkan selama berjalan; respons terlambat ditangani; navigasi tidak membuat operasi ganda; timeout tidak dianggap pasti gagal.

### 20.8 State Management
MVVM dengan aliran satu arah: intent → ViewModel → `DriveGateway` → hasil → state → render. State layar berupa `sealed interface`, bukan kombinasi `isLoading/hasError/isEmpty`. Tidak ada optimistic update tanpa rollback. Pisahkan state domain, presentasi, navigasi, platform, preferensi, transfer, keamanan, dan konektivitas. Listener dan coroutine tidak menumpuk.

### 20.9 Aksesibilitas
Label untuk tiap kontrol dan ikon, urutan traversal logis, heading dan grouping, custom action, target sentuh ≥ 48 dp, kontras teks ≥ 4,5:1, dukungan font besar, status tidak hanya lewat warna, pengumuman TalkBack bermakna tanpa berulang-ulang, navigasi keyboard fisik dasar. Diperiksa lewat test semantik Compose di JVM dan review kode.

### 20.10 Bahasa
`values/strings.xml` (EN) dan `values-in/strings.xml` (ID) dengan kunci dan placeholder identik, diuji otomatis. Mencakup judul, tombol, menu, dialog, error, empty state, alasan izin, status transfer, deskripsi aksesibilitas, notifikasi, panduan OEM, About. Gunakan plural resource. Nama protokol, field, dan file tidak diterjemahkan.

---

## BAB 21. SPESIFIKASI LAYAR DAN KRITERIA PENERIMAAN

Seluruh 16 grup layar wajib ada dan berfungsi penuh dari UI (tidak ada fitur yang hanya tersedia lewat baris perintah).

### 21.1 Onboarding dan Kredensial
Input `api_id`/`api_hash` milik pengguna (`my.telegram.org`) dengan validasi, disamarkan default, dapat ditampilkan; tidak memakai clipboard otomatis; tidak dicatat. Pilihan awal: *Akun Baru* atau *Impor Arsip `teldrive v2`* (dump/CSV/JSONL atau snapshot channel indeks). Memilih impor tidak mengubah apa pun di remote. Kembali tidak menghapus input yang aman.

### 21.2 Auth Wizard
Nomor → OTP → 2FA → QR → pilih/buat **Channel Penyimpanan** dan **Channel Indeks**. Dua jenis channel dibedakan visual dan teks. Retry/cooldown sesuai data engine; QR punya masa berlaku dan refresh; sukses hanya setelah dikonfirmasi engine; gagal memilih channel tidak menghapus sesi. Dalam read-only, pembuatan channel dinonaktifkan dan hanya pemilihan channel yang ada.

### 21.3 Home dan Recent
Continue Watching, file terbaru, total ukuran arsip, jumlah file/folder, transfer aktif, status sync, koneksi, read-only, backup, dan channel. Tiap ringkasan dapat dibuka. File yang tidak dapat diakses diberi penanda.

### 21.4 Files / Drive Browser
Breadcrumb berbasis UUID, grid/list, pencarian FTS dengan debounce dan pembatalan query lama, filter `Video/Audio/Image/Document/Archive`, sort sheet deterministik, multi-select dengan contextual bar (Move, Copy, Rename, Bookmark, Pin Offline, Share Link, Buka Pemutar Eksternal, Download, Info, Trash), detail sheet (ukuran, jumlah part, channel, hash, posisi tonton), FAB expandable (Upload File, Upload Folder, Folder Baru, Catatan `.md` Baru). Paging lazy; posisi scroll dipertahankan; folder kosong dibedakan dari gagal muat; FAB tidak menutupi item; move/copy tidak membuat duplikat visual sebelum terkonfirmasi.

### 21.5 Gallery
Foto/video per tanggal (zona waktu perangkat), thumbnail bertahap dari `thumb` dokumen Telegram atau cache, **tidak mengunduh file asli hanya untuk thumbnail**; file tanpa thumbnail memakai placeholder ikon; file tanpa tanggal valid diperlakukan deterministik; cache thumbnail dibatasi.

### 21.6 Transfers
Satu antrean upload dan download: nama, arah, ukuran, selesai, kecepatan, ETA, status, waktu, bot pekerja, jumlah retry, alasan gagal, hitung mundur `FLOOD_WAIT`, detail resume bitmask; Pause/Resume/Cancel/Retry dengan semantik berbeda; retry tidak menggandakan file; progres tidak mundur tanpa penjelasan; jeda pengguna dan sistem dibedakan.

### 21.7 Backup Hub dan Exclusions
Status dan waktu terakhir, *Backup Sekarang* (konfirmasi bila besar), pilih folder (SAF/MediaStore), folder tujuan, jadwal, Wi-Fi only, charging, minimum baterai, editor glob exclusion dengan validasi dan preview. Dedupe lewat `backup_ledger`; trigger ganda tidak menjalankan ulang; kegagalan izin tidak dilaporkan sebagai kegagalan jaringan; menonaktifkan jadwal tidak menghapus histori; backup tidak pernah menghapus file sumber atau remote.

### 21.8 Previewer Media dan Dokumen
Pemutar (15.4); gambar pinch-zoom dan swipe; PDF lewat `PdfRenderer` di atas proxy file descriptor, render per halaman; teks/`.md` viewer dan editor (render native Compose, tanpa WebView) yang membedakan perubahan belum tersimpan; simpan membuat versi baru dan memindahkan versi lama ke sampah.

### 21.9 Multi-Bot Pool
Daftar bot, meter **Admin `X / 50`** dari data nyata (peringatan ≥ 48 sebelum menambah), badge `Healthy/Cooldown Xs/Revoked/Banned`, tambah token (disamarkan, konfirmasi), hapus (jelaskan auto-demote), Health Check tanpa mengubah konfigurasi, preset beserta dampaknya, slider interval/burst/paralel dengan nilai aktual, catatan informatif bila > 10 bot aktif.

### 21.10 Storage Channels
Daftar, buat, set utama (konfirmasi), ambang rollover, estimasi part diberi label estimasi, state rollover berjalan, pemulihan kegagalan, periksa jangkauan. Tidak membuat channel otomatis tanpa kebijakan yang diaktifkan pengguna.

### 21.11 Share Links
Link yang diimpor atau dikelola: label, kedaluwarsa (zona waktu jelas), status (aktif/expired/revoked), asal (impor/aplikasi), token tidak ditampilkan penuh, salin dengan feedback, cabut. Jelaskan bahwa v1.0 tidak menjalankan server publik, sehingga link lama `teldrive` tidak lagi dapat diakses orang lain.

### 21.12 Importer dan Verification Wizard
Tahapan yang terlihat: pilih sumber → cek format dan ruang → baca metadata → ringkasan rencana (konfirmasi) → import batch → rekonsiliasi jumlah → rekonsiliasi ukuran (selisih dalam byte tanpa pembulatan) → field penting → `ImportReport` → login dan cek channel → Backfill Part Sizes → Verifikasi 10 Sampel (Read-Only) → review → **Buka Mode Tulis** (hanya bila syarat 17.4 terpenuhi). Selisih nol tidak disebut bukti semua file terbaca. Angka tidak tersedia = "tidak diketahui". Kegagalan tidak pernah disamarkan.

### 21.13 Delta Sync Inspector
`last_snapshot_msg_id`, `last_delta_msg_id`, `ops_since_snapshot`, antrean outbox (pending/synced/retrying/failed), **Sync Now** (tanpa paralel ganda), **Buat Snapshot** (konfirmasi, progres), ekspor/impor `.tdsnap`, `device_id`.

### 21.14 Trash dan Offline Pins
Restore ke lokasi asal bila ada; Hapus Permanen dengan konfirmasi kuat dan daftar antrean purge yang bisa dibatalkan; pin menampilkan ukuran lokal; cache dan pin dibedakan; metadata-only dibedakan dari tersedia offline.

### 21.15 Storage Cleaner dan Permissions Center
Ukuran aktual per kategori (Media, Thumbnail, Partial, Offline, DB & Logs), slider kuota LRU, hapus granular (cache aktif aman; DB/log tidak ikut tombol generik). Status izin aktual (Media/Storage, All Files, Battery Optimization + panduan HyperOS/ColorOS/Funtouch/One UI, Notifications, Biometric), alasan sebelum membuka Settings, penolakan tidak membuat crash, fallback SAF.

### 21.16 Proxy, Settings, Security, Diagnostics
Proxy CRUD + Probe; tema; bahasa; biometrik dan auto-lock; `FLAG_SECURE`; drive sistem; `randomize-part-names`; ukuran part; `upload-threads`; read buffers; kuota cache; SNTP; `selfCheck`; Redacted Log Viewer dan ekspor; About (versi aplikasi dan komponen, `TL_LAYER`, lisensi, ABI, status 16 KB dari hasil build, pernyataan clean-room); logout.

---

## BAB 22. IZIN, MANIFEST, KEAMANAN, PRIVASI

### 22.1 Izin
`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `RUN_USER_INITIATED_JOBS`, `USE_BIOMETRIC`, `READ_MEDIA_IMAGES/VIDEO/AUDIO`, `READ_MEDIA_VISUAL_USER_SELECTED` (akses foto sebagian, Android 14+), `READ_EXTERNAL_STORAGE` (`maxSdkVersion=32`), `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=29`), `MANAGE_EXTERNAL_STORAGE`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
- Izin diminta saat fiturnya dipakai, dengan alasan, alternatif bila ditolak, dan cara mengubahnya. Jangan meminta semuanya saat onboarding.
- Izin yang ternyata tidak diperlukan pada versi Android tertentu dijelaskan dan didokumentasikan, tidak dihapus diam-diam.
- `MANAGE_EXTERNAL_STORAGE` opsional dengan fallback SAF.

### 22.2 Manifest
`android:allowBackup="false"` + `data_extraction_rules.xml`; komponen `exported` minimal dan beralasan; `ACTION_SEND`/`ACTION_SEND_MULTIPLE` (upload dari galeri/file manager, tetap meminta konfirmasi dan tunduk pada read-only); `FileProvider` dengan path sempit; tipe foreground service; `PendingIntent` immutable; intent dari luar divalidasi dan tidak boleh memicu tulis tanpa konfirmasi.

### 22.3 Network Security Config
`base-config cleartextTrafficPermitted="false"`; pengecualian hanya `127.0.0.1` dan `localhost`, tanpa wildcard; validasi TLS tidak pernah dimatikan.

### 22.4 Rahasia dan Redaksi
Rahasia: `api_hash`, nomor telepon, OTP, password 2FA, token bot, master key, passphrase, URL bertoken, material sesi, kredensial proxy, login token QR.
- Tidak masuk log, crash report, ekspor diagnostik, error dialog, screenshot test, argumen intent yang tidak perlu, atau clipboard tanpa tindakan eksplisit.
- Satu redaktor yang dapat diuji (nomor telepon, `api_hash`, pola token `\d+:[A-Za-z0-9_-]{20,}`, `auth_key`, token stream) diterapkan **sebelum** tulis ke buffer. Ekspor diagnostik memakai **allowlist** field aman, tidak hanya mengandalkan pola.
- Nama file dan path disamarkan pada level `info`.
- App lock biometrik + auto-lock; `FLAG_SECURE` dapat diaktifkan.

### 22.5 Logging dan Observability
Logger sendiri dengan ring buffer 5 MiB + rotasi 3 × 5 MiB, ID korelasi per operasi, metrik lokal (byte/detik, flood wait per bot, retry, reconnect, latensi per DC). Tidak ada pengiriman data.

### 22.6 Status Enkripsi
Tampilkan jujur "Arsip tidak terenkripsi (0%)". Tidak ada wizard passphrase enkripsi file untuk data lama. Bila impor menemukan item terenkripsi, laporkan sebagai anomali.

### 22.7 Matriks Ancaman STRIDE

| Ancaman | Contoh | Mitigasi | Bukti |
| :--- | :--- | :--- | :--- |
| Spoofing | Proxy/MITM berpura-pura DC | RSA resmi, validasi DH, nonce | test handshake palsu |
| Tampering | Delta log diubah | Hash, cek pengirim, enkripsi opsional | test tamper |
| Repudiation | Purge tak terlacak | Log operasi lokal | test event |
| Information disclosure | Token di log | Redaksi, tipe rahasia | test redaktor |
| Denial of service | Panjang raksasa, zip bomb | Batas eksplisit | test batas/fuzz |
| Elevation of privilege | Bot mendapat `add_admins` | Hak minimal, auto-demote | test rights |

`sha256` di caption hanya mendeteksi kerusakan, bukan pemalsuan; karena itu hanya akun user yang boleh menulis di channel indeks. Tambahan: anti path-traversal pada nama dari impor/sync, anti CSV formula injection pada ekspor.

---

## BAB 23. KINERJA DAN SKALABILITAS

| Operasi | Target (diukur di JVM sandbox, data sintetis; acuan, bukan janji untuk HP) |
| :--- | :--- |
| Buka DB 500k part | < 1 s |
| Halaman pertama folder 10k item | < 50 ms |
| Pencarian trigram | < 100 ms |
| Impor 500k part | < 3 menit, heap < 200 MiB |
| Kripto record layer | dicatat MB/s; optimalkan alokasi IGE (XOR per blok tanpa alokasi) |

- Tidak pernah memuat seluruh arsip ke memori: paging, lazy list/grid, key item stabil, cache terbatas, debounce pencarian.
- Tidak menyimpan bitmap resolusi penuh untuk grid; saat memori rendah turunkan cache.
- Pertimbangkan heap aplikasi Android saat memilih ukuran buffer; pakai buffer pool untuk slice 512 KiB.
- Tanpa polling agresif; gunakan event.
- Sediakan Baseline Profile buatan tangan bila berguna (tanpa mensyaratkan perangkat).
- Ukuran APK dicatat; hindari dependensi besar.

---

## BAB 24. TAKSONOMI ERROR DAN RECOVERY

Kategori: Authentication, Authorization, Network, Timeout, Rate limit/Flood wait, Storage channel, File metadata, Transfer, Import, Verification, Permission, Local storage, Cache, Drive provider, External player, Database, Internal, Unsupported format, Unknown.

Setiap pesan memuat: apa yang gagal, dampaknya, apakah data sumber aman, tindakan yang dapat dicoba, apakah retry aman, dan kode diagnostik. Stack trace hanya di detail diagnostik setelah redaksi.

Recovery: timeout → periksa status sebelum retry; token revoked → minta token baru tanpa menghapus katalog; impor terputus → staging dibuang dan diulang aman; verifikasi gagal → tetap read-only; izin ditolak → jalur alternatif; cache penuh → pembersihan granular, bukan data sumber.

---

## BAB 25. ALUR END-TO-END

**25.1 Migrasi pertama.** Pengguna membuat dump dan mencatat hash → salin ke HP → Importer → baca laporan → login → cek seluruh channel → backfill (dapat dilanjutkan) → verifikasi sampel → buka mode tulis → daftarkan bot → buat channel indeks dan snapshot pertama. Server `teldrive`/Neon baru boleh dimatikan setelah verifikasi lulus; dump disimpan sebagai arsip.

**25.2 Perangkat baru.** Login → temukan channel indeks (penanda pada `about`; konfirmasi bila kandidat > 1) → unduh snapshot lengkap terbaru → verifikasi → replay delta → tetap read-only sampai pengguna membuka mode tulis di perangkat itu.

**25.3 Upload multi-part.** Validasi mode dan ruang → rencanakan part → jadwalkan tiap part ke satu bot → slice → `sendMedia` → verifikasi → commit → outbox → event → rollover bila perlu.

**25.4 Putar video.** Player → `RangeReader` (atau URL loopback) → petakan ke part → handle identitas (refresh bila perlu) → chunk paralel → potong `skip` → kirim berurutan → batalkan saat ditutup.

**25.5 Konflik offline.** Perangkat 1 rename `A → B`, perangkat 2 pindahkan `A` ke `C`: hasil `C/B`. Keduanya rename: `(lamport, deviceId)` terbesar menang. Satu purge, satu rename: purge menang.

---

## BAB 26. PENGUJIAN TANPA PERANGKAT FISIK

### 26.1 Prinsip
Seluruh verifikasi berjalan di sandbox: JUnit (JVM), Robolectric, test Compose di atas Robolectric, Android Lint, build release, dan pemeriksaan statis APK. **Tidak ada instrumentation test, emulator, atau perangkat fisik sebagai syarat.** Aplikasi harus sudah jadi; pengguna tidak diminta menguji untuk melengkapi pekerjaan Anda. Perilaku yang secara teknis hanya dapat dibuktikan di perangkat (Keystore/StrongBox, biometrik, batasan OEM, codec, PiP) ditulis defensif dengan fallback dan dicatat `NOT VERIFIED ON DEVICE`.

### 26.2 Test Wajib per Modul
1. **tl-codegen/tl:** CRC32, round-trip string panjang 0,1,3,4,252,253,254,255,1000, `flags`/`flags2`, `Vector`, guard kedalaman/panjang, determinisme.
2. **mtproto:** AES-256-IGE, faktorisasi (`0x17ED48941A08F981 = 0x494C553B × 0x53911073`) dan kasus acak, validasi DH (komposit, `(p−1)/2` komposit, residu salah, `g_a` di luar rentang), `RSA_PAD` dengan kunci uji, tamper `msg_key`, replay, gzip > 32 MiB, batas padding, SRP, input terpecah 1 byte.
3. **client:** mock server MTProto di loopback (sisi server ditulis di test source set, memakai kunci RSA uji): handshake penuh, `bad_server_salt`, `bad_msg_notification` 16/17 dan 32/33, `FLOOD_WAIT`, migrasi DC, refresh file reference, simpan/muat sesi, gate read-only 0 byte.
4. **db:** migrasi V001→V003, FTS trigram, pagination, penyegelan (AAD salah gagal), invarian, backup.
5. **importer:** fixture sintetis `COPY`, `INSERT`, CSV, JSONL, escape, `bytea`, `\N`, UUID, encrypted, orphan, duplikat, terpotong, malformed, selisih 0 byte, fixture 500.000 part.
6. **botpool:** chaos 5 bot, auto-demote, admin 49/50 dan 50/50, revoked tanpa spam, batas 2.000 MiB.
7. **transfer:** bitmask resume, part tak seragam, rollover, tree hash, crash di setiap langkah 13.3 tanpa duplikasi, `SOURCE_CHANGED`, pause/cancel.
8. **sync:** snapshot + delta (500 op → 1–2 batch), konflik dua perangkat, tombstone, own writes, konvergensi 1.000 urutan acak.
9. **stream:** `200/206/403/404/416`, seek lintas part tak seragam (identik byte), property test alignment, pembatalan.
10. **engine/app:** redaktor, `selfCheck`, ViewModel semua layar (termasuk read-only memblokir tombol, menu, FAB, share intent, aksi notifikasi, retry lama, `DocumentsProvider`), ImportReport, admin meter, i18n parity, permission flow, semantik aksesibilitas.

### 26.3 Matriks State UI
Initial, loading, loaded, empty, partial, stale, offline, permission denied, unauthorized, rate limited, error, retry, read-only, teks panjang, angka besar, layar sempit, font besar. Yang tidak relevan dicatat alasannya.

### 26.4 Fault Injection
Putus koneksi setelah byte ke-N acak; simulasi proses mati; disk penuh; `SQLITE_BUSY`; jam meleset ±1 jam; respons terlambat setelah cancel; gzip bomb, container bersarang, panjang negatif, constructor tak dikenal; fuzz singkat pada TL reader, frame decoder, parser `COPY`, parser `Range`.

### 26.5 Asal Vektor

| Area | Sumber | Catatan |
| :--- | :--- | :--- |
| Handshake & TL | `mtproto/samples-auth_key` | Byte dari dokumentasi resmi |
| AES-256-IGE | Differential test dengan implementasi independen | Vektor IGE publik umumnya AES-128; jangan dilabeli resmi AES-256 |
| SRP | Differential test + mock verifier | Jangan klaim resmi |
| Tree hash | Dihitung independen sesuai 13.6 | Termasuk part tak selaras 16 MiB |

### 26.6 Uji Jaringan Nyata (Hanya Bila Sandbox Mengizinkan TCP ke Telegram)
- Handshake `auth_key` dan `help.getConfig` **tidak memerlukan akun**; lakukan ke Test DC sebagai bukti kompatibilitas protokol paling berharga (`initConnection` butuh `api_id`; tanpa itu cukup sampai `auth_key` terbentuk).
- Bila pengguna memberi `api_id`/`api_hash`, uji login, upload, dan download memakai akun uji Test DC sesuai dokumentasi resmi.
- Tidak pernah menyentuh akun atau channel produksi pengguna.
- Bila tidak memungkinkan, tulis `UNVERIFIED: kompatibilitas Telegram nyata` di laporan.

---

## BAB 27. BUILD, SIGNING, DAN VERIFIKASI APK

### 27.1 Perintah Verifikasi (Sesuaikan Nama Task)
```bash
./gradlew test lint
./gradlew :app:assembleRelease
```

### 27.2 Signing
Pakai keystore pengguna bila diberikan. Bila tidak, buat keystore rilis baru dengan `keytool` dan password acak, simpan di `output/signing/` **di luar pohon sumber dan di luar ZIP sumber**, serahkan ke pengguna, dan ingatkan bahwa file itu wajib disimpan agar update berikutnya dapat dipasang. Jangan menulis password ke file proyek atau log. APK debug tidak boleh disebut rilis.

### 27.3 Pemeriksaan APK (Wajib, Hasil Dicantumkan)
1. `apksigner verify --verbose --print-certs`.
2. Daftar `lib/` hanya berisi `arm64-v8a`; gagal bila ada `armeabi*`, `x86*`.
3. Setiap `.so`: semua segmen `LOAD` berperataan ≥ `0x4000` (`readelf -lW`). Bila sebuah dependensi gagal, ganti versinya.
4. `zipalign -c -P 16 -v 4 app.apk`.
5. `aapt2 dump badging`/`permissions`: `minSdk`, `targetSdk`, izin sesuai BAB 22.
6. Tidak ada `WebView`/`android.webkit` di kode aplikasi, tidak ada import Material 2, tidak ada `usesCleartextTraffic="true"`, tidak ada file `.rs`, `.java` buatan tangan, `.sql` dump, kredensial, atau database uji di sumber dan APK.
7. Periksa hasil R8: kelas yang dibutuhkan (Tink, driver SQLite, Media3, WorkManager, provider) tidak terbuang; jalankan test terhadap varian release bila memungkinkan.
8. `sha256sum` APK.

### 27.4 Keluaran Akhir
```text
output/
├── <nama-app>-<versi>-arm64-v8a.apk
├── <nama-app>-source.zip        # tanpa build/, cache, keystore
├── SHA256SUMS.txt
├── REPORT.md
└── signing/                     # hanya bila keystore dibuat agen
```

---

## BAB 28. LISENSI, CLEAN-ROOM, DAN DOKUMENTASI

- Referensi dipakai untuk memahami perilaku, susunan layar, dan pola interaksi. Dilarang menyalin kode, potongan kode, file layout, asset tanpa izin, string unik, atau struktur internal yang merupakan ekspresi kode sumber.
- Repositori tanpa `LICENSE` **bukan** berarti bebas dipakai. Kode Go/SQL `teldrive` dan kode GPL-3.0 Orion-Store tidak boleh masuk produk Apache-2.0.
- Periksa lisensi seluruh dependensi termasuk transitif; tolak GPL/AGPL. Tulis `LICENSE` dan `NOTICE` (hanya atribusi yang memang diwajibkan atau relevan, tanpa kesan endorsement).

Dokumen wajib, ringkas dan akurat: `README.md` (instalasi, ABI, izin, transfer latar, optimasi baterai, backup, SAF, biometrik, diagnostik, batasan OEM, 16 KB), `docs/SPEC.md`, `docs/PROGRESS.md`, `docs/DECISIONS.md`, `docs/ui-inventory.md`, `docs/design-system.md`, `docs/security.md`, `docs/sync-format.md`, `docs/teldrive-import.md`.

---

## BAB 29. URUTAN PENGERJAAN, DEFINITION OF DONE, LAPORAN AKHIR

### 29.1 Urutan Internal (Bukan Titik Henti)
1. Lingkungan sandbox + APK Compose kosong + verifikasi versi.
2. Audit referensi, inventaris layar, design system, keputusan awal.
3. Antarmuka antarmodul (`DriveGateway`, DTO, event, error).
4. `tl-codegen` + `tl` → `mtproto` → `client` + mock server.
5. `model` + `db` → `importer`.
6. `botpool` → `transfer` → `sync` → `stream` → `engine`.
7. `app`: tema, komponen, navigasi, 16 grup layar, platform, kerja latar, player, `DocumentsProvider`.
8. Integrasi penuh, hapus semua test double dari jalur rilis.
9. Audit keamanan, kode ramping, aksesibilitas, bahasa, lisensi.
10. Build release, pemeriksaan APK, laporan.

### 29.2 Definition of Done per Modul

| Modul | Selesai bila |
| :--- | :--- |
| `tl-codegen`, `tl` | Closure lengkap, CRC tervalidasi, deterministik |
| `mtproto` | Semua negative test keamanan lulus, tanpa I/O |
| `client` | Reconnect, migrasi, flood, refresh, write gate lulus di mock |
| `model`, `db` | Tanpa logika jaringan; migrasi, pagination, penyegelan teruji |
| `importer` | Semua format dan kasus rusak; tanpa dependensi jaringan |
| `botpool` | Siklus hidup dan chaos lulus |
| `transfer` | Pulih dari semua titik crash; budget memori dipatuhi |
| `sync` | Konvergensi dan bootstrap teruji |
| `stream` | Property test range dan alignment lulus |
| `engine` | Semua fungsi 17.1 nyata |
| `app` | Semua layar BAB 21 terhubung ke engine asli |

### 29.3 Checklist Penerimaan
- [ ] Onboarding, login (telepon, 2FA, QR, bot), dan logout.
- [ ] Impor `pg_dump`/CSV/JSONL, laporan, backfill, verifikasi, buka mode tulis.
- [ ] Browse, cari, sort, filter, grid/list, gallery, detail, bookmark, catatan.
- [ ] Upload/download multi-part resumable, multi-bot, rollover, hapus/trash/purge/copy.
- [ ] Backup otomatis dengan exclusion, share sheet.
- [ ] Streaming, pemutar internal dan eksternal, PDF, gambar, offline pin.
- [ ] Bot Pool, Channel, Share Links, Delta Sync, ekspor/impor snapshot.
- [ ] Drive sistem lewat `DocumentsProvider`.
- [ ] Cleaner, izin, proxy, tema, bahasa, app lock, diagnostik.
- [ ] Read-only default, gate 0 byte tulis, rahasia tidak bocor, cleartext global dilarang.
- [ ] Nol stub, mock, `TODO`, peringatan, WebView, Rust, Java tulisan tangan, jejak/tag AI.
- [ ] APK `arm64-v8a`, bertanda tangan, lolos 16 KB.

### 29.4 Format `REPORT.md`
1. Nama brand, `applicationId`, versi, `TL_LAYER`, `minSdk`/`targetSdk`.
2. Status tiap modul dan layar: `VERIFIED` (ada bukti), `IMPLEMENTED` (belum terverifikasi penuh), atau `BLOCKED` (alasan).
3. Perintah yang dijalankan dan hasil nyatanya: test, lint, build, pemeriksaan APK, ukuran, SHA-256.
4. Daftar `UNVERIFIED`, terutama kompatibilitas Telegram nyata dan perilaku khusus perangkat.
5. Batasan yang diketahui dan keputusan penting.
6. Panduan aman pengguna: instal → impor → login → backfill → verifikasi → baru buka mode tulis.

Fitur yang secara teknis tidak dapat diselesaikan tidak boleh disimulasikan: jelaskan batasan, dampak, alternatif aman, dan tandai `BLOCKED`.

---

## PERINTAH PENUTUP
Mulai sekarang. Simpan spesifikasi ini ke `docs/SPEC.md`, siapkan lingkungan, lalu tulis seluruh aplikasi langsung di workspace sampai APK `arm64-v8a` jadi dan seluruh pemeriksaan BAB 27 dijalankan. Jangan berhenti pada rencana, kerangka, atau satu modul. Laporkan hasil hanya berdasarkan bukti yang benar-benar Anda peroleh.


---

## EXTENSION SUMMARY (`V005__extensions_and_lww`)

- **Per-Field-Group LWW:** `files` tracks independent Lamport clocks and device IDs for `meta`, `status`, `bookmark`, and `view` groups (`V005__extensions_and_lww`, preserving immutable `V004__session_env_isolation`).
- **Dynamic `part_no` Normalization:** `TeldriveImporter` detects `0`-based vs `1`-based `part_no` per file and normalizes to `1..N`, logging results in `ImportReport.partNumberingDetected` and `zeroBasedPartFilesNormalized`.
- **9 Feature Extensions:** Multi-Account Telegram isolation (`accounts_registry.db`, `accounts/<id>/`), read-only `ChannelScanner`, pure-Kotlin multi-segment HTTP/HTTPS downloader (`:core:downloader-http`), tracker-only pure-Kotlin BitTorrent downloader (`:core:downloader-bt`, DHT disabled), opt-in `TDE1`/`TDKB` encryption for new files only, `AutoFolderTemplate` + MIME auto-sorting, pure-Kotlin Office/ODF/EPUB `CoverExtractor`, encrypted `VLCF` config export/import (excluding secrets), and basic Android TV D-pad focus support.
