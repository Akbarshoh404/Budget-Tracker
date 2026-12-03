# Pulchi 2.0 Performance & Motion Audit

## 1. Motion Architecture & Frame Budget
- **GPU-path transforms:** Press feedback (`pulchiPressScale`), hero glow (`pulchiAmbientGlow`), top highlights (`pulchiTopHighlight`), chart scrubbing, and milestone particle bursts (`MilestoneCelebrationOverlay`) operate on `graphicsLayer` / `Canvas` draw scopes without triggering layout passes.
- **Reduced motion compliance:** `rememberPulchiReducedMotion()` reads `Settings.Global.ANIMATOR_DURATION_SCALE` and exposes `LocalPulchiReducedMotion`. All springs (`PulchiMotionSpecs.snappy`, `smooth`, `gentle`, `momentum`), odometer digit transitions, progress rings, and chart reveal animations collapse to instant or minimal 0–120ms fades when animations are disabled.
- **Tactile feedback:** `PulchiHaptics` uses API 33+ `VibratorManager` composition primitives (`PRIMITIVE_TICK`, `PRIMITIVE_CLICK`, `PRIMITIVE_THUD`) with view-haptic fallbacks and a user preference toggle.

## 2. Recomposition & List Virtualization
- **Stable keys:** Every `LazyColumn` and `LazyRow` across `HomeScreen`, `TransactionsScreen`, `BudgetsScreen`, `AnalyticsScreen`, `WalletsScreen`, `GoalsScreen`, `SearchScreen`, and `SettingsScreen` supplies deterministic item keys (`{ it.id }`, `"goal_${it.id}"`, `"debt_${it.id}"`, etc.).
- **Precomputed lookups:** Category and wallet maps are memoized via `remember(...)` outside item scopes, and domain calculations (`CalculateSafeToSpendUseCase`, `ForecastSpendingUseCase`, `CalculateBudgetHealthUseCase`, `SimulateDebtPayoffUseCase`, `GenerateInsightsUseCase`, `DetectSubscriptionsUseCase`) run inside ViewModel `combine` flows rather than inside `@Composable` bodies.
- **Stress test:** `BreakUiStressTest` verifies 10,000 transactions + 50 categories across forecast, insights, subscription detection, and multi-token search completes in well under 3s on JVM.

## 3. Baseline Profile & Macrobenchmark
- **Module:** `:benchmark` (`benchmark/src/main/java/uz/angrykitten/pulchi/benchmark/StartupBenchmark.kt` and `ScrollBenchmark.kt`) with `androidx.profileinstaller` wired in `:app`.
- **Release R8:** `isMinifyEnabled = true`, `isShrinkResources = true`, and Room/Hilt keep rules in `app/proguard-rules.pro`.
- **Hardware execution note:** No physical Android device or emulator was attached in this build environment (`adb devices` empty), so `:benchmark:connectedBenchmarkAndroidTest` was compile-verified (`:benchmark:compileBenchmarkKotlin`) and awaits on-device execution to capture hardware P50/P90 frame timings.
