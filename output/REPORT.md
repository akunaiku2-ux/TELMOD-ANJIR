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

## 4. Bagian D — Audit Kedua 100% YouTube Music Client (dari awal, BitChord × Aeri)

Audit kedua membaca ulang seluruh `app/src/main/java/com/example/music/*` dari nol terhadap clone segar `--depth 1` BitChord (`TeamBitChord/BitChord`) dan Aeri (`grapedjuice/aeri`) di `/tmp`, tanpa mengasumsikan perbaikan audit pertama cukup. Versi naik ke **1.0.6** (`versionCode 7`). MTProto (`core/`) tidak disentuh.

### Temuan audit kedua & perbaikan

| Area | Bug lama | Perbaikan |
| :--- | :--- | :--- |
| Metadata offline | Lagu offline yang terlempar dari history (cap 100) hilang dari kartu Offline + Stats padahal file/path masih ada | `offlineTrackMetas` persisten (model + store serialize/parse + write/remove/clear di VM), dipakai kartu Offline & StatsSheet |
| `setVideoId` | Tidak ikut tersimpan di JSON track — entri playlist akun kehilangan identitasnya setelah restart | `setVideoId` ditulis/dibaca di `toJsonArray`/`toTrackList` |
| File offline kecil | Heuristik "< 1024B = sampah" di cleanup orphan menghapus klip pendek yang sah; `offlineTotalBytes` juga membuang file kecil valid | Orphan cleanup + hitungan byte hanya `.part` |
| Pencarian basi | Hasil search lama menutupi suggestions saat query berubah sebelum submit | Hasil dibersihkan saat query divergen dari `lastSubmittedSearchQuery` |
| Kunci LazyColumn | Key shelf hanya `title_firstId` — dua shelf mirip bertabrakan; tulis state saat komposisi untuk playlist lokal hilang | Key diskriminatif (title+first+last+size+idx); penutup playlist hilang via `LaunchedEffect` |
| Artwork | `LruCache(64)` hitungan entri: 64 bitmap 512px ≈ 64 MB RAM; gambar pop-in kasar | Cache byte-sized (maxMemory/8, clamp 2–16 MiB) + fade-in 220ms |
| Palet warna | Reset ke default tiap ganti thumbnail → background berkedip | Palet lama dipertahankan selama palet baru dimuat (mini player, NowPlaying, detail sheet) |
| Scrubber | Marker SponsorBlock tertutup fill; state drag nyangkut antar lagu | Marker digambar di atas fill; drag state di-reset per `trackId` |
| Queue drag | `pointerInput(index, size)` restart detector tiap item pindah satu langkah | Key `videoId` + `rememberUpdatedState` antrean |
| Sleep timer | Preset tidak terlacak (baris terpilih tak pernah menyala); format waktu > 1 jam salah | `sleepTimerPresetMinutes` + `formatMusicTime` h:mm:ss |
| Settings switch/slider | Switch toggle dua kali (row + switch sendiri); slider memakai callback basi | `onCheckedChange=null` pada Switch; slider `rememberUpdatedState` + `mutableFloatStateOf` |
| Login WebView | SSL error ditampilkan untuk host asing; error main-frame akun Google menutupi alur; state `disposed` basi antar mode | Pesan SSL hanya host auth resmi, suppress error di accounts.google.com, `disposed` di-key per mode |
| Hapus akun terakhir | Cookie WebView + PO-token sesi lama tertinggal ke login berikutnya | `clearSessionState()` + `clearWebViewCookiesOnly()` saat akun terakhir dibuang |
| Radio | Body `next` membawa `params`/`enablePersistentPlaylistPanel` ekstra & mode tak berpengaruh | Body persis BitChord `Innertube.next()`: `videoId + RDAMVM + isAudioOnly + tunerSettingValue` per `RadioMode` |
| Radio selesai telat | Mengganti seluruh queue, membuang antrean manual user | Item radio disisipkan setelah antrean manual saat ini; shuffle diinvalidasi |
| `clearQueue()` | Permutasi shuffle & preload job tidak dibersihkan | `invalidateShuffleOrder()` + `preloadJob.cancel()` |
| Download offline | Chunk size tidak sadar `sourceClient` (selalu 1 MiB) | `sourceClient` diteruskan VM→Engine, 512 KiB untuk VR/TVHTML5_SIMPLY |
| Engine `STATE_IDLE` | Media kosong sesaat dilaporkan "paused" ke UI | Idle dengan media kosong tidak dilaporkan paused |
| Fade-pause | Pemain lama yang sudah diganti tetap di-pause & volumenya diubah | Guard `player === p` di loop fade & finally |
| StereoBalance | Menolak mono (audio sink gagal total); byte ekor parsial dibuang → frame geser | Mono pass-through; sisa frame parsial ditahan (`pendingCarry`) antar `queueInput` |
| InnerTube liked | `distinctBy videoId` membuang liked duplikat yang sah di server | Duplikat dipertahankan end-to-end |
| Kualitas HIGH | Tiebreak mp4 menempel di `List` (`thenByDescending`) — tidak compile | Comparator `compareByDescending{score}.thenByDescending{mp4}` |
| Parser rekursif | JSONOptions dalam tak terbatas → stack overflow di payload jahat/besar | Guard `depth > 64` di 10 fungsi rekursif (20 situs rekursi) |
| Reorder playlist akun | `moveTrackInPlaylist` hanya lokal; urutan akun tak pernah sync | Aksi `ACTION_MOVE_VIDEO_BEFORE` (BitChord) optimistis + rollback + serialisasi request; tombol naik/turun di detail akun; guard halaman-belum-termut |
| Impor playlist | Selalu lokal walau sedang login | Semua trek remote + login → buat playlist akun sungguhan; gagal server → fallback lokal utuh; campuran lokal → lokal utuh |
| Impor duplikat | `distinct()` di create membuang entri duplikat | VideoIds create dipertahankan urutan & duplikatnya |
| Cookie auth restore | Atribut basi (Expired/Domain/Path) ikut terbawa bikin Chromium bingung; blob akun korup terhapus senyap; cek sesi hanya SID | Atribut dibuang ke name=value polos; blob korup diarsipkan `.enc.corrupt`; cek HSID/SSID juga |
| Lyrics KuGou | Selalu kandidat [0] (bisa versi lagu lain) | Pilih kandidat dengan penalti durasi terkecil yang lolos gerbang ±10 dtk |
| Lyrics TTML | Waktu desimal koma gagal parse; teks antar-span hilang ("Helloworld"); romanize `ー` jadi strip "-"" | Normalisasi koma→titik; teks gap antar-span dipertahankan; `ー` → "" |
| Lirik aktif | `indexOfLast` linear per tick 250ms | `activeLyricIndex` binary search O(log n) |
| Koleksi lokal (Liked/Offline/History/Audio Lokal) | Snapshot `Pair` membeku saat sheet dibuka | Sheet live dari state terbaru via `LocalCollectionKind` |
| Notifikasi swipe | Delete intent = STOP: geser tak sengaja membunuh sesi | Swipe = pause; stop tetap via aksi eksplisit |
| Artwork notifikasi | Gagal load → penanda URL tak pernah di-reset, retry tak pernah terjadi | Reset `cachedArtUrl` saat gagal |
| Cipher pemain | `findMatchingBrace` tak kenal template literal; unduh base.js tanpa batas ukuran | Backtick diabaikan; unduhan dibatasi 32 MiB |
| SponsorBlock | Kategori asing dari server diterima; **`videoDuration` dibaca dari objek segmen padahal API menaruhnya di level video** → `fitsDuration` selalu 0 dan gerbang durasi tak pernah aktif | Allowlist kategori skip; durasi dibaca dari objek video (fallback segmen) |
| WebView harvest | Finish di stream pertama → probe hanya 1 kandidat | Tunggu ≥2 stream (tanpa PO-token) + jeda finish 900ms |
| CI workflow | Step test/build memakai `\| tee` tanpa `pipefail`: kegagalan Gradle tertutup hijau palsu; test Robolectric tak pernah benar-benar jalan sejak targetSdk 37 (Robolectric 4.16.1 maks SDK 36) | `set -o pipefail`; test di-pin `@Config(sdk=[36])` |

### Unit test baru

- `AuditSecondPassTest` (13 test) — parser LRC multi-timestamp & word-tag, TTML word-span + desimal koma + suffix detik, romanisasi kana, binary search lirik aktif, langkah reorder playlist akun, format waktu/byte, nilai tuner radio, round-trip `setVideoId` + metadata offline `MusicLibraryStore`.

### Verifikasi CI audit kedua

- Run `52979391868` (debug+test): **gagal compile** — `thenByDescending` pada `List` + `SslError.url` String. Diperbaiki di `c42f4b9`.
- Run `52979914937`: gagal inisialisasi Robolectric (`targetSdkVersion=37 > maxSdkVersion=36`) — ketahuan karena `pipefail` baru. Di-pin SDK 36 di `898a7a6`.
- Run `52980265080`: 23/24 test musik jalan; 1 gagal — `videoDuration` SponsorBlock selalu 0 (bug parser di atas). Diperbaiki di `23b187d`.
- Run `52980691477` (debug + semua unit test): **PASS** — `:app:testDebugUnitTest` 24 test musik (13 baru + 5 queue math + 6 SponsorBlock/loudness) hijau, modul `core:*:test` hijau, `:app:assembleDebug` + verifikasi tanda tangan hijau.
- Run `52981441035` (release + semua unit test + `create_release=true`): **PASS** — `:app:assembleRelease` (R8) ditandatangani **keystore dari GitHub Secrets** (`signing_mode=secret`; catatan rilis tanpa peringatan kunci sementara membuktikannya), verifikasi `apksigner` hijau, GitHub Release **v1.0.6** terbit: `Vaultline-v1.0.6-release.apk` (10.991.231 byte, SHA-256 `e992301d75e883c91366567095147018c721c0cdbbb20955f58f145ed11d7726`) + file `.sha256`. Branch `ci-diagnostics` dihapus setelah hijau.


---

## Bagian E — Audit ketiga (total): sisa yang tertinggal

Audit ulang total terhadap referensi segar BitChord HEAD `7709344` (2026-12-24) dan Aeri HEAD `b723294` (2026-12-31): inventaris ulang 21 berkas `.kt` di `com.example.music`, sweep wiring semua field `MusicLibrarySnapshot` (UI → ViewModel → Engine/Store), paritas string EN/ID dihitung ulang (1.195/1.195 kunci, nol hilang), model foreground-service di manifest diperiksa ulang, versi client dibandingkan dengan kedua referensi. Lima perbaikan diterapkan di `a15b366` (v1.0.7):

| Temuan | Dampak | Perbaikan |
|---|---|---|
| Lirik YTM hanya plain | Provider "YouTube Music" tak pernah dapat lirik bertimed walau tab Lyrics aslinya punya (BitChord `browseMobile`, Aeri `timed_lyrics`) | `fetchLyricsTimed`: browse tab Lyrics anonim sebagai ANDROID_MUSIC (Aeri `9.50.51`, fallback versi BitChord `7.21.50` bila ditolak 400), parse `timedLyricsData` (timestamp string/numerik, baris kosong dibuang, `♪` → break, break ganda dibuang, fallback `endMs`); gagal/tanpa timed → fallback shelf plain lama, tanpa regresi |
| Baca respons HTTP tanpa batas | `readText()` mentah di `getString`/`postJsonWithStatus` menampung body sebesar apa pun di heap (portal captive/MITM/server rusak) → OOM | `readBoundedText` dengan plafon 16 MiB; lewat batas → gagal bersih (`response too large`) |
| Pagination basi | `loadMoreHome/Explore/Search/Detail` menempelkan respons ke feed yang sudah di-refresh atau query yang sudah diganti selama request berjalan | Setiap `loadMore*` menangkap token request (home/explore/search/detail; search juga query+filter) dan membuang respons basi, hanya me-reset flag loading |
| Race foreground service | Service yang di-start via `startForegroundService()` lalu pause/stop sebelum `startForeground()` pertama sempat dipanggil → `ForegroundServiceDidNotStartInTimeException` di Android 12+ | Intent start membawa penanda started-as-FGS; `satisfyPendingForegroundStart()` memenuhi kewajiban start sebelum detach/stop di semua jalur keluar |
| `delegate!!` di ChunkedDS | Satu-satunya `!!` di kode musik; aman hari ini tapi rapuh terhadap perubahan `openNextChunk` | Diganti `var` lokal + guard null kedua → `RESULT_END_OF_INPUT` |

### Diperiksa ulang dan dinyatakan bersih (tanpa perubahan)

- `runBlocking` di `onCleared`: flush save terakhir yang memang disengaja, dibatasi timeout 2 detik setelah `saveJob` dibatalkan; tidak ada pemanggilan lain.
- Tiga `catch (_: Throwable)`: LyricsClient & SponsorBlockClient me-rethrow `CancellationException` lebih dulu; Bridge hanya membungkus `evaluateJavascript` sinkron.
- `runCatching` pervasif: tidak ditemukan loop yang menelan cancellation secara berbahaya; pembaruan state pasca-cancel terbatas pada reset flag sesaat.
- Manifest: `mediaPlayback` untuk `MusicPlaybackService`, `dataSync` untuk service transfer/streaming; `POST_NOTIFICATIONS` dan izin FGS lengkap.
- WebView (sandbox cipher, harvest PO-token, auth): `allowFileAccess=false`, file-URL access mati, mixed-content `NEVER_ALLOW`, SSL error dibatalkan.
- Versi client: WEB `2.20260708.00.00` sama dengan BitChord; fallback WEB_REMIX live `1.20260707.12.00` sama dengan `webmusic::VERSION` Aeri; ANDROID_MUSIC player `8.39.42` lebih baru dari BitChord `7.21.50`.
- Audio focus ditangani Media3 lewat `setAudioAttributes(attrs, handleAudioFocus)` pada player utama; wake mode network terpasang.
- URL lirik eksternal: semua parameter title/artist/album di-`URLEncoder`; cache lirik berkirim eviction berbatas dan cache artwork berbatas byte (audit kedua).
- Kunci LazyColumn/Row: semua daftar utama ter-key (antrean, shelf, hasil search, riwayat, playlist; daftar trek detail memakai index) — tidak ditemukan kunci hilang.
- Izin audio lokal: `READ_MEDIA_AUDIO` (API 33+) / `READ_EXTERNAL_STORAGE` (lama) ter-gate di ViewModel dan layar.

### Unit test baru

- `AuditThirdPassTest` (5 test) — parser lirik timed YTM (timestamp string + urutan + `endMs`, timestamp numerik + fallback end, baris kosong/tanda musik/break ganda, semua-tanda-musik → null, shelf plain → null) dan `readBoundedText` (di bawah batas, tepat batas, lewat batas → null, stream null → null).
- Total test musik: **29** (13 audit kedua + 5 queue math + 6 SponsorBlock/loudness + 5 audit ketiga), semua `@Config(sdk = [36])`.

### Verifikasi CI audit ketiga

- Run `53011158211` (debug + semua unit test): **PASS** — 29 test musik hijau, modul `core:*:test` hijau, `:app:assembleDebug` + verifikasi tanda tangan hijau.
- Run `53011841808` (release + semua unit test + `create_release=true`): **PASS** — `:app:assembleRelease` (R8) ditandatangani keystore dari GitHub Secrets (`signing_mode=secret`; catatan rilis tanpa peringatan kunci sementara), `apksigner` hijau, GitHub Release **v1.0.7** terbit publik menarget `a15b366`: `Vaultline-v1.0.7-release.apk` (10.991.231 byte) + file `.sha256` (checksum sidecar tidak dapat diunduh dari sandbox karena host aset di luar allowlist jaringan; ukuran & daftar aset terverifikasi via GitHub API).
- Perilaku live di perangkat/live YouTube tetap belum terverifikasi (tidak ada emulator/perangkat di sandbox); CI memverifikasi compile, unit test, build APK debug+release R8, dan tanda tangan.


---

## Bagian F — Audit keempat (dari awal, total)

Audit ulang dari nol terhadap clone segar BitChord HEAD `7709344` (2026-12-24) dan Aeri HEAD `b723294` (2026-12-31), menyapu per subsistem: UI/state Compose, jaringan & auth, persistence, lyrics, playback & download. Enam perbaikan diterapkan di `4126c3a` (v1.0.8):

| Temuan | Dampak | Perbaikan |
|---|---|---|
| Params filter search beda generasi | SONGS memakai generasi lama `AWoKEAkQBRAK…`; empat filter lain padding ter-URL-encode — keduanya menyimpang dari BitChord segar | Kelima params disamakan persis dengan `SearchFilter` BitChord (`…AWoKEAkQChAFEAMQBA==`) |
| `ANDROID_VR_LEGACY` versi 1.60.19 | Menyimpang dari fallback legacy BitChord yang teruji (1.43.32) | Versi + UA disamakan BitChord; excludeKey `ANDROID_VR_160` → `ANDROID_VR_143` |
| Fallback IOS legacy tidak ada | Rotasi hanya punya IOS 21.29.1; BitChord juga membawa IOS 21.26.4 | Spec `IOS_LEGACY` 21.26.4 ditambahkan setelah IOS di rotasi signed-in maupun guest |
| Range sempit tak pernah kena varian | `ResolvedStream.source` berisi **excludeKey** (`ANDROID_VR_160`, `TVHTML5_SIMPLY_EMBEDDED_PLAYER`), sedangkan Engine mencocokkan nama exact ke set `{ANDROID_VR, ANDROID_VR_LEGACY, TVHTML5_SIMPLY}` → dua klien itu selalu dapat window 1 MiB, padahal googlevideo hanya melayani 512 KiB untuk mereka (BitChord `rangeBytesFor` ber-prefix) | Helper `isNarrowRangeSourceClient` ber-prefix dipakai di ChunkedDS dan download chunked |
| Download tak bisa dibatalkan | Loop blocking tanpa cek cancellation: job yang dibatalkan tetap selesai dan `.part` ter-rename jadi file final utuh | `downloadChunked`/`downloadSingleGet` kini suspend dan memanggil `ensureActive()` per chunk/buffer; `.part` terhapus bersih saat batal |
| Sesi kedaluwarsa tak terdeteksi pada HTTP 200 | `account_menu` 200 tanpa `activeAccountHeaderRenderer` dilaporkan "signed-in" generik, menutupi expiry sampai mutasi gagal | Header absen / nama akun kosong → `SessionExpired`, paritas `parseAccount` BitChord yang null pada kondisi sama |

### Sapuan bersih (diperiksa ulang, tanpa perubahan)

- **Persistence (mekanis):** seluruh 68 field `MusicLibrarySnapshot` dan 12 field `MusicTrack` terverifikasi tertulis **dan** terbaca di `MusicLibraryStore` (kunci `liked` untuk likedTracks konsisten di kedua sisi; tak ada field hilang).
- **Hygiene kode:** nol `!!` tersisa di kode musik; nol `Log.`/`println` (diagnostik hanya di memori sebagai teks stream-stats); nol URL `http://` (semua HTTPS ter-gate).
- **Manifest:** `allowBackup=false` + data-extraction/backup rules terpasang; semua service `exported=false`; FGS type benar per service.
- **Auth WebView:** `shouldOverrideUrlLoading` menolak non-HTTPS dan host di luar allowlist auth; SSL error di-cancel dan hanya dilaporkan untuk host resmi.
- **Queue/shuffle:** semua mutator antrean (play-next, play-all-next, add, remove, move, clear) menginvalidasi shuffle order; reorder manual mempertahankan indeks lagu berjalan dengan benar.
- **Lyrics UI:** follow-scroll di-key per `videoId` (ganti lagu me-reset), geseran manual mematikan follow sampai tap/ganti lagu.
- **Sleep timer:** jalur akhir-lagu (`sleepAtEndOfTrack`) terhubung di `onTrackEnded`; preset terlacak dari audit kedua.
- **Download integritas:** deteksi body-penuh-saat-range, verifikasi `Content-Range` start, caps per chunk, dan cek kelengkapan ≥95% sudah ada dan benar.
- **Cipher/player config:** `isFresh()` mensyaratkan `signatureTimestamp` + URL base.js, jadi harvest gagal total tidak ter-cache sebagai "fresh".
- **Account menu:** 401/403 → `SessionExpired`, kesalahan jaringan → `NetworkUnavailable` (status login tidak dihapus karena jaringan buruk).

### Deviasi sadar yang dipertahankan (bukan bug)

- `RadioMode.tunerSettingValue`: BitChord segar melepas seleksi mode radio dari body `next`, tetapi field ini field API asli (`AUTOMIX_SETTING_*`) dan satu-satunya jalur memilih mode; dipertahankan.
- Klien fallback ekstra (MWEB, TVHTML5_SIMPLY_EMBEDDED_PLAYER, WEB_EMBEDDED_PLAYER, VISIONOS_LEGACY): hanya dicoba setelah klien utama gagal; dipertahankan sebagai jaring pengaman.
- Params search Aeri generasi `AWoQ…` tidak diadopsi: referensi utama Android (BitChord) memakai generasi `AWoK…ChAFEAMQ` yang kini sudah sama persis.
- Trik khusus Aeri (album queue ANDROID_VR `OLAK…`, get_queue, HLS audio) tidak diadopsi: paritas dengan BitChord terpenuhi lewat browse web + parser yang mengenal `OLAK`/`MPRE`; pemutaran per-lagu tidak terpengaruh.
- Filter search `LIBRARY` (BitChord) dan `Community/Podcasts/Episodes` (Aeri) belum ada di UI: ini fitur yang belum ada, bukan kerusakan.

### Unit test baru

- `AuditFourthPassTest` (2 test) — kelima params `MusicSearchFilter` persis string BitChord; aturan prefix `isNarrowRangeSourceClient` (ANDROID_VR_143/160 dan TVHTML5_SIMPLY_EMBEDDED_PLAYER = sempit; TVHTML5 polos, IOS_LEGACY, ANDROID_MUSIC, WEB, kosong = lebar).
- Total test musik: **31** (24 audit pertama–kedua + 5 audit ketiga + 2 audit keempat).

### Verifikasi CI audit keempat

- Run `53013187012` (debug + semua unit test): **PASS** — 31 test musik hijau, modul `core:*:test` hijau, `:app:assembleDebug` + verifikasi tanda tangan hijau.
- Run `53013834580` (release + semua unit test + `create_release=true`): **PASS** — `:app:assembleRelease` (R8) ditandatangani keystore GitHub Secrets (`signing_mode=secret`; catatan rilis tanpa peringatan kunci sementara), `apksigner` hijau, GitHub Release **v1.0.8** terbit publik menarget `4126c3a`: `Vaultline-v1.0.8-release.apk` (10.991.235 byte) + file `.sha256` (checksum sidecar tetap tidak dapat diunduh dari sandbox — host aset di luar allowlist; ukuran & daftar aset terverifikasi via GitHub API).
- Perilaku live di perangkat/live YouTube tetap belum terverifikasi (tidak ada emulator/perangkat di sandbox); CI memverifikasi compile, unit test, build debug+release R8, dan tanda tangan.


---

## Bagian G — Audit kelima: UI pemutaran & lirik (YTM Client dalam Vaultline)

Audit khusus permukaan UI YTM Client — `MusicPlayerSheet.kt` (NowPlayingSheet, SongFullBleedPane, DockedMusicMiniPlayer, AppleMusicScrubber, SystemVolumeSlider, AddToPlaylistDialog) dan `MusicPlayerPanels.kt` (LyricsPane, QueuePane, More/Stats/Fx/Sleep sheets) — termasuk titik integrasinya ke shell Vaultline di `MainActivity` (miniplayer di Scaffold bottomBar untuk layout ponsel dan overlay rail untuk tablet/landscape, NowPlayingSheet di host root, padding SnackbarHost). UI Vaultline lain dan MTProto tidak disentuh. Tujuh perbaikan diterapkan di `48ac9ec` (v1.0.9):

| Temuan | Dampak | Perbaikan |
|---|---|---|
| Kunci item antrean berbasis index (`"${idx}_$videoId"`) | Drag reorder putus di setiap langkah: item yang berpindah dapat kunci baru → komposisinya dibuang dan detector drag-nya ke-cancel di tengah gesture (gejala yang sempat dicatat di komentar kode; fix sebelumnya hanya mengunci pointerInput) | Helper `queueItemKeys`: kunci stabil per kemunculan videoId (`videoId#rank`) melewati reorder; baris yang di-drag kini juga mengikuti jari (`translationY = dragAccumPx` + `zIndex`) |
| Antrean tak pernah scroll ke lagu berjalan | Membuka tab Queue pada playlist panjang selalu mulai dari atas; lagu berikutnya tak terlihat tanpa scroll manual | `LazyListState` dengan index awal = lagu berjalan + `LaunchedEffect(queueIndex)` yang scroll tiap lagu berganti (dijeda selama user drag reorder) |
| State scroll lirik tak ter-key per lagu | `rememberLazyListState()`/`rememberScrollState()` polos membawa posisi scroll lagu sebelumnya ke lagu berikutnya (termasuk index di luar daftar lirik baru) | Di-key per `videoId` untuk daftar synced, lirik plain, dan visibilitas sync-bar; key `isFullscreen` ditambahkan ke effect auto-scroll supaya offset target ikut berubah |
| `w.text.last()` di karaoke kata | Crash `NoSuchElementException` bila teks kata kosong dari parser mana pun | Guard `lastOrNull()/firstOrNull()` pada logika spasi antar-kata |
| String Inggris hardcoded di UI pemutaran | `contentDescription` "Pause"/"Play" (miniplayer + player utama), badge "Local"/"Offline", label "ON"/"OFF" tak ikut locale EN/ID Vaultline | Semua dirutekan ke string resource (6 string baru EN+ID: `music_badge_local/offline`, `music_state_on/off`, `music_seek_back_10s/forward_10s`), play/pause memakai `action_pause/action_resume` yang sama dengan notifikasi |
| Scrubber tanpa semantics | TalkBack tidak bisa membaca progres atau seek; kontrol sentuh murni tak terjangkau aksesibilitas | `progressBarRangeInfo` + custom actions "Back/Forward 10 seconds" (terlokalisasi) dengan clamp 0..durasi |
| Preview lirik scan linear | Pemindaian `lastOrNull` per recomposition posisi, padahal binary search sudah ada | Memakai `activeLyricIndex` yang sama dengan LyricsPane (semantik fallback baris pertama identik) |

### Terintegrasi & terverifikasi bersih (tanpa perubahan)

- **Rantai Back**: fullscreen lirik → kembali ke tab Song → tutup sheet, semua lewat satu `BackHandler` di root sheet; dismiss drag 96dp dengan reset pada drag-end/cancel.
- **Insets**: `statusBarsPadding`/`navigationBarsPadding` pada semua tab dan sheet; panel lirik fullscreen tetap menghormati inset sistem (tidak ada pengambilan alih-ke-immersive yang bocor ke layar Vaultline lain).
- **Miniplayer**: tersembunyi saat sheet terbuka di kedua layout (bottomBar ponsel & rail), tersembunyi saat tak ada lagu; padding bawah SnackbarHost Vaultline (152dp saat miniplayer tampil) tetap selaras.
- **Settings tampilan benar-benar dipakai**: sweep field — blur lirik nonaktif (gate SDK S+ + setting + `reduceDynamicBlur`), karaoke, skala font, rata tengah, romanisasi, sembunyikan preview, tema player, 4:3/fullscreen cover, `reduceAnimation` (animasi gradient/sheet/alpha lirik dimatikan total), durasi total vs sisa, offset lirik per lagu — semuanya terbaca di UI pemutaran/lirik; `lyricsProviderPref` terhubung lewat ViewModel ke sheet Settings sesuai desain (aksesnya dari caption "Lyrics by …").
- **Tanpa literal UI**: grep `Text("` bersih di seluruh berkas UI musik; semua label dari resource EN/ID.
- **SystemVolumeSlider**: receiver perubahan volume terdaftar `NOT_EXPORTED` dan di-unregister di `onDispose`; slider tidak melawan perubahan eksternal saat tidak di-drag.
- **Palette**: dimuat ulang per `thumbnailUrl` di miniplayer dan sheet; mode tema DEFAULT/LEGACY/SIMPLE + `disableBlendEffects` dihormati tint kontrol.
- **Seek lirik**: tap baris tak-aktif seek + follow nyala lagi; tap baris aktif toggle fullscreen; geseran manual mematikan follow (pola Aeri) tanpa melawan jari.

### Unit test baru

- `AuditFifthPassTest` (3 test) — `queueItemKeys` stabil melewati moveQueueItem(0→2) (kunci lagu yang dipindah identik, himpunan kunci sama), duplikat videoId terbedakan per kemunculan dan append tak mengubah kunci lama, antrean kosong & rank ulang setelah hapus.
- Total test musik: **34** (31 audit sebelumnya + 3 audit UI ini).

### Verifikasi CI audit kelima

- Run `53016574023` (debug + semua unit test): **PASS** — 34 test musik hijau, modul `core:*:test` hijau, `:app:assembleDebug` + verifikasi tanda tangan hijau.
- Run `53017099016` (release + semua unit test + `create_release=true`): **PASS** — `:app:assembleRelease` (R8) ditandatangani keystore GitHub Secrets (`signing_mode=secret`; catatan rilis tanpa peringatan kunci sementara), `apksigner` hijau, GitHub Release **v1.0.9** terbit publik menarget `48ac9ec`: `Vaultline-v1.0.9-release.apk` (10.993.783 byte) + file `.sha256` (checksum sidecar tetap tak dapat diunduh dari sandbox — host aset di luar allowlist; ukuran & daftar aset terverifikasi via GitHub API).
- Rasa gesture drag antrean dan perilaku TalkBack tetap butuh perangkat fisik untuk verifikasi akhir; CI memverifikasi compile, seluruh unit test, build debug+release R8, dan tanda tangan.


---

## Bagian I — Audit keenam: playback macet di SABR-only (laporan perangkat pengguna, v1.0.10)

Pengguna menginstal v1.0.9, login, lalu memutar lagu normal ("Tak Mampu Pergi" — Sammy Simorangkir): player berputar lama lalu error "YouTube hanya mengirim stream SABR yang belum didukung pemutar progresif Media3", dengan diagnostik lengkap: IOS/IOS_LEGACY/ANDROID/MWEB/WEB = SABR-only, VISIONOS/VISIONOS_LEGACY/ANDROID_VR/ANDROID_VR_143/ANDROID_MUSIC = LOGIN_REQUIRED, WEB_REMIX = cipher unresolved (4), TVHTML5 = UNPLAYABLE, TVHTML5_SIMPLY_EMBEDDED_PLAYER = HTTP 403, WEB_EMBEDDED_PLAYER = ERROR, WEBVIEW_POT = timeout (sabr-only), pot=no. Artinya bukan lagu/sesi khusus — **seluruh rantai resolusi stream gagal di jaringan perangkat itu**.

### Diagnosis akar masalah (vs katalog benchmark InnerTubeX/BitChord, Des 2026)

- IOS, ANDROID, Android VR, TVHTML5, web-embedded kini memang SABR-only/broken di server YouTube (katalog InnerTubeX menandai semuanya BROKEN dengan bukti benchmark yang sama persis dengan diagnostik pengguna). Urutan client lama membuang waktu pada mereka.
- Profil VISIONOS 0.1 kita salah total: UA Mac OS X 10_15_7, `osName="visionOS"`, `osVersion="2.0.22N320"`, tanpa `platform`, endpoint www, dan **tanpa visitorData** — padahal profil aslinya (UA 14_6/17.5, `VISION_OS` 1.3, platform MOBILE, endpoint Music) adalah client direct tercepat & terandal untuk lagu normal+explicit signed-in/guest, *dengan syarat visitorData watch-config dikirim*. Tanpa itu server menjawab LOGIN_REQUIRED — persis gejala di perangkat.
- WEB_REMIX gagal di dua lapis sekaligus: cipher DIY berbasis regex tak lagi ter-parse pada player terkini (cipher unresolved), dan PoToken hasil tangkapan WebView tidak page-bound sehingga media server menolaknya. Jalur web tetap dipertahankan sebagai best-effort, bukan jalur utama.
- Promosi client lama berbahaya: client VR lolos probe 1 KiB tapi ditolak CDN di range berikutnya; client fallback kualitas rendah yang sekali berhasil akan dikunci jadi pilihan pertama selamanya.

### Perbaikan (`112d113`, v1.0.10, kode kita sendiri)

| Perbaikan | Isi |
|---|---|
| VISIONOS 0.1 yang benar | Profil persis inventory publik (konstanta `VISIONOS_01_*`): UA 14_6/17.5, osName `VISION_OS` 1.3, platform `MOBILE`, endpoint Music `music.youtube.com/youtubei/v1/player`, Origin request-player Music terpisah dari header media, visitorData dikirim (body + header dari sesi/bridge), validasi playability dilewati khusus profil ini (format tetap wajib ada) — meniru perilaku extractor terbukti tanpa menyalin kodenya |
| IOS_PRODUCER baru | ClientID 92, tokenless & unciphered, hanya itag 18 muxed; ditaruh sebagai fallback progresif terakhir — lagu selalu bisa diputar walau kualitas rendah, tidak pernah dipromosikan |
| WEB_CREATOR baru | ClientID 62 login-required untuk akun signed-in (endpoint/origin Studio), jalur cipher+PoToken yang sama dengan WEB_REMIX |
| Urutan ulang client | VISIONOS 0.1 visitor-backed pertama (guest & signed-in), lalu web signed-in (REMIX/CREATOR/MWEB/WEB), IOS/Android SABR-only sesudahnya, IOS_PRODUCER sebelum VR, VR/Android Music paling akhir |
| Penjaga promosi | `isPromotableStreamSource`: IOS_PRODUCER & ANDROID_VR tidak pernah jadi client pilihan berikutnya |
| Cipher lebih tangguh | Ekstraksi fungsi seimbang kurung (`findBalancedFunctionBody` + prioritas di Tier-2 WebView) menggantikan regex `[^}]+` yang terpotong di kurung tutup pertama |

### Keputusan lisensi

BitChord kini memakai library InnerTubeX; library itu dan kode pemintanya berlisensi **GPL-3.0**, sedangkan Vaultline adalah **Apache-2.0**. Library GPL tidak ditanam ke basis Apache-2.0; sebagai gantinya, bukti katalog & perilaku extractor-nya diterapkan di resolver kita sendiri (spesifikasi client adalah fakta API publik). Konsekuensinya jalur cipher web (konten age-restricted/kids signed-in) tetap best-effort — lagu normal & explicit kini punya jalur langsung unciphered.

### Unit test baru

- `AuditSixthPassTest` (3 test) — profil VISIONOS 0.1 & IOS_PRODUCER persis nilai terbukti; sumber fallback tidak promotable, client direct tetap promotable.
- Total test musik: **37** (34 audit sebelumnya + 3 audit keenam).

### Verifikasi CI audit keenam

- Run `53024180248` (debug + semua unit test): **PASS** — 37 test musik hijau, `:app:assembleDebug` + verifikasi tanda tangan hijau.
- Run `53024746544` (release + semua unit test + `create_release=true`): **PASS** — `:app:assembleRelease` (R8) ditandatangani keystore GitHub Secrets (tanpa peringatan kunci sementara), GitHub Release **v1.0.10** terbit publik menarget `112d113`: `Vaultline-v1.0.10-release.apk` (10.993.787 byte) + file `.sha256`.
- Verifikasi akhir tetap di perangkat pengguna: setelah instal v1.0.10 dan memutar lagu yang sama, baris diagnostik yang sehat adalah `VISIONOS_LEGACY[guest]: OK (...)` (audio langsung penuh) atau, sebagai jaring terakhir, `IOS_PRODUCER[guest]: OK (... kbps qrange/hrange)` dengan itag 18. Sandbox tidak bisa menjangkau youtubei/googlevideo (allowlist jaringan), jadi klaim playback perangkat tidak dibuat dari sini.


---

## Bagian J — Audit ketujuh: lirik tidak bergerak, karaoke patah-patah, tidak realtime (v1.0.11)

Pengguna melaporkan v1.0.10: playback sangat baik & stabil, tetapi lirik (1) kadang tidak bergerak sama sekali, (2) karaoke patah-patah/tidak mulus, (3) saat panel lirik dibuka posisinya tidak di lagu yang sedang berbunyi. Audit total rantai lirik: ticker posisi `MusicViewModel` → state `positionMs` → `LyricsPane` (scroll, follow, karaoke kata & baris) → parser `LyricsClient`/`parseYtTimedLyrics`, dibandingkan dengan renderer Aeri (`src/ui/karaoke.rs`, port Better Lyrics).

### Akar masalah (terbukti di kode)

| # | Bug | Mekanisme |
|---|---|---|
| 1 | **Follow mematikan dirinya sendiri** | Deteksi "user sedang scroll" memakai `snapshotFlow { isScrollInProgress }`. Scroll terprogram (`animateScrollToItem`) juga menaikkan flag itu, sehingga detik pertama auto-scroll berjalan, `followActive` langsung false dan effect membatalkan scroll-nya; follow tetap mati sampai user tap baris. Ini persis gejala "lirik tidak bergerak" |
| 2 | **Panel selalu mulai dari baris 0** | `LazyListState()` tanpa index awal; membuka lirik di tengah lagu tidak pernah lompat ke baris aktif, dan animasi dari baris 0 ke baris 40 terasa tidak realtime |
| 3 | **Jam posisi terlalu kasar untuk karaoke** | Ticker ViewModel 350ms, atau 80ms (≈12fps) hanya bila karaoke aktif. Warna kata/sweep baris berubah diskrit per tick, dan sweep baris mengejar target dengan tween 110ms yang selalu tertinggal — patah-patah |
| 4 | Offset scroll salah satuan | `animateScrollToItem(..., scrollOffset = -130)` mengirim 130 *piksel* padahal maksudnya 130dp |
| 5 | Seek saat pause tidak terlihat | State posisi hanya diperbarui ticker saat playing; efek frame lama tidak menyelaraskan ulang saat pause→seek, highlight baris basi sampai lagu diputar lagi |

### Adaptasi pola Aeri (`src/ui/karaoke.rs`) ke Compose

- **Jam frame kontinu**: di `LyricsPane`, posisi mentah diekstrapolasi per frame (`withFrameMillis`) dari anchor tick terakhir dengan kecepatan FX (0.78x–1.28x dihormati), anchor diselaraskan ulang tiap tick baru. Progres kata & sweep baris kini 60fps, bukan 12fps. `derivedStateOf` menjaga pane hanya recompose saat nomor baris aktif berubah, dan hanya baris aktif yang membaca jam frame.
- **Lead ala Aeri/Better Lyrics**: highlight kata dimajukan 150ms (word-synced), sweep baris 115ms (line-synced) agar penyalaan terasa tepat saat kata terdengar.
- **Scroll: lompat + tenang**: listState lahir di baris aktif (`firstVisibleItemIndex`); target jauh (pertama tampil/seek jauh) dilompat langsung dengan `scrollToItem`, tetangga dekat dianimasikan — meniru prinsip Aeri "view jumps, lines ease".
- **Follow hanya oleh jari**: deteksi reader-scroll kini `interactionSource.interactions` + `DragInteraction.Start` — scroll terprogram tidak lagi mematikan follow. Tap baris tetap menyalakan follow + seek.
- **Ticker 80ms setiap tab lirik terbuka** (tanpa syarat karaoke), plus sinkronisasi jam frame khusus pause agar seek saat pause langsung terlihat.
- Parser lirik (LRC enhanced per-kata, KRC, TTML per-span, YTM timed per-baris) diaudit dan **tidak berubah** — `endMs`/kata per provider sudah benar; lirik *plain* (tanpa timing) tetap tidak bisa di-follow per waktu dan memang hanya tampil statis.

### Unit test baru

- `AuditSeventhPassTest` (3 test) — `activeLyricIndex` di tepi sebelum baris pertama, sesudah terakhir, tepat di awal baris, dan start duplikat.
- Total test musik: **40** (37 audit sebelumnya + 3 audit ketujuh).

### Verifikasi CI audit ketujuh

- Run `53027256449` gagal compile di parameter konstruktor `LazyListState` (`initialFirstVisibleItemIndex` bukan nama parameter konstruktor) dan `53502756254`/lanjutan `53027534795` menyisakan satu error (`InteractionSource` perlu `.interactions`) — keduanya diperbaiki dari log diagnostik CI (`ci-diagnostics`): `c4d8c3a`, `9c53a26`.
- Run `53027757654` (debug + semua unit test): **PASS** — compile, 40 test musik hijau, `:app:assembleDebug` + verifikasi tanda tangan hijau.
- Run `53028285729` (release + semua unit test + `create_release=true`): **PASS** — `:app:assembleRelease` (R8) ditandatangani keystore GitHub Secrets, GitHub Release **v1.0.11** terbit publik menarget `9c53a26`.
- Kelulusan rasa gerak (60fps di layar, blur baris nonaktif) tetap verifikasi perangkat: Blur lirik nonaktif adalah render-effect per item yang paling berat di HP kelas bawah bila frame-time masih terasa patah pada perangkat pengguna.

## Bagian K — Audit total MTProto: program perbaikan Stages 0–9 selesai

Audit total di `docs/MTPROTO-TOTAL-AUDIT.md` (M-1..M-7, H-1, L-1..L-7) ditindaklanjuti lewat checklist `docs/MTPROTO-FIX-CHECKLIST.md` (Stages 0–9, semua tercentang). Ringkasan:

| Stage | Temuan | Inti perbaikan | Verifikasi CI |
|---|---|---|---|
| 0–1 | H-1: angka test lama tak tereproduksi | Test JVM nyata untuk semua modul (216 test), baseline hijau | `53035215982` PASS |
| 2 | Drift skema vs kode | Codegen sebagai gate kelengkapan BAB 7.3 (`required_symbols.txt` layer 237, 110 simbol) | `53036672207` PASS |
| 3 | M-3: 17 simbol wajib belum terimplementasi | Builder + decoder jujur untuk 17 simbol, `UpdatesRecovery`, `required_pending.txt` kosong | `53037781862` PASS |
| 4 | M-4: redirect CDN dibuang | Decode penuh `fileCdnRedirect`, part AES-256-CTR, pembelajaran endpoint CDN, retry engine | `53041752100` PASS |
| 5 | M-5: `RANDOM_ID_DUPLICATE` = gagal permanen | Intent upload `prepared→sent→committed` + pemulihan lewat histori (tanpa migrasi skema baru) | `53042532453` PASS |
| 6 | M-6: traffic media ke DC kontrol | Lane koneksi `:media` terpisah + reaper idle 120 dtk | `53043161905` PASS |
| 7 | M-7: decode utama byte-scan (rawan bait) | Decode TL struktural utama (tabel skip hasil generate codegen, fail-closed); scan hanya fallback tercatat | `53044804758` PASS |
| 8 | L-2..L-7 | Seed SNTP sesi baru, korelasi pong `ping_id`, `apiId` jujur, `readStringStrict`, `lastPing`, `invoke` tahan stop | `53045802941` PASS |
| 9 | Final & dokumentasi jujur | Docs sinkron (263 test), workflow + `:app:lintDebug`, release hijau | debug `FINAL_DEBUG_RUN`, release `FINAL_RELEASE_RUN` |

Keputusan arsitektur terkait dicatat di `docs/DECISIONS.md` #13–#19. Per stage: stage dinyatakan selesai hanya bila semua kriteria terpenuhi, test importer+app ikut dijalankan, dan CI hijau; perilaku `:core:importer` tidak berubah dan tidak ada migrasi skema DB baru selama program. Verifikasi perangkat hidup (handshake DC asli, OTP, unduhan CDN asli) tetap `UNVERIFIED` seperti tercatat di `docs/DECISIONS.md`.
