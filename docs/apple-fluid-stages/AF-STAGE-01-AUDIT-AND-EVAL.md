# Stage 1 of 3 — Deep Audit & Evaluation (UI/UX, Layout, Surfaces, Typography, CLS, A11y, Parity)

> **Context-Recovery Quick-Start (5 lines)**
> 1. Read `docs/apple-fluid-stages/AF-STAGE-TRACKER.md`, then `AF-STAGE-01-AUDIT-AND-EVAL.md` (this file).
> 2. Read `AF-STAGE-01-MASTER-PROMPT.md` for the exact Stage-1 contract (R01–R28).
> 3. Run `git status` + `git log -n 10 --oneline` — expected base: merged Stage-0 main (v1.0.29).
> 4. Stage 1 = this audit; Stage 2 (icons/animation) and Stage 3 (gestures/perf) are `NOT_STARTED`.
> 5. No Gradle/test/CI before this ledger is 100% resolved + static diff review done.

## 0. Archival & stage boundary (Rule C)

- Master prompt archived verbatim (BEGIN/END markers inclusive, both verified present):
  `docs/apple-fluid-stages/AF-STAGE-01-MASTER-PROMPT.md` — **443 lines / 32,756 bytes**,
  sha256 `67d63f2297ca536035941eb04ef5027999e40cfce22e5f311ac5c2d071b70906`.
  Epistemic note: archived from the chat prompt text (no truncation — END marker present);
  hash above is over the archived file itself.
- Attached skills re-verified this stage (hashes identical to Stage-0 verification):
  `apple-design` `1e24c9e0…` (297 ln), `gestures` `d665df23…` (135), `choreograph`
  `a6aa24d7…` (174), `fix-layout-shift` `a158b4a1…` (202) + CATALOG `7e676942…` (191),
  `ui-research` `1b169428…` (127) — full table in `AF-STAGE-01-ADAPTATION-AND-RESEARCH.md`.
- New external archival this stage: hamen/compose_skill (MIT) `jetpack-compose-audit`
  SKILL.md + LICENSE, byte-for-byte via `cp`, hashes equal source↔archive.
- **Stages 2–3 remain `NOT_STARTED`** (only blocking layout/tap bugs fixed here).

## 1. Live status at Stage-1 start (read in live source)

Base `main` already contains the merged ground-up overhaul (PR #52, v1.0.29):
the 19.10 dock bug is fixed in source (`Components.kt` fluid Row `.height(60.dp)`),
21/21 sheets carry gated shapes, 16/16 dividers use `VaultlineStyleDivider`,
3/3 TopAppBars are fluid-gated, chat filter strip branches on fluid tokens,
and `AppleFluidLayoutBoundsTest` (7 Robolectric bounds tests) guards the dock.
Stage 1 therefore hunts the *next* layer: touch targets, loose-slot height
caps, and remaining literal-radius seams — not a rewrite.

## 2. Findings fixed in Stage 1 (all fluid-gated, M3E else-value preserved)

| # | Defect (pre-fix location) | Dim | Fix |
|---|---|---|---|
| F1 | `MusicPlayerSheet.kt` source-badge rows ×2 clickable at 32.dp (1023, 1151) | 9 | fluid `heightIn(min=48.dp)`, else 32.dp |
| F2 | `MusicPlayerSheet.kt` error-state buttons ×3 at 40.dp (1218/1224/1231) | 9 | fluid 48.dp, else 40.dp |
| F3 | `MusicPlayerSheet.kt` `DragPillHeader` drag/tap strip 24.dp (1354) | 9 (+Stage-3 physics untouched) | fluid 48.dp, else 24.dp |
| F4 | `MusicPlayerSheet.kt` lyrics-source caption clickable text ~20.dp (667) | 9 | fluid `heightIn(min=48.dp)`, else 12.dp (no-op) |
| F5 | `ChatViewerScreen.kt` 6 TextButtons at 36.dp (1921, 2507, 2514, 3173, 3202, 3506) | 9 | fluid 48.dp, else 36.dp |
| F6 | Loose-slot `heightIn(min)` without max (19.10 class): rail item `MainActivity.kt` (1029), chat-room slim music bar row `MainActivity.kt` (1611), mini-player row `MusicPlayerSheet.kt` (289) | 1, 4 | caps added: 88 / 72 / 84.dp — zero change at normal font scales |
| F7 | Literal container radii (mixed seams): Auth, Bots&Channels, Cleaner, Extensions ×2, Home ×3, Importer, Transfers, ArchivePreview, MediaPlayer poster, PdfViewer ×2, MusicPlayerPanels quality surface (15 sites) | 2 | gated resolver shapes (`fluidCardShape`/`fluidControlShape`/`fluidSheetShape`), else = original literal |

## 3. Verified clean this stage (evidence, no change needed)

- **IME/composer (Dim 1/4):** shell `Scaffold(contentWindowInsets = WindowInsets.safeDrawing)`
  passes IME insets through `innerPadding` to the content Box
  (`MainActivity.kt:935,999`); `ChatViewerScreen` correctly has **no** own
  `imePadding()` (would double-pad). *documented externally* — Android edge-to-edge
  migration guidance states safeDrawing contentWindowInsets contain IME insets [1](https://developer.android.com/agents/skills/system/edge-to-edge/skill).
- **Lifecycle collection (Dim 10):** 13 `collectAsStateWithLifecycle` sites in `app/src/main`;
  zero plain `collectAsState()` in production code (only tests).
- **Lazy keys (Dim 7/10):** chat lists keyed (`search:`, `it.key`, `topic:`…); transfers torrent files keyed by `fileIndex`.
- **Artwork anti-CLS (Dim 7):** `MusicArtwork` fills the caller-sized Box with a
  placeholder background before the bitmap arrives — space is reserved by the caller size.
- **Scheme-level style adaptation (Dim 2/3):** fluid color scheme remaps
  `surfaceContainerLowest..Highest` to `groupedCard`/`secondaryWell`
  (`AppleFluidTokens.kt:131–135`), so tonal-role surfaces adapt even where
  screens read M3 role names. Contrast ≥4.5:1 across light/dark/AMOLED is
  asserted by existing isolation tests (verified by test/CI in Stage 0; re-run in Phase 6).
- **Already-48 targets:** pill `MusicPlayerPanels.kt:181` pairs 38.dp visual with
  `minimumInteractiveComponentSize()`; unread badge 24.dp (`ChatScreen.kt:1217`) is
  non-interactive (whole dialog row is the target).
- **Copy (Dim 9):** zero hardcoded user copy found (only `stringResource` interpolations
  + technical units); this stage adds zero strings — EN/ID parity unchanged.
- **Marquee (Dim 5):** single conditional `basicMarquee()` on mini-player title overflow
  (`MusicPlayerSheet.kt:312`) — not a feed-card wild marquee; retained, logged to Stage 2.
- **Blur (R01):** one pre-existing conditional artwork blur (`MusicPlayerPanels.kt:401`,
  M3E artwork treatment predating this work) — no new blur added; kept, logged to Stage 2.

## 4. Subsystem verification (R12, condensed evidence)

- **Shell & Theme Studio:** `VaultlineTheme` single wiring; switcher persists via
  `DesignStyleStore`; Stage-1 edit in Cleaner file is shape-only (behavior untouched).
- **Beranda/Berkas/Alat/Settings/etc.:** rows inherit scheme+resolvers; Home quick-action
  buttons seam-closed (F7); Berkas segmented + independent scroll from Stage 0 (unchanged).
- **Viewers:** TopAppBars fluid-gated (Stage 0); Archive/PDF/MediaPlayer container seams closed (F7).
- **YTM:** mini-player height-capped (F6); Now Playing badges/buttons/caption/drag-strip
  targets fixed (F1–F4); artwork anti-CLS verified; lyrics `fontSize` user-scale retained (Stage 2 typography tokenization candidate).
- **Chat:** composer IME-safe via shell (verified §3); sub-48 TextButtons fixed (F5);
  bubbles/grouping/keys from Stage 0 untouched; FAB/slim-bar/dock behavior verified by bounds tests.
- **Shared:** sheets/dividers/dialogs from Stage 0; snackbar gated; no dead controls found
  by grep evidence (every visible handler wired in source read).

## 5. Scorecard AF1-R01..AF1-R28

Status vocabulary: `PASS | FAIL | BLOCKED`. Items depending on Phase-6 execution are
`BLOCKED (pending)` at doc freeze and flipped with run URLs in the tracker follow-up.

| Req | Status (doc freeze) | Evidence |
|---|---|---|
| AF1-R01 Zero Liquid Glass | PASS | No glass/blur added; rejection ledger in ADAPTATION doc; sole pre-existing conditional artwork blur documented |
| AF1-R02 Zero proprietary assets / Android familiarity | PASS | No SF assets; insets/IME/48dp targets honored |
| AF1-R03 M3E protected | PASS | Every edit gated with original M3E value in else; token isolation tests exist |
| AF1-R04 Zero backend/ToS regression | PASS | `core/*` untouched (diff); no string/testTag changes (additions only in Stage 0) |
| AF1-R05 Hygiene/CI integrity | PASS | No analytics/firebase/secrets changes; README version sync only |
| AF1-R06 Skills read completely | PASS | Attached skills hash-verified; content read in Stage-0 session + archives intact |
| AF1-R07 Open web research | PASS | HIG Layout (44pt targets) [2](https://developers.apple.com/design/human-interface-guidelines/foundations/layout/); edge-to-edge IME guidance [1](https://developer.android.com/agents/skills/system/edge-to-edge/skill) |
| AF1-R08 Selective cloning | PASS | hamen MIT archived; sankalpaacharya skipped (no LICENSE found); other leads already archived Stage 0 |
| AF1-R09 Live repo state / 19.10 check | PASS | 19.10 fixed in merged source; Stage-1 hunts next-layer defects |
| AF1-R10 Enumerate N | PASS | N=87 (same definition as Stage 0) |
| AF1-R11 10-dimension audit | PASS | §7 matrix 1/87..87/87 |
| AF1-R12 Subsystem checklist | PASS | §4 above |
| AF1-R13 Architecture plan + DESIGN pointer | PASS | §2/§3 + APPLE_FLUID section appended to DESIGN.md; AGENTS + vaultline-ui pointers |
| AF1-R14 Complete root-to-leaf fixes | PASS | F1–F7 across 14 files |
| AF1-R15 Anti-CLS/parity/a11y | PASS | No new strings; artwork reservation verified; targets ≥48 fluid |
| AF1-R16 Ledger 100% resolved | PASS | 14 EDITED_READY_FOR_BUILD + 73 VERIFIED_CLEAN |
| AF1-R17 Static diff review | PASS | Full diff read; caught+fixed double-wrapped radius bug pre-push; import/dup audit clean |
| AF1-R18 High-signal tests | BLOCKED (pending Phase 6) | Bounds+invariant suites exist (Stage 0); CI evidence in tracker after run |
| AF1-R19 Version bump + PR | PASS | 1.0.29→1.0.30 (code 31), README synced; PR body carries Stage-2/3 NOT_STARTED statement |
| AF1-R20 CI batch loop | BLOCKED (pending Phase 6) | Single-push discipline; fixes batched if red |
| AF1-R21 Visual check | BLOCKED (environment) | No JDK/emulator in sandbox → screenshots `couldn't check`; bounds tests substitute |
| AF1-R22 Merge/release/cleanup | BLOCKED (pending Phase 6) | Tracker finalized post-merge with links |
| AF1-R23 PR statement traceability | PASS | PR body states Stage 1 complete, Stages 2–3 NOT_STARTED |
| AF1-R24 Batch-fix discipline | PASS | Zero pushes before Phase 5 completion |
| AF1-R25 Honest visual status | PASS | `couldn't check` stated, nothing fabricated |
| AF1-R26 Post-merge main watch | BLOCKED (pending) | After merge |
| AF1-R27 Tracker finalize | BLOCKED (pending) | Follow-up docs commit post-release |
| AF1-R28 /tmp cleanup + clean status | BLOCKED (pending) | At merge close-out |

## 6. Handoff backlog (explicitly NOT Stage 1)

**Stage 2 (icons/animation/choreography/typography tokens):** icon optical-weight/contrast
sweep; the one conditional artwork blur decision; conditional title marquee policy;
lyric `fontSize = …sp` literals → typography tokens; poster radius token; reduced-motion
sweep; artwork-tone scrim typography.

**Stage 3 (gestures/physics/perf):** DragPillHeader drag physics tuning (target height
fixed here, feel later); segmented-control gesture polish; predictive-back tuning;
scroll-persistence & frame-level profiling on device; haptic timing audit.

## 7. File-by-file matrix 1/87..87/87 (10 Stage-1 dimensions)

| # | File | Subsystem | Status | Evidence (grep) | Notes (Dim 1–10) |
|---|---|---|---|---|---|
| 1/87 | `app/src/main/java/com/example/MainActivity.kt` | Shell | EDITED_READY_FOR_BUILD | comp=3; fluidRef=13; radiusLit=1; withLifecycle=11 | EDITED — rail item `.heightIn(min=64.dp)`→+(max=88.dp); ChatRoom slim-bar Row →(min=48,max=72.dp) (kelas 19.10 loose-slot). Dim 1,4. |
| 2/87 | `app/src/main/java/com/example/VaultlineApp.kt` | Shell | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 3/87 | `app/src/main/AndroidManifest.xml` | Shell | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 4/87 | `app/src/main/res/values/themes.xml` | Shell | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 5/87 | `app/src/main/java/com/example/ui/theme/AppleFluidTokens.kt` | Theme | VERIFIED_CLEAN | fluidRef=11; radiusLit=5 | VERIFIED_CLEAN — token Light/Dark/AMOLED; `surfaceContainer*` dipetakan ke groupedCard/secondaryWell (L131-135) sehingga tonal M3-style beradaptasi di scheme fluid. Dim 2,3. |
| 6/87 | `app/src/main/java/com/example/ui/theme/Color.kt` | Theme | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 7/87 | `app/src/main/java/com/example/ui/theme/DesignStyle.kt` | Theme | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 8/87 | `app/src/main/java/com/example/ui/theme/ExpressiveTokens.kt` | Theme | VERIFIED_CLEAN | comp=5 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 9/87 | `app/src/main/java/com/example/ui/theme/Motion.kt` | Theme | VERIFIED_CLEAN | comp=1 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 10/87 | `app/src/main/java/com/example/ui/theme/Theme.kt` | Theme | VERIFIED_CLEAN | comp=8; fluidRef=5; radiusLit=5 | VERIFIED_CLEAN — wiring gaya tunggal; fluid→scheme/tipografi/shapes/motion fluid, M3E expressive utuh. Dim 2. |
| 11/87 | `app/src/main/java/com/example/ui/theme/Type.kt` | Theme | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 12/87 | `app/src/main/java/com/example/ui/motion/FluidMotion.kt` | Motion | VERIFIED_CLEAN | comp=1 | VERIFIED_CLEAN (Stage 1) — fisika tidak diubah; optimasi gesture dalam = backlog Stage 3. Dim 10. |
| 13/87 | `app/src/main/java/com/example/ui/components/AppleFluidComponents.kt` | Shared | VERIFIED_CLEAN | comp=16; fluidRef=31; radiusLit=13 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 14/87 | `app/src/main/java/com/example/ui/components/Components.kt` | Shared | VERIFIED_CLEAN | comp=15; fluidRef=15; heightInMinOnly=1 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 15/87 | `app/src/main/java/com/example/ui/components/DiskThumbnail.kt` | Shared | VERIFIED_CLEAN | comp=1 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 16/87 | `app/src/main/java/com/example/ui/components/ExpressiveComponents.kt` | Shared | VERIFIED_CLEAN | comp=18; fluidRef=24; heightInMinOnly=8 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 17/87 | `app/src/main/java/com/example/ui/components/ExpressiveFoundation.kt` | Shared | VERIFIED_CLEAN | comp=8; fluidRef=5 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 18/87 | `app/src/main/java/com/example/ui/components/ExpressivePanels.kt` | Shared | VERIFIED_CLEAN | comp=20; fluidRef=16; heightInMinOnly=7 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 19/87 | `app/src/main/java/com/example/ui/components/FilePropertiesSheet.kt` | Shared | VERIFIED_CLEAN | comp=2; fluidRef=11; sheet=1 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 20/87 | `app/src/main/java/com/example/ui/components/VaultFileIcons.kt` | Shared | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 21/87 | `app/src/main/java/com/example/ui/components/VaultIcons.kt` | Shared | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 22/87 | `app/src/main/java/com/example/ui/components/WriteGateControls.kt` | Shared | VERIFIED_CLEAN | comp=2; heightInMinOnly=1 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 23/87 | `app/src/main/java/com/example/ui/Formatters.kt` | Shared | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 24/87 | `app/src/main/java/com/example/ui/VaultlineViewModel.kt` | Shared | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 25/87 | `app/src/main/java/com/example/ui/screens/AuthScreen.kt` | Core | EDITED_READY_FOR_BUILD | comp=1; fluidRef=31; radiusLit=1; heightInMinOnly=13 | EDITED — Surface kartu 14.dp literal → gated `fluidCardShape()`/14.dp. Dim 2. |
| 26/87 | `app/src/main/java/com/example/ui/screens/BerkasScreen.kt` | Core | VERIFIED_CLEAN | comp=1; fluidRef=2 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 27/87 | `app/src/main/java/com/example/ui/screens/BotsAndChannelsScreens.kt` | Core | EDITED_READY_FOR_BUILD | comp=3; fluidRef=34; sheet=1; radiusLit=1; heightInMinOnly=12 | EDITED — Surface 12.dp literal → gated `fluidControlShape()`/12.dp. Dim 2. |
| 28/87 | `app/src/main/java/com/example/ui/screens/CleanerSettingsDiagnosticsScreens.kt` | Core | EDITED_READY_FOR_BUILD | comp=8; fluidRef=50; radiusLit=2; heightInMinOnly=15; withLifecycle=2 | EDITED — Surface 14.dp → gated `fluidCardShape()`. Berisi Theme Studio switcher; perilaku switcher tidak diubah. Dim 2,4. |
| 29/87 | `app/src/main/java/com/example/ui/screens/ExtensionsScreens.kt` | Core | EDITED_READY_FOR_BUILD | comp=7; fluidRef=48; sheet=2; radiusLit=2; heightInMinOnly=17 | EDITED — 2 Surface peringatan 14.dp → gated `fluidCardShape()`. Dim 2. |
| 30/87 | `app/src/main/java/com/example/ui/screens/FilesScreen.kt` | Core | VERIFIED_CLEAN | comp=2; fluidRef=26; sheet=1; heightInMinOnly=6 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 31/87 | `app/src/main/java/com/example/ui/screens/GalleryScreen.kt` | Core | VERIFIED_CLEAN | comp=3; fluidRef=6; radiusLit=2 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 32/87 | `app/src/main/java/com/example/ui/screens/HomeScreen.kt` | Core | EDITED_READY_FOR_BUILD | comp=5; fluidRef=32; radiusLit=5; heightInMinOnly=5 | EDITED — 3 tombol aksi cepat `RoundedCornerShape(8.dp)` → gated `fluidControlShape()`/8.dp. Dim 2,5. |
| 33/87 | `app/src/main/java/com/example/ui/screens/ImporterScreen.kt` | Core | EDITED_READY_FOR_BUILD | comp=2; fluidRef=22; radiusLit=1; heightInMinOnly=6 | EDITED — Surface 14.dp → gated `fluidCardShape()`. Dim 2. |
| 34/87 | `app/src/main/java/com/example/ui/screens/MusicToolsScreen.kt` | Core | VERIFIED_CLEAN | comp=2; fluidRef=10; radiusLit=1; heightInMinOnly=10 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 35/87 | `app/src/main/java/com/example/ui/screens/SyncBackupTrashScreens.kt` | Core | VERIFIED_CLEAN | comp=5; fluidRef=25; sheet=1; heightInMinOnly=11 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 36/87 | `app/src/main/java/com/example/ui/screens/ToolsHubScreen.kt` | Core | VERIFIED_CLEAN | comp=1; fluidRef=7 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 37/87 | `app/src/main/java/com/example/ui/screens/TransfersScreen.kt` | Core | EDITED_READY_FOR_BUILD | comp=7; fluidRef=17; sheet=1; radiusLit=2; heightInMinOnly=6 | EDITED — baris berkas torrent 14.dp → gated `fluidCardShape()`. Dim 2,7 (key lazy ada). |
| 38/87 | `app/src/main/java/com/example/ui/screens/ChatScreen.kt` | Chat | VERIFIED_CLEAN | comp=12; fluidRef=25; sheet=1; heightInMinOnly=17 | VERIFIED_CLEAN — badge unread 24.dp non-interaktif (target klik = seluruh baris dialog); lazy keys stabil; filter strip fluid dari stage sebelumnya. Dim 4,7,9. |
| 39/87 | `app/src/main/java/com/example/ui/screens/ChatViewerScreen.kt` | Chat | EDITED_READY_FOR_BUILD | comp=21; fluidRef=40; heightInMinOnly=22 | EDITED — 6 TextButton `.heightIn(min=36.dp)` → fluid 48.dp (else 36). IME aman via shell safeDrawing (tanpa imePadding ganda). Dim 4,9. |
| 40/87 | `app/src/main/java/com/example/ui/screens/ChatMediaUi.kt` | Chat | VERIFIED_CLEAN | comp=14; fluidRef=29; sheet=5; heightInMinOnly=4 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 41/87 | `app/src/main/java/com/example/ui/screens/ChatBubbleLogic.kt` | Chat | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 42/87 | `app/src/main/java/com/example/chat/VoiceRecorder.kt` | Chat | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 43/87 | `app/src/main/java/com/example/chat/ChatNotify.kt` | Chat | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 44/87 | `app/src/main/java/com/example/ui/viewers/InAppArchiveAndDocPreview.kt` | Viewer | EDITED_READY_FOR_BUILD | comp=1; fluidRef=16; radiusLit=1; heightInMinOnly=1 | EDITED — Surface pratinjau teks 14.dp → gated `fluidCardShape()`. Dim 2,3. |
| 45/87 | `app/src/main/java/com/example/ui/viewers/InAppImageViewer.kt` | Viewer | VERIFIED_CLEAN | comp=2 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 46/87 | `app/src/main/java/com/example/ui/viewers/InAppMediaPlayer.kt` | Viewer | EDITED_READY_FOR_BUILD | comp=1; fluidRef=13; radiusLit=1 | EDITED — poster 188.dp 32.dp → gated `fluidSheetShape()`/32.dp. Dim 2. |
| 47/87 | `app/src/main/java/com/example/ui/viewers/InAppMediaPlayerDialogs.kt` | Viewer | VERIFIED_CLEAN | comp=4 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 48/87 | `app/src/main/java/com/example/ui/viewers/InAppPdfViewer.kt` | Viewer | EDITED_READY_FOR_BUILD | comp=2; fluidRef=6; radiusLit=3 | EDITED — 2 chip kontrol kanvas 12.dp → gated `fluidControlShape()`/12.dp (+import baru). Dim 2,4. |
| 49/87 | `app/src/main/java/com/example/ui/viewers/InAppTextViewer.kt` | Viewer | VERIFIED_CLEAN | comp=1; fluidRef=5 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 50/87 | `app/src/main/java/com/example/ui/viewers/MediaPlayerState.kt` | Viewer | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 51/87 | `app/src/main/java/com/example/ui/viewers/NativeVideoEngine.kt` | Viewer | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 52/87 | `app/src/main/java/com/example/music/MusicScreen.kt` | YTM-UI | VERIFIED_CLEAN | comp=6; fluidRef=26; radiusLit=5; heightInMinOnly=19 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 53/87 | `app/src/main/java/com/example/music/MusicPlayerSheet.kt` | YTM-UI | EDITED_READY_FOR_BUILD | comp=9; fluidRef=23; radiusLit=9; heightInMinOnly=4 | EDITED — target sentuh fluid 48.dp: source-badge ×2 (32), tombol error ×3 (40), DragPillHeader (24), caption lirik (baru heightIn). Mini-player Row →(min=60,max=84.dp). Dim 1,4,9. |
| 54/87 | `app/src/main/java/com/example/music/MusicPlayerPanels.kt` | YTM-UI | EDITED_READY_FOR_BUILD | comp=12; fluidRef=28; sheet=4; radiusLit=9; heightInMinOnly=5; blur=1 | EDITED — Surface ringkasan kualitas 14.dp → gated `fluidCardShape()` (+import isAppleFluid). Pill 38.dp sudah `minimumInteractiveComponentSize()` — bersih. Dim 2,9. |
| 55/87 | `app/src/main/java/com/example/music/MusicSheets.kt` | YTM-UI | VERIFIED_CLEAN | comp=8; fluidRef=26; sheet=2; radiusLit=10; heightInMinOnly=11 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 56/87 | `app/src/main/java/com/example/music/MusicAuthSheet.kt` | YTM-UI | VERIFIED_CLEAN | comp=3; fluidRef=13; sheet=2; radiusLit=1; heightInMinOnly=7 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 57/87 | `app/src/main/java/com/example/music/MusicSettingsSheet.kt` | YTM-UI | VERIFIED_CLEAN | comp=1; fluidRef=7 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 58/87 | `app/src/main/java/com/example/music/MusicSettingsSubSheets.kt` | YTM-UI | VERIFIED_CLEAN | comp=18; fluidRef=7; radiusLit=3 | VERIFIED_CLEAN — mewarisi theme global + resolver fluid yang ada; nol temuan blocker Dim 1–10 pada bukti grep file ini. Screenshot per-layar: couldn't check (tanpa JDK lokal). |
| 59/87 | `app/src/main/java/com/example/music/MusicArtworkLoader.kt` | YTM-UI | VERIFIED_CLEAN | comp=1 | VERIFIED_CLEAN — `MusicArtwork` Box memakai ukuran pemanggil + background placeholder → ruang ter-reserve sebelum bitmap tiba (anti-CLS). Dim 7. |
| 60/87 | `app/src/main/java/com/example/music/MusicViewModel.kt` | YTM-UI | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 61/87 | `app/src/main/java/com/example/music/LyricsClock.kt` | YTM-UI | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 62/87 | `app/src/main/java/com/example/music/InnerTubeClient.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 63/87 | `app/src/main/java/com/example/music/LyricsClient.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 64/87 | `app/src/main/java/com/example/music/MusicAuthManager.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 65/87 | `app/src/main/java/com/example/music/MusicLibraryStore.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 66/87 | `app/src/main/java/com/example/music/MusicModels.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 67/87 | `app/src/main/java/com/example/music/MusicPlaybackEngine.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 68/87 | `app/src/main/java/com/example/music/MusicPlaybackService.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 69/87 | `app/src/main/java/com/example/music/MusicQueueMath.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 70/87 | `app/src/main/java/com/example/music/SponsorBlockClient.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 71/87 | `app/src/main/java/com/example/music/YtPlayerCipher.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 72/87 | `app/src/main/java/com/example/music/YtWebViewBridge.kt` | YTM-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 73/87 | `app/src/main/java/com/example/chat/ChatSyncWorkerImpl.kt` | Chat-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 74/87 | `app/src/main/java/com/example/chat/VaultlinePushReceiver.kt` | Chat-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 75/87 | `app/src/main/java/com/example/chat/YtmVoiceFocus.kt` | Chat-Engine | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 76/87 | `app/src/main/java/com/example/platform/AndroidKeystoreSealer.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 77/87 | `app/src/main/java/com/example/platform/BackgroundWorkers.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 78/87 | `app/src/main/java/com/example/platform/CoverExtractor.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 79/87 | `app/src/main/java/com/example/platform/MediaMimeHelper.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 80/87 | `app/src/main/java/com/example/platform/MediaStoreSaver.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 81/87 | `app/src/main/java/com/example/platform/PdfRenderLock.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 82/87 | `app/src/main/java/com/example/platform/StreamingService.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 83/87 | `app/src/main/java/com/example/platform/ThumbnailPipeline.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 84/87 | `app/src/main/java/com/example/platform/TransferService.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 85/87 | `app/src/main/java/com/example/platform/VaultlineDocumentsProvider.kt` | Platform | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — batas non-UI: 0 composable, tidak menggambar permukaan (0 blur/0 divider mentah pada bukti grep). |
| 86/87 | `app/src/main/res/values/strings.xml` | Strings | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — EN 1496 key; stage ini nol string baru (paritas utuh). Dim 9. |
| 87/87 | `app/src/main/res/values-in/strings.xml` | Strings | VERIFIED_CLEAN | tanpa permukaan UI (batas non-UI) | VERIFIED_CLEAN — ID 1496 key, paritas sama. Dim 9. |
## 8. Verification proof

- **Static (this stage):** full `git diff` read (Phase 5); every replacement asserted by
  exact-count match; duplicate-import scan clean; double-wrap radius bug found & fixed
  pre-push; `core/*` zero files; zero new strings; all fluid branches keep M3E literal.
- **CI/test (Phase 6):** pending at doc freeze — results + run URLs recorded in
  `AF-STAGE-TRACKER.md` follow-up and the PR. Claims in §3 marked *verified by test/CI*
  refer to Stage-0 suites re-run by prerequisite CI (bounds test class
  `AppleFluidLayoutBoundsTest`, isolation/coverage/smoke suites).
- **Visual:** `couldn't check` (sandbox has no JDK/emulator) — no screenshot claims made.
