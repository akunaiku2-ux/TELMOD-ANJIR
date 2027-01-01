# STAGE-03-AUDIT — Audit Pra-Perubahan Stage 3 (Interactive Messaging + Chat UI Overhaul)

> Ditulis sebelum edit implementasi apa pun (Phase 1 prompt Stage 3).
> Sumber: pembacaan kode hidup + `schemas/telegram.tl` layer 237 +
> referensi clean-room (mono-rs GPL-3.0, monogram GPL-3.0, TelegramAndroid
> GPL-2.0, TeleDrive Apache-2.0 — konsep saja, direktori referensi dihapus
> saat cleanup). `core.telegram.org` tidak di-fetch langsung di sesi audit
> Stage 2 (HTTP 403); verifikasi ctor/flags memakai schema ter-bundle yang
> persis di-ship aplikasi.

## Context-Recovery Quick-Start (5 baris)

1. Baca file ini → `STAGE-03-EVALUATION.md` (matriks S3-R01..R28) → `STAGE-TRACKER.md`.
2. Live base: main `630e6a0`, vc22/v1.0.21, tag `v1.0.21`; Stage 1+2 COMPLETE terverifikasi.
3. Root cause screenshot Stage 2 = **renderer saja** (data `is_outgoing` benar end-to-end; lihat §2).
4. Rencana: TL aditif → migrasi SQLite v3 (outbox/drafts/bot_commands/reply_keyboards) → write engine gated → UI overhaul total → tests → rilis vc23/v1.0.22.
5. Stages 4–5 tetap `NOT_STARTED`; nol Ghost Mode/Anti-Delete; nol kode GPL verbatim.

## 1. Baseline live

| Item | Nilai |
|---|---|
| Branch sesi (platform-locked) | `arena/685c4497-telmod-anjir` (prompt menamai `feat/chat-stage3-messaging-bots-full-ui` — deviasi dicatat di PR, isi identik) |
| Base | `630e6a0` (`main`, PR #31 owner) di atas merge audit Stage 2 `47fc942` |
| Versi live | vc22 / v1.0.21 (`app/build.gradle.kts:26-27`), README sel sinkron |
| Tag terakhir | `v1.0.21` |
| TL layer | **237** (`TlRuntime.kt:15`), `InvokeWithLayer(237, InitConnection(helpGetConfig))` (`MtprotoClient.kt:619`) |
| CI baseline | PR #30 run 53194373444 + 53195018302 success; main 53195716796 success; release 53196420095 success (APK 11317573 B) |
| Chat DB | file terpisah `vaultline-chat.db`, WAL, STRICT, schema v2 (`ChatStore.kt` `ChatSchema.VERSION = 2`), migrasi aditif `CREATE TABLE IF NOT EXISTS` + meta version |

## 2. Audit `is_outgoing` — ROOT CAUSE: renderer UI saja (TL ✔, SQLite ✔)

Rantai data diverifikasi utuh:

1. **TL parser ✔**: `message#7600b9d3 … out:flags.1?true …` (schema L126);
   `decodeMessage` (`ChatTl.kt:838`) `isOutgoing = (flags and (1 shl 1)) != 0`;
   short messages juga bit1 (L1441, L1469); service message L758 bit1.
2. **Model mapping ✔**: `ChatMessageFull.toRow()` menyalin `isOutgoing = isOutgoing`
   (`ChatModels.kt:151`).
3. **SQLite ✔**: kolom `is_outgoing` posisi offset 30 di `messageColumns`
   (`ChatStore.kt:895`), bind index 32 (`ChatStore.kt:830`), baca `offset+30`
   (`ChatStore.kt:876`) — ketiganya konsisten; round-trip Stage 2 tidak pernah
   mengeluhkan kolom ini.
4. **Renderer ✘ (satu-satunya penyebab)** — `ChatViewerScreen.kt`:
   - Warna outgoing = `surfaceContainerHigh` (L959-960), bukan `primaryContainer`;
     incoming = `surfaceContainerLow` — dua abu-abu mirip → "nol separasi".
     `primaryContainer` justru dipakai untuk state highlight (L958).
   - Lebar bubble `widthIn(max = 440.dp)` tetap (L954) — lebih lebar dari layar
     ponsel (~360dp) sehingga `Arrangement.End` (L942) tak terlihat: kartu
     tampak full-width semua (defect screenshot #1).
   - Nama pengirim tampil di SEMUA bubble incoming termasuk DM (L972) — defect #4.
   - `chatDateLabel(row.date)` full date di dalam bubble (L1165) — defect #3.
   - Tidak ada grouping/tail geometry; gap seragam — defect #5.
   - Avatar fallback mengambil karakter pertama nama → `.` untuk `...` — defect #7.

**Kesimpulan:** tidak perlu backfill data Stage 2 — data historis sudah benar;
cukup perbaiki renderer. Test regresi Stage 3 mengunci rantai TL→SQLite→row
untuk `out=true` agar tidak regresi.

## 3. Inventaris TL Stage 3: EXISTS vs MUST ADD (semua diverifikasi ke schema)

EXISTS (terverifikasi, dipakai ulang): `messages.forwardMessages`
(`ApiTl.kt:839`, flags bit11 `drop_author`; perlu tambah bit12
`drop_media_captions` + `top_msg_id`/`reply_to` opsional),
`messages.deleteMessages` (ApiTl L912), `channels.deleteMessages` (L749),
`messages.editMessage` (L1013, flags sesuai schema `b106e66c`),
`users.getFullUser` (L940), `messages.getDiscussionMessage` (`ChatTl.kt:142`),
`messages.getReplies` (Stage 2 audit), decoder `message` penuh termasuk
`reactions` (bit20), `reply_markup`→`keyboardRows` (bit6, L842), `groupedId`
(bit17), `edit_date` (bit15), `pinned` (bit24), `views`/`replies` (bit10/bit23).

MUST ADD (encoder hand-written pola `ChatTlFunctions`/`ApiFunctions` + konstanta, ctor dari schema):
`messages.sendMessage#fef48f62` (flags: no_webpage.1 silent.5 clear_draft.7
reply_to.0 reply_markup.2 entities.3; field `peer reply_to message random_id`),
`inputReplyToMessage#75c1ad70` (reply_to_msg_id, top_msg_id.0) — dipakai untuk
reply + kirim ke topik forum,
`messages.updatePinnedMessage#d2aaf7ec` (silent.0 unpin.1 pm_oneside.2),
`messages.toggleDialogPin#a731e257` (pinned.0, peer InputDialogPeer),
`messages.readHistory#e306d3a`, `channels.readHistory#cc104937`,
`messages.readMentions#36e5bf4d` (top_msg_id.0), `messages.readReactions#9ec44f93`,
`messages.readMessageContents#36a73f77`,
`messages.setTyping#58943ee2` (top_msg_id.0, action SendMessageAction;
ctor aksi: `sendMessageTypingAction#16bf744e`, `sendMessageCancelAction#fd5ec8f5`),
`messages.sendReaction#d30d78d4` (big.1 add_to_recent.2, reaction Vector),
`messages.getAvailableReactions#18dea0ac`,
`messages.sendVote#10ea6184` (options Vector<bytes>),
`messages.getPollResults#eda3e33b` (poll_hash),
`messages.getBotCallbackAnswer#9342ca07` (data.0 bytes).
Decoder baru: `updateShortSentMessage#9015e101` (out.1 id pts pts_count date
media.9 entities.7 — envelope Updates),
`updateMessageID#4e90bfd6` (id + random_id — pasangan outbox),
`messages.botCallbackAnswer#36585ea4` (message.0 alert.1 url.2 cache_time),
`reactionEmoji#1b2286b8`/`reactionCustomEmoji#8935fc73` (encode),
`poll#966e2dbf` + `pollAnswer#4b7d786a` + `messageMediaPoll#773f4e66`
(decode media poll untuk render + vote),
markup: `replyKeyboardMarkup#85dd99d1`, `replyInlineMarkup#b2b15770`,
`replyKeyboardHide#a03e5b85`, `replyKeyboardForceReply#86b40b08`,
`keyboardButton#2f67a72f` (text + type ButtonType: `buttonTypeDefault`,
`buttonTypeRequestPhone/GeoLocation/Poll/Peer`, `buttonTypeSimpleWebView`),
`inlineButtonTypeUrl#eca4f8d4`, `inlineButtonTypeCallback#2955bc38` (data bytes),
`inlineButtonTypeWebView#3bcab5b4`, `inlineButtonTypeGame/Buy` (unsupported jujur),
`botInfo#4d8a0299` commands (decode dari `users.getFullUser` → `users.UserFull`
`full_user` + `bot_info`).

Dispatch delete/read: CHANNEL (broadcast/megagroup) → `channels.*`;
USER/CHAT(basic) → `messages.*` — pola engine Stage 2 `channelIdOrNull`
diperluas ke helper `isChannelPeer`.

## 4. Rencana migrasi SQLite (v2 → v3, forward-only, aditif)

`ChatSchema.VERSION` 2→3; tambah `CREATE TABLE IF NOT EXISTS` di daftar yang
sama (dijalankan tiap init) — tabel lama disentuh nol. Empat tabel baru persis
prompt S3-R09: `chat_outbox` (PK komposit account_id+local_id, UNIQUE
account_id+random_id), `chat_drafts` (PK account+peer+topic), `chat_bot_commands`
(PK account+bot+command), `chat_reply_keyboards` (PK account+peer+msg).
`migrateV2ColumnsAndFts` berjalan seperti biasa (rebuild FTS saat versi berubah
— perilaku Stage 2, mengisi ulang dari `chat_messages`).

Outbox engine (`core/chat`): enqueue PENDING + optimistic row lokal
(`local_id` negatif agar tak tabrakan msgId server; ditandai `is_outgoing=1`
di cache render terpisah — lihat §6), dispatch FIFO per peer, gate check
sebelum RPC, rekonsiliasi `updateShortSentMessage` (id server langsung) dan
`updateMessageID`+`updateNewMessage` (dedup via random_id→server id mapping di
tabel outbox; pesan server masuk `chat_messages` normal, baris outbox ditandai
SENT lalu dibersihkan dari antrean tampil). Stuck SENDING → PENDING saat engine
start dengan random_id sama. FLOOD_WAIT/SLOWMODE_WAIT → `retry_after_epoch_ms`.

## 5. Multi-account audit

Registry hidup: `core/db/AccountsRegistry.kt` (`listAccounts(): List<AccountSummary>`),
`core/engine/AccountEngineManager.kt` (`switchAccount`), `VaultlineApp.switchAccount`
(`VaultlineApp.kt:182`) sudah menggerakkan Beranda via `VaultlineRoot`
(`accounts`, `activeAccountId`, `onSwitchAccount`, `onAddAccount` di
`MainActivity.kt:365-388`). Jalur chat VM sudah bereaksi: `transitionChatAccount`
(`VaultlineViewModel.kt:1776`) menutup engine lama (wipe akun lama bila ganti
akun) dan membuat engine baru per `account_id`; semua query chat ter-scope
`account_id` pertama di PK. Stage 3 menambahkan: sheet switcher di Chat
(meneruskan callback yang sama), outbox/draft dispatch terikat `accountIdProvider`
yang sama (batal otomatis saat transisi karena engine lama di-close; SENDING
reset saat engine akun tujuan start), unread badge per akun dari
`store.totalUnread(accountId)`.

## 6. Inventaris UI yang di-overhaul (semua layar chat)

| Layar/komponen | File | Pekerjaan |
|---|---|---|
| Chat room header + pinned bar + typing row | `ChatViewerScreen.kt` | header existing dipertahankan; tambah pinned strip, typing pill, slim YTM bar (slot dari MainActivity) |
| Bubble pesan | `ChatViewerScreen.kt` (~L925-1200) | directional wrap, grouping/tail corners, HH.mm inline + status/outbox icons, sender-name rules DM vs grup, avatar fallback ikon, reply quote strip, save chip hanya media, reactions row, poll render, inline keyboard, channel comment footer |
| Album mosaic | `ChatViewerScreen.kt` buildDisplayItems | pertahankan grouping; timestamp pill tunggal |
| Composer (BARU) | `ChatViewerScreen.kt` bawah | text field multi-line, Aa formatting strip, reply/edit preview, bot `/` button+popup suggestions, reply-keyboard tray toggle, send (long-press silent/no-preview), locked gate bar 1-tap, drafts persist |
| Gestures/overlay | `ChatViewerScreen.kt` | swipe-to-reply (edge exclusion ≥28dp), long-press menu + quick reactions, double-tap reaction, multi-select top bar, sticky date pill, scroll-bottom FAB |
| Dialog list | `ChatScreen.kt` (1358 baris) | row 64–68dp, avatar 44dp + badging, draft preview, smart time tnum, unread/mention badges, capsule tabs + unread counts, archive row |
| Topics list | `ChatViewerScreen.kt` topics mode | rapikan sentuhan ringan (sudah ada) |
| Comment thread | discussion open (`openChatDiscussion`) | pakai room yang sama dengan context channel |
| Search (in-chat + global) | viewer search + ChatScreen search | pertahankan FTS; styling selaras |
| Forward picker (BARU sheet) | `ChatViewerScreen.kt`/`ChatScreen.kt` | pilih dialog tujuan + switch Tanpa kutipan / Hapus caption |
| Account switcher (BARU sheet) | `ChatScreen.kt` header | daftar akun + unread + gate chips + Tambah Akun |
| Reaction picker (BARU sheet) | viewer | quick bar + sheet emoji dari getAvailableReactions (fallback set aman) |
| Auto-Save rules / Diagnostics | existing screens | dirapikan seperlunya, perilaku sama |
| Dock 5-tab | `MainActivity.kt:821` bottomBar | sembunyikan saat `chatOpenPeerKey != null`; mini-player diganti slim top bar di room |
| Mini-player | `DockedMusicMiniPlayer` | di room: slim bar (title, play/pause, X, progress hairline, tap expand) |

## 7. Enforcement `ChatWriteGate` (lapis core/chat, bukan UI saja)

Transport sudah fail-closed: `MtprotoClient.invoke` menolak WRITE di scope
CHAT saat `chatLocked` (`ScopedWriteGate`); ctor baru Stage 3 default ke
klasifikasi WRITE. Lapis `core/chat` menambah cek eksplisit sebelum RPC di
`ChatWriteService`/`ChatOutboxEngine` (`bridge.isChatWriteUnlocked()` baru —
bridge VM = `!chatWriteLocked`; forward ke Drive tetap wajib keduanya via
jalur Stage 2 yang sudah ada). Save lokal Mode-1, Favorites lokal, dan
pembacaan offline tidak pernah tersentuh gate.

## 8. Risiko & batas jujur sesi ini

- Sandbox tanpa Java/Gradle/Android SDK: compile/lint hanya bisa via CI
  GitHub Actions (iterasi PR). Tidak ada emulator → screenshot tests tidak
  tersedia; geometri UI dibuktikan dengan helper murni + unit test logika
  (alignment/grouping/HH.mm/entity builder) dan dinyatakan jujur di evaluasi.
- UI overhaul adalah perubahan besar pada file 1873 baris: refokus pada
  komponen bubble/composer baru sebagai blok terpisah di file yang sama agar
  diff terisolasi dan compile-risk rendah.
- Bot full support dibatasi perilaku nyata: callback answer (toast/alert/url),
  URL confirm anti-phishing, tombol takdidukung diberi catatan jujur
  (payment/game/webview non-URL), reply keyboard render penuh.
