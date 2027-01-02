# Apple Fluid Design — Vaultline (`DesignStyle.APPLE_FLUID`)

> Classic WWDC physics di Jetpack Compose. Bukan Liquid Glass. Bukan web.
> Skill ini hanya berlaku saat `LocalDesignStyle.current == DesignStyle.APPLE_FLUID`;
> `DesignStyle.MATERIAL_EXPRESSIVE` tidak pernah berubah oleh aturan di sini.

## Isolasi ganda (wajib)

1. Semua perilaku fluid digerbang oleh `LocalDesignStyle` / `isAppleFluid()`.
   Di `MATERIAL_EXPRESSIVE`, modifier & komponen fluid adalah no-op total.
2. Token M3E (`ExpressiveRadii` 24/4/2, `VaultlineExpressiveShapes`,
   `MotionScheme.expressive()`, `VaultlineTypography`, audit skills M3E)
   tidak disentuh. Jalur lama `VaultlineTheme` dipertahankan persis.
3. Persistensi gaya ada di layer app (`DesignStyleStore`, SharedPreferences
   `vaultline_design_style`) — nol perubahan `core/*`.
4. **HARD BAN Liquid Glass:** tidak ada backdrop blur chains, tidak ada
   `RenderEffect` kaca, tidak ada specular rim / chromatic refraction /
   floating glass capsules / gooey merge. Penggantinya: permukaan solid/satin
   + hairline inset + fade tepi scroll + push-back modal 0.96.

## Fisika inti (`ui/motion/FluidMotion.kt`)

```kotlin
fun responseToStiffness(responseSeconds: Float): Float {
    val safe = responseSeconds.coerceAtLeast(0.05f) // NaN/inf -> 0.05
    val omega = 2.0 * PI / safe
    return (omega * omega).toFloat() // massa = 1
}
```

| Spring | dampingRatio | response | stiffness |
| --- | --- | --- | --- |
| `fluidMoveSpring()` (umum) | 1.0 (`DampingRatioNoBouncy`) | 0.40s | ≈246.74 |
| `fluidSnapSpring()` (thumb/detent) | 1.0 | 0.30s | ≈438.65 |
| `fluidMomentumSpring()` (flick saja) | 0.80 | 0.35s | ≈322.27 |

- `FluidSheetCurve = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)` — sheet tepi
  500ms, mengambang/dialog 200ms, 0ms selama TRACK dragging.
- Momentum: `projectMomentum(v, d = 0.998f) = (v/1000) * d/(1-d)`; varian
  snappier `d = 0.99f`. Rate di luar (0,1) → fallback 0.998.
- Rubber-band: `(overshoot * dim * c) / (dim + c*|overshoot|)`, c = 0.55.
  Ganjil, sublinear, asimtot di `dim`.
- Press: `0.97` saat pointer-down (~snap spring), batal bila jari bergeser
  > ~10.dp; diamati di `PointerEventPass.Initial` tanpa konsumsi event.
- Push-back: satu `progress` → scrim alpha + parent
  `scale = lerp(1, 0.96, p)`, radius `lerp(0, 16.dp, p)`, clip aktif.

## TRACK vs RELEASE (`decideFluidRelease`, murni & teruji)

```
pointer down ──► TRACK: Animatable.snapTo 1:1 (nol state Compose per move),
                 grabOffset dari awaitFirstDown, histeresis ~10.dp sebelum
                 sumbu drag diklaim, X/Y Animatable terpisah untuk 2D.
pointer up ────► RELEASE, urutan keputusan:
  1. pointercancel          -> SNAP_HOME (cancel TIDAK PERNAH commit)
  2. diam > 50ms            -> effectiveVelocity = 0
  3. flickBack              -> CANCEL menang walau jarak lewat ambang
     (sign(v) != sign(offset) && |offset| > cancelThreshold)
  4. |offset + project(v)| > commitThreshold -> COMMIT
  5. selain itu             -> SNAP_HOME
```

Re-grab pertengahan animasi: `stop()` animasi berjalan lalu lanjut dari
presentation value live (`Animatable.value`) — tidak ada lompatan.
`predictive back` & zona tepi sistem 24.dp selalu dihormati (Android).

## Hold asimetris & haptik se-frame

- Hold-to-confirm/record: isi `LinearEasing` selama tahan di bounds;
  keluar bounds / cancel → turun cepat (`EaseOut` ~120ms). Versi murni:
  `holdProgress(elapsed, duration, inBounds)`.
- Haptic ditembakkan pada frame kausal yang sama (`TextHandleMove` untuk
  detent snap, konfirmasi, dan commit) — bukan setelah delay animasi.

## Choreography & reduced motion

- Frekuensi tinggi (list/tab/chat/refresh): stagger **0ms**
  (`fluidStaggerDelayMs(..., isHighFrequencySurface = true)`).
- Durasi diskala delta: `clamp(150ms, |Δh|/500*1000, 270ms)`.
- `ANIMATOR_DURATION_SCALE == 0` → slides/springs runtuh ke crossfade
  opacity 180ms (`rememberFluidReducedMotion()`).
- Satu container = satu entrance; pop-layout: gap ditutup instan.

## Permukaan klasik (`ui/theme/AppleFluidTokens.kt`)

| Mode | canvas | groupedCard | secondaryWell | hairline | width |
| --- | --- | --- | --- | --- | --- |
| Light | `#F2F2F7` | `#FFFFFF` | `#E5E5EA` | `#C8C8CC` | 0.5.dp |
| Dark | `#0A0A0C` | `#1C1C1E` | `#2C2C2E` | `#38383A` | 0.5.dp |
| AMOLED | `#000000` | `#121214` | `#1D1D20` | `#2C2C32` | 1.dp |

- Inset-grouped: radius luar 14.dp, gap baris internal **0.dp**, hairline
  0.5.dp mulai setelah leading container (~56.dp) — `FluidInsetGroup` +
  `FluidInsetHairline`.
- Fade tepi scroll: gradien vertikal solid→transparan di Box yang sama,
  **tanpa blur** — `BoxScope.FluidScrollEdgeFades(color)`.
- Accent user/dynamic tetap menjadi seed `primary`; permukaan netral tenang.
- High-contrast (`HIGH_TEXT_CONTRAST_ENABLED`): hairline 1.dp lebih tegas.

## Tipografi optik (`AppleFluidTypography`, font Vaultline existing)

| Slot | tracking | leading | weight |
| --- | --- | --- | --- |
| displayLarge | -0.02em | ~1.14x | Bold |
| headline/titleLarge | -0.015em | ~1.18x | SemiBold |
| titleMedium | -0.005em | ~1.33x | Medium/SemiBold |
| body | 0 | ~1.42–1.50x | Regular |
| labelSmall/caption | +0.01em | ~1.27x | Medium |

`tnum` wajib di semua readout angka; `MonoCodeStyle` untuk hash/ID/codec.
Nol font SF Pro / SF Symbols; ikon tetap Material Symbols rounded existing.
Dynamic Type tetap `sp` + `heightIn(min=…)` sampai 2.0x; target ≥48.dp.

## Checklist implementasi

- [ ] Gerbang `isAppleFluid()` di titik pakai; M3E path tidak diubah
- [ ] TRACK 1:1 ke Animatable/graphicsLayer; nol state per move
- [ ] Release lewat `decideFluidRelease` (cancel/rest/flickBack teruji)
- [ ] Nol stagger di permukaan frekuensi tinggi
- [ ] String baru EN+ID; kontras teks utama ≥4.5:1 semua mode
- [ ] Test: `FluidMotionMathTest`, `AppleFluidIsolationTest`,
      `DesignStyleStoreTest` hijau
