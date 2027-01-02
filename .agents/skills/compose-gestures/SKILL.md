# Compose Gestures — TRACK vs RELEASE (Vaultline)

Terjemahan Compose dari prinsip gesture attachment (`gestures` skill):
pisahkan fase saat jari masih menekan dari fase setelah lepas. Mencampur
keduanya adalah penyebab #1 gesture terasa salah.

## Dua fase

```
pointer down
├─ TRACK: posisi = jari (1:1). Tanpa easing/durasi/spring.
│         Tulis langsung ke Animatable.snapTo() / graphicsLayer.
│         NOL state Compose per move (tidak ada mutableState per-event).
└─ RELEASE: physics mengambil alih — proyeksi momentum, snap spring,
            atau cancel. Mulai dari presentation value live.
```

## Aturan wajib

1. **grabOffset** dicatat di `awaitFirstDown`; posisi elemen adalah offset
   jari relatif titik tangkap, bukan lompat ke tengah elemen.
2. **Disambiguasi ~10.dp**: jangan klaim sumbu drag sebelum jari bergerak
   melewati histeresis; sumbu X dan Y memakai `Animatable` terpisah bila 2D.
3. **Interruptibility**: re-grab saat animasi berjalan = `stop()` lalu
   lanjut dari `Animatable.value` saat itu juga. Tidak ada restart dari 0.
4. **Rest rule 50ms**: bila gerak non-nol terakhir > 50ms sebelum angkat,
   kecepatan efektif = 0. Jari yang berhenti tidak boleh melempar sheet.
5. **flickBack menang**: kecepatan berlawanan arah offset (dan offset sudah
   melewati ambang cancel) selalu membatalkan, walau jarak terlewati.
6. **pointercancel aman**: cancel dari sistem selalu SNAP_HOME — tidak
   pernah commit dismiss/expand/close. `onDragCancel` wajib reset offset.
7. **Momentum commit**: target dipilih dari
   `offset + projectMomentum(velocity, 0.998)` lalu
   `animateTo(target, spring, initialVelocity = velocity)`.
8. **Asymmetric hold**: progress naik linear (`LinearEasing`) selama hold
   di dalam bounds; keluar bounds → turun cepat (`EaseOut`); check bounds
   pointer tiap event.
9. **Rubber-band di batas**: overshoot diperas
   `(x*dim*c)/(dim + c|x|)`, c=0.55, di dalam `graphicsLayer`/`snapTo`.
10. **Zona tepi sistem**: drag horizontal yang mulai di 24.dp tepi layar
    tidak mencuri edge swipe-back Android / `PredictiveBackHandler`.
11. **Haptic se-frame**: `HapticFeedback` pada frame kausal (detent,
    commit, cancel), bukan timer terpisah.

## Implementasi referensi Vaultline

- Otak keputusan murni: `decideFluidRelease()` di `ui/motion/FluidMotion.kt`
  (teruji di `FluidMotionMathTest`).
- Contoh TRACK 1:1: `FluidSegmentedControl` (thumb + rubber-band kedua ujung),
  mini-player YTM (drag vertikal; cancel selalu pulang 0).
- Untuk sheet/drawer kompleks, utamakan komponen Material yang ada
  (`ModalBottomSheet` + state bawaan) dan selaraskan kurva/spring-nya —
  jangan tulis ulang detektor dari nol bila tidak perlu.

## Anti-pattern

- `mutableStateOf` ditulis setiap `onDrag` → recomposition per frame → jank.
- Menghitung ulang target dari nilai awal animasi, bukan nilai live.
- Memakai `tween` durasi tetap untuk snap momentum (kecepatan hilang).
- Mengabaikan `onDragCancel` (sheet nyangkut setengah jalan).
