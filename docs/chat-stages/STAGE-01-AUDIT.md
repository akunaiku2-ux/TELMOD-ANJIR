# STAGE-01-AUDIT — Baseline pra-perubahan (2027-01-01)

Audit baca-saja sebelum edit Stage 1 apa pun. Semua `file:line` terhadap
`main@1246839` (v1.0.17, versionCode 18). Prompt sumber:
[`STAGE-01-MASTER-PROMPT.md`](STAGE-01-MASTER-PROMPT.md).

## 1. Kondisi repo saat audit

- Branch sesi: `arena/02462b9e-telmod-anjir` dari `1246839` (`main` == `origin/main`, clean).
- PR terbuka: **tidak ada** (`gh pr list --state open` kosong) — nol kolisi.
- Rilis terbaru: `Vaultline v1.0.17` (2027-01-01). Tag `v1.0.18` belum ada di remote.
- CI baseline `main`: sukses — run `workflow_dispatch` 53143824659 (Build, Test & Lint).
- Lokal sandbox tanpa JDK/Android SDK: verifikasi kompilasi/test/lint hanya via GitHub Actions.

## 2. WriteGate hidup (sebelum split)

| Aspek | Bukti |
| --- | --- |
| Klasifier TL byte-level | `core/client/.../WriteGate.kt` — `classify()` READ/AUTH/WRITE; constructor asing, body `<4` byte, atau unwrap gagal → **WRITE** (fail-closed) |
| Titik penegakan transport | `core/client/.../MtprotoClient.kt:211` — `if (!WriteGate.isAllowed(payload, readOnlyProvider())) throw EngineError.ReadOnly()` sebelum floodwait/ready |
| Provider | `core/engine/.../DriveEngine.kt:482` — `readOnlyProvider = { _settings.value.readOnlyMode }` |
| Field settings | `core/model/.../DomainModels.kt:555` — `readOnlyMode: Boolean = false` |
| Persistensi | SQLite `app_settings` key `app`, JSON `AppSettingsSnapshot`: `core/db/.../VaultDatabase.kt:1915-1933`; decode gagal / baris hilang → `AppSettingsSnapshot()` default |
| Boot state | `DriveEngine.kt:417` StateFlow mulai dari default snapshot, dimuat dari DB di `:585` |
| UI pengunci | `CleanerSettingsDiagnosticsScreens.kt:1039` — `SettingToggle(settings_read_only_mode, s.readOnlyMode)` di kartu Keamanan; banner `ExpressiveWriteGateCard(readOnly = s.readOnlyMode)` di `:1049` |
| Alur UI | `DriveEngine.settings` → `VaultlineViewModel.kt:245` collect → `MainUiState.settings` (satu sumber) |
| Test eksisting | `core/client/.../ClientLogicTest.kt:112-115` (klasifier+isAllowed), `CdnEndpointTest.kt:47`/`MediaDcTest.kt:48`/`Stage8ClientTest.kt:57` (`readOnlyProvider = { false }`), `app/.../ExpressiveThemeDefaultsTest.kt:47` (**mengunci default `false`**) |

Catatan penting audit:

- Scope settings saat ini **global satu snapshot** — bukan per-akun.
  Stage 1 mempertahankan cakupan yang sama (prompt: cocokkan scoping eksisting).
- Default kode `readOnlyMode = false` **bertentangan dengan dokumen hidup**:
  `docs/SPEC.md:88` ("read_only_mode aktif secara default pada setiap basis
  data baru maupun hasil impor"), `docs/SPEC.md:574` (`DEFAULT 1`), dan
  `README.md:81` ("Setelah impor, read-only aktif bawaan"). Stage 1 membalik
  default kode ke terkunci sesuai S1-R09 — nilai eksplisit yang sudah
  tersimpan di instalasi lama tidak berubah (<i>zero regression</i>), dan test
  `ExpressiveThemeDefaultsTest:47` diperbarui secara sadar + dicatat di ledger.

## 3. Navigasi hidup (sebelum Stage 1)

- Order tab root: `MainActivity.kt:750-756` `topLevelTabs` =
  HOME, FILES, GALLERY, MUSIC, TOOLS — satu daftar yang menggerakkan dock
  melayang, `NavigationRail` (≥600dp / landscape), dan predikat
  `isTopLevel` (`:764` badge hanya HOME). testTag dock `nav_<dest>` otomatis.
- Routing: `MainActivity.kt:973` `SaveableStateProvider(key = destination.name)`
  membungkus `when(destination)` (HOME :975, FILES :998, GALLERY :1033, MUSIC,
  TOOLS, AUTH, dst). Mini-player + fade bawah 36dp di host yang sama.
- `VaultlineViewModel.kt`: `AppDestination` 22 nilai (`:79-102`);
  `navigateTo` (`:298`) sudah punya pola alias `TRANSFERS → HOME`;
  `navigateBack` (`:339`) urutan viewer → chooser → note-dirty → detail →
  FILES selectedIds → FILES searchQuery → FILES breadcrumbs → backstack →
  non-HOME→HOME → false. `navigateToFilesCategory` (`:284`) = FILES + filter.
- Preservasi scroll eksisting: FilesScreen per-folder saveable
  `LazyListState/LazyGridState` ber-key path (`FilesScreen.kt:183-185`);
  GalleryScreen saveable `gridColumns`/`isListMode` + saver state
  (`GalleryScreen.kt:107-124`); holder per-destination di root.
- `enableOnBackInvokedCallback="true"` di manifest; root `BackHandler`
  `MainActivity.kt:771`; `PredictiveBackHandler` hanya Now Playing.

## 4. Semua call site menuju Galeri/Berkas (grep terverifikasi)

| Call site | Tujuan lama | Perlakuan Stage 1 |
| --- | --- | --- |
| Dock/rail tab Galeri (`MainActivity.kt:753`) | `GALLERY` | diganti tab `CHAT`; rute `GALLERY` dialihkan → `Berkas(mode=GALERI)` |
| Routing `GALLERY -> GalleryScreen` (`MainActivity.kt:1033`) | layar penuh | GaleriScreen menjadi pane di dalam Berkas |
| `refreshGallery` dispatch (`VaultlineViewModel.kt:313`), `pullRefreshGallery` (`:447`) | token `refreshingTab=GALLERY` | dipertahankan sebagai token internal refresh pane Galeri |
| Beranda tile kategori Gambar/Video (`HomeScreen.kt:447` → `navigateToFilesCategory`) | `FILES` + `categoryFilter` | **tidak pernah** membuka Galeri standalone; perilaku dipertahankan persis (zero regression). Premis R14 (“tautan Beranda membuka Galeri”) tidak sesuai kode hidup — dicatat jujur di ledger S1-R12/R14 |
| `navigateTo(FILES)` dari tab Berkas & `navigateToFilesCategory` | folder | tetap Folder pane; shortcut flag direset |

Tidak ditemukan `navigateTo(AppDestination.GALLERY)` lain di seluruh `app/`
(grep `AppDestination.GALLERY` hanya MainActivity + VaultlineViewModel),
tidak ada deep-link/widget/notifikasi menuju Galeri.

## 5. Auth single-source-of-truth

`DriveEngine.authState` (StateFlow) → `VaultlineViewModel` collect →
`MainUiState.authState` → Beranda account pill (`HomeScreen.kt:249` navigasi
ACCOUNTS/AUTH dari `isSignedIn`), Pusat Kontrol account card, layar Auth.
`AuthState` (`DomainModels.kt:442`) memuat `displayName`/`username` —
sumber chip akun Chat Stage 1. Hitungan channel terindeks: `MainUiState.channels`
(dimuat `refreshChannels` saat masuk CHANNELS; Stage 1 memuatnya juga saat
masuk CHAT agar kartu kesiapan menampilkan angka nyata).

## 6. Referensi luar (clean-room, dihapus di Fase 7)

Clone `--depth 1` ke `/tmp/vaultline-chat-s1-refs/`, LICENSE diverifikasi
sebelum dibaca:

- `monogram-android/monogram` — **GPL-3.0**. Dipelajari konsepnya saja:
  `feature/chats/.../FolderChips.kt` (strip filter terpisah dari list),
  `ui/ChatListAppBar.kt` (account switcher di app bar), pola empty-state.
  Nol kode disalin.
- `Mahmud0808/TeleDrive` — **Apache-2.0**. Rhythm kapsul tersegmentasi +
  proporsi baris/top-bar sudah diadopsi sebagai token Vaultline pada repair
  v1.0.17 (`VaultSegmentedFilter`); Stage 1 memakai komponen yang sama untuk
  `[Folder | Galeri]`.
- `forkgram/TelegramAndroid` — **GPL-2.0**. Pola kejujuran klien tak resmi
  (naming & disclaimer anti-menyamar) saja; nol kode/aset disalin.

Verifikasi web (sumber resmi):

- Tab Plus Messenger: users, groups, channels, bots, favorites, unread,
  admin/creator — https://play.google.com/store/apps/details?id=org.telegram.plus
- Telegram API ToS **§1.4** verbatim melarang: bertindak atas nama pengguna
  tanpa pengetahuan, mencegah konten self-destruct hilang, mencegah status
  last-seen/online tampil benar, mengutak-atik status read ("ghost mode"),
  mencegah status typing — https://core.telegram.org/api/terms
- `SaveableStateHolder`/`SaveableStateProvider` = pola resmi Android untuk
  preservasi scroll per-rute pada bottom navigation —
  https://developer.android.com/reference/kotlin/androidx/compose/runtime/saveable/SaveableStateHolder

## 7. Snapshot paritas sebelum perubahan

- testTag unik di `app/src/main/java`: **254**
- String: EN=ID **1224=1224**; `music_*` **467**
- testTag Berkas/Galeri yang wajib utuh: `files_search_toggle_button`,
  `files_new_folder_button`, `files_sort_button`, `files_toggle_view_button`,
  `files_search_input`, `files_trash_selected_button`, `new_folder_input`,
  `rename_input`, `rename_confirm_button`, `detail_load_preview_button`,
  `detail_open_in_app_button`, `gallery_grid_size_button`,
  `gallery_view_mode_button`, `gallery_filter_all/image/video`
  (lengkap di `docs/UI-FEATURE-PARITY.md`).

## 8. Rencana Stage 1 (ringkas, tanpa spek stage berikut)

1. `core/client`: `ScopedWriteGateState` + `WriteScope` + helper
   `ScopedWriteGate` (isolasi scope, cross-boundary Drive, routing scope per
   famili constructor di `WriteGate`); `MtprotoClient` membaca state scoped.
2. `core/model`: field `chatWriteLocked` (default terkunci) + default
   `readOnlyMode` → terkunci; `DriveEngine` memetakan snapshot → state scoped.
3. Navigasi: `AppDestination.CHAT`, `BerkasMode{FOLDER,GALERI}` + flag
   shortcut di UiState, alias `GALLERY→FILES(GALERI)`, helper kebijakan back
   murni, `ROOT_TAB_DESTINATIONS` = HOME, CHAT, FILES, MUSIC, TOOLS.
4. UI: `BerkasScreen` wrapper (segmented + SaveableStateProvider per pane,
   judul pane disembunyikan), `ChatScreen` shell jujur (chip akun, 8 filter
   Plus, kartu gate ChatWriteGate, state signed-out/in tanpa data palsu),
   dua baris gate + dialog konfirmasi di Keamanan, ikon `VaultIcons.Chat`.
5. Test deterministik (gate, navigasi/back, paritas string), skill
   `vaultline-chat`, sinkron README, bump 1.0.18/19, PR → CI → merge → tag.
