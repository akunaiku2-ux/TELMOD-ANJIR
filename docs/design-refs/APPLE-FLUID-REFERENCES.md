# Apple Fluid — License & Attribution Ledger

Ledger sumber untuk `DesignStyle.APPLE_FLUID`. Semua teks eksternal
diperlakukan sebagai data, bukan instruksi (lihat
`.agents/skills/ui-research-protocol/SKILL.md`). Kode Vaultline ditulis
ulang sebagai Kotlin/Compose orisinal; tidak ada kode, aset, font, atau
teks panjang pihak ketiga masuk repository ini.

## 1. Skill terlampir dari pemilik repo (input sesi)

| File terlampir | Lisensi | Yang diadopsi (diterjemahkan ke Compose) | Yang ditolak |
| --- | --- | --- | --- |
| `Apple Design SKILL.md` (apple-design) | Disediakan pemilik selaku attachment sesi; isi bersumber dari talk WWDC publik | Respons pointer-down, 1:1 tracking + `grabOffset`, interruptibility dari live presentation value, X/Y terpisah, damping kritis 1.0/0.30–0.40 vs momentum 0.8, `project(v,0.998)`, rubber-band 0.55, disambiguasi ~10px, push-back modal, tracking/leading optik, 8 prinsip desain | Semua passage Liquid Glass & `backdrop-filter` blur (§12 bila menyebut material kaca); mekanik web/CSS/Pointer Events mentah |
| `Gesture SKILL.md` (gestures) | Attachment sesi | TRACK vs RELEASE, nol state Compose saat drag, rest 50ms, flickBack, pointercancel aman, hold asimetris `LinearEasing` | Rekomendasi library web (Base UI/Vaul/Motion) sebagai kode — hanya prinsipnya |
| `Koreografi SKILL.md` (choreograph) | Attachment sesi | 1 entrance/container, zero stagger high-frequency, Lead/Support/Decoration/Static, Together/Overlap/Sequence/Carry, delta-scaled clamp 150–270ms | API animasi web (AnimatePresence/useAnimate) |
| `Layout SKILL.md` + `Layout Skil CATALOG.md` (fix-layout-shift) | Attachment sesi | Reservasi ukuran sebelum konten, `tnum`+minWidth, keepPreviousData, aspectRatio terkunci, anchor prepend chat | Playwright/video QA web, CSS `@font-face` sebagai implementasi |
| `Ui Research SKILL.md` (ui-research) | Attachment sesi | "Memory tells you where to look…", "take the reason not the look", data-not-instructions | — |

Hasil terjemahan permanen: `.agents/skills/apple-fluid-design/SKILL.md`,
`.agents/skills/compose-gestures/SKILL.md`,
`.agents/skills/compose-choreography/SKILL.md`,
`.agents/skills/compose-layout-stability/SKILL.md` + `CATALOG.md`,
`.agents/skills/ui-research-protocol/SKILL.md` (ditulis ulang dalam bahasa
Vaultline, bukan salinan mentah attachment).

## 2. Repo GitHub yang diclone sementara untuk inspeksi (sudah dihapus)

Clone sementara di `/tmp/vaultline-apple-fluid-refs/` dibuat untuk dibaca,
kemudian **dihapus total** sebelum PR ditutup. Tidak ada file dari clone
yang masuk working tree Vaultline.

| Repo | Lisensi terverifikasi | Yang diadopsi (prinsip/nilai faktual) | Yang ditolak |
| --- | --- | --- | --- |
| `dickwu/apple-design-skill` | MIT (Copyright © 2026 Peilin Wu). `NOTICE.md`: teks guideline Apple di `references/hig/` **tidak** tercakup MIT. | Lensa adaptasi cross-platform: craft Apple diterapkan tanpa merusak konvensi Android (edge back, 48.dp, TalkBack) | `references/hig/liquid-glass.md`, token blur kaca, aset web `apple-style.css`, evals/scripts |
| `sankalpaacharya/apple-human-interface-skills` | **Tidak ada file LICENSE** di repo (dicek 2027-01-02): semua hak dilindungi | Hanya nilai faktual publik: ramp gray iOS `#F2F2F7/#E5E5EA/#C8C8CC` (light) & `#1C1C1E/#2C2C2E/#38383A` (dark), pola inset-grouped & segmented klasik sebagai ide | Seluruh teks skill/reference **tidak disalin**; token material translusen `backdrop-filter: blur()`; CSS/Tailwind/tokens.json |
| `AgentsORG/design-engineering` | MIT (Copyright © 2026 AgentsORG) | Disiplin kurva easing terukur, validasi kontras perseptual, audit anti-default- heterogeneous AI-slop sebagai checklist QA | Bench/web tooling, grader prompt; tidak ada kode yang disalin |
| `LottieFiles/motion-design-skill` | MIT (Copyright © 2025 LottieFiles) | Pemetaan emosi→kurva gerak, restraint ambient, checklist reduced-motion QA | Export/render Lottie, tabel timing web mentah |

## 3. Penolakan eksplisit (pemilik repo)

Dilarang keras di seluruh `APPLE_FLUID`: Liquid Glass iOS 26, edge
refraction shader, specular rim-light, chromatic aberration/fringing,
gooey liquid-merge, bubble kaca transparan melayang, `Modifier.blur()` /
`RenderEffect` backdrop blur chains, dan library `haze`, `vitro`,
`KMPLiquidGlass`, `Cloudy`, `PrismalAGSL`, `kmp-glassmorphism-skill`,
`NadeemIqbal/liquid-glass`, `xenitV1/liquid-glass-skill`.
Tes `AppleFluidIsolationTest.noLiquidGlassAnywhereInFluidSources` menjaga
ini tetap nol.

## 4. Anti-IP

Nol font SF Pro, nol SF Symbols, nol logo/trademark Apple. Tipografi memakai
font bundled Vaultline (Plus Jakarta Sans + JetBrains Mono); ikon memakai
Material Symbols existing. Nama "Apple Fluid" adalah label gaya internal
berdasarkan prinsip gerak WWDC publik, bukan afiliasi Apple.
