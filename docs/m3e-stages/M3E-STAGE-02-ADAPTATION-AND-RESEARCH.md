# Vaultline M3E Stage 2 — Adaptation, Research & Skill Preservation

## 1. Integritas 10 Skill Arsip (SHA-256 Diverifikasi Langsung)

| Skill File | SHA-256 | Status |
| --- | --- | --- |
| `.agents/skills/choreograph/SKILL.md` | `a6aa24d7cfa40a08582fc4cbb8273754175c5a7ac6e36b2e4ccac80c4574369b` | Utuh (match Stage 1) |
| `.agents/skills/gestures/SKILL.md` | `d665df23f1b3e3d3452e3ac3fc87054b867b3872cc78c6bc66da58124feef7bb` | Utuh (match Stage 1) |
| `.agents/skills/fix-layout-shift/SKILL.md` | `a158b4a10ef721f646b755c0e6255d278751c87b706a8c988e273898a21aa635` | Utuh (match Stage 1) |
| `.agents/skills/fix-layout-shift/CATALOG.md` | `7e676942d22d80ad57035b56b9c243e553d577497a9b5a2960f44b8055180075` | Utuh (match Stage 1) |
| `.agents/skills/ui-research/SKILL.md` | `1b1694284005af7a90751904d1e2710964b83d8694d67c64b89e5eb13499bb89` | Utuh (match Stage 1) |
| `.agents/skills/m3e-skills-ref/expressive-design-tactics.md` | `776c4b393cfa0e66d0e358c4828ff5e213d69d8240663001aac67a7c1568d1eb` | Utuh (match Stage 1) |
| `.agents/skills/m3e-skills-ref/m3-vs-m3e-diff.md` | `e3c30fd2830e8a2980403acd111aec1b99199666bb0e1b9e9b035fa7d988448b` | Utuh (match Stage 1) |
| `.agents/skills/compose-performance-ref/optimizing-lazy-layouts.md` | `b905f03a2961c4b6129c624312ad1682848c4e95873d45249ca00060fa7c57a9` | Utuh (match Stage 1) |
| `.agents/skills/compose-performance-ref/ordering-modifier-chains.md` | `57b72424fb4f25e33b8a4144e9eaaae01b11fff2d375514e00b56e5fa0934c8a` | Utuh (match Stage 1) |
| `.agents/skills/android-testing-ref/asserting-bounds-and-dimensions.md` | `795430d3327fea42020b727a992227197e8c68fb5064f8f0bcfdae9766ae75fc` | Utuh (match Stage 1) |

## 2. Adaptasi Riset Web & Pola Resmi Android Compose
1. **Material 3 `MotionScheme.expressive()`:**
   - Transisi spatial (posisi/skala) memakai spring sedikit membal (`dampingRatio 0.68f..0.82f`, `stiffness 220f..800f`).
   - Transisi effects (alpha/warna) memakai `DampingRatioNoBouncy` (`effectsSpring()` / `fastEffectsSpring()`), menghindari overshoot visual pada opacity.
   - Under `ANIMATOR_DURATION_SCALE == 0f` (`rememberReducedMotion()`), semua transisi menyusut ke cross-fade singkat `90..110ms` tanpa pergeseran/skala.
2. **Predictive Back (`PredictiveBackHandler` + API 37):**
   - `AndroidManifest.xml:38` sudah memiliki `android:enableOnBackInvokedCallback="true"`.
   - Pola resmi Compose: kumpulkan `Flow<BackEventCompat>` di dalam `try { ... } catch (e: CancellationException) { scope.launch { anim.animateTo(0f, spring) }; throw e }` sehingga pembatalan swipe-back tidak meninggalkan overlay membeku pada `scale < 1f` / `alpha < 1f`.
3. **1:1 Direct Manipulation (`Animatable` + `VelocityTracker`):**
   - Saat drag berlangsung (`TRACK`), posisi diperbarui melalui `Animatable.snapTo()` dan dibaca di fase `graphicsLayer { ... }` (nol recomposition per move event).
   - Saat jari dilepas (`RELEASE`), `VelocityTracker` + cutoff diam `50ms` + aturan prioritas `flickBack` menentukan commit vs cancel.
   - Overscroll/overdrag memakai `GestureMath.rubberBand` (hiperbolik simetris sublinear).
   - Area `24.dp` kiri/kanan layar dilindungi `GestureMath.isInSystemEdgeZone` pada `DockedMusicMiniPlayer` dan `InAppMediaPlayer`.

## 3. Batasan Lingkungan Sandbox (Jujur)
- Tidak ada `.git` (`fatal: not a git repository`), sehingga tidak ada SHA commit maupun branch push otomatis.
- Tidak ada ADB/emulator screenshot renderer di container; verifikasi akhir menggunakan unit test JVM deterministik, `:app:lintDebug`, `:app:assembleDebug`, dan `compile_applet` (yang me-refresh Streaming Emulator).
