# Compose Choreography — Mengatur Gerak Bersama (Vaultline)

Terjemahan Compose dari prinsip koreografi (`choreograph` skill): kurangi
elemen bergerak, jalankan sisanya paralel. Agent cenderung menambah delay
ke semua anak; tugas kita justru memotong.

## Prinsip inti

1. **Satu entrance per container.** Panel masuk sekali; anak-anaknya tidak
   antre masuk satu-satu. Stagger hanya bila urutan membawa makna
   (reading order, sebab-akibat) — dan hanya untuk permukaan frekuensi rendah.
2. **Zero stagger di high-frequency UI:** list, tab switch, chat, refresh,
   Vaultline PullToRefresh — delay 0ms (`fluidStaggerDelayMs`).
3. **Peran:** Lead (bergerak duluan/utama), Support (menyusul tumpang-tindih),
   Decoration (opsional, statis bila ragu), Static (jangan digerakkan).
4. **Pola hubungan:** Together (paralel), Overlap (support mulai sebelum lead
   selesai), Sequence (hanya bila makna), Carry (elemen lama membawa yang baru).
5. **Pop-layout instant:** saat item hilang dan gap harus menutup, collapse
   terjadi segera — jangan tween lambat menyisakan lubang kosong.
6. **Delta-scaled duration:** durasi mengikuti besar perubahan,
   `clamp(150ms, Δh/500, 270ms)` (`fluidDeltaScaledDurationMs`) — perubahan
   kecil tidak terasa seberat perubahan besar.
7. **Size-scaled bounce** hanya untuk elemen kecil & frekuensi rendah;
   spring M3E/fluid untuk sisanya. Tidak ada bounce di sheet/list.
8. **Directional entry/exit:** konten baru masuk searah navigasi
   (push/pop), lama keluar berlawanan — konsisten dengan `tabTransition`.
9. **Interruption**: ganti target di tengah jalan membatalkan job lama
   (`Animatable` stop/retarget), bukan antre animasi baru.
10. **Reduced motion**: `ANIMATOR_DURATION_SCALE == 0` → semua slides/springs
    runtuh ke crossfade opacity cepat (180ms). Tidak ada pengecualian diam-diam.

## Di Vaultline

- Spring dasar M3E tetap milik `VaultlineMotion` untuk MATERIAL_EXPRESSIVE;
  `FluidMoveSpring/SnapSpring` (`ui/motion/FluidMotion.kt`) hanya untuk
  APPLE_FLUID. Keduanya tidak saling menimpa.
- `staggeredEntrance` existing hanya untuk permukaan cold-start frekuensi
  rendah; jangan tempel ke LazyColumn chat/list.
- Transisi tab/detail mengikuti arah indeks tab (existing), bukan fade acak.
