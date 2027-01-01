---
name: vaultline-chat
description: "Vaultline Telegram Chat skill. Load whenever creating, modifying, refactoring, or reviewing anything under the Chat tab, the unified Berkas tab, the five-tab dock/rail, the scoped write gates (DriveWriteGate/ChatWriteGate), or any chat-adjacent navigation, string, or test in app/ and core/client. Mandates fail-closed gate isolation, the exact 5-tab order and back-stack policy, Telegram API Terms §1.4 compliance (no ghost mode, no read-receipt tampering, no anti-delete), GPL clean-room study rules, and Stage 2 offline-first sync discipline in core/chat (per-account store, pts/qts/channel gap recovery, Save/Auto-Save gates)."
allowed-tools: Read, Write, Edit, Glob, Grep
---

# vaultline-chat — Telegram Chat & Gerbang Tulis Terpisah

> Skill permanen proyek Vaultline untuk pekerjaan Chat. Berlaku untuk tab
> `Chat`, tab terpadu `Berkas`, urutan dock/rail lima tab, kedua gerbang tulis,
> serta titik integrasi host-nya (routing MainActivity, ViewModel state,
> Keamanan di `CleanerSettingsDiagnosticsScreens.kt`).
> Kontrak misi: `docs/chat-stages/STAGE-TRACKER.md` (satu-satunya tracker
> progres), arsip prompt per tahap di `docs/chat-stages/…`,
> `docs/chat-stages/STAGE-01-EVALUATION.md` dan
> `docs/chat-stages/STAGE-02-EVALUATION.md` (ledger PASS/FAIL per tahap).
> Aturan UI umum tetap `docs/DESIGN.md` + skill `vaultline-ui`.

## Wajib sebelum menulis kode Chat

1. **Baca tracker dulu.** `git status` + `git log --oneline -10`, lalu baca
   `docs/chat-stages/STAGE-TRACKER.md`, arsip prompt tahap aktif, dan ledger
   evaluasi tahap itu. Kerjakan hanya item FAIL/BLOCKED yang tersisa pada
   tahap aktif; jangan melompat tahap.
2. **Satu tahap dibuka sekali.** Dilarang mengimplementasikan, memprototipe,
   me-scaffold, atau mendesain tahap berikutnya sebelum tahap aktif COMPLETE
   (merged + build hijau). Tahap yang belum dibuka berstatus `NOT_STARTED`
   di tracker dan tidak boleh disentuh sama sekali — termasuk data palsu,
   engine parsial, tabel DB chat, sender, atau subsistem media.
3. **Cek lisensi referensi** sebelum membuka klon apa pun (lihat §Clean-room).

## Invarian gerbang tulis (S1-R08..R10)

- **Dua scope, dua kunci, nol kompromi.** `WriteScope.DRIVE` dijaga
  `DriveWriteGate` (`AppSettingsSnapshot.readOnlyMode`), `WriteScope.CHAT`
  dijaga `ChatWriteGate` (`AppSettingsSnapshot.chatWriteLocked`). Kunci
  disimpan di key persisten terpisah (`ScopedWriteGateState`) dan tidak
  pernah saling membuka: membuka satu scope tidak pernah membuka scope lain.
- **Fail-closed total.** Instalasi baru, akun baru, impor DB teldrive,
  key hilang, atau state korup selalu menghasilkan kedua scope `LOCKED`.
  Default snapshot wajib `true` untuk keduanya. Tidak ada jalur default
  terbuka yang boleh lahir dari JSON lama tanpa key.
- **Satu titik penegakan.** Pemeriksaan hidup hanya di transport
  (`MtprotoClient` → `ScopedWriteGate.isAllowed`); provider state mengalir
  `DriveEngine` → pool → client. Dilarang menambah pemeriksaan ad-hoc di
  layar atau ViewModel sebagai pengganti gerbang transport.
- **Routing scope deterministik.** Keluarga TL `messages.sendMedia`,
  `messages.forwardMessages`, `messages.deleteMessages` adalah scope CHAT;
  semua panggilan tulis lain adalah scope DRIVE. Body kosong/rusak tetap
  terklasifikasi aman (DRIVE) dan ditolak fail-closed.
- **Batas lintas scope.** Operasi yang menyimpan/meneruskan hasil Chat ke
  Drive (channel penyimpanan, hasil unduhan, ekspor) wajib scope DRIVE.
  Unlock Chat-only ditolak di batas ini (`canWriteToDrive`) — tidak ada
  pengecualian diam-diam.
- **Membuka kunci selalu eksplisit.** UI hanya boleh membuka kunci lewat
  dialog konfirmasi bertuliskan scope name + status live scope sebelah
  (`WriteGateConfirmDialog`, dipakai identik di Keamanan dan tab Chat).
  Mengunci lagi adalah instan + haptic, tanpa dialog. Status live dibaca
  dari sumber settings yang sama di semua layar; badge Beranda/Berkas/
  Transfers hanya mencerminkan `DriveWriteGate`.
- **Kompatibilitas mundur 100%.** Semua pemanggil Drive lama harus tetap
  berperilaku sama tanpa perubahan API publik selain penamaan provider.
  Test DriveEngine read-only yang sudah ada wajib tetap hijau.

## Navigasi lima tab & Berkas terpadu (S1-R11..R14)

- **Urutan mutlak** dock melayang dan rail: `Beranda · Chat · Berkas · Musik ·
  Alat`. Chat selalu di kanan Beranda, tak pernah bergeser. Sumber tunggal
  urutan ada di `ROOT_TAB_DESTINATIONS` (ViewModel) dan daftar
  `TopTabSpec` di MainActivity — ubah keduanya hanya bersama test-nya.
- **Tab Berkas terpadu** menampung `[ Folder | Galeri ]` sebagai segmented
  pill TeleDrive-calibrated (visual 36–40dp, sentuh ≥48dp) di dalam
  `SaveableStateHolder` per mode (`BerkasScreen`). Scroll, filter, sort,
  tumpukan subfolder, dan mode Grid/List tiap pane bertahan melewati
  pergantian mode DAN pergantian tab root. Dilarang mereset pane secara
  mekanis saat switch.
- **Satu top bar, nol bentrok FAB.** Pane Folder/Galeri dipanggil dengan
  `showHeaderTitle = false` di dalam Berkas; segmented switcher adalah
  satu-satunya konteks di atas pane. Jangan pernah menumpuk dua header.
- **Semua rute Galeri lama adalah alias.** `AppDestination.GALLERY` selalu
  dialihkan ViewModel ke Berkas `mode = GALERI` (termasuk deep-link dan
  saved state); layar Galeri tidak lagi menjadi destinasi mandiri.
  Cabang routing defensif tetap ada di MainActivity demi exhaustiveness,
  tetapi state destination tidak pernah benar-benar `GALLERY`.
- **Kebijakan back Berkas** (fungsi murni `berkasBackAction`, teruji):
  Dialog/Sheet → Viewer → Multi-select → Search → Subfolder (pop 1) →
  bila Galeri dibuka via shortcut dari tab asal: kembali ke tab asal;
  bila Galeri biasa: turun ke pane Folder; baru setelah itu perilaku
  default. Search/subfolder hanya berlaku di pane Folder. Jangan pernah
  membajak edge-swipe prediktif Android.
- **Back Chat**: Dialog/Sheet → sub-tab kembali ke `Semua` → tab Beranda →
  keluar aplikasi. Filter aktif mengonsumsi satu tekanan back
  (`chatBackConsumes`); `Semua` tidak mengonsumsi apa pun.
- **Shell Chat jujur (sejarah Stage 1).** Pola fakta-live Stage 1 tetap
  berlaku: nama akun dari `AuthState` yang sama dengan Beranda/Pusat
  Kontrol, status live kedua gerbang, strip sub-tab
  `Semua·DM·Grup·Supergrup·Channel·Bot·Belum dibaca·Favorit`, kartu gerbang
  live + CTA nyata. Sejak Stage 2 daftar dialog, viewer, dan pencarian
  membaca data lokal nyata dari `core/chat` — nol thread palsu, nol tombol
  mati, nol angka karangan, nol composer kirim (Stage 3).

## Stage 2 — core/chat sync & Save (S2-R09..R16)

- **Modul terpisah, bridge satu pintu.** Sync/search/save hidup di
  `:core:chat` (Kotlin JVM). `core/chat` tidak bergantung ke
  `core:client`/`core:engine`; satu-satunya jalan keluarnya adalah
  `ChatBridge` (RPC ByteArray, update listener, sisa FLOOD_WAIT, status
  online, `isDriveWriteUnlocked`, indeks katalog). Implementasi host di
  app membungkus `DriveEngine` (`chatRpc` memakai akun aktif + home DC,
  fan-out raw update, `indexChatReference`/`indexChatPhoto`). UI/VieModel
  tidak menyentuh paket TL mentah.
- **Atomic (pts, qts, seq) + channel_pts.** State lokal hanya maju dalam
  transaksi SQLite yang sama dengan penerapan batch update-nya. Update
  stale/duplikat dibuang; celah di-buffer (bounded) lalu ditutup dengan
  `updates.getDifference` / `getChannelDifference`. `differenceSlice`
  di-loop mengikuti trailing `updates.state`; `differenceTooLong` dan
  frame `updatesTooLong` me-resync dari `updates.getState` (data lokal,
  favorit lokal, dan rule Auto-Save tidak ikut terhapus). Dilarang
  menebak `pts + ptsCount` sebagai state baru — selalu trailing state.
- **Store per-akun terpisah.** Database chat sendiri
  (`vaultline-chat.db`, WAL, STRICT, FTS5 trigram terindeks rowid) dengan
  `account_id` sebagai kunci pertama di semua tabel. `access_hash`
  terisolasi per akun di `chat_peers`; logout mengganti akun wajib
  `wipeAccount` akun lama (termasuk baris FTS-nya) sebelum engine akun
  baru dibuka. Katalog Drive tidak pernah disentuh skema chat.
- **Offline-first & ToS §1.4.** Daftar dialog, history, topik forum, dan
  pencarian lokal bekerja penuh tanpa jaringan; fetch online hanya
  pelengkap dan tidak pernah memutar ulang RPC saat `FLOOD_WAIT`
  (hormati detik persis server lewat `FloodWaitController`). Edit/delete
  dari server tercermin apa adanya — dilarang Ghost Mode, anti-delete,
  edit/delete lokal, atau read-receipt palsu dalam bentuk apa pun.
- **Viewer read-only.** Urutan pesan menurun dengan `reverseLayout`
  supaya memuat pesan lama tidak menggeser anchor; entity dirender
  aman UTF-16 (rentang tidak pernah membelah surrogate pair, URL hanya
  `http/https` eksternal). Reaksi dan keyboard tampil sebagai pratinjau
  baca-saja berlabel tahap berikutnya — nol callback palsu, nol kirim.
- **Save to Vaultline dua mode.** Mode 1 (default) indeks referensi
  lokal deterministik-id dari `(account_id, peer_key, msg_id, doc_id)`:
  nol byte jaringan, berfungsi saat kedua gerbang LOCKED, idempotent,
  langsung bisa dibuka viewer existing via part dokumen + file_ref.
  Foto hanya diindeks katalog (tanpa part unduhan palsu). Mode 2
  `messages.forwardMessages(drop_author=true)` ke channel penyimpanan
  Vaultline terpilih **wajib** `DriveWriteGate` terbuka saat itu juga;
  ChatWriteGate saja ditolak fail-closed dan penolakan tidak pernah
  diam-diam menjadi indeks lokal. Tanpa pesan hasil dari server,
  forward dilaporkan gagal apa adanya.
- **Auto-Save opt-in.** Rule per `(account_id, peer_key, topic_id)`
  default OFF, mode default `LOCAL_INDEX_ONLY`, filter media eksplisit,
  cursor `last_indexed_msg_id` monoton + `saved_count`. Mode forward
  me-recek DriveWriteGate setiap kali save dan menunda tanpa fallback
  lokal bila terkunci. Evaluasi berjalan dari hook engine setiap batch
  baru diterapkan, tidak pernah double-save.

## Telegram API Terms §1.4 & kerahasiaan (S1-R05)

- **Dilarang keras**: Ghost Mode, menyembunyikan/memalsukan status dibaca
  (`messages.readHistory` bukan bahan mainan), menyembunyikan online/
  last-seen/typing, Anti-Delete, menahan konten self-destruct agar tidak
  hilang, atau fitur apa pun yang mengganggu fungsi dasar Telegram.
  Larangan ini berlaku untuk kode, copy UI, nama string, test, dan skill —
  jangan pernah menulisnya seolah-olah fitur sah.
- **Dilarang men-log mentah**: cookie, auth key, `access_hash`, token,
  password proxy, URL bertanda tangan. Semua log/diag wajib termasker
  mengikuti pola `core/` existing.
- **Penamaan**: Vaultline adalah klien tidak resmi. Copy boleh menyebut
  "Masuk ke Telegram" sebagai aksi layar masuk, tetapi tidak boleh
  mengklaim status resmi, memakai logo resmi, atau memakai kata "Telegram"
  seolah produk resmi di judul aplikasi.
- **Sponsored messages**: bila tahap sinkron dibuka kelak, dukungan pesan
  sponsor resmi di channel adalah syarat §3.3 dan harus direncanakan
  eksplisit — jangan pernah memblokirnya diam-diam.

## Clean-room (S1-R04)

- Referensi yang boleh dipelajari konseptual: Monogram (GPL-3.0), Forkgram/
  TelegramAndroid (GPL-2.0), TeleDrive (Apache-2.0). Periksa LICENSE/NOTICE
  di baris pertama setiap klon baru; klon hanya hidup di
  `/tmp/vaultline-chat-s1-refs/` (`--depth 1`), dihapus total saat tahap
  ditutup, dan **tidak pernah** masuk git.
- Yang boleh dipelajari: UX, proporsi, ergonomi, arsitektur, dan urutan
  interaksi. Yang ditulis ulang 100% orisinal dalam Kotlin/Compose
  idiomatik Vaultline. **Nol** verbatim GPL-2.0/3.0 (kode, aset, logo,
  nama dagang), **nol** screenshot pihak ketiga di git dengan alasan apa pun.
- Bila ragu apakah sesuatu verbatim, anggap verbatim dan tulis ulang dari
  spesifikasi perilaku.

## Disiplin tahap & bukti (S1-R15..R21)

- Setiap tahap menutup dengan: kode + test deterministik hijau di CI,
  ledger evaluasi semua PASS, commit atomik per fase sesuai prompt tahap,
  merge aman (checks sukses + mergeable + nol FAIL), tag/build APK segar
  dari SHA main yang sudah merge. Laporan akhir selalu mulai dari bukti
  APK (URL, bytes, SHA-256, signing, versi, SHA persis, run URL).
- Arsip prompt tahap adalah byte-for-byte dari prompt yang diterima user
  (termasuk marker BEGIN/END). Verifikasi `wc -l`, `wc -c`, `sha256sum`
  dicatat di ledger + laporan. Bila marker END hilang, berhenti dan lapor
  jujur — jangan pernah mengarang isi prompt.
- Recovery konteks sesi baru: tracker → arsip prompt tahap aktif → ledger
  evaluasi tahap itu (Stage 2: `STAGE-02-MASTER-PROMPT.md` +
  `STAGE-02-EVALUATION.md`) → `git status`/`git log --oneline -10` →
  selesaikan sisa FAIL.
  Jangan mengulang pekerjaan yang sudah tercatat COMPLETE di tracker.
- Bilingual paritas tetap 100% untuk string Chat apa pun (EN+ID), nol
  string hardcode di Kotlin, nol Firebase/analytics/telemetry, nol font
  remote. Header lisensi Apache-2.0 + catatan kasual wajib di file baru.

## Pelajaran audit independen Stage 2 (v1.0.21)

- **Kelengkapan decoder update**: kenali SEMUA tipe pts-resmi di
  `schemas/telegram.tl` layer berjalan (read-outbox, webpage, pinned,
  read-channel, channel-webpage, dialog-pinned, views/contents) — yang
  ter-drop diam-diam membuat pts server lompat dan recovery churn selamanya.
  Tipe tanpa pts (readChannelOutbox, dialogPinned, channel views/contents)
  di-apply langsung tanpa antrean gap dan tanpa menyentuh state. Verifikasi
  selalu ke schema ter-bundle, bukan ingatan layer lain.
- **Topik forum**: ctor `messages.getHistory` resmi tidak membawa
  `top_msg_id`; backfill online topik wajib `messages.getReplies`
  (`msg_id` = topicId). Jangan filter lokal hasil getHistory sebagai pengganti.
- **Merge window pesan**: kunci dedup sesi viewer wajib komposit
  `(topicId, msgId)` — msgId sama di topik berbeda adalah pesan berbeda.
- **Bridge gerbang tulis**: lapis aplikasi/blbridge mengecek KEDUA gerbang
  (`DriveWriteGate` dan `ChatWriteGate`) agar penolakan tampil jujur; transport
  (`ScopedWriteGate` + `writeScopeOf`) tetap backstop. ChatWriteGate terbuka
  sendiri tidak pernah cukup untuk penulisan Drive.
- **CI**: daftar modul di langkah test workflow wajib sama persis dengan
  `settings.gradle.kts` — audit menemukan `:core:engine:test` terdaftar tapi
  tak pernah dieksekusi CI. Periksa silang tiap ubah workflow.
- **FTS trigram**: token <3 karakter tidak bisa di-MATCH; saring token pendek
  dari query panjang, dan bila semua token pendek pakai jalur LIKE ber-escape.
- **dialogsSlice**: bila top-message dialog terakhir tidak ada di vektor
  pesan, offset berikutnya diambil dari pesan tertua di vektor — jangan
  berhenti diam-diam di offset 0.
- **Edit file**: JANGAN pernah mengedit file yang sama lewat beberapa tool
  call paralel dalam satu blok — race baca-tulis merusak file (terjadi di
  audit ini pada ChatTl.kt, dipulihkan dari HEAD). Satu file = satu skrip
  atomik berurutan dengan asersi jumlah kemunculan.
- **Arsip prompt**: bila bytes prompt asli hilang (mis. kompaksi sesi),
  tulis rekonstruksi berlabel jujur di kepala arsip + statistik file itu
  sendiri; jangan pernah mengklaim byte-for-byte. Ganti verbatim begitu
  pengguna menempel teks aslinya.
- Riset `core.telegram.org` bisa kena HTTP 403 dari sandbox: schema
  ter-bundle + kode referensi (konsep saja, clean-room GPL) adalah bukti
  pengganti yang sah — catat blocker-nya apa adanya di dokumen audit.
