# UI Audit Matrix — Material 3 Expressive

Peta layar overhaul total M3 Expressive (2027-01-01). "Kontrak" =
ViewModel/callback/route/launcher/testTag/string yang tidak boleh berubah
makna. Audit pra-overhaul lengkap ada di `docs/M3E-TOTAL-AUDIT.md`.

## Matriks layar

| Layar (file) | Kontrak yang dijaga | Perlakuan M3 Expressive |
| --- | --- | --- |
| `MainActivity.kt` (shell) | Intent, BackHandler, biometric gate, testTag rail | `VaultlineTheme` expressive + dynamic ON; nav docked pill / rail kapsul; insets & predictive back utuh |
| `HomeScreen.kt` | refresh, open file, navigasi, semua callback | Hero metrik display `tnum` (Tomato), `ExpressiveSegmentedBar` untuk perjenis berkas, grouped tonal rows, CTA pill |
| `TransfersScreen.kt` | pause/resume/cancel/retry per lane, tab & tombol testTag, sheet torrent | Live speed bars membulat (draw-phase), progress tebal `() -> Float`, protocol pill tonal, filter pill |
| `FilesScreen.kt` | selectedIds, sortSpec, quick mode, state per folder | Search bar pill, filter pills, grouped tonal rows, A–Z rail bila alfabet, multi-select toolbar tonal |
| `GalleryScreen.kt` | Paging VM, filter, grid/list | Grid membulat content-first, kontrol tonal melayang |
| Viewers (media/image/PDF/text/archive) | Seek, zoom, paging, save, guard discard | Chrome melayang tonal, radius artwork konsisten, `codeMono` untuk teks teknis |
| `AuthScreen.kt` | Alur OTP/QR/2FA, password non-saveable | Form expressive tonal; alur tidak disentuh |
| `BotsAndChannelsScreens.kt` | Health bot, scan callbacks | Grouped cards energetik; status semantik hanya state nyata + label |
| `SyncBackupTrashScreens.kt` | Merger/tombstone core, restore/purge | Sampah memakai danger zone errorContainer yang tenang |
| `ImporterScreen.kt` | Parser core, redaksi, read-only PG | Langkah impor dengan grouped cards; cue read-only eksplisit |
| `CleanerSettingsDiagnosticsScreens.kt` | Biometric gate, note dirty guard, semua toggle | Settings grouped konsentris; Theme Studio (mode, dynamic ON, seed palettes) |
| `ExtensionsScreens.kt` | Callback proxy/HTTP/BT | Grouped tonal cards |
| `MusicToolsScreen.kt`, `ToolsHubScreen.kt` | Tool callbacks, navigasi | Grouped tonal konsisten |
| `music/MusicScreen.kt` | Library, search, queue callbacks | Hero artwork, pill filter, grouped rows, artwork-tinted headers |
| `music/MusicPlayerSheet.kt` + Panels | Playback, seek, queue, lirik, EQ, sleep, stats | Deck artwork 24.dp, transport pill morphing, seekbar wavy defer, dock aksi tonal |
| `music/MusicSheets.kt` (queue/lirik/EQ) | Drag reorder, offset, tap-to-seek | Sheet 28.dp, baris aktif tonal menonjol, stepper lirik pill |
| Mini-player (di shell) | Swipe, play/next/expand, progress | Floating dock membulat di atas nav, tonal artwork, progress defer |

## Komponen bersama

| File | Peran pasca-overhaul |
| --- | --- |
| `ui/theme/Theme.kt` | `MaterialExpressiveTheme` + `MotionScheme.expressive()`, dynamic default ON, shapes expressive |
| `ui/theme/VaultTokens.kt` | Token spacing/radius/nada semantik skala expressive |
| `ui/theme/Type.kt` | Tipografi emphasized; `tnum` angka hidup, `codeMono` teknis |
| `ui/theme/Color.kt` | Seed palettes, Light/Dark/AMOLED containers |
| `ui/components/ExpressivePanels.kt` | Panel tonal, metrik, progress, chip, banner gerbang, tombol, dialog |
| `ui/components/ExpressiveFoundation.kt` | Hero card, grouped list, segmented bar, chart Canvas |
| `ui/components/ExpressiveComponents.kt` | Segmented column, connected groups, filter rows, toolbar, wavy progress, loading |
| `ui/components/Components.kt` | Group card, docked nav, breakdown, QR, pull-to-refresh |

## Verifikasi tiap gelombang

1. Grep: tidak ada `BorderStroke` baru di layar; radius dari token.
2. Paritas: himpunan testTag dan string key identik dengan baseline M3E.
3. CI: unit test + lint + assembleDebug hijau sebelum lanjut.
