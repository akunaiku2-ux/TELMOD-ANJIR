# Layout Shift Catalog — versi Compose/Vaultline

Penyebab diurutkan dari yang paling sering menggigit di Android Compose.
Prinsip fix selalu sama: buat ukuran akhir diketahui sebelum konten datang.

## Font & teks

| Gejala | Penyebab | Fix |
| --- | --- | --- |
| Seluruh halaman bergeser beberapa px di awal | Font swap (download/font-display) | Font bundled lokal Vaultline; font baru wajib fallback metric-matched |
| Teks muncul terlambat lalu mendorong konten | Render ditunda sampai font/gambar siap | Placeholder seukuran final; jangan tunda layout |
| Angka berganti → label tetangga ikut geser | Digit proporsional berubah lebar | `tnum` + `minWidth`/`widthIn(min)` pada readout |
| Label EN/ID panjang memotong/clip di tab | Segmented terlalu sempit di 360.dp | Ellipsis terkontrol atau tinggi minimum; test kedua locale |

## Gambar & media

| Gejala | Penyebab | Fix |
| --- | --- | --- |
| Grid galeri melompat saat thumbnail datang | Tinggi tile mengikuti bitmap | `aspectRatio(1f)` + box tetap sebelum load |
| Artwork Now Playing mendorong kontrol | Ukuran sampul berubah saat loaded | Box sampul berukuran tetap + placeholder |
| Avatar chat pop-in mengubah tinggi baris | Avatar tanpa ukuran awal | `Modifier.size(44.dp)` selalu |

## Data & daftar

| Gejala | Penyebab | Fix |
| --- | --- | --- |
| Refresh menampilkan layar kosong sesaat | State di-reset ke emptyList saat reload | Pertahankan data lama sampai data baru siap |
| Scroll loncat ke atas setelah refresh | LazyListState dibuat ulang | `rememberSaveable(LazyListState.Saver)` + SaveableStateHolder per tab |
| Chat loncat saat pesan lama dimuat | Prepend tanpa anchor | Pertahankan first visible index/offset via key stabil |
| Baris transfer berubah tinggi saat status berubah | Konten status lebih panjang | Baris angka `tnum`; reservasi tinggi minimum baris |

## Form & error

| Gejala | Penyebab | Fix |
| --- | --- | --- |
| Tombol submit terdorong saat error muncul | Baris error dirender on-demand | Reservasi tinggi baris error dari awal |
| Composer chat melompat saat format bar muncul | Bar opsional menambah tinggi | Animasi tinggi terjadwal / reservasi slot |

## Animasi (sumber shift baru)

| Gejala | Penyebab | Fix |
| --- | --- | --- |
| Konten bergeser setelah animasi selesai | Animasi layout (bukan graphicsLayer) | Gerakkan via `graphicsLayer` (translation/scale), bukan ukuran |
| Mini-player menimpa nav saat expand | Offset layout kumulatif | Transform visual saja; hitung hit-test dari layout asli |
