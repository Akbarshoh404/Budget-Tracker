# Pulchi — Product & Technical Specification (Version 2.0)

> **Branding Rule:** The product name is **Pulchi** everywhere in UI, store copy, and metadata. **`2.0` is strictly the release version** (`versionCode = 2`, `versionName = "2.0"`), never part of the app name or marketing title.  
> **Companion Docs:** [DESIGN_SYSTEM.md](./DESIGN_SYSTEM.md) · [MOTION.md](./MOTION.md) · [PLAN.md](./PLAN.md) · [TICKETS.md](./TICKETS.md)

---

## 1. Mission & Non-Negotiables

Turn Pulchi into a **calm, minimal, quiet-luxury personal finance app** that matches market leaders feature-for-feature while remaining **100% offline, 100% free, and zero-account**.

### Non-Negotiables
1. **Zero `INTERNET` permission.** Enforced by a unit/lint check failing the build if `android.permission.INTERNET` appears in the merged `AndroidManifest.xml`. No network calls, no telemetry/analytics SDKs, no Google Play Billing, no runtime downloadable fonts.
2. **Zero accounts / sign-up.** Opens directly into fast setup (onboarding on first run) and instant cash management.
3. **Zero data loss.** Room schema keeps `flo_database` and DataStore keeps `flo_prefs`. Every schema bump ships with a non-destructive `Migration` (`v1 → v2 → v3`) verified against exported Room schema JSONs.
4. **60/120 fps performance.** Animations stay on the GPU path (`graphicsLayer { }`), Canvas charts cache paths via `drawWithCache`, cold start `< 500ms` (Macrobenchmark verified), `0` janky frames on scroll.
5. **Accessibility.** `48.dp` minimum touch targets, TalkBack content descriptions & semantics, WCAG AA contrast across Dark / AMOLED / Warm Light, dynamic font scaling (`1×`–`2×`), RTL sanity, and `ANIMATOR_DURATION_SCALE` / Remove Animations support.
6. **100% Free.** All P0 + P1 features ship unlocked with no paywall or billing dependencies. P2 features are explicitly deferred to `2.1`.

---

## 2. Foundation Fixes (Phase 0)

| Area | Current Gap | Target Implementation |
|---|---|---|
| **Application & Workers** | `FloApplication` doesn't implement `Configuration.Provider`; workers aren't scheduled | Rename `FloApplication` → `PulchiApplication` implementing `Configuration.Provider` with `HiltWorkerFactory`; disable default `WorkManagerInitializer` in `AndroidManifest.xml`; enqueue `RecurringTransactionWorker` (daily unique), `DailyReminderWorker` (user-selected hour/min), and `MonthlyBudgetAlertWorker` (daily check at 80% & 100% thresholds); handle `POST_NOTIFICATIONS` runtime permission cleanly on Android 13+. |
| **Onboarding Routing** | `NavGraph` always starts at `Screen.Home` | Gate initial start destination on `hasCompletedOnboarding` (awaited via Splash / initial state so there is zero home flash). |
| **Bundled Offline Fonts** | `res/font/dm_sans_*.xml` use GMS downloadable fonts; `PulchiTypography` uses `FontFamily.Default` | Replace XMLs with bundled static `.ttf` files (`dm_sans_regular/medium/semibold.ttf` + `inter_regular/medium/semibold.ttf` for `tnum, lnum` money numerals). Delete `font_certs.xml`. |
| **Theme Nav Bug** | `PulchiIslandNav` checks `isSystemInDarkTheme()` instead of resolved `PulchiTheme` state | Provide `LocalPulchiDarkTheme` / `PulchiTheme.colors` from `PulchiTheme` so Dark / Light / System / AMOLED apply uniformly everywhere including system bars. |
| **Money Precision** | All amounts are `Double` | Introduce `@JvmInline value class Money(val minorUnits: Long)` (uniform scale `100`, so `$12.34` = `1234L`, `25 000 UZS` = `2500000L`), plus safe arithmetic/formatting helpers. Migrate all Room columns from `REAL` to `INTEGER` (`Long`) via `ROUND(col * 100)` in `MIGRATION_2_3`. |
| **Repository & Domain** | Single `BudgetRepository` wraps 9 DAOs; calculations live in ViewModels | Split into focused repositories: `TransactionRepository`, `BudgetRepository`, `GoalsRepository`, `WalletRepository`, `CategoryTagRepository`, `BackupRepository`. Add pure-Kotlin domain use cases (`CalculateSafeToSpendUseCase`, `ForecastSpendingUseCase`, `SimulateDebtPayoffUseCase`, `GenerateInsightsUseCase`, `DetectSubscriptionsUseCase`, `CalculateBudgetHealthUseCase`, `CalculateNetWorthUseCase`) with comprehensive unit tests. |
| **Release & Baseline Profile** | `release` uses debug signing, `isMinifyEnabled = false` | Read `keystore.properties` (gitignored, safe fallback if absent locally), enable `isMinifyEnabled = true` + `isShrinkResources = true`, configure ProGuard/R8 rules for Room/Hilt/Serialization, and add `:baselineprofile` + `:benchmark` modules. |

---

## 3. Room v3 Database Schema & Migration (`v2 → v3`)

Database name remains `flo_database`. Export schemas (`exportSchema = true`) to `app/schemas/` for automated migration testing.

### Schema Changes in Version 3
1. **All monetary columns converted from `Double` (`REAL`) to `Long` (`INTEGER` minor units, scale 100):**
   - `transactions.amountMinor` (plus `type` now supports `INCOME`, `EXPENSE`, `TRANSFER`)
   - `transactions.transferTargetWalletId: Long?` (for first-class wallet transfers, excluded from Income/Expense totals)
   - `transactions.transferFeeMinor: Long = 0` (optional transfer fee)
   - `transactions.payee: String = ""` (extracted/entered merchant or payee)
   - `budget_limits.monthlyLimitMinor`, `budget_limits.rolloverEnabled: Boolean = false`
   - `wallets.startingBalanceMinor`, `wallets.exchangeRateToBase: Double = 1.0`, `wallets.sortOrder: Int = 0`, `wallets.isArchived: Boolean = false`, `wallets.type: String = "CASH"` (`CASH`, `CARD`, `SAVINGS`, `CUSTOM`), `wallets.colorHex: String = "#8B78FF"`
   - `recurring_transactions.amountMinor`
   - `savings_goals.targetAmountMinor`, `savings_goals.savedAmountMinor`, `savings_goals.celebratedMask: Int = 0` (bitmask for 25/50/75/100% milestones)
   - `debts.totalAmountMinor`, `debts.remainingAmountMinor`, `debts.direction: String = "I_OWE"` (`I_OWE` / `OWED_TO_ME`)
   - `transaction_templates.amountMinor`, `transaction_templates.walletId: Long?`
2. **New Entities:**
   - `category_groups` (`id`, `name`, `sortOrder`) + `categories.groupId: Long?`, `categories.iconKey: String?` (curated vector icon or emoji)
   - `saved_searches` (`id`, `name`, `query`, `createdAt`) — for search history / saved filters
3. **Default Wallet Migration Rule:**
   - `MIGRATION_2_3` creates a default `"Cash"` wallet if `wallets` is empty (using a placeholder currency updated on first launch from `UserPreferences.currencySymbol`, or `'$'` default), and updates any `transactions.walletId IS NULL` and `recurring_transactions.walletId IS NULL` to point to that default wallet ID.
   - Fresh install `RoomDatabase.Callback.onCreate` seeds the 14 default categories **and** the default `"Cash"` wallet.

---

## 4. Feature Scope (Pulchi 2.0 — P0 & P1)

> **Deferred to 2.1 (P2):** "Year in Pulchi" story recap image generator, dynamic launcher icon variants (`activity-alias`), universal multi-step undo stack for edits/bulk operations (swipe-delete Undo and quick-add Undo ship in 2.0).

### 4.1 Capture & Quick Entry
- **Quick-Add Sheet (P0):**
  - Hero tabular amount display with live math expression preview (`+ − × ÷` calculator keypad in the thumb zone, `=` evaluates, Save commits).
  - Segmented selector: `Expense` | `Income` | `Transfer` (with source → destination wallet pickers when `Transfer` is selected).
  - **One-tap Templates (`TransactionTemplate`)** horizontal chip row at top of sheet + option to save current entry as a template.
  - **On-device Smart Suggestions:** Matches note/payee keywords and past transaction history to rank likely categories first (zero network).
  - **Recent & frequent categories** sorted to front + inline `+ New` category creator.
  - **Wallet selector**, **Tag chips** (with inline `+ Tag`), **Payee / Note**, **Date shortcuts** (`Today`, `Yesterday`, Calendar).
  - **Split Transactions (P1):** Optional `"Split"` toggle in Quick-Add / Detail allowing one parent transaction (`parentId` / `splitGroupId`) to divide across multiple categories summing to the parent total.
- **System Entry Points (P1):**
  - **App Shortcuts:** Static/dynamic shortcuts on launcher long-press (`Add expense`, `Add income`).
  - **Quick Settings Tile:** `PulchiAddTileService` opening `MainActivity` directly to the Quick-Add sheet.
  - **Glance Home-Screen Widgets (`androidx.glance:glance-appwidget`):**
    - *Small:* Today's spend + wallet currency.
    - *Medium:* Safe-to-spend today + Quick-Add `+` deep-link button.
    - *Large:* Mini budget progress ring + last 3 transactions + Quick-Add.
    - Follows Material You / dark-first Pulchi palette.

### 4.2 Budgets (Dedicated Screen + Home Hero)
- **"Safe to spend today" (P0):** Hero metric on Home (user-toggleable in Settings between *Safe to spend today* and *Monthly balance*):
  $$\text{SafeToSpendToday} = \max\left(0,\ \frac{\text{TotalMonthlyBudget} - \text{CycleExpenses}}{\text{RemainingDaysInCycle}}\right)$$
  *(Falls back gracefully to remaining balance / days left if no category budgets are configured, with a calm prompt to set a budget.)*
- **Budgets Screen (P0):**
  - Overall cycle budget ring + remaining amount + days left.
  - **50/30/20 Preset Wizard:** Auto-allocates Needs / Wants / Savings targets from user-entered monthly income.
  - **Per-category limits with Rollover toggle (P0):** Unspent balance from the prior cycle carries over when enabled on a category.
  - **Accessible Budget States (P0):** `< 70%` On track (green + check icon), `70%–99%` Close (amber + warning triangle), `≥ 100%` Over budget (red + alert icon + `"Food is 12% over this month."`).
  - **Budget Health Score (P1):** `0–100` score computed deterministically from adherence rate, pace vs. elapsed days, and savings rate, with a 1-sentence plain explanation.
  - **Upcoming Bills & Subscriptions (P1):** Combines active `RecurringTransaction` items + on-device pattern detection over transaction history (same payee/amount/interval) to project next 30 days and show monthly recurring total.

### 4.3 Insights & Analytics (`Stats` Tab)
- **Period Switcher (P0):** `Week` | `Month` | `Cycle` | `Year` | `Custom` with smooth morphing transitions.
- **Rebuilt Interactive Charts (P0):**
  - **Donut Chart:** Category spend distribution; finger scrub/tap highlights slice + shows amount/percent tooltip + `tick()` haptic.
  - **6-Period Bar Chart:** Animated bars from baseline, scrubbable across bars.
  - **12-Month Dual Line Chart:** Income vs. Expense with gradient fill and scrubbable crosshair tooltip.
  - **Savings Rate Gauge:** `270°` spring arc gauge (`0%–100%`).
  - **Calendar Heatmap:** Daily spending intensity grid; tapping a day shows that day's spend summary & jump-to-transactions filter.
  - **Spend Velocity Forecast with Confidence Band (P0):** Projects end-of-month spend using daily pace + historical standard-deviation band (`min..max` range), highlighting income overage calmly.
- **On-Device Insight Cards (P1):** Rule-engine carousel surfacing actionable observations (e.g., month-over-month category spikes, weekend vs. weekday ratio, upcoming renewals, top spending day).
- **Net Worth & Payees (P1):**
  - **Net Worth Card + Trend Line:** `(Sum of active Wallets converted to base currency + Savings Goals) - (I Owe Debts) + (Owed To Me)`.
  - **Merchants & Payees Breakdown:** Top payees derived from `payee` / `note` fields with visit counts and totals.

### 4.4 Goals, Debts & Recurring (`Goals` Tab)
- Segmented control at top (`Savings` | `Debts` | `Recurring`) with morphing active pill + summary header.
- **Savings Goals (P0):** Cover emoji/color, projected completion date computed from deposit pace, quick `+ Deposit`, and **Milestone Celebration** (25/50/75/100%, Canvas particles ≤ 40, `success()` haptic, shown once per milestone).
- **Debt Tracker & Payoff Simulator (P0 & P1):**
  - Split into **`I owe`** and **`Owed to me`** (P1).
  - **Payoff Simulator (P0):** Interactive monthly extra-payment slider comparing **Snowball** (smallest balance first) vs. **Avalanche** (highest APR first) — showing payoff dates, total interest saved, and an animated timeline chart.
- **Recurring Rules (P0):** Clean list, next due date badge, Pause/Resume toggle, and **"Skip next occurrence"** action.

### 4.5 Wallets, Multi-Currency, Tags & Search
- **Wallets Screen (P0):** Card stack with drag-to-reorder, archive/unarchive, full CRUD (`Cash`, `Card`, `Savings`, `Custom`), and 1-tap **Transfer** sheet.
- **Multi-Currency (P0):** Per-wallet currency + manually entered exchange rate to base currency (100% offline, never fetched). Base currency totals and Home/Stats normalize via wallet rates.
- **Tags & Category Groups (P0 & P1):** Tag manager in Settings/Quick-Add, tag chips on rows, category groups (`Living`, `Daily`, `Financial`, `Income`) with curated vector/emoji icons.
- **Powerful Search (P1):** Instant debounced search supporting amount operators (`>100000`, `<50`), tag tokens (`#trip`), wallet filter, category filter, date range picker, recent searches, and highlighted query matches.

### 4.6 Privacy, Security & Data Ownership (Pulchi's Moat)
- **Biometric & In-App PIN Lock (P0):**
  - System Biometric / Device Credential (`BiometricPrompt`) + optional custom 4/6-digit in-app PIN (salted PBKDF2-HMAC-SHA256 hash in DataStore).
  - Configurable auto-lock timeout (`Immediate`, `1 min`, `5 min`, `15 min`).
  - Optional `FLAG_SECURE` toggle (blanks/protects app switcher preview and screenshots).
- **Privacy Mode (P0):** Eye icon on Home / optional shake gesture masks all money figures as `••••`.
- **Encrypted `.pulchi` Backup & Restore (P0):**
  - Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`) export of complete database + preferences into a zipped JSON `.pulchi` archive.
  - Optional passphrase-based **AES-256-GCM** encryption (PBKDF2 key derivation, random 96-bit IV + 128-bit auth tag).
  - Restore shows a full preview (transaction count, wallets, goals, date span) and merge/replace confirmation before writing.
  - Optional **Auto-Backup** via WorkManager to a user-granted SAF tree URI (`DocumentFile`).
- **CSV Import / Export & PDF Monthly Report (P0):**
  - CSV Import wizard with column mapping (`Date`, `Amount`, `Type`, `Category`, `Wallet`, `Note`).
  - CSV Export + **PDF Monthly Report** built locally with Android `PdfDocument` (summary, category breakdown, top expenses) shared via `FileProvider`.
- **Trust Screen (P1):** *"Your data never leaves this phone"* explainer in Profile/Settings showing exact permission audit (`No INTERNET permission`, local SQLite path, backup status).

### 4.7 Localization & Formatting
- **Languages (P0):** Full string & `plurals` extraction for **English (`en`)**, **Russian (`ru`)**, and **Uzbek Latin (`uz`)**, plus Android 13+ per-app language selector (`AppCompatDelegate` / `LocaleManager`).
- **Locale-Aware Formatting (P0):**
  - `UZS`, `KRW (₩)`, `JPY (¥)` default to 0 decimal digits with clean thousands grouping (e.g., `25 000 UZS`); `USD/EUR/GBP/KZT` default to 2 decimals.
  - Payday cycle boundaries (`Day 1–28`) clamped cleanly for short months like February.

---

## 5. Screen-by-Screen Information Architecture

### Navigation Map
- **Bottom Island (`PulchiIslandNav`):** `Home` · `Stats` · `+` (Quick-Add) · `Goals` · `Profile`
- **Pushed / Modal Routes (with Predictive Back & `SharedTransitionLayout`):**
  - `Onboarding` (first run only)
  - `Transactions` ←→ `TransactionDetail` ←→ `Search`
  - `Budgets` (from Home budget ring / Profile)
  - `Wallets` ←→ `WalletDetail` (from Home wallet carousel / Profile)
  - `GoalDetail` / `DebtDetail` / `Simulator` (from `Goals`)
  - `CategoryManager` / `TagManager` / `SecuritySettings` / `BackupRestore` / `CsvImport` / `PrivacyPromise` (from `Profile`)

### Screen Hierarchy Summary
1. **Onboarding:** 3 calm pages (Privacy Promise → Currency & Payday → Optional First Monthly Budget). Zero clutter, no dark patterns.
2. **Home:** Top bar (Month cycle label + Search icon + Privacy Eye icon) → **Hero Card** (*Safe to spend today* + cycle ring + ambient glow) → **Wallets Carousel** (subtle scroll tilt) → **Insight Strip** → **Upcoming Bills** (if any) → **Recent Transactions** grouped by day + `"See all"`. Overscroll reveals Safe-to-Spend math breakdown.
3. **Quick-Add Sheet:** Amount hero + expression line → `Expense / Income / Transfer` pill → Templates row → Category chips (smart-ranked) → Wallet & Tag pills + Note + Date → Calculator keypad + prominent `Save`.
4. **Transactions:** Sticky month header + Search/Filter bar (collapses on scroll) → Type/Wallet/Tag chips → Day groups with daily net subtotal → Swipe-left delete / Swipe-right duplicate / Long-press multi-select.
5. **Transaction Detail:** Shared element hero amount → Category, Wallet, Date, Tags, Payee, Note, Split breakdown (if split) → Edit / Duplicate / Delete.
6. **Stats:** Period switcher (`W / M / C / Y / Custom`) → Net Worth summary → Insight cards → Donut Chart (scrubbable) → Spend Velocity Forecast w/ confidence band → 6-Period Bar Chart → 12-Month Dual Line Chart → Savings Rate Gauge → Calendar Heatmap → Top Payees.
7. **Budgets:** Budget Health Score pill + Overall Budget Ring → 50/30/20 setup button → Category budget cards (with rollover badge, status icon + text, tap to edit limit).
8. **Goals Hub:** `Savings | Debts | Recurring` morphing segmented control → section summary → cards with projected dates / simulator link / skip-next button.
9. **Wallets:** Total Net Worth across wallets → Drag-reorderable Wallet cards (balance, currency, base-currency equivalent) → Quick Transfer CTA + Archived toggle.
10. **Search:** Auto-focused bar + recent queries + filter tokens (`>amount`, `#tag`, wallet, date range) + highlighted match snippets.
11. **Profile (Settings):** Grouped calm rows: Appearance (Theme/AMOLED/Accent/Material You) · Currency & Payday · Language · Categories & Tags · Budgets · Wallets · Security (Biometric/PIN/`FLAG_SECURE`) · Backup & Export (`.pulchi`, Auto-backup, CSV Import/Export, PDF Report) · Notifications & Haptics · Privacy Promise.

---

## 6. Verification & Release Definition of Done

1. **Automated Checks:** `./gradlew assembleRelease lint test connectedAndroidTest` pass.
2. **Permission Guard:** Unit/lint test fails if `INTERNET` appears in merged manifest.
3. **Migration Tests:** Room `MigrationTestHelper` verifies `v1 → v2 → v3` and `v2 → v3` with exported schema JSONs and `Double → Long` precision preservation.
4. **Domain Unit Tests:** Safe-to-spend, forecast confidence band, Snowball vs. Avalanche debt payoff, rollover budgets, currency conversion, and Feb 28 payday clamping.
5. **UI Stress (`break-ui`):** 0 items, 10,000 items, `999 999 999 999 UZS`, 40-char category names, 50 categories, all 7 currencies, `fontScale = 2.0f`, `360dp` phone & foldable/tablet widths, RTL sanity, TalkBack, Dark/AMOLED/Light, and Animations Off.
6. **Performance:** Macrobenchmark cold start `< 500ms` & `0` jank recorded in `docs/redesign/PERF.md`.
7. **Assets & Docs:** Before/after screenshots in `docs/redesign/screens/`, updated `README.md` (no `#00E5A0`), `CHANGELOG.md` (`2.0`), regenerated Play Store assets via `Playmarket/generate_play_assets.ps1`, and PR + handoff summary.
