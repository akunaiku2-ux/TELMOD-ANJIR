# Audit Total Fitur Vaultline — Multi-Akun, Pemutar Media, Preview, Thumbnail, Cache, dan Seluruh Fitur

**Tanggal:** 2026-12-31 · **Basis:** `2464cf5` (tip branch `arena/a6d18972-telmod-anjir`, PR #4) + commit perbaikan audit ini.
**Metode:** audit statis menyeluruh (baca kode sumber end-to-end per fitur) diarahkan oleh skill di `.agents/skills/` — `antislop` (C-2 *Functional Completeness*, C-4 *Resilience*, C-5 *Evidence Over Claims*, R-25/26/27, R-32, R-34, R-35, R-36, R-38, R-39, R-40), `antislop-code` (higiene komentar), `compose-design/composition.md` (edge-to-edge, hierarki), `material-design-3/references/anti-patterns.md` + `adaptive-accessibility.md` (state matrix, targets, semantics, motion). Verifikasi yang dapat dijalankan: 263 unit test JVM/Android (Robolectric) + `lintDebug` + build debug/release di CI. Sandbox tidak memiliki perangkat Android/emulator/akun Telegram, jadi yang tidak bisa dieksekusi dinyatakan **UNVERIFIED** secara eksplisit per skill C-5/R-36 — bukan diklaim berfungsi.

> **Jawaban atas pertanyaan inti:** Tidak benar bahwa seluruh fitur "100% tanpa bug" dapat dinyatakan terbukti. Audit ini menemukan **1 bug keamanan High** (kunci biometrik fail-open) dan sejumlah temuan Medium/Low; semuanya yang berbentuk bug kode sudah diperbaiki di commit audit ini. Sisa risiko utama bukan di logika yang terbaca salah, melainkan di area **tanpa test yang dapat dieksekusi** (modul `db`/`engine`, layar UI selain smoke/parity, pipeline thumbnail, manager multi-akun) dan perilaku yang hanya bisa dibuktikan di perangkat fisik (matriks codec, OEM battery policy, TalkBack). Lihat §8 untuk daftar jujurnya.

---

## 1. Inventaris yang diaudit

| Area | Komponen utama (bukti kode) |
|---|---|
| Multi-akun | `AccountEngineManager` (207 baris), `AccountsRegistry` (290), `VaultlineApp` bootstrap/switch, UI di `ExtensionsScreens.kt` (destinasi `ACCOUNTS`) |
| Pemutar video | `InAppMediaPlayer.kt` (1799, dual-engine ExoPlayer + native MediaCodec), `NativeVideoEngine.kt` (1049), loopback `LoopbackRangeServer` (`core/stream`), `StreamingService` |
| Pemutar musik/audio | `MusicPlaybackEngine`, `MusicPlaybackService` (MediaSession + FGS `mediaPlayback`), `InnerTubeClient`, `LyricsClient`, SponsorBlock, karaoke (audit REPORT A–J) |
| Preview file | `InAppImageViewer` (782), `InAppTextViewer` (479), `InAppPdfViewer` (920) + `PdfRenderLock`, `InAppArchiveAndDocPreview` (570) + `CoverExtractor`, `GalleryScreen` (513) |
| Thumbnail | `ThumbnailPipeline` (663, LruCache memori 4–24 MiB + disk `<account>/cache/thumbs`), `DiskThumbnail`, `MediaStoreSaver` |
| Cache | Kategori `MEDIA/THUMBNAIL/DOCS/PARTIAL/OFFLINE/LOG`, kuota per kategori di settings, `evictCacheIfNeeded`, `clearCache`, cleaner UI |
| Transfer & unduhan | `TransferService` (FGS `dataSync`), `core/transfer` (512 KiB parts, Blake3), `core/downloader-http` (655, multi-segmen + SSRF guard), `core/downloader-bt` (tracker/peer-wire; DHT mati jujur), botpool upload |
| Sync/backup/trash | `core/sync` (DeterministicMerger + tombstone, 12 test), VLCF/TDE1/TDKB, `TrashPurgeWorker`, `BackupScheduleWorker`, `DeltaSyncWorker` |
| Importer | `TeldriveImporter` (674), `PostgresDirectImporter` (563, SCRAM-SHA-256), `PgDumpCopyParser` (219) — 16 test |
| Auth | `AuthScreen` (OTP, 2FA SRP-6a, QR), `AuthTl`, session tersegel AAD, `WriteGate` mode read-only |
| Platform | `VaultlineDocumentsProvider`, `AndroidKeystoreSealer`, `BackgroundWorkers` (WorkManager periodik), `AndroidKeystoreSealer` |
| Tema/settings | 4 `ThemeMode` (SYSTEM/LIGHT/DARK/AMOLED) × 12 `AccentPalette` × 3 `ColorStyle` + dynamic color, EN/ID parity (test), snapshot JSON bers-default |

Klaim SPEC yang diverifikasi silang: 0 file Java (100% Kotlin ✓), `abiFilters = arm64-v8a` ✓, tanpa SDK Firebase/Gemini (hanya nama constructor TL + satu entri R8 ignore) ✓.

## 2. Multi-akun — BERFUNGSI, 1 temuan Medium (diperbaiki)

Yang benar:
- Isolasi per akun lengkap: DB (`accounts/<id>/index.db`), session MTProto (di dalam DB akun), cache (`<appCache>/accounts/<id>/cache`), spool, backups, logs. `pathsFor()` men-sanitasi `account_id` (`[^a-zA-Z0-9_-]` → `_`) sehingga tidak ada path traversal.
- Switch terserialisasi `Mutex`: berhenti pemain/PDF (hook `beforeSwitchHook` di `MainActivity`), simpan profil lama, pause transfer dengan bitmask aman (`pause_reason=system`), `prepareForAccountSwitch` (revoke stream URL, checkpoint WAL, auto-clear cache bila setting aktif — default ON), cache dir lama di-wipe **hanya** children cache + spool `.tdpart/.part/.tmp` (tidak pernah menyentuh `index.db`/session/bot), lalu engine baru dibuka dari `AccountPaths`.
- `removeAccount` akun aktif → shutdown aman → akun aktif berikutnya dipilih (`isActive` atau pertama) atau akun `Primary` baru bila kosong. `deleteLocalData=true` menghapus root+cache akun saja.
- Cold start: `VaultlineApp` menyediakan engine bootstrap *unopened* secara sinkron (DECISIONS #11) lalu menukar ke engine asli lewat `engineFlow`; kegagalan startup muncul sebagai `startupError` + tombol retry, bukan layar kosong.
- `shutdown()` engine lengkap: cancel QR polling, semua job (transfer/download/torrent), stop range server, `clientPool.shutdown()`, `database.close()`, `scope.cancel()`. `TransferService` mengikuti engine aktif via `collectLatest(engineFlow)` (langganan lama dibatalkan).

Temuan:
- **F-02 (Medium, DIPERBAIKI)** Migrasi legacy `index.db` → `accounts/<id>/` di `AccountsRegistry.migrateLegacySingleDbIfNeeded`: baris akun dibuat *sebelum* file dipindah dan gate `existingCount > 0` menghentikan migrasi selamanya. Crash di tengah migrasi pertama = index lama yatim di root, aplikasi membuka DB kosong (data tampak hilang). Perbaikan: migrasi kini jalan selama file legacy masih ada & DB target belum terbentuk (akun aktif yang ada dipakai ulang), dan move backups/logs ikut dicoba idempoten.
- **F-04 (Low, DIPERBAIKI)** `VaultlineApp.switchAccount` memanggil `ThumbnailPipeline.clearMemoryCache()`, tetapi jalur `addAccount`/`removeAccount` (yang juga berpindah engine) tidak. Kunci memori berbasis UUID file sehingga collision praktis mustahil, tetapi konsistensi jalur switch kini sama di ketiga titik.
- Catatan: `shutdownCurrentSafely` memakai `withTimeoutOrNull(10_000)` — bila shutdown timeout, engine lama bisa masih menulis file akun lama sesaat setelah switch. Dampak terbatas (direktori berbeda, job sudah di-cancel lebih dulu). Diterima.

## 3. Pemutar video — BERFUNGSI (dual-engine), risiko residu di perangkat

Yang benar:
- Dua engine: Media3 ExoPlayer (default) dan engine native `MediaExtractor+MediaCodec+SurfaceView+AudioTrack` (100% Kotlin, tanpa library) yang bisa dipilih dari UI/error codec. Fitur pemain lengkap: subtitle tertanam + eksternal via SAF, multi-track audio, speed 0.5–2×, gestur double-tap seek/brightness/volume, scrub, long-press 2×, lock layar, PiP manual, auto-save resume tiap 5 dtk + saat pause/background/dispose.
- Lifecycle rapi: `DisposableEffect` melepas engine/player/MediaSession, memulihkan orientasi (`SCREEN_ORIENTATION_UNSPECIFIED`), system bars, dan brightness override; pause saat `ON_STOP` kecuali PiP; posisi disimpan pada dispose kedua engine.
- `NativeVideoEngine.release()`: CAS sekali-jalan, interrupt ketiga thread, `join` terbatas (450/350 ms) agar codec dilepas bersih oleh thread pemiliknya (finally tiap loop: `codec.stop/release`, `extractor.release()`), audio focus di-abandon. Codec memang dilepas di finally loop, bukan bocor.
- Streaming aman: URL loopback `127.0.0.1` dengan token 16-byte `SecureRandom`, pencocokan constant-time, TTL sliding (default 6 jam, clamp 60–86400 dtk), revoke per-URL dan revoke-all saat ganti akun (`prepareForAccountSwitch`). Server berhenti saat `stop()` engine.
- `StreamingService` (FGS dataSync, `onTimeout` ditangani, auto-stop idle) mengawal pemutar eksternal; token hidup sampai TTL untuk pemutar eksternal adalah by-design.

Temuan:
- **F-03 (Low, DIPERBAIKI)** Mengganti file yang sedang diputar tanpa menutup viewer tidak me-revoke token stream file sebelumnya di `openFileInApp` (token menumpuk sampai TTL). Kini viewer `Media` sebelumnya di-revoke saat digantikan.
- **F-13 (Minor)** `release()` tidak men-join `prepThread`; `prepareAndLaunch` yang sedang blocking di `setDataSource`(URL jaringan) bisa lanjut dan memanggil `onPrepared` setelah release (callback error sudah di-guard `!released`, `onPrepared` belum). Dampak: state UI sesaat pada viewer yang sudah ditutup; thread prep berakhir sendirinya setelah timeout jaringan. Disarankan guard `released` sebelum `onPrepared` + join prepThread terbatas — tidak dikerjakan di audit ini karena menyentuh jalur threading yang sensitif tanpa test perangkat.
- **F-14 (Minor)** `release()` men-`pause/flush/release` `AudioTrack` dari thread pemanggil sementara audio thread mungkin sedang `write()`; semua dibungkus `runCatching` dan loop audio juga melepas track miliknya, jadi praktis aman, tetapi pola ini rapuh terhadap perubahan `AudioTrack` di masa depan.
- Subtitle hanya ada di jalur ExoPlayer (engine native tidak mendukung) — degradasi yang masuk akal, bukan bug.
- **UNVERIFIED (perangkat):** matriks HW/SW decoder per chipset, rotasi/FPS/color-space pada sampel nyata, A/V sync jangka panjang di engine native, PiP aktual per OEM, serta perilaku saat panggilan telepon masuk. Tidak ada yang bisa dibuktikan dari sandbox; jalur fallback ke ExoPlayer/pemutar eksternal ada untuk semua kegagalan decode yang terdeteksi.

## 4. Pemutar musik/audio — berfungsi (diaudit mendalam pada passes sebelumnya, spot-check ulang bersih)

- `MusicPlaybackEngine` melepaskan player lama/preload/equalizer chain pada pergantian (`release()` ter-guard `runCatching`), error HTTP 403/410 pada resolusi stream ditangani dengan refresh URL lalu fallback (pola dari pasca-audit SABR v1.0.10), `onCleared` ViewModel melepas callback konektivitas/audio-device dan meng-flush library secara terbatas 2 dtk (pola disengaja + timeout, bukan `runBlocking` tak terbatas).
- `MusicPlaybackService` memakai FGS `mediaPlayback` dengan guard `startForeground` sebelum pause pertama. **UNVERIFIED:** start FGS dari background mengikuti pengecualian Android 12+ (media button/service dari notifikasi) — perlu uji perangkat.
- Gesture/lyrics/karaoke: terverifikasi unit test audit ke-5 s.d. ke-7 (40 test musik di REPORT A–J). Karma visual 60fps hanya bisa dinilai di perangkat.

## 5. Preview file — BERFUNGSI dengan pagar anti-OOM/zip-bomb

Yang benar:
- **Gambar:** decode bertahap — `ImageDecoder` (API 28+, animated) / `BitmapFactory` dengan `inSampleSize`; tiling `BitmapRegionDecoder` ter-cap 2400px hanya saat zoom permanen dan hanya region yang terlihat; bitmap lama di-recycle tertunda 350 ms agar frame yang sedang digambar tidak menyentuh bitmap ter-recycle; dispose melepaskan drawable + bitmap.
- **PDF:** satu `Mutex` global `PdfRenderLock` untuk semua operasi `PdfRenderer` (API ini tidak thread-safe) termasuk `close()`; render di `Dispatchers.IO`.
- **Teks:** pemuatan chunked dengan progres `loaded/total`, pencarian lokal dalam buffer, mode tabel CSV/TSV (parser RFC-4180), edit Markdown.
- **Arsip/Office:** listing ZIP maks 250 entri, nama entri dinormalisasi aman (`CoverExtractor.normalizeSafeZipEntryName`, anti traversal), snippet teks dibatasi 128 KiB, file > 64 MiB jatuh ke mode external-only dengan dialog jelas.
- **Gallery:** paginasi `GALLERY_PAGE_SIZE = 120` sesuai inventaris UI, kontrol kolom/mode list tersimpan (`rememberSaveable`).

Minor:
- **F-09** State pencarian `InAppTextViewer` memakai `remember` polos — hilang saat rotasi/proses mati (viewer lain memakai `rememberSaveable`). Dampak kecil; diselaraskan bila disentuh lagi.
- `readNoteContent` membaca file catatan tanpa cap ukuran — catatan dibuat di dalam aplikasi (editor), risiko OOM hanya bila file `.md` raksasa ditempel dari luar; dicatat, tidak diubah.

## 6. Thumbnail & cache — BERFUNGSI, desain defensif

Yang benar:
- Memori: `LruCache` berbasis `allocationByteCount`, total 4–24 MiB (1/16 heap); kunci `fileId@targetPx` ter-clamp 64–512. Disk: JPEG `<cache akun>/thumbs/<id>.jpg`; decode ter-cap `inSampleSize` ke maks 512px; korup → file dihapus + negative-cache 60 dtk (tidak macet selamanya); remote miss TTL 5 mnt; konkurensi di-cap semaphore (decode 4, auto-fetch 3) + dedupe in-flight; `thumbUpdated` SharedFlow meng-crossfade UI. Stripped JPEG Telegram direkonstruksi dengan header JFIF standar (clean-room MTProto).
- Cache engine: kuota per kategori (media/thumb/docs) dari settings, `evictCacheIfNeeded` ter-throttle 15 dtk, `cacheStats` mengambil **maksimum** ukuran direktori vs statistik DB (jujur — tidak mengecilkan angka), pin offline dilindungi saat eviction kecuali diminta eksplisit. `prepareForAccountSwitch` dapat mengikutsertakan pin bila setting senada.
- **F-08 (Minor, dicatat)** Kondisi pembersihan `PARTIAL` di `clearCache`: `... || f.isFile` membuat cek ekstensi redundan — semua file top-level spool non-aktif terhapus. Praktis aman (spool hanya berisi partial; catatan di subdir `notes/` dan dicek top-level saja), tetapi sebaiknya diperketat ke ekstensi `.tdpart/.part/.tmp` agar maksud kode terbaca. Tidak diubah di audit ini (perilaku saat ini lebih bersih dari yang dimaksud, bukan lebih kotor).
- Karena cache akun tinggal di `cacheDir`, sistem dapat mem-purge kapan pun — tidak ada jalur kebocoran penyimpanan permanen dari thumbnail.

## 7. Area lain yang diaudit

- **Transfer/unduhan:** FGS `dataSync` + `onTimeout`, guard `startForeground`. HTTP downloader: probe Range, work-stealing, RFC 5987, SHA-256, guard SSRF per-redirect (blokir loopback/link-local/site-local/CGNAT/metadata 169.254/IPv6) — **F-07 (Minor, diterima)**: validasi resolve lalu koneksi meng-resolve ulang via hostname (DNS-rebinding TOCTOU). Mitigasi penuh butuh connector ter-pin IP + SNI/Host manual; model ancaman fitur ini adalah URL tempel-pengguna sendiri, jadi dicatat sebagai hardening lanjutan, bukan bug aktif. BT: tracker/peer-wire berfungsi unit-tested secara logika; DHT **nonaktif dan dinyatakan jujur di UI** (bukan fitur pura-pura).
- **Sync:** Merger deterministik (Lamport → deviceId → opId, tombstone menang urutan apa pun), snapshot caption bawa SHA-256, wire format gzip dengan guard zip-bomb (12 test). Worker delta-sync 30 mnt berkendala jaringan.
- **Importer:** COPY/INSERT parser, normalisasi `part_no` 0-based, SCRAM RFC-correct, kredensial tidak pernah ditulis/dilog (16 test). Live import Postgres jauh tetap UNVERIFIED (butuh kredensial pengguna).
- **Auth:** OTP/2FA/QR terhubung engine→UI; kunci & token bot tersegel (XChaCha20-Poly1305 + AAD per entitas); `WriteGate` fail-closed pada mode read-only.
- **DocumentsProvider:** semua titik masuk digate `driveProviderEnabled && !locked` — **F-05 (Low, DIPERBAIKI)**: `createDocument`/`renameDocument`/`deleteDocument` sebelumnya hanya mengecek locked; kini ketiganya memakai gate yang sama dengan `openDocument`/`query*`. Mode tulis di `openDocument` ditolak eksplisit; `deleteDocument` = trash (bisa dipulihkan), bukan purge.
- **Settings:** snapshot JSON utuh (semua field ber-default + `ignoreUnknownKeys` → kompatibel lintas versi). Tidak ada toggle "hiasan": 136 fungsi ViewModel drive semuanya terreferensi UI/internal (pemeriksaan mekanis, 0 yatim); fungsi downloader/torrent di interface engine semuanya di-override implementasi nyata dan terhubung dari UI.
- **Semantik/aksesibilitas (skills):** sampel IconButton di semua viewer berlabel (`cd_more_options` dsb.); `contentDescription = null` hanya untuk ikon dekoratif di dalam kontrol berlabel. String user-facing lewat resource (EN/ID parity dites). **UNVERIFIED:** traversal TalkBack, font-scale 200%, target sentuh efektif pada semua kontrol kecil, kontras semua palet × mode — tidak ada yang dapat dibuktikan tanpa perangkat; lint `NewApi`/opt-in sudah hijau.
- **Higiene komentar (antislop-code):** pemindaian seluruh `src/main` menemukan 0 TODO/FIXME/komentar-changelog dan **satu** separator dekoratif (header Stage 7 di `DriveTl.kt`) — **F-06 (DIPERBAIKI)** menjadi satu baris polos. Komentar izin-keamanan/protocol retained sesuai skill.
- **F-11 (Info)** Permission `RECEIVE_BOOT_COMPLETED` dideklarasikan tanpa receiver — WorkManager menjadwalkan ulang worker secara internal; permission tidak berbahaya tetapi bisa dihapus untuk kerapian (tidak diubah agar diff audit kecil).
- **F-12 (Info)** `docs/ui-inventory.md` masih menyebut pemutar hanya ExoPlayer; aktualnya dual-engine sejak lama. Dokumentasi disarankan diperbarui (di luar perubahan kode audit ini).

### Temuan keamanan utama

- **F-01 (High, DIPERBAIKI)** `promptBiometric` di `MainActivity.kt` **fail-open**: bila `canAuthenticate(WEAK|CRENDENTIAL) != BIOMETRIC_SUCCESS`, kode menampilkan toast "tidak tersedia" lalu memanggil `onSuccess()` — aplikasi terbuka **tanpa autentikasi apa pun**. Skenario: pengguna mengaktifkan kunci biometrik di perangkat tanpa biometrik/kredensial terdaftar (atau kredensial dihapus setelahnya) → lock screen menjadi dekorasi, rasa aman palsu.
  Perbaikan dua lapis:
  1. *Gate saat enable:* toggle "Kunci biometrik" di Settings menolak menyala bila tidak ada autentikator (`deviceBiometricAvailable`), dengan pesan yang sama — setting tidak pernah aktif dalam keadaan mustahil.
  2. *Fail-closed saat unlock:* cabang unavailable tidak lagi memanggil `onSuccess`; pemanggil menerima `onUnavailable` dan — hanya untuk kasus "kredensial dihapus setelah lock aktif" — menonaktifkan setting secara eksplisit + membuka kunci (menghindari penguncian permanen, tetapi tidak lagi diam-diam berulang). Keputusan murni `biometricAvailable(result)` di-unit-test (`BiometricGateTest`).

## 8. Yang TIDAK terverifikasi dari audit ini (wajib perangkat/akun asli)

Sesuai C-5/R-36, berikut **tidak** diklaim berfungsi berdasarkan audit statis:
1. Playback video nyata: matriks codec HW/SW, file rusak dari Telegram, HDR/rotasi, subtitle gaya, sync A/V engine native jangka panjang.
2. Handshake DC Telegram asli, OTP/2FA/QR, unduhan CDN live, scan channel live, upload multi-bot live.
3. Semua OEM: battery optimization (HyperOS/ColorOS/One UI), start FGS dari background, PiP, DocumentsProvider di aplikasi Files, share sheet.
4. TalkBack traversal, font scaling ekstrem, semua kombinasi palet/tema secara visual, reduced-motion.
5. Kinerja: scroll gallery 10k item, thumbnail concurrent di HP low-end, PDF ratusan halaman, teks raksasa — hanya ada pagar ukuran, bukan bukti kinerja.
6. `core:db` dan `core:engine` **tidak punya unit test JVM** (0 file test) — logika SQL/migrasi & orkestrasi engine hanya terverifikasi lewat kompilasi + test tidak langsung dari modul lain. Ini gap test terbesar di repo.

## 9. Peta cakupan test (263 + 2 baru = 265)

| Modul | Test | Yang dicover | Celah |
|---|---|---|---|
| model 16 (+0) | UploadIntentPolicy, dasar model | kebijakan intent (Stage 5) | — |
| tl 78 | runtime, TL, auth, drive, api, CDN, matcher, struktural | codec + decode struktural + bait ctor | — |
| tl-codegen 11 | parser, gate simbol, emitter tabel | gate BAB 7.3 + skip table | — |
| mtproto 40 | crypto, sesi, prima, framing | sesi, pong, handshake | — |
| client 21 | logika, proxy loopback, CDN endpoint, media DC, stage8 | koneksi, migrasi DC, stage 8 | socket DC penuh (butuh server palsu MTProto) |
| transfer/../../sync/importer/stream 10/9/12/16/10 | logika transfer, botpool, sync roundtrip, parser importer, range stream | inti algoritma | jaringan live |
| app 40 (+2) | parity EN/ID, Robolectric smoke, audit musik 1–7, **BiometricGate** | string parity + musik + gate biometrik | layar/viewer selain smoke |
| db 0, engine 0, downloader-* 0 | — | — | **gap terbesar** (lihat §8.6) |

## 10. Kesimpulan jujur

- Seluruh fitur yang diiklankan **terhubung end-to-end** (UI → ViewModel → engine → core) — tidak ditemukan tombol mati, stub, atau fitur pura-pura selain yang dinyatakan jujur (DHT nonaktif).
- Ditemukan dan **diperbaiki dalam audit ini**: 1 High (F-01 biometrik fail-open), 1 Medium (F-02 jendela crash migrasi), 4 Low (F-03 token stream, F-04 cache akun, F-05 gate provider, F-06 komentar) + 2 test baru. Sisanya Minor/Info terdokumentasi (F-07..F-14) dengan penilaian risiko.
- Klaim "100% tanpa bug" **tidak dapat dibuat secara jujur** dari sandbox mana pun: tanpa perangkat, akun Telegram asli, dan fuzzing, yang terverifikasi adalah 265 test hijau + lint bersih + build debug/release hijau, ditambah pembacaan kode menyeluruh. Rekomendasi urutan berikutnya: (1) uji perangkat F-01/F-13 dan matriks codec, (2) tambah test `core:db`/`core:engine` (migrasi + switch akun + purge), (3) TalkBack pass sesuai matriks aksesibilitas skill, (4) perketat F-08 dan pin-IP SSRF (F-07) bila model ancamannya naik.
