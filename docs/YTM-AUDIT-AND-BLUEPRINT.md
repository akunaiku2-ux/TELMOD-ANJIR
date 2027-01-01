# YTM Audit & Blueprint — Embedded YouTube Music Client Vaultline

Tanggal: 2026-12-31 · Baseline pre-overhaul: `c8ee7b6` · Referensi clean-room: BitChord & aeri (GPL-3.0, konsep saja — nol kode disalin)

## Ringkasan eksekutif

Klien YTM Vaultline (`app/src/main/java/com/example/music/`, 20 file, ±22,4k baris) sudah
kaya fitur dari misi playback sebelumnya (pass 1–7) dan **tidak tersentuh sama sekali**
oleh overhaul UI sistem desain lama: `git diff c8ee7b6..HEAD -- music/` kosong, dan diff
file host bersama (`MainActivity.kt`, `AndroidManifest.xml`) untuk area musik juga kosong.
Tidak ditemukan regresi P0/P1. Gap nyata yang diperbaiki sesi ini hanya satu:
**antrean tidak persisten lintas process-death** (P2-1, FIXED + tests). Sisanya gap
*ketidakhadiran fitur* (proxy, toggle Songs/Video, Smart Shuffle, filter eksplisit,
scrobbling) yang didokumentasikan sebagai blueprint — bukan stub, bukan regresi.

## 1. Scorecard subsistem (Vaultline vs BitChord vs Aeri)

Status: SOLID | PARTIAL | BROKEN | STUB/DEAD | MISSING

| Subsistem | Vaultline | Bukti (file:line) | Pembanding terbaik |
|---|---|---|---|
| Regresi pasca-overhaul | SOLID | diff `c8ee7b6..HEAD` paket `music/` kosong; host area-musik kosong | — |
| InnerTube browse/home/search/detail/radio | SOLID | `MusicViewModel.loadHome/submitSearch/openBrowseItem` (VM:1035/1179/1266), mood params, load-more | Setara Aeri/BitChord |
| Stream resolver + fallback chain | SOLID | `InnerTubeClient` attempt chain `:1358-1549`, WEBVIEW_POT harvest, diagnostics per-attempt | Setara; BitChord menambah addon sources (di luar model Vaultline) |
| Backup stream / retry | SOLID | fallback client chain + `recordSuccess`, URL refresh di resolver | Aeri backup-stream; Vaultline setara untuk jalur InnerTube |
| Proxy HTTP/HTTPS/SOCKS5 | **MISSING** | hanya teks error `InnerTubeClient:2193`; tidak ada setting/DNS/proxy di jalur mana pun | BitChord: satu OkHttp client bersama semua jalur + per-source override (docs/PROXY.md); Aeri: proxy per-source |
| Kualitas per-jaringan (Wi-Fi vs seluler) | SOLID | `effectiveStreamingQuality()` VM:990 + `isOnWifi()` VM:1020 | Setara BitChord |
| Songs vs Music Video | **MISSING** | flag `isVideo` di model ada; tidak ada toggle pengguna | Aeri: switch Songs/Video |
| Playback engine (Media3/ExoPlayer) | SOLID | `MusicPlaybackEngine` 1439 baris; audio attrs `:86-88`, focus `:408/:511` | Setara |
| Prefetch / gapless | SOLID | `maybePreloadAndCrossfade` VM:837 (jendela preload sisa 8–20 dtk), `preloadNextTrack` VM:913, `promotePreloadedIfMatches` | Aeri next-track prefetch — Vaultline setara |
| Crossfade | SOLID | jendela `crossfadeSec`, promosi player ter-preload, loudness lagu berikutnya ikut | BitChord 0–12 dtk — Vaultline sekelas |
| Skip silence / volume normalization | SOLID | `setSkipSilence`, `setNormalizeVolume` diterapkan saat init (VM:300an) | Setara |
| Speed & pitch | SOLID | `playbackParameters`/pitch di 3 file engine/VM | Setara (0.5x–2.0x pola BitChord) |
| EQ (preset + custom band) | SOLID | `applyEqualizer(eqEnabled, eqBandLevels, bassBoost)` saat init; `EqPreset`, memori FX per lagu (`MusicModels:237`) | Aeri 10-band — Vaultline preset+custom, cukup |
| Sleep timer | SOLID | `setSleepTimerMinutes` VM:2431 berbasis elapsedRealtime saat playing saja + fade-out 5 dtk + mode end-of-track (`sleepAtEndOfTrack`) | Setara |
| MediaSessionService/FGS API 37 | SOLID | `MusicPlaybackService` terdaftar manifest:96-98 `mediaPlayback` + izin `:21`; snapshot didorong VM:957 | BitChord PlaybackService — setara |
| Audio focus / becoming-noisy / BT | SOLID | ExoPlayer `setAudioAttributes(..., true)`; handler noisy di engine; callback perangkat audio VM:290an | Setara |
| Queue engine | SOLID | `MusicQueueMath` (order berjangkar lagu aktif), repeat OFF/ALL/ONE, radio dedup, drag reorder (panels:816) | Setara Aeri |
| Smart Shuffle | **MISSING** | hanya shuffle order deterministik berjangkar (`ensureShuffleOrder` VM:884) | Aeri Smart Shuffle |
| Persistensi queue lintas process-death | PARTIAL → **FIXED sesi ini** | sebelumnya tidak ada save/restore antrean (hanya save-as-playlist VM:1459); kini `music_queue.json` atomik + restore tanpa autoplay | BitChord durable queue |
| Lyrics multi-provider | SOLID | BetterLyrics (LyricsClient:352,386), KuGou KRC/LRC (:459-529), LRCLIB (:643,655) + caption YT; timeout per-provider pola existing | Setara BitChord chain (konsep urutan Vitalik — ditulis ulang orisinal) |
| Word/syllable sync + binary cursor | SOLID | `LyricWord` (Models:87), sweep per-kata di pane, `activeLyricIndex` **binary search** (Panels:1938) + `derivedStateOf` (Panels:268) | Setara Aeri colorful-vocals |
| Romanisasi/terjemahan/offset per-lagu | SOLID | toggle romanize (`music_lyrics_romanize_toggle`), `lyricOffsets` persisten di library store, stepper UI | Setara |
| Offline downloads | SOLID | `.part` → rename atomik (Engine:794+), chunked/single GET, metadata offline, proteksi saved saat eviction current | Setara Aeri tagged downloads (metadata embedded LRC: parsial by-design) |
| Auth/cookie sealing | SOLID | `MusicAuthManager:153` AndroidKeystoreSealer + AAD, validasi anti-bocor `accounts.google.com`, migrasi sesi lama | Lebih ketat dari referensi (Tink/Keystore host) |
| SponsorBlock | SOLID | `maybeSkipSponsorSegment` VM:805, `SponsorBlockClient`, segmen dimuat ulang juga di jalur crossfade (VM:876 komentar) | Setara Aeri |
| Stats for Nerds | SOLID | `StreamStats` (Models:222) codec/container/itag/bitrate/sampleRate/channel/loudness/source; sheet `music_stats_card`; grep `googlevideo/streamUrl` di panels = kosong (**nol URL bocor**) | Setara BitChord (angka nyata, bukan placeholder) |
| Explicit filter / Restricted | **MISSING** | tidak ada setting `explicit` di settings sheet/VM | Aeri hide-explicit |
| Scrobbling | **MISSING** | grep `scrobble` = 0 file | BitChord scrobbling opsional |
| Performa tick posisi | PARTIAL | ticker VM:772 memperbarui `_state` utuh tiap 80–350ms; pane lirik aman (extrapolasi frame + derivedStateOf), tetapi sheet/scrubber membaca `state.positionMs` langsung (PlayerSheet:168,563) → recompose sheet per tick | Blueprint P2-4 |
| UI hybrid 2-zone | PARTIAL → ditingkatkan sesi ini | utility screens sudah Precision; permukaan musik masih permukaan `music/*` lama (radius expressive) — Zone B di DESIGN.md kini menormalkan (mini-player hairline+deferred progress, scrim artwork teredam, radius 10–14) tanpa rewrite | BitChord calm player; Aeri lyrics focus |
| EN/ID + testTag | SOLID | `music_*` 465=465 EN/ID identik himpunan; testTag musik 68=68 vs baseline | — |

Tidak ditemukan `STUB/DEAD` maupun toggle no-op: satu-satunya `onClick = {}`
(MusicSettingsSheet:210) adalah permukaan konsumsi-klik anti-dismiss yang sah pada
pola scrim sheet, bukan kontrol mati.

## 2. Ledger bug & akar masalah

### P0 — tidak ada. P1 — tidak ada yang terkonfirmasi.

Rapid-skip race: setiap jalur async punya `Job` sendiri yang di-cancel sebelum request
baru (`playJob`, `lyricsJob`, `preloadJob`, `sponsorJob`, `radioJob`, `suggestionsJob` —
VM:59-68, cancel di :914/:1157/:1475/:1739/:1775/:1818). Respons basi dari job yang sudah
di-cancel tidak menulis state. Tidak ada `Log.*`/println di paket `music/` (hanya
`attemptLog` internal berisi nama client + codec, tanpa URL/token).

### P2-1 — Antrean hilang saat process-death (FIXED sesi ini)

- **Akar:** tidak ada jalur simpan/muat antrean; `MusicLibraryStore` hanya mempersistensikan
  liked/playlist/history/offsets/FX. Process recreation = queue kosong, user kehilangan konteks putar.
- **Fix:** `MusicQueueSnapshot` + `saveQueueSnapshot/loadQueueSnapshot` atomik di
  `MusicLibraryStore` (tmp unik + fsync + rotasi `.bak` + rename, terserialisasi `saveMutex`,
  cap 500 lagu, indeks dijepit valid); VM memulihkan antrean/indeks/mode/posisi di init
  (tanpa autoplay) dan menyimpan pada setiap perubahan antrean/indeks/mode lewat
  `startQueuePersistence()` dengan kunci distinct yang mengecualikan posisi (anti tulis per-tick).
  Saver dimulai **setelah** restore agar emisi awal kosong tidak menimpa file tersimpan.
- **Test:** `MusicQueuePersistenceTest` (round-trip, file hilang → null, korup → fallback .bak, indeks liar dijepit).

### P2-2 — Tidak ada proxy pengguna untuk YTM (MISSING, blueprint)

- **Blueprint (clean-room dari konsep BitChord docs/PROXY.md, ditulis orisinal):**
  satu `ProxySelector`/`OkHttpClient` bersama yang dikonsumsi *semua* jalur YTM —
  `InnerTubeClient`, `LyricsClient`, `MusicPlaybackEngine` (download chunked), artwork loader —
  dengan mode NoProxy/HTTP/SOCKS5 + kredensial tersegel Keystore/Tink seperti auth Vaultline.
  UI: grup segmented di Settings YTM (Zone A) + status proxy di Stats for Nerds (redacted).
  Alasan belum dieksekusi sesi ini: menyentuh empat subsistem jaringan sekaligus tanpa
  perangkat/proksi nyata untuk verifikasi berisiko regresi diam-diam; tidak dibuat toggle palsu.

### P2-3 — Tidak ada toggle Songs/Music-Video (MISSING, blueprint)

- **Blueprint:** setting `preferVideo` persisten di library snapshot; resolver memilih
  format video-audio bila aktif (respect kualitas per-jaringan); toggle terlihat hanya
  bila stream terpilih mendukung. Flag `isVideo` pada `MusicTrack` sudah ada sebagai fondasi.

### P2-4 — Posisi tick memperbarui state global (PARTIAL, blueprint)

- **Bukti:** ticker VM:772 ` _state.update { positionMs = pos }` tiap 80ms (lirik) / 350ms;
  scrubber & mini-player membaca `state.positionMs` (PlayerSheet:168,563). Pane lirik sudah aman
  (ekstrapolasi frame lokal + binary search + derivedStateOf).
- **Blueprint:** pisahkan `StateFlow<MusicPosition>` dari VM; komponen progress/mini/scrubber
  mengoleksi hanya flow itu (atau membaca `progress: () -> Float` di draw phase seperti
  `VaultProgressBar`). Ditunda sebagai refactor terukur tersendiri dengan baseline profil sebelum/sesudah.

### P3 backlog (jujur, di luar cakupan sesi ini)

- **P3-1 Smart Shuffle:** urutan shuffle yang menyela lagu familiar-only; fondasi `MusicQueueMath` cukup.
- **P3-2 Filter eksplisit/Restricted Mode:** setting + filter tampilan daftar; perlu keputusan produk soal metadata `E` badge dari InnerTube.
- **P3-3 Scrobbling (Last.fm/ListenBrainz/Discord):** butuh kredensial pengguna + kebijakan privasi eksplisit; sengaja tidak ditambahkan diam-diam.
- **P3-4 Mini-player/MP: progress hairline & artwork radius** diselaraskan ke Zone B (DESIGN.md §15) secara bertahap di permukaan `music/*` tanpa rewrite.

## 3. Rencana remediasi yang dieksekusi sesi ini

1. **P2-1 queue persistence** — store + VM + tests (selesai sebelum dokumen ini di-commit).
2. **Zone B tertulis** di `docs/DESIGN.md` §15 + skill `.agents/skills/vaultline-ytm/SKILL.md` + tautan `AGENTS.md`.
3. **Paritas final** `docs/YTM-FEATURE-PARITY.md` diverifikasi ulang terprogram sebelum merge (0 DROPPED/MISSING; register FIXED untuk P2-1).
4. P2-2/P2-3/P2-4/P3 tetap blueprint tertulis — menunda fitur tanpa perangkat uji lebih jujur daripada wiring setengah jalan.

## 4. Verifikasi

- CI PR (unit tests + Robolectric + lint + assembleDebug) dan release build pada HEAD yang sama.
- Diff non-YTM: perubahan sesi ini hanya di `music/` + docs/skill/workflow-baca; `core/*` tidak disentuh.
- Nol gambar referensi di git; clones hanya di `/tmp/vaultline-ytm-refs/` dan dihapus di cleanup.
