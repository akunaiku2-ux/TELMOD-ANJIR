# Vaultline M3E Stage 2 Master Prompt — Rekonstruksi Jujur

> **Catatan Kejujuran Sandbox:** Byte asli pesan prompt master Stage 2 telah dipangkas saat compaction sesi dan tidak tersimpan di direktori log lokal (`/.aistudio/.../logs/` tidak ada). Dokumen ini adalah **rekonstruksi jujur** dari cakupan dan aturan yang benar-benar diterima — bukan salinan verbatim byte-per-byte.

## Cakupan Stage 2 of 2 (Final Stage — Local Sandbox)
1. **Prasyarat Stage 1:** Pastikan seluruh perbaikan Stage 1 + Turn-3 visual polish (proporsi kotak, `tnum`, `0 B` tracking `-0.2.sp`, gutter `16.dp`, permukaan AMOLED tinted, `Chat` grouped list, `Berkas` inline `Akar`, `Musik` calmed hero gradient) tetap utuh **100%** tanpa re-bloat.
2. **Sistem Ikonografi:** Audit konsistensi keluarga ikon (`Icons.Outlined`, `Icons.Rounded`, `Icons.AutoMirrored`, `VaultIcons`, `VaultFileIcons`), samakan ikon kontrol media play/pause ke `Rounded`, biarkan `Filled` hanya untuk status aktif (mis. pin/bookmark), nol emoji di chrome.
3. **Koreografi `MotionScheme.expressive()` & Transisi:**
   - Satu sistem spring/easing terpusat (`VaultlineMotion`).
   - `rememberReducedMotion()` dipakai lintas layar dan transisi.
   - **Nol stagger** di permukaan frekuensi tinggi (`HomeScreen`, `ToolsHubScreen`, `MusicToolsScreen`).
   - `Modifier.animateItem()` untuk menutup celah list/grid dengan halus.
   - Transisi arah push/pop simetris (termasuk antar layar sekunder).
4. **Gesture 1:1 Direct Manipulation & Interruption Safety:**
   - `Animatable` + `graphicsLayer` (tanpa recomposition per frame) di `DockedMusicMiniPlayer`, `MusicPlayerSheet`, dan `MusicSettingsSheet`.
   - `VelocityTracker`, cutoff diam `50ms`, prioritas `flickBack` mengalahkan jarak, `pointercancel` selalu membatalkan, rubber-banding simetris sublinear, zona aman tepi sistem Android `24.dp`.
   - Perbaiki bug `PredictiveBackHandler` tanpa `catch (CancellationException)` yang membuat sheet membeku saat swipe-back dibatalkan.
5. **Predictive Back & Haptics:**
   - `android:enableOnBackInvokedCallback="true"` tetap aktif di `AndroidManifest.xml`.
   - `PredictiveBackHandler` di `MusicPlayerSheet` dan `MusicSettingsSheet` dengan pemulihan spring saat batal.
   - Helper `VaultHaptics` aman lintas API (API 30+/34+ fallback rapi) pada dismiss/skip/reorder.
6. **Aturan Tanpa-Test Saat Coding:** Nol eksekusi Gradle selama fase audit dan edit; **SATU** batch lokal `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` + satu `compile_applet` di akhir.
7. **Kejujuran Lingkungan:** Laporkan secara terbuka bahwa sandbox tidak memiliki `.git` (tidak ada commit/push branch) dan tidak memiliki emulator/ADB screenshot renderer.
