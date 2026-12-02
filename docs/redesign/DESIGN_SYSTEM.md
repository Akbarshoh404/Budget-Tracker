# Pulchi Design System — "Quiet Luxury for Your Money"

> **App Name:** Pulchi (`2.0` is strictly the release version, never part of the product name or UI branding.)  
> **Mode:** Operate (precision, scanability, calm restraint).  
> **Platform:** Android 13+ (API 33–36), Jetpack Compose + Material 3, 100% offline.

---

## 1. Design Principles

1. **One hero per screen.** Every screen anchors on a single primary number or action (e.g., *Safe to spend today* on Home, the *Amount* on Quick-Add, *Total Remaining* on Debt). Everything else steps back.
2. **Generous negative space.** Built on an 8pt rhythm (`2, 4, 8, 12, 16, 20, 24, 32, 40, 56 dp`). Never add borders where whitespace already separates groups.
3. **Depth through light, not shadow.** All cards stay at `0.dp` elevation. Hierarchy comes from tonal surface steps (`surface0` → `surface4`), `0.5.dp` hairline borders, and a subtle `1.dp` top-edge inner highlight (`alpha = 0.07f` dark / `0.7f` light).
4. **Color is information.** Surfaces and chrome are monochrome by default. Accent violet is reserved strictly for primary actions, active navigation, and focus. Green and red are reserved strictly for money direction (`+` income / `−` expense) and budget health status.
5. **Restrained typography.** Maximum two font weights per screen. Large numbers use tight tracking and medium/regular weight rather than heavy bolding, with smaller, lower-opacity currency symbols and minor decimals.
6. **Accessible by construction.** Every interactive target ≥ `48.dp`, WCAG AA contrast (`≥ 4.5:1` body text, `≥ 3.0:1` large text & UI indicators) verified across Dark, AMOLED, and Warm Light themes, plus icon + text redundancy on all color-coded states.

---

## 2. Three-Layer Token Architecture

```text
Primitive Tokens (raw hex, sp, dp, curves)
        │
        ▼
Semantic Tokens (surface0..4, contentPrimary..Disabled, positive, negative, warning)
        │
        ▼
Component Tokens (cardPadding, islandNavHeight, budgetBarHeight, keypadButtonSize)
```

All UI composables read **semantic** and **component** tokens via `PulchiTheme.colors`, `PulchiTheme.typography`, `PulchiTheme.spacing`, `PulchiTheme.shapes`, and `PulchiTheme.motion` — never raw hex literals inside screens.

---

## 3. Color System

### 3.1 Surface & Content Hierarchy

| Semantic Token | Dark (Default) | AMOLED | Warm Light | Role |
|---|---|---|---|---|
| `surface0` | `#08080F` | `#000000` | `#F7F6F3` | Screen canvas |
| `surface1` | `#111118` | `#09090D` | `#FFFFFF` | Navigation bar, bottom sheets, primary cards |
| `surface2` | `#1A1A28` | `#12121A` | `#F0EEE9` | Secondary cards, grouped rows, inputs |
| `surface3` | `#252535` | `#1C1C26` | `#E7E4DD` | Elevated chips, pressed containers, active track |
| `surface4` | `#303044` | `#262634` | `#DDD9D0` | Highest tonal step (tooltip, badge fill) |
| `contentPrimary` | `#F5F5F8` | `#F5F5F8` | `#161622` | Headlines, hero numbers, primary labels |
| `contentSecondary` | `#9494A8` | `#9A9AAE` | `#5C596E` | Supporting labels, subtitles, dates |
| `contentTertiary` | `#6E6E84` | `#74748A` | `#6D697E` | Metadata, currency prefix/suffix, axis labels |
| `contentDisabled` | `#4A4A5E` | `#4E4E62` | `#9E9AAE` | Disabled controls & placeholders |
| `borderHairline` | `#14FFFFFF` (8%) | `#1AFFFFFF` (10%) | `#E2DFD7` | Card hairlines & thin dividers |
| `borderStrong` | `#29FFFFFF` (16%) | `#33FFFFFF` (20%) | `#CCC7BC` | Focused inputs, active chip borders |
| `scrim` | `#B3040408` (70%) | `#CC000000` (80%) | `#59161622` (35%) | Modal backdrop |

### 3.2 Semantic Financial & Status Colors

| Token | Dark / AMOLED | Warm Light | Usage |
|---|---|---|---|
| `positive` | `#1DB87E` | `#0D8558` | Income, positive net balance, on-track budget (`< 70%`) |
| `positiveSubtle` | `#1F1DB87E` (12%) | `#1A0D8558` (10%) | Income pill background |
| `negative` | `#EB5353` | `#C63333` | Expenses, debt, over-budget (`≥ 100%` or `≥ 90%`) |
| `negativeSubtle` | `#1FEB5353` (12%) | `#17C63333` (9%) | Expense/alert pill background |
| `warning` | `#F0A030` | `#A86200` | Approaching budget (`70%–99%`), caution alerts |
| `warningSubtle` | `#1FF0A030` (12%) | `#17A86200` (9%) | Warning badge fill |
| `danger` | `#A32D2D` | `#991F1F` | Destructive confirmation containers |

### 3.3 Curated Accent Palettes (User Selectable)

Default accent is **Pulchi Violet**. Users may switch between 6 luxury-tuned accents or opt into **Material You Dynamic Color** (API 33+, leaving `positive`/`negative`/`warning` fixed for money clarity):

| Preset Name | Primary (`Dark` / `Light`) | Pressed | Subtle Tint |
|---|---|---|---|
| **Pulchi Violet** *(Default)* | `#8B78FF` / `#6753E0` | `#6A5AE0` / `#5240C4` | `#268B78FF` / `#1AECE8FF` |
| **Emerald Mint** | `#1DB87E` / `#0D8558` | `#169666` / `#096944` | `#241DB87E` / `#1A0D8558` |
| **Champagne Gold** | `#D4A853` / `#9E731F` | `#B58B3B` / `#7F5A12` | `#24D4A853` / `#1A9E731F` |
| **Cobalt Ink** | `#5B88FF` / `#355FE0` | `#426EE0` / `#244AC2` | `#245B88FF` / `#1A355FE0` |
| **Rose Quartz** | `#E26D8A` / `#B83E5D` | `#C4526E` / `#962C47` | `#24E26D8A` / `#1AB83E5D` |
| **Monochrome Silver** | `#B8BDCC` / `#3E4252` | `#9AA0B2` / `#2A2E3B` | `#24B8BDCC` / `#1A3E4252` |

### 3.4 Ambient Glow & Inner Top Highlight

- **Hero Ambient Glow:** Radial gradient centered behind the Home hero metric (`Safe to spend today` / balance) and active Savings Goal ring: `accentPrimary.copy(alpha = 0.08f)` fading smoothly to `Color.Transparent` (≤ 8% peak opacity, zero banding). Disabled when Reduce Transparency / high-contrast is desired or on AMOLED if pure black is preferred (`alpha = 0.05f`).
- **Card Inner Highlight:** `Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent))` drawn on the top `1.dp` edge inside cards in Dark/AMOLED mode.

### 3.5 WCAG AA Contrast Verification Matrix

| Pair | Contrast Ratio | Standard | Pass |
|---|---|---|---|
| `#F5F5F8` on `#08080F` (`surface0`) | **18.2 : 1** | ≥ 4.5 : 1 | ✅ AAA |
| `#F5F5F8` on `#1A1A28` (`surface2`) | **14.9 : 1** | ≥ 4.5 : 1 | ✅ AAA |
| `#9494A8` on `#111118` (`surface1`) | **6.1 : 1** | ≥ 4.5 : 1 | ✅ AA |
| `#6E6E84` on `#111118` (`surface1`) | **3.8 : 1** | ≥ 3.0 : 1 (large/UI only) | ✅ AA-Large |
| `#161622` on `#F7F6F3` (`Light surface0`) | **16.7 : 1** | ≥ 4.5 : 1 | ✅ AAA |
| `#5C596E` on `#FFFFFF` (`Light surface1`) | **6.8 : 1** | ≥ 4.5 : 1 | ✅ AA |
| `#1DB87E` (`positive`) on `#1A1A28` | **7.4 : 1** | ≥ 4.5 : 1 | ✅ AAA |
| `#0D8558` (`Light positive`) on `#FFFFFF` | **4.6 : 1** | ≥ 4.5 : 1 | ✅ AA |
| `#EB5353` (`negative`) on `#1A1A28` | **4.9 : 1** | ≥ 4.5 : 1 | ✅ AA |
| `#C63333` (`Light negative`) on `#FFFFFF` | **5.5 : 1** | ≥ 4.5 : 1 | ✅ AA |
| `#F0A030` (`warning`) on `#1A1A28` | **8.2 : 1** | ≥ 4.5 : 1 | ✅ AAA |
| `#A86200` (`Light warning`) on `#FFFFFF` | **4.6 : 1** | ≥ 4.5 : 1 | ✅ AA |
| `#FFFFFF` on `#8B78FF` (`PulchiPurple` button) | **3.5 : 1** | Use `16sp+` bold/semibold OR `#5E4BD8` button fill (`5.7:1`) | ✅ Fix applied below |

> **Audit Catch & Fix:** `#FFFFFF` on `#8B78FF` is `3.5:1` (passes large text `18sp+`, fails small `14sp` button labels). Therefore, **filled primary button backgrounds** use `#6A5AE0` (`PulchiPurpleDark`, **5.1:1** with white text), while `#8B78FF` is used for icons, rings, chart highlights, and text on dark surfaces (**5.8:1** on `#111118`).

---

## 4. Typography & Numeric Formatting

### 4.1 Offline Bundled Fonts (`res/font/`)
Zero GMS downloadable font XMLs. Bundle static `.ttf` files in `app/src/main/res/font/`:
- **UI Family (`DmSansFamily`):** `dm_sans_regular.ttf` (400), `dm_sans_medium.ttf` (500), `dm_sans_semibold.ttf` (600).
- **Numeric / Money Family (`InterNumericFamily`):** `inter_regular.ttf` (400), `inter_medium.ttf` (500), `inter_semibold.ttf` (600) rendered with `fontFeatureSettings = "tnum, lnum"` so digits never shift horizontally during rolling animations or table alignment.

### 4.2 Type Scale

| Token | Font | Weight | Size / LineHeight | Tracking | Usage |
|---|---|---|---|---|---|
| `displayHero` | Inter (`tnum, lnum`) | Medium (500) | `38.sp / 44.sp` | `-0.8.sp` | Home hero balance / Safe-to-spend, Quick-Add amount |
| `displayMedium` | Inter (`tnum, lnum`) | Medium (500) | `28.sp / 34.sp` | `-0.5.sp` | Sub-screen hero totals (Net Worth, Total Debt) |
| `titleLarge` | DM Sans | SemiBold (600) | `22.sp / 28.sp` | `-0.3.sp` | Top-level screen headers |
| `headline` | DM Sans | SemiBold (600) | `18.sp / 24.sp` | `-0.2.sp` | Card & section titles |
| `body` | DM Sans | Regular (400) | `15.sp / 22.sp` | `0.sp` | Transaction titles, settings rows, descriptions |
| `bodyStrong` | DM Sans | Medium (500) | `15.sp / 22.sp` | `0.sp` | Emphasized list labels |
| `label` | DM Sans | Medium (500) | `13.sp / 18.sp` | `0.1.sp` | Chips, tabs, segmented controls, buttons |
| `caption` | DM Sans | Regular (400) | `12.sp / 16.sp` | `0.2.sp` | Timestamps, secondary metadata, axis ticks |

### 4.3 Luxury Money Text Hierarchy (`PulchiMoneyText`)
- Integer part renders at `100%` of the style size and `1.0f` alpha.
- Decimal fraction (e.g., `.50`) and currency symbol (`UZS`, `$`, `€`) render at `0.58×` font size and `0.68f` alpha, aligned cleanly on baseline/superscript depending on locale placement.
- **Privacy Mode:** Smoothly swaps/scrambles characters to `••••` (preserving sign/currency structure optionally, or full `••••`) with a subtle shimmer fade.

---

## 5. Spacing, Shapes & Layout Grid

- **Spacing Tokens (`PulchiSpacing`):** `xxs = 2.dp`, `xs = 4.dp`, `sm = 8.dp`, `md = 12.dp`, `lg = 16.dp`, `xl = 20.dp`, `xxl = 24.dp`, `section = 32.dp`, `hero = 40.dp`, `bottomClearance = 56.dp` (+ nav bar height).
- **Screen Gutters:** `20.dp` horizontal on compact phones (`< 600dp`), centered max-width `680.dp` with `32.dp` gutters on tablets/foldables (`WindowWidthSizeClass.Medium/Expanded`).
- **Shape Scale:** `xs = 6.dp` (heatmap cells), `sm = 10.dp` (category icon boxes), `md = 14.dp` (inputs, buttons, chips), `lg = 18.dp` (standard cards), `xl = 24.dp` (bottom sheets, island nav), `pill = 50%` (progress bars, badges).
- **Safe Areas:** All screens honor `WindowInsets.statusBars`, `WindowInsets.navigationBars`, and `WindowInsets.ime` (keyboard padding on sheets/search).

---

## 6. Component Library Contract (`ui/components/`)

Every component in `ui/components/` must support:
- **States:** `default`, `pressed`, `focused`, `disabled`, `loading`, `error` (where applicable).
- **Themes:** Dark, AMOLED, Warm Light.
- **Previews:** `@Preview` annotations covering Light, Dark, and `fontScale = 2.0f` (360dp width).
- **Accessibility:** `semantics { }` with role, state description, and `48.dp` minimum touch targets.

| Component | Purpose & Key Details |
|---|---|
| `PulchiHeroBalance` | Rolling tabular odometer digits, smaller muted currency/decimals, privacy-mode mask, radial ambient glow. |
| `PulchiStatPill` | Compact metric badge (Income / Expense / Net) with icon + direction arrow + tabular value. |
| `PulchiSurfaceCard` | `0.dp` elevation card, `0.5.dp` hairline border, `1.dp` top inner light gradient, press-scale when clickable. |
| `PulchiSectionHeader` | Title + optional count + trailing `"See all"` action with `48.dp` touch target. |
| `PulchiTransactionRow` | Category icon tile (vector or emoji badge), title/payee, wallet/tag pills, tabular amount, swipe-left delete / swipe-right duplicate. |
| `PulchiSegmentedControl` | Pill container with sliding/morphing indicator (`Snappy` spring), supports 2–4 segments. |
| `PulchiChip` | Filter, tag, template, and wallet selection chips (`>= 48.dp` height target via `minimumInteractiveComponentSize()`). |
| `PulchiBottomSheet` | Edge-to-edge M3 modal sheet with `36×4.dp` drag handle, IME padding, and predictive-back support. |
| `PulchiCalculatorKeypad` | Thumb-zone 4×4 or 4×5 grid supporting `0–9`, `.`, `⌫`, `+ − × ÷`, `=` / `Done`, with live expression preview & tick haptics. |
| `PulchiEmptyState` | Custom minimal Canvas/vector line illustration + calm 1-line title + 1-line CTA. |
| `PulchiShimmer` | Subtle tonal sweep (`>150ms` load guard so fast local queries never flash skeletons). |
| `PulchiToastHost` | Sonner-inspired stacked floating pill toasts (`400ms` settle, swipe-to-dismiss, Undo action button). |
| `PulchiProgressRing` | Animated Canvas arc ring with rounded caps, threshold colors, and center metric. |
| `PulchiBudgetBar` | Linear progress bar + status icon + percentage/status label (never color alone). |
| `PulchiSettingsRow` | Grouped row with vector icon, title, subtitle/current value, trailing chevron/switch. |
| `PulchiDialog` | Minimal surface2 alert/input dialog with clear destructive vs. neutral action contrast. |
| `PulchiIslandNav` | Floating pill bar (`Home`, `Stats`, `Goals`, `Profile` + center `+` FAB), elastic sliding active pill, scroll hide/reveal. |
| **Charts (`ui/components/charts/`)** | Scrubbable `DonutChart`, `BarChart`, `DualLineChart`, `SavingsRateGauge`, `CalendarHeatmap`, `DebtTimelineChart`, `NetWorthLineChart` with `drawWithCache`, finger-drag tooltip + tick haptic, and TalkBack summaries. |
