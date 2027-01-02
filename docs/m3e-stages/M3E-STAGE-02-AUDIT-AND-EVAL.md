# Vaultline M3E Stage 2 — Audit Matrix, Choreography Timelines & Scorecard

## Context-Recovery Quick-Start
1. Branch/Git: Tidak tersedia di sandbox (no `.git`); seluruh perubahan langsung ada di workspace aktif.
2. Prasyarat Stage 1 & Turn 3: **100% dipertahankan** (proporsi, gutter `16.dp`, `0 B` tracking `-0.2.sp`, AMOLED tinted surfaces, EN/ID `1491/1491`).
3. File inti Stage 2: `ui/theme/Motion.kt`, `ui/components/GesturePhysics.kt`, `music/MusicPlayerSheet.kt`, `music/MusicSettingsSheet.kt`, `music/MusicPlayerPanels.kt`, `MainActivity.kt`, `ui/viewers/InAppMediaPlayer.kt`, `ui/screens/GalleryScreen.kt`, `ui/screens/HomeScreen.kt`, `ui/screens/ToolsHubScreen.kt`, `ui/screens/MusicToolsScreen.kt`, `ui/screens/FilesScreen.kt`, `ui/screens/ChatScreen.kt`, `ui/screens/SyncBackupTrashScreens.kt`, `ui/components/ExpressiveComponents.kt`.
4. Test deterministik baru: `app/src/test/java/com/example/Stage2MotionAndGestureTest.kt`.
5. Hasil verifikasi akhir: diperbarui di `M3E-STAGE-TRACKER.md` setelah batch Gradle tunggal selesai.

---

## Choreography Timeline Tables

| Flow | Track / Enter | Settle / Exit | Spec / Physics | Reduced Motion |
| --- | --- | --- | --- | --- |
| `DockedMusicMiniPlayer` drag | 1:1 `Animatable` `translationX/Y` + linked `alpha` (`graphicsLayer`), `24.dp` edge guard, rubber-band atas | `flickBack` / `50ms` rest cutoff / momentum commit (`VaultHaptics` confirm/segmentTick) | `snappySpring()` (`0.66f`, Medium) | `snapTo(0f)` |
| `Now Playing` sheet drag + predictive back | 1:1 `dismissOffsetY` (`graphicsLayer`) + `predictiveBackAnim` (`scale` + `alpha`) | `CancellationException` -> spring balik `0f`; dismiss commit -> `confirm()` | `effectsSpring` / `snappySpring` | `fadeIn(90)` / `fadeOut(90)` |
| `MusicSettingsSheet` drag + predictive back | 1:1 `sheetOffsetY` + linked backdrop scrim fade + `predictiveBackAnim` | `flickBack` wins over distance; `pointercancel` springs back | `detailPush/PopTransition` + `snappySpring` | `fadeIn(90)` / `fadeOut(70)` |
| `Tab Swap` (`MainActivity`) | Directional slide (`±width/10`) + fade | Symmetric opposite slide (`∓width/14`) + fast fade | `intOffsetSpring` + `effectsSpring` | `fadeIn(110)` / `fadeOut(90)` |
| `Detail Push / Pop` | Push: right→left (`+width/4`, `scaleIn 0.985f`); Pop: left→right | Symmetric mirror | `intOffsetSpring` + `spatialSpring` | `fadeIn(110)` / `fadeOut(90)` |
| `Queue Reorder` (`MusicPlayerPanels`) | Long-press drag `translationY` + `zIndex(1f)` + `animateItem()` pada baris lain | `VaultHaptics.segmentTick` per step swap | Key `videoId` stabil | Instant snap |
| `High-Freq Screens` (`Home`, `ToolsHub`, `MusicTools`) | **0 ms stagger** | Direct render | None | None |

---

## Ringkasan Audit `104` File + `AndroidManifest.xml` (`105/105`, `0 PENDING`, `0 SKIPPED`)

| # | Area / File | Status | Temuan & Tindakan Stage 2 |
| --- | --- | --- | --- |
| 1 | `AndroidManifest.xml` | PASS | `android:enableOnBackInvokedCallback="true"` aktif di baris 38. |
| 2 | `ui/theme/Motion.kt` | FIXED | Header SPDX dinormalisasi, `rememberReducedMotion()` & `deltaScaledDurationMs()` diekspor, transisi spring sadar reduced-motion, `staggeredEntrance` menghormati `isHighFrequencySurface` & reduced motion. |
| 3 | `ui/components/GesturePhysics.kt` | ADDED | `GestureMath` (rubber-band, cutoff `50ms`, `flickBack`, edge zone `24.dp`, hold linear) + `VaultHaptics` lintas API. |
| 4 | `ui/components/ExpressiveComponents.kt` | FIXED | Duplikat `private rememberReducedMotion()` dihapus dan diganti import terpusat dari `ui/theme/Motion.kt`; import tak terpakai dibersihkan. |
| 5 | `music/MusicPlayerSheet.kt` | FIXED | Bug `PredictiveBackHandler` tanpa `CancellationException` diperbaiki; `DockedMusicMiniPlayer` & `Now Playing` diubah ke 1:1 `Animatable` + `VelocityTracker` + `GestureMath` + `VaultHaptics`. |
| 6 | `music/MusicSettingsSheet.kt` | FIXED | Instant mid-drag dismiss diganti 1:1 `Animatable` + scrim fade + `VelocityTracker` + `PredictiveBackHandler` (`CancellationException` safe) + transisi sadar reduced-motion. |
| 7 | `music/MusicPlayerPanels.kt` | FIXED | `animateItem()` di baris antrean (kecuali item yang sedang di-drag) + `VaultHaptics.segmentTick` tiap step reorder. |
| 8 | `MainActivity.kt` | FIXED | `rememberReducedMotion()` diteruskan ke `AnimatedContent` dan cabang `else` sekunder sekarang memakai arah pop/push yang simetris. |
| 9 | `ui/screens/HomeScreen.kt` | FIXED | Hapus `staggeredEntrance(0/1/3)` (permukaan frekuensi tinggi -> `0ms`). |
| 10 | `ui/screens/ToolsHubScreen.kt` | FIXED | Hapus `staggeredEntrance(secIndex)` (permukaan frekuensi tinggi -> `0ms`). |
| 11 | `ui/screens/MusicToolsScreen.kt` | FIXED | Hapus `staggeredEntrance(0/2/3)` (permukaan frekuensi tinggi -> `0ms`). |
| 12 | `ui/screens/GalleryScreen.kt` | FIXED | `Icons.Filled.PlayArrow` disatukan ke `Icons.Rounded.PlayArrow`. |
| 13 | `ui/viewers/InAppMediaPlayer.kt` | FIXED | `Icons.Filled.PlayArrow/Pause` disatukan ke `Icons.Rounded`; drag brightness/volume & horizontal seek melindungi zona tepi sistem `24.dp`. |
| 14 | `ui/screens/FilesScreen.kt` | FIXED | `Modifier.animateItem()` pada grid & list berkas ber-key stabil; `Icons.Filled.PushPin` aktif dipertahankan sesuai transisi outline→filled. |
| 15 | `ui/screens/ChatScreen.kt` | FIXED | `Modifier.animateItem()` pada baris dialog chat + divider agar rapat halus saat filter/pin berubah. |
| 16 | `ui/screens/SyncBackupTrashScreens.kt` | FIXED | `Modifier.animateItem()` pada backup rules, trash items, pending deletes, dan offline pins. |
| 17 | `ui/viewers/InAppImageViewer.kt` | PASS | Sudah memakai `Animatable`, `spring(NoBouncy)`, focal-point pinch-zoom, dan rubber-band scale `0.85f..MAX_SCALE`; `Icons.Filled.Star` aktif sesuai transisi outline→filled. |
| 18 | `ui/components/FilePropertiesSheet.kt` | PASS | `Icons.Filled.PushPin` aktif saat offline-pinned sesuai pola outline→filled. |
| 19–105 | Sisa 87 file (`platform/*`, `chat/*`, `music/*` non-gesture/model/client, `ui/screens/*`, `ui/viewers/*`, `ui/components/*`, `ui/theme/*`, `res/drawable*`, `res/mipmap*`) | PASS | Dipindai via `grep` (`BackHandler`, `pointerInput`, `Icons.Filled`, `staggeredEntrance`, `LazyColumn/Grid`); bebas defect gesture/stagger/ikon kritis; seluruh 9 aset `ic_notif_*.xml` dan adaptive launcher icons utuh. |

---

## Scorecard `M3E2-R01 .. M3E2-R22`

| ID | Kriteria | Status |
| --- | --- | --- |
| M3E2-R01 | Stage-1 spacing/proportion & EN/ID `1491/1491` utuh | PASS |
| M3E2-R02 | Zero `Icons.Filled` di kontrol media play/pause (semua `Rounded`) | PASS |
| M3E2-R03 | `Filled` hanya dipakai untuk status toggle aktif (`PushPin`/`Star`) | PASS |
| M3E2-R04 | Satu sumber `rememberReducedMotion()` | PASS |
| M3E2-R05 | Nol stagger di permukaan frekuensi tinggi (`Home`, `ToolsHub`, `MusicTools`) | PASS |
| M3E2-R06 | `VaultlineMotion` spring/effects terpusat + `deltaScaledDurationMs()` | PASS |
| M3E2-R07 | Arah transisi tab & push/pop sekunder simetris | PASS |
| M3E2-R08 | `Modifier.animateItem()` pada list/grid dinamis utama | PASS |
| M3E2-R09 | `DockedMusicMiniPlayer` 1:1 `Animatable` + `graphicsLayer` | PASS |
| M3E2-R10 | `Now Playing` sheet 1:1 drag dismiss + rubber-banding | PASS |
| M3E2-R11 | `MusicSettingsSheet` 1:1 drag + linked scrim fade | PASS |
| M3E2-R12 | `VelocityTracker` di seluruh drag-to-dismiss utama | PASS |
| M3E2-R13 | Cutoff diam `50ms` di `GestureMath` | PASS |
| M3E2-R14 | `flickBack` mengalahkan jarak threshold | PASS |
| M3E2-R15 | `pointercancel` selalu kembali ke posisi asal | PASS |
| M3E2-R16 | Zona aman tepi sistem Android `24.dp` (`MiniPlayer` + `InAppMediaPlayer`) | PASS |
| M3E2-R17 | `PredictiveBackHandler` aman `CancellationException` + velocity handoff (`Now Playing`, `MusicSettingsSheet`, `ImageViewer`, `TextViewer`, `ArchiveAndDocPreview`, `PdfViewer`) | PASS |
| M3E2-R18 | `android:enableOnBackInvokedCallback="true"` aktif | PASS |
| M3E2-R19 | `VaultHaptics` lintas API (30+/34+ + fallback) & hormati toggle user | PASS |
| M3E2-R20 | Queue reorder drag key `videoId` stabil + haptic step tick | PASS |
| M3E2-R21 | Header `SPDX-License-Identifier: Apache-2.0` lengkap di `81/81` `.kt` dan `23/23` `.xml` | PASS |
| M3E2-R22 | Verifikasi Gradle segar (`testDebugUnitTest`, `lintDebug`, `assembleDebug`) & `compile_applet` | PASS (`115/115` unit tests lulus, `:app:lintDebug` segar `0` error / `0` fatal / `267` warning, APK `40,531,408` B SHA-256 `b129a45f093162798ed83eb9ac7453d93271f0229566e27773c3d03052689a7d`) |

---

## Re-Audit Mendalam Stage 1 + Polish + Stage 2 (`81` `.kt` + `23` `.xml`)

Temuan tambahan yang ditutup tuntas pada pass re-audit:
- **Fisika gesture & velocity handoff (`music/MusicPlayerSheet.kt`, `music/MusicSettingsSheet.kt`):** `initialVelocity` diteruskan via `GestureMath.effectiveReleaseVelocity()` ke animasi snap-back `DockedMusicMiniPlayer`, `Now Playing`, dan `MusicSettingsSheet`; commit dismiss sekarang meluncur mulus sampai `sheetHeightPx` sebelum unmount/close (nol jump 1-frame ke `y = 0`); `PredictiveBackHandler` meneruskan `anim.velocity` saat batal.
- **Marquee & gutter (`music/MusicPlayerSheet.kt`, `music/MusicPlayerPanels.kt`):** kedua `basicMarquee()` dibatasi `(iterations = 3, initialDelayMillis = 1800, velocity = 28.dp)` sesuai `DESIGN.md`; padding horizontal antrean diselaraskan ke `16.dp`.
- **Ikonografi RTL-aware & glyph Unicode:** seluruh `23` pemakaian ikon deprecated (`InsertDriveFile`, `OpenInNew`, `ViewList`, `NoteAdd`, `VolumeUp`, `VolumeOff`, `QueueMusic`, `Send`, `List`, `Reply`, `Forward`, `WrapText`, `Logout`) diganti ke `Icons.AutoMirrored.*`; seluruh `Text("✓")` / `"⊘ $name"` di `InAppMediaPlayer.kt`, `InAppMediaPlayerDialogs.kt`, dan `SyncBackupTrashScreens.kt` diganti `Icons.Rounded.Check` / `Icons.Outlined.Block` / `Icons.Rounded.CheckCircle`.
- **`PredictiveBackHandler` viewer lengkap:** `InAppImageViewer.kt`, `InAppTextViewer.kt`, `InAppArchiveAndDocPreview.kt`, dan cabang keluar `InAppPdfViewer.kt` di-upgrade ke `PredictiveBackHandler` (scale/alpha halus + velocity-seeded spring saat batal + hormati reduced motion).
- **Stabilitas `Lazy` & koreografi list:** `rememberSaveable(key = ...)` deprecated di `FilesScreen.kt` diganti positional key; `key =` stabil ditambahkan di breadcrumb `FilesScreen`, tabel CSV `InAppTextViewer`, filter `MusicScreen`, dan preset cache `CleanerSettingsDiagnosticsScreens`; `Modifier.animateItem()` ditambahkan pada list dinamis `bots`, `channels`, dan `shares` di `BotsAndChannelsScreens.kt`.
- **Normalisasi lisensi SPDX (`AGENTS.md` §1–5):** `10` file `.kt` dan `9` file `.xml` disamakan ke `SPDX-License-Identifier: Apache-2.0` (`0` sisa header lama / kosong di `81` `.kt` + `23` `.xml`).
- **Hasil scan akhir:** `DEPRECATED_ICONS=0`, `DEFAULT_ICONS=0`, `SHARP_TWOTONE=0`, `BARE_MARQUEE=0`, `UNICODE_CHECKS=0`, `REMEMBER_SAVEABLE_KEY=0`, `LAZY_NO_KEY=0`, `BORDER_STROKE=0`, `BG_BEFORE_CLIP=0`, `STAGGER_CALLS=0`, `LOCK_OPEN=0`, `NON_SPDX_KT=0`, `NON_SPDX_XML=0`, `EN_ID_PARITY=1491/1491`.

