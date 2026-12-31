# Checklist Perbaikan Total — Audit MTProto & Arsitektur Inti

Sumber temuan: `docs/MTPROTO-TOTAL-AUDIT.md` (`b632e8b`, klarifikasi `9fef9c4`).
Mulai: 2026-12-31.

## Aturan main

- Tahap dianggap **SELESAI** hanya bila seluruh kriteria tahap terpenuhi,
  test hijau di CI, dan sudah ter-commit & ter-push. Tidak ada "selesai sebagian".
- Setiap tahap wajib menjalankan test importer + test app yang sudah ada
  (perlindungan jalur impor teldrive PostgreSQL — aplikasi ini terutama alat
  impor DB teldrive dan jalur itu sudah berjalan baik).
- `core/importer` **tidak diubah perilakunya** dalam program ini, dan tidak
  ada migrasi skema DB baru.
- Sandbox tidak memiliki Java/Gradle lokal; verifikasi build/test dilakukan
  lewat GitHub Actions CI (seperti pass-pass sebelumnya).

## Stage 0 — Baseline

- [x] Working tree bersih @ `9fef9c4`
- [x] CI hijau sebelum perubahan (40 test app + assembleDebug)

## Stage 1 — H-1: Test modul inti + CI jujur

Kriteria: modul JVM berikut punya `src/test` dengan assertion bermakna dan
benar-benar dijalankan CI (bukan NO-SOURCE): model, tl, tl-codegen, mtproto,
client, transfer, botpool, sync, importer, stream.
Eksklusi beralasan: `core/db` membutuhkan native SQLite (tidak dapat berjalan
di JVM unit test); `core/engine` diuji lewat fungsi murni pada Stage 4/5/7.

- [x] core/model — Redactor, NaturalNameComparator, Uuids, FileNames, BinarySizes
- [x] core/tl — TlRuntime, MtprotoTl, AuthTl, DriveTl, ApiTl
- [x] core/tl-codegen — parser, CRC32 vs ID resmi, closure resolver
- [x] core/mtproto — crypto (KAT), factor/Miller-Rabin/DH validate, transport split-feed,
      sesi: loopback RPC result/error, ack batching, replay reject, bad_msg 16/48,
      future_salts rotation, handshake DH penuh melawan server palsu
- [x] core/client — RpcErrorClassifier, FloodWaitController, WriteGate, SntpClock.parse,
      computeProtocolDcId/backoff, proxy SOCKS5/HTTP loopback
- [x] core/transfer — TransferPlanner, SliceBitmask, ByteBudget, JobStateMachine
- [x] core/botpool — TokenBucket, eligibility/cooldown, batas admin
- [x] core/sync — SyncWireFormat (+zip-bomb guard), DeterministicMerger LWW/tombstone/cycle
- [x] core/importer — PgDumpCopyParser (COPY/INSERT/bytea/CSV/PGDMP reject),
      PgConnectionParams.parse, SCRAM-SHA-256 proof
- [x] core/stream — UploadGetFileAlignment, RangeReader multi-part, host-header guard, mime
- [x] CI menjalankan semua modul di atas
- [x] docs/PROGRESS.md dikoreksi sesuai jumlah test nyata

## Stage 2 — M-1/M-2: Codegen terhubung ke build + required_symbols benar

- [x] `schemas/required_symbols.txt` dikoreksi ke layer 237
      (`chatAdminRights`, `dcOption`; `channels.editAbout` tidak ada di skema 237)
- [x] Task Gradle di `:core:tl` menghasilkan `TlSchemaIndex` ke `build/generated`
      secara deterministik dan terhubung sebagai source set
- [x] Gate kelengkapan BAB 7.3 ditegakkan: build **gagal** bila simbol wajib tidak ada
      di skema, atau ID-nya tidak ditemukan di kode TL hand-written
- [x] CRC32 normalization terverifikasi terhadap ID resmi (test tl-codegen)
- [x] Keputusan arsitektur ditulis di DECISIONS.md: decoder hand-written tetap sumber
      kebenaran (terbukti akurat via Stage 1), emitter kelas penuh BAB 7.4.3 tidak
      menggantikannya; risiko drift ditutup gate di atas

## Stage 3 — M-3: 17 simbol wajib yang belum diimplementasikan

Setiap simbol: konstanta ID sesuai skema + builder/decoder + test serialize/decode.

- [x] Auth: `auth.cancelCode`, `auth.acceptLoginToken`
- [x] Users/contacts: `users.getFullUser`, `contacts.resolveUsername`
- [x] Channels: `channels.editTitle`, `channels.deleteChannel`,
      `channels.getFullChannel`, `channels.leaveChannel`, filter
      `channelParticipantsBots` dapat dipilih pada `channels.getParticipants`
- [x] Messages: `messages.getMessages`, `messages.search`,
      `messages.editMessage`, `messages.uploadMedia`, `inputDocument`
- [x] Updates: `updates.getState` (decoder typed), `updates.getDifference`
      (builder + decoder + helper recovery), `updatesTooLong`
      (decoder + hook recovery pada jalur update)

## Stage 4 — M-4: Konsumsi CDN redirect

- [ ] Decoder `upload.fileCdnRedirect` menangkap `file_token` (sebelumnya terbuang)
- [ ] Endpoint CDN dipelajari dari `help.getConfig` (`cdn=true`)
- [ ] `fetchChunkWithRefresh` mengikuti redirect: koneksi ke CDN DC + `upload.getFile`
      dengan file_token; pesan error "belum didukung" hilang
- [ ] Test decoder + endpoint learning + logika retry

## Stage 5 — M-5: Pemulihan RANDOM_ID_DUPLICATE

- [ ] Pada `RANDOM_ID_DUPLICATE`, engine mencari hasil di history channel
      (match nama tersimpan + ukuran + mime) dan men-commit intent
- [ ] Kegagalan RPC biasa tidak lagi menandai intent `orphaned`;
      resume selalu memakai random_id yang sama untuk (job, part, channel)
- [ ] `messages.forwardMessages` memakai pola persistensi yang sama
- [ ] Test matcher + transisi state intent

## Stage 6 — M-6: Jalur media DC hidup

- [ ] Pool meneruskan `isMediaDc` ke koneksi media; `endpointFor` memilih endpoint
      `mediaOnly` bila ada
- [ ] Socket lane non-ctrl ditutup otomatis setelah idle 120 detik
- [ ] Test `computeProtocolDcId` media + predikat idle

## Stage 7 — M-7: Decode struktural TL (scan byte hanya fallback)

- [ ] Decoder struktural utama untuk `messages.getHistory` /
      `channels.getMessages` / `messages.getDialogs` /
      `updates.channelDifference` / respons `sendMedia`
- [ ] Walk penuh Message/User/Chat/Dialog sesuai skema 237
- [ ] Scan byte-level lama hanya dipakai bila decode struktural gagal (dengan log)
- [ ] Golden test termasuk bait false-positive (isi teks menyerupai constructor)

## Stage 8 — L-2 s.d. L-7

- [ ] L-2 SNTP menjadi seed offset awal sesi (hanya saat belum ada record & setting aktif)
- [ ] L-3 Korelasi pong berdasarkan `ping_id` di sesi + client
- [ ] L-4 `apiId <= 0` tidak lagi berpura-pura READY tanpa initConnection
- [ ] L-5 `readStringStrict` + dipakai untuk field yang dikirim balik
- [ ] L-6 `lastPing` hanya maju bila ping benar-benar terkirim
- [ ] L-7 `invoke()` tahan terhadap `ClosedSendChannelException` saat stop

## Stage 9 — Final & dokumentasi jujur

- [ ] PROGRESS.md / DECISIONS.md / output/REPORT.md sinkron dengan kenyataan akhir
- [ ] Seluruh test modul + lintDebug + assembleDebug hijau di CI; job release hijau
- [ ] Semua kotak di dokumen ini tercentang [x]
