# Pulchi — Complete Project & Design System Documentation

> **Version:** `2.0` (`versionCode = 2`, `versionName = "2.0"`)  
> **Platform:** Android 13+ (`minSdk = 33`, `targetSdk = 36`)  
> **Stack:** Kotlin 2.0.21 · Jetpack Compose + Material 3 · Room v3 · DataStore · Hilt · WorkManager · Glance  
> **Core Promise:** 100% offline, zero accounts, zero paywalls, zero `INTERNET` permission.

---

## 1. Product Philosophy & Non-Negotiables

**Pulchi** is an offline-first, zero-auth personal finance tracker designed around **"Quiet luxury for your money."**

1. **Zero `INTERNET` permission:** `AndroidManifest.xml` never declares `android.permission.INTERNET` (enforced by `OfflineManifestTest`). No analytics SDKs, no remote font fetches, no cloud sync.
2. **Zero accounts & zero paywalls:** Every feature ships unlocked out of the box.
3. **No data loss:** Room schema changes ship with tested migrations (`MIGRATION_2_3`) and `exportSchema = true` (`app/schemas/`).
4. **Integer money precision:** All monetary values are stored in SQLite as `Long` minor units (scale `100`) wrapped in `@JvmInline value class Money(val minorUnits: Long)` — never floating-point `Double` for storage.
5. **Accessibility & reduced motion:** 48dp touch targets, TalkBack semantics, color + icon + text budget states, and automatic `ANIMATOR_DURATION_SCALE` reduced-motion support.

---

## 2. Design System (`ui/theme/`, `ui/motion/`, `ui/components/`)

### 2.1 Color Architecture (`PulchiTokens.kt`)
Pulchi uses a 3-layer semantic token model (`PulchiSemanticColors`) supporting **Dark**, **AMOLED Pure Black**, **Warm Light**, **System**, **6 curated Accent Presets**, and optional **Android 12+ Material You** dynamic color.

| Semantic Token | Dark (`#08080F`) | AMOLED (`#000000`) | Warm Light (`#F7F6F3`) | Role |
|---|---|---|---|---|
| `surface0` | `#08080F` | `#000000` | `#F7F6F3` | App canvas / background |
| `surface1` | `#111118` | `#09090D` | `#FFFFFF` | Primary cards, bottom nav capsule, sheets |
| `surface2` | `#1A1A28` | `#12121A` | `#F0EEE9` | Elevated cards, chips, keypad keys |
| `surface3` | `#252535` | `#1C1C26` | `#E7E4DD` | Progress tracks, pressed states |
| `surface4` | `#303044` | `#262634` | `#DDD9D0` | Highest elevation surfaces |
| `contentPrimary` | `#F5F5F8` | `#F5F5F8` | `#161622` | Headlines, primary labels, amounts |
| `contentSecondary` | `#9494A8` | `#9A9AAE` | `#5C596E` | Subtitles, secondary labels |
| `contentTertiary` | `#6E6E84` | `#74748A` | `#6D697E` | Hints, inactive nav icons, captions |
| `contentDisabled` | `#4A4A5E` | `#4A4A5E` | `#9E9AAE` | Disabled controls |
| `positive` | `#1DB87E` | `#1DB87E` | `#0D8558` | Income, savings, positive net worth |
| `negative` | `#EB5353` | `#EB5353` | `#C63333` | Expenses, over-budget, liabilities |
| `warning` | `#F0A030` | `#F0A030` | `#A86200` | Approaching budget threshold (80%+) |
| `danger` | `#A32D2D` | `#A32D2D` | `#991F1F` | Critical alerts |
| `borderHairline` | `14% White` | `10% White` | `#E2DFD7` | Card & dock hairline borders |
| `borderStrong` | `29% White` | `20% White` | `#CCC7BC` | Focused outlines |
| `topHighlight` | `12% White` | `12% White` | `70% White` | 1px top inner specular highlight |

#### 6 Curated Accent Presets (`PulchiAccentPreset`)
| Preset | Dark Primary | Light Primary | Dark Button Fill | Light Button Fill |
|---|---|---|---|---|
| **Pulchi Violet** (Default) | `#8B78FF` | `#6753E0` | `#6A5AE0` | `#5A46D1` |
| **Emerald Mint** | `#1DB87E` | `#0D8558` | `#139464` | `#0B734C` |
| **Champagne Gold** | `#D4A853` | `#9E731F` | `#9E731F` | `#876015` |
| **Cobalt Ink** | `#5B88FF` | `#355FE0` | `#3B66E0` | `#2B51C7` |
| **Rose Quartz** | `#E26D8A` | `#B83E5D` | `#B83E5D` | `#9E304C` |
| **Monochrome Silver** | `#B8BDCC` | `#3E4252` | `#4B5063` | `#2D313E` |

### 2.2 Bundled Offline Typography (`PulchiTheme.kt`)
Zero runtime font downloads. Two bundled variable `.ttf` fonts in `app/src/main/res/font/`:
- **`dm_sans_variable.ttf` (`DmSans`)**: UI, headings, labels, body copy (`400`–`600`).
- **`inter_variable.ttf` (`InterNumeric`)**: Display numbers with `fontFeatureSettings = "tnum, lnum"` (tabular lining numerals so digits never jitter during odometer/scrub animations).

| Style | Font | Weight | Size / Line Height | Tracking |
|---|---|---|---|---|
| `displayLarge` | `InterNumeric` | Medium | `38sp / 44sp` | `-0.8sp` |
| `displayMedium` | `InterNumeric` | Medium | `28sp / 34sp` | `-0.5sp` |
| `displaySmall` | `InterNumeric` | Medium | `24sp / 30sp` | `-0.4sp` |
| `headlineLarge` | `DmSans` | SemiBold | `24sp / 30sp` | `-0.3sp` |
| `headlineMedium` | `DmSans` | SemiBold | `22sp / 28sp` | `-0.3sp` |
| `headlineSmall` | `DmSans` | SemiBold | `18sp / 24sp` | `-0.2sp` |
| `titleLarge` | `DmSans` | SemiBold | `18sp / 24sp` | `0sp` |
| `titleMedium` | `DmSans` | Medium | `16sp / 22sp` | `0sp` |
| `bodyLarge` | `DmSans` | Normal | `15sp / 22sp` | `0sp` |
| `bodyMedium` | `DmSans` | Normal | `14sp / 20sp` | `0sp` |
| `bodySmall` | `DmSans` | Normal | `13sp / 18sp` | `0sp` |
| `labelLarge` | `DmSans` | Medium | `13sp / 18sp` | `+0.1sp` |
| `labelMedium` | `DmSans` | Medium | `12sp / 16sp` | `+0.1sp` |
| `labelSmall` | `DmSans` | Normal | `11sp / 16sp` | `+0.2sp` |

### 2.3 Spacing, Elevation & Modifiers
- `PulchiSpacing`: `xxs = 2dp`, `xs = 4dp`, `sm = 8dp`, `md = 12dp`, `lg = 16dp`, `xl = 20dp`, `xxl = 24dp`, `section = 32dp`, `hero = 40dp`, `bottomClearance = 56dp`.
- Visual modifiers in `PulchiTheme.kt`: `pulchiTopHighlight`, `pulchiAmbientGlow`, `pulchiPressScale` (`graphicsLayer` GPU-only scale).

### 2.4 Motion & Haptics (`PulchiMotion.kt`, `PulchiHaptics.kt`)
- **Spring specs (`PulchiMotionSpecs`)**:
  - `snappy()`: `dampingRatio = 0.85f, stiffness = 600f`
  - `smooth()`: `dampingRatio = 0.90f, stiffness = 380f`
  - `gentle()`: `dampingRatio = 1.00f, stiffness = 200f`
  - `momentum()`: `dampingRatio = 0.80f, stiffness = 360f`
- **Easing**: `EnterEasing = CubicBezierEasing(0.23f, 1.0f, 0.32f, 1.0f)` (`240ms`), `ExitEasing = CubicBezierEasing(0.32f, 0.72f, 0.0f, 1.0f)` (`180ms`).
- **Reduced motion**: `LocalPulchiReducedMotion` disables/shortens motion when `ANIMATOR_DURATION_SCALE == 0f`.
- **Tactile haptics (`PulchiHaptics`)**: API 33+ `VibratorManager` primitives (`tick`, `confirm`, `threshold`, `success`) with view-haptic fallbacks and a Settings toggle.

### 2.5 Vector Iconography (`PulchiIconMapper.kt`)
All categories, wallets, goals, and recurring rules render crisp Material Rounded vector icons (`Icons.Rounded.*`) rather than emojis:
- **Wallets**: `CASH` → `Payments`, `CARD` → `CreditCard`, `SAVINGS` → `Savings`, `CUSTOM` → `AccountBalanceWallet`.
- **Categories**: `Bills` → `Bolt`, `Education` → `School`, `Entertainment` → `SportsEsports`, `Coffee` → `LocalCafe`, `Groceries` → `ShoppingCart`, `Food` → `Restaurant`, `Transport` → `DirectionsCar`, `Fitness` → `FitnessCenter`, `Health` → `MedicalServices`, `Shopping` → `ShoppingBag`, `Travel` → `Flight`, `Home` → `Home`, `Subscriptions` → `Subscriptions`, `Salary` → `Work`, `Freelance` → `LaptopMac`, `Gift` → `CardGiftcard`, `Investment` → `TrendingUp`, `Transfer` → `SwapHoriz`, fallback → `Category`.

### 2.6 Floating Navigation Bar (`PulchiIslandNav` in `NavGraph.kt`)
- Unified 5-slot floating glass capsule (`height = 66dp`, `RoundedCornerShape(32dp)`): `Home`, `Stats`, centered `+` squircle FAB (`48dp`, `RoundedCornerShape(18dp)`), `Goals`, `Profile`.
- **Liquid-stretching indicator pill**: Two staggered `Animatable` edges (`pillStartPx` / `pillEndPx`) where the leading edge animates at `stiffness = 520f` and the trailing edge at `stiffness = 270f`, smoothly stretching across tabs.
- **Tab micro-animations**: `Crossfade` between `Icons.Outlined.*` and `Icons.Rounded.*`, `1.14x` spring scale, `-3px` lift, and `animateColorAsState`.
- **Center Quick-Add button**: Gradient `accentPrimary → accentButtonFill`, `0.86f` spring press scale, and `90°` `+` rotation on press.

### 2.7 Reusable Components & Charts (`ui/components/`)
- **Display & Layout**: `PulchiSurfaceCard`, `PulchiHeroBalance` / `PulchiMoneyText` (baseline-aligned odometer + `••••` privacy mask), `PulchiStatPill`, `PulchiSectionHeader`, `PulchiSegmentedControl`, `PulchiChip`, `PulchiEmptyState`, `PulchiShimmer`, `PulchiToastHost`, `PulchiOverlays` (`PulchiBottomSheet`, `PulchiDialog`).
- **Interactive Controls**: `PulchiTransactionRow`, `PulchiCalculatorKeypad` (`+ − × ÷ =` + `CalculatorEvaluator`), `PulchiProgressRing`, `PulchiBudgetBar`, `PulchiSettingsRow`.
- **Canvas Charts**: `DonutChart`, `BarChart`, `DualLineChart`, `SavingsRateGauge`, `CalendarHeatmap`, `DebtTimelineChart`, `NetWorthLineChart` (scrubbable touch tooltips + tick haptics + TalkBack semantics).

---

## 3. Technical Architecture

### 3.1 Modules
- **`:app`**: Application code, Compose UI, Room, Hilt, WorkManager, Glance widgets, unit tests.
- **`:benchmark`**: Macrobenchmark (`StartupBenchmark`, `ScrollBenchmark`) + `profileinstaller`.

### 3.2 Data Layer (`data/`)
- **Room Database v3 (`AppDatabase.kt`)**:
  - 12 entities: `Transaction`, `Category`, `CategoryGroup`, `BudgetLimit`, `Wallet`, `RecurringTransaction`, `SavingsGoal`, `Debt`, `TransactionTemplate`, `Tag`, `TransactionTag`, `SavedSearch`.
  - `MIGRATION_2_3`: Migrates legacy amounts to `Long` minor units, adds new tables/columns (`CategoryGroup`, `SavedSearch`, `rolloverEnabled`, `celebratedMask`, `direction`, `transferTargetWalletId`, `transferFeeMinor`, `splitGroupId`, `parentId`), seeds default `"Cash"` wallet, and binds legacy `walletId = NULL` transactions to it.
- **Repositories (`data/repository/`)**:
  - `TransactionRepository`, `BudgetRepository`, `GoalsRepository`, `WalletRepository`, `CategoryTagRepository`, `BackupRepository`.
- **DataStore (`UserPreferences.kt`)**:
  - Stores appearance, currency, cycle start day, hero mode, privacy/shake settings, PIN hash/salt, biometric/auto-lock/`FLAG_SECURE`, notification schedule, and SAF auto-backup URI.

### 3.3 Domain Layer (`domain/`)
- **Pure Use Cases (`domain/usecase/`)**:
  - `CalculateSafeToSpendUseCase`: `(budget or cycleIncome - cycleExpenses) / remainingDays`.
  - `ForecastSpendingUseCase`: Spend velocity projection with confidence band.
  - `CalculateBudgetHealthUseCase`: `0–100` budget health score + tier (`EXCELLENT`, `ON_TRACK`, `CAUTION`, `CRITICAL`).
  - `CalculateNetWorthUseCase`: Aggregates active wallets, savings goals, and debts (`I_OWE` vs `OWED_TO_ME`).
  - `SimulateDebtPayoffUseCase`: Compares **Snowball** vs **Avalanche** payoff timelines and interest saved.
  - `DetectSubscriptionsUseCase`: Identifies repeating charges on-device.
  - `GenerateInsightsUseCase`: Generates rule-based financial insights (category spikes, weekend ratio, subscription counts).

### 3.4 Background Workers (`worker/`)
Wired via `PulchiApplication` (`Configuration.Provider` + `HiltWorkerFactory`) and `WorkScheduler`:
- `RecurringTransactionWorker` (daily due posting)
- `MonthlyBudgetAlertWorker` (daily 80% & 100% budget alerts)
- `DailyReminderWorker` (scheduled user-chosen time with `POST_NOTIFICATIONS` runtime permission)
- `AutoBackupWorker` (daily `.pulchi` SAF snapshot)

---

## 4. Screens & User Flows (`ui/screens/`)

1. **Onboarding (`onboarding/OnboardingScreen.kt`)**: 3-step `HorizontalPager` (Privacy Promise, Currency & Cycle Start Day, Optional First Budget). Gated by `hasCompletedOnboarding`.
2. **Home (`home/HomeScreen.kt`)**: Safe-to-Spend / Balance hero + cycle ring + expandable formula, In/Out stat pills, Monthly budget bar, Wallets carousel, on-device insights, upcoming recurring bills, privacy toggle, and day-grouped recent activity.
3. **Quick-Add / Edit (`transactions/AddEditTransactionScreen.kt`)**: `Expense | Income | Transfer`, calculator keypad (`+ − × ÷ =`), 1-tap `Clear` button, templates, smart keyword-ranked category icons, wallet & date pickers, tags, payee/note, 50/50 splits, and Delete button (header + bottom) when editing.
4. **Transactions & Detail (`transactions/TransactionsScreen.kt`, `TransactionDetailScreen.kt`)**: Month/type filters, day-grouped ledger with daily net totals, swipe delete/duplicate, multi-select bulk delete, and full detail screen.
5. **Budgets (`budgets/BudgetsScreen.kt`)**: Budget Health Score (`0–100`), 50/30/20 allocation wizard, per-category limits + rollover toggle, color+icon+text states, and detected subscriptions.
6. **Stats / Analytics (`analytics/AnalyticsScreen.kt`)**: Period switcher (`W / M / C / Y / Custom`), Net Worth card + trend line, insight cards, scrubbable charts, spend velocity forecast confidence band, and Top Payees.
7. **Wallets (`wallets/WalletsScreen.kt`)**: Multi-currency wallet CRUD (`Cash`, `Card`, `Savings`, `Custom`), manual exchange rates, reorder, archive/unarchive, and 1-tap transfer.
8. **Goals Hub (`goals/GoalsScreen.kt`)**: Segmented `Savings | Debts | Recurring` hub:
   - *Savings*: Progress rings, projected completion date, deposits, and Canvas particle celebrations at `25% / 50% / 75% / 100%`.
   - *Debts*: `I owe` vs `Owed to me` split + interactive Snowball vs. Avalanche payoff simulator (`DebtTimelineChart`).
   - *Recurring*: Pause/resume and **Skip next** occurrence (plus standalone `RecurringTransactionsScreen`).
9. **Search (`search/SearchScreen.kt`)**: Supports `>amount`, `<amount`, `#tag`, type/wallet/date-range filters, Saved Searches, and highlighted text matches.
10. **Profile & Settings (`settings/`)**:
    - `SettingsScreen.kt`: Appearance sheet (Dark/Light/System, AMOLED, 6 accents, Material You, Hero mode, Haptics), Language picker (System / EN / RU / UZ Latin), Privacy Mode + Shake-to-hide, Currency & Cycle day, Daily Reminder, Sample Data / Clear Data.
    - `CategoryTagManagerScreen.kt`: Category Groups, Categories, and Tags CRUD.
    - `SecuritySettingsScreen.kt` + `LockScreenOverlay.kt`: Biometric/Device Credential, 4/6-digit salted PBKDF2 PIN (`PinCrypto`), auto-lock timeout, `FLAG_SECURE`.
    - `BackupRestoreScreen.kt`: AES-256-GCM `.pulchi` export (`BackupCrypto`), restore preview, SAF auto-backup, and local `PdfDocument` Monthly Report via `FileProvider`.
    - `CsvImportScreen.kt`: Column-mapping CSV import wizard (`CsvImportParser`).
    - `PrivacyPromiseScreen.kt`: Offline privacy commitment breakdown.

---

## 5. System Integrations & Localization

- **Glance Home Widgets (`widget/PulchiGlanceWidget.kt`)**: Responsive Small (Today's spend), Medium (Safe-to-spend + Quick Add), and Large (Safe-to-spend, budget %, last 3 transactions).
- **App Shortcuts (`res/xml/shortcuts.xml`)**: Long-press launcher shortcuts for `Add expense` and `Add income`.
- **Quick Settings Tile (`widget/QuickAddTileService.kt`)**: Opens Quick-Add directly from Android Quick Settings.
- **Localization (`values/`, `values-ru/`, `values-uz/`, `locales_config.xml`)**: English, Russian, and Uzbek (Latin) strings + quantity plurals, selectable in-app via Android 13+ `LocaleManager`.

---

## 6. Verification & Tests (`app/src/test/`)

- **Unit & Integration Suites**: `MoneyTest`, `AppDatabaseMigrationTest`, `DomainUseCasesTest`, `OfflineManifestTest`, `WorkerLogicTest`, `CalculatorEvaluatorTest`, `SearchFilterTest`, `PinCryptoTest`, `ShakeDetectorTest`, `BackupCryptoTest`, `CsvImportParserTest`, `BreakUiStressTest`.
- **Additional Docs**: See `docs/redesign/` (`SPEC.md`, `DESIGN_SYSTEM.md`, `MOTION.md`, `PLAN.md`, `TICKETS.md`, `PERF.md`, `HANDOFF.md`) and `CHANGELOG.md`.
