# YTM Feature Parity — Kontrak 1-ke-1 Embedded YouTube Music Client

Tanggal: 2026-12-31 · Pre-overhaul baseline: `c8ee7b6` · HEAD: branch `feat/ytm-client-audit-fix` (Arena: `arena/a6d18972-telmod-anjir`) menargetkan `main`.
Dokumen ini kontrak pra-perubahan misi YTM: nol fitur bekerja boleh DROPPED/MISSING.

## Bukti terprogram (dihitung dari kode)

| Ukuran | Baseline `c8ee7b6` | HEAD | Hilang | Baru |
|---|---|---|---|---|
| testTag literal di `music/` | 68 | 68 | 0 | 0 |
| Method `MusicViewModel` | 189 | 190 | 0 | 1 |
| String `music_*` (values) | 465 | 465 | 0 | 0 |
| String `music_*` (values-in) | 465 | 465 | 0 | 0 |
| `rememberLauncherForActivityResult` di `music/` | 12 | 12 | 0 | 0 |
| `BackHandler` di `music/` | 4 | 4 | 0 | 0 |

Diff paket `music/` terhadap baseline (stat): **kosong — overhaul UI tidak menyentuh satu baris pun kode YTM** (file host bersama `MainActivity.kt`/`AndroidManifest.xml` juga kosong untuk area musik).

Method VM baru sesi ini: startQueuePersistence (murni tambahan untuk persistensi antrean).

## Inventaris testTag per file (HEAD) — semua PRESERVED

| File | # | Daftar (ringkas) | Status |
|---|---|---|---|
| `music/MusicAuthSheet.kt` | 11 | music_add_account_button, music_login_cancel_button, music_login_close_button, music_login_done_manual_button, … | PRESERVED |
| `music/MusicPlayerPanels.kt` | 11 | music_balance_reset_btn, music_lyric_line_$index, music_lyrics_pane, music_lyrics_romanize_toggle, … | PRESERVED |
| `music/MusicPlayerSheet.kt` | 25 | music_add_account_playlist_row_${pl.id}, music_add_playlist_create_btn, music_add_playlist_name_input, music_add_playlist_row_${pl.id}, … | PRESERVED |
| `music/MusicScreen.kt` | 10 | music_account_button, music_import_playlist_button, music_load_more_button, music_new_playlist_button, … | PRESERVED |
| `music/MusicSettingsSheet.kt` | 4 | music_settings_back_button, music_settings_clear_search_button, music_settings_close_button, music_settings_search_input | PRESERVED |
| `music/MusicSheets.kt` | 7 | music_detail_add_all_playlist, music_detail_delete_account_playlist, music_detail_play_all, music_detail_play_all_next, … | PRESERVED |

Total literal unik: 68.

## Baris fitur per subsistem (sampel terverifikasi dari kode)

| Area/Screen | Element/Action/Hook | Type | Bound Callback / Route / Key | Pre-Overhaul Check | Status | Notes |
|---|---|---|---|---|---|---|
| InnerTube browse/search/detail | loadHome, submitSearch, openBrowseItem, radio | VM call | `MusicViewModel` ↔ `InnerTubeClient` | identik (diff kosong) | PRESERVED | `music_search_input`, filter chips, load-more |
| Stream resolver | fallback client chain + diagnostics | VM/engine | `InnerTubeClient` attempt chain, WEBVIEW_POT harvest | identik | PRESERVED | attemptLog tanpa URL tanda tangan |
| Playback engine | play/pause/seek, crossfade, preload, skip silence, loudness | Engine | `MusicPlaybackEngine` (ExoPlayer) | identik | PRESERVED | `maybePreloadAndCrossfade`, `promotePreloadedIfMatches` |
| MediaSession service | notifikasi, lock-screen, BT/headset, becoming-noisy | Service | `MusicPlaybackService` (manifest `mediaPlayback`, izin FGS) | identik | PRESERVED | snapshot didorong dari VM |
| Queue | shuffle order berjangkar, repeat OFF/ALL/ONE, drag reorder, radio | VM/UI | `MusicQueueMath`, queue pane | identik | PRESERVED | `music_queue_row_$index` |
| Queue persistence | restore lintas process-death | Store+VM | `music_queue.json` via `MusicLibraryStore` | **tidak ada di baseline** | FIXED (sesi ini) | Satu-satunya gap fungsional yang diperbaiki sesi ini; lihat blueprint P2-1 |
| Lyrics | multi-provider, LRC/TTML/KRC, word-level, offset, romanize | Engine/UI | `LyricsClient`, `activeLyricIndex` (binary search) | identik | PRESERVED | `music_lyrics_pane`, toggle sync/romanize |
| Offline downloads | .part → rename atomik, chunked, saved flags | Engine/store | `downloadToFile`, `MusicLibraryStore` | identik | PRESERVED | eviction current |
| Auth | multi-akun tersegel Keystore | Store | `MusicAuthManager` (`AndroidKeystoreSealer`) | identik | PRESERVED | cookie anti-bocor accounts.google.com |
| SponsorBlock | skip segmen otomatis | VM | `maybeSkipSponsorSegment`, `SponsorBlockClient` | identik | PRESERVED | segmen dimuat ulang per lagu (termasuk jalur crossfade) |
| Stats for Nerds | codec/bitrate/sample rate/sumber stream | UI | `StreamStats` (MusicModels) | identik | PRESERVED | `music_stats_card`, tanpa URL |
| EQ/speed/sleep | preset EQ + custom band, speed/pitch, sleep timer + end-of-track | Engine/VM | `applyEqualizer`, `setSleepTimerMinutes` | identik | PRESERVED | `music_volume_slider`, slider balance |
| Proxy YTM | HTTP/HTTPS/SOCKS5 | — | — | tidak ada di baseline | MISSING (blueprint) | Gap terdokumentasi; bukan stub — lihat blueprint P2-2 |
| Songs/Video toggle | pilih format video vs audio | — | — | tidak ada di baseline | MISSING (blueprint) | Gap terdokumentasi; lihat P2-3 |

**DROPPED: 0 · MISSING (regresi): 0.** Dua baris MISSING di atas adalah fitur yang *tidak pernah ada* di Vaultline (bukan regresi overhaul) dan hanya didokumentasikan sebagai blueprint — tidak ada toggle palsu yang ditambahkan.

## Misi 4 — Dual Audit (2026-12-31): entri baru

| Area | Perubahan | Status |
|---|---|---|
| Mini-Player | wadah tanpa border radius 14 → `VaultRadii.card` + border 1.dp; artwork 9 → `control`; progress komposisi per-tick → `VaultProgressBar {}` draw-phase | FIXED (visual/perf; `music_mini_player`, `music_mini_play_pause`, `music_mini_next` identik) |
| Scrim Now Playing | lerp DEFAULT 0.36/0.44/0.66 → 0.55/0.58/0.70 (teks putih kontras di atas art terang) | FIXED (visual) |
| Badge sumber & cover | pil `CircleShape` → `VaultRadii.control`; cover 18.dp → `VaultRadii.sheet` | FIXED (visual; `music_source_badge` identik) |
| Zone A (Home/Cari/Pustaka/Settings/Auth) | radius utilitas 16/18/22/24.dp (41 titik) → `VaultRadii.card/sheet/control`; tombol playlist baru pil → `control`; tab lirik pil → `control`; kartu Stats `tnum` | FIXED (visual; seluruh tag `music_*` identik) |
| Proxy / Songs-Video / Smart Shuffle | tetap tidak ada | MISSING (blueprint, tidak berubah; tidak ada toggle palsu ditambahkan) |

**DROPPED: 0 · MISSING (regresi): 0 (misi 4).** Backend YTM tidak disentuh sesi ini di luar
presentasi + satu konstanta scrim; string `music_*` 465 = 465.

## Baseline overhaul Material 3 Expressive (2027-01-01, pra-edit UI)

| Ukuran | Baseline M3E |
| --- | --- |
| string `music_*` EN/ID | 465 = 465 |
| `rememberLauncherForActivityResult` di `music/` | 12 |
| `BackHandler` di `music/` | 4 |

Overhaul hanya boleh menyentuh lapisan presentasi YTM (tema, bentuk,
tonal container, chrome player). Engine playback, resolver stream,
persistensi antrean, lirik, unduhan offline, redaksi cookie/URL, dan
kontrak `MusicViewModel`/`MediaSession` tidak boleh berubah perilaku.

## Hasil overhaul Material 3 Expressive (2027-01-01, terprogram)

| Ukuran | Baseline M3E | HEAD overhaul | Hilang | Baru |
| --- | --- | --- | --- | --- |
| string `music_*` EN/ID | 465 = 465 | 465 = 465 | 0 | 0 |
| `rememberLauncherForActivityResult` di `music/` | 12 | 12 | 0 | 0 |
| `BackHandler` di `music/` | 4 | 4 | 0 | 0 |

Perubahan YTM hanya pada presentasi: border hairline pada mini-player dan
badge sumber dihapus (tonal artwork tetap menjadi hierarki), radius
mengikuti token konsentris baru. Engine, resolver, antrean, lirik,
unduhan, dan redaksi tidak berubah perilaku.

## Bukti paritas perbaikan back/scroll/motion (2027-01-01, v1.0.16)

- `music_*` EN=ID 466=466 (kunci baru `music_output_phone_speaker`);
  label sub-tab pertama kini "For You"/"Untukmu" pada kunci lama
  `music_tab_home` (tidak ada kunci dibuang).
- Now Playing: `PredictiveBackHandler` progresif menggantikan
  `BackHandler` polos dengan urutan dismissal yang sama persis
  (lirik → tab SONG → tutup); pill sumber tidak lagi menampilkan nama
  client mentah (tetap tersedia di Stats for Nerds); footer perangkat
  memakai label output manusiawi.
- Mini-player: progress inset + clip lingkaran penuh di dalam kartu;
  gesture horizontal menghormati zona tepi sistem 24dp; artwork dicoba
  ulang maks 3x sebelum placeholder permanen.
- Marquee tersisa hanya pada judul mini-player/Now Playing saat teks
  benar-benar overflow, dengan jeda awal + iterasi; feed tetap ellipsis.

## Bukti paritas total repair (2027-01-01, v1.0.17) — lihat docs/TOTAL-REPAIR-AUDIT.md

- `music_*` EN=ID 466 → 467 (baru: `music_lyrics_resume_follow` =
  "Resume follow" / "Lanjut ikuti").
- Mini-player kini punya tombol Close eksplisit 48dp (`music_mini_close`)
  + swipe-down; close memanggil `stopAndClearPlayback()` yang sudah ada
  (cancel job → engine stop → snapshot null → service stopForeground +
  stopSelf). Layanan media tidak diubah perilakunya.
- Guard generasi monotonik `playGeneration` di `MusicViewModel`
  membuang hasil lirik/SponsorBlock basi saat skip cepat A→B→A;
  `stopAndClearPlayback` ikut menaikkan generasi.
- Lirik: `LyricsClock` monotonik (ekuivalen clean-room pola aeri)
  menggantikan re-anchor tiap tick; gerbang durasi kandidat diperketat
  ke ±5dtk dengan helper murni `durationAcceptable`/`candidateScore`;
  parser LRC kini membaca header `[offset:]` (utuh=ms, desimal=detik,
  saturasi ±30dtk), fraksi 4 digit, dan dedup baris; kata TTML di-clamp
  ke jendela barisnya; kunci cache lirik memuat bucket durasi+versi.
- Label jenis di `HeroFeaturedCard` menjadi pill gelap translusen
  (sebelumnya teks aksen merah-di-atas-merah); kartu feed tetap tanpa
  marquee (dikunci test sumber `feedCardsNeverMarquee`).
- Test baru: `LyricsClockTotalRepairTest`,
  `TotalRepairLyricsPlayerTest` (durasi/skor/parser/spec-line).
