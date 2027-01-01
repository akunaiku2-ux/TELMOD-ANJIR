<<<VAULTLINE_STAGE_03_PROMPT_BEGIN>>>

# VAULTLINE TELEGRAM CHAT CLIENT — MASTER PROMPT STAGE 3 OF 5 (FULL ENGINEERING + TOTAL TELEGRAM-AUTHENTIC INTERACTIVE CHAT UI OVERHAUL)

# Scope: Full Interactive Text Messaging, Idempotent Outbox (`random_id`), Edit/Delete/Pin/Forward-No-Quote, Normal Read Receipts & Typing (ToS §1.4 Safe), Reactions, Polls, Channel Comments, Forum Topics, Full Bot Interactions, Multi-Account Switcher, TOTAL Chat UI Overhaul (True Directional Bubbles, Swipe-to-Reply, Inline `HH.mm`, Grouping, Hidden 5-Tab Dock in Room, Sticky Date Pill, Scroll-to-Bottom FAB, Polish of ALL Chat Screens), Byte-for-Byte Archival & Full GitHub Actions Delivery



You are acting as a Principal Android Architect, MTProto 2.0 Protocol Engineer, SQLite Systems Engineer, Jetpack Compose Material 3 Expressive & Motion Specialist, Telegram UX Craft Designer, Security Engineer, QA Auditor, and Release/CI Engineer operating inside **`akunaiku2-ux/TELMOD-ANJIR` (Vaultline)**.



---



## CRITICAL RULE A — STAGE BOUNDARY (STAGE 3 ONLY — DO NOT DO STAGES 4–5!)



Vaultline's native Telegram chat client is built across **5 strictly separated stages**.



- **YOUR ASSIGNMENT RIGHT NOW IS 100% STAGE 3 ONLY — FINISH STAGE 3 COMPLETELY (ZERO PARTIAL WORK, ZERO HALF-WIRED FEATURES, ZERO FAKE BUTTONS, ZERO RAW CARD-LIST CHAT UI!).**

- **DO NOT** implement, prototype, or scaffold **Stages 4 or 5**:

  - **NO Stage 4 rich media/upload/push** (do NOT build 8-lane parallel CDN uploaders/downloaders, photo/video/document attachment uploaders inside the chat composer, voice-note recording / Opus encoder / waveform recorder, round video notes, GIF/sticker pickers, `.tgs`/`.webm` animated sticker decoders, Vaultline→Chat file upload/sharing, or UnifiedPush/background push daemons!).

  - **NO Stage 5** (NO WebRTC voice/video calls, NO Secret Chats / E2EE DH ratcheting!).

- Record ONLY a brief status reminder inside `docs/chat-stages/STAGE-TRACKER.md` stating that the overall chat client mission is **NOT finished yet** and **Stages 4–5 remain `NOT_STARTED`**.



---



## CRITICAL RULE B — BYTE-FOR-BYTE PROMPT ARCHIVAL & CONTEXT-LOSS RECOVERY (MANDATORY!)



1. **Archive THIS exact prompt verbatim — byte-for-byte, zero summarization, zero paraphrasing, zero omission, zero editing — to:**

   `docs/chat-stages/STAGE-03-MASTER-PROMPT.md`

   - Copy **every single character** from `<<<VAULTLINE_STAGE_03_PROMPT_BEGIN>>>` through `<<<VAULTLINE_STAGE_03_PROMPT_END>>>` (inclusive!).

   - Verify integrity with `wc -l`, `wc -c`, and `sha256sum docs/chat-stages/STAGE-03-MASTER-PROMPT.md` and record exact values inside `docs/chat-stages/STAGE-03-EVALUATION.md` and the final report.

   - **Truncation safeguard:** if the prompt you received was truncated or missing `<<<VAULTLINE_STAGE_03_PROMPT_END>>>`, **STOP IMMEDIATELY** and report truncation honestly instead of inventing missing text!



2. **Update `docs/chat-stages/STAGE-TRACKER.md`** (brief roadmap bookmark ONLY — zero technical specs for Stages 4–5!):

   - Verify `Stage 1` and `Stage 2` statuses from live repo evidence first.

   - Mark `Stage 3` = `IN_PROGRESS` initially, updating to `COMPLETE` only after PR merge + post-merge CI + APK verification.

   - Keep `Stage 4` and `Stage 5` explicitly marked **`NOT_STARTED`** *(reminder: overall chat client mission is NOT finished yet!)*.

   - Record links to `STAGE-03-MASTER-PROMPT.md`, `STAGE-03-EVALUATION.md`, working branch, PR URL, merge commit SHA, CI run URLs, release tag, and APK details.



3. **Create `docs/chat-stages/STAGE-03-EVALUATION.md`:**

   - Requirement-by-requirement matrix copying **every requirement ID** (`S3-R01` ... `S3-R28`) with columns:

     `Req ID` | `Requirement` | `Status (PASS | FAIL | BLOCKED)` | `Exact File & Line Evidence` | `Test / CI Proof` | `Notes`

   - Include a 5-line **"Context-Recovery Quick-Start"** block at top so any fresh context-less AI session reads `STAGE-TRACKER.md` → `STAGE-03-MASTER-PROMPT.md` → `STAGE-03-EVALUATION.md` + `git status`/`git log -n 10` before resuming!



4. **Commit all three files inside the Stage 3 PR!**



---



## 0. REAL-DEVICE DEFECTS OBSERVED IN STAGE-2 CHAT SCREENSHOT (MUST BE 100% FIXED!)



A real phone screenshot of Vaultline's Stage-2 DM chat room (`...` / `@imyourrrrsouuuullll`, `25–26 Des 2026`) confirmed that **real Telegram messages DO load**, **HOWEVER the Chat Room UI still looks raw like a card list instead of Telegram!** Every single defect below MUST be permanently eliminated in Stage 3:



1. **Flat `fillMaxWidth()` message cards** — short messages like `iyA`, `ok ah`, `nama mu?`, and `rahmi` stretch across 100% of screen width instead of wrapping tightly (`wrapContentWidth`, `widthIn(max = ~0.80f * screenWidth)`) like true chat bubbles!

2. **Zero outgoing vs incoming visual separation** — ALL messages align LEFT in the same dark grey fill! Audit BOTH the UI renderer **AND** the TL/SQLite **`is_outgoing` (`message.flags` `out` bit!)** parsing so historical & new messages sent by the logged-in user align **RIGHT** in `primaryContainer` while incoming messages align **LEFT** in `surfaceContainerHigh`!

3. **Full date repeated inside every bubble (`25 Des 2026`, `26 Des 2026`) instead of compact inline time (`HH.mm`)** — redundant with the centered date separator pill! Replace with compact **`HH.mm`** (`tnum`) inline at bottom-right (wrapping cleanly below text only when the last line is full), plus subtle `diubah` / `✓` / `✓✓` / clock / error indicators!

4. **Sender name (`...`) repeated on every incoming bubble inside a 1-on-1 DM** — suppress repeated sender name & avatar inside private 1-on-1 DMs and Saved Messages! Show sender name (distinct harmonized color per sender) + `32.dp` bottom-aligned avatar **only** in Groups / Supergroups / Topics, and **only on the first/last bubble of a consecutive group**!

5. **No bubble grouping / tail geometry** — add consecutive same-sender grouping (`2–3.dp` intra-group gap vs `8–10.dp` sender-switch gap; `18–20.dp` outer corners vs `6.dp` inner sender-edge corners vs subtle `4–6.dp` tail corner on last bubble of a group!).

6. **5-tab floating bottom dock (`Beranda · Chat · Berkas · Musik · Alat`) still visible inside the chat room** — MUST be **hidden** whenever inside a message history, forum topic thread, or channel comment thread so the room breathes and gives clean space to the interactive composer + IME keyboard! *(Handle active YTM Mini-Player gracefully too — see `S3-R17`!)*

7. **Microscopic dot `.` avatar fallback** on punctuation-only contact names (`...`) & oversized `Simpan ke Vaultline` action bloating plain text bubbles — use a crisp centered `person`/group/channel/bot fallback icon when display title has no alphanumeric initials, and show `Simpan ke Vaultline` as a compact chip strictly on media/document bubbles (or inside the long-press context menu for text/links)!



---



## 1. NON-NEGOTIABLE GUARDRAILS, SCOPED `WriteGate`, LICENSE & ToS §1.4



- **`S3-R01` Stage-1 & Stage-2 Prerequisite Gate:** Read `docs/chat-stages/STAGE-TRACKER.md`, `STAGE-01-EVALUATION.md`, `STAGE-02-EVALUATION.md`, `STAGE-02-INDEPENDENT-AUDIT.md` (if present), and `.agents/skills/vaultline-chat/SKILL.md` FIRST. Verify Stage 1 (5-tab dock + scoped `WriteGate`) and Stage 2 (`core/chat` sync engine, SQLite `STRICT`/WAL/FTS5, reader, `Save to Vaultline`) exist cleanly on the live base branch. *(Stop honestly if critically broken or unmerged!)*

- **`S3-R02` Host Isolation:** Do NOT regress Vaultline's cloud catalog, `core/importer`, `core/botpool`, `core/downloader-http`, `core/downloader-bt`, `core/sync`, `core/stream` (`LoopbackRangeServer`), `core/engine` (`DriveEngine`), `core/transfer`, Keystore/StrongBox + Tink `XChaCha20Poly1305` sealing, `Beranda`, `Berkas [Folder | Galeri]` (independent scroll/filters/thumbnails/viewers), `Musik` (YTM, Close `X` Mini-Player, Now Playing, Aeri-grade Lyrics, MediaSession), or `Alat`. Zero Firebase, zero analytics, zero telemetry, zero runtime remote font fetching!

- **`S3-R03` Strict `ChatWriteGate` vs `DriveWriteGate` (Enforced in `core/chat`, Not Just UI!):**

  - **Every** Stage-3 chat-write RPC (`sendMessage`, `editMessage`, `deleteMessages`, `channels.deleteMessages`, `updatePinnedMessage`, `toggleDialogPin`, chat-to-chat `forwardMessages`, `sendReaction`, `sendVote`, `getBotCallbackAnswer`, `readHistory`, `channels.readHistory`, `readMentions`, `readReactions`, `readMessageContents`, `setTyping`, optional `saveDraft`) MUST fail-closed if **`ChatWriteGate` (`WriteScope.CHAT`)** is `LOCKED`!

  - **Chat → Drive storage channel** forwards/saves (`FilmKu`, etc.) MUST **still** require **`DriveWriteGate` (`WriteScope.DRIVE`)** (`ChatWriteGate` alone MUST fail-closed!).

  - When `ChatWriteGate` is `LOCKED`, Stage-2 offline reading, FTS5 search, local Favorites, local `Save to Vaultline` catalog indexing, AND full new Telegram-bubble UI still work beautifully — with a sleek compact bottom bar offering one tap to open the real **`ChatWriteGate` confirmation dialog**!

- **`S3-R04` Clean-Room License Hygiene (`Apache-2.0` Repo!):** Vaultline is **Apache-2.0**. `monogram-android/mono-rs` and `monogram-android/monogram` are **GPL-3.0**; `forkgram/TelegramAndroid` is **GPL-2.0**; `Mahmud0808/TeleDrive` is **Apache-2.0**. Clone strictly into `/tmp/vaultline-chat-s3-refs/` (`--depth 1`), inspect `LICENSE`/`NOTICE` first, study concepts/UI ergonomics/state machines ONLY, write **100% original Kotlin/Compose code**, **ZERO verbatim GPL copying**, **ZERO committed third-party screenshots**, and delete `/tmp/vaultline-chat-s3-refs/` during cleanup!

- **`S3-R05` Telegram API ToS §1.4 & Secret Hygiene:**

  - **STRICTLY ZERO** Ghost Mode, read-receipt blocking/spoofing, online/typing hiding tricks, or Anti-Delete / retaining deleted or TTL/self-destructing content!

  - Read receipts run **normally & honestly** when `ChatWriteGate` is unlocked and the user actively views a chat (or uses Mark as Read)!

  - Strictly obey **`FLOOD_WAIT_X`** & **`SLOWMODE_WAIT_X`** backoff + honest UI countdown (`tnum`)!

  - NEVER log raw `auth_key`, session bytes, cookies, `access_hash`, tokens, callback `data` secrets, proxy passwords, or signed URLs!

- **`S3-R06` Bilingual EN/ID, Accessibility & CI Integrity:**

  - 100% English & Bahasa Indonesia string key parity; ZERO hardcoded user-facing copy in Kotlin!

  - `>= 48.dp` touch targets, `heightIn(min = ...)` safe for 1.5x–2.0x dynamic font scaling, `tnum`, `codeMono`, WCAG >= 4.5:1 contrast across **Light, Dark, AMOLED, and ALL user-selectable palettes** (never assume red or blue!), TalkBack semantics, reduced-motion respect, API 37 `PredictiveBackHandler` & edge-back safety!

  - Never weaken/skip tests, suppress lint blindly, disable signing, alter secrets, bypass branch protection, or force-push `main`.



---



## PHASE 1: FULL CODEBASE READING + `core.telegram.org` RESEARCH + REFERENCE CLONING



**`S3-R07` NO implementation edits until Phase 1 is 100% completed!**



1. **Read 100% of Related Live Vaultline Code:**

   - Git state (`git status`, `git log -n 25`, tags, releases, **ALL open PRs**), `.github/workflows/*`, `scripts/trigger-release.sh`, `app/build.gradle.kts` (live `versionCode`/`versionName`), `AndroidManifest.xml`, `AGENTS.md`, ALL `.agents/skills/*`, `docs/chat-stages/*`, `docs/DESIGN.md`, `docs/UI-FEATURE-PARITY.md`, `docs/security.md`.

   - Read **ALL** of `core/chat/**`, ALL Stage-2 `Chat` UI screens/bubbles/ViewModels/sheets/navigation/DI, `ChatWriteGate` & `DriveWriteGate`, `core/tl/**` (check exact declared MTProto `layer` **AND verify `message.flags` bit position for `out` / `is_outgoing`!**), `core/tl-codegen/**`, `core/mtproto/**`, `core/client/**` (especially multi-account session registry & avatar/thumb fetch!), `res/values*/strings.xml`, `ui/theme/*`, and ALL Stage-2 tests!

2. **Mandatory Web Research (`core.telegram.org` Matching Vaultline's Exact `layer`!):**

   Verify EXACT constructor IDs, `#flags` bits, parameter order, return types, and RPC errors (`FLOOD_WAIT_X`, `SLOWMODE_WAIT_X`, `MESSAGE_EDIT_TIME_EXPIRED`, `MESSAGE_NOT_MODIFIED`, `MESSAGE_DELETE_FORBIDDEN`, `CHAT_WRITE_FORBIDDEN`, `USER_BANNED_IN_CHANNEL`, `POLL_VOTE_REQUIRED`, `MESSAGE_POLL_CLOSED`, `OPTION_INVALID`, `REACTION_INVALID`, `BOT_RESPONSE_TIMEOUT`, `QUERY_ID_INVALID`, `CHAT_SEND_PLAIN_FORBIDDEN`, `PEER_ID_INVALID`, `MSG_ID_INVALID`, `noforwards`) for:

   - `message` (`out` flag bit + `from_id`, `reply_to`, `fwd_from`, `grouped_id`, `reactions`, `reply_markup`, `edit_date`, `pinned`, `post`, `date`!)

   - `messages.sendMessage` (`InputReplyTo` vs legacy fields for Vaultline's exact layer, `no_webpage`, `silent`, `clear_draft`, `random_id`, `entities`)

   - `messages.editMessage` (`flags.11?string`, `entities`, `no_webpage`)

   - `messages.deleteMessages` (`revoke`) vs **`channels.deleteMessages`** (supergroups/channels — CRITICAL difference!)

   - `messages.forwardMessages` (`drop_author`, `drop_media_captions`, `random_id` vector)

   - `messages.updatePinnedMessage` (`silent`, `unpin`, `pm_oneside`) & `messages.toggleDialogPin`

   - `messages.readHistory` (PM/basic groups) vs **`channels.readHistory`** (supergroups/channels) + `messages.readMentions` + `messages.readReactions` + `messages.readMessageContents`

   - `messages.setTyping` (`top_msg_id`, `SendMessageAction`)

   - `messages.sendReaction` (`big`, `add_to_recent`, `reaction: Vector<Reaction>`), `messages.getAvailableReactions`

   - `messages.sendVote` (`options: Vector<bytes>`) & `messages.getPollResults`

   - `messages.getDiscussionMessage` & `messages.getReplies`

   - `messages.getBotCallbackAnswer` (`message`, `alert`, `url`, `cache_time`), `users.getFullUser` / `botInfo.commands`, `replyKeyboardMarkup`, `replyKeyboardHide`, `replyKeyboardForceReply`, `replyInlineMarkup`, `keyboardButton*`

   - `updateShortSentMessage` & `updateMessageID` (matching `random_id`!).

3. **Clone & Inspect Reference Repos (Outside Vaultline Tree!):**



       rm -rf /tmp/vaultline-chat-s3-refs

       mkdir -p /tmp/vaultline-chat-s3-refs

       cd /tmp/vaultline-chat-s3-refs

       git clone --depth 1 https://github.com/monogram-android/mono-rs.git

       git clone --depth 1 https://github.com/monogram-android/monogram.git

       git clone --depth 1 https://github.com/forkgram/TelegramAndroid.git

       git clone --depth 1 https://github.com/Mahmud0808/TeleDrive.git



   Inspect `LICENSE`/`NOTICE` first; study clean-room patterns for:

   - **`monogram-android/mono-rs` (GPL-3.0):** outbox idempotency (`random_id`), `updateMessageID`, channel vs group delete/read dispatch, slowmode/flood, bot callbacks, reactions, polls, multi-account isolation.

   - **`monogram-android/monogram` (GPL-3.0):** **Telegram-authentic Compose chat bubbles** (outgoing right / incoming left, inline timestamps, grouping corners, DM vs Group sender-name rules, swipe-to-reply, sticky date pills, scroll-to-bottom FAB, quick-reaction bar, composer morphing, reply/edit preview, `/` command popup, bot keyboards, comment threads, dialog list & account switcher!).

   - **`forkgram/TelegramAndroid` (GPL-2.0):** no-quote forward UX (`drop_author` + optional drop captions), bulk mark-as-read with unread count, clean archive/folder UX, delete confirmations.

   - **`Mahmud0808/TeleDrive` (Apache-2.0):** calm font scale, compact row heights (`~64–68.dp`), `38–44.dp` avatar/icon balance, sleek segmented filter pill rhythm, and `16.dp` screen gutters!

4. **Branch, Archive Prompt & Pre-Change Audit:**

   - Create branch `feat/chat-stage3-messaging-bots-full-ui` from latest clean `main`.

   - Save **`docs/chat-stages/STAGE-03-MASTER-PROMPT.md`** verbatim byte-for-byte, record `wc -l`, `wc -c`, `sha256sum`, and update **`docs/chat-stages/STAGE-TRACKER.md`** (`Stage 3 = IN_PROGRESS`).

   - Create **`docs/chat-stages/STAGE-03-AUDIT.md`** documenting: exact live TL `layer`, exact **`is_outgoing` bug check result** (was it TL parser, SQLite mapping, or UI renderer — or all three?!), `EXISTS` vs `MUST ADD` TL inventory for Stage 3, outbox/draft migration plan, multi-account registry audit, **full inventory of EVERY Chat UI screen needing visual overhaul**, baseline CI status, and live `versionCode`/`versionName`.



---



## PHASE 2: TL LAYER, `is_outgoing` FIX, PERSISTENT OUTBOX & `core/chat` WRITE ENGINE



- **`S3-R08` Minimal Additive TL Layer Additions + Verify `is_outgoing`:**

  - Add ONLY missing Stage-3 TL constructors/methods matching Vaultline's exact `layer` (regenerated cleanly via `core/tl-codegen`, zero broken existing IDs!).

  - Explicitly verify `message.flags` **`out` bit** decoding, `from_id` vs `peer_id`, `date` (Unix seconds → device local `HH.mm`!), and `read_outbox_max_id`! Provide a safe backfill/resync if Stage-2 SQLite accidentally stored historical outgoing messages with `is_outgoing = false`!

- **`S3-R09` Forward-Only SQLite 3.50.1 (`STRICT`, WAL) Migration (Zero Touch to Cloud Catalog!):**

  - `chat_outbox` (`account_id`, `local_id`, `random_id` **UNIQUE per account!**, `peer_key`, `topic_id`, `reply_to_msg_id`, `reply_to_top_id`, `text`, `entities_json`, `no_webpage`, `silent`, `forward_source_peer_key`, `forward_msg_ids_json`, `drop_author`, `drop_captions`, `status` [`PENDING` | `SENDING` | `SENT` | `FAILED` | `CANCELLED`], `server_msg_id`, `error_code`, `error_message_redacted`, `retry_after_epoch_ms`, `attempt_count`, `created_at`, `updated_at`)

  - `chat_drafts` (`account_id`, `peer_key`, `topic_id`, `text`, `entities_json`, `reply_to_msg_id`, `editing_msg_id`, `updated_at`)

  - `chat_bot_commands` (`account_id`, `bot_peer_key`, `command`, `description`, `updated_at`)

  - `chat_reply_keyboards` (`account_id`, `peer_key`, `markup_json`, `msg_id`, `dismissed`, `updated_at`)

  - Preserve ALL existing Stage-2 dialogs, messages, Favorites, FTS5 index, and `Auto-Save` rules!

- **`S3-R10` Persistent Idempotent Outbox Engine (`random_id` Reconciliation!):**

  1. Enqueue locally in SQLite (secure non-zero `random_id`, `status = PENDING`) → renders immediately as optimistic outgoing right-side bubble with clock icon!

  2. Dispatch FIFO per `(account_id, peer_key)`, checking **`ChatWriteGate` fail-closed before every RPC**.

  3. Reconcile `Updates` / `updateShortSentMessage` / `updateMessageID` atomically into `chat_messages` + advance `pts`/`channel_pts` (**ZERO duplicate bubble when `updateNewMessage` also arrives!**).

  4. Process-death resilience: stuck `SENDING` resets safely to `PENDING` on restart reusing the **exact same `random_id`** so Telegram deduplicates server-side!

  5. Persist **`FLOOD_WAIT_X`** & **`SLOWMODE_WAIT_X`** in `retry_after_epoch_ms` with live `tnum` countdown!

  6. Actions on `FAILED`/`PENDING`: **Retry**, **Edit & Resend**, **Copy**, **Delete Failed Item**! Honest terminal messages for `CHAT_WRITE_FORBIDDEN`, `USER_BANNED_IN_CHANNEL`, `CHAT_SEND_PLAIN_FORBIDDEN`, `PEER_ID_INVALID`.



---



## PHASE 3: FULL INTERACTIVE `core/chat` CAPABILITIES (ALL GATED BY `ChatWriteGate`!)



- **`S3-R11` Formatting, Reply, Forum Topic Sending, Edit, Delete, Pin & Forward-No-Quote:**

  - Safe **UTF-16 `MessageEntity` builder** (bold, italic, underline, strikethrough, inline `codeMono`, fenced `<pre>` code block, spoiler, links — clamped safely against surrogate-pair emoji crashes!).

  - Reply & **Forum Topic** sending (`InputReplyTo` with exact `reply_to_msg_id` + `top_msg_id` so replies never land in "General"!).

  - **Edit own messages** (`messages.editMessage`; handle `MESSAGE_EDIT_TIME_EXPIRED`, `MESSAGE_NOT_MODIFIED`).

  - **Delete messages:** dispatch **`channels.deleteMessages`** for channels/supergroups and **`messages.deleteMessages(revoke)`** for DM/basic groups! Clear confirmation dialog (*"Hapus untuk saya"* vs *"Hapus untuk semua"* where permitted; handle `MESSAGE_DELETE_FORBIDDEN`).

  - **Pin / Unpin** messages (`messages.updatePinnedMessage`) & dialogs (`messages.toggleDialogPin`, keeping Vaultline's local `Favorit` star distinct!).

  - **Chat-to-Chat Forward** with **no-quote (`drop_author`)** & optional **`drop_media_captions`** toggles (respecting `noforwards` honestly!). **Chat → Drive** storage channel forward stays **strictly gated by `DriveWriteGate`**!

- **`S3-R12` Normal Read Receipts, Bulk Mark-as-Read & Typing (ToS §1.4 Safe!):**

  - Dispatch **`channels.readHistory`** for channels/supergroups and **`messages.readHistory`** for DM/basic groups (+ `readMentions`/`readReactions` & bulk Mark as Read!) ONLY when `ChatWriteGate` is unlocked and user actively views new incoming messages.

  - Throttled **`messages.setTyping`** (respecting `top_msg_id` in forum topics, max ~1 per 4–5s, auto-stop on send/clear/background, gated by `ChatWriteGate`). **ZERO Ghost Mode / ZERO Anti-Delete!**

- **`S3-R13` Interactive Reactions, Poll Voting & Channel Comments:**

  - Reactions toggle + quick-picker (`messages.sendReaction`; handle `REACTION_INVALID` / disabled reactions!).

  - Polls single/multi/quiz voting (`messages.sendVote` + `messages.getPollResults`, `tnum` percentages!).

  - **Channel Comments / Linked Discussion Threads** (`messages.getDiscussionMessage` + `messages.getReplies`, full offline cache + send comment replies!).

- **`S3-R14` Full Bot Interactions:**

  - Clean **`/start`** button on unstarted bots.

  - **`/` Slash Command Menu** (`users.getFullUser` → `botInfo.commands`, cached per account+bot, crisp autocomplete popup above composer!).

  - **Inline Keyboard (`replyInlineMarkup`):** `keyboardButtonCallback` (`messages.getBotCallbackAnswer` w/ inline spinner, toast `message` or modal `alert`, safe timeout/error handling), `keyboardButtonUrl` (**anti-phishing confirmation dialog showing exact destination domain/URL** before launching browser/Custom Tabs!), honest localized notes on unsupported payment/mini-app buttons (zero fake no-ops!).

  - **Reply Keyboard (`replyKeyboardMarkup`):** collapsible keyboard tray below composer honoring `one_time`, `selective`, `resize`, and `replyKeyboardHide`!

- **`S3-R15` Full Multi-Account Switcher & Hard Isolation:**

  - Clean Account Switcher sheet (from `Chat` top bar, synced with `Beranda` & `Pusat Kontrol`!) listing all connected accounts with live unread badge (`tnum`), **`DriveWriteGate`** & **`ChatWriteGate`** status chips, and **"Tambah Akun"**.

  - Switching accounts cleanly cancels stale coroutines (generation token — zero cross-account flash!), swaps `account_id` across `ChatSyncEngine`, `ChatOutbox`, `ChatDao`, `ChatDrafts`, `access_hash`, `DriveWriteGate`, and `ChatWriteGate`, and restores that account's saved dialogs/tabs/scroll! ZERO cross-account leakage!



---



## PHASE 4: TOTAL TELEGRAM-AUTHENTIC, HIGHLY INTERACTIVE UI OVERHAUL (ENTIRE CHAT EXPERIENCE!)



Overhaul **EVERY** screen, bubble, gesture, sheet, and overlay inside the Chat experience — combining **authentic Telegram/Monogram chat ergonomics** with Vaultline's **M3 Expressive + TeleDrive-calibrated proportions** (`16.dp` gutter, calm typography, crisp tonal separation, `>= 48.dp` targets, `tnum`, `codeMono`, Light/Dark/AMOLED & ALL user-selectable palettes >= 4.5:1 contrast, EN/ID parity, smooth springs, API 37 predictive back!):



### `S3-R16` True Telegram Chat Room Bubbles (Eliminate ALL `03.58` Screenshot Defects!)

1. **Directional `wrapContentWidth` Bubbles (NEVER `fillMaxWidth()`!):**

   - **Outgoing (`is_outgoing == true`):** aligned **`Alignment.End` (RIGHT)**, `primaryContainer` fill with crisp `onPrimaryContainer` text, `widthIn(max = 0.80f * screenWidth)` (approx `280–310.dp` on phones, comfortable cap on tablets!). Short messages like `iyA`, `ok ah`, `rahmi` hug their text tightly!

   - **Incoming (`is_outgoing == false`):** aligned **`Alignment.Start` (LEFT)**, `surfaceContainerHigh` fill with crisp `onSurface` text (`>= 4.5:1` across Light/Dark/AMOLED & custom user palettes!), wrapping tightly!

   - **Broadcast Channel Posts:** centered/full comfortable readable card width (distinct from DM bubbles — authentic Telegram channel feel with view count / comment footer button!).

2. **Concentric Message Grouping & Subtle Sender-Tail Geometry:**

   - Consecutive same-sender messages (same calendar day & within ~3 minutes): tight **`2–3.dp` intra-group gap**; **`8–10.dp` inter-group gap** on sender change.

   - Outer corners **`18–20.dp`**, grouped inner sender-edge corners **`6.dp`**, subtle flattened **`4–6.dp` tail corner** on the bottom sender-side corner of the last bubble in a group!

   - Distinct calm subtle **tonal chat room backdrop** (quiet `surfaceContainerLowest` / subtle canvas contrast so bubbles lift clearly without harsh wireframe borders or distracting wallpaper slop!).

3. **Compact Inline Time (`HH.mm`, NOT Repeated `25 Des 2026`!):**

   - Render **`HH.mm`** (`tnum`, local device timezone, dot format in Indonesian locale e.g. `21.14`) **inline at the bottom-right** of the message whenever it fits cleanly on the last line (dropping tightly right below only when the line is full!).

   - **NEVER repeat `25 Des 2026` inside every bubble!** Day changes belong exclusively on centered **date separator pills** (`25 Des 2026`, `26 Des 2026`, *"Hari ini"*, *"Kemarin"*)!

   - Inline beside `HH.mm` inside outgoing bubbles: subtle **`diubah`**, **clock** (`PENDING`/`SENDING`), **`✓`** (`SENT`), **`✓✓`** (`readOutboxMaxId`), or clickable **red `!` error icon** (`FAILED` → Retry/Edit/Delete sheet!).

   - Inside bubbles with media/images: crisp dark translucent corner pill for `HH.mm` + checks!

4. **Smart Sender Name & Avatar Visibility:**

   - **DM 1-on-1 & Saved Messages:** **HIDE** repeated sender names & avatars inside incoming bubbles!

   - **Groups / Supergroups / Topics:** show sender name (consistent harmonized muted accent color derived deterministically from `sender_id`, readable in Light/Dark/AMOLED!) **ONLY on the first bubble** of a consecutive group, paired with a compact **`32.dp` avatar** aligned to the bottom of the sender's group!

5. **Punctuation-Only Avatar Fallback & Clean Media Actions:**

   - When contact/chat name has no alphanumeric initials (e.g., `...`!), render a crisp centered **Material Symbol person / group / channel / bot icon** (NOT a tiny lone `.` dot!).

   - Keep **`Simpan ke Vaultline`** compact & clean inside **media/document/video/audio bubbles** (and tucked neatly inside the long-press context menu for text/link messages — never bloating simple `"ok ah"` bubbles!).

6. **Rich Interactive Message Elements (100% Authentic Feel!):**

   - **Swipe-to-Reply Gesture (Non-Conflicting with Android Edge-Back!):** drag bubble gently inward (`~56–72.dp` threshold, with spring snap-back + emerging circular reply-arrow icon + crisp haptic tick!) to trigger Reply — strictly using safe horizontal inner drag margin (`>= 28.dp` from left/right screen edges) so Android's **system edge swipe-back ALWAYS wins cleanly**!

   - **Reply Quote Strip** inside bubble (accent left bar, sender name, 1-line snippet; **tap smoothly scrolls to referenced message + brief soft highlight flash!**).

   - **Sticky Floating Date Pill** appearing smoothly at the top of the message list while scrolling and fading softly away when idle!

   - **Floating Scroll-to-Bottom FAB** (appearing whenever scrolled up past latest message, with **`tnum` unread counter badge** and smooth spring pop-in/out!).

   - **Long-Press / Tap Contextual Overlay:** floating **quick-reaction emoji bar** above the bubble + crisp rounded action menu (Reply, Edit, Forward, Pin/Unpin, Copy, Save to Vaultline, Comments, Select, Delete) — plus **double-tap quick reaction** option (configurable or subtle default toggle!).

   - **Multi-Select Mode:** animated contextual top bar showing selected count (`tnum`) + bulk **Forward (no-quote!)**, **Copy**, **Save to Vaultline**, **Delete**!

   - **Spoiler Entities:** crisp muted particle/shimmer mask (`reduced-motion` safe!) revealing text smoothly on tap!

   - **Channel Post Footer:** crisp **comment count pill + `>` chevron** opening the linked discussion thread!

   - **Grouped Media Albums (`groupedId`):** clean rounded multi-photo/media mosaic with single combined bottom timestamp pill!

   - **Typing Indicator Row:** subtle animated 3-dot typing pill (only when real typing/activity updates arrive; reduced-motion safe!)!

   - **Pinned Message Bar:** sleek collapsible top strip showing current pinned message (tap jumps to message, cycle if multiple, unpin via menu!).

   - **Read-Receipt Checkmark Animation & Smooth Spring Insertion** when sending a new message!



### `S3-R17` Full-Screen Immersion: Hide 5-Tab Dock & Handle Mini-Player Cleanly!

- **Hide the 5-tab floating bottom navigation dock** whenever inside ANY Chat Room, Forum Topic Thread, or Channel Comment Thread! Restore smoothly on back navigation.

- **Active YTM Mini-Player Inside Chat Room:** when music is playing while inside a chat room, **do NOT overlap the composer or keyboard!** Either show a **Telegram-authentic ultra-slim top audio bar** directly under the chat header (playing title, Play/Pause, Close `X`, thin `() -> Float` progress hairline — tapping expands Now Playing!) OR gracefully dock/hide the bottom Mini-Player while keeping audio playing smoothly & accessible from top bar!

- **Smooth Adaptive Composer (`imePadding()` + `navigationBarsPadding()`):**

  - Rounded tonal input container (`maxLines` capped cleanly with internal scroll), **formatting toggle (`Aa`)** expanding crisp Bold/Italic/Underline/Strike/Code/Spoiler strip, **Reply / Edit preview strip** (with accent bar & `X`), **Bot `/` button**, **Reply keyboard toggle**, **Send button** (spring morph, long-press for **Send Silently** / **Disable Link Preview**!), and crisp **`ChatWriteGate` locked bar** when read-only (with 1-tap **"Buka"** confirmation dialog!).

  - **Zero dead Stage-4 Attachment / Mic / Sticker buttons!**



### `S3-R18` Complete Polish of ALL Other Chat Screens (Cohesive Telegram × Vaultline Craft!)

1. **Main `Chat` Dialog List:**

   - TeleDrive-calibrated `~64–68.dp` rows, crisp `44–46.dp` circular avatars (with real photo/thumb + clean icon fallback for punctuation names, subtle online dot where real, verified/bot/forum badge), sender bold preview in groups (`Anda:`/`Nama:`), crisp draft preview (`Draf` in semantic accent when a local draft exists!), `tnum` smart time (`HH.mm` today, `Kemarin`, weekday, or date!), pinned icon, mute icon, crisp **`tnum` unread / `@` mention badges**, swipe/long-press quick actions (Pin, Favorite, Mark Read, Mute note/local, Auto-Save, Open)!

   - Sleek Plus-Messenger capsule tabs (`Semua · DM · Grup · Supergrup · Channel · Bot · Belum dibaca · Favorit` + Telegram folders) with **`tnum` unread badges**, **zero `basicMarquee` clipping**, independent saved scroll per tab!

   - Calm **Archive collapsible row / pull-down** (Forkgram-inspired!) when archived dialogs exist.

   - Clean connection/sync pill opening the **redacted Diagnostics sheet** + **working `DriveWriteGate` / `ChatWriteGate` badges** (open/closed padlock + dynamic untruncated copy!).

   - Clean smooth **bottom fade scrim** above floating Mini-Player & 5-tab dock!

2. **Forum Topics List, Channel Comments Thread, Global & In-Chat Search (FTS5), Forward Picker Sheet (with `Tanpa kutipan` & `Hapus caption` switches!), Account Switcher Sheet, Reaction Picker Sheet, `Auto-Save` Rules Screen & Redacted Diagnostics Sheet:**

   - Apply the exact same clean M3 Expressive grouped-card geometry (`24/4/2.dp`), `16.dp` gutter, `>= 48.dp` targets, `tnum`, `codeMono`, high `on*Container` contrast across ALL palettes, Light/Dark/AMOLED support, EN/ID parity, smooth `shared-axis X` transitions, API 37 `PredictiveBackHandler` stack (`Dialog` → `Sheet` → `Popup/Emoji/Slash` → `Multi-Select` → `Reply/Edit` → `In-Chat Search` → `Comment Thread` → `Chat Room` → `Forum Topics` → `Chat Sub-Tab` → `Semua` → `Beranda`), and `SaveableStateHolder` scroll persistence everywhere!



---



## PHASE 5: REAL-PAYLOAD TESTS, PARITY, MEMORY & CLEAN-ROOM PROOF



- **`S3-R19` Deterministic Unit & Robolectric Tests (Real Binary TL + Real SQLite — NO Fake-Pass Mocks!):**

  1. Binary TL round-trip tests (`message.out` flag bit!, `sendMessage` incl. `InputReplyTo`, `editMessage`, `deleteMessages` vs `channels.deleteMessages`, `forwardMessages` `drop_author`/`drop_media_captions`, `updatePinnedMessage`, `toggleDialogPin`, `readHistory` vs `channels.readHistory`, `setTyping`, `sendReaction`, `sendVote`, `getPollResults`, `getDiscussionMessage`, `getReplies`, `getBotCallbackAnswer`, `replyInlineMarkup`/`replyKeyboardMarkup`, `botInfo.commands`!).

  2. Outbox idempotency & crash recovery on real `sqlite-bundled 3.50.1` (`random_id` unique, FIFO, `updateMessageID` + `updateNewMessage` dedup, stuck `SENDING` → `PENDING` same `random_id`, `FLOOD_WAIT_X`/`SLOWMODE_WAIT_X` countdown, terminal errors!).

  3. `ChatWriteGate` vs `DriveWriteGate` fail-closed tests on every Stage-3 write method + Chat→Drive forward denial when only `ChatWriteGate` unlocked!

  4. Multi-account isolation (Account A ↔ B mid-sync: zero leaked dialogs/messages/`access_hash`/outbox/drafts/bot commands/FTS5/gates!).

  5. **Chat Room UI & Geometry Tests (`S3-R16`–`S3-R18`!):**

     - `is_outgoing == true` aligns RIGHT (`primaryContainer`); `is_outgoing == false` aligns LEFT (`surfaceContainerHigh`); bubbles wrap tightly (`widthIn(max)`, NOT `fillMaxWidth()`)!

     - Inline time renders **`HH.mm`** (NO repeated full date `25 Des 2026` inside bubbles!), day dividers render once per date!

     - DM 1-on-1 suppresses repeated sender names inside bubbles; Group shows sender name only on first message of group!

     - Punctuation-only title (`...`) renders icon fallback instead of tiny `.`!

     - Bottom 5-tab dock is **HIDDEN** inside Chat Room / Topics Thread / Comment Thread and restored on Back!

     - Consecutive grouping corners (`18–20.dp` outer / `6.dp` inner / `4–6.dp` tail) & `2–3.dp` vs `8–10.dp` gaps!

     - Swipe-to-reply edge exclusion safety, `✓`/`✓✓` status, draft persistence, UTF-16 entity builder with emojis, reactions, polls, bot `/` menu & callback/URL confirm, back-stack priority, scroll persistence, EN/ID string key parity!

- **`S3-R20` Docs, Skill, Parity & Clean-Room Verification:**

  - Record `wc -l`, `wc -c`, `sha256sum` of **`docs/chat-stages/STAGE-03-MASTER-PROMPT.md`**!

  - Complete **every row** (`S3-R01` – `S3-R28`) inside **`docs/chat-stages/STAGE-03-EVALUATION.md`** (`0 FAIL`!).

  - Update **`.agents/skills/vaultline-chat/SKILL.md`**, **`docs/DESIGN.md`** (Chat bubble & room geometry rules!), **`AGENTS.md`**, and **`docs/UI-FEATURE-PARITY.md`** (`0 DROPPED`!).

  - Surgical **`README.md`/SVG** update if triggered by `.agents/skills/repo-readme/SKILL.md` (zero `"aku"`, zero prose colons `:`, zero screenshots/videos/GIFs, `readme-guard.yml` green!).

  - Verify `git diff --stat <base>...HEAD` (zero unintended regressions to cloud catalog, `core/importer`, `core/botpool`, `core/downloader-*`, `core/sync`, Tink/Keystore, `LoopbackRangeServer`, YTM engine, or signing!), zero verbatim GPL-2.0/GPL-3.0 code, zero third-party screenshots, zero ToS §1.4 violations!

  - If CI/emulator supports Compose screenshot rendering, capture & inspect `Chat` Dialog List, DM Room (showing left/right bubbles, `HH.mm`, hidden 5-tab dock, composer!), Group Room, Bot Keyboard, and Forward Sheet via vision! Otherwise state honestly headless rendering wasn't available.



---



## PHASE 6: VERSION BUMP, GITHUB ACTIONS CI, PR, SAFE MERGE, RELEASE APK & CLEANUP



- **`S3-R21`–`S3-R28` Delivery Lifecycle:**

  1. Read live `versionCode` & `versionName` in `app/build.gradle.kts` & `git tag -l --sort=-creatordate`. Bump `versionCode` **+1** and increment `versionName` cleanly (sync `README.md` version cell if repo convention keeps it synced!).

  2. **Atomic Commits** on `feat/chat-stage3-messaging-bots-full-ui`:

     - Commit 1: `STAGE-03-MASTER-PROMPT.md` (verbatim byte-for-byte), `STAGE-TRACKER.md`, `STAGE-03-AUDIT.md`

     - Commit 2: Stage-3 TL Layer additions + verified `message.out` / `is_outgoing` fix

     - Commit 3: SQLite migration (`chat_outbox`, `chat_drafts`, `chat_bot_commands`, `chat_reply_keyboards`) + idempotent outbox + `ChatWriteGate` enforcement

     - Commit 4: Edit/delete/pin/forward-no-quote, read receipts/typing, reactions, polls, comments, bot interactions & multi-account isolation in `core/chat`

     - Commit 5: **Total Telegram-authentic interactive Chat UI overhaul** (true directional bubbles, inline `HH.mm`, grouping/tail corners, hidden 5-tab dock + top slim YTM bar, swipe-to-reply, sticky date pill, scroll-to-bottom FAB, quick-reaction/context overlay, multi-select, animated composer + formatting + bot keyboards, polished dialog list/topics/comments/search/forward/account-switcher/Auto-Save/diagnostics + EN/ID strings)

     - Commit 6: Real binary-TL, SQLite, isolation & UI geometry tests, `STAGE-03-EVALUATION.md`, docs/skills, surgical `README.md`/SVG sync, version bump & CI fixes.

  3. Push & open detailed PR explicitly noting: **"Stage 3 of 5 complete; Stages 4–5 (rich media upload/voice/stickers/push, calls/secret chats) are NOT started yet."**

  4. Watch ALL PR GitHub Actions checks (unit tests, Robolectric, `:app:lintDebug`, `:app:assembleDebug`, `readme-guard.yml`) → read real failing logs & fix root causes properly → re-wait until **100% GREEN**!

  5. **Safe Merge** to `main` (obeying branch protections / required approvals — NEVER bypass!). Watch post-merge `main` CI until **100% GREEN**!

  6. Cut & push new annotated tag `v<NEW_VERSION_NAME>` on the **NEW merged green `main` commit SHA** (or `./scripts/trigger-release.sh`) → watch `release-apk.yml` to completion *(if signing fails due to external secret error, report exact log + fall back immediately to Debug APK artifact URL from green `main` CI!)*. Verify GitHub Release APK asset, byte size, SHA-256, incremented `versionCode`/`versionName`, and exact `main` commit SHA!

  7. Update `docs/chat-stages/STAGE-TRACKER.md` (`Stage 3 = COMPLETE`, PR/commit/CI/release links, reminding clearly **`Stages 4–5 = NOT_STARTED`**!).

  8. Delete `/tmp/vaultline-chat-s3-refs/` completely and verify clean `git status`!



---



## FINAL REPORT FORMAT (HARD PROOF FIRST — ZERO FLUFF)



1. **Brand-New Stage-3 APK Download (PUT FIRST!):** GitHub Release URL, APK filename, byte size, SHA-256, signing mode, `versionName`/`versionCode`, **exact `main` commit SHA**, and `release-apk.yml` run URL.

2. **Byte-for-Byte Archival & Tracker Proof:** `docs/chat-stages/STAGE-03-MASTER-PROMPT.md` (`wc -l`, `wc -c`, `sha256sum`), `STAGE-TRACKER.md`, `STAGE-03-EVALUATION.md` (`S3-R01` – `S3-R28` scorecard), plus explicit reminder: **"Stage 3 of 5 is COMPLETE; Stages 4–5 have NOT been started yet."**

3. **`is_outgoing` Audit & All 7 Stage-2 Screenshot Defects Fixed:** root cause of why previous DM messages all aligned left + proof every bubble defect (`wrapContentWidth`, right/left colors, inline `HH.mm`, DM name suppression, grouping/tail corners, hidden 5-tab dock + top slim YTM bar, punctuation avatar fallback, compact `Simpan ke Vaultline`) is resolved!

4. **Full Stage-3 Engineering Proof:** TL additions, outbox `random_id` crash-safety, `ChatWriteGate` vs `DriveWriteGate`, channel vs group delete/read dispatch, reactions, polls, channel comments, forum topics, bot `/` commands + inline callbacks + reply keyboards, and multi-account isolation.

5. **Interactive Telegram-Style UI Polish Summary:** swipe-to-reply (edge-back safe!), reply-jump highlight, sticky date pill, scroll-to-bottom FAB w/ unread count, quick-reaction/context overlay, multi-select, spoiler tap-to-reveal, albums, typing dots, polished dialog list/search/forward/account-switcher/`Auto-Save`/diagnostics.

6. **Tests, License/ToS §1.4, Host Isolation & CI URLs:** real binary-TL, real SQLite, and UI geometry tests; zero GPL-2.0/GPL-3.0 verbatim copies/screenshots; zero Ghost Mode/Anti-Delete; `git diff --stat`; README/SVG sync status; PR + post-merge + release CI run URLs; plus concise 60-second real-phone smoke-test checklist!

<<<VAULTLINE_STAGE_03_PROMPT_END>>>
