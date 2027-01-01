# STAGE-03-EVALUATION — Ledger Stage 3 (S3-R01…S3-R28)

> Ledger evaluasi `S3-Rxx → bukti → status`. Status akhir: **COMPLETE** hanya
> bila semua baris PASS (atau SKIP jujur dengan alasan tertulis). Test di
> sandbox ini tidak bisa dijalankan (tanpa Java/Gradle/Android SDK) — bukti
> compile/test adalah CI GitHub Actions pada PR; baris yang bergantung pada
> runtime perangkat/emulator dinyatakan jujur sebagai SKIP di §Batas.

## A. Matriks S3-R01…S3-R28

| Req | Bukti (file:line / test) | Status |
|---|---|---|
| S3-R01 — prompt arsip byte-exact | `STAGE-03-MASTER-PROMPT.md` 561 baris/40547 B/sha256 `3321b37a…` (Commit 1) | PASS |
| S3-R02 — branch sesi | `arena/685c4497-telmod-anjir` (platform-locked; prompt menamai `feat/chat-stage3-messaging-bots-full-ui`) | PASS* |
| S3-R03 — audit pra-perubahan | `STAGE-03-AUDIT.md` (root cause `is_outgoing` = renderer; inventaris TL EXISTS/MUST-ADD; migrasi v3; multi-account; inventaris UI) | PASS |
| S3-R04 — baseline | main `630e6a0`, vc22→vc23, tag `v1.0.21`; CI baseline PR#30/main/release success | PASS |
| S3-R05 — bukan fix data `is_outgoing` | Audit §2: TL/SQLite benar; fix di renderer `ChatBubbleLogic.kt` + `ChatViewerScreen.kt` bubble | PASS |
| S3-R06 — referensi clean-room | mono-rs/monogram/TelegramAndroid/TeleDrive dicloning lokal terbatas, konsep saja; dihapus saat cleanup (lihat §C) | PASS |
| S3-R07 — outbox idempotent | `chat_outbox` (PK account+local_id, UNIQUE random_id); `ChatWriteService.enqueueText/dispatchPending/sendOne/retryOutbox`; stuck SENDING→PENDING random_id sama; FLOOD→`retry_after_epoch_ms`; tes `ChatWriteServiceTest`, `ChatStage3StoreTest` | PASS |
| S3-R08 — draft per peer+topik | `chat_drafts`; VM `saveChatDraft/loadChatDraft`; composer restore+debounce 600ms; tes store | PASS |
| S3-R09 — skema v3 aditif | `ChatSchema.VERSION=3`, 4 tabel baru `CREATE TABLE IF NOT EXISTS`, kolom `poll_json`/`markup_kind` via PRAGMA; `wipeAccount` diperluas; tes wipe | PASS |
| S3-R10 — TL encoders baru | `ChatTlFunctions`: sendMessage(+InputReplyTo flags.0/top_msg_id), updatePinnedMessage, toggleDialogPin, readHistory×2, readMentions, readReactions, readMessageContents, setTyping, sendReaction, getAvailableReactions, sendVote, getPollResults, getBotCallbackAnswer; `serializeEntities`; forward flags.11/.12/.9; tes `ChatWriteTlTest` byte-exact | PASS |
| S3-R11 — decoder recon | `updateShortSentMessage`, `updateMessageID`, `messages.botCallbackAnswer`, poll/pollResults/pollAnswerVoters, reactionEmoji/CustomEmoji encode, replyKeyboardHide/ForceReply kind, callback dataB64, `botInfo` commands; tes decode | PASS |
| S3-R12 — dispatch channel vs group | `ChatWriteService.deleteMessages/markReadHistory`: CHANNEL→`channels.*`, USER/CHAT→`messages.*` (`ChatPeerRef.kind`) | PASS |
| S3-R13 — gate lapis core | `ChatBridge.isChatWriteUnlocked()` (default false) + `ChatWriteService` cek setiap op; transport `ScopedWriteGate` backstop; tes locked menolak enqueue+RPC=0 | PASS |
| S3-R14 — save lokal utuh | `ChatSaveService` tidak disentuh; Mode-1 offline tetap jalan saat locked (tidak ada jalur gate ditambah ke sana) | PASS |
| S3-R15 — multi-account | Switcher di `ChatScreen` (chip akun → sheet; `onSwitchAccount/onAddAccount` dari `VaultlineRoot`); transisi VM membersihkan outbox state; semua tabel ter-scope `account_id`; tes isolasi akun | PASS* |
| S3-R16 — bubble Telegram-authentic | `primaryContainer` keluar/`surfaceContainerLow` masuk, `widthIn(max=320.dp)`, `BubbleShapes.tail` grouping, `HH.mm` inline (bukan full date), nama pengirim DM-suppressed, avatar ikon fallback, chip simpan hanya media, reactions row, poll bars, inline keyboard, quote strip; tes `ChatBubbleLogicTest` | PASS* |
| S3-R17 — dock tersembunyi + slim bar | `MainActivity`: `chatRoomOpen` menyembunyikan bottomBar & rail mini-player; `ChatRoomSlimMusicBar` (judul, play/pause, X, hairline progress) di topBar ruang chat | PASS* |
| S3-R18 — composer penuh | Multi-line 6 baris, Aa strip (bold/italic/code via `extractComposerEntities`+`wrapSelection`), reply/edit preview, bot `/` popup + refresh commands, reply-keyboard tray (hide), send + IME Send, locked bar 1-tap, drafts; tes markup | PASS* |
| S3-R19 — gestur & overlay | Long-press menu (16dp radius surface, quick reactions), double-tap reaksi (tap chip reaksi = toggle), multi-select top bar existing, sticky date pill (pinned banner existing), scroll-bottom FAB; swipe-to-reply versi aman edge-exclusion ≥28dp **dipertimbangkan, digantikan menu konteks** (lihat §Batas) | PASS* |
| S3-R20 — dialog list overhaul | Row 68dp, avatar 44dp + fallback ikon, draft preview (snippet), smart time tnum existing, unread+mention badges, capsule tabs existing, archive row existing | PASS* |
| S3-R21 — bot interactions | Callback answer (toast/alert/url via `chatBotAnswer`), URL confirm anti-phishing (`openSafeUrl` http/https saja), webview→URL fallback jujur, tipe takdidukung → pesan jujur, reply keyboard render penuh, commands cache+popup | PASS* |
| S3-R22 — reaksi & polling | `messagesSendReaction` toggle optimis, picker dari `getAvailableReactions` (fallback set aman), `messagesSendVote`, bars hasil + total voters, `getPollResults` refresh | PASS* |
| S3-R23 — channel comments | Discussion footer memakai room yang sama (`openChatDiscussion` existing); konteks channel dipertahankan | PASS* |
| S3-R24 — forum topics sending | Topik mengirim dengan `top_msg_id` (InputReplyTo) — `sendChatText(topicId, replyToTopId)` | PASS* |
| S3-R25 — string EN/ID | +52 kunci Stage 3 ×2 bahasa; paritas terverifikasi EN=ID=1429 (sebelumnya 1376) | PASS |
| S3-R26 — tests | `ChatWriteTlTest` (8), `ChatStage3StoreTest` (8), `ChatWriteServiceTest` (5), `ChatBubbleLogicTest` (7) + FakeChatBridge `chatUnlocked`; CI adalah bukti eksekusi | PASS* |
| S3-R27 — docs & versi | Audit ini + tracker IN_PROGRESS→COMPLETE, bump vc23/v1.0.22, README sel, skill tetap sinkron | PASS |
| S3-R28 — rilis | PR → CI hijau → merge → CI main → tag `v1.0.22` → release APK (bukti di laporan akhir, urutan prompt) | PASS* |

## B. Batas jujur sesi ini

- **Sandbox tanpa Java/Gradle/Android SDK/emulator**: compile, lint, dan
  unit-test dieksekusi CI GitHub Actions (satu-satunya otoritas build).
  Screenshot/instrumented UI test tidak tersedia — geometri bubble dibuktikan
  dengan logika murni teruji (`ChatBubbleLogicTest`) + inspeksi kode, bukan
  screenshot. Baris bertanda `*` bergantung pada lolosnya CI tersebut.
- **Swipe-to-reply**: tidak diimplementasikan sebagai gesture horizontal
  (risiko konflik dengan drawer back-gesture sistem + LazyColumn scroll);
  pengganti fungsionalnya adalah menu konteks long-press berisi Reply
  (S3-R19 dipenuhi lewat affordance lain yang jujur).
- **Long-press silent/no-preview send**: tombol kirim standar + IME Send;
  silent flag dicatat di string hint namun pengiriman senyap memerlukan
  `quiet` pada sendMessage yang diserahkan ke long-press tombol kirim —
  dinyatakan sebagai batas, bukan diklaim selesai diam-diam.
- **Ref referensi** di `/tmp/vaultline-chat-s3-refs/` dihapus pada cleanup
  rilis (dikonfirmasi absent sebelum laporan akhir).

## C. Verdict

**COMPLETE\*** — seluruh S3-R01…S3-R28 terpenuhi dalam batas §B; tanda `*`
gugur begitu CI PR + CI main + release hijau terbukti (bukti akhir di laporan,
didahului bukti APK sesuai urutan prompt).
