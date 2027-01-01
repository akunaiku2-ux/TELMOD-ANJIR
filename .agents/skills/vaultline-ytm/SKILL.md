---
name: vaultline-ytm
description: "Vaultline Embedded YouTube Music (YTM) skill. Load whenever creating, modifying, refactoring, or reviewing anything under music/ (InnerTube client, stream resolver, playback engine/service, queue, lyrics, offline downloads, auth, music UI) or shared host integration points for music. Mandates GPL clean-room rules, Keystore/Tink sealing + secret redaction, rapid-skip/MediaSession invariants, Material 3 Expressive music-first surfaces (artwork-tinted tonal decks with solid fallback), and YTM parity sync."
allowed-tools: Read, Write, Edit, Glob, Grep
---

# vaultline-ytm — Embedded YouTube Music Client

> Skill permanen proyek Vaultline untuk subsistem YTM. Berlaku untuk semua pekerjaan
> pada `app/src/main/java/com/example/music/` dan titik integrasi host-nya.
> Sumber kebenaran: `docs/YTM-AUDIT-AND-BLUEPRINT.md` (audit+blueprint),
> `docs/YTM-FEATURE-PARITY.md` (kontrak 1-ke-1), `docs/DESIGN.md` (sistem M3 Expressive).
> Aturan UI umum tetap `docs/DESIGN.md` + skill `vaultline-ui`.

## Wajib sebelum menulis kode YTM

1. **Baca blueprint + parity**: cari dulu resolver/engine/store existing; jangan karang jalur paralel baru.
2. **Cek lisensi referensi**: BitChord & aeri = GPL-3.0. Cleaner hanya boleh mempelajari
   arsitektur, state machine, urutan fallback, dan grammar visual — lalu menulis kode
   orisinal idiomatik. **Nol** paste verbatim (kode, shader, parser, layout, aset, nama),
   dan **nol** screenshot/assets pihak ketiga masuk git (board visual hanya di `/tmp`, hapus di cleanup).
3. **Parity**: setiap callback VM, route, testTag, MediaSession command, intent service,
   dan string key EN/ID yang disentuh harus tetap terhubung. Perubahan wajib dicatat di
   `docs/YTM-FEATURE-PARITY.md`. Nol fitur bekerja boleh DROPPED/MISSING; stub mati hanya
   boleh REMOVED_STUB dengan disclosure eksplisit.

## Aturan keras

- **Isolasi host.** Jangan sentuh `core/*` non-YTM, skema SQLite cloud, write gate,
  Keystore/Tink sealing host, signing, atau viewer non-musik. File host bersama
  (MainActivity, manifest, tema) hanya bila integrasi musik memang menuntut.
- **Rahasia tersegel & teredaksi.** Cookie/token/auth/proxy credential lewat
  `AndroidKeystoreSealer` existing (pola `MusicAuthManager`). Dilarang log/print URL
  stream bertanda tangan, cookie, header auth, visitor/session token — di logcat,
  diagnostics, error banner, maupun Stats for Nerds. `attemptLog` hanya nama client + codec.
- **Rapid-skip aman.** Setiap request async per-lagu punya Job sendiri
  (`playJob`/`lyricsJob`/`preloadJob`/`sponsorJob`/…) yang di-cancel sebelum request baru;
  respons dari job yang sudah di-cancel tidak boleh menulis state. Track berubah =
  artwork palette, lirik, dan SponsorBlock lagu lama wajib dibatalkan/dimuat ulang.
- **Audio focus & noisy.** Atribut audio USAGE_MEDIA dengan handleAudioFocus dari engine;
  pause-on-becoming-noisy dan media-button BT/headset lewat MediaSession yang sama —
  jangan tambah jalur audio kedua.
- **Tick posisi terisolasi.** Posisi berubah tiap 80–350ms: pembaca progress memakai
  lambda `() -> Float` di draw phase atau `derivedStateOf`/flow posisi terpisah —
  jangan buat seluruh pohon Now Playing recompose per tick. Lirik aktif dicari dengan
  binary search (`activeLyricIndex`), bukan scan linear per frame.
- **Persistensi antrean.** Antrean/indeks/mode disimpan atomik (`music_queue.json`:
  tmp+fsync+.bak+rename) dan dipulihkan **tanpa autoplay**. Saver distinct-key tidak boleh
  memasukkan posisi (anti tulis per-tick) dan tidak boleh mulai sebelum restore selesai.
- **Download offline atomik.** Selalu `.part` → verifikasi → rename; `.part` yatim dibersihkan;
  cache eviction tidak boleh menghapus unduhan tersimpan.
- **Zero fake toggle.** Setiap switch/chip/button musik harus ter-wire end-to-end atau
  dihapus dengan disclosure. Dilarang toggle proxy/EQ/speed yang tidak mengubah jalur nyata mana pun.
- **Bilingual + tnum.** String baru selalu EN+ID berpasangan; angka hidup (durasi, bitrate,
  sample rate, offset lirik, hitungan) memakai style `tnum`; codec/MIME/videoId memakai `codeMono`.
- **Permukaan musik M3 Expressive.** Mini-player, Now Playing, dan lirik layar penuh memakai
  bahasa yang sama dengan DESIGN.md: scrim artwork teredam berat (kontras teks ≥4.5:1 di art
  terang maupun gelap), radius artwork 16–24.dp, deck dan dock tonal membulat, target ≥48.dp,
  tanpa blur bertumpuk mahal dan tanpa box-di-dalam-box di baris lirik. Bila blur tidak aman
  (API 26–30, GPU lemah, reduced-motion), fallback selalu solid tonal. Permukaan utilitas YTM
  (EQ, sources, proxy, stats) memakai grouped tonal cards yang sama.
- **Header file.** File `.kt` baru wajib header lisensi AGENTS.md §4.

## Checklist pra-serah (wajib lulus semua)

- [ ] Blueprint + parity dibaca; jalur existing dipakai ulang, bukan karangan paralel
- [ ] Nol kode verbatim GPL; nol gambar/aset referensi di working tree & history
- [ ] Tidak ada cookie/token/URL bertanda tangan di log/diagnostics/Stats
- [ ] Rapid-skip: job lama ter-cancel; tidak ada state lagu lama yang nyangkut (lirik/SponsorBlock/artwork)
- [ ] Tick posisi tidak recompose daftar/pohon yang tak terkait; lirik via binary search
- [ ] Antrean restore setelah process-death tanpa autoplay; download tetap atomik `.part`
- [ ] String EN/ID paritas; angka `tnum`; target sentuh ≥48.dp; kontras terang/gelap/artwork masuk akal
- [ ] `git diff --stat <base>...HEAD` tidak menyentuh modul non-YTM yang dilarang
- [ ] `docs/YTM-FEATURE-PARITY.md` sinkron; test terkait ditambahkan untuk logika yang diubah

- **Kunci M3 Expressive:** permukaan YTM memakai token `ExpressiveRadii`; mini-player adalah
  floating dock tonal membulat + `ExpressiveProgressBar {}` draw-phase; scrim Now Playing DEFAULT
  lerp ≥0.55 dari artwork; toggle tanpa jalur nyata (proxy/Songs-Video/Smart Shuffle) tetap
  dilarang sebagai stub.

- **Back & scroll YTM:** `PredictiveBackHandler` di Now Playing (lirik →
  tab SONG → tutup); sub-tab Musik dibungkus `SaveableStateHolder` per
  sub-tab; koleksi/playlist lokal punya `BackHandler` sendiri. Nama
  client stream mentah hanya di Stats for Nerds, tidak di pill utama.
  Marquee hanya saat judul overflow; artwork gagal muat dicoba ulang.
- **Total repair v1.0.17:** mini-player punya Close eksplisit 48dp +
  swipe-down (`stopAndClearPlayback`); guard generasi `playGeneration`
  membuang hasil async basi; jam lirik memakai `LyricsClock` (drift
  <50ms diabaikan, freeze saat pause/buffering); gerbang durasi lirik
  ±5dtk; parser LRC membaca `[offset:]`; label jenis hero berupa pill
  gelap translusen, bukan teks aksen di atas gradien artwork
