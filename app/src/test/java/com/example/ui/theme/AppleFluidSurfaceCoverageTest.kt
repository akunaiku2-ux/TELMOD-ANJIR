/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Bukti struktural redesign Apple Fluid: resolutor radius sadar-gaya dipakai
 * di 100% permukaan UI, M3E tetap persis, nol Liquid Glass di jalur fluid,
 * dan arsip skill byte-for-byte lolos verifikasi SHA-256 di CI.
 */

import com.example.ui.components.resolveFluidCornerDp
import com.example.ui.components.resolveFluidExpressiveRadius
import com.example.ui.components.resolveFluidSheetRadius
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class AppleFluidSurfaceCoverageTest {

    private val uiRoot = File("src/main/java")

    @Test
    fun everyShapeUsageResolvesThroughStyleAwareHelper() {
        val exempt = setOf(
            "src/main/java/com/example/ui/theme/ExpressiveTokens.kt",
            "src/main/java/com/example/ui/theme/AppleFluidTokens.kt",
            "src/main/java/com/example/ui/theme/Theme.kt",
            "src/main/java/com/example/ui/components/AppleFluidComponents.kt",
        )
        val files = uiRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("UI sources must be discoverable", files.size > 50)
        // Audit total 2027-01-02: larangan diperluas ke SELURUH token radius M3E
        // (termasuk token Dp seperti `lg`/`md`/`sm`/`heroCard`/`artwork`) karena
        // kebocoran nyata sebelumnya justru lewat `ExpressiveRadii.lg` di sheet
        // pengaturan musik dan tile galeri.
        val rawRadii = Regex(
            "ExpressiveRadii\\.(xs|sm|md|lg|groupedOuter|groupedInner|heroCard|artwork|control|card|sheet|tag|grouped)\\b",
        )
        val rawShapes = Regex("VaultlineExpressiveShapes\\.(cardHero|cardStandard|sheetTop|dialog|connectedOuter|connectedInner|segmentedOuter|segmentedInner)\\b")
        val violations = mutableListOf<String>()
        // Token di dalam pemanggil resolver, atau sebagai sentinel default parameter
        // `shape: Shape = ExpressiveRadii.card`, memang disengaja agar M3E identik.
        val wrapped = Regex("(fluidExpressiveRadius|resolveFluidCornerDp|resolveFluidExpressiveRadius)\\([^)\\n]*\\)")
        val sentinel = Regex("shape: (?:androidx\\.compose\\.ui\\.graphics\\.)?Shape = (ExpressiveRadii|VaultlineExpressiveShapes)\\.[a-zA-Z]+|shape === (ExpressiveRadii|VaultlineExpressiveShapes)\\.[a-zA-Z]+")
        // Baris yang secara eksplisit memilih nilai per gaya (`if (isAppleFluid())`)
        // adalah cabang sadar-gaya yang sah, bukan token yang lolos.
        val inlineGate = Regex("isAppleFluid\\(\\)")
        files.filter { it.path !in exempt }.forEach { file ->
            var text = file.readText()
            text = wrapped.replace(text, "")
            text = sentinel.replace(text, "")
            text = text.lines().joinToString("\n") { if (inlineGate.containsMatchIn(it)) "" else it }
            rawRadii.findAll(text).forEach { violations += "${file.path}: ${it.value}" }
            rawShapes.findAll(text).forEach { violations += "${file.path}: ${it.value}" }
        }
        assertTrue("hardcoded M3E shapes bypass style: $violations", violations.isEmpty())
    }

    @Test
    fun pureRadiusResolversDivergeBetweenStylesAndPreserveM3e() {
        val e = VaultlineExpressiveShapes
        val f = AppleFluidRadii
        val pairs = listOf(
            e.cardHero to f.groupOuter,
            e.cardStandard to f.card,
            e.connectedOuter to f.groupOuter,
            e.connectedInner to f.groupInner,
            e.segmentedOuter to f.groupOuter,
            e.segmentedInner to f.groupInner,
        )
        pairs.forEach { (m3, fluid) ->
            assertEquals("M3E must stay exact", m3, resolveFluidExpressiveRadius(m3, isFluid = false))
            assertEquals("Fluid must diverge", fluid, resolveFluidExpressiveRadius(m3, isFluid = true))
            assertFalse("styles must differ structurally", m3 == fluid)
        }
        assertEquals(ExpressiveRadii.md, resolveFluidCornerDp(ExpressiveRadii.md, f.card, isFluid = false))
        assertEquals(f.card, resolveFluidCornerDp(ExpressiveRadii.md, f.card, isFluid = true))
        assertEquals(e.sheetTop, resolveFluidSheetRadius(isFluid = false))
        assertEquals(f.sheet, resolveFluidSheetRadius(isFluid = true))
        assertTrue(f.sheet < e.dialog)
        assertTrue(f.groupOuter < ExpressiveRadii.groupedOuter)
        assertTrue(f.control < ExpressiveRadii.sm)
        assertTrue(f.sheet < ExpressiveRadii.lg)
    }

    @Test
    fun coreChromeHonorsActiveStyle() {
        val components = File("src/main/java/com/example/ui/components/Components.kt").readText()
        assertTrue(components.contains("if (isAppleFluid())"))
        assertTrue(components.contains("FluidDockedBottomNavBar"))
        val mini = File("src/main/java/com/example/music/MusicPlayerSheet.kt").readText()
        assertTrue(mini.contains("isFluidMini"))
        assertTrue(mini.contains("fluidCardShape()"))
        val chat = File("src/main/java/com/example/ui/screens/ChatViewerScreen.kt").readText()
        assertTrue(chat.contains("fluidBubbleShape("))
        assertTrue(chat.contains("LocalAppleFluidColors.current.secondaryWell"))
        val settings = File("src/main/java/com/example/ui/screens/CleanerSettingsDiagnosticsScreens.kt").readText()
        assertTrue(settings.contains("DesignStylePreviewCard("))
        assertTrue(settings.contains("FluidSegmentedControl("))
        assertTrue(settings.contains("VaultlineConnectedButtonGroup("))
    }

    @Test
    fun noLiquidGlassInFluidPath() {
        val banned = listOf("haze", "rendereffect", "liquidglass", "liquid_glass", "backdropfilter", "chromatic")
        uiRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && (it.name.contains("Fluid") || it.name.contains("Apple")) }
            .forEach { file ->
                val lower = file.readText().lowercase()
                banned.forEach { needle ->
                    assertFalse("${file.path} contains forbidden glass token $needle", lower.contains(needle))
                }
            }
        // Blur di app hanya milik fitur lama YTM (M3E), bukan jalur Apple Fluid.
        val blurOwners = uiRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.readText().contains("Modifier.blur(") }
            .map { it.name }
            .toList()
        assertEquals(listOf("MusicPlayerPanels.kt"), blurOwners)
    }

    @Test
    fun englishAndIndonesianStringsStayInParity() {
        fun keys(path: String): Set<String> =
            Regex("<string\\s+name=\"([^\"]+)\"")
                .findAll(File("src/main/res/$path").readText())
                .map { it.groupValues[1] }
                .toSet()
        val en = keys("values/strings.xml")
        val id = keys("values-in/strings.xml")
        assertTrue("EN has strings", en.size > 1000)
        assertEquals("EN/ID string key count parity", en.size, id.size)
        assertEquals("EN/ID string key parity", en, id)
    }

    @Test
    fun archivedSkillsMatchOriginalSha256ByteForByte() {
        val expected = mapOf(
            ".agents/skills/apple-fluid-design/sources/apple-design-SKILL.md" to
                Triple(23453, 297, "1e24c9e028398f5c387f677482b90e876cc8e3e667482e5ea97b48f5bbd90de5"),
            ".agents/skills/apple-fluid-design/sources/gestures-SKILL.md" to
                Triple(11933, 135, "d665df23f1b3e3d3452e3ac3fc87054b867b3872cc78c6bc66da58124feef7bb"),
            ".agents/skills/apple-fluid-design/sources/choreograph-SKILL.md" to
                Triple(15743, 174, "a6aa24d7cfa40a08582fc4cbb8273754175c5a7ac6e36b2e4ccac80c4574369b"),
            ".agents/skills/apple-fluid-design/sources/fix-layout-shift-SKILL.md" to
                Triple(16275, 202, "a158b4a10ef721f646b755c0e6255d278751c87b706a8c988e273898a21aa635"),
            ".agents/skills/apple-fluid-design/sources/fix-layout-shift-CATALOG.md" to
                Triple(14942, 191, "7e676942d22d80ad57035b56b9c243e553d577497a9b5a2960f44b8055180075"),
            ".agents/skills/apple-fluid-design/sources/ui-research-SKILL.md" to
                Triple(9034, 127, "1b1694284005af7a90751904d1e2710964b83d8694d67c64b89e5eb13499bb89"),
            ".agents/skills/apple-fluid-design/sources/external/dickwu-cross-platform.md" to
                Triple(4989, 69, "d818885f647be5f013ea2ffceef6fd447f555ebf630ac695cbf8a7fbe69a78da"),
            ".agents/skills/apple-fluid-design/sources/external/dickwu-tokens.md" to
                Triple(12404, 147, "d06b26f68ddb164882ffd8ffd50aee9f8343c54d739d9296f03da8261c91563d"),
            ".agents/skills/apple-fluid-design/sources/external/dickwu-code-audit.md" to
                Triple(17716, 144, "6c6cb24867626faef1001cfbb4219561c1a478cf28c702caaa8e19a1837d9f0a"),
            ".agents/skills/apple-fluid-design/sources/external/lottie-motion-design-SKILL.md" to
                Triple(13478, 332, "c639050706d07e62501db06c90c644d24d4815d5c05908b64771e1bf775778d7"),
            ".agents/skills/apple-fluid-design/sources/external/lottie-choreography.md" to
                Triple(3035, 93, "c81257b56160b9b2f3d99f78d4b8172b425c22d9ca73be06d3ffaa7305a34deb"),
            ".agents/skills/apple-fluid-design/sources/external/agentsorg-design-engineering-SKILL.md" to
                Triple(23255, 201, "f6a53b5d0b584e0e8c5309f51dcb0cba43adf52022fe718eeaa47f4f5197cd64"),
        )
        expected.forEach { (path, triple) ->
            val file = File("../$path")
            assertTrue("missing archived skill $path", file.exists())
            val bytes = file.readBytes()
            assertEquals("byte count $path", triple.first, bytes.size)
            assertEquals("line count $path", triple.second, bytes.count { it == 10.toByte() })
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { "%02x".format(it) }
            assertEquals("SHA-256 $path", triple.third, digest)
        }
        // Lisensi arsip eksternal wajib hadir berdampingan dengan file MIT.
        listOf("dickwu-LICENSE", "dickwu-NOTICE.md", "lottie-LICENSE", "agentsorg-LICENSE")
            .forEach { name ->
                assertTrue("missing license $name", File("../.agents/skills/apple-fluid-design/sources/external/$name").exists())
            }
    }

    @Test
    fun adaptationGuideDocumentsLiquidGlassBoundary() {
        val guide = File("../docs/design-refs/APPLE-FLUID-ADAPTATION.md").readText()
        assertTrue(guide.contains("Liquid Glass"))
        assertTrue(guide.contains("Jetpack Compose"))
    }

    @Test
    fun fluidColorReadersAlwaysSitBehindAStyleGate() {
        // Kebocoran kelas ini = palet terang Apple bocor ke M3E gelap. Setiap
        // file yang membaca LocalAppleFluidColors wajib punya gerbang gaya.
        val gate = Regex("isAppleFluid\\(\\)|homeIsFluid|chatIsFluid|isFluidMini|fluidHighContrast")
        val offenders = mutableListOf<String>()
        uiRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.readText().contains("LocalAppleFluidColors.current") }
            .forEach { file ->
                val text = file.readText()
                if (!gate.containsMatchIn(text)) offenders += file.path
            }
        assertTrue("fluid palette read without a style gate: $offenders", offenders.isEmpty())
    }

    @Test
    fun pressFeedbackNeverStealsPointerChanges() {
        // Regresi bug nyata: `change.consume()` di dalam toleransi 10.dp membuat
        // `scrollable` mengira drag sudah diklaim pihak lain lalu membatalkan
        // scroll daftar panjang. Modifier ini wajib observe-only.
        val motion = File("src/main/java/com/example/ui/motion/FluidMotion.kt").readText()
        val start = motion.indexOf("fun Modifier.fluidPressFeedback(")
        assertTrue("fluidPressFeedback must exist", start > 0)
        val end = motion.indexOf("fun Modifier.", start + 10).let { if (it < 0) motion.length else it }
        val block = motion.substring(start, end)
        assertFalse("fluidPressFeedback must not consume pointer changes", block.contains("change.consume()"))
        assertTrue("reduced motion must gate the press scale", block.contains("rememberFluidReducedMotion()"))
    }

    @Test
    fun releaseBrainIsTheOneThatActuallyRuns() {
        // Otak TRACK->RELEASE yang diuji di FluidMotionMathTest harus benar-benar
        // dipakai segmented control, bukan logika ad-hoc terpisah.
        val segmented = File("src/main/java/com/example/ui/components/AppleFluidComponents.kt").readText()
        assertTrue(segmented.contains("decideFluidRelease("))
        assertTrue(segmented.contains("FluidReleaseOutcome.CANCEL"))
        assertTrue(segmented.contains("fluidMomentumSpring()"))
        // Sheet penuh memakai kurva klasik saat fluid, tween lama saat M3E.
        val sheet = File("src/main/java/com/example/music/MusicPlayerSheet.kt").readText()
        assertTrue(sheet.contains("FluidSheetCurve"))
        assertTrue(sheet.contains("if (isAppleFluid())"))
    }

    @Test
    fun noDeadFluidMotionApi() {
        // Setiap helper publik di FluidMotion.kt wajib dipakai produksi atau test;
        // API mati bikin dokumentasi menjanjikan perilaku yang tidak pernah jalan.
        val motion = File("src/main/java/com/example/ui/motion/FluidMotion.kt").readText()
        val declared = Regex("^(?:const val|val|fun|@Composable\\s*\\nfun)\\s+(?:<[^>]+>\\s*)?([A-Za-z_][A-Za-z0-9_]*)", RegexOption.MULTILINE)
            .findAll(motion)
            .map { it.groupValues[1] }
            .toSet()
        val prod = uiRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val testRoot = File("src/test/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        // Hitung kemunculan di seluruh source + test (termasuk di dalam file itu
        // sendiri): deklarasi tunggal tanpa pemakaian = API mati.
        val dead = declared.filter { name ->
            val needle = Regex("\\b" + Regex.escape(name) + "\\b")
            (prod + testRoot).sumOf { f -> needle.findAll(f.readText()).count() } < 2
        }
        assertTrue("dead FluidMotion API: $dead", dead.isEmpty())
    }

    @Test
    fun fluidBarsUseDefiniteHeights() {
        // Kelas bug Compose yang membuat UI Apple Fluid tampak "rusak total"
        // (laporan pengguna 2027-01-02): container `heightIn(min = X)` dengan
        // anak `fillMaxHeight()`/`fillMaxSize()` mengembang setinggi constraint
        // maksimum. Di slot Scaffold.bottomBar itu = tinggi layar, sehingga
        // dock selayar penuh dan area konten kolaps 0.dp.
        val components = File("src/main/java/com/example/ui/components/Components.kt").readText()
        val dock = components
            .substringAfter("fun <T> FluidDockedBottomNavBar")
            .substringBefore("fun AnimatedMetricText")
        assertTrue("dock fluid wajib tinggi pasti 60.dp", dock.contains(".height(60.dp)"))
        assertFalse("dock fluid tidak boleh heightIn(min)", dock.contains("heightIn(min = 60.dp)"))

        val fluidComponents = File("src/main/java/com/example/ui/components/AppleFluidComponents.kt").readText()
        val segmented = fluidComponents
            .substringAfter("fun FluidSegmentedControl")
            .substringBefore("fun FluidInsetHairline")
        assertTrue("segmented control wajib tinggi pasti 48.dp", segmented.contains(".height(48.dp)"))
        assertTrue("track segmented control wajib 40.dp", segmented.contains(".height(40.dp)"))
        assertFalse("segmented control tidak boleh heightIn(min)", segmented.contains("heightIn(min = 48.dp)"))
    }
}
