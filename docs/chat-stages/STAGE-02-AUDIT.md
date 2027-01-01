# STAGE-02-AUDIT — Inventaris & Rencana Pra-Implementasi Stage 2

> Ditulis sebelum edit implementasi apa pun (S2-R07). Base: `main@80a7aa4`
> (Stage 1 COMPLETE + penutup tracker), versionCode 19 / versionName 1.0.18.
> Branch sesi: `arena/685c4497-telmod-anjir` (prompt menamai
> `feat/chat-stage2-sync-reader-and-save`; nama branch platform terkunci —
> deviasi dicatat jujur di PR). PR terbuka lain saat audit: #23 (SVG pastel
> milik pemilik repo — tidak disentuh).

## 1. Verifikasi Stage 1 (S2-R01)

- `STAGE-TRACKER.md`: Stage 1 `COMPLETE` (bukti PR #20 `fa1ebc1`, CI hijau,
  APK v1.0.18 terverifikasi SHA-256 sidecar, PR penutup #22 `80a7aa4`).
- Kode hidup terverifikasi: 5 tab `Beranda · Chat · Berkas · Musik · Alat`
  (`ROOT_TAB_DESTINATIONS` + `TopTabSpec`), Berkas `[Folder | Galeri]`,
  gerbang terpisah `DriveWriteGate`/`ChatWriteGate` fail-closed.

## 2. Inventaris TL Layer 237 (Layer 237, file `core/tl/.../ApiTl.kt` kecuali disebut lain)

### EXISTS (dipakai ulang apa adanya)

| Item | Lokasi |
| --- | --- |
| `updates.getState`, `updates.getDifference` (+flags ptsLimit/total/qts) | `ApiFunctions` ApiTl:1053-1071 |
| `updates.getChannelDifference` (+filter empty) | `ApiFunctions.updatesGetChannelDifference` ApiTl:921 |
| `TlUpdatesState` decode, `TlUpdatesDifference` envelope (empty/tooLong/slice header + trailing state) | ApiTl:310-410; `UpdatesRecovery` (langkah Done/Continue/Resync) |
| `updatesTooLong#e317af7e`, `updates.state#a56c2a3e`, difference ctors | ApiTl:106-111 |
| `messages.getDialogs` serializer (folder/excludePinned/offset) | `ApiFunctions.messagesGetDialogs` ApiTl:853 |
| `messages.getHistory`, `messages.getMessages`, `messages.search` serializer | ApiTl:886, 965, 975 |
| `messages.forwardMessages` dengan **dropAuthor bit 11** | ApiTl:839 |
| `channels.getMessages` serializer | ApiTl:740 |
| `InputPeer`/`InputChannel`/`InputUser` sealed classes | ApiTl:167+ |
| Decoder scan-based: channels, dialogs page, documents, messages (id/date/text/document), short messages, updates message-id extraction | `DriveTlDecoder` DriveTl.kt |
| `decodeDocument` → `TgDocumentInfo` (fileReference, accessHash, dc, mime, size, attrs) | DriveTl:474 |
| `TlStructuralSkipper` (skipper struktural untuk ctor tak dikenal) | TlStructuralSkipper.kt |
| `recoverUpdates` (getState+getDifference drain, single-flight di DriveEngine) | TelegramOperations:142, DriveEngine:535 |

### MUST ADD (aditif, Stage 2)

| Item | Rencana |
| --- | --- |
| Konstanta: searchGlobal `0xec3aad6c`, getDialogFilters `0x647d6a2a`, getPinnedDialogs `0x5711e06a`, getForumTopics `0xb0be5366`, getDiscussionMessage `0x41f43e69`, updateDeleteMessages `0xa20db9c4`, updateDeleteChannelMessages `0x578d0523`, updateReadHistoryInbox `0x9c974a3f`, updateChannelTooLong `0x6eab40b0`, message `0x38165c02`, messageEmpty `0x46d8f848`, channelDifference ctors | File baru `ChatTl.kt` (core/tl), konstanta + serializer `ApiFunctions` tambahan tanpa mengubah yang lama |
| Decoder penuh: `message` (peer/from/grouped/reply/fwd/media/entities/reactions/markup/views/edit/ttl), `dialog`, `user`, `chat`/`channel`, `forumTopic`, `dialogFilter(s)`, `messages.channelMessages`/`forumTopics`/`discussionMessage` envelopes | `ChatTl.kt` — decode defensif per item (gagal satu item → skip item itu, sinkron tidak crash) |
| Decoder update: envelope `updateShort`/`updatesCombined`/`updates`/`updateShortMessage`/`updateShortChatMessage` + elemen `updateNewMessage/NewChannelMessage/Edit*/Delete*/ReadHistoryInbox/ChannelTooLong`, perbedaan penuh (vektor updates+pesan+user+chat+state) | `ChatTl.kt`; `TlUpdatesDifference` lama tetap untuk jalur recovery DriveEngine yang ada |

Catatan jujur: decoder lama `TlUpdatesDifference` sengaja menyimpan
`rawTail` (segmentasi vektor butuh field table codegen yang ditunda di
repo). Stage 2 menambah decode vektor penuh di file baru tanpa mengubah
perilaku jalur lama tersebut.

## 3. Hook update tak-terjadwal (mtproto/client)

- `Output.Update` sudah ada di `MtprotoSession` dan diteruskan
  `MtprotoDcConnection` ke callback `onUpdate: (ByteArray) -> Unit`
  (MtprotoClient:119, 540); pool meneruskannya (MtprotoClient:807, 931).
- Konsumen saat ini: `DriveEngine` (login-token QR + `updatesTooLong`
  recovery) — DriveEngine:494.
- **Rencana aditif minimal**: `DriveEngine` menambah daftar listener chat
  (`addChatUpdateListener`) yang dipanggil dari `onUpdate` yang sama
  (di samping handler existing, tanpa mengubah semantiknya). `core/chat`
  menerima frame mentah lewat `ChatBridge` yang diimplementasikan app.

## 4. Isolasi database (core/db / core/chat)

- Katalog cloud existing (`VaultDatabase` + `Migrations.kt`) **tidak
  disentuh** schema-nya. `core/chat` adalah modul Gradle baru dengan
  **file DB sendiri** (`vaultline-chat.db`, driver `androidx.sqlite`
  sama seperti `core/db`, WAL, `STRICT` tables, FTS5 `trigram`).
- Semua tabel chat memakai `account_id` (bigint userId) sebagai kunci
  scoping pertama; `access_hash` hanya hidup di baris milik akunnya.
  Logout = `DELETE WHERE account_id = ?` + cancel job sinkron akun itu.
- Modul mengikuti konvensi `core/client` (kotlin-jvm, JVM 11, JDK 21
  toolchain via foojay), dependensi: `:core:tl`, `:core:model`,
  `androidx.sqlite`, coroutines, serialization-json; test memakai
  `sqlite-bundled` seperti `core/db`.

## 5. Kontrak LoopbackRangeServer & viewer

- Jalur buka berkas existing: `DriveEngine.buildRangeReader` →
  `LoopbackRangeServer` dengan `RangeReader` berbasis parts
  (`tgDocId`+`tgAccessHash`+`tgDcId`+`plainSize`+`file_ref_blob`).
  Pengambilan byte memakai lokasi dokumen, bukan peer — karena itu
  referensi chat yang disimpan sebagai `FileItem` + satu `FilePartRecord`
  (partNo 0) + `file_ref_blob` dapat diputar/dilihat viewer existing
  tanpa jalur baru.
- `VaultDatabase.insertActiveFileWithParts` + `updatePartMetadata`
  (file_ref_blob) adalah API yang akan dipakai Save mode-1.
- Foto (bukan dokumen) tidak punya lokasi dokumen; metadata foto disimpan
  sebagai referensi katalog dan pembukaan mengikuti jalur error jujur
  existing bila fetcher menolak — tidak dibuatkan jalur unduhan palsu.

## 6. Pemetaan Save to Vaultline (S2-R15/R16)

- **Mode 1 — Indeks Lokal (default)**: nol byte jaringan. `FileItem`
  deterministik-id dari `(account_id, peer_key, msg_id, doc_id)` →
  idempotent/dedup; `FilePartRecord(channelId=peer_id, messageId=msg_id,
  tgDocId, tgAccessHash, tgDcId, plainSize)` + `file_ref_blob=document
  file_reference`; `chat_messages.saved_to_vaultline_ref` = file id.
  Berfungsi saat kedua gerbang LOCKED.
- **Mode 2 — Forward `drop_author`**: hanya lewat
  `ApiFunctions.messagesForwardMessages(dropAuthor=true)` yang sudah ada;
  wajib `ScopedWriteGateState.driveLocked == false` (Chat-only ditolak
  fail-closed — dibuktikan test). Hasil forward diindeks seperti Mode 1
  dengan peer = channel penyimpanan tujuan.
- **Auto-Save**: rules per `(account_id, peer_key)`; evaluasi setiap pesan
  media baru selesai sinkron; mode default `LOCAL_INDEX_ONLY`;
  `FORWARD_IF_DRIVE_UNLOCKED` me-recek DriveWriteGate **saat runtime
  setiap save** dan menolak diam-diam (tetap indeks lokal tidak dibuat —
  mode forward yang menolak tidak diam-diam berubah jadi indeks lokal).

## 7. Baseline

- Base `80a7aa4` (main), vc19/1.0.18. CI main hijau terakhir terverifikasi
  pada Stage 1 (dispatch 53172665734 di `fa1ebc1`; checks PR #22 hijau).
- Referensi luar (hanya dipelajari konseptual, di `/tmp/vaultline-chat-s2-refs/`,
  dihapus saat penutupan): mono-rs GPL-3.0 (bounded gap buffer + update
  journal/settlement), monogram GPL-3.0 (`network/bridge` decoupling),
  forkgram GPL-2.0 (LICENSE terverifikasi di baris pertama tiap klon).
  Nol kode verbatim masuk repo.
