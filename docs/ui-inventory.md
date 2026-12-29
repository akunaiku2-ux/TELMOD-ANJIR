# Inventaris Antarmuka Vaultline

Seluruh layar dibangun dengan Jetpack Compose dan Material 3 secara clean-room, memakai navigasi adaptif (`DockedBottomNavBar` untuk layar sempit, `NavigationRail` untuk layar lebar).

| Destinasi (`AppDestination`) | File Layar | Tujuan Utama | Mode Read-Only |
| :--- | :--- | :--- | :--- |
| `HOME` | `HomeScreen.kt` | Ringkasan penyimpanan, lanjut tonton, berkas terbaru | Hanya baca dan putar |
| `FILES` | `FilesScreen.kt` | Penjelajah folder/breadcrumb, pencarian FTS5 trigram, bookmark, offline pin, filter dan urut | Aksi tulis, rename, pindah, hapus dikunci |
| `GALLERY` | `GalleryScreen.kt` | Grid foto/video terpaginasi (`GALLERY_PAGE_SIZE = 120`), kontrol ukuran grid dan filter | Hanya lihat dan putar |
| `TRANSFERS` | `TransfersScreen.kt` | Antrean upload/download Telegram 512 KiB, HTTP multi-segmen, BitTorrent (tracker-only) | Upload baru diblokir |
| `TOOLS` | `ToolsHubScreen.kt` | Pusat akses fitur pendukung (akun, impor, bot, channel, sinkronisasi, backup, sistem) | Navigasi tetap terbuka |
| `AUTH` | `AuthScreen.kt` | API ID/Hash, login OTP, 2FA SRP-6a, login QR, status sesi | Tetap tersedia |
| `IMPORTER` | `ImporterScreen.kt` | Impor langsung PostgreSQL/Neon TLS (read-only) dan dump `pg_dump`/JSONL, rekonsiliasi byte, backfill ukuran, verifikasi sampel | Gerbang utama membuka mode tulis |
| `BOTS` | `BotsAndChannelsScreens.kt` | Pool multi-bot, batas 50 admin, auto-demote, metrik flood wait | Registrasi dan promosi dikunci |
| `CHANNELS` | `BotsAndChannelsScreens.kt` | Daftar channel penyimpanan, channel utama, ambang rollover, pemindai channel | Pembuatan dan ubah channel dikunci |
| `SHARES` | `SyncBackupTrashScreens.kt` | Tautan berbagi impor/lokal (label, kedaluwarsa, status, cabut) | Pencabutan dikunci |
| `SYNC` | `SyncBackupTrashScreens.kt` | Inspektor Delta Sync (`#td-snap-v1`/`#td-delta-v1`), outbox, ekspor/impor `.tdsnap` | Pengiriman snapshot/delta dikunci |
| `BACKUP` | `SyncBackupTrashScreens.kt` | Aturan backup lokal, pengecualian glob, template folder otomatis | Penambahan/ubah aturan dikunci |
| `TRASH` | `SyncBackupTrashScreens.kt` | Daftar sampah, pulihkan, hapus permanen dengan konfirmasi dan antrean purge | Aksi restore/purge dikunci |
| `CLEANER` | `CleanerSettingsDiagnosticsScreens.kt` | Ukuran cache per kategori (Media, Thumbnail, Docs, Partial, Offline, DB/Logs), kuota LRU | Pembersihan cache lokal tetap aman |
| `PROXIES` | `CleanerSettingsDiagnosticsScreens.kt` | CRUD proxy SOCKS5/HTTP/MTProxy dan probe konektivitas | Tetap tersedia |
| `SETTINGS` | `CleanerSettingsDiagnosticsScreens.kt` | Tema matte, warna dinamis, AMOLED, bahasa EN/ID, kunci biometrik, `FLAG_SECURE`, DocumentsProvider | Tetap tersedia |
| `DIAGNOSTICS` | `CleanerSettingsDiagnosticsScreens.kt` | `selfCheck`, log teredaksi, ekspor laporan allowlist, informasi versi/ABI/lisensi | Tetap tersedia |
| `NOTE_EDITOR` | `ExtensionsScreens.kt` | Editor catatan Markdown lokal dan arsip | Penyimpanan ke Telegram dikunci |
| `ACCOUNTS` | `ExtensionsScreens.kt` | Manajemen multi-akun Telegram terisolasi | Tetap tersedia |
| `ENCRYPTION` | `ExtensionsScreens.kt` | Kunci opt-in `TDE1`, backup kunci `TDKB`, ekspor/impor konfigurasi `VLCF` | Tidak menyentuh arsip lama |

## Penampil Internal (`app/src/main/java/com/example/ui/viewers/`)

| Komponen | Cakupan Format | Catatan Perilaku |
| :--- | :--- | :--- |
| `InAppMediaPlayer.kt` | Video dan audio (`Media3 ExoPlayer`) | Mendukung streaming loopback HTTP `Range`, `ETag`/`If-Range`, PiP, simpan posisi tonton (> 0 ms), fallback pemutar eksternal lewat `StreamingService` |
| `InAppImageViewer.kt` | JPEG, PNG, WebP, GIF, dll. | Zoom dan pan mulus, simpan ke galeri, bagikan, buka eksternal |
| `InAppPdfViewer.kt` | PDF (`PdfRenderer`) | Render terkunci `Mutex`, mode vertikal/pager, zoom container, rotasi 90 derajat dengan rasio aspek ditukar otomatis |
| `InAppTextViewer.kt` | Teks, kode, Markdown, CSV/TSV | Pemuatan bertahap 512 KiB aman batas karakter UTF-8 multi-byte, parser CSV/TSV RFC-4180, pencarian lokal, edit Markdown |
| `InAppArchiveAndDocPreview.kt` | Arsip dan dokumen kantor | Pratinjau metadata, ekstraksi cover aman (anti zip-bomb), simpan lokal dan buka eksternal |
