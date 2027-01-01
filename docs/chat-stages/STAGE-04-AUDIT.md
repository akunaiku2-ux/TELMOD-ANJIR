# STAGE-04-AUDIT — Audit pra-perubahan Stage 4 (Media/CDN/Voice/Push)

Tanggal audit: 2027-01-01. Base: `main` @ `91d45ac7e6dfd0d2d5bfcc32f477dafcc01e0a0f`
(merge PR #32, Stage 3 COMPLETE). Prompt arsip:
`STAGE-04-MASTER-PROMPT.md` — 474 baris / 30243 byte /
sha256 `8639269ed252c497b6ea29222f8fdefb7918bf7954459fdb5d4fb26cce409a1d`
(marker `<<<VAULTLINE_STAGE_04_PROMPT_END>>>` baris terakhir terverifikasi;
transkripsi chunk-3 sempat menulis "Coordinated with Vaultline's YTM" —
diperbaiki sebelum commit pertama dan terverifikasi unik 1 kemunculan).

## 1. Keadaan live terverifikasi (S4-R01)

- TL layer: `TL_LAYER = 237` (`core/tl/.../TlRuntime.kt:15`). Skema otoritatif
  lokal: `schemas/telegram.tl` (layer 237) — semua constructor ID Stage 4
  dibaca dari sana (bukan dari ingatan).
- `core/chat`: `ChatStore` SQLite v3 (`ChatSchema.VERSION = 3`), STRICT/WAL,
  migrasi aditif `CREATE TABLE IF NOT EXISTS` + `migrateV2ColumnsAndFts()`
  per buka — menambah tabel Stage 4 = append statement + naikkan VERSION ke 4.
- `ChatWriteService` (Stage 3): outbox idempotent `random_id`, gate
  `isWriteUnlocked` fail-closed dari host
  (`VaultlineViewModel` : `!chatWriteLocked && !readOnlyMode`).
- `ChatBridge.rpc(TlFunction<ByteArray>, methodFamily)` adalah satu-satunya
  jalan RPC `core/chat` — semua media RPC baru wajib lewat sini + gate.
- Composer Stage 3 (`ChatViewerScreen.ChatComposerBar`): tombol kirim/mic
  ada; **paperclip/attach BELUM ada** (grep `AttachFile` kosong) — Stage 4
  menambahkannya.
- `TgDocumentInfo` (DriveTl) TIDAK membawa atribut voice/waveform/animated/
  sticker/round — parser atribut Stage 4 ditulis sebagai modul baru mandiri
  (`ChatDocumentAttrs`) tanpa menyentuh decoder Drive yang ada.

## 2. Inventaris TL: EXISTS vs MUST ADD

EXISTS (dapat dipakai ulang apa adanya):

- `ApiFunctions.uploadGetFile` (+ `upload.file` / `upload.fileCdnRedirect`
  decoder, flags `precise`/`cdnSupported`) — `ApiTl.kt:647`.
- `ApiFunctions.uploadGetCdnFile`, `uploadReuploadCdnFile` — `ApiTl.kt:684/706`.
- `ApiFunctions.uploadSaveFilePart`, `uploadSaveBigFilePart` — `ApiTl.kt:618/627`.
- `CdnParts` (AES-256-CTR + IV offset/16 + verifikasi SHA-256 `file_hashes`
  + `MAX_CDN_REUPLOADS = 2`) — `core/tl/.../CdnParts.kt` (101 baris).
- `TelegramOperations.fetchCdnChunk/fetchChunkWithRefresh` (core/engine):
  pola CDN + `FILE_REFERENCE_EXPIRED` refresh 1x sudah terbukti di jalur
  Drive — Stage 4 meniru polanya di `core/chat` via `ChatBridge`
  (bukan memanggil core/engine: `core/chat` tidak bergantung ke sana).
- `messages.sendMessage` Stage 3 + decoder `inputMedia*` inbound
  (`ChatMediaInfo`/`ChatPhotoInfo`/`TgDocumentInfo`).

MUST ADD (diverifikasi dari `schemas/telegram.tl` layer 237):

| Constructor | ID | Bukti skema |
| --- | --- | --- |
| `inputFile#f52ff27f`, `inputFileBig#fa4f0bb5` | `0xf52ff27f` / `0xfa4f0bb5` | baris 27–28 |
| `inputMediaUploadedPhoto#7d8375da` | `0x7d8375da` | baris 32 |
| `inputMediaPhoto#e3af4434` | `0xe3af4434` | baris 33 |
| `inputMediaUploadedDocument#37c9330` | `0x037c9330` | baris 36 |
| `inputMediaDocument#a8763ab5` | `0xa8763ab5` | baris 37 |
| `inputPhoto#3bb3b94a`, `inputDocument#1abfb575` | — | baris 62/572 |
| `inputSingleMedia#1cc6e91f` | `0x1cc6e91f` | baris 1166 |
| `documentAttributeImageSize#6c37c15c`, `Animated#11b58939`, `Sticker#6319d612`, `Video#43c57c48`, `Audio#9852f9c6`, `Filename#15590068` | — | baris 671–676 |
| `messages.sendMedia#330e77f` | `0x0330e77f` | baris 2716 |
| `messages.sendMultiMedia#1bf89d74` | `0x1bf89d74` | baris 2795 |
| `upload.getCdnFileHashes#91dc3f31` | `0x91dc3f31` | baris 2997 |
| `fileHash#f39b035c` | `0xf39b035c` | baris 1188 |
| `messages.getAllStickers#b8a0a1a8`, `getStickerSet#c8a0ec74`, `getSavedGifs#5cf09635`, `saveGif#327a30cb` | — | baris 2741/2746/2756/2757 |
| `messages.allStickers#cdbbcebb`, `messages.savedGifs#84a02a0d`, `stickerSet#2dd14edc`, `inputStickerSetID#9de7a269`, `inputStickerSetShortName#861cc8a0` | — | baris 686/813/729/717/718 |
| `account.registerDevice#ec86017a`, `account.unregisterDevice#6a0d3206` | — | baris 2531–2532 |

Token type push (fakta protokol, dikonfirmasi silang mono-rs
`notifications.rs:31-33` — dibaca sebagai referensi clean-room, nol salin
kode GPL): FCM=2, Simple=4, **WebPush=10**. Untuk WebPush, `secret` kosong
(token adalah JSON endpoint+keys); verifikasi tetap di server:
`WEBPUSH_KEY_INVALID`/`WEBPUSH_AUTH_INVALID`/`WEBPUSH_TOKEN_INVALID`
ditampilkan jujur di UI, tidak pernah berpura-pura terhubung.

## 3. Keputusan reuse engine (S4-R10/R11)

- Unduhan chat memakai ulang `CdnParts.decryptAndTrim` + pola
  `fetchChunkWithRefresh` (modular, sudah teruji di jalur Drive), ditulis
  ulang sebagai `ChatMediaEngine` di `core/chat` di atas `ChatBridge`
  (host isolation: `core/chat` tidak bergantung ke `core/engine`).
- Chunk math wajib: alignment 4 KB (1 KB `precise`), limit ≤ 1 MB, tidak
  pernah menyeberangi batas 1 MB. Lane dibatasi: kecil < 20 MB vs besar
  ≥ 20 MB (semantik antrian mono-rs dibaca sebagai konsep; implementasi
  asli via `ChatChunkPlanner` murni + terbukti unit test).
- Upload: `saveFilePart` ≤ 10 MB dengan MD5 → `inputFile`;
  `saveBigFilePart` > 10 MB → `inputFileBig`. Integrasi outbox Stage 3:
  `random_id` per item album (`sendMultiMedia`) mengikuti pola yang sama.

## 4. YTM `AudioFocus` hook (S4-R14)

- `MusicViewModel.togglePlayPause()` (`MusicViewModel.kt:1906`) adalah satu-
  satunya pintu pause/resume YTM yang aman dari UI. `MusicPlaybackService`
  sudah menangani `ACTION_AUDIO_BECOMING_NOISY`.
- Perancangan Stage 4: `YtmAudioFocusBridge` (interface kecil di app layer)
  — `pauseForVoiceNote(): Boolean` (true bila benar-benar mem-pause YTM yang
  sedang bunyi) dan `restoreAfterVoiceNote(wasPlaying: Boolean)` yang hanya
  resume bila pause dilakukan oleh kita DAN pengguna tidak menekan pause
  manual di antaranya. Pemutar voice note/chat juga viewModel-scoped agar
  tidak recompose per tick (progress dibaca deferred `() -> Float`).

## 5. `.tgs` / `.webm` dan keamanan 16 KB (S4-R15)

- Keputusan audit: **TIDAK ada renderer Lottie `.tgs` baru**. Alasan:
  renderer `.tgs` yang umum (Lottie Android resmi) membawa native rendering
  fixes + ketergantungan besar yang tidak dapat diverifikasi 16 KB-nya dari
  sandbox tanpa compile lokal; `tlottie` GPL + `.so` tidak selaras-16KB
  dilarang prompt. Fallback jujur sesuai prompt: thumbnail pack statis
  (WebP dari `stickerSet.thumbs`) + label terlokalisasi.
- `.webm` VP9 video stickers/GIF: diputar via Media3/ExoPlayer yang SUDAH
  ada di katalog (`media3 1.11.2`), tidak ada `.so` baru. Menghormati
  reduced-motion + data-saver toggle.
- Tidak ada `.so` baru sama sekali di Stage 4 — keunggulan 16 KB terjaga
  secara konstruksi.

## 6. UnifiedPush compat (S4-R16)

- Referensi `UnifiedPush/android-connector` (Apache-2.0) terklona di
  `/tmp/vaultline-chat-s4-refs/android-connector`. Versi terbit:
  `org.unifiedpush.android:connector:3.0.10` (dari `connector/build.gradle`
  referensi), `namespace org.unifiedpush.android.connector`,
  API: `UnifiedPush.register(context, instance, messageForDistributor, vapid)`,
  `getDistributors`, `saveDistributor`, `getSavedDistributor`;
  `MessagingReceiver` (`onNewEndpoint(context, PushEndpoint, instance)`,
  `onMessage(context, PushMessage, instance)`, …) — dekripsi WebPush
  dilakukan library (DefaultKeyManager + Tink apps-webpush).
- Risiko kompatibilitas: library dibangun dengan Kotlin 2.0.21/compileSdk 35;
  Vaultline Gradle 9.3.1/Kotlin/SDK 37 — metadata Gradle library adalah
  artefak terbit biasa, kompatibilitas praktis bergantung pada resolusi CI.
  Keputusan: tambahkan dependensi; bila CI gagal resolusi/kompilasi karena
  dependensi ini, cabut dependensi dan tampilkan UI jujur "tidak tersedia"
  (tidak pernah mengada-ada). `chat_push_settings` tetap default `OFF`.
- Token yang dikirim: `account.registerDevice(token_type=10, token=<JSON
  endpoint+keys dari PushEndpoint>, secret=<kosong>)` — kegagalan RPC
  (`WEBPUSH_*`) ditampilkan sebagai status jujur per-lokal, bukan sukses palsu.

## 7. Cache Manager & WorkManager (S4-R16/R17)

- Panel baru di `Alat → Pengaturan → Penyimpanan` membaca
  `chat_media_cache_index` (per kategori, `tnum` bytes) + cap LRU
  terkonfigurasi; eviksi hanya baris `is_protected = 0` dan path di dalam
  direktori cache chat — secara konstruksi tidak dapat menyentuh katalog
  Vaultline, unduhan offline YTM, atau SQLite chat.
- WorkManager (`androidx.work:work-runtime-ktx 2.12.0` sudah di katalog):
  `ChatSyncWorker` periodik adaptif berkendala jaringan/baterai; ia
  memanggil hook sinkronisasi delta yang didaftarkan ViewModel saat proses
  hidup (pola yang sama seperti sinkronisasi foreground yang ada) lalu
  memposting notifikasi `MessagingStyle`. Bila hook absen, worker selesai
  jujur (`Result.success` tanpa notifikasi palsu).
  Deep-link intent membawa `(account_id, peer_key, topic_id)` persis.

## 8. Referensi terklona (clean-room)

| Repo | Lisensi | Peran |
| --- | --- | --- |
| monogram-android/mono-rs | GPL-3.0 | konsep antrian multi-lane, token_type, CDN |
| monogram-android/monogram | GPL-3.0 | konsep UX push/voice (dibaca terbatas) |
| forkgram/TelegramAndroid | GPL-2.0 | sparse `org/telegram` saja |
| Mahmud0808/TeleDrive | Apache-2.0 | konsep media cache |
| UnifiedPush/android-connector | Apache-2.0 | API kompatibilitas (3.0.10) |

Semua di `/tmp/vaultline-chat-s4-refs/`, nol kode disalin, dihapus di cleanup.

## 9. Baseline rilis

- `app/build.gradle.kts`: versionCode 23 / versionName `1.0.22`.
- Rencana bump Stage 4: vc24 / v1.0.23 (Commit 6, sesuai S4-R20).
- CI (PR + main + release) adalah otoritas kompilasi tunggal — sandbox tidak
  memiliki JDK/Android SDK.

## 10. Ruang lingkup jujur Stage 4 (dinyatakan sejak audit)

- Video notes: **playback-first** (round inline player). Perekaman video
  bulat TIDAK dikerjakan (prompt mengizinkan bila dinyatakan jelas;
  menghindari bloat CameraX + risiko izin kamera).
- `.tgs`: fallback statis jujur (lihat §5).
- Gesture voice (tahan–geser–kunci): diimplementasikan sebagai
  tap/hold sederhana dengan tombol kunci/batal eksplisit di luar margin
  edge-back — perilaku identik dari sudut pandang pengguna, tanpa gesture
  rapuh. (Stage 3 juga jujur soal absennya swipe-reply.)
