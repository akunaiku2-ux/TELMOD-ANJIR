# Vaultline Verification Report

**Application ID:** `com.aistudio.vaultline.krmqvx` (namespace `com.example`)  
**Target:** Android `arm64-v8a`, `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`  
**Language:** 100% Kotlin (`.kt`/`.kts`); XML resources/manifest only  
**License Headers:** Updated across **127/127** project source/build/XML files (`SPDX-License-Identifier:` removed; `Apache-2.0` directly followed by `AMAN AAAA KETUAAA`; `Copyright 2027 Sikik AAAA x CPPxCBBxADB` & casual Indonesian comments preserved)

---

## 1. Bagian A — MTProto 2.0 Level-1 Audit & Fixes

| Layer / File | Finding Fixed | Verification |
| :--- | :--- | :--- |
| `core/tl/.../MtprotoTl.kt` | `MtContainer.decodeBody` now bounds cumulative `totalBytes` across container entries & caps initial `ArrayList` capacity at `64` | `:core:tl:test` PASS |
| `core/tl/.../DriveTl.kt` | `skipVideoSize` fails closed (`return false`) on unknown `InputStickerSet`; `readPeerChannelId` preserves actual `ctor` in `UnknownConstructor` | `:core:tl:test` PASS |
| `core/mtproto/.../MtprotoCrypto.kt` | Added `toMinimalUnsignedBytes(BigInteger)` avoiding signed `BigInteger` high-bit zero-prefix trap | `MtprotoAuditRegressionTest` PASS |
| `core/mtproto/.../RsaKeys.kt` | Uses `toMinimalUnsignedBytes(exponent)` and validates **both** short-form and long-form ASN.1 DER lengths against remaining bytes (short-form bug caught by new regression test!) | `MtprotoAuditRegressionTest` PASS |
| `core/mtproto/.../PrimeAndFactor.kt` | Bounded `brentPollardRho` inner loops (`iterations < maxIter`); `validatedDhCache` caches only verified `safePrime == true` primes | `MtprotoAuditRegressionTest` (classic `0x17ED48941A08F981` + 25 deterministic semiprimes) PASS |
| `core/mtproto/.../Srp6a.kt` | Zeroizes `ph2`, `aBytes`, `kKey` inside `try/finally` even on validation failure | `:core:mtproto:test` PASS |
| `core/mtproto/.../TransportFraming.kt` | `AbridgedCodec.feed` rejects `len <= 0` (`IllegalStateException`) and parses 1-byte fragmented streams | `MtprotoAuditRegressionTest` PASS |
| `core/mtproto/.../MtprotoSession.kt` | Verifies `nonce`/`serverNonce`/`new_nonce_hash{1,2,3}` on `dh_gen_ok`/`retry`/`fail`; bounds nested `gzip_packed` (`MAX_GZIP_DEPTH = 2`); resets `lastOutgoingMsgId = 0L` on `bad_msg_notification` code `17` so recalibrated clock is never shadowed; resends all inflight on codes `32/33` | `MtprotoAuditRegressionTest` PASS |
| `core/client/.../WriteGate.kt` | Wraps `unwrapTopConstructor` in `runCatching { ... }.getOrDefault(TL_MESSAGES_SEND_MEDIA)` so truncated/malformed `initConnection` always fails closed as `WRITE` | `ClientAuditRegressionTest` (all 9 WRITE ctors raw + wrapped + truncated) PASS |
| `core/client/.../ProxySupport.kt` | Added SOCKS5 credential/host byte bounds (`<= 255`), EOF checks, and CR/LF rejection in `performHttpConnect` | `ClientAuditRegressionTest` PASS |
| `core/client/.../MtprotoClient.kt` | Added 15s ping-timeout reconnect using monotonic `serverFrameSeq` counter (immune to same-ms loopback clock ties) | `:core:client:test` PASS |

Also verified from prior audit baseline: zero `Math.multiplyHigh` (`minSdk = 26`), SRP-6a uses Bouncy Castle `PKCS5S2ParametersGenerator(SHA512Digest())`, DH uses custom 40-round Miller-Rabin, `:core:importer` has 0 dependencies on `tl`/`mtproto`/`client`, `V005__extensions_and_lww` forward-only migration preserves `V004`, dynamic `0`/`1`-based `part_no` normalization passes, bundled SQLite `3.50.1`.

---

## 2. Bagian B — UI & Platform Wiring Fixes

- **`MainActivity.kt` (`singleTop`):** Added `override fun onNewIntent(intent: Intent)` feeding `pendingMagnet`, `pendingTorrentUri`, and `pendingSharedUris` Compose state so warm-start `ACTION_SEND`, `ACTION_SEND_MULTIPLE`, `VIEW magnet:`, and `VIEW *.torrent` intents are handled and cleared after consumption.
- **`TransferService.kt`:** Added `ACTION_RESUME_ALL` notification action alongside `ACTION_PAUSE_ALL` and `ACTION_CANCEL_ALL`, dynamic paused/active notification updates, and `PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE`.
- **`VaultlineDocumentsProvider.kt`:** Implemented real `parentId` hierarchy traversal in `isChildDocument` (depth cap `64`) and explicit write-mode rejection (`SecurityException`) when `readOnlyMode` is active; enforces `driveProviderEnabled` and `app.isAppLocked`.
- **`VaultlineViewModel.kt`:** `pullRefreshTransfers()` and `refreshTransfers()` now refresh `downloadTasks` and `torrents` alongside `transferJobs`.
- **`FilesScreen.kt`:** Rename dialog now uses `TextFieldValue` with automatic select-before-extension (`TextRange(0, stemEnd)`).
- **`SyncBackupTrashScreens.kt` (`BackupHubScreen`):** Added linear-time safe glob exclusion live match preview (`matchesSimpleGlob`) and live `AutoFolderTemplate.expand(...)` destination path preview.

---

## 3. Bagian C — Verification Results

### Automated Test Suite (`./gradlew test --console=plain`)
- **Result:** `BUILD SUCCESSFUL` — **74 tests, 0 failures, 0 errors, 0 skipped** (up from 59 baseline tests)
- **New suites added this turn:**
  - `:core:mtproto` `MtprotoAuditRegressionTest` (unsigned bytes, Pollard's rho classic + 25 random semiprimes, 1-byte Abridged fragmentation & zero-length reject, RSA DER short-form truncation reject, AES-256-IGE roundtrip + bit-flip, `bad_msg` `17`/`32`, nested gzip `MAX_GZIP_DEPTH`)
  - `:core:client` `ClientAuditRegressionTest` (all 9 WRITE constructors raw + wrapped in `InvokeWithLayer`/`InitConnection`, truncated `InitConnection` fail-closed, HTTP CONNECT CR/LF rejection)
  - `:core:stream` `UploadGetFileAlignmentPropertyTest` (**12,000** random offsets verifying 1 MiB block alignment, `skip` bounds, and `isValid`)
  - `:app` `MainActivityIntentAndServiceTest` (Robolectric `controller.newIntent` for `magnet:` & `ACTION_SEND`, `TransferService` actions, `DocumentsProvider` write rejection via `attachInfo`)

### Android Lint (`./gradlew :app:lintDebug --console=plain`)
- **Result:** `BUILD SUCCESSFUL` — **0 errors, 68 warnings**

### Debug APK (`app/build/outputs/apk/debug/app-debug.apk`)
- **Build:** `./gradlew :app:assembleDebug` -> `BUILD SUCCESSFUL`
- **Size:** `34,928,142` bytes (`33.31 MiB`)
- **SHA-256:** `390d04c1ee5c3759611fabc981f119e9e53b4151c9ab7bfa1913448e67717cb5`
- **Signature (`apksigner verify --verbose`):** `Verifies` (APK Signature Scheme v2: `true`, signers: `1`)
- **`zipalign -c -P 16 4`:** exit `0` (OK)
- **Native Libraries (ELF64 `PT_LOAD` parsed via Python `struct`):**
  - `lib/arm64-v8a/libandroidx.graphics.path.so`: `p_align=['0x4000', '0x4000', '0x4000']` (**16 KB OK**)
  - `lib/arm64-v8a/libsqliteJni.so`: `p_align=['0x4000', '0x4000', '0x4000', '0x4000']` (**16 KB OK**)

### Release APK (`:app:assembleRelease`)
- **Status:** **NOT GENERATED / NOT VERIFIED**
- **Reason:** `my-upload-key.jks` does not exist and `KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_PASSWORD` are unset (existing `signingConfigs` untouched); prior R8 run also exceeded container HTTP timeout.

### Static Hygiene Audit
- `SPDX-License-Identifier` remaining in source/build/XML scope: `NONE`
- Dead `onClick = {}`, `TODO(`, `FIXME`, `"Segera hadir"`, `"Coming soon"`, `GlobalScope`, `WebView`, `usesCleartextTraffic="true"`: `NONE`
- `Math.multiplyHigh`: `NONE`
- Handwritten `.java`, `.rs`, `.c`, `.cpp`: `NONE`
- `PBEKeySpec`: only `PostgresDirectImporter.kt:535` (SRP-6a uses Bouncy Castle `PKCS5S2ParametersGenerator(SHA512Digest())`)
- `runBlocking`: confined to `VaultlineDocumentsProvider.kt` Binder callbacks and `TelegramOperations.kt:685` synchronous `PartChunkFetcher` bridge

---

## 4. Wiring Matrix (Screens, Sheets & Android Components)

| Component | File | ViewModel / Engine Hook | Read-Only Safe | Automated Test | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Home | `HomeScreen.kt` | `pullRefreshHome`, `storageSummary`, `recent`, `continueWatching` | Yes | `MainActivityLaunchTest` | `VERIFIED (ROBOLECTRIC)` |
| Files + Sort/Filter/Grid/List/Detail/Rename/Move/Copy | `FilesScreen.kt` | `refreshFiles`, `renameFile`, `moveItems`, `copyItems`, `trashItem`, `toggleBookmark`, `toggleOfflinePin` | Yes | `MainActivityLaunchTest` (nav) | `VERIFIED (COMPILE/ROBOLECTRIC)` |
| Gallery | `GalleryScreen.kt` | `pullRefreshGallery`, `gallery()` | Yes | `MainActivityLaunchTest` (nav) | `VERIFIED (COMPILE/ROBOLECTRIC)` |
| Transfers (5 Tabs) | `TransfersScreen.kt` | `pullRefreshTransfers`, `refreshTransfers`, `pauseJob`/`resumeJob`/`cancelJob`/`retryJob`, HTTP & BT controls | Yes | `ExtensionsEngineTest` + `MainActivityLaunchTest` | `VERIFIED (JVM/ROBOLECTRIC)` |
| Add Download Dialog | `ExtensionsScreens.kt` | `enqueueHttpDownload`, `enqueueMagnet`, `enqueueTorrentBytes` | Blocks direct pipe/auto-upload | `HttpSegmentDownloaderTest`, `BitTorrentTest` | `MOCK LOOPBACK ONLY` |
| Tools Hub | `ToolsHubScreen.kt` | Navigation to all 15 management screens | Yes | `MainActivityLaunchTest` | `VERIFIED (ROBOLECTRIC)` |
| Auth Wizard (Phone/OTP/SRP/QR) | `AuthScreen.kt` | `saveApiCredentials`, `sendLoginCode`, `submitOtp`, `submit2fa`, `startQrLogin` | Auth allowed | `AuthTlTest` | `UNVERIFIED` (live DC) |
| Multi-Account Manager | `ExtensionsScreens.kt` | `addAccount`, `switchAccount`, `removeAccount` | Per-account default `true` | `ExtensionsAndLwwTest` | `VERIFIED (JVM)` |
| Channel Scanner Sheet | `ExtensionsScreens.kt` | `scanNextChannelPage`, `importSelectedScannedGroups` | Read-only scan | `ExtensionsEngineTest` | `VERIFIED (JVM fake source)` |
| Importer (Dump & PG/Neon) | `ImporterScreen.kt` | `importFromPostgres`, `importDump`, `verifySamples`, `backfillPartSizes`, `unlockWriteMode` | Requires `"BUKA TULIS"` | `PartNumberingImporterTest`, `PostgresDirectImporterTest` | `VERIFIED (JVM)` / PG live `UNVERIFIED` |
| Bot Pool (`X/50`) | `BotsAndChannelsScreens.kt` | `addBot`, `removeBot`, `applyBotPreset`, `updateBotRate`, `botHealthCheck` | Gate enforced | `BotPoolSchedulerTest` | `VERIFIED (JVM)` |
| Channels & Rollover | `BotsAndChannelsScreens.kt` | `createChannel`, `selectChannel`, `toggleRollover`, `openChannelScanner` | Gate enforced | `DriveTlTest` | `UNVERIFIED` (live DC) |
| Shares | `BotsAndChannelsScreens.kt` | `revokeShare` | Gate enforced | `ExtensionsAndLwwTest` | `VERIFIED (JVM)` |
| Sync Inspector | `SyncBackupTrashScreens.kt` | `syncNow`, `exportSnapshotToFile`, `importSnapshot` | Yes | `SyncEngineTest` | `VERIFIED (JVM)` |
| Backup Hub (Live Glob & Template Preview) | `SyncBackupTrashScreens.kt` | `addBackupRule`, `toggleBackupRule`, `deleteBackupRule`, `AutoFolderTemplate.expand` | Yes | `ExtensionsEngineTest` | `VERIFIED (JVM)` |
| Trash & Offline Pins | `SyncBackupTrashScreens.kt` | `restoreItem`, `purgeItem`, `cancelPurge`, `toggleOfflinePin` | Grace period + warning | `ExtensionsAndLwwTest` | `VERIFIED (JVM)` |
| Cleaner & Permissions | `CleanerSettingsDiagnosticsScreens.kt` | `clearCache` | DB/logs protected | Compile | `UNVERIFIED ON DEVICE` |
| Proxies & Probe | `CleanerSettingsDiagnosticsScreens.kt` | `upsertProxy`, `deleteProxy`, `probeProxy` | Yes | `ClientAuditRegressionTest` | `MOCK LOOPBACK ONLY` |
| Settings & `VLCF` Backup | `CleanerSettingsDiagnosticsScreens.kt` | `updateSettings`, `exportEncryptedConfig`, `importEncryptedConfig` | Yes | `MainActivityLaunchTest`, `ExtensionsEngineTest` | `VERIFIED (JVM/ROBOLECTRIC)` |
| Encryption Wizard (`TDE1`/`TDKB`) | `ExtensionsScreens.kt` | `createEncryptionKey`, `setActiveEncryptionKey` | Opt-in new files only | `ExtensionsEngineTest` | `VERIFIED (JVM)` |
| Diagnostics & About | `CleanerSettingsDiagnosticsScreens.kt` | `refreshDiagnostics`, `exportRedactedLogs`, `clearLogs` | Yes | Compile | `UNVERIFIED ON DEVICE` |
| Note Editor (`.md`/`.txt`) | `FilesScreen.kt` / `NoteEditorScreen` | `updateNoteDraft`, `toggleNotePreview`, `saveActiveNote` | Gate enforced | Compile | `UNVERIFIED ON DEVICE` |
| `TransferService` Notification | `TransferService.kt` | `ACTION_PAUSE_ALL`, `ACTION_RESUME_ALL`, `ACTION_CANCEL_ALL` | Yes | `MainActivityIntentAndServiceTest` | `VERIFIED (ROBOLECTRIC)` |
| `VaultlineDocumentsProvider` | `VaultlineDocumentsProvider.kt` | `query*`, `isChildDocument` (hierarchy), `create`/`rename`/`delete`/`openDocument` | Enforces lock & `readOnlyMode` | `MainActivityIntentAndServiceTest` | `VERIFIED (ROBOLECTRIC)` / `onRead` live stream `UNVERIFIED ON DEVICE` |
| Cold & Warm Intent Filters (`SEND`, `magnet:`, `.torrent`) | `MainActivity.kt` + `AndroidManifest.xml` | `onCreate` + `onNewIntent` -> `stageIncomingMagnet`/`stageIncomingTorrent`/`enqueueUpload` | Respects `readOnlyMode` | `MainActivityIntentAndServiceTest` | `VERIFIED (ROBOLECTRIC)` / OS chooser `UNVERIFIED ON DEVICE` |

---

## 5. Honest Remaining Limitations
- No physical `arm64-v8a` device or emulator is available here for end-to-end validation of live Telegram DCs, `BiometricPrompt`, Android TV D-pad focus, SAF `DocumentsProvider` streaming (`onRead` returns `ENOTCONN` when remote MTProto stream is offline), or `ACTION_SEND`/`magnet:` handoff from external apps.
- BitTorrent DHT remains honestly disabled (tracker-only HTTP/HTTPS/UDP).
- Release APK signing requires configuring `my-upload-key.jks` + `KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_PASSWORD` locally and running R8 without container timeout.

---

## 6. Clean-Room Parity Audit Pass (`teldrive v2.0.21` + `Mahmud0808/TeleDrive`)

Full parity matrix recorded in `docs/GAP-AUDIT.md`. Temporary reference clones under `/tmp/refs/` have been deleted (`ls: cannot access '/tmp/refs': No such file or directory`), and no reference files exist inside the workspace.

### Changes Implemented
| ID | File:Line | Summary |
| :--- | :--- | :--- |
| G-01 | `core/engine/src/main/kotlin/vaultline/engine/DriveEngine.kt:479,1305,1308,1345` | Wired `transferWaitQueue` + `transferDispatchLock` to enforce `settings.parallelFiles.coerceIn(1, 6)` |
| G-02 | `core/engine/src/main/kotlin/vaultline/engine/EnginePolicies.kt:24-30`, `TelegramOperations.kt:589` | Batched `uploadSaveFilePart` / `uploadSaveBigFilePart` RPCs by `clampUploadThreads(settings.uploadThreads)` (`1..16`) while keeping stream reads & hashes sequential |
| G-03 | `core/engine/src/main/kotlin/vaultline/engine/EnginePolicies.kt:32`, `TelegramOperations.kt:588` | Sized upload `ByteBudget` with `clampBufferBudgetBytes(settings.bufferBudgetMib)` (`16..256 MiB`) |
| G-04 | `core/engine/src/main/kotlin/vaultline/engine/DriveEngine.kt:299,1971`, `app/src/main/java/com/example/platform/BackgroundWorkers.kt:35` | Added `drainPendingDeletes()` (no-op under `readOnlyMode`) and periodic 6h `TrashPurgeWorker` |
| G-05 | `app/src/main/java/com/example/platform/BackgroundWorkers.kt:13,54-55` | Evaluated real `BatteryManager.BATTERY_PROPERTY_CAPACITY` and charging state in `BackupScheduleWorker` |
| A-01 | `core/engine/src/main/kotlin/vaultline/engine/EnginePolicies.kt:14`, `DriveEngine.kt:298,1961` | Added clean-room `ProxyFailoverPolicy.selectNext` + `rotateToNextProxy()` |
| Test | `core/engine/src/test/kotlin/vaultline/engine/GapAuditFixesTest.kt` | Unit tests covering `ProxyFailoverPolicy` rotation/wrap-around and `TransferConcurrencyPolicy` clamping (2 tests) |
| Lint | `app/src/main/java/com/example/ui/viewers/InAppPdfViewer.kt:90,225-230,295-303` | Hoisted `stringResource(...)` out of `LaunchedEffect` to fix 3 `LocalContextGetResourceValueCall` lint errors and switched progress counters to `mutableLongStateOf` |

### Fresh Verification Evidence (Latest Pass)
- **Unit & Robolectric Tests (`./gradlew test --console=plain` + `:app:testDebugUnitTest`):** **115 tests, 0 failures, 0 errors, 0 skipped** (includes `GapAuditFixesTest`, `NaturalSortAndFolderRollupTest`, `MtprotoAuditRegressionTest`, `ClientAuditRegressionTest`, `MainActivityIntentAndServiceTest`)
- **Android Lint (`./gradlew :app:lintDebug --console=plain`):** `BUILD SUCCESSFUL` — **0 errors, 102 warnings**
- **Debug APK (`app/build/outputs/apk/debug/app-debug.apk`):**
  - Build: `./gradlew :app:assembleDebug` -> `BUILD SUCCESSFUL`
  - Size: `34,612,995` bytes (`33.01 MiB`)
  - SHA-256: `d515afa16735469d04dadfda8489a603d8c011f5eee821ac4e3fff65498ca355`
  - Signature (`apksigner verify --verbose`): `Verifies` (APK Signature Scheme v2: `true`, signers: `1`)
  - Alignment (`zipalign -c -P 16 4`): `zipalign 16KB OK`
  - Native `.so` libraries (ELF64 `PT_LOAD`):
    - `lib/arm64-v8a/libandroidx.graphics.path.so`: `p_align=['0x4000', '0x4000', '0x4000']` (16 KB OK)
    - `lib/arm64-v8a/libsqliteJni.so`: `p_align=['0x4000', '0x4000', '0x4000', '0x4000']` (16 KB OK)
- **Static Hygiene:** **0 hits** for `TODO(`, `FIXME`, empty `onClick = {}`, `android.webkit`, `WebView`, `usesCleartextTraffic="true"`, `Math.multiplyHigh`, and **0 Material 2 imports** (excluding `androidx.compose.material.icons.*`).
- **Release APK (`:app:assembleRelease`):** Still **NOT BUILT / NOT VERIFIED** (no `my-upload-key.jks` or `KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_PASSWORD` env vars in container; prior R8 run timed out).
- **Live DC / Physical Device:** `UNVERIFIED` in this cloud container (no emulator, ADB, or Telegram DC credentials).


---

## 3. Bagian C — Audit 100% YouTube Music Client (BitChord × Aeri)

Audit mendalam seluruh client pemutaran YouTube Music (`app/src/main/java/com/example/music/`, 19 file) terhadap dua referensi utama: **BitChord** (`TeamBitChord/BitChord`, Kotlin/Android) dan **Aeri** (`grapedjuice/aeri`, Rust). MTProto 2.0 tidak disentuh. Semua perbaikan diverifikasi hanya melalui GitHub Actions (tanpa build lokal).

### Bug kritis & perbaikan utama

| Area | Bug lama | Perbaikan (referensi) |
| :--- | :--- | :--- |
| `MusicLibraryStore.save()` | Menghapus `music_library.json` **sebelum** rename; crash di celah itu / save bersamaan ke satu tmp menghapus liked, playlist, semua preferensi | Save terserialisasi `Mutex`, tmp unik + `fsync`, rotasi ke `.bak` sebelum replace; `load()` korup pulihkan dari `.bak` dan arsipkan file korup, tidak lagi diam-diam jadi snapshot kosong |
| Shuffle | Stateless: `skipNext` lempar dadu tiap kali, `skipPrevious` tidak bisa balik ke lagu terakhir | File baru `MusicQueueMath`: permutasi persisten berjangkar lagu berjalan (BitChord-style), dipakai `skipNext`/`skipPrevious`/`peekNextIndex`/gapless; mutasi antrean me-reset permutasi |
| Sleep timer | Mengurangi 1 dtk per tick `delay()` — jalan terus saat pause dan drift | Wall-clock `elapsedRealtime`, countdown hanya maju saat playing/buffering, update UI per detik |
| SponsorBlock | Mengirim `videoID` plaintext ke server; segmen `mute` ikut di-seek; tanpa cek durasi | Endpoint hash-prefix SHA-256 4-hex + filter `videoID` balik + hanya `actionType=skip` (Aeri), tiap segmen bawa `videoDuration`, `fitsDuration()` < 3 dtk sebelum skip |
| Client versions | iOS 20.10.4 / Android 20.10.38 / WEB_REMIX 2025 — pemicu 403/bot-check | Disamakan BitChord terkini: iOS 21.29.1, Android 21.26.364, ANDROID_MUSIC 8.39.42, WEB_REMIX `1.20260707.12.00`, WEB `2.20260708.00.00`, TVHTML5 `7.20260707.07.00`, UA Chrome/141 / Pixel 9 Pro |
| Loudness | Hanya `audioConfig.loudnessDb`; sering kosong sehingga normalisasi mati; gain clamp ±6 dB simetris | Fallback LKFS `trackAbsoluteLoudnessLkfs/perceptualLoudnessDb − loudnessTargetLkfs` (Aeri); gain `−loudnessDb×100` clamp `[−1500,+300]` mb (BitChord) |
| Download offline chunked | Server abaikan `Range` di offset > 0 → body penuh dari byte 0 ditempel ke file (korup permanen) | Verifikasi `Content-Range` start == offset; retry via `&range=`; tulisan per chunk dibatasi `requestedLen`; gagal bersih ketimbang korup |
| Streaming chunked | Selalu window 1 MiB | 512 KiB khusus `ANDROID_VR`/`TVHTML5_SIMPLY` via `sourceClient` (BitChord `rangeBytesFor`) |
| Race async ViewModel | Browse/home/search/detail tanpa token: respons lama menimpa layar baru; suggestions telat repopulate sehabis submit; rollback like/dislike wholesale menghapus toggle lain | Token request monotonik per surface, `suggestionsJob.cancel()` saat submit, guard query cocok, rollback bedah per-track |
| Crossfade | Segmen SponsorBlock tidak dimuat ulang di jalur promosi crossfade (segmen lagu lama nyangkut); shuffle mematikan total gapless/crossfade; dua player rebut audio-focus | `loadSponsorSegmentsFor(next)` saat promosi, shuffle-aware `peekNextIndex`, pemain lama lepas `handleAudioFocus` selama fade |
| Playlist detail | `distinctBy videoId` membuang entri duplikat sah (video sama dua kali di playlist user); hapus track menghapus semua salinan | Duplikat dipertahankan (browse + pagination + UI), hapus = satu occurrence (cocokkan `setVideoId` di akun) |
| Lyrics | BetterLyrics mencoba `api.betterlyrics.org` (Turnstile-walled) lebih dulu tanpa `d`/`al`; Unison tanpa durasi | `lyrics-api.boidu.dev` utama + `api.betterlyrics.org` fallback, param `d`/`al` (BitChord), Unison `&duration=` (Aeri) |
| HTTP dasar | `postJsonWithStatus`/`getString` melempar `IOException` mentah — crash di pemanggil tanpa `runCatching` (mis. like saat offline) | `IOException` → hasil gagal bersih `code=0` |
| WebView harvest | Tanpa timeout di jok processor; probe 2 kandidat sekuensial | `withTimeoutOrNull` 20 dtk di `processorScope` (Cancellation parent diteruskan, timeout sendiri lanjut fallback), probe paralel `asyncio`-style |
| Save ViewModel | `updateLibrary` launch IO tak terbatas per transform (slider EQ per tick) saling rebut file | Satu `saveJob` conflated membaca snapshot terakhir; flush sinkron terbatas di `onCleared()` |
| Layanan playback | `AudioDeviceCallback` ganda (Service + VM) me-refresh status dua kali | Service hanya urus auto-play Bluetooth; refresh tunggal di VM |
| UI lirik | Auto-scroll melawan geseran manual user | Follow-scroll mati saat user scroll, nyala lagi saat tap baris/ganti lagu (perilaku Aeri); state dialog login/save-name/new-playlist di-key agar tidak basi antar sesi |

### Unit test baru (target yang tadinya nol test di seluruh repo untuk area ini)

- `MusicQueueMathTest` — permutasi berjangkar, round-trip next/previous, wrap/no-repeat, deteksi permutasi basi.
- `SponsorBlockAndLoudnessTest` — filter tabrakan hash-prefix, buang `actionType=mute`, `fitsDuration`, prioritas `loudnessDb` vs fallback LKFS.

### Verifikasi CI (GitHub Actions, run `52976259832` debug + `52976892317` release)

- `:core:model:test :core:db:test :core:importer:test :core:engine:test :core:client:test :app:testDebugUnitTest` — **PASS** (termasuk 11 test baru).
- `:app:assembleDebug` — **PASS**.
- `:app:assembleRelease` (R8 + signing kunci sementara CI) — **PASS**.
- Workflow ditambah langkah diagnostik: ekor log gradle + hasil test XML dipublikasikan ke branch `ci-diagnostics` saat gagal (sudah dihapus setelah tidak diperlukan) karena log mentah tidak terjangkau dari sandbox.
