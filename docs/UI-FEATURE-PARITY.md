# UI Feature Parity — Kontrak 1-ke-1 Vaultline

Tanggal: 2026-12-31 · Baseline pembanding: `c8ee7b6` (pra-overhaul sistem desain lama)
dan `46a5c3e` (`main`, merge PR #3) · Keadaan ini: HEAD branch overhaul.
Dokumen ini adalah kontrak anti-regresi: nol baris boleh berstatus DROPPED/MISSING.
Setiap elemen yang dipindah harus RELOCATED dengan jalur baru yang eksplisit.

## Bukti terprogram (dihitung dari kode, bukan klaim)

| Baseline | Ukuran | Baseline | HEAD | Hilang di HEAD | Baru di HEAD |
|---|---|---|---|---|---|
| c8ee7b6 | testTag | 250 | 250 | 0 | 0 |
| c8ee7b6 | VM methods | 142 | 142 | 0 | 0 |
| c8ee7b6/values | string keys | 1207 | 1221 | 0 | 14 |
| c8ee7b6/values-in | string keys | 1207 | 1221 | 0 | 14 |
| 46a5c3e | testTag | 250 | 250 | 0 | 0 |
| 46a5c3e | VM methods | 140 | 142 | 0 | 2 |
| 46a5c3e/values | string keys | 1201 | 1221 | 0 | 20 |
| 46a5c3e/values-in | string keys | 1201 | 1221 | 0 | 20 |
| hooks | rememberLauncherForActivityResult | 26 | 26 | 0 | 0 |
| hooks | BackHandler | 19 | 19 | 0 | 0 |

VM methods baru vs `main`: `confirmDiscardNoteAndBack`, `dismissNoteDiscardConfirm`
(guard buang-perubahan Note Editor, murni tambahan). Terhadap `c8ee7b6` himpunan identik.

## Inventaris testTag per file (HEAD) — semua PRESERVED

| File | # testTag literal | Daftar (ringkas) | Status |
|---|---|---|---|
| `MainActivity.kt` | 6 | biometric_unlock_button, chooser_open_external_button, chooser_open_in_app_button, rail_${spec.dest.name.lowercase()}, startup_retry_button, … | PRESERVED |
| `music/MusicAuthSheet.kt` | 11 | music_add_account_button, music_login_cancel_button, music_login_close_button, music_login_done_manual_button, music_login_refresh_button, … | PRESERVED |
| `music/MusicPlayerPanels.kt` | 11 | music_balance_reset_btn, music_lyric_line_$index, music_lyrics_pane, music_lyrics_romanize_toggle, music_lyrics_sync_toggle, … | PRESERVED |
| `music/MusicPlayerSheet.kt` | 25 | music_add_account_playlist_row_${pl.id}, music_add_playlist_create_btn, music_add_playlist_name_input, music_add_playlist_row_${pl.id}, music_audio_spec_line, … | PRESERVED |
| `music/MusicScreen.kt` | 10 | music_account_button, music_import_playlist_button, music_load_more_button, music_new_playlist_button, music_scan_local_audio_button, … | PRESERVED |
| `music/MusicSettingsSheet.kt` | 4 | music_settings_back_button, music_settings_clear_search_button, music_settings_close_button, music_settings_search_input | PRESERVED |
| `music/MusicSheets.kt` | 7 | music_detail_add_all_playlist, music_detail_delete_account_playlist, music_detail_play_all, music_detail_play_all_next, music_detail_rename_account_playlist, … | PRESERVED |
| `ui/components/Components.kt` | 1 | pull_refresh_indicator | PRESERVED |
| `ui/components/FilePropertiesSheet.kt` | 4 | in_place_properties_sheet, props_bookmark_button, props_close_button, props_pin_button | PRESERVED |
| `ui/screens/AuthScreen.kt` | 21 | auth_2fa_input, auth_api_hash_input, auth_api_id_input, auth_busy_banner, auth_cancel_qr_button, … | PRESERVED |
| `ui/screens/BotsAndChannelsScreens.kt` | 9 | bot_add_button, bot_token_input, channels_open_create_sheet, channels_search_input, scan_all_channels_button, … | PRESERVED |
| `ui/screens/CleanerSettingsDiagnosticsScreens.kt` | 14 | accent_${palette.name.lowercase()}, cache_clear_all_confirm, cache_unlimited_chip, cleaner_clear_button, diag_clear_logs_button, … | PRESERVED |
| `ui/screens/ExtensionsScreens.kt` | 19 | add_account_button, config_passphrase_input, confirm_add_account_button, confirm_remove_account_button, confirm_start_download_button, … | PRESERVED |
| `ui/screens/FilesScreen.kt` | 9 | detail_load_preview_button, detail_open_in_app_button, files_search_input, files_sort_button, files_toggle_view_button, … | PRESERVED |
| `ui/screens/GalleryScreen.kt` | 2 | gallery_grid_size_button, gallery_view_mode_button | PRESERVED |
| `ui/screens/HomeScreen.kt` | 9 | continue_watching_card, home_account_switcher_button, home_auth_button, home_cat_${stat.category.name.lowercase(Locale.ROOT)}, home_channel_pill, … | PRESERVED |
| `ui/screens/ImporterScreen.kt` | 9 | importer_backfill_button, importer_copy_report_button, importer_inline_backfill_button, importer_open_channels_button, importer_pg_connect_button, … | PRESERVED |
| `ui/screens/MusicToolsScreen.kt` | 11 | music_tools_account_action_btn, music_tools_account_card, music_tools_clear_all_cache_btn, music_tools_delete_all_offline_btn, music_tools_list, … | PRESERVED |
| `ui/screens/SyncBackupTrashScreens.kt` | 11 | backup_add_rule_button, backup_exclusions_input, backup_glob_preview, backup_open_sheet_button, backup_pick_folder_button, … | PRESERVED |
| `ui/screens/ToolsHubScreen.kt` | 1 | tools_active_account_card | PRESERVED |
| `ui/screens/TransfersScreen.kt` | 9 | add_download_button, home_transfers_hub, torrent_cancel_${torrent.id}, torrent_files_${torrent.id}, torrent_pause_${torrent.id}, … | PRESERVED |
| `ui/viewers/InAppArchiveAndDocPreview.kt` | 2 | archive_preview_back, in_app_archive_preview | PRESERVED |
| `ui/viewers/InAppImageViewer.kt` | 12 | image_bookmark_button, image_error_external_button, image_info_button, image_pin_button, image_retry_button, … | PRESERVED |
| `ui/viewers/InAppMediaPlayer.kt` | 19 | in_app_media_player, native_video_surface, player_aspect_button, player_audio_track_button, player_back_button, … | PRESERVED |
| `ui/viewers/InAppMediaPlayerDialogs.kt` | 1 | player_toggle_sw_decoder | PRESERVED |
| `ui/viewers/InAppPdfViewer.kt` | 8 | in_app_pdf_viewer, pdf_back_button, pdf_fullscreen_toggle, pdf_layout_toggle, pdf_more_menu, … | PRESERVED |
| `ui/viewers/InAppTextViewer.kt` | 5 | in_app_text_viewer, text_load_more_chunk, text_viewer_back, text_viewer_edit_toggle, text_viewer_search | PRESERVED |

Total literal: 250 (himpunan unik 250; sisanya varian interpolasi pada file yang sama).

## Baris aksi kunci per layar (sampel terverifikasi, callback tidak berubah)

| Screen/Component | Element/Action/Hook | Type | Bound Callback / Key | Status | Notes |
|---|---|---|---|---|---|
| MainActivity (shell) | topbar_back_button, rail_*, biometric_unlock_button, chooser_* | Click/Back | `vm.navigateBack()`, `vm.navigateTo(dest, rootTab=true)` | PRESERVED | Rail adaptif existing; BackHandler → `navigateBack()` satu titik |
| HomeScreen | continue_watching_card, home_cat_*, home_account_switcher_button | Click | `onOpenFile`, `onNavigate` | PRESERVED | Loading awal via `homeInitialLoading` |
| FilesScreen | files_search_input, files_sort_button, files_toggle_view_button, detail_* | Input/Menu/Click | `onSearchQueryChanged`, `onSortChanged`, `onToggleSelect`, `onOpenFolder`, `onOpenInApp` | PRESERVED | Grid kini `contentType="file"` (Fase 8) |
| GalleryScreen | gallery_grid_size_button, gallery_view_mode_button, load-more sentinel | Click/Scroll | `loadMoreGallery`, `setGalleryFilter` | PRESERVED | Paging fetched-count (U-01); item `contentType="media"` |
| TransfersScreen | transfers_tab_$idx, add_download_button, torrent_*_${id}, home_transfers_hub | Tab/Click | `onPause/onResume/onCancel/onRetry` (+download/torrent lanes) | PRESERVED + ADDED | Sesi ini: hitungan pada label tab + tab Active/Queued/Errors (filter murni-UI atas state existing); kartu memakai `VaultProgressBar`, chip protokol |
| AuthScreen | auth_api_id_input, auth_api_hash_input, auth_2fa_input, auth_*_button | Input/Click | alur auth existing | PRESERVED | Password tetap non-saveable |
| BotsAndChannelsScreens | bot_token_input, bot_add_button, scan_* | Input/Click | save bot & scan channel (VM) | PRESERVED | — |
| SyncBackupTrashScreens | backup_*_button, purge/restore/cancel | Click/Dialog | `onRestore`, `onPurge`, `onCancelPurge`, `onUnpin` | PRESERVED | Dialog purge bermigrasi ke `VaultConfirmDialog` sesi ini (copy sama); baris trash +badge zonasi & tanggal |
| ImporterScreen | importer_pg_uri_input, importer_pg_connect_button, *_backfill_* | Input/Click | importer VM existing | PRESERVED | Masking secret tidak disentuh |
| CleanerSettingsDiagnosticsScreens | accent_*, cache_*, diag_*, note_*_input, note_save_button | Input/Switch/Click | settings VM; note `saveActiveNote` | PRESERVED + ADDED | Sesi ini: baris `VaultWriteGateBanner` kontekstual di zona bahaya Settings |
| ExtensionsScreens | add_account_button, confirm_*_button, config_passphrase_input | Click/Input | download/proxy VM | PRESERVED | — |
| Music* (music/) | music_* (74 tag di file musik) | Click/Input | `MusicViewModel` | PRESERVED | Permukaan media tidak dirombak sesi ini |
| Viewers (Image/PDF/Text/Archive/Media) | image_*, pdf_*, text_*, player_* | Click/Gesture | viewer callbacks existing | PRESERVED | Scrub guard (U-04) & discard guard teks (U-06) dari sesi audit UI |
| FilePropertiesSheet | props_*_button, in_place_properties_sheet | Click/Sheet | bookmark/pin callbacks | PRESERVED | — |

## Register RELOCATED / ADDED

| Item | Jenis | Dari → Ke | Status |
|---|---|---|---|
| Tile metrik Transfers | Internal refactor | `TransferMetricTile` (privat) → `VaultMetricTile` (komponen bersama) | RELOCATED (internal; elemen & callback identik) |
| Indikator progres kartu transfer | Visual | `VaultlineWavyLinearProgressIndicator` → `VaultProgressBar` (hanya di Transfers; komponen wavy tetap dipakai layar lain) | RELOCATED (visual; kontrol identik) |
| Sparkline kecepatan | Visual | (baru) → `VaultSpeedSparkline` batang di strip Transfers | ADDED |
| Tab Active/Queued/Errors | Filter | (baru) → tab indeks 5–7, filter murni atas state existing | ADDED |
| Banner gerbang tulis | Informasi | (baru) → baris kontekstual Settings via `VaultWriteGateBanner` | ADDED |

**DROPPED: 0 · MISSING: 0.** Seluruh testTag, callback VM, route (AppDestination),
launcher SAF, BackHandler, dan kunci string baseline terverifikasi hadir di HEAD.

## Verifikasi akhir sesi 2 (2026-12-31)

- String EN/ID: 1221 = 1221, himpunan kunci identik (missing=[] dua arah).
- testTag literal: 250 di HEAD, identik dengan baseline `c8ee7b6` dan `main` (`46a5c3e`).
- Register RELOCATED/ADDED di atas kini terimplementasi persis seperti tertulis
  (tab hitungan + filter Active/Queued/Errors, sparkline batang, banner kontekstual
  Settings, dialog purge `VaultConfirmDialog`, `contentType` Files/Gallery).
- `git diff c8ee7b6..HEAD -- core/` kosong.

## Misi 4 — Dual Audit (2026-12-31): entri baru

| Item | Jenis | Dari → Ke | Status |
|---|---|---|---|
| Beranda header/status/katalog/CTA/chip | Presentasi | `Surface(CircleShape)` + `VaultlineExpressiveShapes.cardHero` + tile 16.dp → `VaultPanel` `VaultRadii.card`, tag akun `control` berborder, refresh kotak `control`, strip statistik hairline, baris Perjenis hairline monokrom, `VaultPrimary/SecondaryButton`, tile status `control` | FIXED (visual; semua testTag & callback identik) |
| Indikator nav bawah | Presentasi | Pil `CircleShape` `primaryContainer` 52.dp → hairline atas 24×2.dp `primary` + garis atas 1.dp `outlineVariant` | FIXED (visual) |
| `MaterialTheme.shapes` | Tema | 6/12/16/22/28.dp → jembatan `VaultRadii` 4/6/10/14/14.dp | FIXED (tema) |
| Bentuk kartu/sheet/dialog expressive | Tema | 22–28.dp → maks 14.dp (`VaultlineExpressiveShapes` dirapatkan, nama dipertahankan) | FIXED (tema) |
| Tombol/chip/kartu utilitas layar sekunder | Presentasi | `shape = CircleShape` (~67 titik) → `VaultRadii.control`/`tag`; dot/avatar/swatch/penanda tarik tetap sebagai pengecualian terdokumentasi | FIXED (visual) |
| Komponen `Vault*` mati | Dead code | `VaultListRow/VaultGhostButton/VaultErrorState/VaultClickablePanel/VaultElevation/VaultTypography/VaultMotion/VaultMetricLarge` → dihapus; yang hidup di-wire (`VaultSearchBar` Kanal, `VaultDangerButton` hapus bot, `VaultSecondaryButton` bersihkan cache, `VaultStatusBadge` ringkasan tema, `VaultTextField` folder baru, `VaultIconButton` sort Berkas, `VaultLoadingState` Beranda) | REMOVED_STUB/WIRED |
| Warna kategori pelangi | Presentasi | `Category*Color` (5 nilai) → dihapus; ikon berkas satu aksen + `onSurfaceVariant`, batang komposisi tangga monokrom | FIXED (visual) |

**DROPPED: 0 · MISSING: 0 (misi 4).** testTag literal 250 = 250 vs baseline `1fa6f04`
(himputan identik, terverifikasi terprogram); string EN/ID 1221 = 1221, `music_*` 465 = 465;
`git diff 1fa6f04..HEAD -- core/` kosong; tidak ada file host non-UI yang tersentuh.

## Baseline overhaul Material 3 Expressive (2027-01-01, pra-edit UI)

Dihitung ulang dari kode hidup sebelum rebuild. Fase 6 wajib membuktikan
angka yang sama (atau superset yang tercatat) dengan nol DROPPED/MISSING.

| Ukuran | Baseline M3E |
| --- | --- |
| testTag literal unik (`app/`) | 250 |
| string EN (`values`) | 1222 |
| string ID (`values-in`) | 1222 |
| `rememberLauncherForActivityResult` | 26 |
| `BackHandler` | 19 |

Catatan overhaul: perubahan visual yang disengaja hanya pada tema, token,
komponen permukaan, dan chrome navigasi di lapisan `app/`. Callback,
route, argumen, launcher, kolektor Snackbar, dan `testTag` tidak boleh
berubah makna; elemen yang berpindah tempat dicatat RELOCATED di sini.

## Hasil overhaul Material 3 Expressive (2027-01-01, terprogram)

| Ukuran | Baseline M3E | HEAD overhaul | Hilang | Baru |
| --- | --- | --- | --- | --- |
| testTag literal unik | 250 | 250 (himpunan identik) | 0 | 0 |
| string EN/ID | 1222 = 1222 | 1222 = 1222 | 0 | 0 |
| `rememberLauncherForActivityResult` | 26 | 26 | 0 | 0 |
| `BackHandler` | 19 | 19 | 0 | 0 |

RELOCATED (visual saja, kontrak identik): breakdown Beranda kini
`ExpressiveSegmentedBar` + `ExpressiveGroupedList` konsentris; ringkasan
Transfers kini `ExpressiveHeroCard` + `ExpressiveLiveSpeedChart`; daftar
Berkas memakai `ExpressiveAZRail` overlay saat nama terurut naik.
Diff `core/` terhadap basis overhaul hanya satu baris default preferensi
`dynamicColor` di `AppSettingsSnapshot` (false → true); nol perubahan
engine, skema, crypto, importer, atau write gate.

## Bukti paritas perbaikan back/scroll/motion (2027-01-01, v1.0.16)

- testTag literals tetap 250 unik (tidak ada yang dibuang/diubah).
- Strings EN=ID 1223=1223 (satu kunci baru `music_output_phone_speaker`
  di kedua locale); `music_*` 466=466.
- Auth: predikat tunggal `AuthState.isSignedIn` dipakai Beranda dan
  Pusat Kontrol, dikunci `AuthStateSingleSourceTest` di core model.
- Formatter ukuran dikunci `FormattersTest` ("0 B" dengan spasi).
- Diff `core/*` hanya properti computed aditif `AuthState.isSignedIn`;
  nol perubahan skema SQLite, MTProto, Tink/Keystore, write gate,
  importer, transfer, dan engine.

## Bukti paritas total repair (2027-01-01, v1.0.17) — lihat docs/TOTAL-REPAIR-AUDIT.md

- testTag literal: 250 → 254 unik (baru: `files_search_toggle_button`,
  `files_new_folder_button`, `music_mini_close`, `music_lyrics_follow_btn`;
  nol dibuang/diubah — `files_search_input`/`files_sort_button`/
  `files_toggle_view_button` dipertahankan pada top bar Berkas baru).
- Strings EN=ID 1223 → 1224 (baru: `music_lyrics_resume_follow` di kedua
  locale); `music_*` 466 → 467. Tiga kunci format angka galeri/beranda
  kini memakai penanda grouping locale (`%1$,d`).
- Diff `core/*` hanya `TelegramOperations.fetchDocumentThumbnail`:
  satu retry terikat setelah refresh metadata bila crisp gagal
  (file_reference berputar). Nol perubahan MTProto, skema SQLite,
  Tink/Keystore, write gate, importer, transfer, botpool, sync, stream.
- Proporsi TeleDrive diadopsi sebagai token Vaultline (tipografi judul
  24/22sp, top bar Berkas ramping + search inline, baris Berkas ~62dp,
  kapsul segmented `VaultlineConnectedButtonGroup`, galeri default 4 kolom rapat
  4dp, dock 60dp); nol peniruan branding/ikon TeleDrive.
- Test baru: `LyricsClockTotalRepairTest`, `FormattersLocaleTest`,
  `TotalRepairLyricsPlayerTest`.

## Snapshot baseline pra-Stage-1 (2027-01-01, main@1246839, v1.0.17)

Diambil sebelum restrukturisasi tab Stage 1 apa pun (detail:
`docs/chat-stages/STAGE-01-AUDIT.md`).

- testTag literal unik: 254. Strings EN=ID 1224=1224; `music_*` 467.
- Tab root hidup: `Beranda · Berkas · Galeri · Musik · Alat`
  (`topLevelTabs` MainActivity:750).
- Inventaris interaktif Berkas yang wajib utuh: search toggle + input
  (`files_search_toggle_button`, `files_search_input`), folder baru
  (`files_new_folder_button`, `new_folder_input`), sort
  (`files_sort_button`), ganti view (`files_toggle_view_button`), filter
  chips kategori + quick mode, breadcrumbs, multi-select +
  `files_trash_selected_button`, FAB menu (Upload/New Folder/New Note),
  dialog rename (`rename_input`, `rename_confirm_button`), dialog trash,
  detail (`detail_load_preview_button`, `detail_open_in_app_button`),
  pull-refresh, grid/list, A–Z rail.
- Inventaris interaktif Galeri yang wajib utuh: ukuran grid
  (`gallery_grid_size_button`), mode list (`gallery_view_mode_button`),
  filter `gallery_filter_all/image/video`, header tanggal berkelompok,
  load-more otomatis, pull-refresh, buka viewer, empty-state CTA backup.
- Satu-satunya rute ke Galeri standalone: tab dock/rail itu sendiri.
  Tile kategori Beranda (Gambar/Video) menuju Berkas terfilter kategori —
  bukan Galeri (terverifikasi grep; lihat audit Stage 1 §4).

## Stage 1 — relokasi navigasi (tab Chat + Berkas terpadu)

- Urutan tab root berubah menjadi `Beranda · Chat · Berkas · Musik · Alat`
  (sumber tunggal `ROOT_TAB_DESTINATIONS` + `TopTabSpec` MainActivity).
  Tab `Galeri` standalone **RELOCATED** menjadi pane `GALERI` di dalam tab
  Berkas; `AppDestination.GALLERY` tetap ada sebagai alias rute lama yang
  selalu dialihkan ViewModel (`navigateTo` → Berkas mode GALERI), termasuk
  deep-link dan saved state. Nol rute lama yang mati.
- `FilesScreen` dan `GalleryScreen` sendiri **PRESERVED penuh** (semua
  callback, testTag, filter, sort, grid/list, load-more, viewer); keduanya
  kini dipanggil oleh `BerkasScreen` dengan `showHeaderTitle = false`
  karena segmented `[ Folder | Galeri ]` adalah konteks header tunggal
  (nol double top-bar). Keduanya dibungkus `SaveableStateProvider` per mode
  di dalam `rememberSaveableStateHolder` — scroll/filter/posisi pane
  bertahan melewati pergantian mode dan tab root.
- testTag literal unik (metode sama dengan baseline): 137 → 145, nol
  DROPPED (diverifikasi `comm` in-base vs now). Penambahan:
  `berkas_mode_folder`, `berkas_mode_gallery`, `chat_action_accounts`,
  `chat_action_berkas`, `chat_action_channels`, `chat_action_drive_gate`,
  `settings_chat_gate_row`, `settings_drive_gate_row`, plus testTag dinamis
  `chat_filter_<mode>`, `chat_filter_strip`, `chat_account_chip`,
  `chat_security_shortcut`, `chat_gate_card` di shell Chat.
- Strings EN=ID 1268=1268 (44 key Stage 1 baru di kedua locale, nol duplikat,
  `music_*` tetap 467). Nol string hardcode baru di Kotlin.
- Baris toggle read-only tunggal di Keamanan **RELOCATED** menjadi dua baris
  gerbang (`Izin Tulis Drive` + `Izin Tulis Chat`, `WriteGateScopeRow`)
  dengan dialog konfirmasi yang sama di Keamanan dan tab Chat. Banner
  `ExpressiveWriteGateCard` di Keamanan tetap mencerminkan DriveWriteGate
  saja, konsisten dengan badge Beranda/Berkas/Transfers.
- Tile kategori Beranda (Gambar/Video) tidak berubah sama sekali: tetap
  menuju Berkas terfilter kategori (audit Stage 1 §4 membuktikan tile itu
  tidak pernah menjadi rute Galeri).

## Stage 2 — Chat hidup offline-first (core/chat)

- Tab Chat beralih dari shell faktual Stage 1 menjadi daftar dialog nyata
  dari `core/chat`: 8 filter (`Semua·DM·Grup·Supergrup·Channel·Bot·Belum
  dibaca·Favorit`), pencarian global lokal/online, chip status sinkron
  dan sisa cooldown, kartu gerbang yang sama persis dengan Stage 1
  (testTag `chat_gate_card`, `chat_action_*`, `chat_filter_*`,
  `chat_account_chip` dipertahankan), menu dialog favorit/pin/mute lokal,
  dan viewer baca-saja (album, entity UTF-16 aman, kutipan balasan,
  banner pinned, pencarian dalam percakapan, topik forum, dialog
  Auto-Save). Nol composer kirim, nol reaksi kirim, nol callback tombol
  palsu — semua itu memang wilayah Stage 3.
- TestTag baru: `chat_global_search`, `chat_sync_chip`,
  `chat_drive_gate_chip`, `chat_dialog_<peerKey>`,
  `chat_dialog_menu_<peerKey>`, `chat_message_<id>`,
  `chat_album_<id>`, `chat_pinned_banner`, `chat_viewer_list:<peerKey>`.
- Strings EN=ID 1344=1344. Nol string hardcode baru di Kotlin, nol
  Firebase/analytics, nol font remote.
