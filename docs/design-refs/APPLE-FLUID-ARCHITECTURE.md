# Apple Fluid — Architectural Design Plan (2027 ground-up redesign)

Status: **implemented** on branch `arena/038d980f-telmod-anjir`. Evidence labels used below: *read in live source*, *researched*, *verified via tests/CI*.

## 1. Why the previous attempt looked unchanged (verified root cause)

The previous attempt (PRs #47, #48, #49; forensic log `APPLE-FLUID-FORENSIC-LOG.md`) wired `VaultlineTheme` → `VaultlineFluidShapes` and a handful of `isAppleFluid()` branches in Home, dock and mini-player. However, a live-source audit found **~315 hardcoded radius call sites** across ~30 Kotlin files using `ExpressiveRadii.*` and `VaultlineExpressiveShapes.*` directly, bypassing `MaterialTheme.shapes` entirely. Result: colors changed only subtly while the unmistakable M3 Expressive geometry (24/28/20/16/4 dp) stayed everywhere. Theme Studio's selector also sat below the live preview card, so the two modes were hard to compare.

## 2. Design thesis — unmistakable, calm, classic, Android-native

Apple Fluid is a **classic satin-matte, inset-grouped design system**, explicitly **not** Liquid Glass (no refraction, no translucent bubble stacking, no backdrop-blur chains, no proprietary fonts/symbols/logos). It coexists with Material 3 Expressive behind one authoritative source, `LocalDesignStyle`, persisted by `DesignStyleStore` in app-layer SharedPreferences; `core/*` never reads it.

| Axis | Material 3 Expressive (untouched) | Apple Fluid |
| --- | --- | --- |
| Surfaces | tinted `surfaceContainer*` ladder | neutral grayscale canvas `#F2F2F7` / `#0A0A0C` / `#000000`, solid `#FFFFFF` / `#1C1C1E` / `#121214` cards, inset hairline 0.5.dp (1.dp AMOLED/high-contrast) |
| Geometry | concentric 24/4 outer/inner, card 20, control 16, sheet/dialog/hero 28 | classic 14 outer, 0 row gap, card 14, control 12, sheet/dialog 20, tag 8 |
| Navigation chrome | floating pill dock with 10.dp side margin | flush full-width docked bar, 0 side margin, 0.5.dp top hairline |
| Mini-player | floating rounded card with artwork tint gradient | flush full-width dock bar, top hairline, no card corners |
| Messaging | `primaryContainer` / `surfaceContainerLow` tails (6.dp) | solid accent outgoing / `secondaryWell` incoming, 18.dp rounded with 4.dp tail |
| Typography | `VaultlineTypography` + `MotionScheme.expressive()` | `AppleFluidTypography` optical tracking (`-0.02em` display, `0.01em` label), tight display leading ~1.14x, loose body ~1.47x, `tnum`, `MotionScheme.standard()` |
| Interaction | M3 state layers / spring | 1:1 `FluidSegmentedControl` with rubber-band + momentum commit, `fluidPressFeedback()` 0.97 snap scale, `decideFluidRelease` cancellation-safe physics |

## 3. Single authoritative style source — zero bypassed screens

`VaultlineTheme(designStyle)` is the only theme gate (`MainActivity` collects `DesignStyleStore.style`). It provides `LocalDesignStyle` and `LocalAppleFluidColors` around `MaterialExpressiveTheme`, selecting fluid vs M3E colorScheme, typography, shapes and `MotionScheme`.

The structural fix is a **style-aware radius resolver layer** in `ui/components/AppleFluidComponents.kt`:

- `fluidCardShape()`, `fluidControlShape()`, `fluidSheetShape()`, `fluidTagShape()`, `fluidGroupedShape()` — replace every `ExpressiveRadii.*` shape call inside composables. M3E receives the exact original singleton; fluid receives the classic radius.
- `fluidExpressiveRadius(token)` / `resolveFluidExpressiveRadius(token, isFluid)` plus `fluidSheetTopRadius()` / `fluidDialogRadius()` — wrap every `VaultlineExpressiveShapes.*` Dp token (hero, cardStandard, sheetTop, dialog, connected/segmented outer & inner) used by dialogs, sheets, hero cards, and connected button groups. Sheet/dialog get dedicated resolvers because their M3E 28.dp value collides with `cardHero`.
- `expressiveGroupShape(index, count)` — now `@Composable` and style-aware (14/0 vs 24/4), so grouped lists in Files, Gallery, Home, MusicTools, ToolsHub and Transfers all switch cleanly.
- `fluidBubbleShape(...)` — wired in `ChatViewerScreen` alongside fluid bubble colors.
- Default-argument traps avoided: every composable default parameter keeps the M3E sentinel and resolves the fluid shape inside the body, preserving exact M3E output when the helper is unused.

`AppleFluidSurfaceCoverageTest.everyShapeUsageResolvesThroughStyleAwareHelper` scans **all** `app/src/main/java` Kotlin files and fails if any screen reintroduces a raw `ExpressiveRadii.*` or `VaultlineExpressiveShapes.*` shape token. So coverage is enforced, not aspirational.

## 4. Motion, gesture, interruption, accessibility

`ui/motion/FluidMotion.kt`: `responseToStiffness` k=(2π/response)², springs move 0.40s/246.74, snap 0.30s/438.65, momentum 0.35s/322.27 (critically damped, `dampingRatio = 1.0`, verified against Android docs), `projectMomentum` deceleration 0.998, rubber-band c=0.55. `decideFluidRelease` guarantees pointer cancellation → `SNAP_HOME`, resting > 100 ms → velocity 0 (no ghost fling), flick-back → `CANCEL`, projected commit otherwise. High-frequency surfaces have 0 ms stagger; `rememberFluidReducedMotion()` collapses springs to a 180 ms opacity crossfade when `ANIMATOR_DURATION_SCALE = 0`.

Selected-mode switch: Settings → Penampilan → **two side-by-side schematic preview cards** (`DesignStylePreviewCard`, radio semantics, `design_preview_material` / `design_preview_apple_fluid` test tags) plus the style selector directly below (`VaultlineConnectedButtonGroup` in M3E, 1:1 `FluidSegmentedControl` in fluid). All labels and descriptions live in `values/strings.xml` and `values-in/strings.xml` (parity enforced by test).

## 5. Protection boundaries

- **Zero changes** to `core/*`, crypto/sealing, write gates, DB/schemas, protocols, Telegram ToS behavior, importers, transfers, YTM playback/lyrics/audio engines, Chat engines, navigation contracts, `testTag`s, signing workflows, or CI/release secrets.
- **Zero Liquid Glass**, zero glass-refraction dependencies, zero Apple proprietary fonts/symbols/assets. The only `Modifier.blur(` in the app is the pre-existing M3E YTM artwork effect in `MusicPlayerPanels.kt` (asserted by test as the sole owner).
- Byte-for-byte attached skills and selective MIT external references live untouched in `.agents/skills/apple-fluid-design/sources/` with SHA-256/line/byte verification in `AppleFluidSurfaceCoverageTest`; platform translation lives only in `APPLE-FLUID-ADAPTATION.md`.

## 6. Verification status

- Local JDK/Android SDK are **not installed** in this workspace, so compilation, unit tests, lint and APK assembly are verified exclusively by GitHub Actions CI on the pushed branch and post-merge commit. No fabricated local build or rendered screenshot claims.
- Real-device test checklist is provided in the PR description and final report.

## 7. Audit total 2027-01-02 — lapisan penjaga setelah v1.0.27

Audit menyeluruh menambah lapisan verifikasi yang sebelumnya tidak ada, supaya
klaim "100% permukaan" bisa diuji, bukan dijanjikan:

- **Structural guards** (`AppleFluidSurfaceCoverageTest`, 10 test): seluruh
  token radius M3E dilarang bocor (bukan hanya 5 bentuk), pembaca
  `LocalAppleFluidColors` wajib berada di balik gerbang gaya, press feedback
  dilarang menelan pointer, otak `decideFluidRelease` wajib yang benar-benar
  dipakai segmented control, dan `FluidMotion.kt` bebas API mati.
- **Composition guards** (`AppleFluidComposeSmokeTest`, 13 test): Compose
  dijalankan di Robolectric untuk 10 layar utama × 2 gaya, ditambah verifikasi
  token tema, penggantian gaya live dari Theme Studio, serta interaksi
  clique/drag segmented control.
- **Single source of truth motion**: `FluidMotion.kt` hanya menyimpan helper
  yang benar-benar dipakai produksi (`fluidMoveSpring`, `fluidSnapSpring`,
  `fluidMomentumSpring`, `FluidSheetCurve`, `decideFluidRelease`,
  `projectMomentum`, `rubberbandOffset`, `rememberFluidReducedMotion`,
  `fluidStaggerDelayMs`, `isReducedMotionScale`).

Konsekuensi arsitektural: sheet pengaturan musik, tile galeri, daftar
inset-grouped, dan dock sekarang membaca geometri dari sumber yang sama
(`fluid*Shape()` / resolver murni), sehingga menambah permukaan baru tidak bisa
lagi "lupa" ikut berganti gaya tanpa membuat CI merah.
