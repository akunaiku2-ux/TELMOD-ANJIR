# Stage 1 — Adaptation & Research Companion

Companion to `AF-STAGE-01-AUDIT-AND-EVAL.md`. Archived skill sources stay
byte-for-byte intact; all platform translation and rejection reasoning lives here.

## 1. License & attribution ledger (byte-for-byte proof)

### Attached skills (user-provided, re-verified this stage)

| Source file | Archive path | Lines | Bytes | SHA-256 |
|---|---|---|---|---|
| Apple Design SKILL.md | `.agents/skills/apple-fluid-design/sources/apple-design-SKILL.md` | 297 | 23453 | `1e24c9e028398f5c387f677482b90e876cc8e3e667482e5ea97b48f5bbd90de5` |
| Gesture SKILL.md | `.agents/skills/apple-fluid-design/sources/gestures-SKILL.md` | 135 | 11933 | `d665df23f1b3e3d3452e3ac3fc87054b867b3872cc78c6bc66da58124feef7bb` |
| Koreografi SKILL.md | `.agents/skills/apple-fluid-design/sources/choreograph-SKILL.md` | 174 | 15743 | `a6aa24d7cfa40a08582fc4cbb8273754175c5a7ac6e36b2e4ccac80c4574369b` |
| Layout SKILL.md | `.agents/skills/apple-fluid-design/sources/fix-layout-shift-SKILL.md` | 202 | 16275 | `a158b4a10ef721f646b755c0e6255d278751c87b706a8c988e273898a21aa635` |
| Layout Skil CATALOG.md | `.agents/skills/apple-fluid-design/sources/fix-layout-shift-CATALOG.md` | 191 | 14942 | `7e676942d22d80ad57035b56b9c243e553d577497a9b5a2960f44b8055180075` |
| Ui Research SKILL.md | `.agents/skills/apple-fluid-design/sources/ui-research-SKILL.md` | 127 | 9034 | `1b1694284005af7a90751904d1e2710964b83d8694d67c64b89e5eb13499bb89` |

### Cloned this stage (selective, verbatim `cp`, hash source↔archive equal)

| Repo | License | Kept (verbatim) | Lines/Bytes | SHA-256 |
|---|---|---|---|---|
| `hamen/compose_skill` | MIT (CWTI Ltd) | `.agents/skills/apple-fluid-design/sources/external/hamen-jetpack-compose-audit-SKILL.md` + `hamen-LICENSE` | 370 / 24072 (+21/1065) | `2074d6337cba89ec978201e6551c74303de6a031f587b7b660e76c9de51f1051` (LICENSE `032688e9…`) |

### Skipped, with reasons (honest ledger)

- `sankalpaacharya/apple-human-interface-skills` — cloned & inspected; **skipped
  archival: no LICENSE/NOTICE file found in repo**, redistribution into an
  Apache-2.0 tree cannot be verified. Not cited as evidence.
- `orbitextechlab/mobile-app-studio`, `AjnasNB/mobile-app-ux-auditor-skill`,
  `android/skills`, `almasumdev/awesome-kotlin-android-agent-skills` — **not cloned
  this stage** (budget); high-value overlapping material already archived in Stage 0.
- `dickwu/apple-design-skill`, `AgentsORG/design-engineering`, `LottieFiles/motion-design-skill`
  — already archived byte-for-byte in `sources/external/` (Stage 0, hashes guarded by
  `AppleFluidSurfaceCoverageTest`); not re-cloned.
- Remaining `hamen/compose_skill` files (compose-agent skill, references, evals, scripts)
  — skipped: audit-diagnostics SKILL.md was the single Stage-1-relevant file; the rest
  duplicates vaultline-ui/compose-* skills already in repo.
- All Liquid Glass repos named in R01 — **never cloned** (see §3).

## 2. External research consulted (epistemic labels)

1. **Apple HIG — Layout** [2](https://developers.apple.com/design/human-interface-guidelines/foundations/layout/):
   safe areas must account for text-size changes; "minimum tappable area of 44x44 pt".
   *Decision settled:* Android translation = 48.dp minimum targets (F1–F5), fluid-gated
   so M3E visuals stay untouched. (*documented externally*)
2. **Android edge-to-edge migration guidance** [1](https://developer.android.com/agents/skills/system/edge-to-edge/skill):
   `contentWindowInsets = WindowInsets.safeDrawing` **contains IME insets** (passed via
   `innerPadding`); adding `imePadding()` on top double-pads. *Decision settled:*
   chat composer needs no local `imePadding` — shell already handles it (§3 of audit).
   (*documented externally*)
3. **Compose `SemanticsNode` API** (Stage 0): `boundsInRoot`/`size` are the real rendered
   bounds used by the layout-bounds tests. (*documented externally*, tests *verified by CI* Stage 0)
4. **hamen jetpack-compose-audit skill** (archived above): diagnostics/report discipline
   informed the scorecard format; no code copied. (*read in skill*)

## 3. Liquid Glass rejection ledger (R01)

Rejected outright: `xenitV1/liquid-glass-skill`, `KMPLiquidGlass`,
`kmp-glassmorphism-skill`, `vitro`, `NadeemIqbal/liquid-glass`, `PrismalAGSL`,
`Cloudy`, `chrisbanes/haze`; edge refraction, chromatic aberration, wet-glass specular
capsules, gooey merge blobs, stacked backdrop blur. Where archived Apple-design skill
text discusses glass materials, those concepts are **REJECTED** for Vaultline; the
transferred ideas are only: classic depth by tonal layering, scroll-edge clarity without
blur, optical typography, wayfinding, and interruptible motion (Stage 3). One
pre-existing conditional artwork blur in `MusicPlayerPanels.kt` (M3E treatment,
predates this work) is retained unchanged and logged to Stage 2 — no new blur added.

## 4. Web/iOS → Android Compose translation notes (Stage 1)

- `44×44pt` HIG target → **48.dp** Android target (platform guideline), applied
  fluid-gated in F1–F5; M3E keeps its sizes (R03 wins over cross-style uniformity).
- iOS safe area → `WindowInsets.safeDrawing` at the shell Scaffold; IME via
  `innerPadding`, never double-applied (§2.2).
- HIG "adjust layout for text-size changes" → loose-slot height caps (F6) sized for
  ~2.0× font scale instead of fixed heights that clip at large Dynamic Type.
- Inset-grouped list discipline → hairline separators + scheme-remapped container
  roles (Stage 0), unchanged this stage.
- Web layout-shift catalog → Compose equivalents already in place: caller-sized
  artwork placeholders, keyed lazy lists, reserved badge/row heights (audit §3).
