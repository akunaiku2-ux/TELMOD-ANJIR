# Apple Fluid — Adaptation Guide (Compose translation, bukan salinan skill)

> Dokumen pendamping yang ditulis Vaultline. File sumber di `.agents/skills/apple-fluid-design/sources/` disimpan **byte-for-byte verbatim** dan tidak diubah. Dokumen ini menjelaskan cara prinsip web/CSS di sumber diterjemahkan ke Jetpack Compose Vaultline. Bukan ringkasan skill — skill asli tetap utuh di folder sources.

## 1. Batas keras (pemilik repo)

- **Zero Liquid Glass**: tidak ada `RenderEffect`, `Modifier.blur`, backdrop-filter, refraction, chromatic fringing, gooey merge, kapsul kaca. Pengganti: permukaan solid/satin + hairline inset + fade tepi scroll (gradien, tanpa blur) + push-back modal 0.96. Dijaga `AppleFluidIsolationTest.noLiquidGlassAnywhereInFluidSources`.
- **Zero proprietary Apple assets**: nol SF Pro, nol SF Symbols, nol logo. Font = Plus Jakarta Sans + JetBrains Mono bundled; ikon = Material Symbols existing.
- **M3E utuh**: `MATERIAL_EXPRESSIVE` tidak pernah berubah. Semua fluid digerbang `isAppleFluid()` / `LocalDesignStyle`.

## 2. Fisika (dari `apple-design` + `gestures` sources → `FluidMotion.kt`)

| Sumber (verbatim) | Terjemahan Compose |
|-------------------|-------------------|
| `responseToStiffness` `(2π/r)²`, damping kritis 1.0 | `responseToStiffness()` + `fluidMoveSpring()` (1.0/0.40s ≈246.74), `fluidSnapSpring()` (1.0/0.30s ≈438.65), `fluidMomentumSpring()` (0.8/0.35s ≈322.27, flick saja) |
| TRACK 1:1, `grabOffset`, X/Y terpisah, re-grab dari live value | Satu sumber nilai `thumbPx` (mutable state) untuk TRACK + `animate()` per frame untuk RELEASE, re-grab selalu dari nilai live |
| `project(v, 0.998)`, rubber-band 0.55, disambiguasi ~10px | `projectMomentum()` (0.998), `rubberbandOffset()` c=0.55, histeresis 10.dp |
| pointercancel tidak pernah commit, rest 50ms, flickBack menang | `decideFluidRelease()` (murni, teruji): cancel→SNAP_HOME, diam>50ms→v=0, flickBack→CANCEL, proyeksi→COMMIT |
| Press 0.97 (observe-only, tanpa menelan pointer), haptic se-frame | `FLUID_PRESS_SCALE` + `Modifier.fluidPressFeedback()` (audit 2027-01-02: `change.consume()` dihapus karena membatalkan scroll; push-back/hold dihapus karena tak pernah dipakai) |
| Reduced motion → crossfade 180ms | `rememberFluidReducedMotion()` (`ANIMATOR_DURATION_SCALE==0`) |
| Predictive back & zona tepi 24.dp dihormati | Drag horizontal di tepi tidak mencuri `PredictiveBackHandler` |

## 3. Koreografi (dari `choreograph` + Lottie `choreography.md` → `compose-choreography`)

- Satu entrance per container; zero stagger di high-frequency (list/tab/chat/refresh) → `fluidStaggerDelayMs(..., isHighFrequencySurface=true)` = 0ms.
- Lead/Support/Decoration/Static; Together/Overlap/Sequence/Carry; pop-layout instant; delta-scaled `clamp(150ms, |Δh|/500, 270ms)`; directional entry/exit searah navigasi; interruption via retarget Animatable.

## 4. Layout stability (dari `fix-layout-shift` + CATALOG → `compose-layout-stability`)

- `keepPreviousData` (jangan `emptyList()` saat refresh), `aspectRatio` terkunci + placeholder seukuran, `tnum` + `minWidth` untuk angka, reservasi baris error, anchor prepend chat (key stabil, jangan reset scroll), font bundled (nol swap), progress di draw phase (`() -> Float`), ikon inline berukuran eksplisit.

## 5. Permukaan klasik (dari HIG factual values + `tokens.md` → `AppleFluidTokens.kt`)

| Mode | canvas | groupedCard | secondaryWell | hairline | width |
|------|--------|-------------|---------------|----------|-------|
| Light | `#F2F2F7` | `#FFFFFF` | `#E5E5EA` | `#C8C8CC` | 0.5.dp |
| Dark | `#0A0A0C` | `#1C1C1E` | `#2C2C2E` | `#38383A` | 0.5.dp |
| AMOLED | `#000000` | `#121214` | `#1D1D20` | `#2C2C32` | 1.dp |

Inset-grouped: radius luar 14.dp, gap baris 0.dp, hairline 0.5.dp mulai setelah leading (~56.dp). Fade tepi scroll: gradien solid→transparan, tanpa blur. Accent user/dynamic tetap seed `primary`.

## 6. Tipografi optik (dari `apple-design` §typography → `AppleFluidTypography`)

displayLarge -0.02em/1.14x Bold; headline/titleLarge -0.015em/1.18x SemiBold; titleMedium -0.005em/1.33x Medium/SemiBold; body 0/1.42–1.50x Regular; labelSmall/caption +0.01em/1.27x Medium. `tnum` wajib; `MonoCodeStyle` untuk hash/ID. Dynamic Type `sp` + `heightIn(min=…)` sampai 2.0x; target ≥48.dp.

## 7. Cross-platform (dari `dickwu-cross-platform.md`, MIT)

Vocabulary Apple → Compose: tab bar → `DockedBottomNavBar`/`FluidDockedBottomNavBar`; sheet → `ModalBottomSheet` + `FluidSheetCurve`; Dynamic Type → `sp` scaling; SF Symbols → Material Symbols; VoiceOver → TalkBack semantics; safe area → `safeDrawing` insets; size classes → `BoxWithConstraints` compact/expanded. Mobile: bottom tab, 48.dp target (Material), safe areas, swipe di mana platform mengharapkannya.

## 8. Riset web (2027-01-02)

- Compose spring: `dampingRatio=1.0` = critically damped (tanpa overshoot), stiffness = kecepatan; `snapTo` untuk TRACK 1:1, `animateTo(spring, initialVelocity)` untuk RELEASE; `PredictiveBackHandler` + `BackEventCompat.progress` untuk custom back. Sumber: developer.android.com, doveletter.dev.
- HIG inset-grouped: `systemBackground` / `secondarySystemBackground` / `tertiarySystemBackground`, `.insetGrouped` default, row min 44pt (→48.dp Android), tab bar 3–5 section, large title collapse, segmented untuk subview terkait. Sumber: floow.design, learnui.design (Liquid Glass sengaja **dilewati**).

## 9. Yang sengaja dilewati (tanpa menghapus dari sumber verbatim)

- Semua passage Liquid Glass & `backdrop-filter` blur di `apple-design-SKILL.md` (§12 material kaca) — diganti solid/satin + hairline.
- `references/hig/liquid-glass.md`, `assets/apple-style.css`, evals/scripts web di repo dickwu — tidak diarsipkan (web tooling, bukan Compose).
- Seluruh teks `sankalpaacharya` (tanpa LICENSE) — hanya nilai faktual gray publik yang dipakai, teks tidak disalin.
- Export/render Lottie, bench/web tooling AgentsORG — tidak diarsipkan.

## 10. Ledger arsip (SHA-256, byte-for-byte)

Lihat `docs/design-refs/APPLE-FLUID-REFERENCES.md` untuk tabel lengkap + `sources/` untuk file verbatim.
