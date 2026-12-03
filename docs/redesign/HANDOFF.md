# Pulchi 2.0 — Engineering Handoff

- **Branch:** `redesign/pulchi-2`
- **Worktree:** `D:\Projects\Mobile Development\Pulchi\.worktrees\redesign-pulchi-2`
- **Version:** `versionCode = 2`, `versionName = "2.0"` (app name remains strictly **Pulchi**)

## What Was Delivered

### Phase 0 — Foundations & Architecture (`PUL-01` – `PUL-06`)
- `PulchiApplication` implements `Configuration.Provider` with `HiltWorkerFactory`; default WorkManager initializer removed from `AndroidManifest.xml`; `RecurringTransactionWorker`, `MonthlyBudgetAlertWorker` (80%/100%), `DailyReminderWorker`, and `AutoBackupWorker` wired via `WorkScheduler`.
- Bundled offline `dm_sans_variable.ttf` and `inter_variable.ttf` (`tnum, lnum`) fonts; zero GMS downloadable fonts; zero `INTERNET` permission enforced by `OfflineManifestTest`.
- `@JvmInline value class Money(val minorUnits: Long)` and locale-aware `MoneyFormatter`; Room `AppDatabase` upgraded to `version = 3` (`exportSchema = true`) with `MIGRATION_2_3`, default `"Cash"` wallet seeding, and `AppDatabaseMigrationTest`.
- Split repository layer (`TransactionRepository`, `BudgetRepository`, `GoalsRepository`, `WalletRepository`, `CategoryTagRepository`, `BackupRepository`) + pure domain use cases (`CalculateSafeToSpendUseCase`, `ForecastSpendingUseCase`, `SimulateDebtPayoffUseCase`, `CalculateBudgetHealthUseCase`, `CalculateNetWorthUseCase`, `DetectSubscriptionsUseCase`, `GenerateInsightsUseCase`).
- Release signing (`keystore.properties`), R8 minification/shrinking, ProGuard rules, and `:benchmark` Macrobenchmark module (`StartupBenchmark`, `ScrollBenchmark`).

### Phase 1 — Design System & Components (`PUL-07` – `PUL-11`)
- `PulchiTokens.kt` & `PulchiTheme.kt`: Obsidian Dark, optional AMOLED `#000000`, Warm Light `#F7F6F3`, 6 `PulchiAccentPreset`s, optional Material You dynamic color, `pulchiTopHighlight`, `pulchiAmbientGlow`.
- `PulchiMotion.kt` & `PulchiHaptics.kt`: Spring specs + `LocalPulchiReducedMotion` + API 33+ haptic primitives.
- Core components & Canvas charts (`DonutChart`, `BarChart`, `DualLineChart`, `SavingsRateGauge`, `CalendarHeatmap`, `DebtTimelineChart`, `NetWorthLineChart`) with scrubbable tooltips and TalkBack semantics.

### Phase 2 — Screens & Core Features (`PUL-12` – `PUL-21`)
- Redesigned `OnboardingScreen`, `HomeScreen`, `AddEditTransactionSheet`, `TransactionsScreen`, `TransactionDetailScreen`, `BudgetsScreen`, `AnalyticsScreen`, `WalletsScreen`, `GoalsScreen` (Savings 25/50/75/100% milestones + Debt Snowball vs. Avalanche simulator + Recurring skip-next), `SearchScreen` (`>amount`, `<amount`, `#tag`, saved searches), `SettingsScreen`, `CategoryTagManagerScreen`, and `PrivacyPromiseScreen`.
- Wired all routes and `SharedTransitionLayout` in `NavGraph.kt`.

### Phase 3 — Privacy, System Integrations & Localization (`PUL-22` – `PUL-27`)
- `PinCrypto` (PBKDF2-SHA256) + `BiometricPrompt` + `LockScreenOverlay` + `FLAG_SECURE` + auto-lock timeout (`MainActivity` extends `FragmentActivity`).
- Global `LocalPulchiPrivacyMode` (`••••` masking) + accelerometer `ShakeDetector`.
- `.pulchi` zipped JSON backup/restore with optional AES-256-GCM encryption, restore preview, and SAF `AutoBackupWorker`.
- `CsvImportParser` + `CsvImportScreen` + `MonthlyPdfReportGenerator` (`PdfDocument` + `FileProvider`).
- `PulchiGlanceWidget` (Small/Medium/Large), `shortcuts.xml`, and `QuickAddTileService`.
- `values/`, `values-ru/`, `values-uz/` strings + plurals, `locales_config.xml`, and Android 13+ `LocaleManager` picker.

## Verification Status
- `./gradlew testDebugUnitTest --no-daemon`: **Passed** (`MoneyTest`, `AppDatabaseMigrationTest`, `DomainUseCasesTest`, `OfflineManifestTest`, `WorkerLogicTest`, `CalculatorEvaluatorTest`, `SearchFilterTest`, `PinCryptoTest`, `ShakeDetectorTest`, `BackupCryptoTest`, `CsvImportParserTest`, `BreakUiStressTest`).
- `./gradlew assembleRelease --no-daemon`: **Passed** (R8 minified release APK built).
- `./gradlew lintDebug --no-daemon`: **Passed** (0 errors).
- `./gradlew :benchmark:compileBenchmarkKotlin --no-daemon`: **Passed**.
- **Pending on physical device/emulator** (no device attached in this environment): `connectedAndroidTest` & `:benchmark:connectedBenchmarkAndroidTest` and live dark/light UI screenshot capture.
