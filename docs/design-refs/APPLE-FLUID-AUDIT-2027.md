# Apple Fluid Ground-Up Redesign — Phase 1 Audit (2027-01-02)

> Audit jujur dari live repo `akunaiku2-ux/TELMOD-ANJIR` @ `b673627` (main, merge PR #49).
> Cara tahu: *read in source* kecuali disebut lain. Tidak ada klaim render visual (sandbox tanpa JDK/emulator).

## 1. Riwayat Apple Fluid sebelumnya (PR #47, #48, #49 — semua MERGED)

| PR | Judul | Yang ditambahkan |
|----|-------|------------------|
| #47 | `feat: DesignStyle.APPLE_FLUID` | Engine fisika `FluidMotion.kt`, token `AppleFluidTokens.kt`, komponen `AppleFluidComponents.kt`, `DesignStyleStore`, Theme Studio switcher, test `FluidMotionMathTest`/`AppleFluidIsolationTest`/`DesignStyleStoreTest` |
| #48 | `fix: chrome nyata` | Dock fluid, katalog Beranda hairline, mini-player solid |
| #49 | `fix: chrome klasik nyata` | Beranda chip/refresh/kanal inline, mini-player flush, preview skematik |

## 2. Kenapa build sebelumnya "terlihat sama" (root cause terverifikasi)

| # | Temuan | Bukti | Cara tahu |
|---|--------|-------|-----------|
| 1 | Default gaya = `MATERIAL_EXPRESSIVE`; tanpa memilih di Theme Studio, 100% M3E | `DesignStyle.kt:49` `MutableStateFlow(MATERIAL_EXPRESSIVE)` | read in source |
| 2 | Pemilih tersembunyi di `Pengaturan → Penampilan` sebagai segmented tanpa pratinjau visual (sebelum #49) | `CleanerSettingsDiagnosticsScreens.kt:911` | read in source |
| 3 | **Bentuk hardcoded M3E tidak berubah**: banyak layar memakai `ExpressiveRadii` (24/4/2) langsung, bukan `MaterialTheme.shapes`. `VaultlineFluidShapes` hanya mengubah `MaterialTheme.shapes`, jadi radius 24.dp tetap 24.dp di layar yang hardcode | `grep ExpressiveRadii` di `FilesScreen.kt`, `GalleryScreen.kt`, `TransfersScreen.kt`, `ChatScreen.kt`, `MusicScreen.kt` — semua hardcode | read in source |
| 4 | Hanya 3 permukaan yang punya varian fluid eksplisit: dock (`Components.kt:316`), Beranda (`HomeScreen.kt`), mini-player (`MusicPlayerSheet.kt`). Layar lain (Files, Gallery, Transfers, Chat, ChatViewer, Music, Auth, Tools, Sync, Importer, Extensions, Bots) hanya ikut remap `surfaceContainer*` → warna berubah tipis, bentuk/komponen tetap M3E | `grep isAppleFluid` hanya di 4 file | read in source |
| 5 | Skill terlampir hanya diparafrasekan ke `.agents/skills/*` (5896 byte vs 23453 byte asli) — bukan byte-for-byte | `sha256sum` + `wc -c` | measured |
| 6 | `0B` bukan dari `Formatters` (sudah `"$v B"` sejak v1.0.24) — artefak build lama | `Formatters.kt:21` | read in source |

## 3. Peta UI surface live (100%)

- **Entry**: `MainActivity.kt` (VaultlineTheme + DesignStyleStore), `VaultlineApp.kt`
- **Theme**: `ui/theme/{DesignStyle,AppleFluidTokens,Color,ExpressiveTokens,Motion,Theme,Type}.kt`
- **Motion**: `ui/motion/FluidMotion.kt` (TRACK/RELEASE, spring, rubber-band, decideFluidRelease)
- **Components**: `ui/components/{Components,AppleFluidComponents,ExpressiveComponents,ExpressiveFoundation,ExpressivePanels,FilePropertiesSheet,VaultFileIcons,VaultIcons,WriteGateControls,DiskThumbnail}.kt`
- **Screens**: `HomeScreen, FilesScreen, GalleryScreen, TransfersScreen, ChatScreen, ChatViewerScreen, AuthScreen, CleanerSettingsDiagnosticsScreens, ToolsHubScreen, SyncBackupTrashScreens, ImporterScreen, ExtensionsScreens, BotsAndChannelsScreens, MusicToolsScreen, ChatBubbleLogic, ChatMediaUi`
- **Music (YTM)**: `music/{MusicScreen, MusicPlayerSheet, MusicPlayerPanels, MusicSheets, MusicSettingsSheet, MusicSettingsSubSheets, MusicAuthSheet, ...}`
- **Viewers**: `ui/viewers/{InAppArchiveAndDocPreview, InAppImageViewer, InAppMediaPlayer, InAppMediaPlayerDialogs, InAppPdfViewer, InAppTextViewer, MediaPlayerState, NativeVideoEngine}`
- **Chat**: `chat/{ChatNotify, ChatSyncWorkerImpl, VaultlinePushReceiver, VoiceRecorder, YtmVoiceFocus}`
- **Strings**: `values/strings.xml` + `values-in/strings.xml` (1496 key each, paritas 100%)

## 4. Yang dipertahankan (tidak disentuh)

- `MATERIAL_EXPRESSIVE` path `VaultlineTheme` persis (shapes 24/4/2, `MotionScheme.expressive()`, `VaultlineTypography`)
- `core/*` nol diff; `DesignStyleStore` di layer app
- WriteGate, Keystore, MTProto, MediaSession, PredictiveBackHandler, testTag, route
- EN/ID string parity; header lisensi AGENTS §4
- Zero Liquid Glass (dijaga test scan)

## 5. Rencana penggantian bersih

Lihat `APPLE-FLUID-ADAPTATION.md` untuk arsitektur baru. Ringkasnya: pertahankan engine fisika yang sudah benar, ganti lapisan presentasi agar **setiap layar** punya varian fluid struktural (bentuk, komponen, chrome), bukan hanya remap warna.
