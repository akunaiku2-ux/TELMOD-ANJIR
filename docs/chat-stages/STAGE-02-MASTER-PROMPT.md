<<<VAULTLINE_STAGE_02_PROMPT_BEGIN>>>

# VAULTLINE TELEGRAM CHAT CLIENT — MASTER PROMPT STAGE 2 OF 5

# Scope: Standalone `core/chat` Offline-First Sync Engine (`pts`/`qts`/`seq`/`channel_pts` Gap Recovery), Per-Account SQLite + FTS5 Store, Live Plus-Messenger Dialog Tabs, Read-Only History Viewer, Instant Zero-Reupload "Save to Vaultline" + Opt-In Auto-Save Index, Byte-for-Byte Archival, Self-Evaluation & Full GitHub Actions Delivery



You are acting as a Principal Android Architect, MTProto 2.0 Protocol Engineer, SQLite/Database Systems Engineer, Jetpack Compose Material 3 Expressive Specialist, Security Engineer, QA Auditor, and Release/CI Engineer operating inside **`akunaiku2-ux/TELMOD-ANJIR` (Vaultline)**.



---



## CRITICAL RULE A — STAGE BOUNDARY (STAGE 2 ONLY — DO NOT DO STAGES 3–5!)



Vaultline's native Telegram chat client is built across **5 strictly separated stages**.



- **YOUR ASSIGNMENT RIGHT NOW IS 100% STAGE 2 ONLY — FINISH STAGE 2 COMPLETELY (ZERO PARTIAL WORK, ZERO HALF-WIRED FEATURES).**

- **DO NOT** implement, prototype, or scaffold **Stages 3, 4, or 5**:

  - **NO Stage 3 interactive messaging** (do NOT build `sendMessage`, outbox `random_id` sender, message edit/delete composer, sending reactions, voting polls, interactive bot callback answers, slash-command sender, typing emitter, or interactive `readHistory` sender!).

  - **NO Stage 4 rich media/push** (do NOT build 8-lane parallel CDN uploaders/downloaders, voice-note recording/Opus encoder, round video notes, `.tgs`/`.webm` animated sticker decoders, Vaultline→Chat file sending, or UnifiedPush/background push services!).

  - **NO Stage 5** (NO WebRTC voice/video calls, NO Secret Chats!).

- **Single explicit Stage-2 write bridge allowed for "Save to Vaultline":** optional user-initiated **`messages.forwardMessages` (`drop_author = true`)** to a Vaultline storage channel — **ONLY** when **`DriveWriteGate` is explicitly UNLOCKED** (`ChatWriteGate` alone MUST be denied fail-closed!). All other chat operations in Stage 2 are **strictly read + local offline indexing**!

- Record ONLY a brief status reminder inside `docs/chat-stages/STAGE-TRACKER.md` stating that the overall chat client mission is **NOT finished yet** and Stages 3–5 remain `NOT_STARTED`.



---



## CRITICAL RULE B — BYTE-FOR-BYTE PROMPT ARCHIVAL & CONTEXT-LOSS RECOVERY (MANDATORY!)



1. **Archive THIS exact prompt verbatim — byte-for-byte, zero summarization, zero paraphrasing, zero omission, zero editing — to:**

   `docs/chat-stages/STAGE-02-MASTER-PROMPT.md`

   - Copy **every single character** from `<<<VAULTLINE_STAGE_02_PROMPT_BEGIN>>>` through `<<<VAULTLINE_STAGE_02_PROMPT_END>>>` (inclusive!).

   - Verify integrity with `wc -l`, `wc -c`, and `sha256sum docs/chat-stages/STAGE-02-MASTER-PROMPT.md` and record exact values inside `docs/chat-stages/STAGE-02-EVALUATION.md` and the final report.

   - **Truncation safeguard:** if the prompt you received was truncated or lacks `<<<VAULTLINE_STAGE_02_PROMPT_END>>>`, **STOP IMMEDIATELY** and report truncation honestly instead of inventing missing text!



2. **Update `docs/chat-stages/STAGE-TRACKER.md`** (brief roadmap bookmark ONLY — zero technical specs for Stages 3–5!):

   - Verify `Stage 1` status from repo evidence first.

   - Mark `Stage 2` = `IN_PROGRESS` initially, updating to `COMPLETE` only after PR merge + post-merge CI + APK verification.

   - Keep `Stage 3`, `Stage 4`, `Stage 5` explicitly marked **`NOT_STARTED`** *(reminder: overall chat client mission is NOT finished yet!)*.

   - Record links to `STAGE-02-MASTER-PROMPT.md`, `STAGE-02-EVALUATION.md`, working branch, PR URL, merge commit SHA, CI run URLs, release tag, and APK details.



3. **Create `docs/chat-stages/STAGE-02-EVALUATION.md`:**

   - Requirement-by-requirement verification matrix copying **every requirement ID** (`S2-R01` ... `S2-R24`) with columns:

     `Req ID` | `Requirement` | `Status (PASS | FAIL | BLOCKED)` | `Exact File & Line Evidence` | `Test / CI Proof` | `Notes`

   - Include a 5-line **"Context-Recovery Quick-Start"** block at top so any fresh context-less AI session reads `STAGE-TRACKER.md` → `STAGE-02-MASTER-PROMPT.md` → `STAGE-02-EVALUATION.md` + `git status`/`git log -n 10` before resuming!



4. **Commit all three tracker/archive/evaluation files inside the Stage 2 PR!**



---



## 0. NON-NEGOTIABLE GUARDRAILS, LICENSE & TELEGRAM ToS COMPLIANCE



### 0.1 Stage-1 Prerequisite Gate & Host-App Isolation

- **`S2-R01` Stage-1 Verification:** Read `docs/chat-stages/STAGE-TRACKER.md`, `docs/chat-stages/STAGE-01-MASTER-PROMPT.md`, `docs/chat-stages/STAGE-01-EVALUATION.md`, and `.agents/skills/vaultline-chat/SKILL.md` FIRST. Verify Stage 1's 5-tab bar (`Beranda · Chat · Berkas [Folder | Galeri] · Musik · Alat`) and scoped `WriteGate` (`DriveWriteGate` vs `ChatWriteGate`) are genuinely present on the live base branch. *(If Stage 1 is missing or still on an unmerged PR, stop honestly and report exact blocker — do NOT silently rebuild Stage 1 or fork from stale `main`!)*

- **`S2-R02` Host Isolation:** Do NOT regress or break:

  - Existing cloud catalog tables/data (including large `45.39 TiB`-scale catalogs!), `core/importer`, `core/botpool`, `core/downloader-http`, `core/downloader-bt`, `core/sync`, `core/stream` (`LoopbackRangeServer`), `core/engine` (`DriveEngine`), `core/transfer`

  - Android Keystore / StrongBox + Google Tink `XChaCha20Poly1305` secret sealing

  - `Beranda`, `Berkas [Folder | Galeri]` (scroll/filter/back/thumbnails), `Musik` (YTM + Mini-Player Close `X` + Now Playing + Synced Lyrics + MediaSession), `Alat` / `Pusat Kontrol` / `Settings`

  - Zero Firebase, zero analytics, zero telemetry, zero runtime remote font fetching!

- **`S2-R03` Scoped `WriteGate` Enforcement:**

  - `DriveWriteGate` MUST stay **fail-closed (`LOCKED` by default)**.

  - Local chat sync, reading history, local FTS5 search, and **local catalog reference indexing ("Simpan ke Vaultline — Indeks Lokal")** work even while `DriveWriteGate` AND `ChatWriteGate` are `LOCKED` (they write ZERO bytes to Telegram!).

  - Optional **Forward tanpa kutip (`drop_author`) to storage channel** MUST strictly check **`DriveWriteGate`** (`ChatWriteGate` alone MUST fail-closed and be denied!).

  - `Auto-Save` rules MUST default to **local catalog reference indexing** — NEVER auto-forwarding to Telegram channels while `DriveWriteGate` is locked!

- **`S2-R04` Clean-Room License Hygiene (`Apache-2.0` Repo!):**

  - Vaultline is **Apache-2.0**. `monogram-android/mono-rs` and `monogram-android/monogram` are **GPL-3.0**. `forkgram/TelegramAndroid` is **GPL-2.0**.

  - Inspect `LICENSE`/`NOTICE` first in every cloned repo. Clone strictly into `/tmp/vaultline-chat-s2-refs/` (`--depth 1`) and delete completely during cleanup.

  - Study protocol edge cases, durable state machines, and UX ergonomics ONLY — write **100% original idiomatic Kotlin/Compose code**. ZERO verbatim GPL-2.0/GPL-3.0 copying, ZERO logos/trademarks, ZERO committed third-party screenshots!

- **`S2-R05` Telegram API ToS §1.4 & Secret Hygiene:**

  - ZERO Ghost Mode, ZERO read-status/online/typing tampering claims, ZERO Anti-Delete / preserving self-destructing content! (Do NOT retain/show deleted-message resurrection or bypass TTL/view-once media!)

  - Strictly obey **`FLOOD_WAIT_X`** with exact server wait + exponential backoff + bounded concurrency!

  - NEVER log raw `auth_key`, session bytes, cookies, `access_hash` dumps, tokens, proxy passwords, or signed URLs!

- **`S2-R06` Design, EN/ID & CI Integrity:**

  - Follow `docs/DESIGN.md`, `.agents/skills/vaultline-ui/SKILL.md`, and `.agents/skills/vaultline-chat/SKILL.md` (TeleDrive-calibrated proportions, M3 Expressive grouped geometry, `16.dp` gutter, `>= 48.dp` targets, `heightIn(min = ...)`, `tnum`, `codeMono`, Light/Dark/AMOLED & dynamic palette contrast >= 4.5:1, predictive back API 37, `SaveableStateHolder` scroll persistence, smooth bottom fade scrim behind floating Mini-Player & 5-tab dock!).

  - 100% English & Bahasa Indonesia string key parity; zero hardcoded user-facing strings!

  - Never weaken/skip tests, suppress lint blindly, disable signing, alter secrets, bypass branch protection, or force-push `main`.



---



## PHASE 1: EXHAUSTIVE CODEBASE READING + REFERENCE CLONING & RESEARCH



**`S2-R07` NO implementation edits until Phase 1 is 100% completed!**



### 1A. Read 100% of Related Live Vaultline Code

1. **Git, CI & Stage-1 Context:** `git status`, `git log -n 25 --oneline --decorate`, tags, releases, **ALL open PRs**, `.github/workflows/*`, `scripts/trigger-release.sh`, `AGENTS.md`, ALL `.agents/skills/*`, `docs/chat-stages/*`, `docs/DESIGN.md`, `docs/UI-FEATURE-PARITY.md`, `docs/security.md`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`. Record baseline CI status and live `versionCode`/`versionName`.

2. **`core/*` Protocol & Storage Internals (READ COMPLETELY):**

   - `core/tl` & `core/tl-codegen` (exact TL Layer 237 schema & generator — inventory EVERY constructor/method needed in Stage 2: `EXISTS` vs `MUST ADD`!)

   - `core/mtproto` (transport loop, incoming update/unsolicited message routing, DC migration, `FLOOD_WAIT_X` errors, proxy config, auth key handling)

   - `core/client` (session lifecycle, multi-account model, `access_hash` cache, channel scanning, message fetch/forward helpers, thumbnail fetch helpers)

   - `core/db` (SQLite 3.50.1 `STRICT`, WAL, FTS5 `trigram`, migration mechanism, account scoping, catalog item insertion schema for **Save to Vaultline**!)

   - `core/stream` (`LoopbackRangeServer` API for opening/streaming a Telegram message video/audio directly!), `core/engine` (`DriveEngine`, `DriveWriteGate`, `ChatWriteGate`).

3. **`app/` UI Internals:**

   - Stage-1 `Chat` tab shell, `Beranda` auth state flow, `Berkas` / `Galeri` viewers & thumbnail loader, `Channel Penyimpanan`, `Settings`/`Keamanan`, navigation graph, `BackHandler` stack, `SaveableStateHolder`, `res/values*/strings.xml`, and related tests.



### 1B. Clone Reference Repos & Targeted Web/Docs Search

Clone outside Vaultline tree into `/tmp/vaultline-chat-s2-refs/`:



    rm -rf /tmp/vaultline-chat-s2-refs

    mkdir -p /tmp/vaultline-chat-s2-refs

    cd /tmp/vaultline-chat-s2-refs

    git clone --depth 1 https://github.com/monogram-android/mono-rs.git

    git clone --depth 1 https://github.com/monogram-android/monogram.git

    git clone --depth 1 https://github.com/forkgram/TelegramAndroid.git



Inspect `LICENSE`/`NOTICE` first in every repo, then study:

1. **`monogram-android/mono-rs` (GPL-3.0):** durable update batching (`pts`, `qts`, `seq`, `channel_pts`), gap buffer & `updates.getDifference` / `updates.getChannelDifference`, `differenceSlice` / `differenceTooLong` handling, per-account `access_hash` scoping, dialog pagination, peer resolution, `FLOOD_WAIT_X` handling.

2. **`monogram-android/monogram` (GPL-3.0):** `network/bridge` decoupling between Compose UI and protocol, dialog row ergonomics, Plus-Messenger-compatible folder/tab switching, forum topic paging, read-only message bubble hierarchy, Markdown/entity parsing, and adaptive phone/tablet layout.

3. **`forkgram/TelegramAndroid` (GPL-2.0):** archive/folder/pin UX, zero-telemetry privacy posture, no-quote forward UX (`drop_author`).

4. **Web / Official Telegram TL Docs Search (when available):** verify exact TL Layer 237 definitions & flags for:

   - `updates.getState`, `updates.getDifference`, `updates.getChannelDifference` (incl. `channelMessagesFilterEmpty`, `pts_total_limit`, `Slice`, `TooLong`, `Empty`)

   - `messages.getDialogs`, `messages.getDialogFilters`, `messages.getPinnedDialogs`, `messages.getHistory`, `messages.search`, `messages.searchGlobal`, `messages.getMessages`

   - `channels.getForumTopics`, `channels.getMessages`, `messages.getDiscussionMessage` (read-only comment count/view)

   - `messages.forwardMessages` (specifically `drop_author` / `drop_media_captions` flags!)

   - `MessageEntity` UTF-16 offset rules & **Telegram API ToS §1.4**.



### 1C. Branch Setup, Byte-for-Byte Prompt Archival & Pre-Change Audit

1. Create branch `feat/chat-stage2-sync-reader-and-save` from the latest verified Stage-1-complete base branch.

2. Save **`docs/chat-stages/STAGE-02-MASTER-PROMPT.md`** verbatim byte-for-byte, record `wc -l` / `wc -c` / `sha256sum`, and update **`docs/chat-stages/STAGE-TRACKER.md`** (`Stage 2 = IN_PROGRESS`).

3. Create **`docs/chat-stages/STAGE-02-AUDIT.md`** containing:

   - Exact **TL Layer 237 Stage-2 Inventory** (`EXISTS` vs `MUST ADD`, with exact file paths)

   - Exact `core/mtproto` unsolicited-update hook status & minimal additive design

   - Exact `core/db` / `core/chat` database isolation plan (ensuring existing cloud catalog tables are NEVER jeopardized!)

   - Exact `LoopbackRangeServer` & Viewer integration contract for chat media

   - Exact `Save to Vaultline` catalog-schema mapping (duplicate detection, `DriveWriteGate` check for optional forward-to-drive)

   - Open PR check, baseline CI run status, and live `versionCode`/`versionName`.



---



## PHASE 2: MINIMAL TL LAYER 237 ADDITIONS & `core/chat` STANDALONE MODULE



**`S2-R08` Minimal Additive TL Layer 237 & MTProto Update Hook:**

- Add **ONLY** the missing Stage-2 read/sync/search/topic/forward-to-drive TL constructors & methods to `core/tl` (regenerated cleanly via `core/tl-codegen` matching existing repo conventions!). Do NOT alter existing TL IDs or break existing serializers.

- Add a clean, **non-breaking, additive unsolicited-update callback/Flow** inside `core/mtproto` / `core/client` so incoming `updateShort`, `updatesCombined`, `updates`, `updatesTooLong`, `updateShortMessage`, and `updateShortChatMessage` frames reach `core/chat` without disturbing existing drive/channel RPC flows!



**`S2-R09` Create Dedicated `core/chat` Gradle Module** (matching Vaultline's `settings.gradle.kts` & `core/*` conventions — e.g., Kotlin, JDK 21, `arm64-v8a`, `sqlite-bundled 3.50.1`, zero Firebase!):

- Separate cleanly from `core/engine` (`DriveEngine`) using a thin `ChatBridge` interface (inspired clean-room by `monogram`'s `network/bridge`) so Compose UI never touches raw TL/MTProto packets!



**`S2-R10` Per-Account Isolated SQLite 3.50.1 Schema (`STRICT`, WAL, FTS5 `trigram`):**

Store chat state in a **dedicated chat database file per account (or strictly `account_id`-keyed dedicated `chat_*` tables)** so existing cloud catalog tables remain **100% safe and untouched**! Must support safe forward-only migrations and clean account wipe on logout:

- `chat_update_state` (`account_id`, `pts`, `qts`, `seq`, `date`, `updated_at`)

- `chat_channel_state` (`account_id`, `channel_id`, `channel_pts`, `updated_at`)

- `chat_peers` (`account_id`, `peer_type`, `peer_id`, **`access_hash`**, `title`, `username`, `phone_redacted_or_nullable`, `is_bot`, `is_verified`, `is_scam_or_fake`, `is_forum`, `is_megagroup`, `is_broadcast`, `photo_thumb_ref`, `updated_at`) — **CRITICAL: `access_hash` strictly scoped per `account_id`!**

- `chat_dialogs` (`account_id`, `peer_key`, `folder_id`, `top_message_id`, `top_message_date`, `unread_count`, `unread_mentions_count`, `unread_reactions_count`, `read_inbox_max_id`, `read_outbox_max_id`, `is_pinned`, `pin_order`, `is_archived`, `is_muted`, `is_local_favorite`, `draft_ignored`, `category_flags`, `updated_at`)

- `chat_dialog_filters` (`account_id`, `filter_id`, `title`, `emoticon`, `sort_order`, `filter_json`)

- `chat_topics` (`account_id`, `channel_id`, `topic_id`, `title`, `icon_color`, `top_message_id`, `unread_count`, `is_pinned`, `is_closed`, `updated_at`)

- `chat_messages` (`account_id`, `peer_key`, `msg_id`, `topic_id`, `sender_peer_key`, `date`, `edit_date`, `is_outgoing`, `grouped_id`, `reply_to_msg_id`, `reply_to_top_id`, `fwd_from_json`, `text`, `entities_json`, `media_type`, `media_meta_json`, `reactions_json`, `inline_markup_json`, `is_pinned`, `is_ttl_ephemeral`, `saved_to_vaultline_ref`, `updated_at`) — **NOTE: do NOT retain `is_ttl_ephemeral` / view-once media beyond normal deletion per ToS §1.4; respect server delete updates!**

- `chat_messages_fts` (FTS5 `trigram` virtual table synced cleanly via triggers or atomic DAO helper for fast offline substring search in Indonesian & English!)

- `chat_auto_save_rules` (`account_id`, `peer_key`, `enabled`, `mime_filters`, `target_folder_id`, `mode` = `LOCAL_INDEX_ONLY` | `FORWARD_IF_DRIVE_UNLOCKED`, `last_indexed_msg_id`, `updated_at`).



---



## PHASE 3: REAL `pts`/`qts`/`seq`/`channel_pts` SYNC ENGINE & GAP RECOVERY



**`S2-R11` Durable Update State Machine (`mono-rs`-Inspired Clean-Room Kotlin):**

1. **Bootstrap:** if no local `chat_update_state` exists for the account, call `updates.getState` and persist `(pts, qts, seq, date)` atomically.

2. **Real-Time Update Handling:**

   - Exact match (`localPts + ptsCount == updatePts`) → apply update + advance `pts` in **ONE atomic SQLite transaction**!

   - Duplicate/stale (`updatePts <= localPts`) → safely ignore (idempotent!).

   - Gap detected (`updatePts > localPts + ptsCount`) → hold briefly in a bounded gap buffer (`~500ms`) for out-of-order frames; if still gapped, run **`updates.getDifference`**!

   - `updatesTooLong` → run **`updates.getDifference`** immediately!

   - Handle `updates.difference`, `updates.differenceSlice` (loop until terminal!), `updates.differenceEmpty`, and `updates.differenceTooLong` (safe clean state reset + refresh dialogs/active history without wiping local Favorites/Auto-Save rules!).

3. **Per-Channel `channel_pts` Engine:**

   - Track independent `channel_pts` for every supergroup/channel; on gap or `updateChannelTooLong`, run **`updates.getChannelDifference`** with bounded `pts_total_limit` & slice pagination!

4. **Honest Delete & Edit Reflection (Telegram API ToS §1.4!):**

   - Apply `updateDeleteMessages`, `updateDeleteChannelMessages`, `updateEditMessage`, `updateEditChannelMessage`, and `updateReadHistoryInbox` cleanly to local SQLite (**ZERO Anti-Delete resurrection!**).

5. **Crash Safety, Offline Grace & `FLOOD_WAIT_X`:**

   - Persist messages, dialogs, peers, AND updated `(pts, qts, seq)` / `channel_pts` state in the **SAME SQLite transaction** so force-close/crash mid-batch never skips or duplicates messages!

   - Pause gracefully when offline or backgrounded (no battery-draining busy loops!).

   - Parse exact `FLOOD_WAIT_X` seconds from MTProto RPC errors → honest exponential backoff + UI cooldown notice (no retry storms!).

   - On logout/account removal, cancel all sync jobs and wipe that account's chat rows cleanly.



**`S2-R12` Dialogs, Telegram Folders, Local Favorites & Forum Topics:**

- Paginated `messages.getDialogs` (including pinned & archived folders!) + `messages.getDialogFilters` (real Telegram folders!).

- Automatic accurate categorization into all **8 Plus-Messenger-style tabs**:

  `Semua` · `DM` (private users, excluding bots!) · `Grup` (basic groups) · `Supergrup` (megagroups) · `Channel` (broadcast channels) · `Bot` (`is_bot == true`) · `Belum dibaca` (`unread_count > 0`) · `Favorit` (`is_local_favorite == true`).

- Forum supergroups (`is_forum == true`) load paginated **`channels.getForumTopics`** cleanly!

- Offline-first: immediately render cached dialogs from SQLite on cold open, refreshing silently in background with subtle inline indicator (NEVER flashing `emptyList()` and resetting scroll!).



---



## PHASE 4: LIVE `Chat` TAB, READ-ONLY MESSAGE VIEWER & SEARCH



**`S2-R13` Live `Chat` Tab (Replacing Stage-1 Readiness Placeholder with Real Data!):**

- Keep Vaultline's exact **TeleDrive-calibrated proportions + M3 Expressive style** (`16.dp` gutter, `~64–68.dp` dialog rows, `42–44.dp` avatar/thumb container, `tnum` timestamps & unread counts, smooth fade scrim behind floating Mini-Player & 5-tab dock!).

- **Top Bar:** `Chat` header + live account chip + global Chat Search icon + `Auto-Save` / `WriteGate` / sync-status indicator icon (`>= 48.dp`).

- **Plus-Messenger Scrollable Capsule Tabs (`Semua · DM · Grup · Supergrup · Channel · Bot · Belum dibaca · Favorit` + real Telegram `dialogFilters` folders!):**

  - Show real live **unread badge counts (`tnum`)** cleanly.

  - Keep **independent saved scroll position per sub-tab** via `SaveableStateHolder`!

  - Local **Pin/Unpin Favorite** toggle (long-press or `⋮` menu on any dialog — purely local Vaultline preference, requires ZERO Telegram write!).

- **Dialog Rows:** avatar/thumbnail via Vaultline's bounded thumbnail pipeline (safe semaphore + cache!), title, verified/bot/forum/muted/pinned subtle Material Symbol badge, formatted last-message snippet (`maxLines = 1, Ellipsis` — **NO `basicMarquee` clipping!**), `tnum` relative/locale time, crisp unread badge, honest empty/offline/syncing/`FLOOD_WAIT` states!

- **Forum Topics Screen:** tapping a forum supergroup opens its real paginated Topic list (keeping parent dialog scroll!).

- **Honest Signed-Out State:** if signed out, keeps the real working `"Masuk ke Telegram"` CTA!



**`S2-R14` Offline-First Read-Only Message History Viewer:**

- Paginated `messages.getHistory` loading older messages smoothly upward (**preserving exact visible message anchor — ZERO jump to bottom or top on prepend!**).

- Offline-first: cached messages open instantly with zero network; subtle status pill shows `Offline`, `Menyinkronkan...`, or `Cooldown (Xs)` (`tnum`) when applicable.

- **Accurate Message Rendering (NO Crashes on UTF-16/Emoji!):**

  - Safe **UTF-16 `MessageEntity` span mapper** (clamped cleanly so surrogate-pair emojis NEVER cause `IndexOutOfBoundsException`!): bold, italic, underline, strikethrough, **spoiler (tap-to-reveal!)**, inline `codeMono`, fenced `<pre>` code blocks (`codeMono` + Copy button), clickable safe `http`/`https` links (confirmation/external browser, zero WebView exploit!), mentions, hashtags.

  - Sender name/avatar in groups/supergroups, **reply-to quote card** (tap smoothly jumps & highlights target message if loaded!), **forwarded-from label**, **edited marker**, **pinned message banner**, **date divider pills**, **`groupedId` album grid layout**, read-only **reaction counter chips**, read-only **inline keyboard preview** (clearly labeled *interaktif hadir di tahap berikutnya* — zero dead fake callback buttons!), and **linked discussion comment count** (read-only view where available!).

  - **Media Summary Cards + Instant Vaultline Viewer/Streaming:** photo, video, document, audio, voice note, video note, GIF, sticker metadata rendered cleanly with crisp MIME icon + `tnum` size/duration + **`"Simpan ke Vaultline"`** action! Tapping **video/audio/PDF/image/text/archive** opens Vaultline's existing **`LoopbackRangeServer`** streaming / preview viewer cleanly!

  - **In-Chat Search & Global Chat Search** powered offline-first by SQLite **FTS5 `trigram`** (plus online `messages.search` / `messages.searchGlobal` when connected and requested!).

  - **Clear Honest Stage-2 Composer Footer:** clean subtle read-only bar at bottom stating *"Mode baca offline & arsip aktif — kirim pesan dibuka di tahap berikutnya"* (NO fake non-functional Send button!).

  - **API 37 Predictive Back & Safe Edge-Swipe:** `Dialog/Sheet` → `In-Chat Search` → `Viewer` → `Message History` → `Forum Topics` → `Chat Sub-Tab` → `Semua` → `Beranda`, preserving parent scroll offset every single time!



---



## PHASE 5: INSTANT ZERO-REUPLOAD "SAVE TO VAULTLINE" & OPT-IN `Auto-Save`



**`S2-R15` "Simpan ke Vaultline" (Zero Bytes Downloaded, Zero Bytes Re-Uploaded!):**

Available directly on every media/document/video/audio/photo message inside Chat (and multi-select batch save!):

1. **Mode 1 — Indeks Referensi Katalog Lokal (DEFAULT — Works Even When `DriveWriteGate` Is `LOCKED`!):**

   - Writes a deduplicated catalog reference directly into Vaultline's existing cloud catalog (`peer_id`, `msg_id`, `dc_id`, file metadata, size, MIME, thumbnail ref, optional chosen Vaultline target folder, source chat label) — **0 bytes downloaded, 0 bytes uploaded, 0 Telegram writes!**

   - Shows crisp confirmation snackbar (`"Tersimpan ke katalog Vaultline"` with action *"Lihat di Berkas"*!) and displays a subtle **`Tersimpan`** badge on that message (`saved_to_vaultline_ref`).

   - Immediately discoverable in `Berkas` / `Galeri` / `Beranda` catalog counts and playable/viewable via Vaultline's existing `LoopbackRangeServer` & viewers!

2. **Mode 2 — Forward Tanpa Kutip (`drop_author = true`) ke Channel Penyimpanan (STRICTLY Requires `DriveWriteGate`!):**

   - Only offered as an explicit option in the Save sheet (choosing target storage channel such as `FilmKu`).

   - If **`DriveWriteGate` is `LOCKED`**, button MUST **refuse fail-closed** with a clear localized message (*"Izin Tulis Drive masih hanya-baca — gunakan Indeks Lokal atau buka Izin Tulis Drive di Keamanan"*), **even if `ChatWriteGate` is unlocked!**

   - If **`DriveWriteGate` is `UNLOCKED`**, executes `messages.forwardMessages(drop_author = true)` cleanly, respects **`FLOOD_WAIT_X`**, indexes the resulting drive message into Vaultline's catalog, and records success/error honestly!



**`S2-R16` Opt-In Per-Chat `Auto-Save` Rules:**

- Clean grouped M3 Expressive management screen (accessible from `Chat` top bar / dialog `⋮` menu / `Alat` → `Pusat Kontrol`!) allowing users to configure per chat/channel/bot:

  - Toggle `Enabled` (default **OFF** for every chat!)

  - Media type filters (`Video`, `Foto`, `Dokumen`, `Audio`, `Arsip`)

  - Target Vaultline folder

  - Save mode: **`Indeks Katalog Lokal`** (default, works while `DriveWriteGate` locked!) vs **`Forward Tanpa Kutip`** (strictly checks `DriveWriteGate` at runtime on every save!)

- Triggered automatically whenever the Stage-2 sync engine receives/indexes new matching messages for that `account_id` — **idempotent (never double-saves!)**, respects **`FLOOD_WAIT_X`**, and tracks `last_indexed_msg_id` & saved count (`tnum`)!



---



## PHASE 6: PERMANENT SKILL UPDATE, README SYNC, TESTS & VERIFICATION



**`S2-R17` Update Permanent Memory:**

- Update **`.agents/skills/vaultline-chat/SKILL.md`** with Stage 2 invariants: `core/chat` `ChatBridge` separation, atomic `(pts, qts, seq)` / `channel_pts` transactions, per-account `access_hash` isolation, UTF-16 entity safety, ToS §1.4 no-Anti-Delete reflection, `Save to Vaultline` / `Auto-Save` `DriveWriteGate` check, and context-recovery instruction reading `STAGE-TRACKER.md` + `STAGE-02-MASTER-PROMPT.md` + `STAGE-02-EVALUATION.md`.

- Update **`AGENTS.md`** minimally to reflect Stage 2 completion & `core/chat` module.

- Check **`.agents/skills/repo-readme/SKILL.md`**: because `core/chat`, live Telegram chat reading, FTS5 chat search, and zero-reupload *Save to Vaultline* are major real features/modules, perform a **surgical update** to `README.md` (and `.github/assets/arch-*.svg` if module diagram changes!) obeying all `repo-readme` rules (**ZERO `"aku"`**, **ZERO prose colons `:`**, **ZERO screenshots/videos/GIFs**, paired Light/Dark SVGs, `prefers-reduced-motion`, `readme-guard.yml` passing!).



**`S2-R18` Comprehensive Deterministic Unit & Robolectric Tests (ALL MUST PASS!):**

1. **Update Engine (`pts`/`qts`/`seq`/`channel_pts`):** exact match advance, duplicate drop, out-of-order buffer, gap → `getDifference`, `differenceSlice` multi-page loop, `differenceTooLong` safe resync (preserving local Favorites & Auto-Save rules!), per-channel `channel_pts` → `getChannelDifference`, `updateDeleteMessages` / `updateEditMessage` honesty, atomic rollback on simulated mid-batch crash!

2. **`FLOOD_WAIT_X` & Backoff:** exact wait parsing, bounded retries, cooldown state emitted to UI.

3. **Multi-Account Isolation:** Account A cannot read/resolve Account B's `access_hash`, dialogs, messages, FTS5 results, or Auto-Save rules; logout wipes only that account's chat rows!

4. **SQLite `STRICT` / WAL / FTS5 `trigram`:** substring search across Indonesian & English text, safe migration, zero touch to existing cloud catalog tables!

5. **Plus-Messenger Classification & Scroll/Back:** exact routing of DM / Bot / Group / Supergroups / Channel / Unread / Favorite; independent scroll state per sub-tab; prepend-history anchor preservation; back-stack priority!

6. **`UTF-16` `MessageEntity` Safety:** emojis/surrogate pairs + overlapping/out-of-bounds entities never crash!

7. **`Save to Vaultline` & `Auto-Save`:**

   - Local catalog reference succeeds with `DriveWriteGate = LOCKED` and is deduplicated (idempotent!).

   - Forward-no-quote (`drop_author`) is **strictly denied** when ONLY `ChatWriteGate` is unlocked!

   - `Auto-Save` MIME filter matching, default-OFF, idempotent `last_indexed_msg_id`, and runtime `DriveWriteGate` re-check!

8. **EN/ID String Key Parity** & **Zero Hardcoded UI Copy** check!



**`S2-R19` Verification, Clean-Room Proof & Byte-for-Byte Archival Check:**

- Verify `docs/chat-stages/STAGE-02-MASTER-PROMPT.md` matches this prompt **byte-for-byte** (`wc -l`, `wc -c`, `sha256sum`!).

- Complete **every row** (`S2-R01` – `S2-R22`) in **`docs/chat-stages/STAGE-02-EVALUATION.md`** (`0 FAIL` rows before merge!).

- Verify **`docs/UI-FEATURE-PARITY.md`** remains `0 DROPPED` across all pre-existing Vaultline tabs (`Beranda`, `Berkas [Folder | Galeri]`, `Musik`, `Alat`).

- Run `git diff --stat <base>...HEAD` confirming **zero regressions** to `core/importer`, `core/botpool`, `core/downloader-*`, `core/sync`, Tink/Keystore, `LoopbackRangeServer`, YTM engine, and signing workflows!

- Confirm **0 verbatim GPL-2.0/GPL-3.0 code** copied, **0 third-party screenshots** committed, **0 secret/URL leaks**, and **0 Telegram ToS §1.4 violations**!



---



## PHASE 7: VERSION BUMP, GITHUB ACTIONS CI, PR, SAFE MERGE & BRAND-NEW RELEASE APK



**`S2-R20` Atomic Commits & PR:**

- Read live `versionCode` & `versionName` in `app/build.gradle.kts` & `git tag -l --sort=-creatordate`. Bump `versionCode` **+1** and increment `versionName` cleanly (next patch/minor per repo convention; sync `README.md` version cell if repo keeps it synced!).

- Atomic commits on `feat/chat-stage2-sync-reader-and-save`:

  1. `docs/chat-stages/STAGE-02-MASTER-PROMPT.md` (verbatim byte-for-byte), `STAGE-TRACKER.md`, `STAGE-02-AUDIT.md`

  2. Minimal additive TL Layer 237 definitions + `core/mtproto` additive update hook

  3. `core/chat` module (SQLite `STRICT`/WAL/FTS5 schema, per-account DAOs, `pts`/`qts`/`seq`/`channel_pts` engine, `FLOOD_WAIT_X`, `ChatBridge`)

  4. `Save to Vaultline` (local index + `DriveWriteGate`-guarded `drop_author` forward) + opt-in `Auto-Save` rules engine

  5. Live `Chat` tab (Plus-Messenger counts/tabs, dialogs, forum topics, FTS5 search), read-only history viewer (UTF-16 entities, albums, media viewer/`LoopbackRangeServer` hookup), `Auto-Save` UI & EN/ID strings

  6. Deterministic unit/Robolectric tests, `.agents/skills/vaultline-chat/SKILL.md`, `AGENTS.md`, `STAGE-02-EVALUATION.md`, surgical `README.md`/SVG sync, version bump & CI fixes.

- Push & open detailed PR explicitly noting: **"Stage 2 of 5 complete; Stages 3–5 are NOT started yet."**



**`S2-R21` GitHub Actions CI, Auto-Fix & Safe Merge:**

- Watch ALL PR GitHub Actions checks (unit tests, Robolectric, `:app:lintDebug`, `:app:assembleDebug`, `readme-guard.yml`). On ANY failure, read real failing logs, fix root cause properly (never weaken tests/lint!), commit, push, and re-wait until **100% GREEN**.

- Merge PR (repo convention, default squash merge) ONLY when all checks are `success`, `mergeable == true`, `STAGE-02-EVALUATION.md` has `0 FAIL` rows, and no branch protection / required approval is bypassed. Watch **post-merge `main` CI** to GREEN!



**`S2-R22` Release APK, Tracker Finalization & Cleanup:**

- Inspect `.github/workflows/release-apk.yml` & `scripts/trigger-release.sh`; verify tag `v<NEW_VERSION_NAME>` does not exist on remote; cut annotated tag on **NEW merged green `main` commit SHA** & push (or `./scripts/trigger-release.sh`).

- Watch `release-apk.yml` to completion *(if signing fails due to external secret error, report exact log + fall back immediately to Debug APK artifact URL from the new green `main` CI run!)*.

- Verify GitHub Release APK attached, non-zero size, SHA-256 checksum, incremented `versionCode`/`versionName`, and exact `main` commit SHA.

- Update `docs/chat-stages/STAGE-TRACKER.md` (`Stage 2 = COMPLETE`, exact PR/commit/CI/release links, reminding clearly **`Stages 3–5 = NOT_STARTED`**!).

- Delete `/tmp/vaultline-chat-s2-refs/` completely and verify clean `git status`.



---



## FINAL REPORT FORMAT (HARD PROOF FIRST — ZERO FLUFF)



1. **Brand-New Stage-2 APK Download (PUT FIRST!):** GitHub Release URL, APK filename, byte size, SHA-256, signing mode, `versionName`/`versionCode`, **exact `main` commit SHA**, and `release-apk.yml` run URL.

2. **Byte-for-Byte Prompt Archival & Tracker Proof:** `docs/chat-stages/STAGE-02-MASTER-PROMPT.md` (`wc -l`, `wc -c`, `sha256sum`), `STAGE-TRACKER.md`, `STAGE-02-EVALUATION.md`, plus explicit reminder: **"Stage 2 of 5 is COMPLETE; Stages 3–5 have NOT been started yet."**

3. **TL Layer 237 & `core/chat` Architecture Proof:** exact TL items added vs reused, `pts`/`qts`/`seq`/`channel_pts` gap-recovery flow, atomic transaction proof, per-account `access_hash` isolation, `FLOOD_WAIT_X` handling, and SQLite `STRICT`/WAL/FTS5 table summary.

4. **Live `Chat` UI & Read-Only Viewer Proof:** 8 Plus-Messenger tabs + Telegram folders, forum topics, FTS5 global & per-chat search, UTF-16 entity safety, prepend-history scroll anchor, `LoopbackRangeServer`/viewer media playback, back-stack & EN/ID fit.

5. **"Save to Vaultline" & `Auto-Save` Proof:** zero-reupload local index (`DriveWriteGate` locked OK!), `drop_author` forward (`DriveWriteGate` strictly required, `ChatWriteGate` rejected!), opt-in per-chat `Auto-Save` rules & idempotency.

6. **Evaluation Scorecard (`S2-R01` – `S2-R22`), Tests, License/ToS §1.4 & CI URLs:** exact `PASS`/`FAIL`/`BLOCKED` counts, new tests added, zero GPL-2.0/GPL-3.0 verbatim copies/screenshots, zero Ghost Mode/Anti-Delete, `git diff --stat` non-regression proof, README/SVG sync status, PR + post-merge + release CI run URLs, plus 60-second real-device smoke-test checklist!


<<<VAULTLINE_STAGE_02_PROMPT_END>>>
