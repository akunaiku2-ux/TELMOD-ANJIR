# Audit Total MTProto 2.0 & Arsitektur Inti — Putaran Audit Penuh

Tanggal: 2026-12-31 · Branch: `arena/a6d18972-telmod-anjir` @ `62811ec`
Sifat: **audit saja — tidak ada perbaikan kode pada putaran ini.**

## Metode & Referensi

Kode proyek dibaca penuh untuk `core/mtproto` (6 file), `core/tl` (5 file),
`core/tl-codegen`, `core/client` (6 file), plus bagian relevan
`core/engine`, `core/db`, `core/transfer`. Semua constructor ID buatan tangan
dibandingkan otomatis terhadap skema bundel, dan kelengkapan subset wajib
BAB 7.2 diverifikasi berbasis ID (bukan nama kelas).

Referensi eksternal (klona read-only di `/tmp`, tidak ada kode yang disalin):

- **TDLib** `61f2c63` — `td/mtproto/{Handshake,DhHandshake}.cpp`,
  `tdutils/td/utils/crypto.cpp`, `td/telegram/net/ConnectionCreator.cpp`.
- **Gramers** `fa7692e` (arsip GitHub; repo aktif pindah ke Codeberg) —
  `grammers-mtproto/src/authentication.rs`, `grammers-crypto/src/factorize.rs`.
- Skema resmi bundel repo: `schemas/mtproto.tl` + `schemas/telegram.tl` (layer 237).
- `docs/SPEC.md` ternyata salinan master prompt (heading identik), jadi
  master prompt adalah satu-satunya acuan internal.
- Halaman web `core.telegram.org` tidak terjangkau dari sandbox (HTTP 403);
  bukti perilaku resmi diambil dari kode sumber TDLib/Gramers.

## Ringkasan Eksekutif

Lapisan protokol inti (handshake, kripto, record layer, TL hand-written)
**terverifikasi akurat** terhadap skema layer 237 dan referensi — termasuk
banyak hal yang terlihat mencurigakan pada bacaan pertama. Masalah nyata
bukan di kripto, melainkan di sekitarnya:

1. **Tidak ada satu pun test di modul inti**, sementara dokumen proyek
   mengklaim sebaliknya dan CI hijau secara semu (HIGH). Menurut
   klarifikasi penulis, pengembangan sebelumnya dilakukan total di sandbox
   AI penulis di luar GitHub Actions — test kemungkinan memang pernah
   berjalan di sana; yang hilang dari repo adalah artefaknya, sehingga
   klaimnya tidak dapat direproduksi dari isi repo saat ini.
2. Codegen TL (BAB 7.4) tidak terhubung ke build dan tidak menghasilkan
   apa pun yang dipakai (MEDIUM).
3. 17 method/tipe wajib BAB 7.2 belum diimplementasikan (MEDIUM).
4. CDN redirect tidak dikonsumsi engine (MEDIUM).
5. Pemulihan `RANDOM_ID_DUPLICATE` tidak ada → risiko part ganda (MEDIUM).
6. Koneksi media tidak pernah ditandai sebagai media DC (MEDIUM).

Tidak ditemukan bug kripto yang membuka kunci sesi, salah hitung msg_key,
atau salah serialisasi field pada jalur yang diimplementasikan.

---

## Temuan HIGH

### H-1. Verifikasi semu: nol test di modul inti, dokumen mengklaim ada

- `core/tl`, `core/mtproto`, `core/client`, `core/tl-codegen` (dan juga
  `core/db`, `core/model`, `core/engine`, `core/importer`, `core/transfer`,
  `core/sync`, `core/stream`, `core/botpool`) **tidak memiliki direktori
  `src/test` sama sekali**. Satu-satunya test di repo = 8 file / 40 assertion
  di `app/src/test` (seluruhnya pass musik).
- `docs/PROGRESS.md` menyatakan "Unit tests written across tl, mtproto,
  client, botpool, sync, stream, and app", "`./gradlew test` 59/59 passed",
  lalu "74/74 passed". Tidak ada artefak yang mendukung angka tersebut.
- `docs/MTPROTO-AUDIT-REPORT.md` (putaran 5) menandai belasan perbaikan
  `FIXED & TESTED`. Mayoritas perbaikan *kode* memang terverifikasi ada
  (lihat "Terverifikasi benar"), tetapi label `TESTED` tidak dapat
  diverifikasi dari repo: tidak ada test yang ter-commit untuk
  menjalankannya.
- **Klarifikasi penulis (2026-12-31):** seluruh proses penulisan aplikasi
  sebelumnya dilakukan total di sandbox AI penulis, bukan melalui GitHub
  Actions. Sangat mungkin test dan verifikasi tersebut memang pernah
  dijalankan di sandbox itu, tetapi file test-nya tidak pernah di-commit.
  Temuan ini karena itu dibaca sebagai *"klaim tidak dapat direproduksi
  dari repo"*, bukan otomatis klaim palsu. Risikonya tidak berubah:
  siapa pun yang mengklona repo hari ini tidak bisa menjalankan ulang
  test tersebut, dan CI tidak akan menangkap regresi protokol. Bila file
  test sandbox itu masih ada, meng-commit-nya adalah cara tercepat
  menutup temuan ini; bila sudah tidak ada, test perlu ditulis ulang.
- CI `.github/workflows/release-apk.yml:220` menjalankan
  `:core:model:test :core:db:test :core:importer:test :core:engine:test
  :core:client:test` — semuanya NO-SOURCE dan lolos tanpa assertion;
  `:core:mtproto:test`, `:core:tl:test`, `:core:tl-codegen:test` bahkan
  tidak tercantum.

Dampak: regresi protokol (framing, handshake, codec) tidak akan terdeteksi
CI. Ini risiko proses, bukan bug runtime yang teramati hari ini.

## Temuan MEDIUM

### M-1. Codegen TL tidak terhubung ke build (BAB 7.4 tidak dilaksanakan)

- `core/tl-codegen/.../Main.kt` hanya menghasilkan `TlSchemaIndex`
  (peta nama→ID). Output itu **tidak dipakai di mana pun** (grep repo:
  hanya definisi di Main.kt sendiri).
- `core/tl/build.gradle.kts` tidak memiliki task codegen, tidak ada
  source set `build/generated` — seluruh TL ditulis tangan.
- BAB 7.4 mewajibkan emitter `data class` per constructor, `sealed
  interface` per tipe boxed, output ke `build/generated` lewat task Gradle
  dengan input/output terdeklarasi, dan test deterministik dua kali
  generate. Tidak satu pun terpenuhi. (Hasil hand-written-nya akurat —
  lihat bagian positif — jadi dampaknya adalah tidak adanya jaring
  pengaman drift, bukan kerusakan saat ini.)

### M-2. `schemas/required_symbols.txt` usang terhadap skema bundel

6 dari 111 simbol wajib tidak ada di `schemas/*.tl` layer 237 yang diunduh:
`channels.editAbout`, `channelAdminRights` (kini `chatAdminRights`),
`dc_option` (kini `dcOption`), + 3 konstruktor implisit yang wajar
(`msg_container`, `gzip_packed`, `rpc_result`). Akibatnya
`ClosureResolver.validateRequired` akan selalu gagal bila dijalankan —
bukti codegen tidak pernah lolos end-to-end. Daftar wajib di master
prompt BAB 7.2 juga masih memakai nama lama yang sama.

### M-3. 17 simbol wajib BAB 7.2 tidak diimplementasikan

ID berikut ada di skema tetapi **tidak muncul di satu pun sumber Kotlin**
(tool check: pencarian hex 8-digit + varian tanpa leading-zero):

| Simbol | ID | Implikasi |
|---|---|---|
| `auth.cancelCode` | `1f040578` | Kode OTP tidak bisa dibatalkan |
| `auth.acceptLoginToken` | `e894ad4d` | Sisi pemindai QR tidak bisa | 
| `users.getFullUser` | `b60f5918` | Info user penuh tidak tersedia |
| `contacts.resolveUsername` | `725afbbc` | Resolve @username tidak tersedia |
| `channels.editTitle` | `566decd0` | Judul channel tidak bisa diubah via API |
| `channels.deleteChannel` | `c0111fe3` | Channel tidak bisa dihapus via API |
| `channels.getFullChannel` | `08736a09` | Full channel info tidak tersedia |
| `channels.leaveChannel` | `f836aa95` | Leave channel tidak tersedia |
| `channelParticipantsBots` | `b0d1865b` | Filter peserta bots tidak ada |
| `messages.getMessages` | `63c66506` | Ambil pesan by ID tidak tersedia (diganti scan) |
| `messages.search` | `29ee847a` | Pencarian pesan tidak tersedia |
| `messages.editMessage` | `b106e66c` | Edit pesan tidak tersedia |
| `messages.uploadMedia` | `14967978` | Diganti `messages.sendMedia` langsung (pola sah; tetap pelanggaran daftar wajib) |
| `inputDocument` | `1abfb575` | Mengirim dokumen existing tidak tersedia |
| `updates.getState` | `edd4882a` | State pts/qts tidak bisa diambil |
| `updates.getDifference` | `19c2f763` | **Recovery gap updates tidak ada** — BAB 7.3 mewajibkan memicunya saat constructor tak dikenal |
| `updatesTooLong` | `e317af7e` | Varian updates yang menandakan gap penuh tidak ditangani |

### M-4. CDN redirect dibuka tapi tidak dikonsumsi

Decoder ada (`TL_UPLOAD_FILE_CDN_REDIRECT` di ApiTl.kt;
`UploadFileResult.CdnRedirect`), tetapi engine menolaknya:
`TelegramOperations.kt:1045` dan `:1063` melempar
`IllegalStateException("File dialihkan ke Telegram CDN ... belum didukung")`.
File yang berada di DC CDN tidak dapat diunduh/di-stream sama sekali.

### M-5. Pemulihan `RANDOM_ID_DUPLICATE` tidak ada → risiko part ganda

Fondasinya benar: `UploadIntentRow` disimpan (`state="prepared"`) sebelum
`messages.sendMedia` dikirim (`TelegramOperations.kt:763-800`), lalu
ditandai `sent`/`committed`. Namun:

- Tidak ada penanganan `RANDOM_ID_DUPLICATE` di seluruh repo (grep kosong),
  padahal BAB 8.4 mewajibkan "cari hasilnya".
- Kegagalan RPC apa pun menandai intent `orphaned`
  (`TelegramOperations.kt:801,811`), dan `loadReusableUploadIntent` hanya
  mengembalikan `prepared`/`sent` (`VaultDatabase.kt:2887`) — intent
  yatim dibuang, resume membuat `random_id` baru.
- Skenario rusak: sendMedia pertama sukses di server, respons hilang
  (timeout jaringan) → retry memakai random_id baru → pesan part kedua
  yang identik muncul di channel; job dapat menggandakan part.

### M-6. Koneksi media tidak pernah ditandai sebagai media DC

- `MtprotoDcConnection.isMediaDc` (MtprotoClient.kt:121) tidak pernah
  diteruskan pool — selalu `false`; `computeProtocolDcId` karena itu
  selalu menghasilkan dcId positif di header obfuscated2 (:305, :719-722).
- `MtprotoClientPool.mediaEndpointFor()` (MtprotoClient.kt:764) tidak
  pernah dipanggil; endpoint `mediaOnly` dari `help.getConfig` hanya
  disimpan, tidak pernah dipakai.
- Pemisahan socket per lane (`dl`/`up` di TelegramOperations) memang ada,
  tetapi penandaan DC media (dcId negatif) dan pemilihan endpoint media
  tidak pernah terjadi. BAB 9.1 ("socket control terpisah dari socket
  media") terpenuhi sebagian.

### M-7. Ekstraksi TL scan byte-level menggantikan parse struktural

`DriveTlDecoder` (`extractMessages`, `extractDocuments`, `extractChannels`,
`decodeDialogsPage`) memindai pola constructor pada batas kata 4-byte dan
memvalidasi sebagian field, alih-alih mendekode struktural sesuai closure
BAB 7.3. Sisi positifnya: tahan terhadap constructor tak dikenal. Sisi
negatif: isi string/bytes yang kebetulan menyerupai constructor dapat
melahirkan entitas fiktif (mitigasi parsial: rentang id, title non-kosong,
dcId 1..5, tanggal wajar). `Output.Update` diteruskan mentah; tidak ada
pelacakan pts/qts — gap updates tidak terdeteksi (terkait M-3).

## Temuan LOW / Informatif

- **L-1. `pq ≥ 2^63` ditolak.** `MtprotoSession.kt:372` + `MAX_PQ =
  Long.MAX_VALUE` (:1212). Ternyata **konforman ke TDLib**:
  `Handshake.cpp:105` menolak `pq` 8-byte dengan bit tertinggi ter-set
  ("Receive too big pq"), meskipun `pq_factorize_big` ada di tdutils.
  Gramers lebih longgar (`authentication.rs:260` hanya menuntut tepat
  8 byte). Karena klien resmi sendiri menolaknya, server Telegram praktis
  tidak pernah mengirim pq seperti itu. Bukan bug yang terpicu; dicatat
  sebagai divergensi antar-referensi.
- **L-2. SNTP hanya diagnostik.** `SntpClock` dipakai `DriveEngine.kt:2262`
  untuk selfCheck; offset awal sesi tidak pernah di-seed dari SNTP
  (BAB 9 menyebutnya tebakan awal). Mitigasi yang ada: resync sekali dari
  msg_id server pada paket pertama sesi resumed.
- **L-3. Korelasi pong berbasis liveness**, bukan `ping_id`
  (MtprotoClient tickLoop: `serverFrameSeq > pingBaselineFrameSeq`).
  Interval 60 s / timeout 15 s / `disconnect_delay=75` sesuai BAB 9.1.
- **L-4. `apiId <= 0` → langsung READY tanpa `initConnection`**
  (MtprotoClient.kt:333). Aman hanya bila `apiIdProvider` selalu > 0;
  pemanggil bot tidak terverifikasi pada putaran ini.
- **L-5. `TlReader.readString` lossy UTF-8** — byte asli string yang tidak
  valid UTF-8 hilang (U+FFFD), sesuai catatan BAB 7.5; berisiko hanya bila
  nilai itu dikirim balik.
- **L-6. Ping yang antri penuh dibuang diam-diam**: bila `trySend` gagal
  karena channel penuh, `lastPing` sudah diperbarui sehingga ping berikut
  baru 60 detik lagi (MtprotoClient tickLoop). Edge kecil.
- **L-7. `stop()` menutup `actorInbox`**; `invoke()` yang sedang melakukan
  suspending `send` dapat menerima `ClosedSendChannelException` mentah.

---

## Terverifikasi Benar (jangan dilaporkan ulang sebagai bug)

- **Constructor ID**: 181 konstanta TL dicek otomatis terhadap skema —
  0 salah. 62 yang namanya terpetakan langsung cocok semua. Empat yang
  "tidak ada di .tl" (`msg_container`, `gzip_packed`, `rpc_result`,
  `msg_resend_ans_req`) memang konstruktor implisit resmi.
- **Bare vs boxed vector**: `msgs_ack` boxed (`writeVector`) ✔,
  `future_salts.salts` bare ✔, `msg_resend_req` boxed ✔ — semuanya sesuai
  skema layer 237. (Master prompt 7.1.5 keliru menyebut `msgs_ack` bare;
  kodenya yang benar.)
- **Flag-bit ordering** di DriveTl/AuthTl cocok skema 237, termasuk
  `documentAttributeVideo` (video_start_ts bit4, video_codec bit5),
  `messageReplyHeader`, `messageFwdHeader`, urutan field
  `auth.authorization` & `account.password` (srp_B/srp_id gate flags.2).
- **Handshake**: cek nonce/hash constant-time untuk resPQ, DH params
  (ok *dan* fail), dh_gen_ok/retry/fail; validasi safe-prime Miller-Rabin
  40 ronde custom + tes `(p−1)/2`; syarat residu `g=2..7`; margin
  `g_a ≥ 2^1984`; `retry_id = authKeyAuxHash`; batas retry 5; timeout 30 s.
- **Record layer**: KDF2 slice `x=0/8` benar; verifikasi `msg_key`
  constant-time; padding dibatasi 12..1024 & total kelipatan 16; jendela
  replay (≥512 id, −300 s/+30 s); container ≤1020 pesan/≤1 MiB tanpa
  sarang; gzip ≤32 MiB & kedalaman ≤2.
- **Salt lifecycle**: `futureSalts.clear()` pada `new_session_created` dan
  `bad_server_salt` (klaim R5-01/R5-02 di laporan lama akurat secara
  kode); retry bad_msg dibatasi 3; `resendAllInflight` meng-RpcFailure
  request sisa (R5-04 akurat); generasi `initRpcFailureGen` mencegah
  multi-waiter hang (R5-08 akurat); guard migrasi `sourceDc != targetDc`
  (R5-10 akurat).
- **SRP-6a**: PBKDF2-HMAC-SHA512 via Bouncy Castle dengan byte biner
  (bukan `PBEKeySpec` char) ✔; validasi B/A/u/S ✔; zeroize artefak.
- **Jaringan**: penanganan transport error −404 (reset auth key sekali),
  −429/−444/−403 (backoff floor); port 443 untuk Test DC valid
  (TDLib ConnectionCreator memakai `{443, 80, 5222}`).
- **WriteGate** fail-closed untuk constructor tak dikenal di mode read-only.
- **Upload**: intent `prepared` dipersist sebelum kirim; slice 512 KiB;
  ambang `inputFileBig` 10 MiB; part size dibatasi `maxParts × 512 KiB`

## Dugaan Audit yang Gugur Setelah Verifikasi

Dicatat agar transparan: `pq ≥ 2^63` (lihat L-1), urutan field
`auth.authorization`, gate flags `account.password` srp_B/srp_id,
bit mapping `documentAttributeVideo`, urutan `messageReplyHeader`/
`messageFwdHeader`, `msgs_ack` bare-vs-boxed, dan port Test DC 443 —
semuanya semula dicurigai, semuanya ternyata benar terhadap skema/referensi.

## Penutup

Putaran ini tidak mengubah kode. Urutan perbaikan yang disarankan bila
diteruskan: (1) tulis test protokol inti & cabut klaim dokumen yang tidak
berdasar, (2) konsumsi CDN redirect, (3) pemulihan `RANDOM_ID_DUPLICATE`,
(4) hidupkan jalur media DC, (5) method BAB 7.2 yang masih absen sesuai
kebutuhan produk, (6) hubungkan codegen sungguhan ke build atau hapus
klaim BAB 7.4 dari prompt.
