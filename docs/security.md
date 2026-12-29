# Keamanan dan Batasan Vaultline

> **Peringatan jujur:** **Telegram bukan layanan backup bergaransi.** Kebijakan retensi, batas ukuran, dan tindakan moderasi akun berada di luar kendali Vaultline. Simpan salinan kedua untuk data yang tidak tergantikan.

## 1. Penyimpanan Rahasia dan Kredensial
- Seluruh rahasia lokal (`auth_key`, sesi Telegram, token bot, kredensial proxy, kunci enkripsi konten `TDE1`) dienkripsi memakai Google Tink `XChaCha20Poly1305` dengan master key 256-bit yang dibungkus Android Keystore AES-GCM (StrongBox jika tersedia).
- `android:allowBackup="false"` aktif agar rahasia dan katalog tidak ikut tersalin otomatis ke cloud backup Android.
- **Redaksi log:** Nomor telepon, `api_hash`, token bot, `auth_key`, token stream lokal, dan URI PostgreSQL (`postgresql://` / `postgres://`) disamarkan sebelum masuk buffer log. Ekspor diagnostik hanya menyertakan field pada allowlist.

## 2. Mode Aman (Read-Only Default)
- Setelah impor arsip, `read_only_mode` aktif secara bawaan.
- `WriteGate` memeriksa constructor TL (termasuk pembungkus `invokeWithLayer` dan `initConnection`) dan menolak operasi yang tidak dikenal (fail-closed) selama mode baca aktif.
- Membuka mode tulis membutuhkan frasa konfirmasi eksplisit serta verifikasi sampel yang lulus dalam 7 hari terakhir.

## 3. Jaringan, Streaming, dan Impor PostgreSQL
- `network_security_config` melarang trafik cleartext secara global (`cleartextTrafficPermitted="false"`), dengan pengecualian sempit hanya untuk `127.0.0.1` dan `localhost` guna melayani `LoopbackRangeServer`.
- Validasi sertifikat TLS tidak pernah dimatikan. Impor langsung PostgreSQL/Neon berjalan sekali pakai (read-only) melalui TLS; connection string tidak pernah ditulis ke disk, DataStore, SQLite, atau log, dan `CharArray` password dinolkan pada blok `finally`.
- Server loopback memverifikasi token acak per sesi (dengan perpanjangan TTL geser selama pembacaan aktif), mengirimkan header `ETag` kuat, dan menghormati `If-Range`.
- `StreamingService` menjaga server loopback tetap hidup saat pemutar eksternal (VLC, MX Player, mpv) memutar stream, lalu berhenti otomatis setelah 5 menit tanpa aktivitas.

## 4. Enkripsi File Opt-In (`TDE1` / `TDKB` / `VLCF`)
- Arsip lama hasil impor `teldrive` tetap tidak terenkripsi (`is_encrypted = 0`).
- Enkripsi `TDE1` (frame AES-256-GCM 1 MiB dengan seek O(1)) hanya berlaku untuk unggahan baru yang dipilih pengguna.
- Backup kunci `TDKB` memakai `PBKDF2-HMAC-SHA256` (10.000 sampai 10.000.000 iterasi, bawaan 600.000).
- Ekspor konfigurasi `VLCF` sengaja mengecualikan `api_hash`, `auth_key`, token bot, dan rahasia proxy.

## 5. Versi SQLite Bundled
- Driver `androidx.sqlite:sqlite-bundled` yang terpasang melaporkan `sqlite_version() = 3.50.1` (di bawah target aspirasional 3.54.1 pada spesifikasi awal), mendukung tabel `STRICT`, mode WAL, dan FTS5 `tokenize='trigram'`.
- Kedua pustaka native yang dikemas (`libsqliteJni.so` dan `libandroidx.graphics.path.so`) telah lolos perataan halaman ELF 16 KB (`0x4000`) dan `zipalign -c -P 16`.
- Akses SQLite dilakukan lewat kueri terparameterisasi; tidak ada penggabungan string SQL mentah dari input pengguna.

## 6. Batasan di Luar Cakupan
- Perangkat yang di-root atau terinfeksi malware.
- Pembatasan atau pemblokiran akun oleh Telegram.
- Serangan pihak ketiga terhadap link publik eksternal lama milik server `teldrive` (Vaultline tidak menjalankan server publik).
