# Pulchi 2.0 Tickets

> Branch: `redesign/pulchi-2` · One commit per ticket.  
> Status legend: `[ ]` Todo · `[~]` In Progress · `[x]` Done

---

## Phase 0 — Foundations & Architecture

- [x] **PUL-01** — Rename `FloApplication` → `PulchiApplication`, configure Hilt `WorkManager` `Configuration.Provider`, remove default manifest initializer, add `POST_NOTIFICATIONS` permission flow, schedule `RecurringTransactionWorker`, `DailyReminderWorker`, and `MonthlyBudgetAlertWorker` (80% & 100%).
- [x] **PUL-02** — Bundle offline static `.ttf` fonts (`DM Sans` + `Inter` for `tnum, lnum`), remove GMS downloadable font XMLs, route `NavGraph` via `hasCompletedOnboarding`, fix `PulchiIslandNav` theme state.
- [x] **PUL-03** — Add `@JvmInline value class Money(val minorUnits: Long)`, locale-aware `MoneyFormatter`, Room **v3** schema (`exportSchema = true`, `Long` minor units, `TRANSFER`, `payee`, `rolloverEnabled`, wallet fields, `celebratedMask`, debt `direction`, `CategoryGroup`, `SavedSearch`, default `"Cash"` wallet), and `MigrationTestHelper` tests (`v1→v2→v3`, `v2→v3`).
- [x] **PUL-04** — Split `BudgetRepository` into 6 focused repositories + implement & unit-test pure domain use cases (`SafeToSpend`, `Forecast`, `DebtPayoff`, `BudgetHealth`, `Subscriptions`, `Insights`, `NetWorth`, `DateUtils` Feb-28 clamping).
- [x] **PUL-05** — Configure `keystore.properties` release signing, enable R8 (`isMinifyEnabled = true`, `isShrinkResources = true`), add ProGuard rules, set `versionCode = 2` / `versionName = "2.0"`, and add build-failing zero-`INTERNET` permission test.
- [x] **PUL-06** — Add `:baselineprofile` and `:benchmark` Macrobenchmark modules for cold start & list scroll metrics.

## Phase 1 — Design System, Motion & Components

- [ ] **PUL-07** — Build 3-layer `PulchiTheme` token system (`Surface0..4`, `Content`, Dark/AMOLED/Warm Light, 6 Accent presets, Material You option, ambient glow & inner top highlight modifiers).
- [ ] **PUL-08** — Implement `PulchiMotion` (`Snappy`, `Smooth`, `Gentle`, `Momentum`, reduced-motion `ANIMATOR_DURATION_SCALE`) and `PulchiHaptics` (`tick`, `confirm`, `threshold`, `success` API 33+).
- [ ] **PUL-09** — Build core display & feedback components (`PulchiHeroBalance` odometer + privacy mask, `PulchiSurfaceCard`, `PulchiStatPill`, `PulchiSectionHeader`, `PulchiSegmentedControl`, `PulchiChip`, `PulchiEmptyState`, `PulchiShimmer`, `PulchiToastHost`).
- [ ] **PUL-10** — Build interactive controls & navigation (`PulchiTransactionRow` swipe actions, `PulchiBottomSheet`, `PulchiCalculatorKeypad`, `PulchiProgressRing`, `PulchiBudgetBar`, `PulchiSettingsRow`, `PulchiDialog`, `PulchiIslandNav` elastic pill & scroll hide).
- [ ] **PUL-11** — Rebuild all Canvas charts (`DonutChart`, `BarChart`, `DualLineChart`, `SavingsRateGauge`, `CalendarHeatmap`, `DebtTimelineChart`, `NetWorthLineChart`) with `drawWithCache`, finger scrub tooltips + tick haptics, period morphing, and TalkBack semantics.

## Phase 2 — Redesigned Screens & Core Features

- [ ] **PUL-12** — Redesign **Onboarding** (3 steps: Privacy Promise, Currency & Payday, Optional First Budget).
- [ ] **PUL-13** — Redesign **Home** (Safe-to-Spend / Balance hero, cycle ring, tilted Wallets carousel, Insight strip, Upcoming Bills, day-grouped recent transactions, overscroll formula easter egg).
- [ ] **PUL-14** — Redesign **Quick-Add Sheet** (calculator keypad `+ − × ÷`, Expense/Income/Transfer, 1-tap Templates, smart category suggestions, wallet/tags/split transactions).
- [ ] **PUL-15** — Redesign **Transactions** & add **Transaction Detail** (`SharedTransitionLayout`, collapsible filter bar, day totals, swipe delete/duplicate, multi-select, split view).
- [ ] **PUL-16** — Build dedicated **Budgets** screen (Budget Health Score, 50/30/20 wizard, per-category rollover, icon+text states, inline edit sheet).
- [ ] **PUL-17** — Redesign **Stats** screen (W/M/C/Y/Custom switcher, Net Worth trend, Insight cards, scrubbable charts, Spend Velocity confidence band, Top Payees).
- [ ] **PUL-18** — Build **Wallets & Multi-Currency** (`WalletsScreen`, `WalletDetailScreen`, drag-reorder, archive, manual exchange rates, 1-tap Transfer).
- [ ] **PUL-19** — Redesign **Goals Hub, Savings & Debts** (morphing `Savings | Debts | Recurring` switcher, projected completion + 25/50/75/100% particle celebration, `I owe` / `Owed to me` + **Snowball vs. Avalanche Simulator**, Recurring "Skip next").
- [ ] **PUL-20** — Redesign **Search** (`>amount`, `#tag`, wallet/category/date range filters, recent/saved searches, highlighted matches).
- [ ] **PUL-21** — Redesign **Profile / Settings**, **Categories** (groups + vector/emoji picker), **Tags Manager**, and **Privacy Promise** screen.

## Phase 3 — Privacy Moat, System Integrations & Localization

- [ ] **PUL-22** — Implement **Biometric & In-App PIN Lock** (timeout options + `FLAG_SECURE` toggle).
- [ ] **PUL-23** — Implement **Privacy Mode** (eye toggle + optional shake-to-mask `••••`).
- [ ] **PUL-24** — Implement **`.pulchi` Encrypted Backup/Restore & SAF Auto-Backup** (zipped JSON + optional AES-256-GCM passphrase + restore preview).
- [ ] **PUL-25** — Implement **CSV Import Wizard** (column mapping) and **Local PDF Monthly Report** (`PdfDocument` + `FileProvider`).
- [ ] **PUL-26** — Implement **Glance Home Widgets** (Small / Medium / Large), **App Shortcuts**, and **Quick Settings Tile**.
- [ ] **PUL-27** — Extract & translate all strings + plurals for **English**, **Russian**, and **Uzbek (Latin)** + Android 13+ per-app language picker.

## Phase 4 — Verification, Benchmarks & Release Deliverables

- [ ] **PUL-28** — Run `break-ui` stress suite (0 & 10k txns, `999 999 999 999 UZS`, 40-char names, 50 categories, Feb-28, `fontScale = 2.0f`, `360dp`/tablet, RTL, TalkBack, Animations Off).
- [ ] **PUL-29** — Run `review-animations`, `animation-performance`, Layout Inspector audit, Macrobenchmark & Baseline Profile; document in `docs/redesign/PERF.md`.
- [ ] **PUL-30** — Full build & test verification (`assembleRelease`, `lint`, `test`, `connectedAndroidTest`, `MigrationTestHelper`) + capture before/after Dark & Light screenshots in `docs/redesign/screens/`.
- [ ] **PUL-31** — Update `README.md` (remove `#00E5A0`), write `CHANGELOG.md` (`2.0`), regenerate `Playmarket/final-assets/` via `Playmarket/generate_play_assets.ps1`.
- [ ] **PUL-32** — Write `docs/redesign/HANDOFF.md` and prepare PR summary on `redesign/pulchi-2`.
