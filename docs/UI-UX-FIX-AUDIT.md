# UI/UX Fix Audit — Back, Scroll, Motion, Screenshot Defects

Audit berbasis 6 tangkapan layar perangkat nyata (Beranda, Berkas, Galeri,
Musik, Pusat Kontrol, Now Playing) dan pembacaan kode hidup per 2027-01-01.
Referensi GPL-3.0 (Rhythm, Tomato, Levyra-deepsound) dipelajari di `/tmp`
hanya untuk teknik dan pola, lalu ditulis ulang orisinal; tidak ada kode,
aset, atau tangkapan layar pihak ketiga yang masuk repository.

## 1. Back & predictive-back

| # | Temuan | Bukti file:line | Dampak |
| --- | --- | --- | --- |
| B1 | `enableOnBackInvokedCallback` tidak dinyatakan eksplisit padahal targetSdk 37 | `AndroidManifest.xml` elemen `<application>` | Perilaku predictive-back bergantung default implisit; dispatcher Compose tidak punya kontrak eksplisit |
| B2 | Overlay internal Musik tanpa `BackHandler` | `MusicScreen.kt:127-128` (`localCollectionView`, `openLocalPlaylistId` hanya state lokal) | Back dari koleksi/playlist lokal langsung keluar ke Beranda, bukan kembali ke tab Musik |
| B3 | Langkah "bersihkan pencarian" tidak ada di `navigateBack` | `VaultlineViewModel.kt:339` (urutan viewer → chooser → note → detail → seleksi Berkas → folder → backstack → HOME) | Back saat kueri pencarian aktif di Berkas akar lompat ke HOME |
| B4 | Nol `PredictiveBackHandler` di seluruh app | grep `PredictiveBackHandler` = 0 hasil | Edge-swipe tidak punya pratinjau progres pada Now Playing / overlay |
| B5 | Mini-player memakai `detectHorizontalDragGestures` selebar komponen di tepi bawah layar | `MusicPlayerSheet.kt:174` | Drag yang mulai tepat di zona tepi sistem bersaing dengan gesture edge-back OS |
| B6 | Yang sudah benar dan dipertahankan | `MainActivity.kt:768` (BackHandler root), `MusicPlayerSheet.kt:388` (Lyrics → tab Queue → tutup NP), viewer `BackHandler` di `ui/viewers/*`, `ExpressiveComponents.kt:460` (FAB menu) | Urutan topmost-first pada lapisan ini sudah deterministik |

## 2. Persistensi posisi scroll

| # | Temuan | Bukti file:line | Dampak |
| --- | --- | --- | --- |
| S1 | Sub-tab Musik dirender `when` polos tanpa `SaveableStateHolder` | `MusicScreen.kt:367` | Pindah sub-tab menghancurkan `LazyListState` feed; kembali selalu dari index 0 |
| S2 | Satu `fileListState` bersama untuk semua folder Berkas | `FilesScreen.kt:181` vs provider per-folder di `:371` | State di-hoist di luar provider, jadi urutan folder tidak pernah punya posisi sendiri-sendiri |
| S3 | Grid Berkas tanpa state sama sekali | `FilesScreen.kt:396` | Mode grid selalu mulai dari atas setiap pindah folder/mode |
| S4 | `LazyColumn` Pusat Kontrol tanpa state eksplisit | `ToolsHubScreen.kt:240` | Pemulihan posisi bergantung perilaku implisit semata |
| S5 | Yang sudah benar | `MainActivity.kt:798,969` holder per-destination, `GalleryScreen.kt:109-122` saver eksplisit, `refreshFiles` tidak pernah memancarkan `emptyList` sesaat (`VaultlineViewModel.kt` `refreshFilesSuspend`) | Fondasi ada; celahnya hanya di S1–S4 |

## 3. Motion & gesture

| # | Temuan | Bukti file:line |
| --- | --- | --- |
| M1 | `basicMarquee()` tanpa jeda di judul mini-player, header Now Playing, dan header antrean | `MusicPlayerSheet.kt:217,1121,1275` |
| M2 | Kartu carousel Musik sudah `Ellipsis` (tidak ada marquee di feed), tetapi subtitle tidak dipaksa `fillMaxWidth` | `MusicSheets.kt:298` (`MusicCarouselCard`) |
| M3 | Progress mini-player full-bleed menempel tepi bawah kartu | `MusicPlayerSheet.kt:263` + `ExpressiveProgressBar` (`ExpressivePanels.kt:204`) |
| M4 | Artwork mini-player hanya dimuat sekali; gagal jaringan sekali = placeholder permanen sampai lagu berganti | `MusicArtworkLoader.kt:289` (`MusicArtwork`, `LaunchedEffect(url)` satu kali) |

## 4. Defect tangkapan layar (P0/P1)

| # | Temuan | Bukti file:line |
| --- | --- | --- |
| P0-1 | Bar sub-tab Musik transparan sehingga baris feed tersayat mentah di belakangnya | `MusicScreen.kt:300` (Row tanpa background), divider alpha 0.25 |
| P0-2 | Pill sumber Now Playing menampilkan nama client mentah (`VISIONOS_LEGACY`) | `MusicPlayerSheet.kt:799-801` dari `streamStats.sourceClient` |
| P0-3 | Footer Now Playing menampilkan `Build.MODEL` mentah (`M2101K7AG`) | `MusicPlayerSheet.kt:687`; label perangkat bawaan dari engine `MusicPlaybackEngine.kt:304` |
| P0-4 | Predikat auth diduplikasi di dua layar | `HomeScreen.kt:143` dan `ToolsHubScreen.kt:98`, sama-sama `step == AUTHENTICATED` manual |
| P0-5 | Ikon sort/toggle Berkas tanpa tint eksplisit (default `Unspecified`) | `FilesScreen.kt` (`ExpressiveIconButton` sort, `Icon` toggle view), `ExpressivePanels.kt:504` |
| P0-6 | Tidak ada fade scrim bawah di balik chrome mengambang | `MainActivity.kt:856` (konten Box tanpa overlay gradasi) |
| P1-1 | Label sub-tab Musik pertama berbunyi "Beranda", sama dengan nama tab root | `values/strings.xml` + `values-in/strings.xml` (`music_tab_home`) |
| P1-2 | Emoji dekoratif dari judul shelf server (`Hujan + Perasaan 🌧️🎶`) | `MusicScreen.kt` (`FeedTabContent` judul shelf) |
| P1-3 | Tombol playNow Playing telanjang tanpa wadah | `MusicPlayerSheet.kt:576` (komentar "ZERO circular play button halo") |
| P1-4 | `0 B` hero sebenarnya sudah benar di formatter | `Formatters.kt:21` mengembalikan `"0 B"`; dikunci dengan test regresi |
| P1-5 | Ikon Pusat Kontrol seragam abu datar | `ToolsHubScreen.kt` (badge ikon `surfaceContainerHigh` semua) |

## 5. Rencana perbaikan (diimplementasikan pada gelombang yang sama)

1. Manifest predictive-back eksplisit + `PredictiveBackHandler` progresif di
   Now Playing (scale/alpha mengikuti progres back, commit membatalkan
   dengan animasi keluar yang sudah ada).
2. `BackHandler` untuk overlay internal Musik; langkah clear-pencarian di
   `navigateBack`; zona aman tepi pada gesture mini-player.
3. Holder per sub-tab Musik; `rememberSaveable` ber-key path folder untuk
   list+grid Berkas; state eksplisit Pusat Kontrol.
4. Marquee hanya saat teks benar-benar overflow (mini-player + Now Playing),
   ellipsis di tempat lain; progress mini-player inset + clip; retry artwork.
5. Sembunyikan client mentah dari pill (tetap di Stats for Nerds); footer
   perangkat memakai label speaker/audio-output manusiawi; predikat auth
   tunggal `AuthState.isSignedIn` + test; tint ikon sort/toggle; scrim bawah
   global; bar sub-tab solid; rename label sub-tab; strip emoji judul shelf;
   wadah tombol play; chip ikon tonal beragam di Pusat Kontrol.
