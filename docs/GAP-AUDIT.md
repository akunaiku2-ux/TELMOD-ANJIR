# Matriks Audit Gap Paritas (`teldrive v2.0.21` + `Mahmud0808/TeleDrive` vs Vaultline)

Audit dilakukan secara clean-room terhadap:
- `/tmp/refs/teldrive-v2` (tag `2.0.21`, commit `4c8c4da`) — tanpa file `LICENSE`, hanya perilaku, arsitektur, dan aturan edge case yang dipelajari; **nol** kode/SQL disalin.
- `/tmp/refs/teledrive-mahmud` (commit `db0e35a`) — acuan perilaku UI/UX & arsitektur native Android secara clean-room.

Status kode Vaultline saat audit ini: `TODO`/`FIXME`/empty `onClick = {}`/`WebView`/Material 2 = **0 temuan**.

---

## 1. SUDAH ADA & LENGKAP (Jangan Dirusak)

| Domain / Fitur | Sumber Acuan | Bukti di Workspace |
| :--- | :--- | :--- |
| Level-1 MTProto 2.0 (TL Layer 237, AES-256-IGE, SRP-6a, DH 40-round Miller-Rabin, RSA DER bounds, gzip cap, `bad_msg` 16/17/32/33, DC migration) | Proyek Vaultline | `core/tl/`, `core/mtproto/`, `core/client/` (lulus `MtprotoAuditRegressionTest`, `ClientAuditRegressionTest`) |
| `WriteGate` fail-closed & Read-Only default arsip impor | `SPEC.md` | `core/client/.../WriteGate.kt`, `DriveEngine.kt:1842-1852` |
| Multi-bot pool, `TokenBucket` (`rateIntervalMs`/`rateBurst`), EWMA latency, `maxParallel`, batas 50 admin, batas `<= 2.000 MiB`/part | `teldrive v2.0.21` | `core/botpool/src/main/kotlin/vaultline/botpool/BotPoolScheduler.kt:20-142` |
| Auto-demote admin saat hapus bot + antrean `pending_admin_revokes` | `teldrive v2.0.21` | `TelegramOperations.kt:481`, `DriveEngine.kt:1601` |
| `botHealthCheck` (deteksi `ACCESS_TOKEN_INVALID`/`ACCESS_TOKEN_EXPIRED`/`USER_DEACTIVATED`/`USER_DEACTIVATED_BAN`, redaksi error) | `teldrive v2.0.21` | `TelegramOperations.kt:418-480`, `DriveEngine.kt:1617-1630` |
| `randomizeNames`, rollover `500.000` part, `SliceBitmask` resume, `FILE_REFERENCE` refresh, `BLAKE3` 16 MiB tree hash | `teldrive v2.0.21` | `TransferCore.kt:17-105`, `Blake3Tree.kt:16-45`, `TelegramOperations.kt:560-575,921` |
| Importer `pg_dump` `teldrive v2.0.21` & impor langsung PostgreSQL/Neon TLS (read-only, tanpa simpan URI) + normalisasi `part_no` 0-based ke `1..N` | `teldrive v2.0.21` | `core/importer/`, `DriveEngine.kt:1695-1752` |
| Pengurutan nama natural (`ep2.mkv` < `ep10.mkv`) & rollup ukuran folder rekursif (file sampah dikecualikan) | `teldrive v2.0.21` (`000009`, `000011`) | `NaturalNameComparator.kt`, `VaultDatabase.kt:418-489`, `NaturalSortAndFolderRollupTest.kt` |
| `LoopbackRangeServer` HTTP `200/206/416`, `ETag` kuat, `If-Range`, TTL geser, `Content-Length` 64-bit (> 2.14 GiB) | `teldrive` + `Mahmud` | `core/stream/src/main/kotlin/vaultline/stream/RangeStreaming.kt`, `RangeStreamingTest.kt` |
| `StreamingService` (`dataSync` FGS, auto-stop idle 5 menit, `onTimeout` Android 15) | `Mahmud0808/TeleDrive` | `app/src/main/java/com/example/platform/StreamingService.kt`, `MainActivity.kt:557,1000` |
| `VaultlineDocumentsProvider` (browse, search, recent, `isChildDocument` depth 64, read-only write guard, `onRead` live ke `DriveEngine.readFileRange`) | `Mahmud0808/TeleDrive` | `app/src/main/java/com/example/platform/VaultlineDocumentsProvider.kt:190-214` |
| `InAppMediaPlayer` (portrait-first, landscape toggle, gestur volume/brightness/double-tap/long-press 2x, speed, audio/sub track + SAF, PiP, `MediaSession`, fallback software/eksternal) | `Mahmud0808/TeleDrive` | `app/src/main/java/com/example/ui/viewers/InAppMediaPlayer.kt:149-380` |
| `InAppImageViewer` (HorizontalPager, pinch 1x-5x, double-tap spring, pan clamped, rotasi 90°, bookmark/pin/save/share) | `Mahmud0808/TeleDrive` | `app/src/main/java/com/example/ui/viewers/InAppImageViewer.kt:102-491` |
| `InAppPdfViewer` (Mutex single-page, vertical/pager, zoom container, rotasi 90° dengan tukar `aspectRatio` + `BoxWithConstraints`) | `Mahmud0808/TeleDrive` | `app/src/main/java/com/example/ui/viewers/InAppPdfViewer.kt:752-805` |
| `InAppTextViewer` (512 KiB chunk aman batas UTF-8 multi-byte, RFC-4180 CSV/TSV parser, Edit/Preview `.md`) | `Mahmud0808/TeleDrive` | `app/src/main/java/com/example/ui/viewers/InAppTextViewer.kt:109-425` |
| `InAppArchiveAndDocPreview` (cover extractor Office/EPUB, pohon folder bertingkat + agregasi byte + natural sort + touch target 48dp) | `Mahmud0808/TeleDrive` | `app/src/main/java/com/example/ui/viewers/InAppArchiveAndDocPreview.kt:80-360` |
| Gallery terpaginasi (`GALLERY_PAGE_SIZE = 120`), header per tanggal, kontrol 2/3/4 kolom, toggle Grid/List | `Mahmud0808/TeleDrive` | `app/src/main/java/com/example/ui/screens/GalleryScreen.kt:93-140` |
| Multi-Akun terisolasi, Channel Scanner, HTTP multi-segmen & BitTorrent pure-Kotlin (tracker-only), `TDE1`/`TDKB`/`VLCF` opt-in | Proyek Vaultline | `AccountEngineManager.kt`, `ChannelScanner.kt`, `core/downloader-*`, `Tde1Crypto.kt` |
| SNTP clock skew check, Proxy CRUD + `ProxyProbe`, `FLAG_SECURE`, `BiometricPrompt`, `TransferService` (`PAUSE/RESUME/CANCEL`), intent `SEND`/`magnet:`/`.torrent`, EN/ID 100% parity | `Mahmud0808/TeleDrive` | `DriveEngine.kt:1927,2108`, `MainActivity.kt`, `TransferService.kt`, `StringsParityTest` |

---

## 2. ADA TAPI PARSIAL / KURANG PRESISI / ADA BUG (Diperbaiki di Tahap 3)

| ID | Gap Ditemukan | Bukti Perbaikan di Workspace | Status |
| :--- | :--- | :--- | :--- |
| G-01 | `settings.parallelFiles` (`1..6`) sebelumnya tidak membatasi antrean paralel `launchTransferJob` | `DriveEngine.kt:479,1305,1308,1345` menambahkan `transferWaitQueue` + `transferDispatchLock` sesuai `settings.parallelFiles.coerceIn(1, 6)` | `SELESAI` |
| G-02 | `settings.uploadThreads` (`1..16`) sebelumnya belum memparalelkan RPC `uploadSaveFilePart` | `EnginePolicies.kt:24-30`, `TelegramOperations.kt:589` memparalelkan unggahan part dalam batch `clampUploadThreads(settings.uploadThreads)` sambil menjaga baca stream & hash tetap sekuensial | `SELESAI` |
| G-03 | `settings.bufferBudgetMib` sebelumnya tidak dipakai di `ByteBudget` upload | `EnginePolicies.kt:32`, `TelegramOperations.kt:588` memakai `ByteBudget(clampBufferBudgetBytes(settings.bufferBudgetMib))` (`16..256 MiB`) | `SELESAI` |
| G-04 | `TrashPurgeWorker` belum dijadwalkan untuk menguras `pending_tg_deletes` | `BackgroundWorkers.kt:35`, `DriveEngine.kt:299,1971` (`drainPendingDeletes()`, periodik 6 jam, skip saat `readOnlyMode`) | `SELESAI` |
| G-05 | `BackupScheduleWorker` belum mengevaluasi baterai aktual & syarat aturan aktif | `BackgroundWorkers.kt:13,54-55` membaca `BatteryManager.BATTERY_PROPERTY_CAPACITY` + status charging untuk mengevaluasi aturan aktif | `SELESAI` |

---

## 3. BELUM ADA & LAYAK DIADAPTASI

| ID | Fitur | Sumber Acuan | Status |
| :--- | :--- | :--- | :--- |
| A-01 | `ProxyFailover` (rotasi deterministik ke proxy tersimpan berikutnya) | `Mahmud0808/TeleDrive` (`core/proxy/ProxyFailover.kt`) | `SELESAI` — `EnginePolicies.kt:14`, `DriveEngine.kt:298,1961`, `GapAuditFixesTest.kt` |
| A-02 | Pembaruan `docs/GAP-AUDIT.md` & `output/REPORT.md` dengan bukti verifikasi terbaru | `SPEC.md` + Master Prompt | `SELESAI` (direktori sementara `/tmp/refs/` telah dihapus) |

---

## 4. SENGAJA DIKECUALIKAN (Dilarang Diimplementasikan)

- Server PostgreSQL / Neon DB permanen, `RiverPro`, `pg_advisory_lock`, `LISTEN/NOTIFY` (Vaultline 100% serverless; impor PostgreSQL hanya koneksi sekali pakai read-only atas permintaan eksplisit pengguna).
- Server web publik HTTP multi-user dan share link publik jarak jauh (tidak mungkin di klien Android tanpa server).
- Enkripsi isi file `scrypt`/`XSalsa20-Poly1305` milik `teldrive` (berkas hasil impor tetap tidak terenkripsi; hanya `TDE1`/`TDKB` opt-in untuk unggahan baru yang tersedia).
- TDLib C++/JNI, `media3-decoder-ffmpeg` C++ (berpotensi melanggar kebijakan 100% Kotlin & kompleksitas native 16 KB; fallback pemutar eksternal VLC/MX Player/mpv tetap disediakan).
- Kode Desktop/Windows dan `WebView`.
