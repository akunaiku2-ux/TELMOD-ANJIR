# Compose Layout Stability — Anti Layout Shift (Vaultline)

Terjemahan Compose dari `fix-layout-shift` + CATALOG: ukuran akhir diketahui
sebelum konten datang; yang bergerak selalu korbannya, penyebabnya biasanya
elemen di atas/di sisinya yang berubah ukuran. Lihat `CATALOG.md` di folder ini.

## Aturan Compose

1. **Jangan pancarkan list kosong sesaat saat refresh.** Pakai data lama
   sampai data baru siap (`keepPreviousData`-style: jangan set `emptyList()`
   di awal reload). Scroll tidak reset ke 0 (`SaveableStateHolder`).
2. **Kunci rasio sebelum gambar datang:** thumbnail/artwork memakai
   `aspectRatio(1f)`/box berukuran tetap + placeholder seukuran. Coil:
   reservasi ukuran di modifier, bukan mengira dari bitmap.
3. **Angka tabular + lebar minimum:** semua label yang berubah angka
   (kapasitas, kecepatan, ETA, counter, jam) memakai `tnum`
   (`fontFeatureSettings = "tnum"`) dan bila perlu `Box(modifier.widthIn(min=…))`
   / `minWidth` text layout supaya tetangga tidak bergeser.
4. **Reservasi baris error/validasi:** form menyimpan tinggi baris pesan
   sebelum error pertama muncul; jangan render/tidak render yang mengubah
   tinggi total mendadak.
5. **Chat prepend anchor:** memuat pesan lama di atas tidak mengubah posisi
   baca — pertahankan `LazyListState` anchor (key stabil per item,
   `contentType`, dan jangan reset scroll ke index 0).
6. **Font swap:** font bundled lokal (Plus Jakarta Sans/JetBrains Mono)
   tidak men-download — tidak ada reflow swap. Font baru wajib metric-matched.
7. **Lebar teks berubah (label bahasa EN/ID):** pakai `maxLines`+ellipsis
   atau `heightIn(min=…)` di kontrol; Dynamic Type 2.0x tidak boleh clip.
   Segmented/tab wajib muat di 360.dp kedua bahasa.
8. **Progress hidup di draw phase:** nilai progress cepat berubah masuk ke
   lambda `() -> Float` (deferred read), bukan state yang memicu recompose
   seluruh baris.
9. **Ikon inline berukuran:** `Icon` dengan ukuran eksplisit (modifier.size)
   sejak awal, bukan hasil layout akhir.

## QA cepat sebelum serah

- [ ] Refresh tiap tab: tidak ada flash kosong / lompatan scroll.
- [ ] Galeri: grid tidak berubah tinggi saat thumbnail datang satu-satu.
- [ ] Counter Beranda/Transfers: digit berganti tanpa menggeser label.
- [ ] Chat: load pesan lama → posisi baca identik.
- [ ] Form: error pertama tidak mendorong tombol keluar layar.
