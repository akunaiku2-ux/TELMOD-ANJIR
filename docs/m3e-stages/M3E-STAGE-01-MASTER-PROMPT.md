# M3E Stage 1 — Master Prompt (Rekonstruksi Jujur)

> **Catatan Transparansi Penting:** Byte asli prompt `<<<VAULTLINE_M3E_STAGE_01_PROMPT_BEGIN>>> ... <<<VAULTLINE_M3E_STAGE_01_PROMPT_END>>>` terpotong/hilang selama context compaction sesi panjang. Dokumen ini **bukan** salinan byte-for-byte — ini adalah **rekonstruksi jujur** atas ruang lingkup, larangan, dan target yang diminta pada Stage 1 berdasarkan ringkasan sesi yang tersisa dan bukti screenshot `20.53`.

## Ringkasan Ruang Lingkup Stage 1
1. Audit menyeluruh kode UI (`app/src/main/java/com/example/ui/**`, `music/**`, `MainActivity.kt`, resource XML) + 6 screenshot perangkat nyata `20.53` (`Berkas`, `Pengaturan & Keamanan`, `Beranda`, `Chat`, `Pusat Kontrol`, `Musik`).
2. Perbaikan penuh Stage 1 (tanpa mengerjakan Stage 2):
   - Tipografi & stabilitas angka (`Formatters.formatPercent` konsisten 1 desimal untuk nilai tengah, tetap `0%` / `100%` / `<0,1%`).
   - Proporsi kartu, baris, chip, filter segmented, dan wrapper ikon.
   - Penyatuan gutter horizontal layar daftar ke `16.dp`.
   - Tangga tonal AMOLED yang lebih terbaca + hapus scrim bawah `36.dp` yang meredupkan UI.
   - Penghapusan clipping kiri teks & elipsis di `Mix lagu` (`MusicCarouselCard`) + kontras badge Play.
   - Reclaim chrome atas di `ChatScreen`, pill search bar, label sinkron ringkas tanpa terpotong, eliminasi avatar terpotong di bawah kartu gate, pembesaran bukaan `VaultIcons.Unlock` untuk mengganti `Icons.Outlined.LockOpen`.
   - Penyesuaian warna badge tonal ikon di `ToolsHubScreen` dan proporsi distribusi bar di `HomeScreen`.
   - Pemastian target sentuh minimal `48.dp` di kontrol yang teridentifikasi `< 48.dp` (`MainActivity.kt`, `ChatMediaUi.kt`, `ChatScreen.kt`, `MusicPlayerSheet.kt`).
   - Menjaga paritas string EN/ID `100%` (1491/1491), `testTag`, token `ExpressiveRadii` terkunci, `AGENTS.md` §1–5 header lisensi Apache-2.0 + catatan santai bahasa Indonesia, dan tidak menyentuh `core/*`, `signingConfigs`, atau `metadata.json`.
3. Penguncian proses:
   - **No-test / no-build lock** selama audit & implementasi.
   - **Satu batch Gradle lokal terkonsolidasi** (`:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`) di akhir setelah seluruh perbaikan selesai dan ditinjau statis.
   - **Stage 2 tetap `NOT_STARTED`** (hanya dicatat sebagai bookmark di tracker).
