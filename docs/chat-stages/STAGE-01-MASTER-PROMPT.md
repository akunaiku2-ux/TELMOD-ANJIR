<<<VAULTLINE_STAGE_01_PROMPT_BEGIN>>>

# VAULTLINE TELEGRAM CHAT CLIENT — MASTER PROMPT STAGE 1 OF 5

# Scope: Scoped WriteGate Split (`DriveWriteGate` vs `ChatWriteGate`), Unified `Berkas [Folder | Galeri]` Tab, Real Stage-1 `Chat` Tab Shell, Repo Prompt Archival (Byte-for-Byte), Self-Evaluation Ledger & Full GitHub Actions Delivery



You are acting as a Principal Android Architect, Jetpack Compose Material 3 Expressive Specialist, Security Engineer, QA Auditor, and Release/CI Engineer operating inside **`akunaiku2-ux/TELMOD-ANJIR` (Vaultline)**.



---



## CRITICAL RULE A — STAGE BOUNDARY (STAGE 1 ONLY — DO NOT DO STAGES 2–5!)



This repository is adopting a full native Telegram chat client across **5 strictly separated stages**.



- **YOUR ASSIGNMENT RIGHT NOW IS 100% STAGE 1 ONLY — FINISH STAGE 1 COMPLETELY (ZERO PARTIAL WORK, ZERO HALF-WIRED FEATURES).**

- **DO NOT** implement, prototype, scaffold, or write technical design schemas for **Stages 2, 3, 4, or 5** (do NOT create fake chat data, do NOT build a partial sync engine, do NOT modify `core/tl` for chat methods, do NOT create chat database tables, do NOT write message senders, do NOT add media/sticker/voice/push subsystems!).

- Record **ONLY a brief status reminder** inside `docs/chat-stages/STAGE-TRACKER.md` stating that the overall Telegram chat mission is **NOT finished yet** and Stages 2–5 remain `NOT_STARTED` for future dedicated stage prompts.

- Every single deliverable required for **Stage 1** (listed in Sections 1–7 below) MUST be **100% implemented, tested, verified, documented, committed, CI-green, merged, and built into a fresh APK** before stopping.



---



## CRITICAL RULE B — BYTE-FOR-BYTE PROMPT ARCHIVAL & CONTEXT-LOSS RECOVERY (MANDATORY!)



To ensure you (and every future AI session that loses chat context) can always re-read the exact instructions and audit what was actually completed:



1. **Archive THIS exact prompt verbatim — byte-for-byte, zero summarization, zero paraphrasing, zero omission, zero editing — to:**

   `docs/chat-stages/STAGE-01-MASTER-PROMPT.md`

   - Copy **every single character** from `<<<VAULTLINE_STAGE_01_PROMPT_BEGIN>>>` through `<<<VAULTLINE_STAGE_01_PROMPT_END>>>` (inclusive!).

   - Do **NOT** shorten any sentence, do **NOT** replace sections with `"..."` or `"[omitted]"`, do **NOT** rewrite wording.

   - Verify integrity with `wc -l`, `wc -c`, and `sha256sum docs/chat-stages/STAGE-01-MASTER-PROMPT.md` and record those exact values inside `docs/chat-stages/STAGE-01-EVALUATION.md` and the final report.

   - **Truncation safeguard:** if you detect that the prompt you received in chat was truncated or missing the closing `<<<VAULTLINE_STAGE_01_PROMPT_END>>>` marker, **STOP IMMEDIATELY** and report the truncation honestly instead of inventing missing text!



2. **Create `docs/chat-stages/STAGE-TRACKER.md`** (brief roadmap bookmark ONLY — zero technical specs for later stages!):

   - Table tracking all 5 stages:

     - `Stage 1` — Scoped `WriteGate` split + 5-tab layout (`Beranda · Chat · Berkas [Folder | Galeri] · Musik · Alat`) + honest Stage-1 `Chat` shell → mark `IN_PROGRESS` initially, update to `COMPLETE` only after merge + post-merge CI + APK verification!

     - `Stage 2` — `NOT_STARTED` *(reminder: overall chat client mission is NOT finished yet!)*

     - `Stage 3` — `NOT_STARTED`

     - `Stage 4` — `NOT_STARTED`

     - `Stage 5` — `NOT_STARTED`

   - Record links to `STAGE-01-MASTER-PROMPT.md`, `STAGE-01-EVALUATION.md`, working branch, PR URL, merge commit SHA, CI run URLs, release tag, and APK details.



3. **Create `docs/chat-stages/STAGE-01-EVALUATION.md`:**

   - Requirement-by-requirement verification matrix copying **every numbered requirement ID** (`S1-R01` ... `S1-R20+`) from this Stage 1 prompt with columns:

     `Req ID` | `Requirement` | `Status (PASS | FAIL | BLOCKED)` | `Exact File & Line Evidence` | `Test / CI Proof` | `Notes`

   - Include a **"Context-Recovery Quick-Start"** block at the top explaining in 5 lines how a fresh AI session reads `STAGE-TRACKER.md` → `STAGE-01-MASTER-PROMPT.md` → `STAGE-01-EVALUATION.md` to confirm Stage 1 completeness or resume if interrupted.

   - **If your context resets mid-task:** immediately re-read `docs/chat-stages/STAGE-TRACKER.md`, `docs/chat-stages/STAGE-01-MASTER-PROMPT.md`, and `docs/chat-stages/STAGE-01-EVALUATION.md`, plus `git status` and `git log -n 10`, then finish every remaining `FAIL` / incomplete item without losing earlier progress!



4. **Commit all three files (`STAGE-01-MASTER-PROMPT.md`, `STAGE-TRACKER.md`, `STAGE-01-EVALUATION.md`) into the repository** inside this Stage 1 PR!



---



## 0. NON-NEGOTIABLE GUARDRAILS, LICENSE & TELEGRAM ToS COMPLIANCE



### 0.1 Zero Regression to Existing Vaultline Capabilities

- **`S1-R01` Host Isolation:** Do NOT break, weaken, rewrite, or drop ANY existing functionality in:

  - `core/tl`, `core/tl-codegen`, `core/mtproto`, `core/client`, `core/db`, `core/importer`, `core/engine`, `core/transfer`, `core/botpool`, `core/downloader-http`, `core/downloader-bt`, `core/sync`, `core/stream`, `LoopbackRangeServer`

  - Android Keystore / StrongBox + Google Tink `XChaCha20Poly1305` secret sealing

  - `sqlite-bundled 3.50.1` (`STRICT`, WAL, FTS5 `trigram`) cloud catalog schema

  - `teldrive v2.0.21` SQL, CSV/JSONL, and read-only PostgreSQL/Neon imports

  - SAF document browsing, viewers (PDF/Image/Office/Text/Archive), Trash, Backup, Sync, Channel Scanning, and Thumbnail pipeline

  - Embedded **YTM client** (`Musik` tab, Mini-Player with Close `X`, Now Playing, Synced Lyrics, MediaSessionService, offline downloads, EQ, Stats for Nerds)

  - Zero Firebase, zero analytics, zero telemetry, zero runtime remote font fetching!

- **`S1-R02` Design System Compliance:** Strictly follow Vaultline's live `docs/DESIGN.md` and `.agents/skills/vaultline-ui/SKILL.md` (exact active Material 3 Expressive + TeleDrive-calibrated proportions, uniform `16.dp` horizontal gutter, `>= 48.dp` touch targets, `heightIn(min = ...)` safe for 1.5x–2.0x font scaling, `tnum`, `codeMono`, Light/Dark/AMOLED & dynamic/user palette contrast >= 4.5:1, smooth springs, predictive back, clean bottom fade scrim behind floating Mini-Player & navigation dock).

- **`S1-R03` Bilingual Parity (EN & ID):** Preserve 100% of existing string resource keys across ALL `app/src/main/res/values*/strings.xml` folders. Add complete English AND Bahasa Indonesia strings for every new Stage-1 label (`Chat`, `[Folder | Galeri]`, all 8 chat filter tabs, `DriveWriteGate` & `ChatWriteGate` statuses/explanations/dialogs, honest Stage-1 readiness text). ZERO hardcoded user-facing strings in Kotlin!

- **`S1-R04` Clean-Room License Hygiene (`Apache-2.0` Repo!):**

  - Vaultline is **Apache-2.0**.

  - `monogram-android/monogram` is **GPL-3.0**. `forkgram/TelegramAndroid` is **GPL-2.0**. `Mahmud0808/TeleDrive` is **Apache-2.0**.

  - Inspect `LICENSE`/`NOTICE` first in every cloned repo. Clone strictly into `/tmp/vaultline-chat-s1-refs/` (`--depth 1`) and delete completely during Phase 7 cleanup.

  - Study ONLY UI/UX ergonomics, navigation grammar, component proportions, and architectural separation — write **100% original idiomatic Kotlin/Compose code**. **ZERO verbatim copy-pasting** of GPL-2.0/GPL-3.0 code, assets, logos, or trademarks, and **ZERO committed third-party screenshots**!

- **`S1-R05` Telegram API ToS §1.4 & Secret Hygiene:**

  - Do NOT add or expose Ghost Mode, hiding/tampering read/online/typing receipts, or Anti-Delete / retaining self-destructing content anywhere in `ChatWriteGate`, UI copy, or skills!

  - Never log raw cookies, auth keys, `access_hash` dumps, tokens, proxy passwords, or signed URLs.

  - Use no official Telegram logos/trademarks claiming official status.

- **`S1-R06` CI, Signing & Git Safety:**

  - Never weaken/skip tests, suppress lint blindly, disable signing, alter signing secrets, bypass branch protection, or force-push the default branch (`main`).

  - **GitHub Actions is the authoritative source of truth** for ALL builds, unit tests, Robolectric tests, `:app:lintDebug`, `:app:assembleDebug`, and release APK workflows.



---



## PHASE 1: MANDATORY FULL CODEBASE READING, CLONING & SEARCH RESEARCH



**`S1-R07` NO implementation edits until Phase 1 is 100% completed!**



### 1A. Read 100% of Related Live Vaultline Code (Never Guess — Open & Read!)

1. **Git, CI, Release & Governance:**

   - `git status`, `git log -n 25 --oneline --decorate`, `git tag -l --sort=-creatordate`, GitHub Releases, **ALL open Pull Requests** (check explicitly so zero collision occurs!), `.github/workflows/*`, `scripts/trigger-release.sh`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`.

   - `AGENTS.md`, **every file inside `.agents/skills/`**, `README.md`, `docs/DESIGN.md`, `docs/SPEC.md`, `docs/DECISIONS.md`, `docs/security.md`, `docs/UI-FEATURE-PARITY.md`, `docs/YTM-FEATURE-PARITY.md` (and any existing `docs/chat-stages/` files).

   - Record latest baseline GitHub Actions CI run status and live `versionCode` / `versionName`.

2. **Complete `WriteGate` & Security Layer Read:**

   - Search and read **EVERY single file and caller** referencing `WriteGate`, `readOnly`, `readOnlyProvider`, `DriveEngine`, write-permission gating, account/session identifiers, and Tink/Keystore settings storage across `core/*` and `app/`, plus ALL existing `WriteGate` / `DriveEngine` unit tests!

3. **Complete Navigation, Root Shell, `Berkas`, `Galeri`, `Alat` & Shared UI Read:**

   - Read 100% of `MainActivity`, root `Scaffold`, floating 5-tab navigation dock, tablet/foldable `NavigationRail`, floating Mini-Player host, navigation graph & route definitions, ALL `BackHandler` / `PredictiveBackHandler` hooks, `SaveableStateHolder` / scroll-state maps!

   - Read 100% of `Berkas` (UI screen, ViewModel, subfolder navigation stack, breadcrumbs, search, sort, filter chips, multi-select, FAB `+`, upload/new-folder dialogs, sheets, thumbnail calls, empty/error states).

   - Read 100% of `Galeri` (UI screen, ViewModel, `Grid`/`List` toggle, date headers, filter chips, thumbnail calls, viewer handoff, empty/error states).

   - Search and read **EVERY call site across the entire repo** (`Beranda`, `Alat`/`Pusat Kontrol`, `Settings`, `Search`, shortcuts, notifications, widgets, deep links) that references or navigates to `Berkas` or `Galeri`!

   - Read `Pusat Kontrol` / `Pengaturan` / `Keamanan` screens (where `DriveWriteGate` & `ChatWriteGate` controls will live), `Beranda` auth chip/state source (single source of truth!), `ui/theme/*`, shared components, `res/values*/strings.xml`, and ALL navigation/scroll/back/UI tests!



### 1B. Reference Repo Cloning & Targeted Web/Docs Search

Clone outside the Vaultline working tree into `/tmp/vaultline-chat-s1-refs/`:



    rm -rf /tmp/vaultline-chat-s1-refs

    mkdir -p /tmp/vaultline-chat-s1-refs

    cd /tmp/vaultline-chat-s1-refs

    git clone --depth 1 https://github.com/monogram-android/monogram.git

    git clone --depth 1 https://github.com/Mahmud0808/TeleDrive.git

    git clone --depth 1 https://github.com/forkgram/TelegramAndroid.git



Inspect `LICENSE`/`NOTICE` first in every repo, then perform focused Stage-1 reads:

1. **`monogram-android/monogram` (GPL-3.0):** inspect Kotlin/Compose M3 **Chat tab shell**, account switcher chip, filter-tab strip, empty/unauthenticated states, and tablet/phone adaptive dock spacing. *(Clean-room UX study only!)*

2. **`Mahmud0808/TeleDrive` (Apache-2.0):** inspect the **unified segmented pill switcher** (`[Semua | Foto | Video | Album]` visual rhythm adapted cleanly to **`[ Folder | Galeri ]`**!), compact top bar geometry, typography balance, and 5-tab/dock spacing rhythm.

3. **`forkgram/TelegramAndroid` (GPL-2.0):** inspect privacy-first UX patterns for unofficial client honesty, zero-telemetry notices, and ToS-safe category naming.

4. **Web / Official Documentation Search (use search tool when available!):**

   - Verify **Plus Messenger's split-tab categories** (`All`, `Users/DM`, `Groups`, `Supergroups`, `Channels`, `Bots`, `Unread`, `Favorites`) so labels and order feel instantly intuitive!

   - Verify **Telegram API Terms of Service §1.4** exact rules (confirming Ghost Mode / Anti-Delete prohibitions).

   - Verify **Android API 37 `PredictiveBackHandler`** and **Jetpack Compose `SaveableStateHolder`** best practices for preserving scroll/state inside segmented sub-panes inside a bottom-nav tab!



### 1C. Branch Setup & Stage-1 Pre-Change Audit

1. Create dedicated branch `feat/chat-stage1-tab-and-writegate` from the latest clean default branch (explicitly inspect & avoid colliding with any open PR!).

2. Commit **`docs/chat-stages/STAGE-01-MASTER-PROMPT.md`** (verbatim byte-for-byte!) and initial **`docs/chat-stages/STAGE-TRACKER.md`** (`Stage 1 = IN_PROGRESS`, `Stages 2–5 = NOT_STARTED`).

3. Create **`docs/chat-stages/STAGE-01-AUDIT.md`** documenting:

   - Live `WriteGate` implementation, exact callers across `core/*` & `app/`, persistence mechanism, and per-account scoping (if present)

   - Every call site currently navigating to `Galeri` or `Berkas`

   - Live `SaveableStateHolder`, scroll-state map, and `BackHandler` stack structure

   - Live `MainActivity` / `Beranda` / `Pusat Kontrol` single-source-of-truth auth state flow

   - Open PR check, baseline CI status, live `versionCode`/`versionName`, and reference repo license notes.

4. Snapshot all `Berkas` and `Galeri` interactive elements into **`docs/UI-FEATURE-PARITY.md`** BEFORE modifying them (zero drops allowed!).



---



## PHASE 2: COMPLETE SCOPED `WriteGate` SPLIT (`DriveWriteGate` vs `ChatWriteGate`)



**`S1-R08` Architecture & Backward Compatibility:**

- Adapt cleanly to Vaultline's real existing module/class naming discovered in Phase 1 (e.g., `WriteScope.DRIVE` and `WriteScope.CHAT`, backed by dedicated `DriveWriteGate` / `ChatWriteGate` or a clean `ScopedWriteGate` API — keep diffs minimal and crystal clear!).

- **100% Backward Compatible:** EVERY existing caller in `DriveEngine`, `core/sync`, `core/transfer`, `core/importer`, upload/delete/move/rename/trash flows MUST remain strictly governed by **`DriveWriteGate` (`WriteScope.DRIVE`)** with zero weakened guards!

- **Independent Storage & Scoping:** persist `DriveWriteGate` and `ChatWriteGate` states under **separate keys** (per-account scoped if existing `WriteGate` is per-account — match and strengthen existing scoping, never regress it!).



**`S1-R09` Fail-Closed Security Invariants:**

- On fresh install, newly signed-in account, imported `teldrive` database, missing preference, or corrupted/unreadable state:

  - **`DriveWriteGate` MUST default to `LOCKED` (read-only).**

  - **`ChatWriteGate` MUST default to `LOCKED` (read-only).**

- **Strict Scope Isolation:** unlocking `ChatWriteGate` MUST **NEVER** unlock `DriveWriteGate`, and unlocking `DriveWriteGate` MUST **NEVER** unlock `ChatWriteGate`!

- **Cross-Boundary Enforcement Helper:** expose a clean, tested helper enforcing that any operation saving/forwarding/copying media from a Chat scope into a Vaultline Drive channel requires **`WriteScope.DRIVE`** (`ChatWriteGate` alone MUST fail-closed and be denied!).

- **Zero ToS §1.4 Flags:** expose NO Ghost Mode, NO read-receipt blocking, NO Anti-Delete toggles.



**`S1-R10` Real Working UI Controls & Explicit Confirmation Dialogs:**

- Inside **`Pusat Kontrol` / `Pengaturan` → `Keamanan`** (styled cleanly in Vaultline's existing M3 Expressive grouped-card pattern, `24/4/2.dp`, `38–40.dp` tonal icon badges, `on*Container` contrast >= 4.5:1):

  - Display **two distinct, clearly named, working rows/controls**:

    1. **Izin Tulis Drive** (`DriveWriteGate` — governs cloud storage channels, uploads, moves, renames, deletes, sync writes).

    2. **Izin Tulis Chat** (`ChatWriteGate` — governs future chat write actions once chat messaging ships in later stages; explicitly states it does NOT unlock Drive storage!).

  - Switching EITHER scope from `Hanya-baca` → `Aktif` MUST open an **explicit confirmation dialog** detailing exactly what that scope unlocks and stating clearly that the other scope stays locked!

  - Switching EITHER scope from `Aktif` → `Hanya-baca` locks immediately with crisp visual/haptic feedback!

- Surface **`ChatWriteGate`** status directly inside the **`Chat` tab** too, wired to the **exact same single source of truth** and confirmation dialog (zero state divergence!).

- Ensure any existing Drive read-only banner/badge elsewhere in `Beranda` / `Berkas` / `Transfers` reflects **`DriveWriteGate`** accurately (never falsely triggered by unlocking `ChatWriteGate`!)?



---



## PHASE 3: PRODUCTION 5-TAB NAVIGATION (`Beranda · Chat · Berkas [Folder | Galeri] · Musik · Alat`)



**`S1-R11` Exact 5-Tab Floating Dock & Adaptive Rail Order:**

1. **`Beranda`** (Home catalog & overview)

2. **`Chat`** *(NEW — placed immediately right of `Beranda`!)*

3. **`Berkas`** *(UNIFIED tab containing **`[ Folder | Galeri ]`**!)*

4. **`Musik`** (Embedded YTM client)

5. **`Alat`** (`Pusat Kontrol`, Transfers, Bot Pool, Storage Channels, Importer, Sync, Trash, Settings)



- Compact phone floating dock: crisp `~64.dp` height, uniform `16.dp` horizontal screen margins, smooth spring active capsule, outline → filled Material Symbol transitions, `>= 48.dp` targets, **zero label truncation or ugly wrapping on `360dp` narrow phones in BOTH English AND Bahasa Indonesia!**

- Tablet/foldable/landscape `NavigationRail` mirrors the **exact same 5-tab order** and icons!

- Maintain smooth vertical bottom fade scrim + proper `contentPadding` behind floating Mini-Player + floating 5-tab dock across ALL 5 tabs!



**`S1-R12` Unified `Berkas` Tab (`[ Folder | Galeri ]`) — 100% Full Parity & Zero Lost Features:**

- Place a sleek **TeleDrive-calibrated Segmented Pill Switcher** cleanly inside the top area of `Berkas`: **`[ Folder | Galeri ]`** (`36–40.dp` visual height, `>= 48.dp` hit target via padding, active palette tonal fill, crisp spring morph/slide indicator, EN & ID localized!).

- **Independent State & Scroll Retention (`SaveableStateHolder`!):**

  - Wrap BOTH `Folder` and `Galeri` panes in `SaveableStateHolder` (`SaveableStateProvider(key = subMode)`), preserving ALL existing hoisted `LazyListState`, `LazyGridState`, and per-folder scroll maps!

  - Switching `Folder` ↔ `Galeri` MUST preserve:

    - Exact scroll index & pixel offset in BOTH panes independently!

    - `Folder` pane: subfolder path stack (`Akar` → `Movies` → ...), search query & active filter chips, sort order, multi-select mode!

    - `Galeri` pane: `Grid`/`List` mode, date group positions, media filters (`Semua`/`Foto`/`Video`/etc.), loaded thumbnail cache state!

  - Leaving `Berkas` to `Beranda`/`Chat`/`Musik`/`Alat` and returning MUST restore **BOTH the active sub-mode (`Folder` or `Galeri`) AND its exact scroll position**!

- **Clean Mode-Aware Chrome (Zero Double Top-Bars or Overlapping FABs!):**

  - `Folder` mode renders compact top-bar actions (Search toggle, New Folder, Sort), breadcrumbs, sleek file filter chips, folder/file rows, and `+` upload/folder FAB cleanly!

  - `Galeri` mode renders its media count (locale-formatted thousands separator!), `[Grid | List]` toggle, sleek filter capsule (`Semua`/`Foto`/`Video`/etc.), dense rounded thumbnail grid, date headers, and thumbnail pipeline cleanly — hide `Folder`-only FAB `+` if it doesn't apply to `Galeri` (or preserve exact existing `Galeri` actions cleanly!).

- **100% Legacy Route / Deep-Link / Shortcut Redirects:**

  - Every existing route, button, deep link, shortcut, notification, or `Beranda` row (`Gambar` / `Video`) that previously opened the standalone `Galeri` tab MUST cleanly navigate to **`Berkas` tab with `mode = GALERI` pre-selected**! (Zero broken routes, zero crashes, zero dead taps!)

- **Predictable Back-Stack & Safe Swipe-Back (API 37 `enableOnBackInvokedCallback="true"`!):**

  - Strictly ordered topmost-first dismissal: `Dialog` → `Sheet` → `Viewer` → `Multi-Select` → `Search` → `Subfolder (pop 1 level keeping scroll!)` → if `Galeri` was opened directly via shortcut from another tab (like `Beranda`), pop cleanly back to that tab (otherwise `Galeri` → `Folder` → `Beranda`, cleanly documented and unit-tested!).

  - NEVER hijack Android's left/right edge swipe-back gesture!



**`S1-R13` Production Stage-1 `Chat` Tab Shell (Zero Fake Data, Zero Dead Buttons!):**

- **Top Bar:** calm TeleDrive-calibrated `Chat` header + live **account chip/switcher** (reading the **exact same single-source-of-truth auth flow** used by `Beranda` & `Pusat Kontrol`!) + `Keamanan / Izin Tulis Chat` shortcut icon (`>= 48.dp`).

- **Plus-Messenger-Inspired Scrollable Sub-Tab Strip (`36–40.dp` visual, `>= 48.dp` hit target, saved state!):**

  Localized EN & ID capsule/chip tabs in clean order:

  **`Semua` · `DM` · `Grup` · `Supergrup` · `Channel` · `Bot` · `Belum dibaca` · `Favorit`**

  *(Remember selected sub-tab and horizontal strip scroll position inside `SaveableStateHolder`! Never clip first letters with `basicMarquee`!)*

- **Live `ChatWriteGate` Status Card:** shows exact live status (`Hanya-baca` vs `Aktif`) with working tap action opening the real confirmation dialog — explicitly reminding that **`DriveWriteGate` stays independently protected**.

- **Honest Real Stage-1 Content (NO Fake/Dummy Chat Threads!):**

  - **Signed OUT state:** crisp calm empty-state card with real working **"Masuk ke Telegram"** CTA launching Vaultline's existing Telegram login flow.

  - **Signed IN state:** crisp calm Stage-1 readiness card showing real live facts only (active account name, `DriveWriteGate` status, `ChatWriteGate` status, real count of indexed storage channels from Vaultline's catalog if available) and clearly stating in warm honest EN/ID copy that real-time message sync arrives in the next stage — **ZERO fake messages, ZERO fake avatars, ZERO fake unread counts!**

  - Contextual short description under each of the 8 filter tabs explaining cleanly what conversations belong there once Stage 2 arrives.

  - **All visible action buttons MUST work cleanly (zero dead taps!):** Connect Telegram / Manage Accounts, Open Storage Channels (`Channel Penyimpanan`), Configure `ChatWriteGate` (opens real dialog!), Configure `DriveWriteGate` (opens real dialog or jumps to `Keamanan`), Open `Berkas`.

- **Predictable Back-Stack:** `Dialog/Sheet` → `Chat` sub-tab (if not `Semua`, return to `Semua`) → `Beranda` → OS exit, respecting API 37 predictive back and safe edge-swipe zones!



**`S1-R14` Untouched Tabs Integrity:**

- **`Beranda`**, **`Musik`** (embedded YTM client, Mini-Player Close `X`, Now Playing, Synced Lyrics, MediaSession, offline downloads, Stats for Nerds), and **`Alat`** (`Pusat Kontrol`, Transfers, Bot Pool, Storage Channels, Importer, Sync, Trash, Settings) MUST remain 100% intact functionally — ONLY adjusting `Beranda` `Gambar`/`Video` links to unified `Berkas(GALERI)`, adding `DriveWriteGate`/`ChatWriteGate` controls in `Pusat Kontrol`/`Keamanan`, and reflecting the 5-tab bar order!



---



## PHASE 4: STAGE-1 PERMANENT SKILL, `AGENTS.md` & `README.md` SYNC



- **`S1-R15` Create `.agents/skills/vaultline-chat/SKILL.md`** (matching existing `.agents/skills/` frontmatter conventions — Stage 1 rules ONLY, no Stage 2 schema bloat!):

  - Documents scoped `WriteGate` invariants (`DriveWriteGate` ≠ `ChatWriteGate`, fail-closed defaults, cross-boundary rule).

  - Documents 5-tab navigation (`Beranda · Chat · Berkas [Folder | Galeri] · Musik · Alat`), `SaveableStateHolder` scroll/mode independence, and legacy `Galeri` route redirect rules.

  - Documents Telegram API ToS §1.4 prohibitions (zero Ghost Mode, zero read-status tampering, zero Anti-Delete) and clean-room GPL-2.0/GPL-3.0 → Apache-2.0 boundary.

  - **Context-Recovery Rule:** instructs every future AI session working on chat to read `docs/chat-stages/STAGE-TRACKER.md`, `docs/chat-stages/STAGE-01-MASTER-PROMPT.md`, and `docs/chat-stages/STAGE-01-EVALUATION.md` first!

- **`S1-R16` Update `AGENTS.md`** minimally to link `.agents/skills/vaultline-chat/SKILL.md` and `docs/chat-stages/STAGE-TRACKER.md` (preserving all existing rules!).

- **`S1-R17` Check `.agents/skills/repo-readme/SKILL.md`:** because the 5-tab layout (`Beranda · Chat · Berkas [Folder | Galeri] · Musik · Alat`) and scoped `WriteGate` split are real user-facing architecture changes, perform a **surgical in-place update** of `README.md` (and `.github/assets/*.svg` ONLY if affected nodes/labels become inaccurate) strictly obeying `.agents/skills/repo-readme/SKILL.md` (preserve literary voice, **ZERO `"aku"`**, **ZERO prose colons `:`**, **ZERO screenshots/videos/GIFs**, paired Light/Dark SVGs, `prefers-reduced-motion`, `readme-guard.yml` passing!).



---



## PHASE 5: COMPREHENSIVE AUTOMATED TESTS & SELF-EVALUATION



**`S1-R18` Deterministic Unit & Robolectric Tests (ALL MUST PASS):**

1. **Scoped `WriteGate` Tests:**

   - Fresh install / missing / corrupt / newly imported state → BOTH `DriveWriteGate` and `ChatWriteGate` are `LOCKED` (fail-closed!).

   - Unlocking `ChatWriteGate` keeps `DriveWriteGate` strictly `LOCKED` (and vice versa!).

   - Locking one scope leaves the other unchanged; persistence survives reload; per-account isolation holds (if Vaultline scopes gates per account!).

   - Cross-boundary helper: attempting Drive-channel save/forward with ONLY `ChatWriteGate` unlocked is **denied**!

   - All existing `DriveEngine` read-only regression tests stay GREEN!

2. **5-Tab Navigation & Unified `Berkas [Folder | Galeri]` Tests:**

   - Root tab order strictly equals `Beranda`, `Chat`, `Berkas`, `Musik`, `Alat`.

   - Legacy `Galeri` route/deep-link/`Beranda` shortcut redirects cleanly to `Berkas` with `mode = GALERI`.

   - `Folder` and `Galeri` retain independent scroll state, active filters, sort order, and subfolder stack across `Folder` ↔ `Galeri` toggles AND across switching root tabs!

   - `Chat` retains active Plus-Messenger sub-tab across root tab switches.

   - Back-stack priority across `Dialog`/`Sheet` → `Viewer` → `Multi-Select` → `Search` → `Subfolder` → `Berkas` mode/`Beranda`, AND `Chat` sub-tab → `Semua` → `Beranda`!

3. **Single-Source Auth & Gate UI Consistency Tests:**

   - `Chat` shell displays the exact same auth state as `Beranda` & `Pusat Kontrol` and the exact same `ChatWriteGate` state as `Keamanan`!

4. **EN/ID String Key Parity & Narrow-Screen Sanity Check:**

   - Verify every new Stage-1 string key exists in BOTH English and Bahasa Indonesia resource folders with zero hardcoded UI labels!



**`S1-R19` Parity, Isolation, Clean-Room & Byte-for-Byte Verification:**

- Update **`docs/UI-FEATURE-PARITY.md`**: **0 `DROPPED` / `MISSING` rows** across `Berkas`, `Galeri`, `Beranda`, `Musik`, `Alat`, `Pusat Kontrol`, and `Settings` (explicitly log every `RELOCATED` route, e.g., standalone `Galeri` tab → `Berkas` `[Galeri]` mode!).

- Run `git diff --stat <base>...HEAD` proving **ZERO unintended regressions** to MTProto transport, TL Layer 237 definitions, SQLite catalog schema, importers, `core/transfer`, `core/botpool`, `core/downloader-*`, `core/sync`, `core/stream`, Tink/Keystore crypto, YTM engine/playback/lyrics, or release signing!

- Confirm **ZERO verbatim GPL-2.0/GPL-3.0 code** copied, **ZERO third-party screenshots** committed, and **ZERO Telegram ToS §1.4 violations**!

- Verify `docs/chat-stages/STAGE-01-MASTER-PROMPT.md` matches this prompt **byte-for-byte** (record exact `wc -l`, `wc -c`, and `sha256sum`!).

- Complete **every single row** (`S1-R01` through `S1-R21`) inside **`docs/chat-stages/STAGE-01-EVALUATION.md`** with exact `file:line` & test proof! (If ANY row is `FAIL`, fix it before opening the PR / merging!)



---



## PHASE 6: VERSION BUMP, ATOMIC COMMITS, PR, CI GREEN & SAFE MERGE



**`S1-R20` Delivery Through GitHub Actions:**

1. Inspect live `versionCode` & `versionName` in `app/build.gradle.kts` and `git tag -l --sort=-creatordate`. Bump `versionCode` **+1** (strictly higher than latest release!) and increment `versionName` cleanly (next patch/minor per repo convention; sync `README.md` version cell if repo keeps it synced!).

2. **Atomic Commits** on `feat/chat-stage1-tab-and-writegate`:

   - Commit 1: Prompt archive & baseline audit (`docs/chat-stages/STAGE-01-MASTER-PROMPT.md` verbatim byte-for-byte, `docs/chat-stages/STAGE-TRACKER.md`, `docs/CHAT-STAGE-1-AUDIT.md`, baseline `docs/UI-FEATURE-PARITY.md`)

   - Commit 2: Scoped `WriteGate` split (`DriveWriteGate` + `ChatWriteGate`) + core/security isolation tests

   - Commit 3: Unified `Berkas [Folder | Galeri]` tab + legacy `Galeri` redirects + `SaveableStateHolder` scroll/mode/back preservation

   - Commit 4: 5-tab navigation (`Beranda · Chat · Berkas · Musik · Alat`) + real Stage-1 `Chat` tab shell + scoped `WriteGate` UI controls & confirmation dialogs + EN/ID strings

   - Commit 5: Permanent memory & docs (`.agents/skills/vaultline-chat/SKILL.md`, `AGENTS.md`, `docs/chat-stages/STAGE-01-EVALUATION.md`, plus surgical `README.md`/SVG sync if triggered by `repo-readme` skill!)

   - Commit 6: Navigation/scroll/back/auth/parity tests, version bump & any CI fixes.

3. Push & open detailed PR linking `STAGE-01-MASTER-PROMPT.md`, `STAGE-TRACKER.md`, `STAGE-01-EVALUATION.md`, `CHAT-STAGE-1-AUDIT.md`, and `UI-FEATURE-PARITY.md` — explicitly noting: **"Stage 1 of 5 only; Stages 2–5 are NOT started yet."**

4. Wait for **ALL GitHub Actions CI checks** (unit tests, Robolectric, `:app:lintDebug`, `:app:assembleDebug`, `readme-guard.yml` if present). On ANY failure, read the real failing log, fix the root cause properly (never weaken tests/lint!), commit, push, and re-wait until **100% GREEN**!

5. **Safe Merge Gate:** merge PR (repo convention, default squash merge) ONLY when all required checks are `success`, `mergeable == true`, no active PR collision, zero unintended core/YTM regressions, `STAGE-01-EVALUATION.md` has `0 FAIL` rows, and no branch protection / required approval is bypassed. (If blocked by human review/protection, stop cleanly with exact blocker and do NOT tag unmerged code!)

6. After merge, watch **post-merge `main` GitHub Actions CI** until **100% GREEN**!



---



## PHASE 7: BRAND-NEW STAGE-1 RELEASE APK, TRACKER UPDATE & CLEANUP



**`S1-R21` Fresh Testable APK & Cleanup:**

1. Inspect `.github/workflows/release-apk.yml` and `scripts/trigger-release.sh`. Verify tag `v<NEW_VERSION_NAME>` does not exist on remote.

2. Cut annotated tag on the **NEW merged green `main` commit SHA** & push (or run `./scripts/trigger-release.sh <NEW_VERSION_NAME> origin`).

3. Watch `release-apk.yml` to completion. *(If signing fails due to external secret error, report exact log + fall back immediately to freshly built Debug APK artifact URL from the new green `main` CI run!)*

4. Verify the **brand-new GitHub Release** exists with APK asset attached, non-zero size, SHA-256 checksum, incremented `versionCode`/`versionName`, and exact `main` commit SHA!

5. Update `docs/chat-stages/STAGE-TRACKER.md` on `main` (or via tiny docs-only commit/PR if branch-protected — note status honestly!) recording Stage 1 = `COMPLETE`, exact PR/commit/CI/release links, and **reminding clearly that Stages 2–5 remain `NOT_STARTED`**.

6. Delete `/tmp/vaultline-chat-s1-refs/` completely and verify clean `git status` (zero stray files or external screenshots!).



---



## FINAL REPORT FORMAT (HARD PROOF FIRST — ZERO FLUFF)



1. **Brand-New Stage-1 APK Download (PUT FIRST!):** GitHub Release URL, APK filename, byte size, SHA-256, signing mode, `versionName`/`versionCode`, **exact `main` commit SHA**, and `release-apk.yml` run URL.

2. **Byte-for-Byte Prompt Archival & Context-Recovery Proof:** path (`docs/chat-stages/STAGE-01-MASTER-PROMPT.md`), `wc -l`, `wc -c`, `sha256sum`, link to `STAGE-TRACKER.md` & `STAGE-01-EVALUATION.md`, plus explicit reminder: **"Stage 1 of 5 is COMPLETE; Stages 2–5 have NOT been started yet."**

3. **Scoped `WriteGate` Proof (`DriveWriteGate` vs `ChatWriteGate`):** exact files, fail-closed defaults, scope-isolation proof, cross-boundary rule, UI controls/dialogs, and unit test results.

4. **5-Tab Navigation & Unified `Berkas [Folder | Galeri]` Proof:** exact tab order, `360dp` EN/ID fit, legacy `Galeri` redirects, independent scroll/mode/back-stack retention proof, and **`0 DROPPED` rows** in `docs/UI-FEATURE-PARITY.md`.

5. **Stage-1 `Chat` Tab Shell Proof:** Plus-Messenger filter tabs, live auth consistency, `ChatWriteGate` controls, honest non-mocked readiness state, zero dead buttons.

6. **Requirement-by-Requirement Evaluation Summary (`S1-R01` – `S1-R21`):** exact `PASS`/`FAIL`/`BLOCKED` counts from `docs/chat-stages/STAGE-01-EVALUATION.md`.

7. **Research, License, ToS §1.4, Core Isolation & CI URLs:** repos cloned & deleted, searches run, zero GPL-2.0/GPL-3.0 verbatim copies, zero Ghost Mode/Anti-Delete, `git diff --stat` proof, README/SVG sync status, PR + post-merge + release CI run URLs, plus concise 60-second phone smoke-test checklist!

<<<VAULTLINE_STAGE_01_PROMPT_END>>>
