# Pulchi 2.0 Implementation Plan

> **For agentic workers:** Use `executing-plans` or `subagent-driven-development` on branch `redesign/pulchi-2` in `.worktrees/redesign-pulchi-2`. One commit per ticket (`PUL-01` .. `PUL-34`). Keep `./gradlew assembleDebug testDebugUnitTest` passing at the end of every phase.

**Goal:** Transform Pulchi into a calm, luxury-minimal, feature-complete offline personal finance app (version `2.0`) while preserving 100% offline privacy and zero-loss data migrations.

**Architecture:** Clean MVVM + unidirectional data flow over focused repositories (`TransactionRepository`, `BudgetRepository`, `GoalsRepository`, `WalletRepository`, `CategoryTagRepository`, `BackupRepository`), pure-Kotlin domain use cases with `@JvmInline value class Money(val minorUnits: Long)`, Room v3 (`flo_database`) with exported schemas and tested migrations, DataStore (`flo_prefs`), WorkManager + Hilt, and a token-driven Compose UI + Motion layer.

**Tech Stack:** Kotlin `2.0.21`, Jetpack Compose BOM `2024.12.01`, Material 3, Room `2.6.1`, Hilt `2.51.1`, DataStore `1.1.1`, WorkManager `2.9.1`, Biometric `1.1.0`, Glance `1.1.0`, Macrobenchmark + Baseline Profile, JUnit4 / Compose UI Test.

**Spec:** [SPEC.md](./SPEC.md) · [DESIGN_SYSTEM.md](./DESIGN_SYSTEM.md) · [MOTION.md](./MOTION.md)

## Global Constraints
- **Product naming:** Always **"Pulchi"** in UI, `strings.xml`, and marketing copy; `2.0` is strictly `versionName = "2.0"` (`versionCode = 2`).
- **Zero network:** Merged `AndroidManifest.xml` must contain **no** `INTERNET` permission, no downloadable fonts, no analytics/billing SDKs.
- **Data continuity:** Keep DB name `flo_database` and DataStore name `flo_prefs`. Every schema change requires a tested `Migration` with zero destructive fallback.
- **Money precision:** All amounts stored in SQLite as `Long` minor units (scale `100`), wrapped in `Money(minorUnits: Long)`.
- **Performance & Accessibility:** `graphicsLayer` GPU animations, `drawWithCache` Canvas charts, `48.dp` min touch targets, WCAG AA contrast in Dark / AMOLED / Warm Light, `ANIMATOR_DURATION_SCALE` respect.

## Review Focus (High-Risk Failure Modes)
1. **February / Short-Month Payday Clamping:** `monthStartDay = 28`..`31` in February or leap years must never roll into March or produce `0` days remaining (`daysLeft >= 1`). Pinned by unit tests in `PUL-04`.
2. **Double → Long Migration Precision Loss:** Existing `Double` values like `19.99` or `25000.0` in Room v2 must convert via `CAST(ROUND(col * 100) AS INTEGER)` without floating-point `1998L` drift, and `walletId = NULL` rows must bind to the auto-seeded `"Cash"` wallet. Pinned by `MigrationTestHelper` in `PUL-03`.
3. **Zero-Amount & UZS Large-Number Overflow/Wrap:** Amounts like `999 999 999 999 UZS` (`99_999_999_999_900L` minor units) must not overflow `Long`, crash `BigDecimal`/formatter, or wrap/clip at `fontScale = 2.0f` on `360dp` screens. Pinned in `PUL-04` and `PUL-32`.
4. **Offline Font / Notification Crash on Android 13+:** Removing GMS downloadable fonts must not leave broken `@font/dm_sans_*` references, and scheduling `DailyReminderWorker` without `POST_NOTIFICATIONS` permission must degrade gracefully without throwing `SecurityException`. Pinned in `PUL-01` & `PUL-05`.
5. **Recomposition / Jank & Interruption Bugs:** Scrubbing charts, odometer rolls, and `SharedTransitionLayout` must not trigger layout-phase recompositions or get stuck when interrupted mid-flight. Pinned by Layout Inspector / Macrobenchmark in `PUL-31` & `PUL-33`.

---

## Phased Execution Roadmap

### Phase 0 — Foundations, Data Integrity & Architecture (`PUL-01` – `PUL-07`)
*Exit Gate:* App builds release & debug, `v1→v2→v3` migrations pass, domain unit tests pass, WorkManager workers scheduled, bundled fonts active, no `INTERNET` permission test passes.
- `PUL-01`: Rename `FloApplication` → `PulchiApplication`, wire `Configuration.Provider` + `HiltWorkerFactory`, remove default WorkManager initializer, add `POST_NOTIFICATIONS` permission & runtime gate, wire worker scheduling (`RecurringTransactionWorker`, `DailyReminderWorker`, `MonthlyBudgetAlertWorker`).
- `PUL-02`: Bundle static `dm_sans_*.ttf` & `inter_*.ttf` fonts in `res/font/`, delete GMS `font_certs.xml`, wire `FontFamily` + `tnum, lnum` typography, fix `NavGraph` start destination for `Onboarding`, fix `PulchiIslandNav` theme state bug.
- `PUL-03`: Introduce `Money` value class + `MoneyFormatter` (locale-aware for `$`, `€`, `£`, `₸`, `UZS`, `₩`, `¥`), upgrade Room to **v3** (`exportSchema = true`, `Long` minor-unit columns, `TRANSFER` type, `payee`, `rolloverEnabled`, wallet fields, `celebratedMask`, debt `direction`, `CategoryGroup`, `SavedSearch`, auto-seeded `"Cash"` wallet), write & test `MIGRATION_1_2` and `MIGRATION_2_3`.
- `PUL-04`: Split `BudgetRepository` into 6 focused repositories (`TransactionRepository`, `BudgetRepository`, `GoalsRepository`, `WalletRepository`, `CategoryTagRepository`, `BackupRepository`) and implement + unit-test pure domain use cases (`CalculateSafeToSpendUseCase`, `ForecastSpendingUseCase`, `SimulateDebtPayoffUseCase`, `CalculateBudgetHealthUseCase`, `DetectSubscriptionsUseCase`, `GenerateInsightsUseCase`, `CalculateNetWorthUseCase`, `Money` / `DateUtils` Feb-28 clamping).
- `PUL-05`: Release readiness & Offline Guard — add `keystore.properties` release signing config, enable `isMinifyEnabled = true` + `isShrinkResources = true`, add ProGuard rules, bump `versionCode = 2` / `versionName = "2.0"`, and add automated merged-manifest lint/unit test asserting zero `INTERNET` permission.
- `PUL-06`: Add `:baselineprofile` and `:benchmark` Macrobenchmark modules (cold startup & lazy list scroll benchmarks).

### Phase 1 — Design System, Motion & Core Component Library (`PUL-07` – `PUL-11`)
*Exit Gate:* Complete token-driven theme (Dark, AMOLED, Warm Light, 6 curated accents, optional Material You), `PulchiHaptics`, `PulchiMotion`, and all 17 core UI components with `@Preview`s at Light/Dark/`2×` font scale.
- `PUL-07`: Implement 3-layer `PulchiTheme` tokens (Surface `0..4`, Content hierarchy, 6 Accent presets, Material You dynamic option, AMOLED surface option, WCAG AA verified semantic tokens, ambient glow & top-edge inner highlight modifiers).
- `PUL-08`: Implement `PulchiMotion` (`Snappy`, `Smooth`, `Gentle`, `Momentum`, reduced-motion `ANIMATOR_DURATION_SCALE` detector) and `PulchiHaptics` (`tick`, `confirm`, `threshold`, `success` on API 33+ with toggle).
- `PUL-09`: Build core UI primitives (`PulchiHeroBalance` w/ rolling odometer & privacy blur/mask, `PulchiSurfaceCard`, `PulchiStatPill`, `PulchiSectionHeader`, `PulchiSegmentedControl`, `PulchiChip`, `PulchiEmptyState`, `PulchiShimmer`, `PulchiToastHost` Sonner-style).
- `PUL-10`: Build interactive input & list components (`PulchiTransactionRow` w/ swipe-delete/duplicate, `PulchiBottomSheet`, `PulchiCalculatorKeypad`, `PulchiProgressRing`, `PulchiBudgetBar`, `PulchiSettingsRow`, `PulchiDialog`, `PulchiIslandNav` w/ elastic indicator & scroll hide).
- `PUL-11`: Rebuild all Canvas charts in `ui/components/charts/` (`DonutChart`, `BarChart`, `DualLineChart`, `SavingsRateGauge`, `CalendarHeatmap`, `DebtTimelineChart`, `NetWorthLineChart`) with `drawWithCache`, interactive finger scrubbing + tooltip + tick haptic, period morphing, and TalkBack summaries.

### Phase 2 — Screen-by-Screen Redesign & Core Features (`PUL-12` – `PUL-21`)
*Exit Gate:* Every primary & pushed screen redesigned end-to-end with `SharedTransitionLayout`, Predictive Back, and dark/light/AMOLED parity.
- `PUL-12`: **Onboarding** (3 calm steps: Privacy Promise → Currency & Payday → Optional First Budget, parallax vector art).
- `PUL-13`: **Home Screen** (Hero Safe-to-Spend / Balance toggleable, cycle progress ring w/ ambient glow, tilted Wallets carousel, Insight strip, Upcoming Bills preview, day-grouped recent transactions, overscroll math easter egg).
- `PUL-14`: **Quick-Add Sheet** (Full-height thumb-zone calculator keypad, Expense/Income/Transfer pill, 1-tap Templates row, smart on-device category ranking, wallet/tag/split-transaction support, save drop-in animation).
- `PUL-15`: **Transactions & Transaction Detail** (Sticky month header, collapsible filter bar, day subtotals, swipe delete/duplicate, multi-select, `SharedTransitionLayout` → `TransactionDetailScreen` with split breakdown & edit/duplicate/delete).
- `PUL-16`: **Budgets Screen** (Overall budget ring, Budget Health Score 0–100 + explanation, 50/30/20 preset wizard, per-category rollover toggle, accessible icon+text states, inline edit sheet).
- `PUL-17`: **Stats / Analytics Screen** (Period switcher `W/M/C/Y/Custom`, Net Worth trend card, Insight cards carousel, scrubbable Donut/Bar/DualLine/Gauge/Heatmap, Spend Velocity w/ confidence band, Top Payees list).
- `PUL-18`: **Wallets & Multi-Currency** (`WalletsScreen` & `WalletDetailScreen`: drag-to-reorder cards, full CRUD, archive, offline manual exchange rates to base currency, 1-tap Wallet Transfer).
- `PUL-19`: **Goals Hub, Savings & Debts** (Segmented `Savings | Debts | Recurring` hub; Savings projected completion + 25/50/75/100% Canvas confetti celebration; Debts split `I owe` / `Owed to me` + **Snowball vs. Avalanche Payoff Simulator**; Recurring "Skip next" + pause/resume).
- `PUL-20`: **Advanced Search** (Instant search with `>amount`, `#tag`, wallet, category, date range, saved/recent searches, highlighted matches).
- `PUL-21`: **Profile / Settings, Categories & Tags** (Grouped iOS-calm rows, Appearance sheet w/ AMOLED/Accents/Material You, Category Groups & vector/emoji icon picker, Tag Manager, "Your data never leaves this phone" Privacy Promise screen).

### Phase 3 — Privacy Moat, System Integrations & Localization (`PUL-22` – `PUL-27`)
*Exit Gate:* Biometric/PIN lock, Privacy Mode, `.pulchi` encrypted backup/restore, CSV import + PDF monthly report, Glance widgets, Quick Settings Tile, App Shortcuts, and EN/RU/UZ localization complete.
- `PUL-22`: **Biometric & In-App PIN Lock + `FLAG_SECURE`** (System biometric prompt + optional 4/6-digit salted PBKDF2 PIN, configurable background timeout, optional blurred switcher/screenshot protection).
- `PUL-23`: **Privacy Mode** (Home eye toggle + optional accelerometer shake-to-hide masking all amounts as `••••`).
- `PUL-24`: **`.pulchi` Backup & Restore + Auto-Backup** (SAF export/import of zipped DB+prefs JSON, optional passphrase AES-256-GCM encryption, restore preview diff, WorkManager periodic SAF auto-backup).
- `PUL-25`: **CSV Import Wizard & Local PDF Monthly Report** (Column-mapping CSV importer, clean `PdfDocument` monthly summary + category breakdown report shared via `FileProvider`).
- `PUL-26`: **Glance Widgets, App Shortcuts & Quick Settings Tile** (Small/Medium/Large Glance widgets with Material You + dark palette, launcher shortcuts for Add Expense/Income, `PulchiAddTileService`).
- `PUL-27`: **Localization (EN / RU / UZ Latin)** (Extract all strings & plurals, translate `values-ru` and `values-uz`, wire Android 13+ per-app language selector).

### Phase 4 — Hardening, Stress Testing, Benchmarks & Release Prep (`PUL-28` – `PUL-32`)
*Exit Gate:* All verification criteria in `SPEC.md §6` met, screenshots & benchmarks recorded, Play Store assets & docs updated.
- `PUL-28`: **UI Stress & Accessibility Audit (`break-ui`)** (Test 0 & 10,000 transactions, `999 999 999 999 UZS`, 40-char names, 50 categories, Feb-28 cycle, `fontScale = 2.0f`, `360dp` & tablet widths, RTL sanity, TalkBack, Animations Off).
- `PUL-29`: **Animation & Performance Pass (`review-animations`, `animation-performance`, Macrobenchmark)** (Profile recompositions in Layout Inspector, run Macrobenchmark, generate Baseline Profile, record results in `docs/redesign/PERF.md`).
- `PUL-30`: **Full Verification Suite & Screenshots** (Run `./gradlew assembleRelease lint test connectedAndroidTest`, capture before/after Dark & Light screenshots in `docs/redesign/screens/`).
- `PUL-31`: **Documentation & Play Store Assets** (Update `README.md` removing `#00E5A0`, add `CHANGELOG.md` for `2.0`, regenerate `Playmarket/final-assets/` via `Playmarket/generate_play_assets.ps1`).
- `PUL-32`: **Handoff & PR Readiness** (Write `docs/redesign/HANDOFF.md` and prepare PR summary with migration notes and screenshots).
