<<<VAULTLINE_STAGE_04_PROMPT_BEGIN>>>

# VAULTLINE TELEGRAM CHAT CLIENT — MASTER PROMPT STAGE 4 OF 5

# Scope: Parallel Chunk-Aligned Hash-Verified CDN Media Engine, Rich Attachment Uploads & Albums, Zero-Reupload Vaultline→Chat Sharing, Voice Notes (API 26–37 Safe + Waveform + YTM Audio Focus Handoff), Video Notes, GIFs & Stickers (16 KB Safe), Firebase-Free Notifications (Optional UnifiedPush + Adaptive Background Sync), Chat Media Cache Manager, Byte-for-Byte Archival & Full GitHub Actions Delivery



You are acting as a Principal Android Architect, MTProto 2.0 Media/CDN Systems Engineer, Android Audio/Media3 Engineer, Jetpack Compose Material 3 Expressive Specialist, Security & Privacy Engineer, QA Auditor, and Release/CI Engineer operating inside **`akunaiku2-ux/TELMOD-ANJIR` (Vaultline)**.



---



## CRITICAL RULE A — STAGE BOUNDARY (STAGE 4 ONLY — DO NOT DO STAGE 5!)



Vaultline's native Telegram chat client is built across **5 strictly separated stages**.



- **YOUR ASSIGNMENT RIGHT NOW IS 100% STAGE 4 ONLY — FINISH STAGE 4 COMPLETELY (ZERO PARTIAL WORK, ZERO HALF-WIRED MEDIA, ZERO FAKE BUTTONS).**

- **DO NOT** implement, prototype, or scaffold **Stage 5**:

  - **NO Stage 5 Voice/Video Calls** (`tgcalls` / WebRTC / VoIP signaling!).

  - **NO Stage 5 Secret Chats** (E2EE DH ratcheting / `messages.requestEncryption`!).

- Record ONLY a brief status reminder inside `docs/chat-stages/STAGE-TRACKER.md` stating that **Stage 5 remains `NOT_STARTED`** (optional final stage for WebRTC calls & Secret Chats).



---



## CRITICAL RULE B — BYTE-FOR-BYTE PROMPT ARCHIVAL & CONTEXT-LOSS RECOVERY (MANDATORY!)



1. **Archive THIS exact prompt verbatim — byte-for-byte, zero summarization, zero paraphrasing, zero omission, zero editing — to:**

   `docs/chat-stages/STAGE-04-MASTER-PROMPT.md`

   - Copy **every single character** from `<<<VAULTLINE_STAGE_04_PROMPT_BEGIN>>>` through `<<<VAULTLINE_STAGE_04_PROMPT_END>>>` (inclusive!).

   - Verify integrity with `wc -l`, `wc -c`, and `sha256sum docs/chat-stages/STAGE-04-MASTER-PROMPT.md` and record exact values inside `docs/chat-stages/STAGE-04-EVALUATION.md` and the final report.

   - **Truncation safeguard:** if the prompt you received was truncated or missing `<<<VAULTLINE_STAGE_04_PROMPT_END>>>`, **STOP IMMEDIATELY** and report truncation honestly instead of inventing missing text!



2. **Update `docs/chat-stages/STAGE-TRACKER.md`** (brief roadmap bookmark ONLY — zero technical specs for Stage 5!):

   - Verify `Stages 1–3` statuses from live repo evidence first.

   - Mark `Stage 4` = `IN_PROGRESS` initially, updating to `COMPLETE` only after PR merge + post-merge CI + APK verification.

   - Keep `Stage 5` explicitly marked **`NOT_STARTED`** *(reminder: optional Stage 5 remains unstarted!)*.

   - Record links to `STAGE-04-MASTER-PROMPT.md`, `STAGE-04-EVALUATION.md`, working branch, PR URL, merge commit SHA, CI run URLs, release tag, and APK details.



3. **Create `docs/chat-stages/STAGE-04-EVALUATION.md`:**

   - Requirement-by-requirement matrix copying **every requirement ID** (`S4-R01` ... `S4-R28`) with columns:

     `Req ID` | `Requirement` | `Status (PASS | FAIL | BLOCKED)` | `Exact File & Line Evidence` | `Test / CI Proof` | `Notes`

   - Include a 5-line **"Context-Recovery Quick-Start"** block at top so any fresh AI session reads `STAGE-TRACKER.md` → `STAGE-04-MASTER-PROMPT.md` → `STAGE-04-EVALUATION.md` + `git status`/`git log -n 10` before resuming!



4. **Commit all three files inside the Stage 4 PR!**



---



## 0. NON-NEGOTIABLE GUARDRAILS, 16 KB SAFETY, LICENSE & ToS §1.4



- **`S4-R01` Stage 1–3 Prerequisite Gate:** Read `docs/chat-stages/STAGE-TRACKER.md`, `STAGE-01-EVALUATION.md`, `STAGE-02-EVALUATION.md`, `STAGE-03-EVALUATION.md`, and `.agents/skills/vaultline-chat/SKILL.md` FIRST. Verify Stages 1–3 (5-tab dock, scoped `WriteGate`, `core/chat` sync + SQLite `STRICT`/WAL/FTS5, `Save to Vaultline`, idempotent outbox, interactive Telegram-bubble UI, bots, reactions, polls, comments, multi-account switcher) exist and pass on the live base branch! *(Stop honestly if unmerged or critically broken!)*

- **`S4-R02` Host Isolation:** Do NOT break or regress Vaultline's cloud catalog, `core/importer`, `core/botpool`, `core/downloader-http`, `core/downloader-bt`, `core/sync`, `core/stream` (`LoopbackRangeServer`), `core/engine` (`DriveEngine`), `core/transfer`, Keystore/StrongBox + Tink `XChaCha20Poly1305` sealing, `Beranda`, `Berkas [Folder | Galeri]` (independent scroll/filters/thumbnails/viewers), `Musik` (YTM, Close `X` Mini-Player, Now Playing, Aeri-grade Lyrics, MediaSession), or `Alat`. **Zero Firebase, zero Google Play Services push, zero analytics, zero telemetry, zero remote runtime font fetches!**

- **`S4-R03` Scoped `WriteGate` Enforcement (In `core/chat`, Not Just UI!):**

  - **Every** Stage-4 chat-send/device RPC (`messages.sendMedia`, `messages.sendMultiMedia`, `upload.saveFilePart`, `upload.saveBigFilePart`, `messages.saveGif`, `messages.installStickerSet`, `account.registerDevice`, `account.unregisterDevice`, Vaultline → Chat share!) MUST check **`ChatWriteGate`** (`WriteScope.CHAT`) **fail-closed**! *(Note: `account.registerDevice` / `unregisterDevice` for notifications may use `ChatWriteGate` OR explicit user opt-in notification consent toggle — keep strictly opt-in and never register silently!)*

  - **Chat → Drive** forwards/saves MUST **still** strictly require **`DriveWriteGate`** (`WriteScope.DRIVE`)!

  - **Media downloads & thumbnail viewing** remain allowed even when write gates are `LOCKED` (strictly read-only!).

- **`S4-R04` 16 KB Page Size & `minSdk = API 26` Safety:**

  - Vaultline ships `arm64-v8a` with **16 KB page-size compatibility**, `minSdk = API 26`, `targetSdk`/`compileSdk = API 37`, JDK 21, Gradle Wrapper 9.3.1, and Robolectric!

  - Do **NOT** introduce any unaligned native `.so` C/C++ library (e.g., arbitrary prebuilt `libvpx`/`tlottie` binaries that fail 16 KB ELF alignment or inflate APK recklessly!).

  - **`MediaRecorder.AudioEncoder.OPUS` + `OutputFormat.OGG` requires API 29+ (`Build.VERSION_CODES.Q`)!** Guard strictly with API checks and provide a safe **API 26–28 fallback** (never crash with `NoSuchFieldError` / `IllegalStateException`!).

- **`S4-R05` Clean-Room License (`Apache-2.0`), Telegram ToS §1.4 & Privacy/Security:**

  - Vaultline is **Apache-2.0**. `monogram-android/mono-rs` and `monogram-android/monogram` are **GPL-3.0**. `forkgram/TelegramAndroid` is **GPL-2.0**. `Mahmud0808/TeleDrive` and `UnifiedPush/android-connector` are **Apache-2.0**.

  - Clone external reference repos strictly into `/tmp/vaultline-chat-s4-refs/` (`--depth 1`), inspect `LICENSE`/`NOTICE` first, write **100% original Kotlin/Compose code**, **ZERO verbatim GPL copying**, **ZERO committed third-party screenshots**, and delete `/tmp/vaultline-chat-s4-refs/` in cleanup!

  - **ToS §1.4:** ZERO Ghost Mode, ZERO read/online/typing tampering, ZERO Anti-Delete / retaining TTL or view-once media beyond server deletions! Strictly honor **`FLOOD_WAIT_X`** & **`SLOWMODE_WAIT_X`**!

  - **Secret & Media Hygiene:** NEVER log raw `auth_key`, session bytes, cookies, `access_hash`, CDN `encryption_key`/`encryption_iv`/`file_token`, UnifiedPush endpoints/secrets, proxy passwords, or signed URLs! Treat Telegram **CDN DCs as untrusted enemy territory** — ALWAYS verify **SHA-256 `file_hashes`** before accepting decrypted bytes!

- **`S4-R06` Design, EN/ID & CI Integrity:**

  - Follow `docs/DESIGN.md`, `.agents/skills/vaultline-ui/SKILL.md`, and `.agents/skills/vaultline-chat/SKILL.md` (TeleDrive-calibrated proportions, M3 Expressive grouped geometry, `16.dp` gutter, `>= 48.dp` targets, `heightIn(min = ...)`, `tnum`, `codeMono`, Light/Dark/AMOLED & dynamic palette >= 4.5:1, API 37 `PredictiveBackHandler` & edge-back safety, `SaveableStateHolder` scroll persistence!).

  - 100% English & Bahasa Indonesia string parity; zero hardcoded user-facing copy!

  - Never weaken/skip tests, suppress lint blindly, disable signing, alter secrets, bypass branch protection, or force-push `main`.



---



## PHASE 1: FULL CODEBASE READING + `core.telegram.org` RESEARCH + REFERENCE CLONING



**`S4-R07` NO implementation edits until Phase 1 is 100% completed!**



1. **Read 100% of Related Live Vaultline Code:**

   - Git state (`git status`, `git log -n 25`, tags, releases, **ALL open PRs**), `.github/workflows/*`, `scripts/trigger-release.sh`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, `AGENTS.md`, ALL `.agents/skills/*`, `docs/chat-stages/*`, `docs/DESIGN.md`, `docs/UI-FEATURE-PARITY.md`, `docs/security.md`.

   - Read **ALL** of `core/chat/**`, `core/tl/**` (note exact declared `layer`!), `core/tl-codegen/**`, `core/mtproto/**`, `core/client/**`, `core/stream/**` (`LoopbackRangeServer`), `core/transfer/**` (existing chunking/resume/hash verify!), `app/` Chat UI / composer / bubbles / outbox / `Berkas [Folder | Galeri]` / thumbnail cache / YTM `AudioFocus` controller / `Settings` → `Penyimpanan`, `res/values*/strings.xml`, and Stage-3 tests!

2. **Mandatory Web Research (`core.telegram.org` Matching Vaultline's Exact `layer` + UnifiedPush!):**

   Verify EXACT constructor IDs, `#flags` bits, parameter order, return types, and RPC errors for:

   - `upload.getFile` (4 KB / 1 KB `precise` alignment, `1 MB` boundary rule, `offset / 1MB == (offset + limit - 1) / 1MB`, `FILE_REFERENCE_EXPIRED`!)

   - `upload.fileCdnRedirect` (`dc_id`, `file_token`, `encryption_key`, `encryption_iv`, `file_hashes: Vector<FileHash>`)

   - `upload.getCdnFile`, `upload.reuploadCdnFile`, `upload.getCdnFileHashes`, `fileHash` (AES-256-CTR decrypt + SHA-256 block verification!)

   - `upload.saveFilePart` (`<= 10 MB` → `inputFile` w/ MD5) & `upload.saveBigFilePart` (`> 10 MB` → `inputFileBig`)

   - `messages.sendMedia`, `messages.sendMultiMedia`, `inputSingleMedia`, `inputMediaUploadedPhoto`, `inputMediaUploadedDocument`, `inputMediaPhoto`, `inputMediaDocument` (for **zero-reupload Vaultline→Chat!**), `documentAttribute*` (`filename`, `video`, `audio` with `voice` + `waveform`, `animated`, `sticker`, `imageSize`)

   - `messages.getAllStickers`, `messages.getStickerSet`, `messages.getSavedGifs`, `inputStickerSetShortName` / `ID`, `stickerSet`

   - `account.registerDevice` / `account.unregisterDevice` (**WebPush `token_type`**, P-256 ECDH `p256dh` + `auth` secret, `WEBPUSH_KEY_INVALID`/`WEBPUSH_AUTH_INVALID`/`WEBPUSH_TOKEN_INVALID`!)

   - `org.unifiedpush.android:connector` latest Apache-2.0 version & compatibility with Gradle 9.3.1 / Kotlin / SDK 37 / Robolectric!

3. **Clone & Inspect Reference Repos (Outside Vaultline Tree!):**



       rm -rf /tmp/vaultline-chat-s4-refs

       mkdir -p /tmp/vaultline-chat-s4-refs

       cd /tmp/vaultline-chat-s4-refs

       git clone --depth 1 https://github.com/monogram-android/mono-rs.git

       git clone --depth 1 https://github.com/monogram-android/monogram.git

       git clone --depth 1 https://github.com/forkgram/TelegramAndroid.git

       git clone --depth 1 https://github.com/Mahmud0808/TeleDrive.git

       git clone --depth 1 https://github.com/UnifiedPush/android-connector.git



   Check `LICENSE`/`NOTICE` first; study clean-room patterns for:

   - **`mono-rs` (GPL-3.0):** multi-lane parallel downloads (small `< 20 MB` vs large `>= 20 MB` queues!), AES-256-CTR CDN decryption + SHA-256 `file_hashes` verification + `reuploadCdnFile`, `FILE_REFERENCE_EXPIRED` refetch, resumable upload chunking!

   - **`monogram` (GPL-3.0):** attachment menu, album sending, voice-note hold/lock/cancel UX, waveform scrubber, GIF/sticker sheets, **exact UnifiedPush registration integration** (remember: Vaultline keeps **ZERO Firebase**, unlike Monogram's optional FCM!).

   - **`forkgram/TelegramAndroid` (GPL-2.0):** privacy-friendly media/notification preview hiding, save-original-filename behavior, clean cache breakdown!

   - **`TeleDrive` (Apache-2.0):** encrypted/private media cache hygiene & smooth gallery/media viewer transitions!

   - **`UnifiedPush/android-connector` (Apache-2.0):** clean receiver/distributor detection & lifecycle!

4. **Branch, Archive Prompt & Pre-Change Audit:**

   - Create branch `feat/chat-stage4-media-cdn-voice-push` from latest clean `main`.

   - Save **`docs/chat-stages/STAGE-04-MASTER-PROMPT.md`** verbatim byte-for-byte, record `wc -l`, `wc -c`, `sha256sum`, and update **`docs/chat-stages/STAGE-TRACKER.md`** (`Stage 4 = IN_PROGRESS`).

   - Create **`docs/chat-stages/STAGE-04-AUDIT.md`** documenting: exact live TL `layer`, `EXISTS` vs `MUST ADD` TL inventory for Stage 4, exact YTM `AudioFocus` coordination hook, exact `core/transfer` / thumbnail cache reuse options, `.tgs` / `.webm` 16 KB safety decision, UnifiedPush dependency compatibility check, baseline CI status, and live `versionCode`/`versionName`.



---



## PHASE 2: PARALLEL, CHUNK-ALIGNED, HASH-VERIFIED CDN MEDIA ENGINE (`core/chat`)



- **`S4-R08` Minimal Additive TL Layer Additions:** add ONLY missing Stage-4 constructors/methods verified against `core.telegram.org/schema` for Vaultline's exact `layer` (regenerated cleanly via `core/tl-codegen`).

- **`S4-R09` Forward-Only SQLite 3.50.1 (`STRICT`, WAL) Schema Additions (Zero Touch to Cloud Catalog!):**

  - `chat_media_transfers` (`account_id`, `transfer_id`, `direction` [`DOWNLOAD`|`UPLOAD`], `peer_key`, `msg_id`, `local_outbox_id`, `file_id`, `file_key_hash`, `part_size`, `total_parts`, `completed_parts_bitmap_or_count`, `bytes_done`, `total_bytes`, `temp_path`, `final_path`, `mime_type`, `status` [`QUEUED`|`RUNNING`|`PAUSED`|`VERIFYING`|`DONE`|`FAILED`|`CANCELLED`], `error_code`, `updated_at`)

  - `chat_media_cache_index` (`account_id`, `cache_key`, `category` [`PHOTO`|`VIDEO`|`DOC`|`VOICE`|`STICKER_GIF`|`THUMB`], `local_path`, `size_bytes`, `is_protected`, `last_accessed_at`, `created_at`)

  - `chat_sticker_sets` / `chat_saved_gifs` (per-account cached metadata, bounded size!)

  - `chat_push_settings` (`account_id`, `mode` [`OFF`|`UNIFIED_PUSH`|`BACKGROUND_POLL`], `distributor_pkg`, `privacy_hide_preview`, `mute_respect`, `last_sync_at`, `status_redacted`).

- **`S4-R10` Parallel Download Engine + Hostile-CDN Verification:**

  - Strictly obey **`core.telegram.org/api/files`** chunk math: 4 KB alignment (1 KB when `precise`), max `1 MB` limit, never crossing a `1 MB` boundary (`offset / 1MB == (offset + limit - 1) / 1MB`)!

  - Bounded **multi-lane parallelism per DC** (separate small `< 20 MB` queue vs large `>= 20 MB` queue; configurable cellular/Wi-Fi caps; honors Vaultline proxy settings!).

  - **Encrypted CDN (`upload.fileCdnRedirect`):**

    1. Connect/route to CDN DC using `file_token`.

    2. Decrypt each fragment with **AES-256-CTR** using `encryption_key` + `encryption_iv` (properly incrementing counter by `offset / 16`!).

    3. Verify **SHA-256** of every fragment against `file_hashes` (fetching missing hashes via `upload.getCdnFileHashes` from the **main** Telegram DC — NEVER trusting the CDN DC!).

    4. On `FILE_TOKEN_INVALID`, request fresh redirect; on hash mismatch, **reject & abort corrupted bytes**, call `upload.reuploadCdnFile`, and fail honestly after bounded retries!

  - **Automatic `FILE_REFERENCE_EXPIRED` Recovery:** refetch the originating message once (bounded retry!), refresh `file_reference`, and resume cleanly!

  - Atomic temp-file → verified rename; Pause/Resume/Cancel/Retry; deferred `() -> Float` live progress (`tnum` speed/size/ETA); zero `auth_key`/CDN key logs!

- **`S4-R11` Resumable Chunked Upload Engine (Integrated with Stage-3 Idempotent Outbox!):**

  - `<= 10 MB`: `upload.saveFilePart` (512 KB max clean chunks, compute MD5 → `inputFile`).

  - `> 10 MB`: `upload.saveBigFilePart` (`inputFileBig`, resumable part tracking surviving process death!).

  - Reuse Stage-3 `chat_outbox` `random_id` idempotency so uploads interrupted mid-send resume cleanly without duplicate messages!

  - Strictly gated by **`ChatWriteGate`** fail-closed! Respect `FLOOD_WAIT_X` & `SLOWMODE_WAIT_X`!



---



## PHASE 3: RICH ATTACHMENT COMPOSER & ZERO-REUPLOAD `Vaultline → Chat` SHARING



- **`S4-R12` Attachment Composer (Honest, Full-Featured, Zero Broad Storage Abuse!):**

  - Wire the **Paperclip / Attach** button in the Stage-3 composer (now genuinely working!) opening a sleek M3 Expressive attachment sheet:

    1. **Foto & Video** (Android **Photo Picker** / `ActivityResultContracts.PickVisualMedia` & `PickMultipleVisualMedia` — zero broad storage permission!).

    2. **Dokumen / Berkas** (Android SAF `OpenDocument` / `OpenMultipleDocuments`, supporting `force_file` toggle & custom filename!).

    3. **Ambil dari Vaultline** *(Killer integration!)* — pick any file directly from Vaultline's own `Berkas` / `Galeri` catalog!

  - **Preview-Before-Send Sheet:**

    - Single or **multi-item album** (`messages.sendMultiMedia` + `inputSingleMedia` with unique `random_id` per item, ordered thumbnails!).

    - Caption input with UTF-16 formatting (`S3-R11` entities!), **optional photo compression toggle** (*Kualitas Asli* vs *Terkompresi* — safe bounded downscale + strip EXIF GPS option for privacy!), **Spoiler toggle**, and **Kirim sebagai file (`force_file`)** toggle!

- **`S4-R13` Zero-Reupload `Vaultline → Chat` Sharing (`inputMediaDocument` / `inputMediaPhoto`):**

  - From `Berkas` / `Galeri` / File Detail / Multi-Select → **"Kirim ke Chat Telegram"** opens the chat picker!

  - For files already backed by Telegram references: **send via `inputMediaDocument` / `inputMediaPhoto`** with fresh `file_reference` (refetch on `FILE_REFERENCE_EXPIRED`!) — **0 bytes downloaded, 0 bytes re-uploaded!**

  - For local-only SAF/offline files: route cleanly through the resumable upload engine (`S4-R11`).

  - Strictly checks **`ChatWriteGate`** fail-closed (`DriveWriteGate` untouched!).



---



## PHASE 4: VOICE NOTES (API 26–37 SAFE), ROUND VIDEO NOTES, GIFs & STICKERS



- **`S4-R14` Voice Note Recording & Waveform Playback (Coordinated with YTM `Musik`!):**

  - Clean `RECORD_AUDIO` runtime permission flow (rationale + honest denied recovery!).

  - **Composer Mic Gesture (Edge-Back Safe!):** tap-to-review / hold-to-record, slide-up to **lock recording**, slide-left to **cancel** (strictly keeping gesture margins clear of Android edge swipe-back!), live amplitude bars, `tnum` timer, pause/resume/review-before-send!

  - **API 29+ (`Build.VERSION_CODES.Q`):** record native **`.ogg` Opus** (`MediaRecorder.OutputFormat.OGG` + `MediaRecorder.AudioEncoder.OPUS`), encode **real Telegram 5-bit packed `waveform` bytes** inside `documentAttributeAudio(voice = true)`.

  - **API 26–28 Safe Fallback:** NEVER crash! Record clean `AAC`/`M4A` audio note with honest attribute handling and localized notice!

  - **Inline Voice Note Player:** crisp interactive **waveform bar scrubber** (`() -> Float` deferred read, zero list recomposition per tick!), **`1x / 1.5x / 2x` speed toggle**, auto-advance to next consecutive voice note, and **clean `AudioFocus` handoff with Vaultline's embedded YTM `Musik` client** (auto-pause YTM on voice record/play, clean restore or respect user pause afterward — zero fighting audio streams!).

- **`S4-R15` Round Video Notes, GIFs & Stickers (16 KB Safe & Reduced-Motion Aware!):**

  - **Round Video Notes:** crisp circular inline playback with circular deferred progress ring (`() -> Float`), tap to toggle mute/pause/expand! *(Optional short recording only if cleanly wired with `CAMERA`+`RECORD_AUDIO` permissions & API 26–37 safe — do NOT add heavy CameraX bloat if unnecessary; clearly document scope if playback-first!)*

  - **GIFs:** inline muted looping playback via Media3/ExoPlayer (honoring data-saver / cellular auto-play toggle & reduced-motion!), GIF drawer (`messages.getSavedGifs` + save/send via `inputMediaDocument`!).

  - **Stickers:** installed sticker packs drawer (`messages.getAllStickers`, `messages.getStickerSet`), recent stickers, **static WebP** crisp rendering & sending!

    - **Video Stickers (`.webm` VP9):** inline looping playback via bounded Media3 decoder (honoring reduced-motion & cache cap!).

    - **Animated Stickers (`.tgs` gzipped Lottie):** **strict 16 KB ELF safety check!** If a verified Apache/MIT pure-Kotlin Lottie renderer compatible with Gradle 9.3.1 / SDK 37 / Robolectric works cleanly without native `.so` risk, use it; otherwise **honestly fall back to crisp static sticker pack thumbnails** + localized label (ZERO GPL `tlottie` copy, ZERO unaligned native `.so` binaries!).

  - **In-App Rich Media Viewing:** tapping photos, albums, videos, PDFs, Office docs, archives, or audio inside chat opens Vaultline's existing **Content-First viewers & `LoopbackRangeServer` streaming** smoothly (respecting spoiler blur tap-to-reveal & `FLAG_SECURE`/privacy!).



---



## PHASE 5: FIREBASE-FREE NOTIFICATIONS & CHAT MEDIA CACHE MANAGER



- **`S4-R16` Firebase-Free Push & Background Sync (Zero Google Play Services / Zero Firebase!):**

  - **Default = `OFF` (Explicit Opt-In)** — explain clearly how each mode works without Firebase!

  - **Option 1 — UnifiedPush (`org.unifiedpush.android:connector`, Apache-2.0):**

    - Add ONLY if verified compatible with Gradle 9.3.1, Kotlin, SDK 37, 16 KB page sizes, and Robolectric!

    - Wire distributor detection, registration receiver, P-256 ECDH (`p256dh` + `auth`) WebPush key generation sealed in Tink/Keystore, and `account.registerDevice` / `account.unregisterDevice` (honest localized UI if no distributor like ntfy/Sunup/NextPush is installed on the device!).

    - If Telegram requires a WebPush gateway/relay endpoint incompatible with a raw distributor URL, **document and surface that honestly in UI** — NEVER fake "connected push" when notifications won't actually arrive!

  - **Option 2 — Battery-Conscious Adaptive `WorkManager` Sync (Zero Distributor Required!):**

    - Periodic/constrained `WorkManager` delta sync (`updates.getDifference` / `getChannelDifference` honoring `FLOOD_WAIT_X`, offline constraints, and battery saver!) posting local notifications cleanly for new unread messages!

  - **Rich `MessagingStyle` Notifications & Privacy Controls:**

    - Respect `POST_NOTIFICATIONS` runtime permission (API 33+), per-account & per-chat mute state (`is_muted`), **lockscreen privacy preview toggle** (hide sender name & message text!), clean grouping per chat, **tap deep-link straight to `(account_id, peer_key, topic_id)`** (keeping 5-tab/back-stack intact!), and **zero Ghost Mode / zero Anti-Delete**!

- **`S4-R17` Chat Media Cache Manager (`Alat` → `Pengaturan` → `Penyimpanan`):**

  - Quiet M3 Expressive grouped panel displaying exact storage breakdown (`tnum` bytes: **Foto, Video, Dokumen, Voice/Audio, Stiker/GIF, Thumbnail**) + configurable **LRU size cap** & **auto-eviction age**.

  - **Hard Protection Guarantee:** clearing or auto-evicting chat media cache MUST **NEVER** delete saved Vaultline catalog references, offline YTM music downloads, or chat SQLite message history/bookmarks!

  - Clear confirmation dialogs & live freed-space feedback (`tnum`)!



---



## PHASE 6: TESTS, PARITY, PERFORMANCE, LICENSE & CLEAN-ROOM PROOF



- **`S4-R18` Deterministic Unit & Robolectric Tests (Real Bytes, Real Crypto, Real SQLite!):**

  1. **Chunk Alignment & Multi-Lane Engine:** 4 KB / 1 KB `precise`, `1 MB` boundary non-crossing, small vs large DC lane caps, pause/cancel/resume, atomic rename, partial cleanup!

  2. **Hostile CDN Security:** **AES-256-CTR decrypt + offset counter math + SHA-256 `file_hashes` verification** (tampered byte MUST be rejected and trigger `reuploadCdnFile`!), `FILE_REFERENCE_EXPIRED` bounded single refetch!

  3. **Upload & Outbox Resume:** `inputFile` (MD5 `<= 10 MB`) vs `inputFileBig` (`> 10 MB`), `sendMultiMedia` unique `random_id` per album item, zero duplicate sends after simulated crash!

  4. **Zero-Reupload `Vaultline → Chat`:** `inputMediaDocument` / `inputMediaPhoto` sends 0 upload bytes; strictly **denied** when `ChatWriteGate = LOCKED`!

  5. **Voice Note Waveform & API Guard:** 5-bit packed waveform encoder/decoder round-trip, API 26–28 fallback path (no crash!), YTM `AudioFocus` pause/restore coordination!

  6. **Cache Manager LRU Protection:** evicts oldest unprotected chat cache first; **NEVER deletes protected/saved Vaultline refs or YTM offline music!**

  7. **Push & Notification Privacy:** `hide_preview` masks sender/text on notification payload, per-chat mute suppresses alerts, deep-link intent routes cleanly to exact `(account_id, peer_key, topic_id)`, zero raw endpoints/keys logged!

  8. **Binary TL round-trips**, **EN/ID string parity**, **back-stack** (media preview / attachment sheet / sticker drawer / voice lock / notification deep-link!), and **scroll persistence**!

- **`S4-R19` Docs, Skill, Parity, 16 KB & Clean-Room Verification:**

  - Verify `docs/chat-stages/STAGE-04-MASTER-PROMPT.md` **byte-for-byte** (`wc -l`, `wc -c`, `sha256sum`!).

  - Complete **every row** (`S4-R01` – `S4-R28`) in **`docs/chat-stages/STAGE-04-EVALUATION.md`** (`0 FAIL`!).

  - Update **`.agents/skills/vaultline-chat/SKILL.md`**, **`docs/DESIGN.md`** (if media/voice/sticker/notification components added), **`AGENTS.md`**, and **`docs/UI-FEATURE-PARITY.md`** (`0 DROPPED`!).

  - Surgical **`README.md` / `.github/assets/*.svg`** sync per `.agents/skills/repo-readme/SKILL.md` (zero `"aku"`, zero prose colons `:`, zero screenshots/videos/GIFs, `readme-guard.yml` green!).

  - Verify `git diff --stat <base>...HEAD` (zero unintended regressions to cloud catalog, `core/importer`, `core/botpool`, `core/downloader-*`, `core/sync`, Tink/Keystore, `LoopbackRangeServer`, YTM engine, or signing!), **ZERO Firebase**, **ZERO unaligned native `.so` breaking 16 KB page sizes**, **ZERO verbatim GPL-2.0/GPL-3.0 code**, **ZERO third-party screenshots**, and **ZERO ToS §1.4 violations**!



---



## PHASE 7: VERSION BUMP, GITHUB ACTIONS CI, PR, SAFE MERGE, RELEASE APK & CLEANUP



- **`S4-R20`–`S4-R28` Delivery Lifecycle:**

  1. Read live `versionCode` & `versionName` in `app/build.gradle.kts` & `git tag -l --sort=-creatordate`. Bump `versionCode` **+1** and increment `versionName` cleanly (sync `README.md` version cell if repo convention keeps it synced!).

  2. **Atomic Commits** on `feat/chat-stage4-media-cdn-voice-push`:

     - Commit 1: `STAGE-04-MASTER-PROMPT.md` (verbatim byte-for-byte), `STAGE-TRACKER.md`, `STAGE-04-AUDIT.md`

     - Commit 2: Stage-4 TL additions + SQLite migrations (`chat_media_transfers`, `chat_media_cache_index`, stickers/GIFs, push settings)

     - Commit 3: Parallel chunk-aligned download engine + AES-256-CTR/SHA-256 CDN verification + `FILE_REFERENCE_EXPIRED` + resumable upload engine

     - Commit 4: Rich attachment composer (Photo Picker/SAF/albums/compression/spoiler), zero-reupload `Vaultline → Chat`, voice notes (API 26–37 safe + waveform + YTM audio focus), video notes, GIFs & stickers

     - Commit 5: Firebase-free notifications (optional UnifiedPush + adaptive `WorkManager` + `MessagingStyle` privacy) & Chat Media Cache Manager + EN/ID strings

     - Commit 6: Tests, `STAGE-04-EVALUATION.md`, docs/skills, surgical `README.md`/SVG sync, version bump & CI fixes.

  3. Push & open detailed PR explicitly noting: **"Stage 4 of 5 complete; optional Stage 5 (WebRTC calls & Secret Chats) is NOT started yet."**

  4. Watch ALL PR GitHub Actions checks (unit tests, Robolectric, `:app:lintDebug`, `:app:assembleDebug`, `readme-guard.yml`, plus **16 KB page-size alignment check if CI runs it!**) → fix real failing logs cleanly → re-wait until **100% GREEN**!

  5. **Safe Merge** to `main` (obeying branch protections / required approvals — NEVER bypass!). Watch post-merge `main` CI until **100% GREEN**!

  6. Cut & push new annotated tag `v<NEW_VERSION_NAME>` on the **NEW merged green `main` commit SHA** (or `./scripts/trigger-release.sh`) → watch `release-apk.yml` to completion *(if signing fails due to external secret error, report exact log + fall back immediately to Debug APK artifact URL from green `main` CI!)*. Verify Release APK asset, byte size, SHA-256, incremented `versionCode`/`versionName`, and exact `main` commit SHA!

  7. Update `docs/chat-stages/STAGE-TRACKER.md` (`Stage 4 = COMPLETE`, PR/commit/CI/release links, reminding clearly **`Stage 5 = NOT_STARTED`**!).

  8. Delete `/tmp/vaultline-chat-s4-refs/` completely and verify clean `git status`!



---



## FINAL REPORT FORMAT (HARD PROOF FIRST — ZERO FLUFF)



1. **Brand-New Stage-4 APK Download (PUT FIRST!):** GitHub Release URL, APK filename, byte size, SHA-256, signing mode, `versionName`/`versionCode`, **exact `main` commit SHA**, and `release-apk.yml` run URL.

2. **Byte-for-Byte Archival & Tracker Proof:** `docs/chat-stages/STAGE-04-MASTER-PROMPT.md` (`wc -l`, `wc -c`, `sha256sum`), `STAGE-TRACKER.md`, `STAGE-04-EVALUATION.md` (`S4-R01` – `S4-R28`), plus explicit reminder: **"Stage 4 of 5 is COMPLETE; optional Stage 5 has NOT been started yet."**

3. **Media/CDN Engine & Zero-Reupload Proof:** chunk alignment, multi-lane queues, AES-256-CTR + SHA-256 CDN verification, `FILE_REFERENCE_EXPIRED` handling, resumable upload/albums, and zero-reupload `Vaultline → Chat`.

4. **Voice Notes, Video Notes, GIFs, Stickers & 16 KB Safety Proof:** API 29+ OGG/OPUS vs API 26–28 fallback, 5-bit waveform, YTM `AudioFocus` handoff, `.webm`/`.tgs` honest status, and zero unaligned `.so` binaries!

5. **Firebase-Free Push & Cache Manager Proof:** UnifiedPush compatibility/honest status, `WorkManager` delta sync fallback, `MessagingStyle` privacy toggle, deep-link routing, LRU eviction protecting Vaultline/YTM data.

6. **Tests, License/ToS §1.4, Host Isolation & CI URLs:** real-byte CDN/crypto/SQLite/waveform/cache tests, zero Firebase, zero GPL-2.0/GPL-3.0 verbatim copies/screenshots, `git diff --stat`, README/SVG sync status, PR + post-merge + release CI URLs, plus concise 60-second real-phone smoke-test checklist!
<<<VAULTLINE_STAGE_04_PROMPT_END>>>
